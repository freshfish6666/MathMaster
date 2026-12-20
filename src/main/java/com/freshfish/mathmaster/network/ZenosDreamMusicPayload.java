package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Additional independent channel; one boolean, no changes to existing payload layouts. */
public record ZenosDreamMusicPayload(boolean playing) implements CustomPacketPayload {
    public static final Type<ZenosDreamMusicPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,"zenos_dream_music"));
    public static final StreamCodec<RegistryFriendlyByteBuf,ZenosDreamMusicPayload> STREAM_CODEC = StreamCodec.of(
            (buf,payload)->buf.writeBoolean(payload.playing), buf->new ZenosDreamMusicPayload(buf.readBoolean()));
    private static volatile Consumer<ZenosDreamMusicPayload> handler = payload -> {};
    public static void setClientHandler(Consumer<ZenosDreamMusicPayload> value) { handler=Objects.requireNonNull(value); }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE,STREAM_CODEC,(payload,context)->context.enqueueWork(()->handler.accept(payload)));
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
