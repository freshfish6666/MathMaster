package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A private first-hit preview. An empty stack cancels it before the deadline. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record TenthSlotHintPayload(ItemStack weapon, long startTick) implements CustomPacketPayload {
    public static final Type<TenthSlotHintPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "tenth_slot_hint"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TenthSlotHintPayload> CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, TenthSlotHintPayload::weapon,
            ByteBufCodecs.VAR_LONG, TenthSlotHintPayload::startTick, TenthSlotHintPayload::new);
    private static volatile Consumer<TenthSlotHintPayload> client = hint -> {};

    public void send(ServerPlayer wearer) {
        if (wearer.connection != null && wearer.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(wearer, this);
        }
    }

    public static void setClientHandler(Consumer<TenthSlotHintPayload> handler) { client = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (hint, context) -> context.enqueueWork(() -> client.accept(hint)));
    }

    @Override public Type<TenthSlotHintPayload> type() { return TYPE; }
}
