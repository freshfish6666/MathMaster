package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record PrismBeamStatePayload(int entityId, int phase, int ticks, Vec3 origin, Vec3 direction, double length)
        implements CustomPacketPayload {
    public static final Type<PrismBeamStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,"prism_beam_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PrismBeamStatePayload> STREAM_CODEC = StreamCodec.of(
        (b,p) -> { b.writeVarInt(p.entityId); b.writeVarInt(p.phase); b.writeVarInt(p.ticks);
            b.writeDouble(p.origin.x); b.writeDouble(p.origin.y); b.writeDouble(p.origin.z);
            b.writeDouble(p.direction.x); b.writeDouble(p.direction.y); b.writeDouble(p.direction.z); b.writeDouble(p.length); },
        b -> new PrismBeamStatePayload(b.readVarInt(),b.readVarInt(),b.readVarInt(),
            new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readDouble()));
    private static volatile Consumer<PrismBeamStatePayload> clientHandler = p -> {};
    public static void setClientHandler(Consumer<PrismBeamStatePayload> handler) { clientHandler = Objects.requireNonNull(handler); }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE,STREAM_CODEC,(p,ctx) -> ctx.enqueueWork(() -> clientHandler.accept(p)));
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}

