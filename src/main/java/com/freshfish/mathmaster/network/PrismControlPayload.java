package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.PrismBeamSkill;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record PrismControlPayload(boolean held) implements CustomPacketPayload {
    public static final Type<PrismControlPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,"prism_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PrismControlPayload> STREAM_CODEC = StreamCodec.of(
            (buf,p) -> buf.writeBoolean(p.held), buf -> new PrismControlPayload(buf.readBoolean()));
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE,STREAM_CODEC,(p,ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                if(p.held) PrismBeamSkill.heartbeat(player); else PrismBeamSkill.cancel(player);
            }
        }));
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}

