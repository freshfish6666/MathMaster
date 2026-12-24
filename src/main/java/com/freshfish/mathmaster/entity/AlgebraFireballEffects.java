package com.freshfish.mathmaster.entity;

import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.EntityBasedExplosionDamageCalculator;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;

/** Shared terrain blast and small impulse; skill damage remains authoritative. */
final class AlgebraFireballEffects {
    private AlgebraFireballEffects() {}

    static void knockback(LivingEntity victim, Vec3 center) {
        Vec3 away = victim.getBoundingBox().getCenter().subtract(center);
        if (away.horizontalDistanceSqr() < 1e-8) away = new Vec3(1, 0, 0);
        var event = CommonHooks.onLivingKnockBack(victim, .2F, -away.x, -away.z);
        if (event.isCanceled()) return;
        double strength = Math.max(0, event.getStrength())
                * Math.max(0, 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (strength == 0) return;
        Vec3 old = victim.getDeltaMovement();
        Vec3 impulse = new Vec3(-event.getRatioX(), 0, -event.getRatioZ()).normalize().scale(strength);
        victim.setDeltaMovement(old.add(impulse.x, strength * .75, impulse.z));
        victim.hasImpulse = true;
        victim.hurtMarked = true;
        if (victim instanceof ServerPlayer player) {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.hurtMarked = false;
            player.setDeltaMovement(old);
        }
    }

    static void destroyBlocks(ServerLevel level, Projectile ball, AABB bounds) {
        Entity owner = ball.getOwner();
        if (!(owner instanceof LivingEntity attacker) || !EventHooks.canEntityGrief(level, owner)) return;
        Vec3 center = bounds.getCenter();
        float power = (float)bounds.getXsize() / 2;
        // Native rays/entity collection reach beyond the damage box; never load edge chunks.
        AABB scan = AABB.ofSize(center, power * 4 + 4, power * 4 + 4, power * 4 + 4);
        if (!level.hasChunksAt(BlockPos.containing(scan.minX, scan.minY, scan.minZ),
                BlockPos.containing(scan.maxX, scan.maxY, scan.maxZ))) return;
        // Many explosion rays visit the same cell. Ask protection handlers once, including denials.
        var permitted = new HashMap<BlockPos, BlockState>();
        var calculator = new EntityBasedExplosionDamageCalculator(ball) {
            @Override public boolean shouldDamageEntity(Explosion explosion, Entity entity) { return false; }
            @Override public float getKnockbackMultiplier(Entity entity) { return 0; }
            @Override public boolean shouldBlockExplode(Explosion explosion, BlockGetter reader,
                    BlockPos pos, BlockState state, float remainingPower) {
                if (state.isAir() || state.hasBlockEntity() || !bounds.intersects(new AABB(pos))
                        || !super.shouldBlockExplode(explosion, reader, pos, state, remainingPower)) return false;
                if (!permitted.containsKey(pos)) {
                    boolean allowed = !AlgebraCondemnedTerrain.passThrough(state, level, pos)
                            && TerrainProtection.allows(level, pos, true)
                            && CommonHooks.canEntityDestroy(level, pos, attacker);
                    permitted.put(pos.immutable(), allowed ? state : null);
                }
                return permitted.get(pos) == state;
            }
        };
        var interaction = level.getGameRules().getBoolean(GameRules.RULE_MOB_EXPLOSION_DROP_DECAY)
                ? Explosion.BlockInteraction.DESTROY_WITH_DECAY : Explosion.BlockInteraction.DESTROY;
        var explosion = new Explosion(level, ball, ball.damageSources().explosion(ball, owner), calculator,
                center.x, center.y, center.z, power, false, interaction,
                ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE);
        if (EventHooks.onExplosionStart(level, explosion)) return;
        explosion.explode();
        // Detonate handlers can edit both the list of targets and the blocks themselves.
        explosion.getToBlow().removeIf(pos -> permitted.get(pos) == null || !level.isLoaded(pos)
                || level.getBlockState(pos) != permitted.get(pos));
        explosion.finalizeExplosion(false); // Existing skill particles/sound play once.
    }
}
