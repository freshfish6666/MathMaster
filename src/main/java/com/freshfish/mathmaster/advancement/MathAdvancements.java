package com.freshfish.mathmaster.advancement;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.intelligence.IntelligenceManager;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import com.freshfish.mathmaster.reward.SteveRewardData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Parents determine the vanilla layout only. Each action earns its own criterion. */
public final class MathAdvancements {
    private static final Set<String> SOLUTIONS = Set.of("digital/zenith", "digital/flower", "digital/zero", "digital/steve");

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, path);
    }

    public static boolean completed(ServerPlayer player, String path) {
        var entry = player.server.getAdvancements().get(id(path));
        return entry != null && player.getAdvancements().getOrStartProgress(entry).isDone();
    }

    public static void award(ServerPlayer player, String path) {
        if (player.isFakePlayer()) return;
        var entry = player.server.getAdvancements().get(id(path));
        String criterion = path.equals("quiz/root") ? "answered_question" : "completed";
        if (entry == null || !entry.value().criteria().containsKey(criterion)
                || player.getAdvancements().getOrStartProgress(entry).isDone()) return;
        if (player.getAdvancements().award(entry, criterion)) {
            int xp = switch (path) {
                case "geometry/qed", "algebra/release", "end/defeat", "digital/flower", "digital/steve" -> 20;
                case "geometry/mental_math", "axiom/encyclopedia", "end/converge", "digital/zenith", "digital/zero" -> 10;
                default -> 0;
            };
            if (xp > 0) IntelligenceManager.addExperience(player, xp);
            if (SOLUTIONS.contains(path)) recordSolution(player, path);
        }
    }

    private static void recordSolution(ServerPlayer player, String path) {
        var finale = player.server.getAdvancements().get(id("digital/solutions"));
        String criterion = path.substring("digital/".length());
        if (finale != null && finale.value().criteria().containsKey(criterion)) {
            player.getAdvancements().award(finale, criterion);
        }
    }

    /** Growth, rituals and linked deaths may finish after the participant has logged out. */
    public static void award(MinecraftServer server, UUID owner, String path) {
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null) {
            award(player, path);
        } else {
            Pending.get(server).queue(owner, path, 0);
        }
    }

    public static void afterScene(ServerPlayer player, String path, int ticks) {
        if (!player.isFakePlayer()) afterScene(player.server, player.getUUID(), path, ticks);
    }

    public static void afterScene(MinecraftServer server, UUID owner, String path, int ticks) {
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null && (player.isFakePlayer() || completed(player, path))) return;
        Pending.get(server).queue(owner, path, server.overworld().getGameTime() + ticks);
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        deliverDue(server, server.overworld().getGameTime());
    }

    public static void deliverDue(MinecraftServer server, long now) {
        Pending data = Pending.get(server);
        if (now < data.nextDue) return;
        data.nextDue = Long.MAX_VALUE;
        // Resolve just the short-lived show queue. Offline players use the normal login path.
        var ready = new LinkedHashSet<Grant>();
        data.scenes.forEach((grant, due) -> {
            if (due <= now) ready.add(grant);
            else data.nextDue = Math.min(data.nextDue, due);
        });
        for (var grant : ready) {
            data.scenes.remove(grant);
            data.setDirty();
            award(server, grant.player(), grant.path());
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isFakePlayer()) return;
        Pending data = Pending.get(player.server);
        var paths = data.entries.remove(player.getUUID());
        if (paths != null) {
            data.setDirty();
            paths.forEach(path -> award(player, path));
        }
        // Only backfill facts that can be reconstructed from pre-advancement saves.
        if (SteveRewardData.hasAbsorbed(player) && !data.scenes.containsKey(new Grant(player.getUUID(), "digital/hello")))
            award(player, "digital/hello");
        var insight = player.getData(ModAttachments.INSIGHT_RESULTS);
        if (insight.hasUnlockedNAltar()) award(player, "geometry/attention");
        if (insight.getDistinctEntityTypeCount() > 0) award(player, "insight/first");
        int iq = IntelligenceManager.get(player).getIq();
        if (iq >= 60) award(player, "quiz/sapiens");
        if (iq >= 100) award(player, "quiz/genius");
        if (DigitalPollutionManager.isHigh(player)) award(player, "pollution/trouble");
    }

    private record Grant(UUID player, String path) {}

    private static final class Pending extends SavedData {
        private static final Factory<Pending> FACTORY = new Factory<>(Pending::new, Pending::load);
        // Zero means offline delivery. A positive time keeps a toast out of an in-progress cinematic.
        private final Map<UUID, Set<String>> entries = new HashMap<>();
        private final Map<Grant, Long> scenes = new LinkedHashMap<>();
        private long nextDue = Long.MAX_VALUE;

        void queue(UUID owner, String path, long due) {
            if (due == 0) {
                if (!entries.computeIfAbsent(owner, ignored -> new LinkedHashSet<>()).add(path)) return;
            } else {
                if (scenes.putIfAbsent(new Grant(owner, path), due) != null) return;
                nextDue = Math.min(nextDue, due);
            }
            setDirty();
        }

        static Pending get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "mathmaster_pending_advancements");
        }

        static Pending load(CompoundTag tag, HolderLookup.Provider registries) {
            Pending data = new Pending();
            var list = tag.getList("entries", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                String path = entry.getString("path");
                if (entry.hasUUID("player") && !path.isEmpty() && ResourceLocation.isValidPath(path)) {
                    data.queue(entry.getUUID("player"), path, Math.max(0L, entry.getLong("due")));
                }
            }
            data.setDirty(false);
            return data;
        }

        private static CompoundTag saveGrant(UUID player, String path, long due) {
            var entry = new CompoundTag();
            entry.putUUID("player", player);
            entry.putString("path", path);
            if (due > 0) entry.putLong("due", due);
            return entry;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            entries.forEach((player, paths) -> paths.forEach(path -> list.add(saveGrant(player, path, 0))));
            scenes.forEach((grant, due) -> list.add(saveGrant(grant.player(), grant.path(), due)));
            tag.put("entries", list);
            return tag;
        }
    }
}
