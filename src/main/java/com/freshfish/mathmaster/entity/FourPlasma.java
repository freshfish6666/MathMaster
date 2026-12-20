package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.block.DigitallyPollutedEndStoneBlock;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.init.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

public final class FourPlasma {
    public static final int IDLE = 0, RETREAT = 1, RISE = 2, CHARGE = 3, BURST = 4, SHATTER = 5, FALL = 6, STUN = 7;
    public static final int STRIDE = 256;
    public static final int CHARGE_TICKS = 150;
    public static final int BURST_TICKS = 60;
    static final int BURST_WAVES = 36;
    static final int SEEKING_WAVES = 4;
    public static final int STUN_TICKS = 60;
    public static final double RANGE = 24;
    public static final double BURST_RADIUS = 12;
    public static final double ORB_HEIGHT = 6.15;
    private static final int COOLDOWN = 90 * 20;
    private static final int WALL_LIFETIME = 320;
    private static final String SAVE_KEY = "MathMasterPlasma";
    private static final double RISE_HEIGHT = 3;
    private static final double[] HEIGHTS = {RISE_HEIGHT, 2, 1};

    private final FourEntity owner;
    private final List<BlockPos> wall = new ArrayList<>();
    private FourDamage.HitLimit chargeHits;
    private FourDamage.HitLimit seekingHits;
    private List<? extends Player> seekingTargets = List.of();
    private int stage;
    private int frame;
    private int cooldown;
    private int pressure;
    private int recentHeavyHit;
    private float chargeDamage;
    private boolean interrupted;
    private double top;
    private double floor;
    private float lookPitch;
    private Player target;

    FourPlasma(FourEntity owner) { this.owner = owner; }

    void damage(float healthLost) {
        if (healthLost <= 0) return;
        float max = owner.getMaxHealth();
        if (stage == CHARGE || stage == RISE) {
            chargeDamage += healthLost;
            if (chargeDamage + Math.ulp(max) >= max * .035F) interrupt();
        } else if (!active() && healthLost > max * .08F + Math.ulp(max)) {
            recentHeavyHit = 100;
        }
    }

    void tickTimers() {
        if (cooldown > 0) cooldown--;
        if (recentHeavyHit > 0) recentHeavyHit--;
    }

    boolean wantsCast() {
        if (cooldown > 0 || !owner.canStartDuelAction()) return false;
        if (owner.tickCount % 10 != 0) return false;
        float chance = .012F + .12F * (pressure / 1200F);
        return owner.getRandom().nextFloat() < (recentHeavyHit > 0 ? .72F : chance);
    }

    void buildPressure() { pressure = Math.min(pressure + 1, 1200); }

    void start(Player target) {
        this.target = target;
        pressure = 0;
        recentHeavyHit = 0;
        cooldown = COOLDOWN;
        chargeDamage = 0;
        interrupted = false;
        enter(RETREAT);
    }

    boolean active() { return stage != IDLE; }

    void afterRetreat() {
        if (!owner.canDuel() || !BossCombat.valid(owner, target, RANGE + 7)) {
            end();
            return;
        }
        floor = owner.getY();
        top = floor;
        for (double height : HEIGHTS) {
            if (clearAbove(height + .05)) {
                top += height;
                break;
            }
        }
        if (top == floor) {
            end();
            return;
        }
        placeWall();
        lookPitch = owner.getXRot();
        owner.playSound(SoundEvents.WARDEN_ATTACK_IMPACT, .95F, .69F);
        enter(RISE);
        owner.setDeltaMovement(0, Math.min(.57, top - floor), 0);
        owner.hasImpulse = true;
    }

