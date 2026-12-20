package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.freshfish.mathmaster.entity.AlgebraCondemnedSentenceServed;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Three great circles show the authoritative blast sphere, using the existing solid warning rays. */
@EventBusSubscriber(modid="mathmaster",value=Dist.CLIENT)
public final class AlgebraCondemnedSentenceWarning {
    private AlgebraCondemnedSentenceWarning() {}
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();if(mc.level==null) return;
        PoseStack pose=event.getPoseStack();pose.pushPose();
        Vec3 camera=event.getCamera().getPosition();pose.translate(-camera.x,-camera.y,-camera.z);
        var buffers=mc.renderBuffers().bufferSource();boolean drawn=false;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(var entity:mc.level.entitiesForRendering()) {
            if(!(entity instanceof AlgebraCondemnedEntity boss) || !boss.isChargingSentenceServed() || boss.isInvisible()) continue;
            float progress=boss.sentenceProgress(partial);
            Vec3 center=boss.sentenceCenter();
            double width=Mth.lerp(progress,.025,.14);
            int alpha=(int)Mth.lerp(progress,110,245),red=(int)Mth.lerp(progress,200,255);
            int green=(int)Mth.lerp(progress,55,12),blue=(int)Mth.lerp(progress,45,12);
            int color=(alpha<<24)|(red<<16)|(green<<8)|blue;
            for(int plane=0;plane<3;plane++)for(int i=0;i<64;i++) {
                Vec3 a=point(center,plane,i*Math.PI*2/64),b=point(center,plane,(i+1)*Math.PI*2/64);
                PrismBeamRenderer.ray(pose,buffers,a,b,width,color);
            }
            drawn=true;
        }
        if(drawn) buffers.endBatch(PrismBeamRenderType.BEAM);
        pose.popPose();
    }
    private static Vec3 point(Vec3 center,int plane,double angle) {
        double a=Math.cos(angle)*AlgebraCondemnedSentenceServed.RADIUS,b=Math.sin(angle)*AlgebraCondemnedSentenceServed.RADIUS;
        return center.add(plane==2?0:a,plane==0?0:plane==1?b:a,plane==0?b:plane==2?b:0);
    }
}
