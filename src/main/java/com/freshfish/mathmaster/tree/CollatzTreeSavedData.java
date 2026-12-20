package com.freshfish.mathmaster.tree;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One dimension-local controller per tree, with independent saved growing branches. */
public final class CollatzTreeSavedData extends SavedData {
    private static final Factory<CollatzTreeSavedData> FACTORY = new Factory<>(CollatzTreeSavedData::new, CollatzTreeSavedData::load);
    private final Map<BlockPos, Tree> trees = new LinkedHashMap<>();
    private final Map<BlockPos, UUID> planters = new LinkedHashMap<>();

    public void recordPlanter(BlockPos sapling, UUID player) {
        planters.put(sapling.immutable(), player);
        setDirty();
    }

    public UUID forgetPlanter(BlockPos sapling) {
        UUID owner = planters.remove(sapling);
        if (owner != null) setDirty();
        return owner;
    }

    public static CollatzTreeSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_collatz_trees");
    }

    public void start(BlockPos root, int initial, long now) {
        start(root, initial, now, false);
    }

    void start(BlockPos root, int initial, long now, boolean forest) {
        start(root, initial, now, forest, null);
    }

    void start(BlockPos root, int initial, long now, boolean forest, UUID planter) {
        Tree tree = new Tree(root, forest);
        tree.planter = planter;
        Branch branch = new Branch(root, initial, Direction.UP);
        branch.tip = root.above(); branch.remaining--; branch.segment.add(branch.tip);
        branch.nextTick = now + CollatzTreeGrowth.LOG_INTERVAL_TICKS;
        tree.branches.add(branch); tree.wood.add(root); tree.wood.add(branch.tip); tree.total = 1;
        trees.put(root, tree); setDirty();
    }

    public boolean isGrowing(BlockPos root) { return trees.containsKey(root); }

    public void removeAt(BlockPos pos) {
        if (trees.values().removeIf(t -> t.wood.contains(pos))) setDirty();
    }

    public void tick(ServerLevel level) {
        long now = level.getGameTime();
        var iterator = trees.values().iterator();
        while (iterator.hasNext()) {
            Tree tree = iterator.next();
            if (!level.hasChunkAt(tree.root)) {
                for (Branch b : tree.branches) pause(b, now);
                continue;
            }
            var family = CollatzTreeFamily.fromRoot(level.getBlockState(tree.root));
            if (family == null) {
                iterator.remove(); setDirty(); continue;
            }
            var children = new ArrayList<Branch>();
            var branches = tree.branches.iterator();
            boolean invalid = false;
            while (branches.hasNext()) {
                Branch b = branches.next();
                if (!level.hasChunkAt(b.node) || b.segment.stream().anyMatch(p -> !level.hasChunkAt(p))) {
                    pause(b, now); continue;
                }
                if (b.pausedAt >= 0) {
                    b.nextTick += Math.max(0, now - b.pausedAt); b.pausedAt = -1; setDirty();
                }
                if (now < b.nextTick) continue;
                if ((!b.node.equals(tree.root) && !level.getBlockState(b.node).is(family.node()))
                        || b.segment.stream().anyMatch(p -> !level.getBlockState(p).is(family.log()))) {
                    invalid = true; break;
                }
                if (b.remaining == -1) {
                    int count = CollatzTreeGrowth.forkCount(level.random.nextInt(100), tree.forkBudget);
                    tree.forkBudget -= count - 1;
                    if (count > 1 && tree.planter != null) {
                        MathAdvancements.award(level.getServer(), tree.planter, "geometry/one_tree");
                        tree.planter = null;
                    }
                    var directions = new ArrayList<Direction>();
                    for (Direction d : Direction.values()) if (d != b.direction.getOpposite()) directions.add(d);
                    for (int i = directions.size()-1; i > 0; i--) java.util.Collections.swap(directions, i, level.random.nextInt(i+1));
                    int value = b.value % 2 == 0 ? b.value / 2 : b.value * 3 + 1;
                    for (int i=0; i<count; i++) {
                        Branch child = new Branch(b.node, value, directions.get(i));
                        child.firstStep = count > 1; child.nextTick = now;
                        if (!advance(level, tree, child, now, family)) children.add(child);
                    }
                    branches.remove(); setDirty();
                } else if (advance(level, tree, b, now, family)) branches.remove();
            }
            tree.branches.addAll(children);
            if (invalid || tree.branches.isEmpty() || tree.total >= tree.maxLogs()) {
                iterator.remove(); setDirty();
            }
        }
    }

    private void pause(Branch b, long now) {
        if (b.pausedAt < 0) { b.pausedAt = now; setDirty(); }
    }

    /** Returns true when this branch has reached one and produced its terminal node. */
    private boolean advance(ServerLevel level, Tree tree, Branch b, long now, CollatzTreeFamily family) {
        b.nextTick = now + CollatzTreeGrowth.LOG_INTERVAL_TICKS;
        setDirty();
        if (tree.total >= tree.maxLogs() && b.remaining > 0) return false;
        Direction direction = CollatzTreeGrowth.choose(level, tree, b);
        if (direction == null) {
            // Natural branches that have no space finish instead of retrying indefinitely.
            return tree.forest && level.hasChunksAt(b.tip.offset(-1, 0, -1), b.tip.offset(1, 0, 1)) && ++b.blocked >= 30;
        }
        b.blocked = 0;
        b.firstStep = false; b.direction = direction; b.tip = b.tip.relative(direction);
        tree.wood.add(b.tip);
        if (b.remaining > 0) {
            CollatzTreeGrowth.log(level, b.tip, direction, family); b.segment.add(b.tip); b.remaining--; tree.total++;
            if (tree.total % 3 == 0) CollatzTreeGrowth.leaves(level, b.tip, direction, false, family);
        } else {
            level.setBlockAndUpdate(b.tip, family.node().defaultBlockState()); b.node = b.tip;
            if (b.value == 1) {
                CollatzTreeGrowth.leaves(level, b.node, direction, true, family); tree.completed++; return true;
            }
            b.remaining = -1; b.nextTick = now + CollatzTreeGrowth.NODE_WAIT_TICKS;
        }
        return false;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag planted = new ListTag();
        planters.forEach((pos, player) -> {
            var entry = new CompoundTag();
            entry.putLong("pos", pos.asLong());
            entry.putUUID("player", player);
            planted.add(entry);
        });
        tag.put("planters", planted);
        ListTag list = new ListTag();
        for (Tree tree : trees.values()) {
            CompoundTag t = new CompoundTag();
            t.putLong("root", tree.root.asLong()); t.putInt("total", tree.total);
            t.putInt("fork_budget", tree.forkBudget); t.putInt("completed", tree.completed);
            if (tree.forest) t.putBoolean("forest", true);
            if (tree.planter != null) t.putUUID("planter", tree.planter);
            t.putLongArray("wood", tree.wood.stream().mapToLong(BlockPos::asLong).toArray());
            ListTag branches = new ListTag();
            for (Branch b : tree.branches) branches.add(saveBranch(b));
            t.put("branches", branches);
            // Retain the former single-tip fields as a readable snapshot of the first active branch.
            if (!tree.branches.isEmpty()) t.merge(saveBranch(tree.branches.getFirst()));
            list.add(t);
        }
        tag.put("trees", list); return tag;
    }

    private static CompoundTag saveBranch(Branch b) {
        CompoundTag t = new CompoundTag();
        t.putLong("node", b.node.asLong()); t.putLong("tip", b.tip.asLong());
        t.putInt("value", b.value); t.putInt("remaining", b.remaining);
        t.putInt("direction", b.direction.ordinal()); t.putLong("next_tick", b.nextTick);
        t.putLong("paused_at", b.pausedAt); t.putBoolean("first_step", b.firstStep);
        if (b.blocked != 0) t.putInt("blocked", b.blocked);
        t.putLongArray("segment", b.segment.stream().mapToLong(BlockPos::asLong).toArray());
        return t;
    }

    public static CollatzTreeSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        var data = new CollatzTreeSavedData();
        var planted = tag.getList("planters", Tag.TAG_COMPOUND);
        for (int i = 0; i < planted.size(); i++) {
            var entry = planted.getCompound(i);
            if (entry.hasUUID("player") && entry.contains("pos", Tag.TAG_LONG))
                data.planters.put(BlockPos.of(entry.getLong("pos")), entry.getUUID("player"));
        }
        var list = tag.getList("trees", Tag.TAG_COMPOUND);
        for (int i=0; i<list.size(); i++) {
            var t = list.getCompound(i);
            Tree tree = new Tree(BlockPos.of(t.getLong("root")), t.getBoolean("forest"));
            if (!tree.forest && t.hasUUID("planter")) tree.planter = t.getUUID("planter");
            tree.total = t.getInt("total");
            int maxForks = tree.forkBudget;
            tree.forkBudget = t.contains("fork_budget") ? Math.clamp(t.getInt("fork_budget"), 0, maxForks) : maxForks;
            tree.completed = Math.clamp(t.getInt("completed"), 0, 50);
            for (long pos : t.getLongArray("wood")) tree.wood.add(BlockPos.of(pos));
            if (t.contains("branches", Tag.TAG_LIST)) {
                var branches = t.getList("branches", Tag.TAG_COMPOUND);
                for (int j=0; j<branches.size(); j++) {
                    Branch b = loadBranch(branches.getCompound(j));
                    if (b != null) tree.branches.add(b);
                }
            } else {
                // Migrate existing single-branch trees without resetting their current segment or timer.
                Branch b = loadBranch(t); if (b != null) tree.branches.add(b);
            }
            if (tree.total < 1 || tree.total > tree.maxLogs() || tree.branches.isEmpty()
                    || tree.branches.size() + tree.completed > maxForks + 1 - tree.forkBudget) continue;
            data.trees.put(tree.root, tree);
        }
        return data;
    }

    private static Branch loadBranch(CompoundTag t) {
        int value = t.getInt("value"), remaining = t.getInt("remaining");
        if (value < 1 || value > CollatzTreeGrowth.MAX_LOGS || remaining < -1 || remaining > value) return null;
        Branch b = new Branch(BlockPos.of(t.getLong("node")), value, Direction.from3DDataValue(t.getInt("direction")));
        b.tip = BlockPos.of(t.getLong("tip")); b.remaining = remaining; b.nextTick = t.getLong("next_tick");
        b.pausedAt = t.contains("paused_at") ? t.getLong("paused_at") : -1; b.firstStep = t.getBoolean("first_step");
        b.blocked = Math.clamp(t.getInt("blocked"), 0, 29);
        for (long pos : t.getLongArray("segment")) b.segment.add(BlockPos.of(pos));
        return b;
    }

    static final class Tree {
        final BlockPos root;
        final boolean forest;
        UUID planter;
        int total, forkBudget, completed;
        final List<Branch> branches = new ArrayList<>();
        final Set<BlockPos> wood = new HashSet<>();
        Tree(BlockPos root) { this(root, false); }
        Tree(BlockPos root, boolean forest) {
            this.root = root.immutable();
            this.forest = forest;
            forkBudget = forest ? CollatzTreeGrowth.FOREST_FORKS : CollatzTreeGrowth.MAX_ENDPOINTS - 1;
        }

        int maxLogs() { return forest ? CollatzTreeGrowth.FOREST_LOGS : CollatzTreeGrowth.MAX_LOGS; }
    }

    static final class Branch {
        BlockPos node, tip;
        int value, remaining, blocked;
        long nextTick, pausedAt = -1;
        Direction direction;
        boolean firstStep;
        final Set<BlockPos> segment = new HashSet<>();
        Branch(BlockPos node, int value, Direction direction) {
            this.node = node.immutable(); this.tip = this.node; this.value = value; this.remaining = value; this.direction = direction;
        }
    }
}