    void tick() {
        if (!owner.isAlive()) {
            end();
            return;
        }
        if ((stage == RISE || stage == CHARGE) && !owner.canPursue()) interrupt();
        if (stage == RISE || stage == CHARGE) trackPlayer();
        frame++;
        switch (stage) {
            case RISE -> {
                double remaining = top - owner.getY();
                if (remaining <= .04) {
                    hover();
                    owner.playSound(SoundEvents.BEACON_POWER_SELECT, .9F, .65F);
                    enter(CHARGE);
                } else if (clearAbove(Math.min(.57, remaining))) {
                    owner.setDeltaMovement(0, Math.min(.57, remaining), 0);
                    owner.hasImpulse = true;
                } else interrupt();
            }
            case CHARGE -> {
                hover();
                if (frame >= CHARGE_TICKS) {
                    chargeHits = new FourDamage.HitLimit();
                    seekingHits = new FourDamage.HitLimit();
                    owner.playSound(SoundEvents.TRIDENT_THUNDER.value(), 1.15F, .72F);
                    enter(BURST);
                    damageNearbyPlayers();
                    seekingTargets = owner.level().players().stream()
                            .filter(player -> BossCombat.valid(owner, player, RANGE)).toList();
                    releaseWave();
                    releaseSeekingCharges();
                }
            }
            case BURST -> {
                hover();
                if (frame >= BURST_TICKS) descend();
                else {
                    if (frame * BURST_WAVES / BURST_TICKS != (frame - 1) * BURST_WAVES / BURST_TICKS) releaseWave();
                    if (frame % (BURST_TICKS / SEEKING_WAVES) == 0) releaseSeekingCharges();
                }
            }
            case SHATTER, FALL -> {
                owner.setDeltaMovement(0, Math.min(0, owner.getDeltaMovement().y), 0);
                if (stage == SHATTER && frame >= 8) enter(FALL);
                if (owner.finishDescent(floor)) {
                    if (interrupted) enter(STUN);
                    else end();
                }
            }
            case STUN -> {
                if (frame >= STUN_TICKS) end();
            }
            default -> { }
        }
        publish();
    }

