package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class FairyValleyFlowerUltimate {
    public static final int DRAW = 40, INHALE = 100, LOCK = 114, FIRE = 134, END = 234, RECOVERY = 40;
    public static final int COOLDOWN = 85 * 20;
    public static final int MAX_LEAVES = 24, MAX_MOBS = 6;
    public static final float DRAW_RANGE = 14, SHAKE_RANGE = 24;
    public static final Vec3 MOUTH = new Vec3(1.24, 7.81, 2.37);
    private static final Set<Entity> LIFTED = new HashSet<>();

    private final FairyFlowerRedTide redTide = new FairyFlowerRedTide();
    private final List<Lifted> lifted = new ArrayList<>(MAX_MOBS);
    private long nextCast;
    private long nextSearch;

    boolean tick(FairyValleyFlower flower, ServerLevel level) {
        long now = level.getGameTime();
        long began = flower.ultimateStarted();
        if (flower.isNoAi() || level.getDifficulty() == Difficulty.PEACEFUL) {
            if (began >= 0) cancel(flower, now);
            return false;
        }
        if (began < 0) {
            if (now < nextCast || now < nextSearch || flower.getHealth() >= flower.getMaxHealth() * .30F
                    || flower.sweepStarted() >= 0 || flower.petalSpinStarted() >= 0 || flower.leafSlashStarted() >= 0) return false;
            nextSearch = now + 5;
            var target = target(flower, level);
            if (target == null) return false;
            flower.beginUltimate(now, aim(flower, target));
            flower.playSound(ModSounds.FAIRY_ULTIMATE_DRAW.get(), 1.3F, 1F);
            return true;
        }

        int age = (int) (now - began);
        if (age >= END + RECOVERY) {
            flower.endUltimate();
            return false;
        }
        if (age == DRAW) capture(flower, level);
        if (age >= DRAW && age < LOCK) moveCaptured(flower, level, age);
        if (age == LOCK) {
            consume(flower);
            var target = target(flower, level);
            if (target != null) flower.aimUltimate(aim(flower, target));
            redTide.lock(level, flower, flower.ultimateYaw());
            flower.playSound(SoundEvents.BAMBOO_WOOD_BREAK, 1.55F, .48F);
        }
        if (age == FIRE) {
            redTide.prepareTerrain(level, flower);
            flower.playSound(ModSounds.FAIRY_ULTIMATE_TIDE.get(), 1.7F, 1F);
        }
        if (age >= FIRE && age < END) redTide.tick(level, flower);
        if (age == END) {
            nextCast = now + COOLDOWN;
            redTide.reset();
        }
        return true;
    }

    void cancel(FairyValleyFlower flower, long now) {
        if (flower.ultimateStarted() >= 0 && now - flower.ultimateStarted() < END) nextCast = now + COOLDOWN;
        release();
        redTide.reset();
        flower.endUltimate();
    }

    long saveCooldown() { return nextCast; }
    void loadCooldown(long time) { nextCast = time; }

    private void capture(FairyValleyFlower flower, ServerLevel level) {
        var origin = flower.position();
        var mobs = level.getEntitiesOfClass(LivingEntity.class, flower.getBoundingBox().inflate(DRAW_RANGE),
                e -> e.distanceToSqr(flower) <= DRAW_RANGE * DRAW_RANGE && e.isAlive() && !e.isPassenger()
                        && e.getPassengers().isEmpty() && !LIFTED.contains(e)
                        && (e instanceof FairySpiderTank || e instanceof FairyValleyLetter));
        mobs.sort(Comparator.comparingDouble(flower::distanceToSqr));
        for (int i = 0; i < Math.min(MAX_MOBS, mobs.size()); i++) {
            var mob = mobs.get(i);
            LIFTED.add(mob);
            lifted.add(new Lifted(mob, mob.position(), i));
        }

        var center = flower.blockPosition();
        var candidates = new ArrayList<BlockPos>();
        int radius = (int) DRAW_RANGE;
        for (int x = center.getX() - radius; x <= center.getX() + radius; x++) {
            for (int z = center.getZ() - radius; z <= center.getZ() + radius; z++) {
                if (!level.hasChunkAt(x, z)) continue;
                for (var p : BlockPos.betweenClosed(x, center.getY() - 3, z, x, center.getY() + radius, z)) {
                    if (Vec3.atCenterOf(p).distanceToSqr(origin.add(0, 3, 0)) <= DRAW_RANGE * DRAW_RANGE
                            && FairyFlowerRedTide.naturalLeaves(level.getBlockState(p))) candidates.add(p.immutable());
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(p -> Vec3.atCenterOf(p).distanceToSqr(origin)));
        int[] leaves = new int[MAX_LEAVES * 4];
        int count = 0;
        for (var pos : candidates) {
            if (!level.getWorldBorder().isWithinBounds(pos) || !CommonHooks.canEntityDestroy(level, pos, flower)) continue;
            var state = level.getBlockState(pos);
            if (!FairyFlowerRedTide.naturalLeaves(state) || !level.removeBlock(pos, false)) continue;
            leaves[count++] = pos.getX() - center.getX();
            leaves[count++] = pos.getY() - center.getY();
            leaves[count++] = pos.getZ() - center.getZ();
            leaves[count++] = Block.getId(state);
            if (count == leaves.length) break;
        }
        flower.setUltimateLeaves(java.util.Arrays.copyOf(leaves, count));
        flower.setUltimateLoad(lifted.size() + count / 4);
    }

    private void moveCaptured(FairyValleyFlower flower, ServerLevel level, int age) {
        var origin = flower.position();
        var mouth = mouthOffset(flower.ultimateYaw(), age).add(origin);
        lifted.removeIf(slot -> {
            var mob = slot.mob();
            if (mob.level() != level || !mob.isAlive() || mob.isRemoved()) {
                LIFTED.remove(mob);
                return true;
            }
            var position = orbit(origin, slot.start(), mouth, age, slot.index() * 4 + 2, true);
            if (!level.hasChunkAt(BlockPos.containing(position))) {
                LIFTED.remove(mob);
                return true;
            }
            mob.setPos(position);
            mob.setDeltaMovement(Vec3.ZERO);
            mob.fallDistance = 0;
            return false;
        });
    }

    private void consume(FairyValleyFlower flower) {
        for (var slot : lifted) {
            LIFTED.remove(slot.mob());
            if (slot.mob().isAlive() && slot.mob().level() == flower.level()) slot.mob().discard();
        }
        lifted.clear();
        flower.setUltimateLeaves(new int[0]);
    }

    private void release() {
        for (var slot : lifted) LIFTED.remove(slot.mob());
        lifted.clear();
    }

    private static ServerPlayer target(FairyValleyFlower flower, ServerLevel level) {
        return (ServerPlayer) level.getNearestPlayer(flower.getX(), flower.getY(), flower.getZ(), 24,
                entity -> entity instanceof ServerPlayer player && player.isAlive() && !player.isCreative()
                        && !player.isSpectator() && !player.isChangingDimension() && flower.hasLineOfSight(player));
    }

    private static float aim(FairyValleyFlower flower, ServerPlayer target) {
        return (float) (Mth.atan2(flower.getX() - target.getX(), target.getZ() - flower.getZ()) * Mth.RAD_TO_DEG);
    }

    public static float pitch(float age) {
        if (age < LOCK - 4) return -17 * ease(age / 25);
        if (age < FIRE) return Mth.lerp(ease((age - LOCK + 4) / (FIRE - LOCK + 4)), -17, 24);
        return 24 * (1 - ease((age - END) / RECOVERY));
    }

    public static Vec3 mouthOffset(float yaw, float age) {
        var pivot = FairyValleyFlowerPetalSpin.HEAD_PIVOT;
        return pivot.add(MOUTH.subtract(pivot).xRot(-pitch(age) * Mth.DEG_TO_RAD)).yRot(-yaw * Mth.DEG_TO_RAD);
    }

    public static Vec3 orbit(Vec3 origin, Vec3 start, Vec3 mouth, float age, int index, boolean mob) {
        double theta = (age - DRAW) * .20 + index * 2.39996;
        double tier = (index % 7) / 6.0;
        double radius = 2.6 + 2.2 * tier;
        double height = 11.85 + tier * 3.2 + Math.sin(theta * .7) * .36;
        var cloud = origin.add(radius * Math.cos(theta), height, radius * Math.sin(theta));
        if (age >= INHALE) {
            float drawIn = ease((age - INHALE - (index % 4)) / (LOCK - INHALE - 3F));
            return cloud.lerp(mouth.add(0, mob ? -.42 : 0, 0), drawIn);
        }
        return start.lerp(cloud, ease((age - DRAW - index % 8) / 33));
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    @SubscribeEvent
    public static void suspendMobTick(EntityTickEvent.Pre event) {
        if (!event.getEntity().level().isClientSide() && event.getEntity().isAlive() && LIFTED.contains(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        LIFTED.removeIf(e -> e.level().getServer() == event.getServer());
    }

    private record Lifted(LivingEntity mob, Vec3 start, int index) {}
}
