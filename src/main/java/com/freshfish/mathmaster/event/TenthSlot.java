package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.PrimeComboSkill;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.network.TenthSlotHintPayload;
import com.freshfish.mathmaster.network.TenthSlotPayload;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import top.theillusivec4.curios.api.CuriosApi;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class TenthSlot {
    public static final ResourceKey<DamageType> ECHO = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "tenth_slot"));
    public static final int WINDOW = 100;
    private static final int IMPACT = 10, COOLDOWN = 100;
    private record Strike(UUID target, ItemStack weapon, int swing, float damage, long tick) {}
    private record Echo(UUID target, Vec3 origin, float damage, long due) {}
    private static final Map<ServerPlayer, Strike> RECORDED = new WeakHashMap<>();
    private static final Map<ServerPlayer, Echo> PENDING = new WeakHashMap<>();

    private TenthSlot() {}

    private static boolean equipped(ServerPlayer player) {
        var inventory = CuriosApi.getCuriosInventory(player).orElse(null);
        if (inventory == null) return false;
        var slot = inventory.getStacksHandler("trinkets").orElse(null);
        if (slot == null) return false;
        var stacks = slot.getStacks();
        for (int i = 0; i < stacks.getSlots(); i++) {
            if (stacks.getStackInSlot(i).is(ModItems.TENTH_SLOT.get()) && inventory.isSlotActive("trinkets", i)) return true;
        }
        return false;
    }

    private static int swing(ItemStack stack) {
        if (stack.getItem() instanceof MaceItem) return 2;
        if (stack.getItem() instanceof TridentItem) return 3;
        if (stack.getItem() instanceof AxeItem || stack.is(ItemTags.AXES)) return 1;
        if (stack.getItem() instanceof SwordItem || stack.is(ItemTags.SWORDS)) return 0;
        return -1;
    }

    public static boolean isFollowUpWeapon(ItemStack first, ItemStack held) {
        return !first.is(held.getItem()) && swing(held) >= 0;
    }

    // NeoForge resets attack strength at the end of Player.attack. This redirect covers only
    // the original target and lets the existing prime/imprint pipeline run exactly once.
    public static boolean hurtPrimary(Player attacker, Entity target, DamageSource source, float amount) {
        if (!BetterCombatSwing.isPrimary(attacker, target)) return target.hurt(source, amount);
        if (!(attacker instanceof ServerPlayer player) || !(target instanceof LivingEntity victim)
                || target instanceof ArmorStand || !player.isAlive() || player.isSpectator() || player.isAutoSpinAttack()
                || player.getAttackStrengthScale(.5F) <= .9F || player.getCooldowns().isOnCooldown(ModItems.TENTH_SLOT.get())) {
            return PrimeComboSkill.hurtPrimary(attacker, target, source, amount);
        }
        var held = player.getMainHandItem();
        int motion = swing(held);
        if (motion < 0 || !equipped(player)) return PrimeComboSkill.hurtPrimary(attacker, target, source, amount);
        var weapon = held.copyWithCount(1);
        float health = victim.getHealth(), absorption = victim.getAbsorptionAmount();
        boolean accepted = PrimeComboSkill.hurtPrimary(attacker, target, source, amount);
        float loss = Math.max(0, health - victim.getHealth()) + Math.max(0, absorption - victim.getAbsorptionAmount());
        if (accepted && loss > 0 && Float.isFinite(loss) && player.isAlive() && victim.isAlive()
                && player.level() == victim.level()) {
            remember(player, victim, weapon, motion, loss);
        } else if (!victim.isAlive()) {
            var previous = RECORDED.get(player);
            if (previous != null && previous.target.equals(victim.getUUID())) cancelPreview(player);
        }
        return accepted;
    }

    private static void remember(ServerPlayer player, LivingEntity target, ItemStack weapon, int motion, float loss) {
        long now = player.level().getGameTime();
        var previous = RECORDED.remove(player);
        if (previous == null || !target.getUUID().equals(previous.target) || now - previous.tick > WINDOW
                || previous.weapon.is(weapon.getItem())) {
            RECORDED.put(player, new Strike(target.getUUID(), weapon, motion, loss, now));
            new TenthSlotHintPayload(weapon, now).send(player);
            return;
        }
        Vec3 origin = player.position();
        player.getCooldowns().addCooldown(ModItems.TENTH_SLOT.get(), COOLDOWN);
        PENDING.put(player, new Echo(target.getUUID(), origin, previous.damage * .6F, now + IMPACT));
        float yaw = (float) Math.toDegrees(Math.atan2(origin.x - target.getX(), target.getZ() - origin.z));
        new TenthSlotPayload(player.getId(), target.getId(), previous.weapon, previous.swing, origin, yaw, now).send(player);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var hit = RECORDED.get(player);
        var echo = PENDING.get(player);
        if (hit == null && echo == null) return;
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || !equipped(player)) {
            cancelPreview(player);
            PENDING.remove(player);
            return;
        }
        long now = player.level().getGameTime();
        if (hit != null) {
            if (now - hit.tick > WINDOW) {
                RECORDED.remove(player); // The client expires the frame on the same clock.
            } else if (!(player.serverLevel().getEntity(hit.target) instanceof LivingEntity target) || !target.isAlive()) {
                cancelPreview(player);
            }
        }
        if (echo == null || now < echo.due) return;
        PENDING.remove(player);
        var level = player.serverLevel();
        if (!(level.getEntity(echo.target) instanceof LivingEntity victim) || !victim.isAlive()) return;
        // Keep kill credit and the original point of impact, with no direct weapon or attack dispatch.
        var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ECHO);
        victim.hurt(new DamageSource(type, null, player, echo.origin), echo.damage);
    }

    private static void cancelPreview(ServerPlayer player) {
        if (RECORDED.remove(player) != null) {
            new TenthSlotHintPayload(ItemStack.EMPTY, player.level().getGameTime()).send(player);
        }
    }

    private static void clear(Player player) {
        RECORDED.remove(player);
        PENDING.remove(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { clear(event.getEntity()); }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { clear(event.getEntity()); }
}
