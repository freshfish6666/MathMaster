package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.SteveApplePiston;
import com.freshfish.mathmaster.entity.SteveDispenserVolley;
import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.entity.SteveFishingHook;
import com.freshfish.mathmaster.entity.SteveStickyPiston;
import com.freshfish.mathmaster.entity.SteveSwordAttack;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import javax.annotation.Nullable;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.PistonType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class SteveRenderer extends HumanoidMobRenderer<SteveEntity, SteveModel> {
    private static final ResourceLocation SKIN =
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public static final ModelResourceLocation CAST_ROD_MODEL =
            ModelResourceLocation.standalone(ResourceLocation.withDefaultNamespace("item/fishing_rod_cast"));
    static final float PLAYER_SCALE = .9375F;
    // Half-tick offsets keep the rig in contact as the roll transfers from its back to its feet.
    private static final float[] ROLL_GROUND_OFFSETS = {
            .048F, .026F, -.090F, -.266F, -.446F, -.494F, -.399F, .042F,
            .365F, .391F, .248F, .036F, -.088F, -.079F, .008F, .075F,
            .118F, .116F, .111F, .105F, .103F
    };

    private final SteveSwordEffects swordEffects = new SteveSwordEffects();
    private final StevePhaseTransitionVisuals phaseVisuals;
    private final SteveHeldItemLayer heldItems;

    public SteveRenderer(EntityRendererProvider.Context context) {
        super(context, new SteveModel(context.bakeLayer(ModelLayers.PLAYER)), .5F);
        phaseVisuals = new StevePhaseTransitionVisuals(context);
        layers.removeIf(layer -> layer instanceof ItemInHandLayer<?, ?>);
        heldItems = new SteveHeldItemLayer(this, context);
        addLayer(heldItems);
        addLayer(new HumanoidArmorLayer<>(
                this,
                new HumanoidArmorModel<>(SteveRig.armor(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR), .5F)),
                new HumanoidArmorModel<>(SteveRig.armor(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR), 1.0F)),
                context.getModelManager()));
        addLayer(new StevePhaseTwoAuraLayer(this, SKIN));
    }

    @Override
    public boolean shouldRender(SteveEntity steve, Frustum camera, double x, double y, double z) {
        if (super.shouldRender(steve, camera, x, y, z)) {
            return true;
        }
        if (!steve.shouldRender(x, y, z)) {
            return false;
        }
        if (SteveModel.visibleStickyAge(steve, 0) >= 0 || steve.applePistonAge(0) >= 0) {
            Vec3 axis = Vec3.directionFromRotation(0, steve.getYRot()).scale(SteveApplePiston.reach(1));
            return camera.isVisible(steve.getBoundingBoxForCulling().expandTowards(axis).inflate(.85));
        }
        SteveFishingHook hook = steve.getFishingHook();
        return steve.isPhaseTransitioning()
                && camera.isVisible(steve.getBoundingBoxForCulling().inflate(9, 0, 9).expandTowards(0, 16, 0))
                || hook != null && camera.isVisible(steve.getBoundingBoxForCulling()
                        .expandTowards(hook.position().subtract(steve.position())).inflate(.35));
    }

    @Override
    public void render(SteveEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int light) {
        ArmPose mainPose = entity.getMainHandItem().isEmpty() ? ArmPose.EMPTY : ArmPose.ITEM;
        ArmPose offPose = entity.getOffhandItem().isEmpty() ? ArmPose.EMPTY : ArmPose.ITEM;
        boolean rightHanded = entity.getMainArm() == HumanoidArm.RIGHT;
        getModel().rightArmPose = rightHanded ? mainPose : offPose;
        getModel().leftArmPose = rightHanded ? offPose : mainPose;
        heldItems.rodTip = null;
        swordEffects.begin(entity, partialTick, poseStack);
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
        swordEffects.render(poseStack, buffers);
        SteveFishingHook hook = entity.getFishingHook();
        if (hook != null && heldItems.rodTip != null) {
            Vector3f tip = new Matrix4f(poseStack.last().pose()).invert().transformPosition(heldItems.rodTip);
            Vec3 end = hook.lineEnd(partialTick).subtract(entity.getPosition(partialTick));
            SteveFishingHookRenderer.drawLine(new Vec3(tip.x, tip.y, tip.z), end,
                    entity.swordAttack() == SteveSwordAttack.ROD_REEL, poseStack.last(), buffers);
        }
        if (entity.isPhaseTransitioning()) {
            phaseVisuals.render(entity, partialTick, poseStack, buffers);
        }
    }

    @Override
    protected void setupRotations(SteveEntity entity, PoseStack poseStack, float bob, float bodyYaw,
                                  float partialTick, float scale) {
        float age = SteveModel.visibleAttackAge(entity, partialTick);
        boolean rollingSlash = entity.swordAttack() == SteveSwordAttack.ROLL_SLASH && age >= 0;
        if (entity.swordAttack() == SteveSwordAttack.SPIN && age >= 0) {
            bodyYaw = entity.spinYaw(age);
        } else if (rollingSlash) {
            bodyYaw = entity.rollSlashYaw();
        } else if (entity.holdsVolleyDispenser()) {
            bodyYaw = entity.dispenserAim(partialTick).getY();
        } else if (SteveModel.visibleStickyAge(entity, partialTick) >= 0) {
            // The stationary body controller can lag a locked piston direction.
            bodyYaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        }
        super.setupRotations(entity, poseStack, bob, bodyYaw, partialTick, scale);
        if (rollingSlash) {
            applyRollTransform(poseStack, age);
        }
    }

    static void applyRollTransform(PoseStack stack, float age) {
        int last = ROLL_GROUND_OFFSETS.length - 1;
        float frame = Mth.clamp(age * 2, 0, last);
        int index = Mth.floor(frame);
        float offset = Mth.catmullrom(frame - index, ROLL_GROUND_OFFSETS[Math.max(0, index - 1)],
                ROLL_GROUND_OFFSETS[index], ROLL_GROUND_OFFSETS[Math.min(last, index + 1)],
                ROLL_GROUND_OFFSETS[Math.min(last, index + 2)]);
        float recovery = Mth.clamp((20 - age) / (20 - SteveSwordAttack.ROLL_LOCK_TICK), 0, 1);
        stack.translate(0, offset * recovery, 0);
        if (age < SteveSwordAttack.ROLL_END_TICK) {
            float hip = .84F - .18F * SteveSwordAttack.rollTuck(age);
            stack.translate(0, hip, 0);
            stack.mulPose(Axis.XP.rotationDegrees(360 * SteveSwordAttack.rollProgress(age)));
            stack.translate(0, -hip, 0);
        }
    }

    @Override
    protected void scale(SteveEntity entity, PoseStack poseStack, float partialTick) {
        // Match the vanilla player renderer's scale.
        poseStack.scale(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
    }

    @Override
    public ResourceLocation getTextureLocation(SteveEntity entity) {
        return SKIN;
    }

    private static final class SteveHeldItemLayer extends ItemInHandLayer<SteveEntity, SteveModel> {
        private final BlockRenderDispatcher blocks;
        private final ItemRenderer items;
        private final ModelManager models;
        @Nullable private Vector3f rodTip;
        private final SteveSwordEffects swordEffects;

        SteveHeldItemLayer(SteveRenderer renderer, EntityRendererProvider.Context context) {
            super(renderer, context.getItemInHandRenderer());
            blocks = context.getBlockRenderDispatcher();
            items = context.getItemRenderer();
            models = context.getModelManager();
            swordEffects = renderer.swordEffects;
        }

        @Override
        protected void renderArmWithItem(LivingEntity entity, ItemStack item, ItemDisplayContext context,
                                         HumanoidArm arm, PoseStack stack, MultiBufferSource buffers, int light) {
            if (entity instanceof SteveEntity steve && steve.holdsVolleyDispenser()) {
                if (arm == HumanoidArm.RIGHT) {
                    renderDispenser(stack, buffers, light);
                }
                return;
            }
            if (arm == HumanoidArm.RIGHT && item.is(Items.FISHING_ROD)
                    && entity instanceof SteveEntity angler && angler.getFishingHook() != null) {
                renderCastRod(item, context, stack, buffers, light);
                return;
            }
            boolean sticky = item.is(Items.STICKY_PISTON);
            if (arm == HumanoidArm.LEFT && entity instanceof SteveEntity steve
                    && (sticky && SteveModel.visibleStickyAge(steve, 0) >= 0
                            || item.is(Items.PISTON) && steve.applePistonAge(0) >= 0)) {
                renderPiston(steve, sticky, stack, buffers, light);
                return;
            }
            super.renderArmWithItem(entity, item, context, arm, stack, buffers, light);
            if (entity instanceof SteveEntity swordsman && arm == swordsman.getMainArm() && item.is(ItemTags.SWORDS)) {
                swordEffects.capture(getParentModel(), swordsman, item, arm, context, stack, items);
            }
        }

        private void renderPiston(SteveEntity steve, boolean sticky, PoseStack stack, MultiBufferSource buffers, int light) {
            var grip = getParentModel().leftPistonGrip();
            float extension = getParentModel().pistonExtension();
            float shell = Mth.lerp(extension, .40F, .74F);
            // A rear grip leaves room for the helmet while the sticky piston is raised.
            float baseFront = grip.z - shell * (sticky ? .75F : .5F);
            var base = (sticky ? Blocks.STICKY_PISTON : Blocks.PISTON).defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.NORTH)
                    .setValue(BlockStateProperties.EXTENDED, extension > 0);
            draw(base, stack, buffers, light, grip.x, grip.y, baseFront, shell, shell);
            if (extension > 0) {
                float reach = sticky ? SteveStickyPiston.visibleReach(steve, extension)
                        : SteveApplePiston.visibleReach(steve, extension);
                float nose = Math.min(baseFront, -reach / PLAYER_SCALE);
                float width = Mth.lerp(extension, .40F, 1.04F);
                // The head model ends at 20/16 blocks. Keep its shaft inside the body as it extends.
                float depth = (grip.z + shell * .12F - nose) / 1.25F;
                var head = Blocks.PISTON_HEAD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH)
                        .setValue(BlockStateProperties.PISTON_TYPE, sticky ? PistonType.STICKY : PistonType.DEFAULT);
                draw(head, stack, buffers, light, grip.x, grip.y, nose, width, depth);
            }
        }

        private void renderDispenser(PoseStack stack, MultiBufferSource buffers, int light) {
            stack.pushPose();
            getParentModel().translateToDispenser(stack);
            float size = (float) SteveDispenserVolley.PROP_WIDTH / PLAYER_SCALE;
            stack.scale(-size, -size, size);
            stack.translate(-.5F, -.5F, -.5F);
            BlockState dispenser = Blocks.DISPENSER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH);
            blocks.renderSingleBlock(dispenser, stack, buffers, light, OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }

        private void renderCastRod(ItemStack item, ItemDisplayContext display, PoseStack stack,
                                   MultiBufferSource buffers, int light) {
            stack.pushPose();
            getParentModel().translateToHand(HumanoidArm.RIGHT, stack);
            stack.mulPose(Axis.XP.rotationDegrees(-90));
            stack.mulPose(Axis.YP.rotationDegrees(180));
            stack.translate(1 / 16.0F, .125F, -.625F);
            var model = models.getModel(CAST_ROD_MODEL);
            items.render(item, display, false, stack, buffers, light, OverlayTexture.NO_OVERLAY, model);

            ClientHooks.handleCameraTransforms(stack, model, display, false);
            stack.translate(-.5F, -.5F, -.5F);
            // The last pixel of the vanilla cast rod, after the actual hand and item transforms.
            rodTip = stack.last().pose().transformPosition(.91F, .91F, .5F, new Vector3f());
            stack.popPose();
        }

        private void draw(BlockState block, PoseStack stack, MultiBufferSource buffers, int light,
                          float x, float y, float z, float width, float depth) {
            stack.pushPose();
            stack.translate(x, y, z);
            stack.scale(-width, -width, depth);
            stack.translate(-.5F, -.5F, 0);
            blocks.renderSingleBlock(block, stack, buffers, light, OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
    }
}
