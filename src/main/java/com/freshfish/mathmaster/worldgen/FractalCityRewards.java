package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;

/** City-relative locations are shared by world generation and the unopened chest locator. */
public final class FractalCityRewards {
    private record Site(String template, ResourceKey<LootTable> table, int group, List<BlockPos> pool) {}

    private static final Map<BlockPos, Site> FIXED = fixedSites();
    private static final Set<ResourceKey<LootTable>> FIXED_TABLES = FIXED.values().stream()
            .map(Site::table).collect(Collectors.toUnmodifiableSet());
    private static final Map<String, String> SHOPS = FractalCityShops.chestTemplates();

    private FractalCityRewards() {}

    public static boolean isFixedChest(BlockPos pos) {
        return FIXED.containsKey(pos.subtract(FractalCityLayout.cityOrigin(new ChunkPos(pos))));
    }

    /** Returns all 30 potential sites without querying or loading any chunks. */
    public static List<BlockPos> fixedChests(BlockPos cityOrigin) {
        return FIXED.keySet().stream().map(cityOrigin::offset).toList();
    }

    public static boolean isFixedTable(@Nullable ResourceKey<LootTable> key) {
        return key != null && FIXED_TABLES.contains(key);
    }

    /** Reconstruct the same deal for every chest, independent of chunk order and ordinary loot rolls. */
    static int photoFragment(long worldSeed, BlockPos pos) {
        var city = FractalCityLayout.cityOrigin(new ChunkPos(pos));
        var relative = pos.subtract(city);
        var site = FIXED.get(relative);
        if (site == null) return 0;

        var random = new SplittableRandom(worldSeed ^ city.asLong());
        var numbers = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9));
        Collections.shuffle(numbers, random);
        var candidates = new ArrayList<>(site.pool());
        Collections.shuffle(candidates, new SplittableRandom(random.nextLong() ^ site.pool().getFirst().asLong()));
        // Group 2 has two independent pools, one in each northern district.
        int count = site.group() == 2 ? 1 : 2;
        return candidates.subList(0, count).contains(relative) ? numbers.get(site.group() - 1) : 0;
    }

    static void bind(WorldGenLevel level, String templateName, StructureTemplate template, BlockPos anchor,
                     StructurePlaceSettings settings) {
        String shop = SHOPS.get(templateName);
        // filterBlocks applies the saved rotation and clips the result to the chunk being generated.
        for (var info : template.filterBlocks(anchor, settings, Blocks.CHEST)) {
            BlockPos pos = info.pos();
            ResourceKey<LootTable> table;
            if (shop != null) {
                table = loot("shops/" + shop);
            } else {
                Site site = FIXED.get(pos.subtract(FractalCityLayout.cityOrigin(new ChunkPos(pos))));
                // Archived residential pieces can occupy the same district as current ones.
                if (site == null || !site.template().equals(templateName)) continue;
                table = site.table();
            }
            // Checking the inventory first would consume an existing pending table.
            if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest
                    && chest.getLootTable() == null && chest.isEmpty()) {
                long seed = level.getSeed() ^ Mth.getSeed(pos.getX(), pos.getY(), pos.getZ());
                chest.setLootTable(table, seed == 0L ? 1L : seed);
                chest.setChanged();
            }
        }
    }

    private static Map<BlockPos, Site> fixedSites() {
        // District-local coordinates from the deployed v4/v5 tiles, measured from template Y=97.
        var sites = new LinkedHashMap<BlockPos, Site>();
        add(sites, 1, "workshop", 0, 0,
                new BlockPos(54, 4, 72), new BlockPos(49, 4, 83), new BlockPos(49, 4, 88));
        add(sites, 2, "workshop", 0, 0,
                new BlockPos(65, 16, 71), new BlockPos(66, 28, 97));
        add(sites, 2, "station", 112, 0,
                new BlockPos(34, 4, 50), new BlockPos(41, 4, 47));
        add(sites, 3, "station", 112, 0,
                new BlockPos(44, 28, 45), new BlockPos(67, 28, 44), new BlockPos(52, 28, 70));
        add(sites, 4, "courtyard", 0, 112,
                new BlockPos(10, 4, 75), new BlockPos(20, 4, 38), new BlockPos(84, 4, 86));
        add(sites, 5, "courtyard", 0, 112,
                new BlockPos(42, 10, 11), new BlockPos(19, 16, 66), new BlockPos(83, 16, 38),
                new BlockPos(14, 22, 39));
        add(sites, 6, "courtyard", 0, 112,
                new BlockPos(67, 28, 39), new BlockPos(74, 28, 87),
                new BlockPos(68, 40, 39), new BlockPos(73, 46, 39));
        add(sites, 7, "inverted", 112, 112,
                new BlockPos(33, 4, 40), new BlockPos(40, 4, 42), new BlockPos(25, 28, 46));
        add(sites, 8, "inverted", 112, 112,
                new BlockPos(21, 28, 50), new BlockPos(31, 28, 51), new BlockPos(72, 40, 38));
        add(sites, 9, "inverted", 112, 112,
                new BlockPos(70, 40, 53), new BlockPos(81, 40, 51), new BlockPos(83, 40, 42));
        return Collections.unmodifiableMap(sites);
    }

    private static void add(Map<BlockPos, Site> sites, int group, String district, int x, int z, BlockPos... positions) {
        String root = MathMaster.MODID + ":" + FractalCityStructure.districtTemplates(district);
        var pool = Arrays.stream(positions).map(local -> local.offset(x, 0, z)).toList();
        for (var local : positions) {
            String tile = root + (local.getX() / 16) + "_" + (local.getZ() / 16);
            boolean luggage = district.equals("station") && local.getY() == 4;
            var site = new Site(tile, loot(luggage ? "station_luggage" : district), group, pool);
            sites.put(local.offset(x, 0, z), site);
        }
    }

    private static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "chests/fractal_city/" + path));
    }
}
