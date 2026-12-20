package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModDataComponents;
import com.freshfish.mathmaster.item.ValleyMusicBoxItem;
import com.freshfish.mathmaster.network.ValleyMusicPayload;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.CuriosApi;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class ValleyMusicBoxes {
    public static final int DURATION = 30 * 20;
    public static final int CYCLE = DURATION + 120 * 20;
    private static final int RANGE = 12;
    private static final AttributeModifier TRIANGLE = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "triangular_music_box"), 4,
            AttributeModifier.Operation.ADD_VALUE);
    // Only presentation state is cached. The stack carries the clock through trades, storage and relogs.
    private static final Map<ServerPlayer, ValleyMusicPayload> PLAYING = new WeakHashMap<>();

    private ValleyMusicBoxes() {}

    public static boolean pulse(int voice, int seconds) {
        if (seconds < 1 || seconds > 30) return false;
        return switch (voice) {
            case 0 -> seconds % 2 == 0;
            case 1 -> switch (seconds) { case 1, 3, 6, 10, 15, 21, 28 -> true; default -> false; };
            case 2 -> switch (seconds) { case 1, 2, 3, 5, 8, 13, 21 -> true; default -> false; };
            default -> false;
        };
    }

    private static ItemStack worn(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return ItemStack.EMPTY;
        var inventory = CuriosApi.getCuriosInventory(player).orElse(null);
        if (inventory == null) return ItemStack.EMPTY;
        var body = inventory.getStacksHandler("body").orElse(null);
        if (body == null) return ItemStack.EMPTY;
        var slots = body.getStacks();
        for (int i = 0; i < slots.getSlots(); i++) {
            var stack = slots.getStackInSlot(i);
            if (stack.getItem() instanceof ValleyMusicBoxItem && inventory.isSlotActive("body", i)) return stack;
        }
        return ItemStack.EMPTY;
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isChangingDimension()) {
            update(player, player.level().getGameTime());
        }
    }

    static void update(ServerPlayer player, long now) {
        ItemStack stack = worn(player);
        if (!(stack.getItem() instanceof ValleyMusicBoxItem box)) {
            stop(player);
            return;
        }

        var key = ModDataComponents.MUSIC_BOX_START.get();
        Long start = stack.get(key);
        if (start == null || start > now || now - start >= CYCLE) {
            start = now;
            stack.set(key, start);
        }
        int elapsed = (int) (now - start);
        // The last even beat is at exactly 30 s. Stored items never replay missed beats.
        if (elapsed > DURATION) {
            stop(player);
            return;
        }

        int voice = box.voice();
        var previous = PLAYING.get(player);
        boolean changed = previous == null || previous.voice() != voice || previous.startTick() != start;
        if (changed && previous != null && previous.voice() == 1) clearShield(player);
        if (!changed && elapsed % 20 != 0) return;

        List<LivingEntity> allies = voice == 0 ? allies(player) : List.of();
        if (elapsed % 20 == 0 && pulse(voice, elapsed / 20)) {
            switch (voice) {
                case 0 -> allies.forEach(ally -> ally.heal(2));
                case 1 -> shield(player);
                case 2 -> DigitalPollutionManager.reduce(player, 1);
            }
        }
        var state = new ValleyMusicPayload(player.getId(), voice, start, id(allies, 0), id(allies, 1), id(allies, 2));
        PLAYING.put(player, state);
        broadcast(player, state);
    }

    private static int id(List<LivingEntity> allies, int index) {
        return index < allies.size() ? allies.get(index).getId() : -1;
    }

    private static List<LivingEntity> allies(ServerPlayer player) {
        var candidates = player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE),
                target -> target != player && target.isAlive() && !target.isSpectator()
                        && target.getHealth() < target.getMaxHealth() && player.distanceToSqr(target) <= RANGE * RANGE
                        && friendly(player, target));
        candidates.sort(Comparator.comparingDouble((LivingEntity e) -> e.getHealth() / e.getMaxHealth())
                .thenComparingDouble(e -> player.distanceToSqr(e)).thenComparingInt(LivingEntity::getId));
        return candidates.subList(0, Math.min(3, candidates.size()));
    }

    private static boolean friendly(ServerPlayer wearer, LivingEntity target) {
        if (target instanceof OwnableEntity owned && owned.getOwnerUUID() != null) {
            if (wearer.getUUID().equals(owned.getOwnerUUID())) return true;
            if (owned.getOwner() instanceof Player owner) return friendly(wearer, owner);
        }
        return wearer.isAlliedTo(target) || target.isAlliedTo(wearer)
                || target instanceof Player && wearer.getTeam() == null && target.getTeam() == null;
    }

    private static void shield(ServerPlayer player) {
        var cap = player.getAttribute(Attributes.MAX_ABSORPTION);
        if (cap == null || player.getAbsorptionAmount() >= 4) return;
        if (!cap.hasModifier(TRIANGLE.id())) cap.addTransientModifier(TRIANGLE);
        player.setAbsorptionAmount(4);
    }

    private static void clearShield(ServerPlayer player) {
        var cap = player.getAttribute(Attributes.MAX_ABSORPTION);
        if (cap != null && cap.removeModifier(TRIANGLE.id())) {
            // Clamp to the remaining capacity, preserving shields from other equipment and potions.
            player.setAbsorptionAmount(player.getAbsorptionAmount());
        }
    }

    private static void stop(ServerPlayer player) {
        var previous = PLAYING.remove(player);
        if (previous == null) return;
        if (previous.voice() == 1) clearShield(player);
        broadcast(player, new ValleyMusicPayload(player.getId(), -1, -1, -1, -1, -1));
    }

    private static void broadcast(ServerPlayer musician, ValleyMusicPayload state) {
        send(musician, state);
        for (var viewer : musician.serverLevel().getChunkSource().chunkMap.getPlayersWatching(musician)) {
            send(viewer, state);
        }
    }

    private static void send(ServerPlayer viewer, ValleyMusicPayload state) {
        if (viewer.connection != null && viewer.connection.hasChannel(ValleyMusicPayload.TYPE)) {
            PacketDistributor.sendToPlayer(viewer, state);
        }
    }

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer musician) {
            var state = PLAYING.get(musician);
            if (state != null) send(viewer, state);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PLAYING.remove(player);
            clearShield(player);
        }
    }
}
