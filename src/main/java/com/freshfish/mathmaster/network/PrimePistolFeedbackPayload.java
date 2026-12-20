package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Accepted actions only: never sends the counter, next prime, damage or readiness. */
public record PrimePistolFeedbackPayload(byte action, int slot) implements CustomPacketPayload {
    public static final byte COUNT = 0, FIRE = 1, RESET = 2;
    public static final Type<PrimePistolFeedbackPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "prime_pistol_feedback"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PrimePistolFeedbackPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeByte(p.action); buf.writeByte(p.slot); },
            buf -> new PrimePistolFeedbackPayload(buf.readByte(), buf.readUnsignedByte()));
    private static volatile Consumer<PrimePistolFeedbackPayload> clientHandler = p -> {};
    public static void setClientHandler(Consumer<PrimePistolFeedbackPayload> handler) {
        clientHandler = Objects.requireNonNull(handler);
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> clientHandler.accept(p)));
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
