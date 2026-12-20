package com.freshfish.mathmaster.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Read-only navigation support; never places blocks or changes a mob's AI/navigation instance. */
public final class FivePathSupport {
    private FivePathSupport() {}
    @Nullable public static FiveEntity find(Mob mob) {
        if (mob instanceof FiveEntity || !(mob.getNavigation() instanceof GroundPathNavigation)) return null;
        for (var five:mob.level().getEntitiesOfClass(FiveEntity.class,mob.getBoundingBox().inflate(25,3,25))) {
            double delta=mob.getY()-five.platformTopY();
            if (five.isAlive() && delta>=-1e-5 && delta<=Math.max(2,mob.maxUpStep()+1)
                    && five.isOverPlatform(mob.getX(),mob.getZ())) return five;
        }
        return null;
    }
    public static int nodeY(FiveEntity five) { return Mth.ceil(five.platformTopY()); }
    public static boolean cell(FiveEntity five,int x,int z) {
        return five.isAlive() && five.isOverPlatform(x,z) && five.isOverPlatform(x+1,z)
                && five.isOverPlatform(x,z+1) && five.isOverPlatform(x+1,z+1);
    }
    public static boolean destination(Mob mob,FiveEntity five,BlockPos pos) {
        if(pos.getY()!=nodeY(five))return false;
        double offset=((int)(mob.getBbWidth()+1))/2D;
        double x=pos.getX()+offset,z=pos.getZ()+offset,r=mob.getBbWidth()/2D;
        if(!five.isOverPlatform(x-r,z-r)||!five.isOverPlatform(x+r,z-r)
                ||!five.isOverPlatform(x-r,z+r)||!five.isOverPlatform(x+r,z+r)) return false;
        return mob.level().noCollision(mob,new AABB(x-r,five.platformTopY(),z-r,x+r,five.platformTopY()+mob.getBbHeight(),z+r));
    }
    public static boolean supportedFootprint(Mob mob,FiveEntity five,BlockPos pos) {
        double offset=((int)(mob.getBbWidth()+1))/2D,r=mob.getBbWidth()/2D;
        for(double x:new double[]{pos.getX()+offset-r,pos.getX()+offset+r})
            for(double z:new double[]{pos.getZ()+offset-r,pos.getZ()+offset+r}) {
                if(five.isOverPlatform(x,z))continue;
                var floor=BlockPos.containing(x,pos.getY()-1,z);
                // Full real blocks may bridge the edge; never force-load a neighboring chunk.
                if(!mob.level().hasChunkAt(floor)||!mob.level().getBlockState(floor).isCollisionShapeFullBlock(mob.level(),floor))return false;
            }
        return true;
    }
    public static double floor(Level level,BlockPos node,FiveEntity five) {
        var below=node.below();var shape=level.getBlockState(below).getCollisionShape(level,below);
        double real=shape.isEmpty()?Double.NEGATIVE_INFINITY:below.getY()+shape.max(net.minecraft.core.Direction.Axis.Y);
        return Math.max(real,five.platformTopY());
    }
}
