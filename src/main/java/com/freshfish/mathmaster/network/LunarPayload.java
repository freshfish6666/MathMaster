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

/** Moonfall has a shared clock and no gaze target. A heartbeat never restarts the show. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record LunarPayload(long startTick) implements CustomPacketPayload {
    public static final LunarPayload STOP = new LunarPayload(-1);
    public static final Type<LunarPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "lunar_v1"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LunarPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_LONG, LunarPayload::startTick, LunarPayload::new);
    private static volatile Consumer<LunarPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<LunarPayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<LunarPayload> type() { return TYPE; }
}
