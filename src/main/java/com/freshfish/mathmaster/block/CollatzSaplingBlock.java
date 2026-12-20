package com.freshfish.mathmaster.block;

import com.mojang.serialization.MapCodec;
import com.freshfish.mathmaster.tree.CollatzTreeSavedData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** A dormant sapling stores its origin and one-time proximity trigger in the block state. */
public final class CollatzSaplingBlock extends BushBlock {
    public static final MapCodec<CollatzSaplingBlock> CODEC = simpleCodec(CollatzSaplingBlock::new);
    public static final BooleanProperty NATURAL = BooleanProperty.create("natural");
    public static final BooleanProperty AWAKE = BooleanProperty.create("awake");
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 12, 14);

    public CollatzSaplingBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(NATURAL, false).setValue(AWAKE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(NATURAL, AWAKE);
    }

    @Override
    protected MapCodec<CollatzSaplingBlock> codec() {
        return CODEC;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable("tooltip.mathmaster.collatz_sapling.warning")
                .withStyle(ChatFormatting.RED));
    }

    public static boolean dormant(BlockState state) {
        return state.getBlock() instanceof CollatzSaplingBlock && !state.getValue(AWAKE);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer player
                && !player.isFakePlayer() && !state.getValue(NATURAL) && level.getBlockState(pos).is(this)) {
            CollatzTreeSavedData.get(server).recordPlanter(pos, player.getUUID());
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean piston) {
        if (level instanceof ServerLevel server && !replacement.is(this) && !state.getValue(NATURAL)) {
            CollatzTreeSavedData.get(server).forgetPlanter(pos);
        }
        super.onRemove(state, level, pos, replacement, piston);
    }

    public static void wake(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.setBlock(pos, state.setValue(AWAKE, true), Block.UPDATE_CLIENTS)) {
            level.scheduleTick(pos, state.getBlock(), 40);
        }
    }

    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (state.getValue(AWAKE)) com.freshfish.mathmaster.tree.CollatzTreeGrowth.root(level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }
}
