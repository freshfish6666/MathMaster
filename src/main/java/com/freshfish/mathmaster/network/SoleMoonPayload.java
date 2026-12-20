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

/** Older clients never mistake this sky for Moonfall or change their own gravity. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record SoleMoonPayload(long startTick) implements CustomPacketPayload {
    public static final SoleMoonPayload STOP = new SoleMoonPayload(-1);
    public static final Type<SoleMoonPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "sole_moon_v1"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SoleMoonPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_LONG, SoleMoonPayload::startTick, SoleMoonPayload::new);
    private static volatile Consumer<SoleMoonPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<SoleMoonPayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<SoleMoonPayload> type() { return TYPE; }
}
