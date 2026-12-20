package com.freshfish.mathmaster.reward;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.event.AccessoryRules;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.item.SetItem;
import com.freshfish.mathmaster.network.SteveAbsorptionPayload;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class SteveRewardData implements INBTSerializable<CompoundTag> {
    public static final int CINEMATIC_TICKS = 196;
    private boolean absorbed;
    private int pending;
    private long deliverAt;

    public static boolean hasAbsorbed(ServerPlayer player) {
        return player.hasData(ModAttachments.STEVE_REWARD) && player.getData(ModAttachments.STEVE_REWARD).absorbed;
    }

    public static void claim(ServerPlayer player) {
        var data = player.getData(ModAttachments.STEVE_REWARD);
        boolean first = !data.absorbed;
        boolean animate = first && player.connection != null
                && player.connection.hasChannel(SteveAbsorptionPayload.TYPE);
        data.absorbed = true;
        data.pending++;
        if (first) AccessoryRules.syncPowerSlots(player);
        if (animate) {
            data.deliverAt = player.server.overworld().getGameTime() + CINEMATIC_TICKS + 2;
            PacketDistributor.sendToPlayer(player, SteveAbsorptionPayload.INSTANCE);
            MathAdvancements.afterScene(player, "digital/hello", CINEMATIC_TICKS + 2);
        } else {
            if (first) MathAdvancements.award(player, "digital/hello");
            data.deliver(player);
        }
    }

    @SubscribeEvent
    public static void afterPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                && player.hasData(ModAttachments.STEVE_REWARD)) {
            player.getData(ModAttachments.STEVE_REWARD).deliver(player);
        }
    }

    private void deliver(ServerPlayer player) {
        if (pending == 0 || player.server.overworld().getGameTime() < deliverAt) return;
        var reward = SetItem.createRussell(1);
        var inventory = player.getInventory();
        if (inventory.getSlotWithRemainingSpace(reward) == -1 && inventory.getFreeSlot() == -1) return;
        if (!inventory.add(reward)) return;
        pending--;
        player.inventoryMenu.broadcastChanges();
        player.displayClientMessage(Component.translatable("message.mathmaster.russell_set.received"), true);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var tag = new CompoundTag();
        tag.putBoolean("absorbed", absorbed);
        tag.putInt("pending", pending);
        tag.putLong("deliver_at", deliverAt);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        absorbed = tag.getBoolean("absorbed");
        pending = Math.max(0, tag.getInt("pending"));
        deliverAt = tag.getLong("deliver_at");
    }
}
