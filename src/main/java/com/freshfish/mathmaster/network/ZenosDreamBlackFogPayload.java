package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Separate channel: one signed VarInt elapsed tick (-1 inactive, 0..2880 advancing/stopped). */
public record ZenosDreamBlackFogPayload(int elapsed) implements CustomPacketPayload {
    public static final Type<ZenosDreamBlackFogPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "zenos_dream_black_fog"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ZenosDreamBlackFogPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeVarInt(payload.elapsed), buf -> new ZenosDreamBlackFogPayload(buf.readVarInt()));
    private static volatile Consumer<ZenosDreamBlackFogPayload> handler = payload -> {};
    public static void setClientHandler(Consumer<ZenosDreamBlackFogPayload> value) { handler = Objects.requireNonNull(value); }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> handler.accept(payload)));
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
