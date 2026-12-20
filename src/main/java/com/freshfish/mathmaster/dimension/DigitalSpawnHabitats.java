package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;

public final class DigitalSpawnHabitats {
    private DigitalSpawnHabitats() {}

    public static boolean isWastelandDigit(EntityType<?> type) {
        return type == ModEntities.SEVEN.get() || type == ModEntities.EIGHT.get() || type == ModEntities.NINE.get();
    }

    public static boolean canSpawnNearPlayer(ServerLevel level, EntityType<?> type, BlockPos feet) {
        ResourceLocation biome;
        if (type == ModEntities.FITTING_MANNEQUIN.get() || type == ModEntities.BLACK_WRAITH.get()) {
            biome = FractalCityLayout.BIOME;
        } else if (isWastelandDigit(type)) {
            biome = DigitalDimension.WASTELAND_BIOME;
        } else if (type == ModEntities.FAIRY_VALLEY_TANK.get() || type == ModEntities.FAIRY_SPIDER_TANK.get()
                || type == ModEntities.FAIRY_FLOWER.get() || type == ModEntities.FAIRY_QXQ.get()) {
            biome = FairyValleyLayout.BIOME;
        } else {
            return true;
        }

        double distance = type.getCategory().getDespawnDistance();
        for (var player : level.players()) {
            if (!player.isSpectator() && player.isAlive()
                    && player.distanceToSqr(feet.getX() + .5, feet.getY(), feet.getZ() + .5) <= distance * distance
                    && level.getBiome(player.blockPosition()).is(biome)) return true;
        }
        return false;
    }
}
