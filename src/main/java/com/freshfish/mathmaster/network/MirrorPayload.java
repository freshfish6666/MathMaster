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

/** Each observer receives the sky clock and their own onset time. No skin, pose or inventory data. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record MirrorPayload(long startTick, long since) implements CustomPacketPayload {
    public static final MirrorPayload STOP = new MirrorPayload(-1, -1);
    public static final Type<MirrorPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "moon_mirror_v1"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MirrorPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, MirrorPayload::startTick, ByteBufCodecs.VAR_LONG, MirrorPayload::since,
            MirrorPayload::new);
    private static volatile Consumer<MirrorPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<MirrorPayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<MirrorPayload> type() { return TYPE; }
}
