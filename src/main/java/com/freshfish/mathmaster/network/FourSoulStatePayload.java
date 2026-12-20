package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record FourSoulStatePayload(int playerId, byte action, int remaining, Vec3 origin, Vec3 offset, float yaw)
        implements CustomPacketPayload {
    public static final byte SEPARATE = 0, EXTEND = 1, RETURN = 2;
    public static final Type<FourSoulStatePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_soul_state"));
    private static final StreamCodec<RegistryFriendlyByteBuf, FourSoulStatePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.playerId);
                buf.writeByte(p.action);
                buf.writeByte(p.remaining);
                buf.writeDouble(p.origin.x);
                buf.writeDouble(p.origin.y);
                buf.writeDouble(p.origin.z);
                buf.writeDouble(p.offset.x);
                buf.writeDouble(p.offset.y);
                buf.writeDouble(p.offset.z);
                buf.writeFloat(p.yaw);
            },
            buf -> new FourSoulStatePayload(buf.readVarInt(), buf.readByte(), buf.readUnsignedByte(),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat()));
    private static volatile Consumer<FourSoulStatePayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<FourSoulStatePayload> handler) { clientHandler = handler; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<FourSoulStatePayload> type() { return TYPE; }
}
