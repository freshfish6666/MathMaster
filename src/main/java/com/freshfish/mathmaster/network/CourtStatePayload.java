package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.worldgen.CourtLayout;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Shared round mask and active station, personal focus. Only the server selects the next station. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record CourtStatePayload(boolean sky, Optional<CourtLayout> court, int solved, int station, int ticks,
                                int rewards) implements CustomPacketPayload {
    public static final Type<CourtStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "court_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CourtStatePayload> CODEC = StreamCodec.of(
            (buf, state) -> {
                buf.writeBoolean(state.sky);
                buf.writeBoolean(state.court.isPresent());
                if (state.court.isPresent()) {
                    var layout = state.court.get();
                    buf.writeBlockPos(layout.origin());
                    buf.writeEnum(layout.rotation());
                    buf.writeByte(state.solved);
                    buf.writeByte(state.station);
                    buf.writeByte(state.ticks);
                    buf.writeByte(state.rewards);
                }
            }, buf -> {
                boolean sky = buf.readBoolean();
                if (!buf.readBoolean()) return outside(sky);
                var layout = new CourtLayout(buf.readBlockPos(), buf.readEnum(Rotation.class));
                return new CourtStatePayload(sky, Optional.of(layout), buf.readUnsignedByte(),
                        buf.readByte(), buf.readUnsignedByte(), buf.readUnsignedByte());
            });

    public static CourtStatePayload outside(boolean sky) {
        return new CourtStatePayload(sky, Optional.empty(), 0, -1, 0, 0);
    }

    private static volatile Consumer<CourtStatePayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<CourtStatePayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<CourtStatePayload> type() { return TYPE; }
}
