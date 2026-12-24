package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.network.StevePhaseTwoImpactPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.PacketDistributor;

public final class StevePhaseTransition {
    public static final int ASCENT_START = 14;
    public static final int PORTAL_OPEN = 84;
    public static final int GEAR_RELEASE = 120;
    public static final int SWORD_DROP = 242;
    public static final int IMPACT = 252;
    public static final int LAND = 273;
    public static final int DURATION = 280;
    public static final float PHASE_TWO_HEALTH = 40;
    public static final double AUDIENCE_RANGE = 32;

    private static final double CLEARANCE_RADIUS = 4;
    private static final float MAX_LIFT = 2;

    private final SteveEntity steve;
    private Vec3 origin = Vec3.ZERO;
    private boolean originalNoGravity;
    private boolean cleared;
    private boolean equipped;
    private float lift;

    StevePhaseTransition(SteveEntity steve) {
        this.steve = steve;
    }

    static boolean canBypass(DamageSource damage) {
        return damage.is(DamageTypes.GENERIC_KILL) || damage.is(DamageTypes.FELL_OUT_OF_WORLD);
    }

    void start(ServerLevel level) {
        origin = steve.position();
        originalNoGravity = steve.isNoGravity();
        cleared = equipped = false;
        lift = 0;
        steve.markPhaseTransition(level.getGameTime());
        steve.stopRiding();
        steve.setNoGravity(true);
        // Keep the original entity alive during the first lethal hit.
        steve.setHealth(1);
        steve.removeEffect(MobEffects.REGENERATION);
        steve.removeEffect(MobEffects.ABSORPTION);
        steve.setAbsorptionAmount(0);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            steve.setItemSlot(slot, ItemStack.EMPTY);
        }
        holdPosition();
        level.playSound(null, steve, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.35F, .66F);
    }

    void tick(ServerLevel level) {
        int age = (int) steve.phaseTransitionAge(0);
        if (!cleared && age >= ASCENT_START) {
            cleared = true;
            clearCeiling(level);
            lift = availableLift(level);
            level.playSound(null, steve, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, .72F, .62F);
        }
        Vec3 desired = origin.add(0, lift * rise(age), 0);
        Vec3 movement = desired.subtract(steve.position());
        if (fits(level, steve.getBoundingBox().expandTowards(movement))) {
            steve.setPos(desired);
        }
        holdPosition();
        if (!equipped && age >= IMPACT) {
            equipped = true;
            equip();
            for (var player : level.players()) {
                if (!player.isFakePlayer() && player.connection != null
                        && origin.distanceToSqr(player.position()) <= AUDIENCE_RANGE * AUDIENCE_RANGE
                        && player.connection.hasChannel(StevePhaseTwoImpactPayload.TYPE)) {
                    PacketDistributor.sendToPlayer(player, StevePhaseTwoImpactPayload.INSTANCE);
                }
            }
        }
        if (age >= DURATION) {
            release();
            steve.finishPhaseTransition();
        }
    }

    private void holdPosition() {
        steve.setDeltaMovement(Vec3.ZERO);
        steve.resetFallDistance();
        steve.setSprinting(false);
        steve.setShiftKeyDown(false);
    }

    void release() {
        steve.setNoGravity(originalNoGravity);
        holdPosition();
    }

    static float rise(float age) {
        return ease((age - ASCENT_START) / (PORTAL_OPEN - ASCENT_START))
                * (1 - ease((age - IMPACT) / (LAND - IMPACT)));
    }

    public static float ease(float progress) {
        float p = Mth.clamp(progress, 0, 1);
        return p * p * (3 - 2 * p);
    }

    private float availableLift(ServerLevel level) {
        AABB atOrigin = steve.getBoundingBox().move(origin.subtract(steve.position()));
        for (float height = MAX_LIFT; height > 0; height -= .125F) {
            if (fits(level, atOrigin.expandTowards(0, height, 0))) {
                return height;
            }
        }
        return 0;
    }

    private boolean fits(ServerLevel level, AABB bounds) {
        return !level.getBlockCollisions(steve, bounds.deflate(1e-5)).iterator().hasNext();
    }

    private void clearCeiling(ServerLevel level) {
        if (!EventHooks.canEntityGrief(level, steve)) {
            return;
        }
        BlockPos low = BlockPos.containing(origin.x - CLEARANCE_RADIUS, origin.y, origin.z - CLEARANCE_RADIUS);
        BlockPos high = BlockPos.containing(origin.x + CLEARANCE_RADIUS, origin.y + CLEARANCE_RADIUS, origin.z + CLEARANCE_RADIUS);
        var context = CollisionContext.of(steve);
        for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
            Vec3 center = Vec3.atCenterOf(pos);
            if (center.y < origin.y || center.distanceToSqr(origin) > CLEARANCE_RADIUS * CLEARANCE_RADIUS
                    || level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
                continue;
            }
            var block = level.getBlockState(pos);
            if (!(block.getBlock() instanceof GameMasterBlock) && block.getDestroySpeed(level, pos) >= 0
                    && !block.getCollisionShape(level, pos, context).isEmpty() && block.canEntityDestroy(level, pos, steve)
                    && EventHooks.onEntityDestroyBlock(steve, pos, block) && level.getBlockState(pos) == block) {
                level.destroyBlock(pos, false, steve);
            }
        }
    }

    private void equip() {
        setMaxHealth();
        steve.setHealth(PHASE_TWO_HEALTH);
        steve.invulnerableTime = 0;
        steve.hurtTime = 0;
        putGear(EquipmentSlot.MAINHAND, new ItemStack(ModItems.LINGXU_SWORD.get()));
        putArmor(EquipmentSlot.HEAD, ModItems.LINGXU_HELMET.get());
        putArmor(EquipmentSlot.CHEST, ModItems.LINGXU_CHESTPLATE.get());
        putArmor(EquipmentSlot.LEGS, ModItems.LINGXU_LEGGINGS.get());
        putArmor(EquipmentSlot.FEET, ModItems.LINGXU_BOOTS.get());
    }

    void setMaxHealth() {
        steve.getAttribute(Attributes.MAX_HEALTH).setBaseValue(PHASE_TWO_HEALTH);
    }

    private void putArmor(EquipmentSlot slot, Item item) {
        ItemStack stack = new ItemStack(item);
        var registry = steve.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        EnchantmentHelper.updateEnchantments(stack, enchantments -> {
            enchantments.set(registry.getHolderOrThrow(Enchantments.PROTECTION), 6);
            enchantments.set(registry.getHolderOrThrow(Enchantments.FIRE_PROTECTION), 6);
            enchantments.set(registry.getHolderOrThrow(Enchantments.BLAST_PROTECTION), 6);
        });
        putGear(slot, stack);
    }

    private void putGear(EquipmentSlot slot, ItemStack stack) {
        steve.setItemSlot(slot, stack);
        steve.setDropChance(slot, 0);
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("Age", (int) steve.phaseTransitionAge(0));
        tag.putInt("Duration", DURATION);
        tag.putDouble("X", origin.x);
        tag.putDouble("Y", origin.y);
        tag.putDouble("Z", origin.z);
        tag.putFloat("Lift", lift);
        tag.putBoolean("CeilingCleared", cleared);
        tag.putBoolean("Equipped", equipped);
        tag.putBoolean("OriginalNoGravity", originalNoGravity);
        return tag;
    }

    void load(CompoundTag tag) {
        int savedDuration = tag.contains("Duration", Tag.TAG_ANY_NUMERIC)
                ? Math.max(1, tag.getInt("Duration")) : 200;
        int age = Math.round(Mth.clamp(tag.getInt("Age") / (float) savedDuration, 0, 1) * DURATION);
        origin = new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"));
        lift = Mth.clamp(tag.getFloat("Lift"), 0, MAX_LIFT);
        cleared = tag.getBoolean("CeilingCleared");
        equipped = tag.getBoolean("Equipped");
        originalNoGravity = tag.getBoolean("OriginalNoGravity");
        // Keep saves made just before or after impact on the correct side of the equipment change.
        age = equipped ? Mth.clamp(age, IMPACT, DURATION - 1) : Math.min(age, IMPACT - 1);
        steve.markPhaseTransition(steve.level().getGameTime() - age);
        steve.setNoGravity(true);
        if (equipped) {
            setMaxHealth();
        } else {
            steve.setHealth(1);
        }
    }
}
