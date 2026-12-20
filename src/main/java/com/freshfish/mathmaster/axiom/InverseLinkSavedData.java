package com.freshfish.mathmaster.axiom;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class InverseLinkSavedData extends SavedData {
    private static final String DATA_NAME = "mathmaster_additive_inverse_links";
    private static final Factory<InverseLinkSavedData> FACTORY = new Factory<>(
            InverseLinkSavedData::new,
            InverseLinkSavedData::load
    );

    private final Set<InversePair> links = new HashSet<>();
    private final Map<UUID, PendingDeath> pendingDeaths = new HashMap<>();

    public static InverseLinkSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public boolean isLinked(UUID entityId) {
        return this.links.stream().anyMatch(pair -> pair.contains(entityId));
    }

    public boolean link(UUID first, UUID second, UUID caster) {
        if (first.equals(second) || this.isLinked(first) || this.isLinked(second)) {
            return false;
        }
        this.links.add(InversePair.of(first, second, caster));
        this.setDirty();
        return true;
    }

    public InversePair breakLink(UUID entityId) {
        InversePair pair = this.links.stream()
                .filter(candidate -> candidate.contains(entityId))
                .findFirst()
                .orElse(null);
        if (pair == null) {
            return null;
        }
        this.links.remove(pair);
        this.setDirty();
        return pair;
    }

    public List<InversePair> links() {
        return List.copyOf(this.links);
    }

    void addPendingDeath(UUID entityId, PendingDeath pending) {
        this.pendingDeaths.put(entityId, pending);
        this.setDirty();
    }

    PendingDeath consumePendingDeath(UUID entityId) {
        PendingDeath pending = this.pendingDeaths.remove(entityId);
        if (pending != null) this.setDirty();
        return pending;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag linkTags = new ListTag();
        for (InversePair pair : this.links) {
            CompoundTag pairTag = new CompoundTag();
            pairTag.putUUID("first", pair.first);
            pairTag.putUUID("second", pair.second);
            if (pair.caster != null) pairTag.putUUID("caster", pair.caster);
            linkTags.add(pairTag);
        }
        tag.put("links", linkTags);

        ListTag pendingTags = new ListTag();
        this.pendingDeaths.forEach((entityId, pending) -> {
            CompoundTag pendingTag = new CompoundTag();
            pendingTag.putUUID("entity", entityId);
            if (pending.confirmedCaster != null) pendingTag.putUUID("caster", pending.confirmedCaster);
            pendingTags.add(pendingTag);
        });
        tag.put("pending_deaths", pendingTags);
        return tag;
    }

    private static InverseLinkSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        InverseLinkSavedData data = new InverseLinkSavedData();
        ListTag linkTags = tag.getList("links", Tag.TAG_COMPOUND);
        for (int index = 0; index < linkTags.size(); index++) {
            CompoundTag pairTag = linkTags.getCompound(index);
            if (pairTag.hasUUID("first") && pairTag.hasUUID("second")) {
                UUID first = pairTag.getUUID("first");
                UUID second = pairTag.getUUID("second");
                if (!first.equals(second)) {
                    data.links.add(InversePair.of(first, second, caster(pairTag)));
                }
            }
        }
        ListTag pendingTags = tag.getList("pending_deaths", Tag.TAG_COMPOUND);
        for (int index = 0; index < pendingTags.size(); index++) {
            CompoundTag pendingTag = pendingTags.getCompound(index);
            if (pendingTag.hasUUID("entity")) {
                var pending = new PendingDeath();
                pending.confirmedCaster = caster(pendingTag);
                data.pendingDeaths.put(pendingTag.getUUID("entity"), pending);
            }
        }
        return data;
    }

    private static UUID caster(CompoundTag tag) {
        return tag.hasUUID("caster") ? tag.getUUID("caster") : null;
    }

    // The second mob may die immediately, before the first death event is final.
    static final class PendingDeath {
        UUID confirmedCaster;
        boolean partnerKilled;
    }

    public record InversePair(UUID first, UUID second, UUID caster) {
        private static InversePair of(UUID first, UUID second, UUID caster) {
            return first.compareTo(second) <= 0
                    ? new InversePair(first, second, caster)
                    : new InversePair(second, first, caster);
        }

        public boolean contains(UUID entityId) {
            return this.first.equals(entityId) || this.second.equals(entityId);
        }

        public UUID other(UUID entityId) {
            return this.first.equals(entityId) ? this.second : this.first;
        }
    }
}
