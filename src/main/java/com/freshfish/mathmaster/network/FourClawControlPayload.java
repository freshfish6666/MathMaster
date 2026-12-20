package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record FourClawControlPayload(Vec3 position, boolean gripping, boolean recenter, float yaw, float pitch)
        implements CustomPacketPayload {
    private static final Type<FourClawControlPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_claw_control"));
    private static final StreamCodec<RegistryFriendlyByteBuf, FourClawControlPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVec3(payload.position);
                buf.writeBoolean(payload.gripping);
                buf.writeBoolean(payload.recenter);
                if (payload.recenter) {
                    buf.writeFloat(payload.yaw);
                    buf.writeFloat(payload.pitch);
                }
            },
            buf -> {
                Vec3 position = buf.readVec3();
                boolean gripping = buf.readBoolean();
                boolean recenter = buf.readBoolean();
                return new FourClawControlPayload(position, gripping, recenter,
                        recenter ? buf.readFloat() : 0, recenter ? buf.readFloat() : 0);
            });
    private static volatile Consumer<FourClawControlPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<FourClawControlPayload> handler) { clientHandler = handler; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
