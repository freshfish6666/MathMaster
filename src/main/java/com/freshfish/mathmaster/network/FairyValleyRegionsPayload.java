package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public record FairyValleyRegionsPayload(int phase, List<Long> unveiled) implements CustomPacketPayload {
    public static final Type<FairyValleyRegionsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fairy_valley_regions"));
    private static final StreamCodec<RegistryFriendlyByteBuf, FairyValleyRegionsPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, FairyValleyRegionsPayload::phase,
                    ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(25)), FairyValleyRegionsPayload::unveiled,
                    FairyValleyRegionsPayload::new);
    private static Consumer<FairyValleyRegionsPayload> client = payload -> {};

    public static void setClientHandler(Consumer<FairyValleyRegionsPayload> handler) { client = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> client.accept(payload)));
    }

    @Override public Type<FairyValleyRegionsPayload> type() { return TYPE; }
}
