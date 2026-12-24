package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.event.ConfirmedDeathEffects;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.reward.SteveRewardData;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class StevePowerOrb extends Entity {
    public static final float DIAMETER = 3;
    private static final String RECIPIENTS = "Recipients";
    private final Set<UUID> recipients = new HashSet<>();
    private boolean openClaim;

    public StevePowerOrb(EntityType<? extends StevePowerOrb> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof SteveEntity steve) || !steve.isPhaseTwo()
                || StevePhaseTransition.canBypass(event.getSource()) || !(steve.level() instanceof ServerLevel level)) return;
        // SteveEntity.hurt records the final hit after die() returns. Read the roster at confirmation.
        ConfirmedDeathEffects.defer(event, "steve_defeat", () -> {
            for (UUID participant : steve.rewardParticipants()) {
                MathAdvancements.award(level.getServer(), participant, "digital/steve");
            }
        });
        if (level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            Vec3 position = steve.position();
            ConfirmedDeathEffects.defer(event, "steve_russell_orb", () -> leaveAt(level, position, steve));
        }
    }

    private static void leaveAt(ServerLevel level, Vec3 position, SteveEntity steve) {
        var orb = ModEntities.STEVE_POWER_ORB.get().create(level);
        if (orb == null) return;
        orb.recipients.addAll(steve.rewardParticipants());
        orb.openClaim = orb.recipients.isEmpty();
        orb.setPos(position.x, FourPowerOrb.surfaceUnder(level, orb, position) + .5, position.z);
        level.addFreshEntity(orb);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        double radius = DIAMETER / 2;
        Vec3 center = position().add(0, radius, 0);
        for (ServerPlayer player : server.getEntitiesOfClass(ServerPlayer.class, getBoundingBox(),
                p -> p.isAlive() && !p.isFakePlayer() && !p.isCreative() && !p.isSpectator())) {
            if ((!openClaim && !recipients.contains(player.getUUID()))
                    || !FourPowerOrb.touches(center, player.getBoundingBox(), radius)) {
                continue;
            }
            SteveRewardData.claim(player);
            recipients.remove(player.getUUID());
            if (recipients.isEmpty()) {
                discard();
                return;
            }
        }
    }

    static void writePlayers(CompoundTag tag, String key, Set<UUID> players) {
        if (players.isEmpty()) return;
        var list = new ListTag();
        for (UUID uuid : players) list.add(NbtUtils.createUUID(uuid));
        tag.put(key, list);
    }

    static void readPlayers(CompoundTag tag, String key, Set<UUID> players) {
        players.clear();
        for (Tag entry : tag.getList(key, Tag.TAG_INT_ARRAY)) {
            if (entry instanceof IntArrayTag uuid && uuid.size() == 4) players.add(NbtUtils.loadUUID(uuid));
        }
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        readPlayers(tag, RECIPIENTS, recipients);
        openClaim = tag.getBoolean("OpenClaim");
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        writePlayers(tag, RECIPIENTS, recipients);
        tag.putBoolean("OpenClaim", openClaim);
    }
}
