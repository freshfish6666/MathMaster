package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

final class FractalCityShops {
    private static final String DIRECTORY = "fractal_city/shops/v1/";
    private static final String LAYOUT = "/data/mathmaster/fractal_shops/layout.json";
    private static final long SALT = 0x3269D5D0C218BF71L;
    private static final int DISTRICT_SIDE = FractalCityLayout.DISTRICT_CHUNKS * 16;
    private static final Layout SITES = loadLayout();

    private FractalCityShops() {}

    /** All current templates for non-empty shop variants, including saved rotated pieces. */
    static Map<String, String> chestTemplates() {
        var templates = new java.util.HashMap<String, String>();
        for (var designs : SITES.pools().values()) {
            for (String design : designs) {
                for (int count = 1; count <= 2; count++) {
                    templates.put(template("shops/" + design + "_" + count).toString(), design);
                }
            }
        }
        return Map.copyOf(templates);
    }

    static List<Placement> inDistrict(long seed, BlockPos city, BlockPos district) {
        var random = new Random(seed ^ Mth.getSeed(city.getX(), 0, city.getZ()) ^ SALT);
        var plazas = new ArrayList<Site>();
        var streets = new ArrayList<Site>();
        for (var site : SITES.sites()) {
            (site.pool().equals("plaza") ? plazas : streets).add(site);
        }
        Collections.shuffle(streets, random);
        int streetCount = 2 + random.nextInt(3);
        var selected = new ArrayList<>(streets.subList(0, streetCount));
        selected.add(plazas.get(random.nextInt(plazas.size())));
        var streetVariants = new ArrayList<>(SITES.pools().get("street"));
        Collections.shuffle(streetVariants, random);
        var plazaVariants = SITES.pools().get("plaza");
        String plazaVariant = plazaVariants.get(random.nextInt(plazaVariants.size()));

        var result = new ArrayList<Placement>();
        for (int i = 0; i < selected.size(); i++) {
            Site site = selected.get(i);
            // Roll for every selected lot so each district derives the same city-wide plan.
            int roll = random.nextInt(10);
            int count = roll < 4 ? 0 : roll < 8 ? 1 : 2;
            BlockPos corner = city.offset(site.x(), 0, site.z());
            if (corner.getX() < district.getX() || corner.getX() >= district.getX() + DISTRICT_SIDE
                    || corner.getZ() < district.getZ() || corner.getZ() >= district.getZ() + DISTRICT_SIDE) continue;
            Rotation rotation = Rotation.values()[site.turns()];
            BlockPos anchor = StructureTemplate.getZeroPositionWithTransform(
                    corner, Mirror.NONE, rotation, SITES.lot(), SITES.lot());
            String variant = i < streetCount ? streetVariants.get(i) : plazaVariant;
            result.add(new Placement(template("shops/" + variant + "_" + count), anchor, rotation,
                    template("paths/" + site.name()), city.offset(site.pathX(), 0, site.pathZ())));
        }
        return result;
    }

    private static ResourceLocation template(String name) {
        return ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, DIRECTORY + name);
    }

    private static Layout loadLayout() {
        var stream = FractalCityShops.class.getResourceAsStream(LAYOUT);
        if (stream == null) throw new IllegalStateException("Missing " + LAYOUT);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Layout.class);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Cannot read " + LAYOUT, failure);
        }
    }

    private record Layout(int lot, Map<String, List<String>> pools, List<Site> sites) {}

    private record Site(String name, String pool, int x, int z, int turns, int pathX, int pathZ) {}

    record Placement(ResourceLocation building, BlockPos buildingAnchor, Rotation rotation,
                     ResourceLocation path, BlockPos pathAnchor) {}
}
