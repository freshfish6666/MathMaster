package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One-shot presentation cue sent only when the black fog first starts. */
public record ZenosDreamRunWarningPayload() implements CustomPacketPayload {
    public static final Type<ZenosDreamRunWarningPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "zenos_dream_run_warning"));
    public static final ZenosDreamRunWarningPayload INSTANCE = new ZenosDreamRunWarningPayload();
    private static final StreamCodec<RegistryFriendlyByteBuf, ZenosDreamRunWarningPayload> CODEC =
            StreamCodec.unit(INSTANCE);
    private static volatile Consumer<ZenosDreamRunWarningPayload> handler = payload -> {};

    public static void setClientHandler(Consumer<ZenosDreamRunWarningPayload> clientHandler) { handler = clientHandler; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> handler.accept(payload)));
    }

    @Override public Type<ZenosDreamRunWarningPayload> type() { return TYPE; }
}
