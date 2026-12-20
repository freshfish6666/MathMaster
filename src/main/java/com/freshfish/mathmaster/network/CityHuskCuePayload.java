package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One-shot cues for players in the city, including those outside the husk's tracking range. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record CityHuskCuePayload(BlockPos center, int stage) implements CustomPacketPayload {
    public static final Type<CityHuskCuePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "city_husk_cue"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CityHuskCuePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CityHuskCuePayload::center,
            ByteBufCodecs.VAR_INT, CityHuskCuePayload::stage, CityHuskCuePayload::new);
    private static volatile Consumer<CityHuskCuePayload> client = cue -> {};

    public static void send(ServerPlayer player, BlockPos center, int stage) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, new CityHuskCuePayload(center.immutable(), stage));
        }
    }

    public static void setClientHandler(Consumer<CityHuskCuePayload> handler) { client = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (cue, context) -> context.enqueueWork(() -> client.accept(cue)));
    }

    @Override public Type<CityHuskCuePayload> type() { return TYPE; }
}
