package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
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

/** Absolute server time of the first cinematic frame. A negative start releases the viewer. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record CityHuskFinalePayload(BlockPos city, Vec3 origin, float yaw, long start) implements CustomPacketPayload {
    public static final int DELAY = 28;
    private static final StreamCodec<FriendlyByteBuf, Vec3> VECTOR =
            StreamCodec.of(FriendlyByteBuf::writeVec3, FriendlyByteBuf::readVec3);
    public static final Type<CityHuskFinalePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "city_husk_finale"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CityHuskFinalePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CityHuskFinalePayload::city,
            VECTOR, CityHuskFinalePayload::origin, ByteBufCodecs.FLOAT, CityHuskFinalePayload::yaw,
            ByteBufCodecs.VAR_LONG, CityHuskFinalePayload::start, CityHuskFinalePayload::new);
    private static volatile Consumer<CityHuskFinalePayload> client = cue -> {};

    public void send(ServerPlayer player) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, this);
        }
    }

    public static void setClientHandler(Consumer<CityHuskFinalePayload> handler) { client = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (cue, context) -> context.enqueueWork(() -> client.accept(cue)));
    }

    @Override public Type<CityHuskFinalePayload> type() { return TYPE; }
}
