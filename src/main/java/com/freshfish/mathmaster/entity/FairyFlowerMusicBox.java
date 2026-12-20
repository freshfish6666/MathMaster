package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

public final class FairyFlowerMusicBox extends PathfinderMob {
    public static final float WIDTH = 1.04F, HEIGHT = .98F;
    private static final double ACQUIRE_RANGE = 10, BREAK_RANGE = 12;
    private static final double FLOAT_HEIGHT = .78, BOB = .15;
    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(FairyFlowerMusicBox.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> VOICE =
            SynchedEntityData.defineId(FairyFlowerMusicBox.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LINK_ONE =
            SynchedEntityData.defineId(FairyFlowerMusicBox.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LINK_TWO =
            SynchedEntityData.defineId(FairyFlowerMusicBox.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BEAT =
            SynchedEntityData.defineId(FairyFlowerMusicBox.class, EntityDataSerializers.LONG);

    private final LivingEntity[] links = new LivingEntity[2];
    private UUID owner;
    private long ownerChunk;
    private Vec3 anchor;

    public FairyFlowerMusicBox(EntityType<? extends FairyFlowerMusicBox> type, Level level) {
        super(type, level);
        xpReward = 1;
        setNoGravity(true);
        setNoAi(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 36).add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, -1).define(VOICE, 0).define(LINK_ONE, -1).define(LINK_TWO, -1).define(BEAT, -1L);
    }

    void bind(FairyValleyFlower flower, int voice, Vec3 floor) {
        owner = flower.getUUID();
        ownerChunk = ChunkPos.asLong(flower.blockPosition());
        anchor = floor;
        entityData.set(OWNER, flower.getId());
        entityData.set(VOICE, voice);
        Vec3 toward = flower.position().subtract(floor);
        float yaw = (float) (Mth.atan2(-toward.x, toward.z) * Mth.RAD_TO_DEG);
        moveTo(floor.x, floor.y + FLOAT_HEIGHT, floor.z, yaw, 0);
        addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        setGlowingTag(true);
    }

    static AABB hoverBounds(Vec3 floor) {
        double half = WIDTH / 2 + .055;
        return new AABB(floor.x - half, floor.y + FLOAT_HEIGHT - BOB, floor.z - half,
                floor.x + half, floor.y + FLOAT_HEIGHT + BOB + HEIGHT, floor.z + half);
    }

    public int voice() { return entityData.get(VOICE); }
    public int ownerId() { return entityData.get(OWNER); }
    public int linkId(int slot) { return entityData.get(slot == 0 ? LINK_ONE : LINK_TWO); }
    public long lastBeat() { return entityData.get(BEAT); }

    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override public boolean isPushable() { return false; }
    @Override public void knockback(double strength, double x, double z) {}
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(13, 12, 13); }

    @Override public boolean canChangeDimensions(Level from, Level to) { return false; }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        if (owner == null || anchor == null) {
            discard();
            return;
        }
        var lookup = level.getEntity(owner);
        if (lookup == null && !level.areEntitiesLoaded(ownerChunk)) {
            clearLinks();
            return;
        }
        if (!(lookup instanceof FairyValleyFlower flower) || !flower.isAlive() || !flower.ownsMusicBox(getUUID())) {
            discard();
            return;
        }
        if (flower.isNoAi() || level.getDifficulty() == Difficulty.PEACEFUL) {
            clearLinks();
            return;
        }

        entityData.set(OWNER, flower.getId());
        long now = level.getGameTime();
        double bob = BOB * Math.sin(Math.floorMod(now + 11L * voice(), 48L) * Math.TAU / 48);
        setPos(anchor.x, anchor.y + FLOAT_HEIGHT + bob, anchor.z);
        refreshLinks(level, now);
        if (Math.floorMod(now - 7L * voice(), 20L) == 0) {
            var note = switch (voice()) {
                case 1 -> ModSounds.FAIRY_MUSIC_BOX_TRIANGULAR.get();
                case 2 -> ModSounds.FAIRY_MUSIC_BOX_FIBONACCI.get();
                default -> ModSounds.FAIRY_MUSIC_BOX_EVEN.get();
            };
            level.playSound(null, getX(), getY(), getZ(), note, flower.getSoundSource(), .77F, 1F);
            entityData.set(BEAT, now);
        }
        if (lastBeat() >= 0 && lastBeat() == now - 3) {
            flower.heal(1F);
            for (var linked : links) {
                if (linked instanceof ServerPlayer player) DigitalPollutionManager.add(player, 1);
            }
        }
    }

    private void refreshLinks(ServerLevel level, long now) {
        for (int slot = 0; slot < links.length; slot++) {
            var target = links[slot];
            if (target != null && (!validTarget(target) || distanceToSqr(target) > BREAK_RANGE * BREAK_RANGE)) {
                setLink(slot, null);
            }
        }
        if (Math.floorMod(now + 3L * voice(), 10L) != 0) return;
        if (links[0] == null || links[1] == null) {
            var peers = level.getEntitiesOfClass(FairyFlowerMusicBox.class, getBoundingBox().inflate(23),
                    box -> box != this && box.isAlive());
            var targets = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(ACQUIRE_RANGE),
                    target -> validTarget(target) && distanceToSqr(target) <= ACQUIRE_RANGE * ACQUIRE_RANGE
                            && !holds(target) && peers.stream().noneMatch(box -> box.holds(target)));
            targets.sort(Comparator.comparingDouble(this::distanceToSqr));
            int next = 0;
            for (int slot = 0; slot < links.length && next < targets.size(); slot++) {
                if (links[slot] == null) setLink(slot, targets.get(next++));
            }
        }
        for (var linked : links) {
            if (linked != null && !(linked instanceof ServerPlayer)) {
                linked.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 14, 0, true, false), this);
            }
        }
    }

    private boolean holds(LivingEntity target) {
        return (links[0] == target || links[1] == target) && distanceToSqr(target) <= BREAK_RANGE * BREAK_RANGE;
    }

    private boolean validTarget(LivingEntity target) {
        if (!target.isAlive() || target.isRemoved() || target.level() != level() || target == this
                || target instanceof FairyValleyFlower || target instanceof FairyFlowerMusicBox) return false;
        if (target instanceof ServerPlayer player) {
            return !player.isCreative() && !player.isSpectator() && !player.isChangingDimension();
        }
        if (target.getType().is(Tags.EntityTypes.BOSSES)) return false;
        if (target instanceof FairyValleyTank tank) return tank.canAttackInValley();
        if (target instanceof FairySpiderTank spider) return spider.darkLook();
        if (target instanceof FairyValleyLetter letter) return letter.form() != FairyValleyLetter.Form.QXQ;
        return target instanceof Enemy || target.getType().getCategory() == MobCategory.MONSTER;
    }

    private void setLink(int slot, LivingEntity target) {
        links[slot] = target;
        entityData.set(slot == 0 ? LINK_ONE : LINK_TWO, target == null ? -1 : target.getId());
    }

    private void clearLinks() {
        entityData.set(OWNER, -1);
        entityData.set(BEAT, -1L);
        for (int slot = 0; slot < links.length; slot++) setLink(slot, null);
    }

    @Override public void die(DamageSource source) {
        boolean alreadyDead = dead;
        super.die(source);
        // Zero health alone does not confirm death if another handler cancelled it.
        if (alreadyDead || !dead || isAlive() || !(level() instanceof ServerLevel level)) return;
        clearLinks();
        if (owner != null && level.getEntity(owner) instanceof FairyValleyFlower flower) {
            flower.musicBoxDestroyed(this, level.getGameTime(), source.getEntity() instanceof ServerPlayer);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null && anchor != null) {
            tag.putUUID("BoxOwner", owner);
            tag.putLong("BoxOwnerChunk", ownerChunk);
            tag.putInt("BoxVoice", voice());
            tag.putDouble("BoxAnchorX", anchor.x);
            tag.putDouble("BoxAnchorY", anchor.y);
            tag.putDouble("BoxAnchorZ", anchor.z);
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.hasUUID("BoxOwner")) return;
        owner = tag.getUUID("BoxOwner");
        ownerChunk = tag.getLong("BoxOwnerChunk");
        entityData.set(VOICE, Mth.clamp(tag.getInt("BoxVoice"), 0, 2));
        anchor = new Vec3(tag.getDouble("BoxAnchorX"), tag.getDouble("BoxAnchorY"), tag.getDouble("BoxAnchorZ"));
    }
}
