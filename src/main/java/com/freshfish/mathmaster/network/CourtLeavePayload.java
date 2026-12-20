package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.CourtAudience;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The sender may only release their own current session. There is no request to enter. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record CourtLeavePayload(BlockPos origin, long startTick) implements CustomPacketPayload {
    public static final Type<CourtLeavePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "court_leave"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CourtLeavePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CourtLeavePayload::origin,
            ByteBufCodecs.VAR_LONG, CourtLeavePayload::startTick, CourtLeavePayload::new);

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) CourtAudience.leave(player, payload);
        });
    }

    @Override public Type<CourtLeavePayload> type() { return TYPE; }
}
