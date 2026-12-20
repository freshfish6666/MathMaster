package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.event.PrimePistolHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only input and aim travel to the server; count, readiness and damage never come from the client. */
public record PrimePistolInputPayload(byte action, int slot, float yaw, float pitch) implements CustomPacketPayload {
    public static final byte COUNT = 0, FIRE = 1;
    public static final Type<PrimePistolInputPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "prime_pistol_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PrimePistolInputPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeByte(p.action); buf.writeByte(p.slot); buf.writeFloat(p.yaw); buf.writeFloat(p.pitch); },
            buf -> new PrimePistolInputPayload(buf.readByte(), buf.readUnsignedByte(), buf.readFloat(), buf.readFloat()));
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, STREAM_CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) PrimePistolHandler.INSTANCE.input(player, p);
        }));
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
