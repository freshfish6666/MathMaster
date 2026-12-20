package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalMusicArea;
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
public record DigitalMusicAreaPayload(DigitalMusicArea area) implements CustomPacketPayload {
    public static final Type<DigitalMusicAreaPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "digital_music_area"));
    private static final StreamCodec<RegistryFriendlyByteBuf, DigitalMusicAreaPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, value -> value.area.ordinal(),
                    id -> new DigitalMusicAreaPayload(DigitalMusicArea.byId(id)));
    private static Consumer<DigitalMusicArea> client = area -> {};

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> client.accept(payload.area)));
    }

    public static void setClientHandler(Consumer<DigitalMusicArea> handler) { client = handler; }

    @Override public Type<DigitalMusicAreaPayload> type() { return TYPE; }
}
