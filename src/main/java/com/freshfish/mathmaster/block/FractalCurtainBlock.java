package com.freshfish.mathmaster.block;

import com.freshfish.mathmaster.block.entity.FractalCurtainBlockEntity;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FractalCurtainBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape ACROSS_X = box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape ACROSS_Z = box(6, 0, 0, 10, 16, 16);
    private final WeakHashMap<ServerPlayer, Long> lastTravel = new WeakHashMap<>();

    public FractalCurtainBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ACROSS_X : ACROSS_Z;
    }

    @Override
    public FractalCurtainBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FractalCurtainBlockEntity(pos, state);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof ServerPlayer player && level instanceof ServerLevel serverLevel
                && player.getBoundingBox().intersects(state.getShape(level, pos).bounds().move(pos))) {
            tryTravel(serverLevel, pos, player);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.dimension().equals(DigitalDimension.LEVEL) || player.isSpectator() || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer
                && !tryTravel(serverLevel, pos, serverPlayer)) {
            player.displayClientMessage(Component.translatable("message.mathmaster.fractal_curtain.unavailable"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private boolean tryTravel(ServerLevel level, BlockPos pos, ServerPlayer player) {
        if (!level.dimension().equals(DigitalDimension.LEVEL) || player.isSpectator()
                || player.isPassenger() || !player.isAlive()) return false;
        if (lastTravel.getOrDefault(player, Long.MIN_VALUE) == level.getGameTime()) return true;
        if (!(level.getBlockEntity(pos) instanceof FractalCurtainBlockEntity curtain) || curtain.link() == null) return false;
        var link = curtain.link();
        if (link.origin().equals(link.target()) || !level.getWorldBorder().isWithinBounds(link.target())
                || level.isOutsideBuildHeight(link.target())) return false;

        // A pair may span several chunks. Resolve only its recorded destination.
        level.getChunkAt(link.target());
        var destination = level.getBlockState(link.target());
        if (!destination.is(this) || !(level.getBlockEntity(link.target()) instanceof FractalCurtainBlockEntity target)
                || target.link() == null || !target.link().target().equals(link.origin())
                || !target.link().origin().equals(link.target())) return false;

        var front = destination.getValue(FACING);
        var feet = link.target().relative(front, 2);
        if (!canStand(level, feet)) return false;

        lastTravel.put(player, level.getGameTime());
        var arrival = Vec3.atBottomCenterOf(feet);
        if (player.teleportTo(level, arrival.x, arrival.y, arrival.z, Set.of(), front.toYRot(), player.getXRot())) {
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            return true;
        }
        lastTravel.remove(player);
        return false;
    }

    private boolean canStand(ServerLevel level, BlockPos feet) {
        return !level.isOutsideBuildHeight(feet.below()) && !level.isOutsideBuildHeight(feet.above())
                && level.getWorldBorder().isWithinBounds(feet)
                && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                && open(level, feet) && open(level, feet.above());
    }

    private boolean open(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return !state.is(this) && state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }
}
