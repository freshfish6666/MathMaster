package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import javax.annotation.Nullable;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.effects.ExplodeEffect;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
final class SteveMaceUse {
    static final double MIN_TAKEOFF_GAP = 10;
    private static final double CONTACT_INTERVAL = .16;
    private static final double FLOOR_CLEARANCE = .005;
    private static final int WIND_BURST_LEVEL = 1;
    private static final long NO_SWING = Long.MIN_VALUE;
    private static final ResourceKey<DamageType> SMASH_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "steve_mace_smash"));

    private final SteveEntity steve;
    private LivingEntity takeoffTarget;
    private double takeoffGap;
    private boolean observedAirborne;
    private LivingEntity opponent;
    private boolean attempted;
    private long lastSwing = NO_SWING;
    private ItemStack mace = ItemStack.EMPTY;
    private ItemStack sword = ItemStack.EMPTY;
    private ExplodeEffect ownWind;

    SteveMaceUse(SteveEntity steve) {
        this.steve = steve;
    }

    boolean holdingMace() {
        return !mace.isEmpty() && steve.getMainHandItem() == mace;
    }

    boolean waitingForSmash() {
        return !attempted && canSmashTarget(opponent);
    }

    private boolean canSmashTarget(@Nullable LivingEntity target) {
        return target != null && target == steve.getTarget() && steve.canAttack(target)
                && !SteveFieldcraft.trapped(target);
    }

    void beginWindDrop(LivingEntity target) {
        // A charge launches from level ground. Only arm this drop, never
        // manufacture fall distance or bypass the actual contact check.
        clear();
        observedAirborne = true;
        opponent = target;
    }

    void cancelWindDrop() {
        clear();
        // A retarget near the apex must not count as a new ten-block ledge.
        observedAirborne = !steve.onGround();
    }

    @Nullable Vec3 findContact(Vec3 movement) {
        if (!steve.canTrackMaceDrop() || mace != ItemStack.EMPTY && !holdingMace()) {
            clear();
            return null;
        }
        if (steve.onGround()) {
            rememberGround();
            return null;
        }
        if (!observedAirborne) {
            observedAirborne = true;
            LivingEntity target = steve.getTarget();
            if (canSmashTarget(target)) {
                double gap = target == takeoffTarget ? takeoffGap
                        : steve.getY() + steve.fallDistance - target.getY();
                if (gap >= MIN_TAKEOFF_GAP) {
                    opponent = target;
                }
            }
        }

        boolean diving = movement.y < 0 && waitingForSmash();
        steve.setMaceDiving(diving);
        if (!diving || !steve.hasMaceHand() || !(steve.level() instanceof ServerLevel level)
                || lastSwing == level.getGameTime()) {
            return null;
        }

        Vec3 eye = steve.getEyePosition();
        if (MaceItem.canSmashAttack(steve) && steve.isWithinMeleeAttackRange(opponent)
                && steve.hasLineOfSight(opponent)) {
            return Vec3.ZERO;
        }
        if (steve.fallDistance - movement.y <= MaceItem.SMASH_ATTACK_FALL_THRESHOLD
                || !new AABB(eye, eye.add(movement)).inflate(steve.meleeReach()).intersects(opponent.getBoundingBox())) {
            return null;
        }

        AABB body = steve.getBoundingBox();
        AABB swept = body.expandTowards(movement);
        if (!level.hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))) {
            return null;
        }
        Vec3 allowed = Entity.collideBoundingBox(steve, movement, body, level, level.getEntityCollisions(steve, swept));
        // Check the reachable part of a fast fall, stopping short of a landing that resets fall distance.
        double end = allowed.y > movement.y + FLOOR_CLEARANCE && allowed.y < 0
                ? Math.max(0, 1 - FLOOR_CLEARANCE / -allowed.y) : 1;
        int samples = Mth.ceil(allowed.length() / CONTACT_INTERVAL);
        for (int i = 1; i <= samples; i++) {
            Vec3 step = allowed.scale(end * i / samples);
            Vec3 contact = eye.add(step);
            if (steve.fallDistance - step.y > MaceItem.SMASH_ATTACK_FALL_THRESHOLD
                    && steve.isWithinReachFrom(opponent, contact)
                    && level.clip(new ClipContext(contact, opponent.getEyePosition(), ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, steve)).getType() == HitResult.Type.MISS) {
                return step;
            }
        }
        return null;
    }

    void afterMove() {
        if (!steve.canTrackMaceDrop()) {
            clear();
        } else if (steve.onGround()) {
            rememberGround();
        }
    }

    private void rememberGround() {
        clear();
        takeoffTarget = steve.getTarget();
        if (takeoffTarget != null) {
            takeoffGap = steve.getY() - takeoffTarget.getY();
        }
    }

    Vec3 airInput() {
        if (!canSmashTarget(opponent)) {
            return Vec3.ZERO;
        }
        steve.getLookControl().setLookAt(opponent, 30, 35);
        if (opponent.position().subtract(steve.position()).horizontalDistanceSqr() <= 1) {
            return Vec3.ZERO;
        }
        steve.turnToward(opponent);
        return new Vec3(0, 0, .7);
    }

    boolean trySmash() {
        if (!(steve.level() instanceof ServerLevel level) || !steve.canTrackMaceDrop() || steve.onGround() || !waitingForSmash()
                || !MaceItem.canSmashAttack(steve) || !steve.isWithinMeleeAttackRange(opponent)
                || !steve.hasLineOfSight(opponent)) {
            return false;
        }

        LivingEntity target = opponent;
        var wind = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.WIND_BURST);
        steve.prepareMaceStrike();
        if (!holdingMace()) {
            ItemStack previous = steve.getMainHandItem();
            if (!previous.is(ItemTags.SWORDS)) {
                return false;
            }
            sword = previous;
            mace = new ItemStack(Items.MACE);
            mace.enchant(wind, WIND_BURST_LEVEL);
            steve.setItemSlot(EquipmentSlot.MAINHAND, mace);
        }

        attempted = true;
        steve.setMaceDiving(false);
        steve.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        steve.setYBodyRot(steve.getYRot());
        steve.startMaceSwing();
        steve.swing(InteractionHand.MAIN_HAND);

        long now = level.getGameTime();
        float speed = (float) maceAttribute(Attributes.ATTACK_SPEED, Item.BASE_ATTACK_SPEED_ID);
        // Player.attack samples charge half a tick into the current game tick.
        float charge = lastSwing == NO_SWING ? 1 : Mth.clamp((now - lastSwing + .5F) * speed / 20, 0, 1);
        lastSwing = now;
        DamageSource source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(SMASH_DAMAGE), steve);
        float base = (float) maceAttribute(Attributes.ATTACK_DAMAGE, Item.BASE_ATTACK_DAMAGE_ID);
        float enchanted = (EnchantmentHelper.modifyDamage(level, mace, target, source, base) - base) * charge;
        float damage = base * (.2F + charge * charge * .8F);
        damage += mace.getItem().getAttackDamageBonus(target, damage, source);
        boolean strong = charge > .9F;
        boolean sprint = strong && steve.isSprinting();
        boolean critical = strong && !steve.isSprinting() && !steve.hasEffect(MobEffects.BLINDNESS);
        float totalDamage = (critical ? damage * 1.5F : damage) + enchanted;
        if (sprint) {
            steve.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 1);
        }
        Vec3 oldTargetMotion = target.getDeltaMovement();
        if (!steve.shieldAxe().trackHit(target, () -> target.hurt(source, totalDamage))) {
            steve.playSound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, 1);
            return false;
        }

        if (!steve.isAlive() || !holdingMace()) {
            return true;
        }
        hitFeedback(level, target, source, oldTargetMotion, strong, sprint, critical);
        steve.setLastHurtMob(target);

        // MaceItem applies these impact effects only for ServerPlayer in 1.21.1.
        Vec3 motion = steve.getDeltaMovement();
        steve.setDeltaMovement(motion.x, .01F, motion.z);
        smashShockwave(level, target);

        ownWind = wind.value().getEffects(EnchantmentEffectComponents.POST_ATTACK).stream()
                .map(effect -> effect.effect()).filter(ExplodeEffect.class::isInstance)
                .map(ExplodeEffect.class::cast).findFirst().orElse(null);
        try {
            EnchantmentHelper.doPostAttackEffects(level, target, source);
        } finally {
            ownWind = null;
        }
        if (!steve.isAlive() || !holdingMace()) {
            return true;
        }
        mace.getItem().postHurtEnemy(mace, target, steve);
        steve.hasImpulse = true;
        steve.hurtMarked = true;
        // A real upward impulse earns the next swing once the new fall has accumulated.
        attempted = steve.getDeltaMovement().y <= .01F;
        return true;
    }

    private double maceAttribute(Holder<Attribute> key, ResourceLocation weaponModifier) {
        // A mid-tick equipment swap has not yet reached LivingEntity's attribute refresh.
        var effective = new AttributeInstance(key, changed -> {});
        effective.replaceFrom(steve.getAttribute(key));
        effective.removeModifier(weaponModifier);
        sword.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (key.equals(attribute)) {
                effective.removeModifier(modifier.id());
            }
        });
        mace.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (key.equals(attribute)) {
                effective.removeModifier(modifier.id());
                effective.addTransientModifier(modifier);
            }
        });
        return effective.getValue();
    }

    private void hitFeedback(ServerLevel level, LivingEntity target, DamageSource source,
                             Vec3 oldMotion, boolean strong, boolean sprint, boolean critical) {
        float knockback = EnchantmentHelper.modifyKnockback(level, mace, target, source,
                (float) steve.getAttributeValue(Attributes.ATTACK_KNOCKBACK)) + (sprint ? 1 : 0);
        if (knockback > 0) {
            float yaw = steve.getYRot() * Mth.DEG_TO_RAD;
            target.knockback(knockback * .5, Mth.sin(yaw), -Mth.cos(yaw));
            steve.setDeltaMovement(steve.getDeltaMovement().multiply(.6, 1, .6));
            steve.setSprinting(false);
        }
        if (target instanceof ServerPlayer player && target.hurtMarked) {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            target.hurtMarked = false;
            target.setDeltaMovement(oldMotion);
        }
        if (critical) {
            level.getChunkSource().broadcastAndSend(target, new ClientboundAnimatePacket(target, 4));
        }
        steve.playSound(critical ? SoundEvents.PLAYER_ATTACK_CRIT
                : strong ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_WEAK, 1, 1);
    }

    private void smashShockwave(ServerLevel level, LivingEntity target) {
        boolean heavy = steve.fallDistance > 5;
        steve.playSound(target.onGround() ? heavy ? SoundEvents.MACE_SMASH_GROUND_HEAVY
                : SoundEvents.MACE_SMASH_GROUND : SoundEvents.MACE_SMASH_AIR, 1, 1);
        level.levelEvent(2013, target.getOnPos(), 750);
        float radius = MaceItem.SMASH_ATTACK_KNOCKBACK_RADIUS;
        for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                entity -> entity != steve && entity != target && !entity.isSpectator() && !steve.isAlliedTo(entity)
                        && !(entity instanceof TamableAnimal pet && pet.isTame() && steve.getUUID().equals(pet.getOwnerUUID()))
                        && !(entity instanceof ArmorStand stand && stand.isMarker()))) {
            Vec3 offset = nearby.position().subtract(target.position());
            double power = (radius - offset.length()) * .7F * (heavy ? 2 : 1)
                    * (1 - nearby.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            if (power > 0) {
                Vec3 push = offset.normalize().scale(power);
                nearby.push(push.x, .7F, push.z);
                if (nearby instanceof ServerPlayer player) {
                    player.connection.send(new ClientboundSetEntityMotionPacket(player));
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onOwnWindBurst(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof SteveEntity steve) {
            steve.maceUse().restoreOwnWindImpulse(event);
        }
    }

    private void restoreOwnWindImpulse(ExplosionKnockbackEvent event) {
        if (ownWind == null || !steve.isAlive()) {
            return;
        }
        Explosion blast = event.getExplosion();
        Vec3 center = blast.center();
        if (blast.getDirectSourceEntity() != (ownWind.attributeToUser() ? steve : null)
                || !center.equals(steve.position().add(ownWind.offset()))
                || blast.radius() != ownWind.radius().calculate(WIND_BURST_LEVEL)) {
            return;
        }
        double distance = Math.sqrt(steve.distanceToSqr(center));
        double power = ownWind.knockbackMultiplier().map(value -> value.calculate(WIND_BURST_LEVEL)).orElse(1F);
        double strength = (1 - distance / (blast.radius() * 2)) * Explosion.getSeenPercent(center, steve) * power;
        Vec3 direction = steve.getEyePosition().subtract(center).normalize();
        event.setKnockbackVelocity(direction.scale(strength));
    }

    void saveOriginalHand(CompoundTag tag) {
        if (mace != ItemStack.EMPTY && steve.getMainHandItem() == mace) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    void sheathe() {
        if (mace != ItemStack.EMPTY && steve.getMainHandItem() == mace) {
            steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        }
        mace = ItemStack.EMPTY;
        sword = ItemStack.EMPTY;
        steve.endMaceSwing();
    }

    void clear() {
        sheathe();
        takeoffTarget = null;
        observedAirborne = false;
        opponent = null;
        attempted = false;
        lastSwing = NO_SWING;
        steve.setMaceDiving(false);
    }
}
