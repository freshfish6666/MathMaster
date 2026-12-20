package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A negative voice ends the performance. Negative targets leave that staff empty. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record ValleyMusicPayload(int musician, int voice, long startTick, int first, int second, int third)
        implements CustomPacketPayload {
    public static final Type<ValleyMusicPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "valley_music_box"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ValleyMusicPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ValleyMusicPayload::musician, ByteBufCodecs.INT, ValleyMusicPayload::voice,
            ByteBufCodecs.VAR_LONG, ValleyMusicPayload::startTick, ByteBufCodecs.INT, ValleyMusicPayload::first,
            ByteBufCodecs.INT, ValleyMusicPayload::second, ByteBufCodecs.INT, ValleyMusicPayload::third,
            ValleyMusicPayload::new);
    private static volatile Consumer<ValleyMusicPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<ValleyMusicPayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<ValleyMusicPayload> type() { return TYPE; }
}
