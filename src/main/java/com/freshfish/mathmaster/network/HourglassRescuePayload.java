package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only the rescued player sees the activation animation. No client input affects a return. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record HourglassRescuePayload() implements CustomPacketPayload {
    public static final HourglassRescuePayload INSTANCE = new HourglassRescuePayload();
    public static final Type<HourglassRescuePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "hourglass_rescue"));
    private static Runnable animate = () -> {};

    public static void setClientHandler(Runnable handler) { animate = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, StreamCodec.<RegistryFriendlyByteBuf, HourglassRescuePayload>unit(INSTANCE),
                (payload, context) -> context.enqueueWork(animate));
    }

    @Override public Type<HourglassRescuePayload> type() { return TYPE; }
}
