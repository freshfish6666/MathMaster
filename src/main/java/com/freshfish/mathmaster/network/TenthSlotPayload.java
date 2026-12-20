package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The client only animates an already-confirmed pair of melee hits. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record TenthSlotPayload(int playerId, int targetId, ItemStack weapon, int swing, Vec3 origin,
                               float yaw, long startTick) implements CustomPacketPayload {
    public static final Type<TenthSlotPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "tenth_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TenthSlotPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.playerId);
                buf.writeVarInt(p.targetId);
                ItemStack.STREAM_CODEC.encode(buf, p.weapon);
                buf.writeByte(p.swing);
                buf.writeVec3(p.origin);
                buf.writeFloat(p.yaw);
                buf.writeVarLong(p.startTick);
            },
            buf -> new TenthSlotPayload(buf.readVarInt(), buf.readVarInt(), ItemStack.STREAM_CODEC.decode(buf),
                    buf.readUnsignedByte(), buf.readVec3(), buf.readFloat(), buf.readVarLong()));
    private static volatile Consumer<TenthSlotPayload> client = payload -> {};

    public void send(ServerPlayer wearer) {
        for (var viewer : wearer.serverLevel().players()) {
            if (viewer.connection != null && viewer.connection.hasChannel(TYPE)
                    && (viewer == wearer || viewer.distanceToSqr(wearer) <= 64 * 64)) {
                PacketDistributor.sendToPlayer(viewer, this);
            }
        }
    }

    public static void setClientHandler(Consumer<TenthSlotPayload> handler) { client = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> client.accept(payload)));
    }

    @Override public Type<TenthSlotPayload> type() { return TYPE; }
}
