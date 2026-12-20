package com.freshfish.mathmaster.block;

import com.freshfish.mathmaster.block.entity.WellSocketBlockEntity;
import com.freshfish.mathmaster.dimension.WellProgress;
import com.freshfish.mathmaster.dimension.WellProjection;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WellSocketBlock extends WellFixtureBlock implements EntityBlock {
    private static final MapCodec<WellSocketBlock> CODEC = simpleCodec(WellSocketBlock::new);
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 8, 16);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<WellProjection> PROJECTION = EnumProperty.create("projection", WellProjection.class);

    public WellSocketBlock(Properties properties) {
        // Match the recessed slab while keeping fluid from replacing the socket.
        super(properties.forceSolidOn());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PROJECTION, WellProjection.EMPTY));
    }

    @Override protected MapCodec<WellSocketBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PROJECTION);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override protected boolean useShapeForLightOcclusion(BlockState state) { return true; }

    @Override
    public WellSocketBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WellSocketBlockEntity(pos, state);
    }

    public static BlockPos center(BlockPos socket, Direction facing) {
        return socket.relative(facing, 13).below(2);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            // Let vanilla try the other hand only if it holds an eligible artifact.
            return WellProjection.of(player.getOffhandItem()) == WellProjection.EMPTY
                    ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                    : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server) interact(server, pos, player, player.getItemInHand(hand));
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) interact(server, pos, player, ItemStack.EMPTY);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private void interact(ServerLevel level, BlockPos pos, Player player, ItemStack stack) {
        if (player.isSpectator() || !player.isAlive()) return;
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) return;
        Direction facing = state.getValue(FACING);
        BlockPos well = center(pos, facing);
        WellProgress progress = WellProgress.get(level);
        WellProjection artifact = WellProjection.of(stack);
        String message;
        if (artifact == WellProjection.EMPTY) {
            message = stack.isEmpty() ? "progress" : "invalid";
        } else {
            message = switch (progress.project(well, facing, artifact)) {
                case DUPLICATE -> "duplicate";
                case OCCUPIED -> "occupied";
                case PROJECTED -> {
                    level.setBlock(pos, state.setValue(PROJECTION, artifact), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
                    level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 1.0F);
                    yield "projected";
                }
            };
        }
        player.displayClientMessage(Component.translatable("message.mathmaster.well_socket." + message, progress.count(well)), true);
    }
}
