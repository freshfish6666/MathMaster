package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.event.PhotoAbility;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Ordered with vanilla movement. Only a denial needs a reply. */
public record PhotoActionPayload(Action action, float yaw) implements CustomPacketPayload {
    public enum Action { LIFT, DASH, END_DASH }
    public static final Type<PhotoActionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "photo_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PhotoActionPayload> STREAM_CODEC =
            StreamCodec.of((buffer, payload) -> {
                buffer.writeEnum(payload.action);
                if (payload.action == Action.DASH) buffer.writeFloat(payload.yaw);
            }, buffer -> {
                Action action = buffer.readEnum(Action.class);
                return new PhotoActionPayload(action, action == Action.DASH ? buffer.readFloat() : 0);
            });
    private static final Map<ServerPlayer, Long> CORRECTED = new WeakHashMap<>();
    private static volatile Consumer<Boolean> clientHandler = dash -> {};

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playBidirectional(TYPE, STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                switch (payload.action) {
                    case LIFT -> { if (!PhotoAbility.requestLift(player)) correct(player, false); }
                    case DASH -> { if (!PhotoAbility.requestDash(player, payload.yaw)) correct(player, true); }
                    case END_DASH -> PhotoAbility.endDash(player);
                }
            } else {
                clientHandler.accept(payload.action == Action.DASH);
            }
        });
    }

    public static void correct(ServerPlayer player, boolean dash) {
        long now = player.level().getGameTime();
        if (CORRECTED.getOrDefault(player, Long.MIN_VALUE) == now) return;
        CORRECTED.put(player, now);
        // Vanilla waits for acknowledgement before accepting any more predicted movement.
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        PacketDistributor.sendToPlayer(player, new PhotoActionPayload(dash ? Action.DASH : Action.LIFT, 0));
    }

    public static void setClientHandler(Consumer<Boolean> handler) {
        clientHandler = handler;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
