package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.block.FairyValleyPlants;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.event.level.ChunkEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FairyValleyModels {
    private static final ModelProperty<Boolean> UNVEILED = new ModelProperty<>();
    private static final ModelData FAIRY_DATA = ModelData.builder().with(UNVEILED, false).build();
    private static final ModelData DARK_DATA = ModelData.builder().with(UNVEILED, true).build();
    private static final int MIN_Y = 80;
    private static final int MAX_Y = 127;
    private static final int CHUNKS_PER_REGION = FairyValleyLayout.REGION_SIZE / 16;
    private static volatile View view = new View(null, Set.of());

    private FairyValleyModels() {}

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var plants = List.of(ModBlocks.FAIRY_VALLEY_TRUNK.get(), ModBlocks.FAIRY_VALLEY_CROWN.get(),
                ModBlocks.FAIRY_VALLEY_BLOOM.get(), ModBlocks.FAIRY_VALLEY_BELL.get(), ModBlocks.FAIRY_VALLEY_FERN.get());
        for (var plant : plants) {
            for (var state : plant.getStateDefinition().getPossibleStates()) {
                if (state.getValue(FairyValleyPlants.UNVEILED)) continue;
                var fairyKey = BlockModelShaper.stateToModelLocation(state);
                var darkKey = BlockModelShaper.stateToModelLocation(state.setValue(FairyValleyPlants.UNVEILED, true));
                var fairy = models.get(fairyKey);
                var dark = models.get(darkKey);
                if (fairy == null || dark == null) continue;
                models.put(fairyKey, new PhaseModel(fairy, fairy, dark));
                models.put(darkKey, new PhaseModel(dark, fairy, dark));
            }
        }
    }

    static void receive(ClientLevel level, List<Long> unveiled) {
        var next = Set.copyOf(unveiled);
        var previous = view;
        var light = level.getLightEngine();
        view = new View(light, next);

        var old = previous.light == light ? previous.unveiled : Set.<Long>of();
        var changed = new HashSet<>(old);
        changed.removeAll(next);
        for (long region : next) {
            if (!old.contains(region)) changed.add(region);
        }
        if (!changed.isEmpty()) refresh(level, changed);
    }

    static void ensureLevel(ClientLevel level) {
        if (view.light != level.getLightEngine()) view = new View(level.getLightEngine(), Set.of());
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ClientLevel level && level.dimension().equals(DigitalDimension.LEVEL))
            ensureLevel(level);
    }

    static void reset() {
        if (view.light != null) view = new View(null, Set.of());
    }

    static boolean unveiled(BlockAndTintGetter world, BlockPos pos) {
        var current = view;
        return current.light != null && world.getLightEngine() == current.light && current.contains(pos);
    }

    private static void refresh(ClientLevel level, Set<Long> regions) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        var camera = minecraft.gameRenderer.getMainCamera().getBlockPosition();
        var center = new ChunkPos(minecraft.gameRenderer.getMainCamera().isInitialized() ? camera : minecraft.player.blockPosition());
        int radius = minecraft.options.getEffectiveRenderDistance();
        for (long key : regions) {
            var region = new ChunkPos(key);
            int firstX = region.x * CHUNKS_PER_REGION;
            int firstZ = region.z * CHUNKS_PER_REGION;
            int lastX = Math.min(center.x + radius, firstX + CHUNKS_PER_REGION - 1);
            int lastZ = Math.min(center.z + radius, firstZ + CHUNKS_PER_REGION - 1);
            for (int z = Math.max(center.z - radius, firstZ); z <= lastZ; z++) {
                for (int x = Math.max(center.x - radius, firstX); x <= lastX; x++) {
                    var chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                    if (chunk == null) continue;
                    for (int y = MIN_Y; y <= MAX_Y; y += 16) {
                        var section = chunk.getSection(chunk.getSectionIndex(y));
                        if (section.maybeHas(state -> state.hasProperty(FairyValleyPlants.UNVEILED)))
                            minecraft.levelRenderer.setSectionDirty(x, y >> 4, z);
                    }
                }
            }
        }
    }

    private record View(LevelLightEngine light, Set<Long> unveiled) {
        boolean contains(BlockPos pos) {
            return unveiled.contains(FairyValleyLayout.region(pos.getX(), pos.getZ()));
        }
    }

    private static final class PhaseModel extends BakedModelWrapper<BakedModel> {
        private final BakedModel fairy;
        private final BakedModel dark;

        private PhaseModel(BakedModel original, BakedModel fairy, BakedModel dark) {
            super(original);
            this.fairy = fairy;
            this.dark = dark;
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter world, BlockPos pos, BlockState state, ModelData data) {
            var original = super.getModelData(world, pos, state, data);
            if (state.hasProperty(FairyValleyPlants.FAIRY_ONLY) && state.getValue(FairyValleyPlants.FAIRY_ONLY))
                return withPhase(original, false);
            var current = view;
            if (current.light == null || world.getLightEngine() != current.light
                    || pos.getY() < MIN_Y || pos.getY() > MAX_Y) return original;
            return withPhase(original, current.contains(pos));
        }

        private static ModelData withPhase(ModelData data, boolean unveiled) {
            if (data == null || data == ModelData.EMPTY) return unveiled ? DARK_DATA : FAIRY_DATA;
            return data.derive().with(UNVEILED, unveiled).build();
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
            var unveiled = data == null ? null : data.get(UNVEILED);
            if (unveiled == null) return super.getQuads(state, side, random, data, type);
            return (unveiled ? dark : fairy).getQuads(state, side, random, data, type);
        }
    }
}
