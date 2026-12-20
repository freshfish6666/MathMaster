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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only the shard user receives nearby positions. No inventory or table identifiers are sent. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record CityChestScanPayload(int ticks, List<BlockPos> chests) implements CustomPacketPayload {
    public static final Type<CityChestScanPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "city_chest_scan"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CityChestScanPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CityChestScanPayload::ticks,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(30)), CityChestScanPayload::chests,
            CityChestScanPayload::new);
    private static volatile Consumer<CityChestScanPayload> client = scan -> {};

    public static void setClientHandler(Consumer<CityChestScanPayload> handler) { client = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (scan, context) -> context.enqueueWork(() -> client.accept(scan)));
    }

    @Override public Type<CityChestScanPayload> type() { return TYPE; }
}
