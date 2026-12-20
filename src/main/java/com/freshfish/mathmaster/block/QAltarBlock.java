package com.freshfish.mathmaster.block;

import com.freshfish.mathmaster.ritual.QAltarSummoning;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A two-column sculpture. Left and right are relative to a viewer facing its front. */
public final class QAltarBlock extends Block implements LiquidBlockContainer {
    private static final MapCodec<QAltarBlock> CODEC = simpleCodec(QAltarBlock::new);
    public static final BooleanProperty SUMMONING = BooleanProperty.create("summoning");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public enum Part implements StringRepresentable {
        LOWER_LEFT, LOWER_RIGHT, MIDDLE_LEFT, MIDDLE_RIGHT, UPPER_LEFT, UPPER_RIGHT;

        public int column() { return ordinal() % 2; }
        public int row() { return ordinal() / 2; }
        private Part across() { return PARTS[ordinal() ^ 1]; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    private static final Part[] PARTS = Part.values();

    public QAltarBlock(Properties properties) {
        super(properties.noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH).setValue(PART, Part.LOWER_LEFT).setValue(SUMMONING, false));
    }

    @Override public MapCodec<QAltarBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, SUMMONING);
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        // The ritual entity renders the moving sculpture. Its six cells still reserve the space.
        return state.getValue(SUMMONING) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Rituals are temporary. Recover saved cells even after a reload or a chunk boundary unload.
        if (!state.getValue(SUMMONING)) return;
        if (QAltarSummoning.running(level, anchor(pos, state), state.getValue(FACING))) {
            level.scheduleTick(pos, this, 20);
        } else {
            level.setBlock(pos, state.setValue(SUMMONING, false), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        }
    }

    public static BlockPos cell(BlockPos root, Direction facing, Part part) {
        return root.relative(facing.getCounterClockWise(), part.column()).above(part.row());
    }

    public static BlockPos anchor(BlockPos pos, BlockState state) {
        Part part = state.getValue(PART);
        return pos.relative(state.getValue(FACING).getClockWise(), part.column()).below(part.row());
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockState root = defaultBlockState().setValue(FACING, facing);
        Level level = context.getLevel();
        Player player = context.getPlayer();
        CollisionContext collision = player == null ? CollisionContext.empty() : CollisionContext.of(player);
        for (Part part : PARTS) {
            BlockPos pos = cell(context.getClickedPos(), facing, part);
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.hasChunkAt(pos) || (player != null && !level.mayInteract(player, pos))
                    || !level.getBlockState(pos).canBeReplaced(context)
                    || !level.isUnobstructed(root.setValue(PART, part), pos, collision)) return null;
        }
        return root;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return QAltarShapes.get(state.getValue(PART), state.getValue(FACING));
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        Part part = state.getValue(PART);
        Direction right = state.getValue(FACING).getCounterClockWise();
        Part expected;
        if (direction == (part.column() == 0 ? right : right.getOpposite())) expected = part.across();
        else if (direction == Direction.UP && part.row() < 2) expected = PARTS[part.ordinal() + 2];
        else if (direction == Direction.DOWN && part.row() > 0) expected = PARTS[part.ordinal() - 2];
        else return state;
        // Only the immediate partner matters. Never look up a neighbouring unloaded chunk.
        return neighbour.is(this) && neighbour.getValue(PART) == expected && neighbour.getValue(FACING) == state.getValue(FACING)
                ? state : Blocks.AIR.defaultBlockState();
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer user) {
            QAltarSummoning.summon(server, pos, state, user);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        // Consume just the interaction, never the held item or a second hand action.
        useWithoutItem(state, level, pos, player, hit);
        return level.isClientSide ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
            boolean willHarvest, FluidState fluid) {
        // Only creative removal starts the normal neighbour cascade. All six cells have empty loot.
        return player.isCreative() && super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }

    @Override public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {}

    // Several parts are not full cubes. Water and lava must not replace one and split the statue.
    @Override protected boolean canBeReplaced(BlockState state, Fluid fluid) { return false; }

    @Override public boolean canPlaceLiquid(Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
        return false;
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction facing = state.getValue(FACING);
        Direction reflected = mirror.mirror(facing);
        BlockState result = state.setValue(FACING, reflected);
        return mirror.mirror(facing.getCounterClockWise()) == reflected.getCounterClockWise()
                ? result : result.setValue(PART, state.getValue(PART).across());
    }
}
