package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.PrismBeamStatePayload;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Clients draw only the server's clipped ray. Expiry handles lost packets and disappearing casters. */
@EventBusSubscriber(modid=MathMaster.MODID,value=Dist.CLIENT)
public final class PrismBeamRenderer {
    private static final Map<Integer,Visual> VISUALS=new HashMap<>();
    private PrismBeamRenderer() {}
    public static boolean isCasting() {
        var mc=Minecraft.getInstance();
        return mc.player!=null && VISUALS.containsKey(mc.player.getId());
    }
    public static boolean isViewLocked() {
        var mc=Minecraft.getInstance();
        if(mc.player==null || !mc.player.isAlive() || mc.level==null) return false;
        var visual=VISUALS.get(mc.player.getId());
        return visual!=null && visual.level==mc.level && visual.payload.phase()==2
                && mc.level.getGameTime()<=visual.expires;
    }
    @SubscribeEvent public static void lockView(RenderFrameEvent.Pre event) {
        if(!isViewLocked()) return;
        var mc=Minecraft.getInstance();
        Vec3 direction=VISUALS.get(mc.player.getId()).payload.direction();
        float yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance()));
        mc.player.setYRot(yaw); mc.player.setXRot(pitch); mc.player.setYHeadRot(yaw);
        mc.player.yRotO=yaw; mc.player.xRotO=pitch; mc.player.yHeadRotO=yaw;
    }
    public static void accept(PrismBeamStatePayload payload) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || payload.phase()<0 || payload.phase()>2 || !Double.isFinite(payload.length())
                || payload.length()<0 || payload.length()>20.01) return;
        if(payload.phase()==0) { VISUALS.remove(payload.entityId()); return; }
        var previous=VISUALS.get(payload.entityId());
        if(previous==null || previous.payload.phase()!=payload.phase()) {
            mc.level.playLocalSound(payload.origin().x,payload.origin().y,payload.origin().z,
                    payload.phase()==1?SoundEvents.AMETHYST_BLOCK_RESONATE:SoundEvents.BEACON_POWER_SELECT,
                    SoundSource.PLAYERS,.45F,payload.phase()==1?1.4F:1.1F,false);
        }
        VISUALS.put(payload.entityId(),new Visual(payload,mc.level.getGameTime()+8,mc.level));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        VISUALS.values().removeIf(v -> mc.level==null || mc.level!=v.level || mc.level.getGameTime()>v.expires);
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { VISUALS.clear(); }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance(); if(mc.level==null || VISUALS.isEmpty()) return;
        PoseStack pose=event.getPoseStack();
        pose.pushPose();
        Vec3 camera=event.getCamera().getPosition();
        pose.translate(-camera.x,-camera.y,-camera.z);
        var buffers=mc.renderBuffers().bufferSource();
        for(var visual:VISUALS.values()) {
            if(visual.level!=mc.level) continue;
            var p=visual.payload;
            Vec3 from=p.origin(),end=from.add(p.direction().scale(p.length()));
            boolean firstPerson=mc.player!=null && p.entityId()==mc.player.getId()
                    && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity()==mc.player;
            Vec3 start=from.add(p.direction().scale(Math.min(firstPerson?2.6:.6,p.length())));
            // Cosmetic muzzle below the first-person camera, converging on the actual clipped endpoint.
            // Fade the offset for near walls so the short visual never crosses its blocker.
            if(firstPerson) start=start.add(0,-.48*Math.min(1,p.length()/2.6),0);
            if(p.phase()==1) ray(pose,buffers,start,end,.04,0x8858BFFF);
            else {
                ray(pose,buffers,start,end,.5,0x185DBBFF);
                ray(pose,buffers,start,end,.36,0x604D9FFF);
                ray(pose,buffers,start,end,.075,0xE0E1F7FF);
            }
        }
        buffers.endBatch(PrismBeamRenderType.BEAM);
        pose.popPose();
    }
    public static void ray(PoseStack pose,net.minecraft.client.renderer.MultiBufferSource buffers,
            Vec3 start,Vec3 end,double radius,int color) {
        Vec3 direction=end.subtract(start).normalize(); if(direction.lengthSqr()<.5) return;
        Vec3 reference=Math.abs(direction.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0);
        Vec3 side=direction.cross(reference).normalize().scale(radius),up=direction.cross(side).normalize().scale(radius);
        Vec3[] corners={side.add(up),side.subtract(up),side.scale(-1).subtract(up),side.scale(-1).add(up)};
        var buffer=buffers.getBuffer(PrismBeamRenderType.BEAM); var matrix=pose.last().pose();
        for(int i=0;i<4;i++) for(Vec3 point:new Vec3[]{start.add(corners[i]),end.add(corners[i]),
                end.add(corners[(i+1)%4]),start.add(corners[(i+1)%4])})
            buffer.addVertex(matrix,(float)point.x,(float)point.y,(float)point.z).setColor(color);
        // Close only the impact end; a near cap would cover the first-person camera.
        for(Vec3 corner:corners) {
            Vec3 point=end.add(corner);
            buffer.addVertex(matrix,(float)point.x,(float)point.y,(float)point.z).setColor(color);
        }
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.screen!=null || mc.options.hideGui) return;
        var visual=VISUALS.get(mc.player.getId()); if(visual==null || visual.level!=mc.level) return;
        var graphics=event.getGuiGraphics(); var p=visual.payload;
        int x=graphics.guiWidth()/2-40,y=graphics.guiHeight()-62;
        int duration=p.phase()==1?30:40;
        int fill=(int)(80*(p.phase()==1?1-p.ticks()/(double)duration:p.ticks()/(double)duration));
        graphics.fill(x,y,x+80,y+3,0xCC172331);
        graphics.fill(x,y,x+Math.clamp(fill,0,80),y+3,0xFF69C4FF);
        Component label=Component.translatable(p.phase()==1?"hud.mathmaster.prism.charging":"skill.mathmaster.charged_light");
        graphics.drawString(mc.font,label,graphics.guiWidth()/2-mc.font.width(label)/2,y-12,0xFFB7DDFF,false);
    }
    private record Visual(PrismBeamStatePayload payload,long expires,net.minecraft.client.multiplayer.ClientLevel level) {}
}
