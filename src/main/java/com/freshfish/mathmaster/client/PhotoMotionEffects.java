package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.event.PhotoMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A render-only substitution. Nothing sets player visibility or leaves particles alive after an interruption. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class PhotoMotionEffects {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int FULL = LightTexture.FULL_BRIGHT, NONE = OverlayTexture.NO_OVERLAY;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD};
    private static final HumanoidModel<AbstractClientPlayer> INNER = armor(.5F), OUTER = armor(1);
    private static final HumanoidModel<AbstractClientPlayer> SHADOW = shadow();

    private PhotoMotionEffects() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void player(RenderPlayerEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (!(event.getEntity() instanceof AbstractClientPlayer player) || mc.player == null
                || player.level() != mc.level || player.isSpectator() || !player.isAlive() || player.isInvisibleTo(mc.player)) return;
        int visual = PhotoMotionClient.visual(player);
        if (visual == 0) return;
        var buffers = event.getMultiBufferSource();
        if (buffers != mc.renderBuffers().bufferSource() && buffers != mc.renderBuffers().outlineBufferSource()) return;

        // Cancel before the vanilla layer pass (armor, hand items, cape and accessories).
        event.setCanceled(true);
        float age = PhotoMotionClient.age(player) + event.getPartialTick();
        boolean detail = mc.options.particles().get() == ParticleStatus.ALL && mc.player.distanceToSqr(player) < 24 * 24;
        var stack = event.getPoseStack();
        stack.pushPose();
        float scale = player.getScale();
        stack.scale(scale, scale, scale);
        if (visual == 1) {
            rise(event, player, age, detail);
        } else {
            dash(event, player, age, detail);
        }
        stack.popPose();
    }

    private static float ease(float t) {
        return (float) Mth.smoothstep(Mth.clamp(t, 0, 1));
    }

    private static float spread(AbstractClientPlayer player, float age, float partial) {
        // The apex moves with jump strength and gravity. Remote players interpolate position, not velocity.
        float dy = (float) (player.getY() - player.yOld);
        if (player.isLocalPlayer()) dy = Mth.lerp(partial, dy, (float) player.getDeltaMovement().y);
        return (.22F + .78F * ease(age / 1.7F)) * ease(dy / .2F);
    }

    private static void rise(RenderPlayerEvent.Pre event, AbstractClientPlayer player, float age, boolean detail) {
        float partial = event.getPartialTick();
        float spread = spread(player, age, partial);
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        var model = event.getRenderer().getModel();
        float walk = player.walkAnimation.position(partial);
        float speed = Math.min(1, player.walkAnimation.speed(partial));
        model.attackTime = player.getAttackAnim(partial);
        model.riding = model.young = false;
        model.prepareMobModel(player, walk, speed, partial);
        model.setupAnim(player, walk, speed, player.tickCount + partial,
                Mth.wrapDegrees(Mth.rotLerp(partial, player.yHeadRotO, player.yHeadRot) - yaw),
                Mth.lerp(partial, player.xRotO, player.getXRot()));

        var stack = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        Matrix4f view = stack.last().pose();
        stack.pushPose();
        orient(stack, yaw);
        int pixels = detail ? 2 : 4;
        var skin = buffers.getBuffer(RenderType.entityCutoutNoCull(event.getRenderer().getTextureLocation(player)));
        model.renderToBuffer(stack, new PhotoFragments(skin, view, pixels, 64, age, spread), event.getPackedLight(), NONE);

        for (var slot : ARMOR) {
            var item = player.getItemBySlot(slot);
            if (!(item.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot) continue;
            var parts = slot == EquipmentSlot.LEGS ? INNER : OUTER;
            model.copyPropertiesTo(parts);
            parts.head.visible = parts.hat.visible = slot == EquipmentSlot.HEAD;
            parts.body.visible = slot == EquipmentSlot.CHEST || slot == EquipmentSlot.LEGS;
            parts.leftArm.visible = parts.rightArm.visible = slot == EquipmentSlot.CHEST;
            parts.leftLeg.visible = parts.rightLeg.visible = slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
            var extensions = IClientItemExtensions.of(item);
            int dye = extensions.getDefaultDyeColor(item);
            var layers = armor.getMaterial().value().layers();
            for (int i = 0; i < layers.size(); i++) {
                var layer = layers.get(i);
                int tint = extensions.getArmorLayerTintColor(item, player, layer, i, dye);
                if (tint == 0) continue;
                var texture = ClientHooks.getArmorTexture(player, item, layer, parts == INNER, slot);
                var out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
                parts.renderToBuffer(stack, new PhotoFragments(out, view, pixels, 32, age, spread),
                        event.getPackedLight(), NONE, tint);
            }
        }
        stack.popPose();

        var out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE, false));
        var p = new Vector3f();
        for (int i = 0; i < (detail ? 28 : 10); i++) {
            float t = Mth.frac(i * .618F + age * .065F);
            float angle = i * 2.4F + age * .17F;
            float radius = .26F + spread * (.15F + i % 4 * .073F);
            view.transformPosition(radius * Mth.cos(angle), 2 - 2.3F * t, radius * Mth.sin(angle), p);
            float r = .022F * spread * Mth.sin(t * Mth.PI) * player.getScale();
            fleck(out, p, r, r, 0, 0xFFFFDB79);
            if (i % 4 == 0) fleck(out, p, r * .25F, r * 2.7F, 0, 0xFFFFF1B7);
        }
    }

    private static void orient(PoseStack stack, float yaw) {
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.scale(-.9375F, -.9375F, .9375F);
        stack.translate(0, -1.501F, 0);
    }

    private static HumanoidModel<AbstractClientPlayer> armor(float size) {
        var mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(size));
        return new HumanoidArmorModel<>(mesh.getRoot().bake(64, 32));
    }

    private static HumanoidModel<AbstractClientPlayer> shadow() {
        var mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        var model = new HumanoidModel<AbstractClientPlayer>(mesh.getRoot().bake(64, 32));
        model.young = false;
        model.hat.visible = false;
        model.head.xRot = -.37F;
        model.leftArm.xRot = .85F;
        model.rightArm.xRot = .46F;
        model.leftLeg.xRot = -.94F;
        model.rightLeg.xRot = .44F;
        return model;
    }

    private static void dash(RenderPlayerEvent.Pre event, AbstractClientPlayer player, float age, boolean detail) {
        var stack = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        Matrix4f view = stack.last().pose();
        double dx = player.getX() - player.xOld, dz = player.getZ() - player.zOld;
        float speed = (float) Math.sqrt(dx * dx + dz * dz);
        float yaw = speed > .01F ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : player.getYRot();
        float tail = ease((PhotoMotion.DASH_TICKS - age) / 2);
        float length = Math.min(1, speed) * Math.min(age, 2.6F) * tail;
        stack.pushPose();
        orient(stack, yaw);
        stack.translate(0, .67F, 0);
        stack.mulPose(Axis.XP.rotation(.43F));
        stack.translate(0, -.67F, 0);
        SHADOW.renderToBuffer(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), FULL, NONE, 0xFF000000);
        var out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE, false));
        stack.pushPose();
        SHADOW.head.translateAndRotate(stack);
        var p = new Vector3f();
        for (int side = -1; side <= 1; side += 2) {
            stack.last().pose().transformPosition(.115F * side, -.22F, -.26F, p);
            float r = player.getScale() * .026F;
            fleck(out, p, r * 2, r * 2, 0, 0x4FA7E4FF);
            fleck(out, p, r, r * 1.4F, 0, 0xFFFFFFFF);
        }
        stack.popPose();
        if (length > .05F) {
            int copies = detail ? 3 : 2;
            for (int i = 1; i <= copies; i++) {
                float t = (float) i / copies;
                stack.pushPose();
                // Undo the lean for displacement so afterimages stay horizontal.
                stack.translate(0, Mth.sin(.43F) * length * t, Mth.cos(.43F) * length * t);
                var chips = new PhotoFragments(out, view, 4, 32, age + i, t * tail);
                SHADOW.renderToBuffer(stack, chips, FULL, NONE, (int) ((144 - 104 * t) * tail) << 24);
                stack.popPose();
            }
        }
        stack.popPose();
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void hand(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.getCameraEntity() != player || !player.isAlive() || player.isSpectator()) return;
        int visual = PhotoMotionClient.visual(player);
        if (visual == 0) return;
        event.setCanceled(true);
        // Vanilla skips the main hand entirely when drawing a bow in the off hand.
        var used = player.getUseItem();
        boolean offOnly = player.getUsedItemHand() == InteractionHand.OFF_HAND && (used.is(Items.BOW) || used.is(Items.CROSSBOW));
        if (event.getHand() != (offOnly ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND)) return;

        float age = PhotoMotionClient.age(player) + event.getPartialTick();
        var out = event.getMultiBufferSource().getBuffer(RenderType.entityTranslucentEmissive(WHITE, false));
        var p = new Vector3f();
        float amplitude = visual == 1 ? spread(player, age, event.getPartialTick())
                : ease((PhotoMotion.DASH_TICKS - age) / 2) * ease(age + .35F);
        int count = mc.options.particles().get() == ParticleStatus.ALL ? 18 : 8;
        for (int i = 0; i < count; i++) {
            float t = Mth.frac(i * .618F + age * (visual == 1 ? .09F : .21F));
            float side = i % 2 == 0 ? 1 : -1;
            float size = .0045F * amplitude * Mth.sin(t * Mth.PI);
            if (visual == 1) {
                p.set(side * (.31F + .12F * Mth.sin(i * 4.7F + age * .08F)), .2F - .53F * t, -.55F);
                fleck(out, p, size, size * (i % 3 == 0 ? 3 : 1), 0, 0xFFFFDF81);
            } else {
                float slope = .58F * Mth.sin(i * 2.4F);
                float x = .23F + .46F * t;
                p.set(side * x, x * slope, -.55F);
                fleck(out, p, size * 26, size, side * slope, 0xD3000000);
            }
        }
    }

    /** Small camera-facing quads already in view space. */
    private static void fleck(VertexConsumer out, Vector3f p, float w, float h, float slope, int color) {
        float dy = w * slope;
        out.addVertex(p.x - w, p.y - dy - h, p.z, color, 0, 0, NONE, FULL, 0, 0, 1);
        out.addVertex(p.x + w, p.y + dy - h, p.z, color, 1, 0, NONE, FULL, 0, 0, 1);
        out.addVertex(p.x + w, p.y + dy + h, p.z, color, 1, 1, NONE, FULL, 0, 0, 1);
        out.addVertex(p.x - w, p.y - dy + h, p.z, color, 0, 1, NONE, FULL, 0, 0, 1);
    }
}
