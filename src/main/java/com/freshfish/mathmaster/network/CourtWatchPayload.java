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

/** A personal camera session, separate from the shared show clock sent to late visitors. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record CourtWatchPayload(BlockPos origin, long startTick, boolean watching) implements CustomPacketPayload {
    public static final Type<CourtWatchPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "court_watch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CourtWatchPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CourtWatchPayload::origin,
            ByteBufCodecs.VAR_LONG, CourtWatchPayload::startTick,
            ByteBufCodecs.BOOL, CourtWatchPayload::watching, CourtWatchPayload::new);
    private static volatile Consumer<CourtWatchPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<CourtWatchPayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<CourtWatchPayload> type() { return TYPE; }
}
