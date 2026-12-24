package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.entity.FourSoulLock;
import com.freshfish.mathmaster.entity.HarmonicWaveEntity;
import com.freshfish.mathmaster.entity.HarmonicWaveShape;
import com.freshfish.mathmaster.init.ModEnchantments;
import com.freshfish.mathmaster.intelligence.IntelligenceManager;
import com.freshfish.mathmaster.item.HarmonicSwordItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Snapshots the sword before the native swing and commits only on its normal cooldown reset. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class HarmonicSwordAttack {
    private static final double RECOIL_SPEED = .26;
    private static final double REBOUND_SPEED = .15;
    private static final double LANDING_PROBE = 4.0 + 1e-6;
    private static final float REBOUND_PITCH = 60F;
    private static final ThreadLocal<Swing> MELEE = new ThreadLocal<>();
    private HarmonicSwordAttack() {}

    public static void withAttack(Player player, Entity target, Runnable attack) {
        Swing previous = MELEE.get();
        Swing swing = null;
        if (previous == null && player instanceof ServerPlayer server && fullyCharged(server)
                && BetterCombatSwing.canSwingSword(server, target)) {
            var sword = eligibleSword(server);
            if (!sword.isEmpty()) swing = new Swing(server, target, sword);
        }
        if (previous == null && swing == null) {
            attack.run();
            return;
        }
        MELEE.set(swing);
        try {
            attack.run();
        } finally {
            if (previous == null) MELEE.remove();
            else MELEE.set(previous);
        }
    }

    public static void commit(Player player) {
        Swing swing = MELEE.get();
        if (swing == null || swing.player != player) return;
        boolean bladeHit = swing.bladeHit;
        if (BetterCombatSwing.claimWave(swing.player)) launch(swing);
        if (!bladeHit || swing.sword.isEmpty()) return;
        int before = HarmonicSwordItem.charge(swing.sword);
        int after = Math.min(HarmonicSwordItem.MAX_CHARGE, before + IntelligenceManager.getEffectiveIq(swing.player));
        HarmonicSwordItem.setCharge(swing.sword, after);
        if (HarmonicSwordItem.record(swing.sword, swing.target.getType()))
            swing.player.displayClientMessage(Component.translatable("message.mathmaster.harmonic_sword.sampled",
                    swing.target.getType().getDescription()), true);
        if (before < HarmonicSwordItem.MAX_CHARGE && after == HarmonicSwordItem.MAX_CHARGE)
            swing.player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .8F, 1.2F);
        swing.player.getInventory().setChanged();
    }

    @SubscribeEvent
    public static void bladeDamage(LivingDamageEvent.Post event) {
        Swing swing = MELEE.get();
        if (swing == null || !swing.swordInMainHand || swing.target != event.getEntity() || event.getEntity() instanceof Player
                || event.getEntity() instanceof ArmorStand || event.getSource().getDirectEntity() != swing.player
                || !event.getSource().is(DamageTypes.PLAYER_ATTACK)) return;
        if (event.getNewDamage() > 0 || event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0) swing.bladeHit = true;
    }

    public static void swingInAir(ServerPlayer player) {
        swingWithoutTarget(player, true);
    }

    public static void swingAtBlock(ServerPlayer player) {
        swingWithoutTarget(player, false);
    }

    private static void swingWithoutTarget(ServerPlayer player, boolean requireClearAim) {
        if (player.isUsingItem()) return;
        var sword = eligibleSword(player);
        if (sword.isEmpty() || (requireClearAim && !isClearAim(player))) return;
        MannequinJoint.interrupt(player);
        var swing = fullyCharged(player) ? new Swing(player, null, sword) : null;
        // A short tap and an empty swing both reset the attack bar, even before full readiness.
        player.resetAttackStrengthTicker();
        if (swing != null) launch(swing);
    }

    private static boolean isClearAim(ServerPlayer player) {
        Vec3 eyes = player.getEyePosition();
        Vec3 aimed = eyes.add(player.getLookAngle().scale(player.blockInteractionRange()));
        return player.level().hasChunksAt(BlockPos.containing(eyes), BlockPos.containing(aimed))
                && player.level().clip(new ClipContext(eyes, aimed, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player))
                .getType() == HitResult.Type.MISS;
    }

    private static ItemStack eligibleSword(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isAutoSpinAttack()
                && !FourSoulLock.controlled(player) && !com.freshfish.mathmaster.dimension.CourtAudience.watching(player)
                && !com.freshfish.mathmaster.entity.CityHuskFinale.watching(player)
                && !com.freshfish.mathmaster.dimension.MirrorCurse.locked(player)
                ? HarmonicSwordItem.waveSource(player) : ItemStack.EMPTY;
    }

    private static boolean fullyCharged(ServerPlayer player) { return player.getAttackStrengthScale(.5F) >= 1F; }

    private static void launch(Swing swing) {
        var player = swing.player;
        if (!player.isAlive() || player.isRemoved() || player.level() != swing.level || !(swing.damage > 0F)) return;
        boolean launched = false;
        for (int i = 0; i <= swing.split; i++) {
            double lateralOffset = i - swing.split * .5;
            var wave = HarmonicWaveEntity.create(player, swing.origin, swing.yaw, swing.pitch, swing.weapon,
                    swing.damage, swing.empowered, swing.spectrum, swing.split, lateralOffset);
            if (wave != null && swing.level.addFreshEntity(wave) && wave.isAddedToLevel()) launched = true;
        }
        if (!launched) return;
        applyRecoil(player, swing.yaw, swing.pitch);
        if (swing.empowered && !swing.sword.isEmpty()) {
            HarmonicSwordItem.setCharge(swing.sword, 0);
            player.getInventory().setChanged();
        }
        if (swing.empowered) MathAdvancements.award(player, "geometry/fortissimo");
        swing.level.playSound(null, BlockPos.containing(swing.origin), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
                swing.empowered ? .95F : .55F, swing.empowered ? .8F : 1.28F);
    }

    private static void applyRecoil(ServerPlayer player, float yaw, float pitch) {
        // Player movement is client-driven, so start with the last accepted movement.
        Vec3 movement = player.getKnownMovement();
        boolean falling = !player.onGround() && (movement.y < 0 || (movement.y == 0 && player.fallDistance > 0));
        player.resetFallDistance();
        Vec3 velocity = movement.add(Vec3.directionFromRotation(0, yaw).scale(-RECOIL_SPEED));
        if (falling && pitch >= REBOUND_PITCH && hasLandingSurface(player))
            velocity = new Vec3(velocity.x, REBOUND_SPEED, velocity.z);
        player.setDeltaMovement(velocity);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    private static boolean hasLandingSurface(ServerPlayer player) {
        var box = player.getBoundingBox();
        var probe = box.expandTowards(0, -LANDING_PROBE, 0);
        return Shapes.collide(Direction.Axis.Y, box, player.level().getBlockCollisions(player, probe), -LANDING_PROBE)
                > -LANDING_PROBE;
    }

    private static final class Swing {
        final ServerPlayer player;
        final ServerLevel level;
        final Entity target;
        final ItemStack sword, weapon;
        final boolean swordInMainHand, empowered;
        final int spectrum, split;
        final Vec3 origin;
        final float yaw, pitch, damage;
        boolean bladeHit;

        Swing(ServerPlayer player, Entity target, ItemStack sword) {
            this.player = player;
            this.level = player.serverLevel();
            this.target = target;
            var mainHand = player.getMainHandItem();
            this.sword = sword;
            this.swordInMainHand = sword == mainHand;
            this.weapon = mainHand.copy();
            this.empowered = swordInMainHand && HarmonicSwordItem.charge(sword) == HarmonicSwordItem.MAX_CHARGE;
            this.split = empowered ? 0 : Math.min(2, ModEnchantments.level(level.registryAccess(), sword, ModEnchantments.SPECTRAL_SPLIT));
            this.spectrum = HarmonicWaveShape.pack(HarmonicSwordItem.species(sword));
            this.origin = player.getEyePosition().add(0, -.32, 0);
            this.yaw = player.getYRot();
            this.pitch = player.getXRot();
            this.damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        }
    }
}
