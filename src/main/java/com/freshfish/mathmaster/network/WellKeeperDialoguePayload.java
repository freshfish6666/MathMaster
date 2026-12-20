package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The server chooses the conversation. Its replies have no gameplay effects. */
public record WellKeeperDialoguePayload(int keeper, boolean complete) implements CustomPacketPayload {
    private static final Type<WellKeeperDialoguePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "well_keeper_dialogue"));
    private static final StreamCodec<RegistryFriendlyByteBuf, WellKeeperDialoguePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WellKeeperDialoguePayload::keeper,
            ByteBufCodecs.BOOL, WellKeeperDialoguePayload::complete,
            WellKeeperDialoguePayload::new);
    private static volatile Consumer<WellKeeperDialoguePayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<WellKeeperDialoguePayload> handler) { clientHandler = handler; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) ->
                context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<WellKeeperDialoguePayload> type() { return TYPE; }
}
