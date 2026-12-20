package com.freshfish.mathmaster.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Four compatible sculpture cells; temporary summoning state lives on a separate ritual entity. */
public final class ZAltarBlock extends Block {
    public static final MapCodec<ZAltarBlock> CODEC = simpleCodec(ZAltarBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public ZAltarBlock(Properties properties) {
        super(properties.noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PART, Part.LOWER_LEFT));
    }

    @Override public MapCodec<ZAltarBlock> codec() { return CODEC; }

    private void activate(BlockState state, Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer)
            com.freshfish.mathmaster.ritual.ZAltarSummoning.begin(server, pos, state, serverPlayer);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        activate(state, level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        activate(state, level, pos, player);
        return level.isClientSide ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    public enum Part implements StringRepresentable {
        LOWER_LEFT(0, 0), LOWER_RIGHT(1, 0), UPPER_LEFT(0, 1), UPPER_RIGHT(1, 1);
        public final int column;
        public final int row;
        Part(int column, int row) { this.column = column; this.row = row; }
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Part at(int column, int row) { return values()[row * 2 + column]; }
    }

    public static BlockPos cell(BlockPos anchor, Direction facing, Part part) {
        return anchor.relative(facing.getClockWise(), part.column).above(part.row);
    }

    public static BlockPos anchor(BlockPos pos, BlockState state) {
        Part part = state.getValue(PART);
        return pos.relative(state.getValue(FACING).getClockWise(), -part.column).below(part.row);
    }

    /** Check every reserved cell, including entities, before changing any block. */
    public boolean canPlaceAll(BlockPlaceContext context, BlockState root) {
        Level level = context.getLevel();
        BlockPos anchor = context.getClickedPos();
        Direction facing = root.getValue(FACING);
        CollisionContext collision = context.getPlayer() == null ? CollisionContext.empty() : CollisionContext.of(context.getPlayer());
        for (Part part : Part.values()) {
            BlockPos pos = cell(anchor, facing, part);
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.hasChunkAt(pos) || !level.getBlockState(pos).canBeReplaced(context)
                    || !level.isUnobstructed(root.setValue(PART, part), pos, collision)) return false;
        }
        return true;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState root = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return canPlaceAll(context, root) ? root : null;
    }

    private boolean complete(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos anchor = anchor(pos, state);
        for (Part part : Part.values()) {
            BlockPos partner = cell(anchor, state.getValue(FACING), part);
            // A boundary load must not erase a valid saved sculpture or force-load its neighbour.
            if (!level.hasChunkAt(partner)) continue;
            BlockState expected = state.setValue(PART, part);
            if (level.getBlockState(partner) != expected) return false;
        }
        return true;
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                               LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Part part = state.getValue(PART);
        Direction across = state.getValue(FACING).getClockWise();
        Direction horizontalPartner = part.column == 0 ? across : across.getOpposite();
        Direction verticalPartner = part.row == 0 ? Direction.UP : Direction.DOWN;
        return (direction == horizontalPartner || direction == verticalPartner) && !complete(state, level, pos)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            BlockPos rootPos = anchor(pos, state);
            for (Part part : Part.values()) {
                BlockPos partner = cell(rootPos, state.getValue(FACING), part);
                if (partner.equals(pos) || !level.hasChunkAt(partner)) continue;
                if (level.getBlockState(partner) == state.setValue(PART, part)) {
                    // Keep the clicked cell for vanilla's tool check/removal. Companion shape
                    // updates must not independently drop the anchor for an inadequate tool.
                    level.setBlock(partner, Blocks.AIR.defaultBlockState(),
                            UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
            BlockEntity blockEntity, ItemStack tool) {
        // The server calls this only after a successful harvest check, once for the clicked cell.
        super.playerDestroy(level, player, pos, state.setValue(PART, Part.LOWER_LEFT), blockEntity, tool);
    }

    @Override public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (level instanceof Level actual && !actual.isClientSide) {
            BlockPos rootPos = anchor(pos, state);
            for (Part part : Part.values()) {
                BlockPos cell = cell(rootPos, state.getValue(FACING), part);
                if (!actual.hasChunkAt(cell)) continue;
                // All cells are now gone; publish the deferred companion updates without loot.
                actual.getBlockState(cell).updateNeighbourShapes(actual, cell, UPDATE_ALL);
                actual.updateNeighborsAt(cell, this);
            }
        }
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ZAltarShapes.get(state.getValue(PART), state.getValue(FACING));
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction facing = state.getValue(FACING);
        Direction reflected = mirror.mirror(facing);
        Part part = state.getValue(PART);
        // Mirroring the width reverses cell ownership as well as the facing direction.
        if (mirror.mirror(facing.getClockWise()) != reflected.getClockWise()) part = Part.at(1 - part.column, part.row);
        return state.setValue(FACING, reflected).setValue(PART, part);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }
}
