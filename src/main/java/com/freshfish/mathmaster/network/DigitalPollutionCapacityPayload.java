package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Shares the player's saved capacity without changing the meter or mirror packet formats. */
public record DigitalPollutionCapacityPayload(int capacity) implements CustomPacketPayload {
    public static final Type<DigitalPollutionCapacityPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "digital_pollution_capacity"));
    private static final StreamCodec<RegistryFriendlyByteBuf, DigitalPollutionCapacityPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, DigitalPollutionCapacityPayload::capacity,
                    DigitalPollutionCapacityPayload::new);
    private static volatile Consumer<DigitalPollutionCapacityPayload> handler = payload -> {};

    public static void setClientHandler(Consumer<DigitalPollutionCapacityPayload> clientHandler) {
        handler = clientHandler;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> handler.accept(payload)));
    }

    public static void sync(ServerPlayer player, int capacity) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, new DigitalPollutionCapacityPayload(capacity));
        }
    }

    @Override
    public Type<DigitalPollutionCapacityPayload> type() {
        return TYPE;
    }
}
