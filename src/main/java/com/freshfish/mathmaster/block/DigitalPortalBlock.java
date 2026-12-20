package com.freshfish.mathmaster.block;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.menu.DigitalPortalMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The hall entrance. Old surfaces inside the Digital Dimension are inert. */
public final class DigitalPortalBlock extends HorizontalDirectionalBlock implements LiquidBlockContainer {
    public static final MapCodec<DigitalPortalBlock> CODEC = simpleCodec(DigitalPortalBlock::new);
    private static final VoxelShape NORTH_SOUTH = Block.box(0, 0, 7, 16, 16, 9);
    private static final VoxelShape EAST_WEST = Block.box(7, 0, 0, 9, 16, 16);

    public DigitalPortalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<DigitalPortalBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    private static VoxelShape plane(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? NORTH_SOUTH : EAST_WEST;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return plane(state);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        return player.isCreative() && super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }

    @Override public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {}

    @Override protected boolean canBeReplaced(BlockState state, Fluid fluid) { return false; }

    @Override public boolean canPlaceLiquid(Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
        return false;
    }

    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof ServerPlayer player) || level.dimension().equals(DigitalDimension.LEVEL)
                || !player.isAlive() || player.isSpectator()
                || !player.getBoundingBox().intersects(plane(state).bounds().move(pos))) return;
        long tick = player.getServer().getTickCount();
        long previous = player.getData(ModAttachments.DIGITAL_PORTAL_CONTACT);
        player.setData(ModAttachments.DIGITAL_PORTAL_CONTACT, tick);
        if (tick - previous <= 1) return; // A single surface can touch several blocks at once.
        if (!player.getData(ModAttachments.FOUR_POWER)) {
            player.displayClientMessage(Component.translatable("message.mathmaster.digital_portal.locked"), true);
            return;
        }
        if (player.containerMenu instanceof DigitalPortalMenu) return;
        var gate = ContainerLevelAccess.create(level, pos.immutable());
        player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new DigitalPortalMenu(id, gate),
                Component.translatable("menu.mathmaster.digital_portal.title")));
        if (player.containerMenu instanceof DigitalPortalMenu menu) menu.preload(player);
    }
}
