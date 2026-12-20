package com.freshfish.mathmaster.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.damagesource.DamageSource;
import com.freshfish.mathmaster.dimension.ZenosDream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.List;

/** A stationary, raft-sized amalgam whose broad back acts as a living platform. */
public final class FiveEntity extends Monster {
    public static final float HITBOX_WIDTH = 50.0F;
    public static final float HITBOX_HEIGHT = 3.0F;
    public static final double PLATFORM_HALF_SIZE = FiveBackSurface.HALF_SIZE;
    public static final double PLATFORM_HEIGHT = FiveBackSurface.HEIGHT;
    public static final UUID DREAM_UUID = UUID.nameUUIDFromBytes("mathmaster:zenos_dream_five".getBytes(StandardCharsets.UTF_8));
    public static final Vec3 DREAM_POSITION = new Vec3(27,-2,0);
    // North in native entity coordinates; renderer compensates the model's original +X head axis.
    public static final float DREAM_YAW = 180;

    private double anchorX;
    private double anchorZ;
    private double anchorY;
    private boolean anchorReady;

    public FiveEntity(EntityType<? extends FiveEntity> type, Level level) {
        super(type, level);
        setCanPickUpLoot(false);
        xpReward = 0;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 500.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        // Number 5 is terrain-like: it neither wanders nor chooses a target.
    }

    @Override
    public void tick() {
        if (isDreamAnchor()) {
            anchorX = DREAM_POSITION.x; anchorY = DREAM_POSITION.y; anchorZ = DREAM_POSITION.z;
            anchorReady = true;
        } else if (!anchorReady) {
            anchorX = getX();
            anchorZ = getZ();
            anchorY = getY();
            anchorReady = true;
        }
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        super.tick();
        setPos(anchorX, anchorY, anchorZ);
        setDeltaMovement(Vec3.ZERO);
        float yaw = isDreamAnchor() ? DREAM_YAW : 0;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        if (isDreamAnchor()) {
            yRotO = yBodyRotO = yHeadRotO = yaw;
            setXRot(0); xRotO = 0;
        }
        // Back collision is handled by vanilla movement queries, not post-tick teleports.
    }

    public double platformTopY() {
        return getY() + PLATFORM_HEIGHT;
    }

    public boolean isOverPlatform(double x, double z) {
        double dx=x-getX(), dz=z-getZ();
        return isDreamAnchor()?FiveBackSurface.contains(-dz,dx):FiveBackSurface.contains(dx,dz);
    }

    public boolean isDreamAnchor() { return DREAM_UUID.equals(getUUID()) && ZenosDream.isDream(level()); }

    public List<AABB> backPlates() { return FiveBackSurface.plates(getX(),getY(),getZ(),isDreamAnchor()); }

    @Override public boolean hurt(DamageSource source,float amount) { return false; }
    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public AABB getBoundingBoxForCulling() {
        // Neck and hanging legs extend beyond the unchanged 50x3 combat hitbox.
        return isDreamAnchor()?new AABB(getX()-24,getY()-12,getZ()-42,getX()+24,getY()+22,getZ()+24)
                :new AABB(getX()-24,getY()-12,getZ()-24,getX()+42,getY()+22,getZ()+24);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }
}
