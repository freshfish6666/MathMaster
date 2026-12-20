package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Independent phase channel; the existing encounter-music boolean stays unchanged. */
public record ZenosDreamAtmospherePayload(boolean storm, boolean music) implements CustomPacketPayload {
    public static final Type<ZenosDreamAtmospherePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "zenos_dream_atmosphere"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ZenosDreamAtmospherePayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> { buf.writeBoolean(payload.storm); buf.writeBoolean(payload.music); },
            buf -> new ZenosDreamAtmospherePayload(buf.readBoolean(), buf.readBoolean()));
    private static volatile Consumer<ZenosDreamAtmospherePayload> handler = payload -> {};
    public static void setClientHandler(Consumer<ZenosDreamAtmospherePayload> value) { handler = Objects.requireNonNull(value); }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handler.accept(payload)));
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
