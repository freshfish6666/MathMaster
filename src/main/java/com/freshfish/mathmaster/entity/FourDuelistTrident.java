package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Vanilla outbound flight, followed by a harmless recall to the original wielder. */
public final class FourDuelistTrident extends ThrownTrident {
    static final double MAX_TRAVEL = 12;
    private static final double CATCH_RADIUS = .32;
    private FourDuelistEntity wielder;
    private double traveled;
    private int returnTicks;

    public FourDuelistTrident(EntityType<? extends FourDuelistTrident> type, Level level) {
        super(type, level);
        pickup = Pickup.DISALLOWED;
        setSoundEvent(SoundEvents.TRIDENT_HIT_GROUND);
    }

    void launch(FourDuelistEntity owner, Vec3 origin, Vec3 direction) {
        wielder = owner;
        setOwner(owner);
        setPos(origin);
        shoot(direction.x, direction.y, direction.z, 1.6F, 0);
    }

    @Override
    public void tick() {
        if (level().isClientSide) {
            super.tick();
            return;
        }
        if (wielder == null || !wielder.isAlive() || wielder.level() != level() || !wielder.owns(this)) {
            discard();
            return;
        }
        if (isNoPhysics()) {
            recall();
            return;
        }
        Vec3 before = position();
        Vec3 motion = getDeltaMovement();
        double remaining = MAX_TRAVEL - traveled;
        double speed = motion.length();
        if (speed > remaining) {
            motion = motion.scale(remaining / speed);
            setDeltaMovement(motion);
        }
        if (!level().hasChunkAt(BlockPos.containing(before.add(motion)))) {
            beginReturn();
            return;
        }
        super.tick();
        if (isNoPhysics() || isRemoved()) return;
        traveled += before.distanceTo(position());
        if (traveled >= MAX_TRAVEL - 1e-6 || inGround || tickCount >= 40) beginReturn();
    }

    private void beginReturn() {
        if (isNoPhysics()) return;
        inGround = false;
        setNoPhysics(true);
        setDeltaMovement(Vec3.ZERO);
        hasImpulse = true;
        playSound(SoundEvents.TRIDENT_RETURN, .7F, 1);
    }

    private void recall() {
        Vec3 toHand = wielder.tridentHand().subtract(position());
        if (toHand.lengthSqr() <= CATCH_RADIUS * CATCH_RADIUS || returnTicks >= 80) {
            wielder.finishReturn(this);
            discard();
            return;
        }
        double speed = Math.min(.48, .12 + .025 * returnTicks++);
        Vec3 motion = toHand.normalize().scale(Math.min(speed, toHand.length()));
        if (!level().hasChunkAt(BlockPos.containing(position().add(motion)))) {
            wielder.finishReturn(this);
            discard();
            return;
        }
        setDeltaMovement(motion);
        hasImpulse = true;
        super.tick();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target instanceof Player player && super.canHitEntity(player)
                && (wielder == null || wielder.validTarget(player));
    }

    @Override
    protected EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
        if (isNoPhysics()) return null;
        var hit = super.findHitEntity(from, to);
        if (hit == null) return null;
        // Vanilla selects the nearest target but returns its feet position as the hit location.
        var target = hit.getEntity();
        var contact = target.getBoundingBox().inflate(.3F).clip(from, to).orElse(from);
        return new EntityHitResult(target, contact);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (level().isClientSide || isNoPhysics()) return;
        result.getEntity().hurt(damageSources().trident(this, wielder), 6);
        setPos(result.getLocation());
        playSound(SoundEvents.TRIDENT_HIT, .8F, 1);
        beginReturn();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level().isClientSide) return;
        Vec3 normal = Vec3.atLowerCornerOf(result.getDirection().getNormal());
        setPos(result.getLocation().add(normal.scale(.025)));
        beginReturn();
    }

    @Override
    protected void onDeflection(Entity entity, boolean deflectedByPlayer) {
        if (!level().isClientSide) beginReturn();
    }

    @Override
    public void playerTouch(Player player) {
        // The held stack remains owned by the duelist throughout the throw.
    }
}
