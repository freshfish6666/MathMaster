package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public final class SteveDispenserArrow extends Arrow {
    static final float LAUNCH_SPEED = 2.35F;
    private static final float BASE_DAMAGE = 6;
    private static final int MAX_FLIGHT_TICKS = 40;

    public SteveDispenserArrow(EntityType<? extends SteveDispenserArrow> type, Level level) {
        super(type, level);
        pickup = Pickup.DISALLOWED;
    }

    static boolean fire(ServerLevel level, SteveEntity steve, Vec3 origin, Vec3 direction) {
        var arrow = new SteveDispenserArrow(ModEntities.STEVE_DISPENSER_ARROW.get(), level);
        arrow.setOwner(steve);
        arrow.setPos(origin);
        arrow.shoot(direction.x, direction.y, direction.z, LAUNCH_SPEED, 0);
        return level.addFreshEntity(arrow);
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel level) {
            Vec3 end = position().add(getDeltaMovement());
            if (!(getOwner() instanceof SteveEntity steve) || !steve.isAlive() || steve.isNoAi() || !steve.isPhaseTwo()
                    || steve.level() != level || tickCount > MAX_FLIGHT_TICKS
                    || !level.isInWorldBounds(BlockPos.containing(end))
                    || !StevePearlTrajectory.loadedBetween(level, position(), end)) {
                discard();
                return;
            }
        }
        super.tick();
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity instanceof ServerPlayer player && player.isAlive() && !player.isRemoved()
                && getOwner() instanceof SteveEntity steve && steve.canAttack(player) && super.canHitEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        float speed = (float) getDeltaMovement().length();
        if (speed > 1.0E-5F) {
            // Vanilla rounds speed times base damage up. Pick the middle of the interval for six.
            setBaseDamage((BASE_DAMAGE - .5) / speed);
            super.onHitEntity(hit);
        }
        discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        if (!(level() instanceof ServerLevel level)) {
            super.onHitBlock(hit);
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (!(getOwner() instanceof SteveEntity steve) || !breakImpactBlock(level, steve, pos)) {
            Vec3 point = hit.getLocation();
            level.playSound(null, point.x, point.y, point.z, SoundEvents.ARROW_HIT, getSoundSource(), .55F, 1.08F);
        }
        discard();
    }

    private boolean breakImpactBlock(ServerLevel level, SteveEntity steve, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !SteveEntity.isInForest(level, pos)
                || !level.getGameRules().getBoolean(GameRules.RULE_PROJECTILESCANBREAKBLOCKS)
                || !EventHooks.canEntityGrief(level, steve)) {
            return false;
        }
        var state = level.getBlockState(pos);
        return !state.isAir() && !(state.getBlock() instanceof GameMasterBlock)
                && state.getDestroySpeed(level, pos) >= 0 && state.canEntityDestroy(level, pos, steve)
                && EventHooks.onEntityDestroyBlock(steve, pos, state) && level.getBlockState(pos) == state
                && level.destroyBlock(pos, true, steve);
    }
}
