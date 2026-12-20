package com.freshfish.mathmaster.advancement;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.freshfish.mathmaster.entity.CaptiveGirlEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/** A conversation belongs to one player, one captive and one natural scaffold. */
public final class ScaffoldWitness extends SavedData {
    private static final ResourceLocation SCAFFOLD =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "trials/substitution_scaffold");
    private static final String SITE = "mathmaster_scaffold_origin";
    private static final String UNKNOWN = "algebra/unknown";
    private static final Factory<ScaffoldWitness> FACTORY = new Factory<>(ScaffoldWitness::new, ScaffoldWitness::load);
    private record Conversation(UUID girl, UUID player) {}
    private final Map<Long, Set<Conversation>> sites = new HashMap<>();

    private static ScaffoldWitness get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "mathmaster_scaffold_witnesses");
    }

    // The altar and cage can be in different chunks. Use their common structure start, never distance.
    private static OptionalLong site(ServerLevel level, BlockPos pos) {
        if (!Level.NETHER.equals(level.dimension()) || !level.hasChunkAt(pos)) return OptionalLong.empty();
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(SCAFFOLD);
        if (structure == null) return OptionalLong.empty();
        var start = level.structureManager().getStructureWithPieceAt(pos, structure);
        return start.isValid() ? OptionalLong.of(start.getChunkPos().toLong()) : OptionalLong.empty();
    }

    public static void onConversation(CaptiveGirlEntity girl, ServerPlayer player) {
        if (!girl.isAlive() || !player.isAlive() || player.isSpectator() || player.isFakePlayer()) return;
        site(player.serverLevel(), girl.blockPosition()).ifPresent(origin -> {
            var tag = girl.getPersistentData();
            if (tag.contains(SITE, Tag.TAG_LONG) && tag.getLong(SITE) != origin) return;
            EndParadox.onCaptive(player);
            if (MathAdvancements.completed(player, UNKNOWN)) return;
            tag.putLong(SITE, origin);
            var data = get(player.serverLevel());
            var visitors = data.sites.computeIfAbsent(origin, ignored -> new HashSet<>());
            if (visitors.add(new Conversation(girl.getUUID(), player.getUUID()))) data.setDirty();
        });
    }

    public static void onSummoned(ServerLevel level, BlockPos altar, AlgebraCondemnedEntity boss) {
        site(level, altar).ifPresent(origin -> boss.getPersistentData().putLong(SITE, origin));
    }

    // Invalidate on confirmed death or destruction, never on a routine chunk unload.
    public static void onCaptiveLost(CaptiveGirlEntity girl) {
        if (!(girl.level() instanceof ServerLevel level)) return;
        var tag = girl.getPersistentData();
        if (!tag.contains(SITE, Tag.TAG_LONG)) return;
        long origin = tag.getLong(SITE);
        tag.remove(SITE);
        var data = get(level);
        var visitors = data.sites.get(origin);
        if (visitors == null) return;
        if (visitors.removeIf(c -> c.girl().equals(girl.getUUID()))) data.setDirty();
        if (visitors.isEmpty()) data.sites.remove(origin);
    }

    public static void onBossDeath(AlgebraCondemnedEntity boss, Set<UUID> contributors) {
        if (contributors.isEmpty() || !(boss.level() instanceof ServerLevel level)) return;
        var tag = boss.getPersistentData();
        if (!tag.contains(SITE, Tag.TAG_LONG)) return;
        long origin = tag.getLong(SITE);
        var data = get(level);
        var visitors = data.sites.get(origin);
        if (visitors == null) return;
        Set<UUID> eligible = new HashSet<>();
        for (var visit : visitors) {
            if (contributors.contains(visit.player())) eligible.add(visit.player());
        }
        if (eligible.isEmpty()) return;
        visitors.removeIf(c -> eligible.contains(c.player()));
        if (visitors.isEmpty()) data.sites.remove(origin);
        data.setDirty();
        for (UUID player : eligible) MathAdvancements.award(level.getServer(), player, UNKNOWN);
    }

    private static ScaffoldWitness load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new ScaffoldWitness();
        var list = tag.getList("visits", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            var visit = list.getCompound(i);
            if (visit.contains("site", Tag.TAG_LONG) && visit.hasUUID("girl") && visit.hasUUID("player")) {
                data.sites.computeIfAbsent(visit.getLong("site"), ignored -> new HashSet<>())
                        .add(new Conversation(visit.getUUID("girl"), visit.getUUID("player")));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        sites.forEach((origin, visitors) -> visitors.forEach(c -> {
            var visit = new CompoundTag();
            visit.putLong("site", origin);
            visit.putUUID("girl", c.girl());
            visit.putUUID("player", c.player());
            list.add(visit);
        }));
        tag.put("visits", list);
        return tag;
    }
}
