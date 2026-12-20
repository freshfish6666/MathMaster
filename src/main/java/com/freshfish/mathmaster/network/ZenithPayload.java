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

/** Shared solar gaze. Only observers already tracking the target can see its exact position. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record ZenithPayload(long startTick, int targetId, boolean visible) implements CustomPacketPayload {
    public static final ZenithPayload STOP = new ZenithPayload(-1, -1, false);
    public static final Type<ZenithPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "zenith"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ZenithPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, ZenithPayload::startTick,
            ByteBufCodecs.VAR_INT, ZenithPayload::targetId,
            ByteBufCodecs.BOOL, ZenithPayload::visible, ZenithPayload::new);
    private static volatile Consumer<ZenithPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<ZenithPayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<ZenithPayload> type() { return TYPE; }
}
