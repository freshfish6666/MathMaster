package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.block.DigitalPortalOpening;
import com.freshfish.mathmaster.event.AccessoryRules;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.network.FourPowerPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;

/** A stationary, shared reward. Each player records their own absorption. */
public final class FourPowerOrb extends Entity {
    public static final float DIAMETER = 3F;
    private static final double RADIUS = DIAMETER / 2;
    private static final double GROUND_CLEARANCE = .5;
    private static final int SEARCH_RETRY_TICKS = 40;

    private BlockPos throne;
    private BlockPos deathSite;
    private boolean portalOpened;
    private int nextSearch;

    public FourPowerOrb(EntityType<? extends FourPowerOrb> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    static void leaveAt(ServerLevel level, Vec3 position, BlockPos throne) {
        var orb = ModEntities.FOUR_POWER_ORB.get().create(level);
        if (orb == null) return;
        orb.throne = throne.immutable();
        orb.setPos(position);
        orb.placeAboveGround(level);
        level.addFreshEntity(orb);
    }

    private void placeAboveGround(ServerLevel level) {
        deathSite = blockPosition();
        Vec3 position = position();
        setPos(position.x, surfaceUnder(level, this, position) + GROUND_CLEARANCE, position.z);
    }

    static double surfaceUnder(ServerLevel level, Entity entity, Vec3 position) {
        double surface = position.y;
        if (surface > level.getMinBuildHeight()) {
            var context = CollisionContext.of(entity);
            var hit = level.clip(new ClipContext(position.add(0, .01, 0),
                    new Vec3(position.x, level.getMinBuildHeight(), position.z),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context));
            if (hit.getType() == HitResult.Type.BLOCK) {
                surface = hit.getLocation().y;
                if (hit.isInside()) {
                    // A long ray starting just above the surface can report its inset sample.
                    BlockPos block = hit.getBlockPos();
                    var shape = level.getBlockState(block).getCollisionShape(level, block, context);
                    double top = shape.max(Direction.Axis.Y, position.z - block.getZ(), position.x - block.getX());
                    if (Double.isFinite(top)) surface = block.getY() + top;
                }
            }
        }
        return surface;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (deathSite == null) placeAboveGround(server); // Old saved orbs are positioned once on load.
        Vec3 center = position().add(0, RADIUS, 0);
        for (ServerPlayer player : server.getEntitiesOfClass(ServerPlayer.class, getBoundingBox(),
                p -> p.isAlive() && !p.isSpectator() && !p.isFakePlayer() && touches(center, p.getBoundingBox(), RADIUS))) {
            if (!portalOpened && tickCount >= nextSearch) {
                nextSearch = tickCount + SEARCH_RETRY_TICKS;
                portalOpened = DigitalPortalOpening.openNearest(server, deathSite, throne);
            }
            if (!player.getData(ModAttachments.FOUR_POWER)) {
                player.setData(ModAttachments.FOUR_POWER, true);
                AccessoryRules.syncPowerSlots(player);
                if (player.connection != null && player.connection.hasChannel(FourPowerPayload.TYPE)) {
                    PacketDistributor.sendToPlayer(player, FourPowerPayload.INSTANCE);
                }
            }
        }
    }

    static boolean touches(Vec3 center, AABB box, double radius) {
        double x = center.x - Math.clamp(center.x, box.minX, box.maxX);
        double y = center.y - Math.clamp(center.y, box.minY, box.maxY);
        double z = center.z - Math.clamp(center.z, box.minZ, box.maxZ);
        return x * x + y * y + z * z <= radius * radius;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        throne = NbtUtils.readBlockPos(tag, "Throne").orElse(null);
        deathSite = NbtUtils.readBlockPos(tag, "DeathSite").orElse(null);
        portalOpened = tag.getBoolean("PortalOpened");
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (throne != null) tag.put("Throne", NbtUtils.writeBlockPos(throne));
        if (deathSite != null) tag.put("DeathSite", NbtUtils.writeBlockPos(deathSite));
        tag.putBoolean("PortalOpened", portalOpened);
    }
}
