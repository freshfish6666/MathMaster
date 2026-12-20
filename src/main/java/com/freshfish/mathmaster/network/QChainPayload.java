package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.event.QChain;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The anchor is in world coordinates for blocks and in local coordinates for a moving target. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record QChainPayload(int owner, int target, Vec3 anchor, long start, int flight, boolean offhand, Phase phase)
        implements CustomPacketPayload {
    public enum Phase { CAST, LATCH, REEL }
    public static final Type<QChainPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "q_chain"));
    public static final StreamCodec<RegistryFriendlyByteBuf, QChainPayload> CODEC = StreamCodec.of((buf, packet) -> {
        buf.writeVarInt(packet.owner);
        buf.writeVarInt(packet.target);
        buf.writeVec3(packet.anchor);
        buf.writeVarLong(packet.start);
        buf.writeVarInt(packet.flight);
        buf.writeBoolean(packet.offhand);
        buf.writeEnum(packet.phase);
    }, buf -> new QChainPayload(buf.readVarInt(), buf.readVarInt(), buf.readVec3(), buf.readVarLong(),
            buf.readVarInt(), buf.readBoolean(), buf.readEnum(Phase.class)));

    // A normal use packet is rejected by vanilla once the pull has started its item cooldown.
    public record Release(long start) implements CustomPacketPayload {
        public static final Type<Release> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "q_chain_release"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Release> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_LONG, Release::start, Release::new);
        @Override public Type<Release> type() { return TYPE; }
    }

    private static volatile Consumer<QChainPayload> client = packet -> {};

    public static void setClientHandler(Consumer<QChainPayload> handler) { client = handler; }

    public void send(ServerPlayer viewer) {
        if (viewer.connection != null && viewer.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(viewer, this);
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional()
                .playToClient(TYPE, CODEC, (packet, context) -> context.enqueueWork(() -> client.accept(packet)))
                .playToServer(Release.TYPE, Release.CODEC, (packet, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) QChain.release(player, packet.start);
                }));
    }

    @Override public Type<QChainPayload> type() { return TYPE; }
}
