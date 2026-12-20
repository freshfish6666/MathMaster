package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Follows the existing court snapshot. Late observers sample the same game clock as the server. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record CourtShowPayload(BlockPos origin, long startTick) implements CustomPacketPayload {
    public static final Type<CourtShowPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "court_show"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CourtShowPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CourtShowPayload::origin,
            ByteBufCodecs.VAR_LONG, CourtShowPayload::startTick, CourtShowPayload::new);
    private static volatile Consumer<CourtShowPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<CourtShowPayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<CourtShowPayload> type() { return TYPE; }
}
