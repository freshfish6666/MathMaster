package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

final class FairyValleyFlowerMusicCast {
    private static final int WINDUP = 20;
    private static final int COOLDOWN = 75 * 20;
    private static final double[] RADII = { 8, 7, 9 };
    private static final int[] TURNS = { 0, -15, 15 };
    private static final int[] FLOOR_OFFSETS = { 0, -1, 1, -2, 2, -3, 3 };
    private final Map<UUID, BlockPos> boxes = new LinkedHashMap<>();
    private int brokenVoices;
    private int rewardVoice = -1;
    private long nextCast;
    private long releaseAt = -1;
    private float castYaw;

    void tick(FairyValleyFlower flower, ServerLevel level) {
        long now = level.getGameTime();
        if (!boxes.isEmpty()) {
            boxes.entrySet().removeIf(entry -> {
                var entity = level.getEntity(entry.getKey());
                return entity != null ? !entity.isAlive() : level.areEntitiesLoaded(ChunkPos.asLong(entry.getValue()));
            });
            if (boxes.isEmpty()) nextCast = now + COOLDOWN;
            return;
        }
        if (flower.isNoAi() || level.getDifficulty() == Difficulty.PEACEFUL
                || flower.getHealth() >= flower.getMaxHealth() / 2) {
            releaseAt = -1;
            return;
        }
        if (now < nextCast) return;
        if (releaseAt < 0) {
            var listener = level.getNearestPlayer(flower.getX(), flower.getY(), flower.getZ(), 24,
                    candidate -> candidate instanceof ServerPlayer player
                            && player.isAlive() && !player.isCreative() && !player.isSpectator() && !player.isChangingDimension());
            if (listener == null) {
                nextCast = now + 5;
                return;
            }
            castYaw = (float) (Mth.atan2(flower.getX() - listener.getX(), listener.getZ() - flower.getZ()) * Mth.RAD_TO_DEG);
            releaseAt = now + WINDUP;
            flower.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.45F, .58F);
        } else if (now >= releaseAt) {
            releaseAt = -1;
            summon(flower, level, castYaw);
            if (boxes.isEmpty()) nextCast = now + 40;
        }
    }

    boolean owns(UUID box) { return boxes.containsKey(box); }

    void boxDestroyed(FairyFlowerMusicBox box, long now, boolean playerKilled) {
        if (boxes.remove(box.getUUID()) == null) return;
        if (playerKilled) brokenVoices |= 1 << box.voice();
        if (boxes.isEmpty()) {
            nextCast = now + COOLDOWN;
            // Incomplete casts never overwrite the last trio cleared by players.
            if (brokenVoices == 0b111) rewardVoice = box.voice();
            brokenVoices = 0;
        }
    }

    void forEachLoadedBox(ServerLevel level, Consumer<FairyFlowerMusicBox> action) {
        for (UUID id : boxes.keySet()) {
            if (level.getEntity(id) instanceof FairyFlowerMusicBox box) action.accept(box);
        }
    }

    private void summon(FairyValleyFlower flower, ServerLevel level, float yaw) {
        var placements = new ArrayList<Placement>(3);
        for (int i = 0; i < 3; i++) {
            var place = findPlacement(flower, level, yaw + i * 120);
            if (place == null) return;
            placements.add(place);
        }

        brokenVoices = 0;
        for (int voice = 0; voice < placements.size(); voice++) {
            var place = placements.get(voice);
            var box = ModEntities.FAIRY_FLOWER_MUSIC_BOX.get().create(level);
            if (box == null) continue;
            box.bind(flower, voice, place.anchor());
            boxes.put(box.getUUID(), box.blockPosition());
            if (!level.addFreshEntity(box)) {
                boxes.remove(box.getUUID());
                continue;
            }
            for (var block : place.obstacles()) level.destroyBlock(block, true, flower);
            if (!level.noBlockCollision(box, FairyFlowerMusicBox.hoverBounds(place.anchor()))) {
                boxes.remove(box.getUUID());
                box.discard();
            }
        }
    }

    private static Placement findPlacement(FairyValleyFlower flower, ServerLevel level, float yaw) {
        for (int turn : TURNS) {
            var direction = Vec3.directionFromRotation(0, yaw + turn);
            for (double radius : RADII) {
                Vec3 center = flower.position().add(direction.scale(radius));
                for (int offset : FLOOR_OFFSETS) {
                    var support = BlockPos.containing(center.x, Mth.floor(flower.getY()) + offset - 1, center.z);
                    if (!level.hasChunkAt(support)) continue;
                    var surface = level.getBlockState(support);
                    if (!surface.isFaceSturdy(level, support, Direction.UP) || surface.is(BlockTags.LEAVES)
                            || !surface.getFluidState().isEmpty()) continue;
                    Vec3 anchor = new Vec3(center.x, support.getY() + 1, center.z);
                    var obstacles = placementObstacles(level, flower, FairyFlowerMusicBox.hoverBounds(anchor));
                    if (obstacles != null) return new Placement(anchor, obstacles);
                }
            }
        }
        return null;
    }

    private static List<BlockPos> placementObstacles(ServerLevel level, FairyValleyFlower flower, AABB volume) {
        var min = BlockPos.containing(volume.minX, volume.minY, volume.minZ);
        var max = BlockPos.containing(volume.maxX, volume.maxY, volume.maxZ);
        if (!level.hasChunksAt(min, max) || !level.getWorldBorder().isWithinBounds(volume)
                || level.isOutsideBuildHeight(min) || level.isOutsideBuildHeight(max)) return null;

        var obstacles = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(min, max)) {
            var state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) return null;
            boolean overlaps = state.getCollisionShape(level, pos).toAabbs().stream()
                    .anyMatch(shape -> shape.move(pos).intersects(volume));
            if (!overlaps) continue;
            if (state.hasBlockEntity() || state.is(BlockTags.DRAGON_IMMUNE) || state.getDestroySpeed(level, pos) < 0
                    || !CommonHooks.canEntityDestroy(level, pos, flower)) return null;
            obstacles.add(pos.immutable());
        }
        return obstacles;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putLong("NextCast", nextCast);
        if (!boxes.isEmpty()) tag.putInt("BrokenVoices", brokenVoices);
        if (rewardVoice >= 0) tag.putInt("RewardVoice", rewardVoice);
        var active = new ListTag();
        boxes.forEach((id, pos) -> {
            var entry = new CompoundTag();
            entry.putUUID("Id", id);
            entry.putLong("Pos", pos.asLong());
            active.add(entry);
        });
        tag.put("Boxes", active);
        return tag;
    }

    void load(CompoundTag tag) {
        nextCast = tag.getLong("NextCast");
        brokenVoices = tag.getInt("BrokenVoices") & 0b111;
        rewardVoice = tag.contains("RewardVoice", Tag.TAG_INT) ? tag.getInt("RewardVoice") : -1;
        releaseAt = -1;
        boxes.clear();
        var active = tag.getList("Boxes", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(3, active.size()); i++) {
            var entry = active.getCompound(i);
            if (entry.hasUUID("Id")) boxes.put(entry.getUUID("Id"), BlockPos.of(entry.getLong("Pos")));
        }
    }

    private record Placement(Vec3 anchor, List<BlockPos> obstacles) {}
}
