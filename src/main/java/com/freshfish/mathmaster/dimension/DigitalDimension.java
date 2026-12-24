package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModBlocks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class DigitalDimension {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "digital_dimension");
    public static final ResourceLocation WASTELAND_BIOME = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "digital_wasteland");
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ID);
    public static final ResourceKey<NoiseGeneratorSettings> NOISE = ResourceKey.create(Registries.NOISE_SETTINGS, ID);
    private static final BlockPos ENTRY_COLUMN = new BlockPos(8, 0, 8);
    private static final BlockPos ARRIVAL = ENTRY_COLUMN.south(2);
    public static final ChunkPos ARRIVAL_CHUNK = new ChunkPos(ARRIVAL);

    private DigitalDimension() {}

    @SubscribeEvent
    public static void onArrival(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (LEVEL.equals(event.getTo()) && event.getEntity() instanceof ServerPlayer player) {
            // getOnPos otherwise reads the previous dimension's support coordinates in the new
            // level on the first movement tick, synchronously generating an unrelated chunk.
            player.mainSupportingBlockPos = Optional.empty();
        }
    }

    static boolean nearArrival(BlockPos pos, int radius) {
        double dx = (double) pos.getX() - ENTRY_COLUMN.getX();
        double dz = (double) pos.getZ() - ENTRY_COLUMN.getZ();
        return dx * dx + dz * dz < radius * radius;
    }

    /** Called after a server-validated confirmation. Arrival never places or replaces blocks. */
    public static void enter(ServerPlayer player, ServerLevel destination, LevelChunk chunk) {
        var landing = prepareArrival(destination, chunk);
        if (landing == null) {
            player.displayClientMessage(Component.translatable("message.mathmaster.digital_portal.unavailable"), true);
            return;
        }
        player.teleportTo(destination, landing.getX() + .5, landing.getY(), landing.getZ() + .5,
                Set.of(), Direction.SOUTH.toYRot(), 0);
        // A travel event may veto the transfer. Leave the player's motion intact in that case.
        if (player.serverLevel() != destination) return;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    @Nullable
    private static BlockPos prepareArrival(ServerLevel level, LevelChunk chunk) {
        // All five candidates are in the same chunk. Never trade safety for an empty spot.
        BlockPos occupied = null;
        for (int offset : new int[]{0, 2, -2, 4, -4}) {
            var column = ARRIVAL.offset(offset, 0, 0);
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    column.getX() & 15, column.getZ() & 15) + 1;
            var feet = column.atY(y);
            if (!canStand(level, feet)) continue;
            var space = new AABB(feet).expandTowards(0, 1, 0);
            if (level.players().stream().noneMatch(other -> other.isAlive() && !other.isSpectator()
                    && other.getBoundingBox().intersects(space))) return feet;
            if (occupied == null) occupied = feet;
        }
        return occupied;
    }

    private static boolean canStand(ServerLevel level, BlockPos feet) {
        var below = feet.below();
        if (level.isOutsideBuildHeight(below) || level.isOutsideBuildHeight(feet.above())
                || !level.getWorldBorder().isWithinBounds(feet)) return false;
        var ground = level.getBlockState(below);
        return !hazardous(ground) && ground.isFaceSturdy(level, below, Direction.UP)
                && clear(level, feet) && clear(level, feet.above());
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return !hazardous(state) && !state.is(ModBlocks.DIGITAL_PORTAL.get())
                && state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean hazardous(BlockState state) {
        return !state.getFluidState().isEmpty() || state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES)
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.POINTED_DRIPSTONE);
    }

    /** Legacy save codec only. The one-way entrance no longer reads or writes a return point. */
    public record ReturnPoint(ResourceLocation dimension, BlockPos feet) {
        public static final Codec<ReturnPoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("dimension").forGetter(ReturnPoint::dimension),
                BlockPos.CODEC.fieldOf("feet").forGetter(ReturnPoint::feet)
        ).apply(instance, ReturnPoint::new));
    }
}
