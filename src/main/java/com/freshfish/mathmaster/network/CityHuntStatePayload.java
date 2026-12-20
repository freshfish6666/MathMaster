package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.List;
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

/** City-wide music and the remaining fixed chest positions, independent of entity tracking. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record CityHuntStatePayload(BlockPos city, boolean hunting, List<BlockPos> gold) implements CustomPacketPayload {
    public static final Type<CityHuntStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "city_hunt_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CityHuntStatePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CityHuntStatePayload::city,
            ByteBufCodecs.BOOL, CityHuntStatePayload::hunting,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(11)), CityHuntStatePayload::gold, CityHuntStatePayload::new);
    private static volatile Consumer<CityHuntStatePayload> client = cue -> {};

    public void send(ServerPlayer player) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, this);
        }
    }

    public static void setClientHandler(Consumer<CityHuntStatePayload> handler) { client = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (cue, context) -> context.enqueueWork(() -> client.accept(cue)));
    }

    @Override public Type<CityHuntStatePayload> type() { return TYPE; }
}
