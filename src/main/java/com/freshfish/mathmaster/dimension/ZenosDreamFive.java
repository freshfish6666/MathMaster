package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FiveEntity;
import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import javax.annotation.Nullable;

/** One shared actor, backed by native UUID/position saving; never races asynchronous entity loading. */
@EventBusSubscriber(modid=MathMaster.MODID)
public final class ZenosDreamFive {
    public static final BlockPos HOME = BlockPos.containing(FiveEntity.DREAM_POSITION);
    private ZenosDreamFive() {}
    @Nullable public static FiveEntity ensure(ServerLevel level) {
        if (ZenosDreamReset.busy()) return null;
        if(!ZenosDream.isDream(level) || !level.isPositionEntityTicking(HOME)
                || !level.areEntitiesLoaded(new ChunkPos(HOME).toLong()))return null;
        var existing=level.getEntity(FiveEntity.DREAM_UUID);
        if(existing!=null)return existing instanceof FiveEntity five?five:null;
        var five=ModEntities.FIVE.get().create(level);
        if(five==null)return null;
        five.setUUID(FiveEntity.DREAM_UUID);
        five.moveTo(FiveEntity.DREAM_POSITION.x,FiveEntity.DREAM_POSITION.y,FiveEntity.DREAM_POSITION.z,FiveEntity.DREAM_YAW,0);
        five.yRotO=five.yBodyRot=five.yBodyRotO=five.yHeadRot=five.yHeadRotO=FiveEntity.DREAM_YAW;
        five.setPersistenceRequired();
        return level.addFreshEntity(five)?five:null;
    }
    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if(event.getLevel() instanceof ServerLevel level && ZenosDream.isDream(level)
                && (level.getGameTime()%20==0 || ZenosDreamProgress.get(level).secondActivated())) ensure(level);
    }
}
