package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.dimension.WellProgress;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.network.WellKeeperDialoguePayload;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** A stationary scene character. The well may be in a different, unloaded chunk. */
public final class WellKeeperEntity extends LivingEntity {
    private static final double LOOK_RANGE = 12;
    private BlockPos well;
    private float restingYaw;
    private float lookYaw;
    private float lookPitch;

    public WellKeeperEntity(EntityType<? extends WellKeeperEntity> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setNoGravity(true);
        setSilent(true);
        noPhysics = true;
    }

    public static boolean spawn(ServerLevelAccessor level, BlockPos feet, BlockPos well, Rotation rotation) {
        var keeper = ModEntities.WELL_KEEPER.get().create(level.getLevel());
        if (keeper == null) return false;
        keeper.well = well.immutable();
        keeper.restingYaw = rotation.rotate(Direction.SOUTH).toYRot() + 20F;
        keeper.lookYaw = keeper.restingYaw;
        keeper.moveTo(feet, keeper.restingYaw, 0);
        keeper.setYHeadRot(keeper.restingYaw);
        keeper.setYBodyRot(keeper.restingYaw);
        return level.addFreshEntity(keeper);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (well != null) tag.put("Well", NbtUtils.writeBlockPos(well));
        tag.putFloat("RestingYaw", restingYaw);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        well = NbtUtils.readBlockPos(tag, "Well").orElse(null);
        restingYaw = tag.contains("RestingYaw") ? tag.getFloat("RestingYaw") : getYRot();
        lookYaw = getYRot();
        lookPitch = getXRot();
    }

    @Override
    public void aiStep() {
        if (level().isClientSide) {
            super.aiStep(); // Keep vanilla interpolation of the server's gaze.
        } else {
            setDeltaMovement(Vec3.ZERO);
            if (tickCount == 1 || (tickCount + getId()) % 4 == 0) updateGaze();
            setYRot(Mth.approachDegrees(getYRot(), lookYaw, 12));
            setYHeadRot(getYRot());
            setXRot(Mth.approachDegrees(getXRot(), lookPitch, 8));
        }
        setYBodyRot(getYRot());
    }

    private void updateGaze() {
        Player nearest = null;
        double best = LOOK_RANGE * LOOK_RANGE;
        for (Player player : level().players()) {
            double distance = distanceToSqr(player);
            if (distance < best && player.isAlive() && !player.isSpectator()
                    && !player.isInvisible() && hasLineOfSight(player)) {
                best = distance;
                nearest = player;
            }
        }
        if (nearest == null) {
            lookYaw = restingYaw;
            lookPitch = 0;
        } else {
            Vec3 delta = nearest.getEyePosition().subtract(getEyePosition());
            lookYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
            lookPitch = Mth.clamp((float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())), -45F, 45F);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer visitor && visitor.level() == level() && visitor.isAlive()
                && !visitor.isFakePlayer() && visitor.canInteractWithEntity(this, 0) && hasLineOfSight(visitor)) {
            boolean complete = well != null && WellProgress.get(visitor.serverLevel()).count(well) == 4;
            PacketDistributor.sendToPlayer(visitor, new WellKeeperDialoguePayload(getId(), complete));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // The hut can be dismantled. Neither support blocks nor pushes control the keeper's position.
    @Override public void move(MoverType type, Vec3 movement) {}
    @Override public boolean isPushable() { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public HumanoidArm getMainArm() { return HumanoidArm.RIGHT; }
    @Override public Iterable<ItemStack> getArmorSlots() { return List.of(); }
    @Override public ItemStack getItemBySlot(EquipmentSlot slot) { return ItemStack.EMPTY; }
    @Override public void setItemSlot(EquipmentSlot slot, ItemStack stack) {}
}