    private void interrupt() {
        if (stage != RISE && stage != CHARGE) return;
        owner.setPlasmaShatterSize(stage == RISE ? .5F : diameter(frame));
        interrupted = true;
        clearWall();
        owner.setDeltaMovement(0, Math.min(0, owner.getDeltaMovement().y), 0);
        owner.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.25F, .65F);
        enter(SHATTER);
    }

    private void descend() {
        clearWall();
        owner.setDeltaMovement(Vec3.ZERO);
        enter(FALL);
    }

    private void hover() {
        owner.setDeltaMovement(Vec3.ZERO);
        owner.fallDistance = 0;
    }

    private void trackPlayer() {
        double range = RANGE + 7;
        if (!BossCombat.valid(owner, target, range)) {
            target = null;
            double nearest = Double.POSITIVE_INFINITY;
            for (Player player : owner.level().players()) {
                if (!BossCombat.valid(owner, player, range)) continue;
                double distance = owner.distanceToSqr(player);
                if (distance < nearest) {
                    nearest = distance;
                    target = player;
                }
            }
        }
        if (target == null) return;
        Vec3 delta = target.getEyePosition().subtract(owner.getEyePosition());
        if (delta.horizontalDistanceSqr() > .0001) {
            float heading = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
            float yaw = Mth.approachDegrees(owner.getYRot(), heading, 16F);
            owner.setYRot(yaw);
            owner.setYBodyRot(yaw);
            owner.setYHeadRot(yaw);
        }
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
        // The vanilla look controller relaxes entity pitch during its AI step.
        lookPitch = Mth.approachDegrees(lookPitch, pitch, 12F);
        owner.setXRot(lookPitch);
    }

    private boolean clearAbove(double height) {
        var box = owner.getBoundingBox().expandTowards(0, height, 0);
        return box.maxY < owner.level().getMaxBuildHeight() && owner.level().noCollision(owner, box);
    }

    private void placeWall() {
        if (!(owner.level() instanceof ServerLevel level)) return;
        Vec3 toward = target.position().subtract(owner.position());
        Direction normal = Direction.getNearest(toward.x, 0, toward.z);
        Direction side = normal.getClockWise();
        BlockPos center = BlockPos.containing(owner.getX() + toward.x * .5, floor, owner.getZ() + toward.z * .5);
        var stone = ModBlocks.DIGITALLY_POLLUTED_END_STONE.get();
        BlockState placement = stone.defaultBlockState().setValue(DigitallyPollutedEndStoneBlock.TEMPORARY, true);
        for (int x = -1; x <= 2; x++) for (int y = 0; y < 4; y++) {
            BlockPos pos = center.relative(side, x).above(y);
            if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.isEmptyBlock(pos) || !level.getEntities(owner, new AABB(pos), Entity::isAlive).isEmpty()
                    || owner.getBoundingBox().intersects(new AABB(pos)) || level.getBlockTicks().hasScheduledTick(pos, stone)) continue;
            BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
            var event = new BlockEvent.EntityPlaceEvent(snapshot, level.getBlockState(pos.below()), owner) {
                @Override public BlockState getPlacedBlock() { return placement; }
                @Override public BlockState getState() { return placement; }
            };
            if (NeoForge.EVENT_BUS.post(event).isCanceled() || !level.isEmptyBlock(pos)) continue;
            if (level.setBlockAndUpdate(pos, placement)) {
                wall.add(pos);
                level.scheduleTick(pos, stone, WALL_LIFETIME);
            }
        }
    }

    private void clearWall() {
        var level = owner.level();
        for (BlockPos pos : wall) {
            if (!level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.DIGITALLY_POLLUTED_END_STONE.get())
                    && state.getValue(DigitallyPollutedEndStoneBlock.TEMPORARY)) {
                level.removeBlock(pos, false);
            }
        }
        wall.clear();
    }

    private void releaseWave() {
        if (!(owner.level() instanceof ServerLevel level)) return;
        Vec3 center = owner.position().add(0, ORB_HEIGHT, 0);
        var random = owner.getRandom();
        double turn = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 7; i++) {
            double angle = turn + i * Math.PI * 2 / 7;
            double radius = 22 * Math.sqrt(random.nextDouble());
            Vec3 aim = new Vec3(radius * Math.cos(angle), floor + .9 - center.y, radius * Math.sin(angle)).normalize();
            var charge = ModEntities.FOUR_PLASMA_CHARGE.get().create(level);
            if (charge != null) {
                charge.launch(owner, center, aim, chargeHits);
                level.addFreshEntity(charge);
            }
        }
    }

    private void releaseSeekingCharges() {
        if (!(owner.level() instanceof ServerLevel level)) return;
        Vec3 center = owner.position().add(0, ORB_HEIGHT, 0);
        int wave = frame / (BURST_TICKS / SEEKING_WAVES);
        for (Player player : seekingTargets) {
            if (!BossCombat.valid(owner, player, RANGE)) continue;
            Vec3 direction = player.getBoundingBox().getCenter().subtract(center).normalize()
                    .yRot((wave % 2 == 0 ? 1 : -1) * (.24F + wave * .04F));
            var charge = ModEntities.FOUR_PLASMA_CHARGE.get().create(level);
            if (charge == null) continue;
            charge.launchSeeking(owner, center, direction, seekingHits, player);
            level.addFreshEntity(charge);
        }
    }

    private void damageNearbyPlayers() {
        for (Player player : owner.level().getEntitiesOfClass(Player.class, owner.getBoundingBox().inflate(BURST_RADIUS),
                candidate -> BossCombat.valid(owner, candidate, BURST_RADIUS))) {
            FourArcMark.plasmaBurst(owner, player, FourDamage.PLASMA_BURST);
        }
    }

    void end() {
        clearWall();
        target = null;
        chargeHits = seekingHits = null;
        seekingTargets = List.of();
        enter(IDLE);
    }

    void save(CompoundTag tag) {
        if (cooldown > 0 || pressure > 0 || active()) {
            tag.putIntArray(SAVE_KEY, new int[]{cooldown, pressure, stage >= RISE && stage <= FALL ? 1 : 0,
                    stage == STUN ? STUN_TICKS - frame : 0});
        }
    }

    void load(CompoundTag tag) {
        end();
        int[] data = tag.getIntArray(SAVE_KEY);
        cooldown = data.length > 0 ? Math.clamp(data[0], 0, COOLDOWN) : 0;
        pressure = data.length > 1 ? Math.clamp(data[1], 0, 1200) : 0;
        recentHeavyHit = 0;
        interrupted = data.length > 2 && data[2] != 0;
        if (interrupted) {
            floor = owner.getY();
            owner.setDeltaMovement(0, Math.min(0, owner.getDeltaMovement().y), 0);
            enter(FALL);
        } else if (data.length > 3 && data[3] > 0) {
            enter(STUN);
            frame = STUN_TICKS - Math.min(data[3], STUN_TICKS);
            publish();
        }
    }

    public static float diameter(float frame) {
        return .5F + 7.5F * Math.clamp(frame / CHARGE_TICKS, 0F, 1F);
    }

    private void enter(int next) {
        stage = next;
        frame = 0;
        publish();
    }

    private void publish() {
        owner.setPlasmaFrame(stage * STRIDE + Math.min(frame, STRIDE - 1));
    }
}
