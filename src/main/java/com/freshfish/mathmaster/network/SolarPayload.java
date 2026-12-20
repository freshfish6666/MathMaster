package com.freshfish.mathmaster.network;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.SolarPattern;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Optional extension of a ZenithPayload. Only nearby observers get world-space marks. */
@EventBusSubscriber(modid = MathMaster.MODID)
public record SolarPayload(long startTick, SolarPattern pattern, List<Mark> marks, List<Loft> lofts) implements CustomPacketPayload {
    /** tick is the impact age. direction points from the impact back toward its source. */
    public record Mark(int tick, int index, Vec3 point, Vec3 direction, float radius, boolean meteor) {}
    public record Loft(int tick, int index, Vec3 origin, Vec3 direction) {}

    public SolarPayload(long startTick, SolarPattern pattern, List<Mark> marks) {
        this(startTick, pattern, marks, List.of());
    }

    public SolarPayload {
        marks = List.copyOf(marks);
        lofts = List.copyOf(lofts);
    }

    public static final Type<SolarPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "solar_v2"));
    private static final StreamCodec<FriendlyByteBuf, Vec3> VECTOR =
            StreamCodec.of(FriendlyByteBuf::writeVec3, FriendlyByteBuf::readVec3);
    private static final StreamCodec<FriendlyByteBuf, Mark> MARK = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Mark::tick, ByteBufCodecs.VAR_INT, Mark::index,
            VECTOR, Mark::point, VECTOR, Mark::direction, ByteBufCodecs.FLOAT, Mark::radius,
            ByteBufCodecs.BOOL, Mark::meteor, Mark::new);
    private static final StreamCodec<FriendlyByteBuf, Loft> LOFT = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Loft::tick, ByteBufCodecs.VAR_INT, Loft::index,
            VECTOR, Loft::origin, VECTOR, Loft::direction, Loft::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, SolarPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, SolarPayload::startTick,
            ByteBufCodecs.stringUtf8(16).map(SolarPattern::valueOf, SolarPattern::name), SolarPayload::pattern,
            // Two overlapping waves of 16 rocks, the active beam and trailing effects.
            MARK.apply(ByteBufCodecs.list(40)), SolarPayload::marks,
            LOFT.apply(ByteBufCodecs.list(3)), SolarPayload::lofts, SolarPayload::new);
    private static volatile Consumer<SolarPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<SolarPayload> handler) { clientHandler = handler; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload)));
    }

    @Override public Type<SolarPayload> type() { return TYPE; }
}
