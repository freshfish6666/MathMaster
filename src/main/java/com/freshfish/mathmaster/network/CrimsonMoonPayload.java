package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Late viewers reconstruct the entire sky from the original game time. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record CrimsonMoonPayload(long startTick) implements CustomPacketPayload {
    public static final CrimsonMoonPayload STOP = new CrimsonMoonPayload(-1);
    public static final Type<CrimsonMoonPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "crimson_moon_v1"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CrimsonMoonPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_LONG, CrimsonMoonPayload::startTick, CrimsonMoonPayload::new);
    private static volatile Consumer<CrimsonMoonPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<CrimsonMoonPayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<CrimsonMoonPayload> type() { return TYPE; }
}
