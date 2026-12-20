package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class FairyFlowerLeafSlash {
    public static final int WINDUP = 24, BETWEEN_LEAVES = 7, SWING = 6, RECOVERY = 12;
    public static final int DURATION = WINDUP + BETWEEN_LEAVES + SWING + RECOVERY;
    public static final double RANGE = 5.5;
    private static final float STRIKE_WIDTH = 1.45F;
    private static final int SUBSTEPS = 6;
    private final Set<UUID> hit = new HashSet<>();

    void begin(FairyValleyFlower flower, long now, int firstSide) {
        hit.clear();
        flower.beginLeafSlash(now, flower.getYRot(), firstSide);
        flower.playSound(ModSounds.FAIRY_LEAF_HONE.get(), 1.18F, 1F);
    }

    void end(FairyValleyFlower flower) {
        hit.clear();
        flower.endLeafSlash();
    }

    void tick(FairyValleyFlower flower, ServerLevel level, int age) {
        int first = flower.leafFirstSide();
        int side = age < WINDUP + BETWEEN_LEAVES ? first : -first;
        int begins = strikeAt(side, first);
        if (age < begins || age >= begins + SWING) return;
        if (age == begins) {
            flower.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.8F, side == first ? .86F : 1.07F);
            flower.playSound(SoundEvents.AZALEA_LEAVES_FALL, 1.10F, side == first ? 1.31F : 1.55F);
        }

        double yaw = -flower.leafSlashYaw() * Mth.DEG_TO_RAD;
        Vec3 origin = flower.position();
        for (int sample = 0; sample <= SUBSTEPS; sample++) {
            var blade = blade(side, first, age + sample / (float) SUBSTEPS);
            Vec3 inner = origin.add(blade.inner().yRot((float) yaw));
            Vec3 tip = origin.add(blade.tip().yRot((float) yaw));
            if (!level.hasChunkAt(BlockPos.containing(tip))
                    || clip(level, origin.add(0, inner.y - origin.y, 0), inner).getType() != HitResult.Type.MISS) continue;
            Vec3 limit = clip(level, inner, tip).getLocation();
            for (var player : level.players()) {
                if (!player.isAlive() || player.isRemoved() || player.isCreative() || player.isSpectator()
                        || hit.contains(player.getUUID()) || player.position().subtract(origin).horizontalDistanceSqr() > RANGE * RANGE) continue;
                var body = player.getBoundingBox().inflate(.23);
                if (body.contains(inner) || body.clip(inner, limit).isPresent()) {
                    hit.add(player.getUUID());
                    FairyValleyTank.hurtPlayer(player, flower.damageSources().mobAttack(flower), 22F, 17F, 12F);
                }
            }
        }
    }

    private static BlockHitResult clip(Level level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    public static int strikeAt(int side, int first) {
        return WINDUP + (side == first ? 0 : BETWEEN_LEAVES);
    }

    public static Blade rest(int side) {
        // Points taken from the two cutting edges of the Tripo boss mesh.
        return side < 0
                ? new Blade(new Vec3(-2.56, 4.77, 1.70), new Vec3(-3.73, 2.84, 1.21), 1)
                : new Blade(new Vec3(1.15, 4.51, -.02), new Vec3(2.58, 2.21, -.53), 1);
    }

    public static Blade blade(int side, int first, float age) {
        int start = strikeAt(side, first);
        float step = age - start;
        float t = ease(step / SWING);
        float angle = side * Mth.lerp(t, 104, -9) * Mth.DEG_TO_RAD;
        float opening = ease((age - (side == first ? 0 : 3)) / 15);
        float lift = .85F * Mth.sin(Mth.PI * Mth.clamp(age / start, 0, 1));
        float strength = step < SWING ? opening : 1 - ease((step - SWING) / RECOVERY);
        Vec3 dir = new Vec3(Mth.sin(angle), 0, Mth.cos(angle));
        var rest = rest(side);
        Vec3 inner = dir.scale(1.27).add(0, 1.53 + lift, 0);
        Vec3 tip = dir.scale(RANGE - .05).add(0, 1.22 + lift, 0);
        return new Blade(rest.inner().lerp(inner, strength), rest.tip().lerp(tip, strength),
                Mth.lerp(strength, 1, STRIKE_WIDTH));
    }

    private static float ease(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public record Blade(Vec3 inner, Vec3 tip, float widthScale) {}
}
