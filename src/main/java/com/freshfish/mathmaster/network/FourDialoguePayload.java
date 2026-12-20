package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourEntity;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record FourDialoguePayload(int guardian, UUID token, int revision, String node) implements CustomPacketPayload {
    private static final int NODE_LIMIT = 48;
    public static final Type<FourDialoguePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_dialogue"));
    private static final StreamCodec<RegistryFriendlyByteBuf, FourDialoguePayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.guardian);
                buffer.writeUUID(payload.token);
                buffer.writeVarInt(payload.revision);
                buffer.writeUtf(payload.node, NODE_LIMIT);
            },
            buffer -> new FourDialoguePayload(buffer.readVarInt(), buffer.readUUID(),
                    buffer.readVarInt(), buffer.readUtf(NODE_LIMIT)));
    private static volatile Consumer<FourDialoguePayload> clientHandler = payload -> {};

    public record Select(int guardian, UUID token, int revision, String node, int choice) implements CustomPacketPayload {
        public static final int CLOSE = -2;
        private static final Type<Select> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_dialogue_select"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Select> CODEC = StreamCodec.of(
                (buffer, payload) -> {
                    buffer.writeVarInt(payload.guardian);
                    buffer.writeUUID(payload.token);
                    buffer.writeVarInt(payload.revision);
                    buffer.writeUtf(payload.node, NODE_LIMIT);
                    buffer.writeVarInt(payload.choice);
                },
                buffer -> new Select(buffer.readVarInt(), buffer.readUUID(), buffer.readVarInt(),
                        buffer.readUtf(NODE_LIMIT), buffer.readVarInt()));

        @Override public Type<Select> type() { return TYPE; }
    }

    public static void setClientHandler(Consumer<FourDialoguePayload> handler) { clientHandler = handler; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(TYPE, CODEC, (payload, context) ->
                        context.enqueueWork(() -> clientHandler.accept(payload)))
                .playToServer(Select.TYPE, Select.CODEC, (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.serverLevel().getEntity(payload.guardian()) instanceof FourEntity four) {
                        four.handleHallDialogue(player, payload);
                    }
                }));
    }

    @Override public Type<FourDialoguePayload> type() { return TYPE; }
}
