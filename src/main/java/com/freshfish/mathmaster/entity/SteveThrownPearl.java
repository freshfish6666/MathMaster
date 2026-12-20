package com.freshfish.mathmaster.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class SteveThrownPearl extends ThrowableItemProjectile {
    private static final int MAX_AGE = 40;

    public SteveThrownPearl(EntityType<? extends SteveThrownPearl> type, Level level) {
        super(type, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.ENDER_PEARL;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return !(entity instanceof SteveEntity) && super.canHitEntity(entity);
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel level
                && (!(getOwner() instanceof SteveEntity steve) || !steve.isAlive() || steve.isNoAi()
                        || !steve.isPhaseTwo() || steve.level() != level || tickCount >= MAX_AGE
                        || !StevePearlTrajectory.loadedBetween(level, position(), position().add(getDeltaMovement())))) {
            discard();
            return;
        }
        super.tick();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel level) {
            Vec3 point = result.getLocation();
            level.sendParticles(ParticleTypes.PORTAL, point.x, point.y + .18, point.z,
                    24, .32, .40, .32, .25);
            if (getOwner() instanceof SteveEntity steve) {
                steve.pearlUse().land(this, result);
            }
            discard();
        }
    }
}
