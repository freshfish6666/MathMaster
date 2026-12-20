package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.advancement.PrimeVolley;
import com.freshfish.mathmaster.entity.PrimeBulletEntity;
import com.freshfish.mathmaster.init.ModEnchantments;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.intelligence.IntelligenceManager;
import com.freshfish.mathmaster.item.PrimePistolItem;
import com.freshfish.mathmaster.item.PrimePistolSequence;
import com.freshfish.mathmaster.network.PrimePistolInputPayload;
import com.freshfish.mathmaster.network.PrimePistolFeedbackPayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PrimePistolHandler {
    public static final PrimePistolHandler INSTANCE = new PrimePistolHandler();
    public static final int OVERHEAT_TICKS = 200;
    public static final int FAILURE_TICKS = 100;
    public static final float COUNT_VOLUME = .8F, FAILURE_VOLUME = 1F;
    private record Session(ItemStack gun, int slot, ServerLevel level, PrimePistolSequence sequence, PrimeVolley volley) {}
    private final Map<ServerPlayer, Session> sessions = new HashMap<>();
    private PrimePistolHandler() {}

    private boolean valid(ServerPlayer player, Session state) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && player.serverLevel() == state.level && player.getInventory().selected == state.slot
                && player.getMainHandItem() == state.gun;
    }
    public void clear(ServerPlayer player) { sessions.remove(player); }

    public void input(ServerPlayer player, PrimePistolInputPayload input) {
        if (com.freshfish.mathmaster.dimension.CourtAudience.watching(player)
                || com.freshfish.mathmaster.entity.CityHuskFinale.watching(player)
                || com.freshfish.mathmaster.dimension.MirrorCurse.locked(player)) return;
        if (input.action() != PrimePistolInputPayload.COUNT && input.action() != PrimePistolInputPayload.FIRE
                || input.slot() < 0 || input.slot() >= 9 || input.slot() != player.getInventory().selected
                || !Float.isFinite(input.yaw()) || !Float.isFinite(input.pitch()) || Math.abs(input.pitch()) > 90
                || !player.isAlive() || player.isRemoved() || player.isSpectator()
                || player.containerMenu != player.inventoryMenu
                || !(player.getMainHandItem().getItem() instanceof PrimePistolItem)) return;
        ItemStack gun = player.getMainHandItem();
        if (player.getCooldowns().isOnCooldown(gun.getItem())) return;
        MannequinJoint.interrupt(player);
        Session state = sessions.get(player);
        if (state != null && !valid(player, state)) { clear(player); state = null; }
        if (state == null) {
            state = new Session(gun, player.getInventory().selected, player.serverLevel(),
                    new PrimePistolSequence(), new PrimeVolley());
            sessions.put(player, state);
        }
        player.stopUsingItem();
        if (input.action() == PrimePistolInputPayload.COUNT) {
            long now = state.level.getGameTime();
            int tempo = ModEnchantments.level(state.level.registryAccess(), gun, ModEnchantments.PRIME_TEMPO);
            int interval = PrimePistolSequence.COUNT_INTERVAL - Math.min(tempo, 3);
            if (!state.sequence.canCount(now, interval)) {
                state.sequence.reset(); failed(player); return;
            }
            if (state.sequence.count() == 0 && !consumeCore(player)) { failed(player); return; }
            state.sequence.count(now, interval);
            player.playNotifySound(ModSounds.PRIME_PISTOL_COUNT.get(), SoundSource.PLAYERS, COUNT_VOLUME, 1F);
            feedback(player, PrimePistolFeedbackPayload.COUNT);
        } else {
            int count = state.sequence.count();
            if (!state.sequence.fire()) { failed(player); return; }
            double damage = PrimePistolSequence.uncappedDamage(IntelligenceManager.getEffectiveIq(player), count);
            PrimeBulletEntity bullet = PrimeBulletEntity.shot(player, (float)Math.min(100, damage), input.yaw(), input.pitch());
            // No item/charge is duplicated if another mod prevents spawning this projectile.
            if (player.serverLevel().addFreshEntity(bullet) && bullet.isAddedToLevel())
                state.volley.launched(player, count);
            player.serverLevel().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                    ModSounds.PRIME_PISTOL_FIRE.get(), SoundSource.PLAYERS, .85F, 1F);
            player.awardStat(Stats.ITEM_USED.get(gun.getItem()));
            feedback(player, PrimePistolFeedbackPayload.FIRE);
            if (damage > 100) {
                player.getCooldowns().addCooldown(gun.getItem(), OVERHEAT_TICKS);
                clear(player);
            }
        }
    }

    private static boolean consumeCore(ServerPlayer player) {
        // Like the existing prime skills, a core is a real fee even in creative mode.
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.PRIME_CORE.get())) {
                player.getInventory().removeItem(slot, 1);
                player.getInventory().setChanged();
                return true;
            }
        }
        return false;
    }
    private void failed(ServerPlayer player) {
        clear(player);
        player.getCooldowns().addCooldown(player.getMainHandItem().getItem(), FAILURE_TICKS);
        player.playNotifySound(ModSounds.PRIME_PISTOL_FAIL.get(), SoundSource.PLAYERS, FAILURE_VOLUME, 1F);
        feedback(player, PrimePistolFeedbackPayload.RESET);
    }
    private static void feedback(ServerPlayer player, byte action) {
        PacketDistributor.sendToPlayer(player, new PrimePistolFeedbackPayload(action, player.getInventory().selected));
    }
    private static boolean holding(Player player) { return player.getMainHandItem().getItem() instanceof PrimePistolItem; }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void attack(AttackEntityEvent event) { if (holding(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void dig(PlayerInteractEvent.LeftClickBlock event) { if (holding(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void useBlock(PlayerInteractEvent.RightClickBlock event) {
        if (holding(event.getEntity())) { event.setCancellationResult(InteractionResult.CONSUME); event.setCanceled(true); }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent.EntityInteract event) {
        if (holding(event.getEntity())) { event.setCancellationResult(InteractionResult.CONSUME); event.setCanceled(true); }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void interactAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (holding(event.getEntity())) { event.setCancellationResult(InteractionResult.CONSUME); event.setCanceled(true); }
    }
    @SubscribeEvent public void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Session state = sessions.get(player);
            if (state != null && !valid(player, state)) clear(player);
        }
    }
    @SubscribeEvent public void death(LivingDeathEvent event) { if (event.getEntity() instanceof ServerPlayer p) clear(p); }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p) clear(p); }
    @SubscribeEvent public void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) clear(p); }
    @SubscribeEvent public void stop(ServerStoppedEvent event) { sessions.clear(); }
}
