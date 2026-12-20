package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModEntities;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Both forms summon the same clones through the same placement rules. */
public final class FourSummon {
    public static final int FIRST_CLAP = 12;
    public static final int SECOND_CLAP = 23;
    public static final int END_TICK = 31;
    public static final int ARMED_RAISE = 8;
    public static final int ARMED_CALL = 32;
    public static final int ARMED_END = 44;
    public static final int ARMED_VISUAL_TICKS = 24;
    static final double SPAWN_RADIUS = 8;
    private static final int COOLDOWN_TICKS = 60 * 20;
    private static final double HISTORY_RADIUS = 24;
    private static final int[] HEIGHT_OFFSETS = {0, 1, -1, 2, -2, 3, -3, 4, -4};
    private final FourEntity owner;
    private int elapsed = -1;
    private int cooldown;
    private int armedCooldown;

    FourSummon(FourEntity owner) {
        this.owner = owner;
    }

    boolean ready() {
        return elapsed < 0 && cooldown == 0;
    }

    boolean armedReady() {
        return elapsed < 0 && armedCooldown == 0 && owner.isArmedForm() && owner.hasCombatSupport()
                && owner.canPursue() && !owner.isPortalHandBusy() && !owner.isRailgunBracing();
    }

    boolean startArmed() {
        if (!armedReady()) return false;
        start();
        owner.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .9F, .78F);
        return true;
    }

    void start() {
        owner.prepareDuelCast();
        elapsed = 0;
        owner.setSummonFrame(1);
    }

    void tickCooldown() {
        if (cooldown > 0) cooldown = Math.max(0, cooldown - owner.attackCooldownStep());
        if (armedCooldown > 0) armedCooldown--;
    }

    boolean tick(Player target) {
        if (elapsed < 0) return false;
        boolean armed = owner.isArmedForm();
        boolean canCast = armed ? owner.canPursue() && owner.hasCombatSupport()
                && BossCombat.valid(owner, target, FourDuel.TARGET_RANGE) : owner.canStartDuelAction();
        if (!canCast || ++elapsed >= (armed ? ARMED_END : END_TICK)) {
            cancel();
            return false;
        }
        if (!armed && (elapsed == FIRST_CLAP || elapsed == SECOND_CLAP)) {
            owner.playSound(SoundEvents.BAMBOO_WOOD_HIT, .9F, elapsed == FIRST_CLAP ? 1.05F : .92F);
        }
        if (elapsed == (armed ? ARMED_CALL : SECOND_CLAP)) {
            summon(target);
            if (armed) {
                armedCooldown = COOLDOWN_TICKS;
                owner.playSound(SoundEvents.BEACON_POWER_SELECT, 1.05F, .85F);
                owner.playSound(SoundEvents.TRIDENT_RIPTIDE_2.value(), .8F, 1.18F);
            } else cooldown = COOLDOWN_TICKS;
        }
        owner.setSummonFrame(elapsed + 1);
        return true;
    }

    void cancel() {
        if (elapsed < 0) return;
        elapsed = -1;
        owner.setSummonFrame(0);
    }

    int count(ServerLevel level) {
        boolean remembered = level.players().stream().anyMatch(player -> player.isAlive() && !player.isRemoved() && !player.isCreative()
                && !player.isSpectator() && owner.distanceToSqr(player) <= HISTORY_RADIUS * HISTORY_RADIUS
                && player.getData(ModAttachments.KILLED_CAPTIVE_GIRL));
        return (owner.isArmedForm() ? 3 : 2) + (remembered ? 2 : 0);
    }

    private void summon(Player target) {
        if (!(owner.level() instanceof ServerLevel level)) return;
        int count = count(level);
        var sites = new ArrayList<Vec3>(count);
        var random = owner.getRandom();
        for (int attempt = 0; sites.size() < count && attempt < 96; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = SPAWN_RADIUS * Math.sqrt(random.nextDouble());
            int x = Mth.floor(owner.getX() + Math.cos(angle) * radius);
            int z = Mth.floor(owner.getZ() + Math.sin(angle) * radius);
            Vec3 site = place(level, target, x, z);
            if (site != null) sites.add(site);
        }
        owner.showSummonSites(sites);
    }

    private Vec3 place(ServerLevel level, Player target, int x, int z) {
        int baseY = owner.getBlockY() - 1;
        for (int offset : HEIGHT_OFFSETS) {
            BlockPos floor = new BlockPos(x, baseY + offset, z);
            if (!level.hasChunkAt(floor) || level.isOutsideBuildHeight(floor)
                    || !level.getFluidState(floor).isEmpty()) continue;
            var shape = level.getBlockState(floor).getCollisionShape(level, floor);
            double height = shape.max(Direction.Axis.Y, .5, .5);
            if (height <= 0 || !Double.isFinite(height)) continue;
            double y = floor.getY() + height;
            double px = x + .5, pz = z + .5;
            if (owner.distanceToSqr(px, y, pz) > SPAWN_RADIUS * SPAWN_RADIUS) continue;
            AABB box = ModEntities.FOUR_CLONE_1.get().getDimensions().makeBoundingBox(px, y, pz);
            if (box.maxY > level.getMaxBuildHeight() || !level.getWorldBorder().isWithinBounds(box)
                    || !level.noCollision(box) || level.containsAnyLiquid(box)
                    || !level.getEntities(owner, box.inflate(.15), entity -> entity.isAlive()).isEmpty()
                    || owner.getBoundingBox().intersects(box)) continue;
            var clone = ModEntities.FOUR_CLONE_1.get().create(level);
            if (clone == null) return null;
            clone.moveTo(px, y, pz, owner.getYRot(), 0);
            clone.assign(owner, target);
            return level.addFreshEntity(clone) ? clone.position() : null;
        }
        return null;
    }
}
