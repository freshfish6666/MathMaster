package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FiveBackSurface;
import com.freshfish.mathmaster.entity.FiveEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** Reference-shaped turtle amalgam; 4 model pixels per world block with renderer scale 4. */
public final class FiveModel extends HierarchicalModel<FiveEntity> {
    public static final float RENDER_SCALE = 4;
    public static final float ROOT_Y = 24.016F;
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,"five"),"main");
    private final ModelPart root;
    public FiveModel(ModelPart root) { this.root = root; }
    public static LayerDefinition createBodyLayer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot().addOrReplaceChild("creature",CubeListBuilder.create(),PartPose.offset(0,ROOT_Y,0));
        for (String group : new String[]{"body","legs","neck","rim","pupil","highlight"})
            root.addOrReplaceChild(group,CubeListBuilder.create(),PartPose.ZERO);
        int i=0;
        for (var strip : FiveBackSurface.STRIPS) {
            worldBox(root,"body","back_strip_"+i++, (float)-strip.halfX(),(float)FiveBackSurface.HEIGHT-.75F,(float)strip.minZ(),
                    (float)strip.halfX()*2,.75F,(float)(strip.maxZ()-strip.minZ()),
                    (int)(256-strip.halfX()*4-(strip.maxZ()-strip.minZ())*4),(int)(256+strip.minZ()*4));
        }
        FiveReferenceGeometry.add(root);
        return LayerDefinition.create(mesh,1024,1024);
    }
    static void worldBox(PartDefinition root,String group,String name,float x,float y,float z,float w,float h,float d,int u,int v) {
        // ROOT_Y cancels native LivingEntityRenderer's -1.501 model translation after its Y flip.
        root.getChild(group).addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,v)
                .addBox(x*4,-(y+h)*4,-(z+d)*4,w*4,h*4,d*4),PartPose.ZERO);
    }
    @Override public ModelPart root() { return root; }
    @Override public void setupAnim(FiveEntity entity,float limbSwing,float limbSwingAmount,float ageInTicks,float yaw,float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer sink,int light,int overlay,int color) {
        var creature=root.getChild("creature");
        pose.pushPose();creature.translateAndRotate(pose);
        var material = new FiveSurfaceUV(sink,pose.last());
        for(String name:new String[]{"body","legs","neck"}) creature.getChild(name).render(pose,material,light,overlay,color);
        creature.getChild("rim").render(pose,sink,light,overlay,tint(color,0xFFFFD080));
        creature.getChild("pupil").render(pose,sink,light,overlay,tint(color,0xFF08080C));
        creature.getChild("highlight").render(pose,sink,light,overlay,color);
        pose.popPose();
    }
    private static int tint(int base,int tint) {
        int result=0;
        for(int shift=0;shift<=24;shift+=8) result|=(((base>>>shift)&255)*((tint>>>shift)&255)/255)<<shift;
        return result;
    }
}
