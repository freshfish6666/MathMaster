package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.init.ModDataComponents;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.network.HourglassRescuePayload;
import com.freshfish.mathmaster.pollution.DigitalPollutionDamageSource;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class ReturningHourglassItem extends Item {
    private static final String TOOLTIP = "tooltip.mathmaster.returning_hourglass.";

    public ReturningHourglassItem(Properties properties) {
        super(properties.durability(10).setNoRepair());
    }

    @Override public boolean isEnchantable(ItemStack stack) { return false; }
    @Override public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) { return false; }

    @SubscribeEvent
    public static void preventCombining(AnvilUpdateEvent event) {
        // Combining two damaged stacks at the anvil bypasses Item.isRepairable.
        if (event.getLeft().is(ModItems.RETURNING_HOURGLASS.get())
                && event.getRight().is(ModItems.RETURNING_HOURGLASS.get())) event.setCanceled(true);
    }

    // One action per press. Holding use must not spend a second charge or immediately undo a recording.
    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (user.isUsingItem()) return InteractionResultHolder.consume(stack);
        user.startUsingItem(hand);
        if (!user.isUsingItem()) return InteractionResultHolder.fail(stack);
        if (user instanceof ServerPlayer player) {
            var component = ModDataComponents.RETURN_POINT.get();
            GlobalPos point = stack.get(component);
            String message;
            if (user.isShiftKeyDown()) {
                stack.remove(component);
                message = "cleared";
            } else if (point == null) {
                stack.set(component, GlobalPos.of(level.dimension(), user.blockPosition()));
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1);
                message = "recorded";
            } else if (!point.dimension().equals(level.dimension())) {
                message = "dimension";
            } else {
                message = recall(player, stack, point.pos()) ? "returned" : "blocked";
            }
            player.displayClientMessage(Component.translatable("message.mathmaster.returning_hourglass." + message), true);
        }
        return InteractionResultHolder.consume(stack);
    }

    // Vanilla already tried the held totem. Only the first usable inventory stack can cancel this death.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void rescue(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isRemoved() || player.isAlive()) return;
        // Administrative kills and forced removals are final. Pollution uses the same damage key.
        if (event.getSource().is(DamageTypes.GENERIC_KILL) && !(event.getSource() instanceof DigitalPollutionDamageSource)) return;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.is(ModItems.RETURNING_HOURGLASS.get())) continue;
            GlobalPos point = stack.get(ModDataComponents.RETURN_POINT.get());
            if (point == null || !point.dimension().equals(player.level().dimension())
                    || !recall(player, stack, point.pos())) continue;
            event.setCanceled(true);
            player.setHealth(player.getMaxHealth() * 0.5F);
            player.clearFire();
            player.setAirSupply(player.getMaxAirSupply());
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 2));
            if (event.getSource() instanceof DigitalPollutionDamageSource) DigitalPollutionManager.reduce(player, 20);
            if (player.connection.hasChannel(HourglassRescuePayload.TYPE)) {
                PacketDistributor.sendToPlayer(player, HourglassRescuePayload.INSTANCE);
            }
            MathAdvancements.award(player, "digital/undo");
            return;
        }
    }

    private static boolean recall(ServerPlayer player, ItemStack stack, BlockPos pos) {
        if (player.isChangingDimension() || player.connection == null) return false;
        ServerLevel level = player.serverLevel();
        Vec3 target = landing(level, pos);
        if (target == null || !player.teleportTo(level, target.x, target.y, target.z, Set.of(),
                player.getYRot(), player.getXRot())) return false;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.hurtMarked = true;
        stack.hurtAndBreak(1, level, player, item ->
                level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1, 1));
        level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.2F);
        level.sendParticles(ParticleTypes.PORTAL, target.x, target.y + 0.5, target.z, 60, 0.15, 0.35, 0.15, 0.7);
        return true;
    }

    @Nullable
    private static Vec3 landing(ServerLevel level, BlockPos origin) {
        // Recheck the saved block first, then the closest alternatives. Never change the terrain.
        for (BlockPos pos : BlockPos.withinManhattan(origin, 2, 2, 2)) {
            if (!level.isInWorldBounds(pos.below()) || !level.isInWorldBounds(pos.above())
                    || !level.getWorldBorder().isWithinBounds(pos)) continue;
            if (unsafe(level, pos) || unsafe(level, pos.above()) || unsafe(level, pos.below())) continue;
            Vec3 safe = DismountHelper.findSafeDismountLocation(EntityType.PLAYER, level, pos, true);
            if (safe != null) return safe;
            // A submerged point can have no solid floor, especially in the subterranean sea.
            if (level.getFluidState(pos).is(FluidTags.WATER)) {
                Vec3 water = Vec3.atBottomCenterOf(pos);
                var body = EntityType.PLAYER.getDimensions().makeBoundingBox(water);
                if (level.getWorldBorder().isWithinBounds(body) && level.noCollision(body)) return water;
            }
        }
        return null;
    }

    private static boolean unsafe(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(ModBlocks.DIGITAL_PORTAL.get()) || state.is(Blocks.NETHER_PORTAL)
                || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY) || state.is(Blocks.POWDER_SNOW)
                || state.getFluidState().is(FluidTags.LAVA) || EntityType.PLAYER.isBlockDangerous(state);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GlobalPos point = stack.get(ModDataComponents.RETURN_POINT.get());
        if (point != null) {
            var id = point.dimension().location();
            var name = Component.translatableWithFallback(id.toLanguageKey("dimension"), id.toString());
            BlockPos p = point.pos();
            lines.add(Component.translatable(TOOLTIP + "location", name, p.getX(), p.getY(), p.getZ())
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        lines.add(Component.translatable(TOOLTIP + (point == null ? "record" : "return")).withStyle(ChatFormatting.AQUA));
        if (point != null) lines.add(Component.translatable(TOOLTIP + "clear").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(TOOLTIP + "rescue").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(TOOLTIP + "uses", stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage())
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(TOOLTIP + "lore").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
