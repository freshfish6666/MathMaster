package com.freshfish.mathmaster;

import com.freshfish.mathmaster.client.BookshelfQuizScreen;
import com.freshfish.mathmaster.client.AxiomDeductionScreen;
import com.freshfish.mathmaster.client.AxiomCaseScreen;
import com.freshfish.mathmaster.client.DistributionImprinterScreen;
import com.freshfish.mathmaster.client.DigitalPortalScreen;
import com.freshfish.mathmaster.client.LuoshuScreen;
import com.freshfish.mathmaster.client.ZenosDreamExitScreen;
import com.freshfish.mathmaster.client.AxiomSkillKeyHandler;
import com.freshfish.mathmaster.client.GraduationCapModel;
import com.freshfish.mathmaster.client.PrimeMarkRenderer;
import com.freshfish.mathmaster.client.WellProjectionRenderer;
import com.freshfish.mathmaster.client.entity.EightModel;
import com.freshfish.mathmaster.client.entity.FiveModel;
import com.freshfish.mathmaster.client.entity.FiveRenderer;
import com.freshfish.mathmaster.client.entity.FairyValleyLetterRenderer;
import com.freshfish.mathmaster.client.entity.FourCrawlerModel;
import com.freshfish.mathmaster.client.entity.FourCrawlerRenderer;
import com.freshfish.mathmaster.client.entity.FourDuelistModel;
import com.freshfish.mathmaster.client.entity.FourDuelistRenderer;
import com.freshfish.mathmaster.client.entity.FourGunnerModel;
import com.freshfish.mathmaster.client.entity.FourGunnerRenderer;
import com.freshfish.mathmaster.client.entity.SixModel;
import com.freshfish.mathmaster.client.entity.SixRenderer;
import com.freshfish.mathmaster.client.entity.SevenModel;
import com.freshfish.mathmaster.client.entity.SevenRenderer;
import com.freshfish.mathmaster.client.entity.EightRenderer;
import com.freshfish.mathmaster.client.entity.NineModel;
import com.freshfish.mathmaster.client.entity.NineRenderer;
import com.freshfish.mathmaster.client.entity.SteveFishingHookRenderer;
import com.freshfish.mathmaster.client.entity.SteveRenderer;
import com.freshfish.mathmaster.client.entity.WellKeeperRenderer;
import com.freshfish.mathmaster.client.entity.SteveSlashWaveRenderer;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.init.ModParticles;
import com.freshfish.mathmaster.client.entity.BlackWraithParticle;
import com.freshfish.mathmaster.client.entity.BlackWraithRenderer;
import com.freshfish.mathmaster.client.entity.CityHuskRenderer;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.freshfish.mathmaster.client.InsightMirrorHud;
import com.freshfish.mathmaster.client.DigitalPollutionMeterHud;
import com.freshfish.mathmaster.client.WastelandRelics;
import com.freshfish.mathmaster.client.AuthorityTooltips;
import com.freshfish.mathmaster.event.ValleyTrinkets;
import com.freshfish.mathmaster.client.DigitalPollutionCorruptionOverlay;
import com.freshfish.mathmaster.client.MathMasterGuideScreen;
import com.freshfish.mathmaster.client.InsightQuizScreen;
import com.freshfish.mathmaster.client.InvolutionClientController;
import com.freshfish.mathmaster.client.GeodesicClientController;
import com.freshfish.mathmaster.client.PhotoMotionClient;
import com.freshfish.mathmaster.client.ReturnAnchorScreen;
import com.freshfish.mathmaster.network.ReturnAnchorsPayload;
import com.freshfish.mathmaster.client.SelfInsightScreen;
import com.freshfish.mathmaster.event.FoodIntelligenceHandler;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModBlockEntities;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.init.ModMenuTypes;
import com.freshfish.mathmaster.network.InsightFailurePayload;
import com.freshfish.mathmaster.network.InvolutionStatePayload;
import com.freshfish.mathmaster.network.GeodesicStatePayload;
import com.freshfish.mathmaster.network.PhotoActionPayload;
import com.freshfish.mathmaster.network.DigitalPollutionMeterPayload;
import com.freshfish.mathmaster.network.DigitalPollutionCapacityPayload;
import com.freshfish.mathmaster.network.LearningAppNetworking;
import com.freshfish.mathmaster.network.SelfInsightPayload;
import com.freshfish.mathmaster.client.learning.LearningCatalogClientState;
import com.freshfish.mathmaster.quiz.QuizBank;
import com.freshfish.mathmaster.pollution.PurifyingDrinks;
import com.freshfish.mathmaster.reward.QuizPurification;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import com.freshfish.mathmaster.client.WrappedAnswerButton;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import com.freshfish.mathmaster.init.ModFluids;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

@Mod(value = MathMaster.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public class MathMasterClient {
    private static com.freshfish.mathmaster.client.RefutationShieldRenderer refutationShieldRenderer;
    public MathMasterClient(net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT,
                com.freshfish.mathmaster.config.PistolClientConfig.SPEC,"mathmaster-client.toml");
        InsightFailurePayload.setClientHandler(InsightMirrorHud::showTooDifficult);
        DigitalPollutionCapacityPayload.setClientHandler(
                payload -> DigitalPollutionMeterHud.setCapacity(payload.capacity())
        );
        DigitalPollutionMeterPayload.setClientHandler(payload -> {
            DigitalPollutionMeterHud.accept(payload);
            DigitalPollutionCorruptionOverlay.accept(payload.pollution());
        });
        LearningAppNetworking.setCatalogClientHandler(LearningCatalogClientState::accept);
        SelfInsightPayload.setClientHandler(payload ->
                Minecraft.getInstance().setScreen(new SelfInsightScreen(payload)));
        InvolutionStatePayload.setClientHandler(InvolutionClientController::accept);
        GeodesicStatePayload.setClientHandler(GeodesicClientController::accept);
        PhotoActionPayload.setClientHandler(PhotoMotionClient::reject);
        com.freshfish.mathmaster.network.QChainPayload.setClientHandler(
                com.freshfish.mathmaster.client.QChainRenderer::accept);
        com.freshfish.mathmaster.network.TenthSlotPayload.setClientHandler(
                com.freshfish.mathmaster.client.TenthSlotClient::accept);
        com.freshfish.mathmaster.network.TenthSlotHintPayload.setClientHandler(
                com.freshfish.mathmaster.client.TenthSlotClient::preview);
        com.freshfish.mathmaster.network.CityHuskCuePayload.setClientHandler(
                com.freshfish.mathmaster.client.CityHuskPresence::cue);
        com.freshfish.mathmaster.network.CityHuntStatePayload.setClientHandler(
                com.freshfish.mathmaster.client.CityHuntClient::accept);
        com.freshfish.mathmaster.network.CityHuskFinalePayload.setClientHandler(
                com.freshfish.mathmaster.client.CityHuskCinematic::accept);
        com.freshfish.mathmaster.network.ZenosDreamMusicPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenosDreamMusicController::accept);
        com.freshfish.mathmaster.network.ZenosDreamExitMusicPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenosDreamMusicController::exit);
        com.freshfish.mathmaster.network.ZenosDreamAtmospherePayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenosDreamAtmosphereController::accept);
        com.freshfish.mathmaster.network.ZenosDreamBlackFogPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenosDreamBlackFogRenderer::accept);
        com.freshfish.mathmaster.network.ZenosDreamRunWarningPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenosDreamRunWarning::accept);
        com.freshfish.mathmaster.network.PrismBeamStatePayload.setClientHandler(
                com.freshfish.mathmaster.client.PrismBeamRenderer::accept);
        ReturnAnchorsPayload.setClientHandler(ReturnAnchorScreen::accept);
        com.freshfish.mathmaster.network.PrimeComboStatePayload.setClientHandler(
                com.freshfish.mathmaster.client.PrimeComboOverlay::accept);
        com.freshfish.mathmaster.network.PrimePistolFeedbackPayload.setClientHandler(
                com.freshfish.mathmaster.client.PrimePistolFeedback::accept);
        com.freshfish.mathmaster.network.FairyFlowerBloodPayload.setClientHandler(
                com.freshfish.mathmaster.client.FairyFlowerTideScreen::hit);
        com.freshfish.mathmaster.network.DigitalMusicAreaPayload.setClientHandler(
                com.freshfish.mathmaster.client.DigitalMusicController::acceptArea);
        com.freshfish.mathmaster.network.CourtStatePayload.setClientHandler(
                com.freshfish.mathmaster.client.CourtClient::accept);
        com.freshfish.mathmaster.network.CourtShowPayload.setClientHandler(
                com.freshfish.mathmaster.client.CourtClient::acceptShow);
        com.freshfish.mathmaster.network.CourtWatchPayload.setClientHandler(
                com.freshfish.mathmaster.client.CourtClient::acceptWatch);
        com.freshfish.mathmaster.network.ZenithPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenithSky::accept);
        com.freshfish.mathmaster.network.SolarPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenithSky::accept);
        com.freshfish.mathmaster.network.LunarPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenithSky::accept);
        com.freshfish.mathmaster.network.SoleMoonPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenithSky::accept);
        com.freshfish.mathmaster.network.MirrorPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenithSky::accept);
        com.freshfish.mathmaster.network.CrimsonMoonPayload.setClientHandler(
                com.freshfish.mathmaster.client.ZenithSky::accept);
        com.freshfish.mathmaster.network.StevePhaseTwoImpactPayload.setClientHandler(
                com.freshfish.mathmaster.client.StevePhaseTwoImpact::start);
        com.freshfish.mathmaster.network.FourSoulStatePayload.setClientHandler(
                com.freshfish.mathmaster.client.FourSoulView::accept);
        com.freshfish.mathmaster.network.FourClawControlPayload.setClientHandler(
                com.freshfish.mathmaster.client.FourClawView::accept);
        com.freshfish.mathmaster.network.FourDialoguePayload.setClientHandler(
                com.freshfish.mathmaster.client.dialogue.FourDialogueClient::accept);
        com.freshfish.mathmaster.network.WellKeeperDialoguePayload.setClientHandler(
                com.freshfish.mathmaster.client.dialogue.WellKeeperDialogueClient::accept);
        com.freshfish.mathmaster.network.FourPowerPayload.setClientHandler(
                com.freshfish.mathmaster.client.FourPowerOverlay::accept);
        com.freshfish.mathmaster.network.SteveAbsorptionPayload.setClientHandler(
                com.freshfish.mathmaster.client.SteveAbsorptionOverlay::start);
        NeoForge.EVENT_BUS.addListener(AxiomSkillKeyHandler::onClientTick);
        NeoForge.EVENT_BUS.addListener(com.freshfish.mathmaster.client.PrimePistolInput::mouse);
        NeoForge.EVENT_BUS.addListener(com.freshfish.mathmaster.client.PrimePistolInput::key);
        NeoForge.EVENT_BUS.addListener(com.freshfish.mathmaster.client.PrimePistolInput::vanillaInteraction);
        NeoForge.EVENT_BUS.addListener(com.freshfish.mathmaster.client.HarmonicSwordClient::emptyClick);
        NeoForge.EVENT_BUS.addListener(com.freshfish.mathmaster.client.HarmonicSwordClient::tick);
        NeoForge.EVENT_BUS.addListener(com.freshfish.mathmaster.client.PrimePistolFeedback::tick);
        NeoForge.EVENT_BUS.addListener(com.freshfish.mathmaster.client.PrimePistolFeedback::camera);
        NeoForge.EVENT_BUS.addListener(InvolutionClientController::onRenderLiving);
        NeoForge.EVENT_BUS.addListener(PrimeMarkRenderer::onRenderNameTag);
    }

    @SubscribeEvent
    static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager ->
                com.freshfish.mathmaster.client.entity.FourRenderer.preloadTextures());
        event.registerReloadListener((ResourceManagerReloadListener) manager ->
                com.freshfish.mathmaster.client.FourSoulView.reloadModels());
        event.registerReloadListener((ResourceManagerReloadListener) manager -> WrappedAnswerButton.invalidateLayouts());
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            if (refutationShieldRenderer != null) refutationShieldRenderer.invalidate();
        });
    }

    @SubscribeEvent
    static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        var egg = ModItems.FAIRY_CANARD_JET_SPAWN_EGG.get();
        event.register((stack, tint) -> egg.getColor(tint), egg);
    }

    @SubscribeEvent
    static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        AxiomSkillKeyHandler.registerKeys(event);
        event.register(PhotoMotionClient.DASH_KEY);
    }

    @SubscribeEvent
    static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenuTypes.BOOKSHELF_QUIZ.get(), BookshelfQuizScreen::new);
        event.register(ModMenuTypes.MATHMASTER_GUIDE.get(), MathMasterGuideScreen::new);
        event.register(ModMenuTypes.INSIGHT_QUIZ.get(), InsightQuizScreen::new);
        event.register(ModMenuTypes.AXIOM_DEDUCTION_TABLE.get(), AxiomDeductionScreen::new);
        event.register(ModMenuTypes.AXIOM_CASE.get(), AxiomCaseScreen::new);
        event.register(ModMenuTypes.DISTRIBUTION_IMPRINTER.get(), DistributionImprinterScreen::new);
        event.register(ModMenuTypes.LUOSHU_DEVELOPING_TABLE.get(), LuoshuScreen::new);
        event.register(ModMenuTypes.ZENOS_DREAM_EXIT.get(), ZenosDreamExitScreen::new);
        event.register(ModMenuTypes.DIGITAL_PORTAL.get(), DigitalPortalScreen::new);
    }

    @SubscribeEvent
    static void onRegisterEntityLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(com.freshfish.mathmaster.client.entity.FittingMannequinModel.LAYER,
                com.freshfish.mathmaster.client.entity.FittingMannequinModel::createLayer);
        event.registerLayerDefinition(com.freshfish.mathmaster.client.entity.CaptiveGirlModel.LAYER,
                com.freshfish.mathmaster.client.entity.CaptiveGirlModel::createBodyLayer);
        event.registerLayerDefinition(FourCrawlerModel.LAYER, FourCrawlerModel::createBodyLayer);
        event.registerLayerDefinition(FourGunnerModel.LAYER, FourGunnerModel::createBodyLayer);
        event.registerLayerDefinition(FourDuelistModel.LAYER, FourDuelistModel::createBodyLayer);
        event.registerLayerDefinition(com.freshfish.mathmaster.client.entity.AlgebraCondemnedModel.LAYER,
                com.freshfish.mathmaster.client.entity.AlgebraCondemnedModel::createBodyLayer);
        event.registerLayerDefinition(FiveModel.LAYER, FiveModel::createBodyLayer);
        event.registerLayerDefinition(EightModel.LAYER, EightModel::createBodyLayer);
        event.registerLayerDefinition(SixModel.LAYER, SixModel::createBodyLayer);
        event.registerLayerDefinition(com.freshfish.mathmaster.client.entity.GeometryHolderModel.LAYER,
                com.freshfish.mathmaster.client.entity.GeometryHolderModel::createBodyLayer);
        event.registerLayerDefinition(com.freshfish.mathmaster.client.entity.GeometryConstructModel.LAYER,
                com.freshfish.mathmaster.client.entity.GeometryConstructModel::createBodyLayer);
        event.registerLayerDefinition(SevenModel.LAYER, SevenModel::createBodyLayer);
        event.registerLayerDefinition(com.freshfish.mathmaster.client.entity.SkeletonDemonModel.LAYER,
                com.freshfish.mathmaster.client.entity.SkeletonDemonModel::createBodyLayer);
        event.registerLayerDefinition(NineModel.LAYER, NineModel::createBodyLayer);
        event.registerLayerDefinition(GraduationCapModel.LAYER, GraduationCapModel::createBodyLayer);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            net.minecraft.client.renderer.item.ItemProperties.register(ModItems.REFUTATION_SHIELD.get(),
                    ResourceLocation.withDefaultNamespace("blocking"),
                    (stack, level, entity, seed) -> entity != null && entity.isUsingItem()
                            && entity.getUsedItemHand() == net.minecraft.world.InteractionHand.OFF_HAND
                            && entity.getUseItem() == stack ? 1 : 0);
            com.freshfish.mathmaster.client.entity.SkeletonDemonBowAnimation.register();
            com.freshfish.mathmaster.client.PrimePistolFeedback.registerProperty();
            com.freshfish.mathmaster.client.HarmonicSwordClient.registerProperty();
            com.freshfish.mathmaster.client.DreamTopAppearance.register();
            WastelandRelics.register();
            com.freshfish.mathmaster.client.CityChestOutlines.register();
            net.minecraft.client.renderer.item.ItemProperties.register(ModItems.FLOWER_MASK.get(),
                    ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "flower_mask_tier"),
                    (stack, level, entity, seed) -> ValleyTrinkets.maskTier(DigitalPollutionMeterHud.currentPollution()) / 3F);
            ItemBlockRenderTypes.setRenderLayer(
                    ModFluids.DIGITALLY_POLLUTED_WATER.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(
                    ModFluids.FLOWING_DIGITALLY_POLLUTED_WATER.get(), RenderType.translucent());
        });
    }

    @SubscribeEvent
    static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose,
                    net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm,
                    ItemStack stack, float partialTick, float equipProcess, float swingProcess) {
                com.freshfish.mathmaster.client.PrimePistolFeedback.transform(pose, stack, partialTick);
                // Add to the ordinary hand/equip transforms, preserving native left/right placement.
                return false;
            }
        }, ModItems.PRIME_PISTOL.get());
        event.registerItem(new IClientItemExtensions() {
            @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (refutationShieldRenderer == null) refutationShieldRenderer = new com.freshfish.mathmaster.client.RefutationShieldRenderer();
                return refutationShieldRenderer;
            }
        }, ModItems.REFUTATION_SHIELD.get());
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "block/digitally_polluted_water_still");
            }
            @Override
            public ResourceLocation getFlowingTexture() {
                return ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "block/digitally_polluted_water_flow");
            }
        }, ModFluids.DIGITALLY_POLLUTED_WATER_TYPE.get());
        event.registerItem(new IClientItemExtensions() {
            private GraduationCapModel model;

            @Override
            public HumanoidModel<?> getHumanoidArmorModel(
                    LivingEntity livingEntity,
                    ItemStack itemStack,
                    EquipmentSlot equipmentSlot,
                    HumanoidModel<?> original
            ) {
                if (this.model == null) {
                    this.model = new GraduationCapModel(
                            Minecraft.getInstance().getEntityModels().bakeLayer(GraduationCapModel.LAYER)
                    );
                }
                return this.model;
            }
        }, ModItems.GRADUATION_CAP.get());
    }

    @SubscribeEvent
    static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(SteveRenderer.CAST_ROD_MODEL);
    }

    @SubscribeEvent
    static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.WELL_SOCKET.get(), WellProjectionRenderer::new);
        event.registerEntityRenderer(ModEntities.BLACK_WRAITH.get(), BlackWraithRenderer::new);
        event.registerEntityRenderer(ModEntities.CITY_HUSK.get(), CityHuskRenderer::new);
        event.registerEntityRenderer(ModEntities.FITTING_MANNEQUIN.get(),
                com.freshfish.mathmaster.client.entity.FittingMannequinRenderer::new);
        event.registerEntityRenderer(ModEntities.FIVE.get(), FiveRenderer::new);
        event.registerEntityRenderer(ModEntities.FAIRY_VALLEY_TANK.get(),
                com.freshfish.mathmaster.client.entity.FairyValleyTankRenderer::new);
        event.registerEntityRenderer(ModEntities.FAIRY_SPIDER_TANK.get(),
                com.freshfish.mathmaster.client.entity.FairySpiderTankRenderer::new);
        event.registerEntityRenderer(ModEntities.FAIRY_FLOWER.get(),
                com.freshfish.mathmaster.client.entity.FairyValleyFlowerRenderer::new);
        event.registerEntityRenderer(ModEntities.FAIRY_CANARD_JET.get(),
                com.freshfish.mathmaster.client.entity.FairyCanardJetRenderer::new);
        event.registerEntityRenderer(ModEntities.FAIRY_CANARD_RAID.get(),
                com.freshfish.mathmaster.client.entity.FairyCanardRaidRenderer::new);
        event.registerEntityRenderer(ModEntities.FAIRY_QXQ.get(), context -> new FairyValleyLetterRenderer(context, .55F));
        event.registerEntityRenderer(ModEntities.FAIRY_LETTER_Q.get(), context -> new FairyValleyLetterRenderer(context, .35F));
        event.registerEntityRenderer(ModEntities.FAIRY_LETTER_X.get(), context -> new FairyValleyLetterRenderer(context, .3F));
        event.registerEntityRenderer(ModEntities.FAIRY_TANK_SHELL.get(),
                com.freshfish.mathmaster.client.entity.FairyTankShellRenderer::new);
        event.registerEntityRenderer(ModEntities.FAIRY_FLOWER_PETAL.get(),
                com.freshfish.mathmaster.client.entity.FairyFlowerPetalRenderer::new);
        event.registerEntityRenderer(ModEntities.FAIRY_FLOWER_SPIKES.get(),
                com.freshfish.mathmaster.client.entity.FairyFlowerSpikesRenderer::new);
        event.registerEntityRenderer(ModEntities.FAIRY_FLOWER_MUSIC_BOX.get(),
                com.freshfish.mathmaster.client.entity.FairyFlowerMusicBoxRenderer::new);
        event.registerEntityRenderer(ModEntities.EIGHT.get(), EightRenderer::new);
        event.registerEntityRenderer(ModEntities.SIX.get(), SixRenderer::new);
        event.registerEntityRenderer(ModEntities.GEOMETRY_HOLDER.get(),
                com.freshfish.mathmaster.client.entity.GeometryHolderRenderer::new);
        event.registerEntityRenderer(ModEntities.GEOMETRY_CONSTRUCT.get(),
                com.freshfish.mathmaster.client.entity.GeometryConstructRenderer::new);
        event.registerEntityRenderer(ModEntities.SEVEN.get(), SevenRenderer::new);
        event.registerEntityRenderer(ModEntities.SKELETON_DEMON.get(),
                com.freshfish.mathmaster.client.entity.SkeletonDemonRenderer::new);
        event.registerEntityRenderer(ModEntities.SKELETON_DEMON_ARROW.get(),
                com.freshfish.mathmaster.client.entity.SkeletonDemonArrowRenderer::new);
        event.registerEntityRenderer(ModEntities.ALGEBRA_CONDEMNED.get(),
                com.freshfish.mathmaster.client.entity.AlgebraCondemnedRenderer::new);
        event.registerEntityRenderer(ModEntities.ALGEBRA_FIREBALL.get(),
                com.freshfish.mathmaster.client.entity.AlgebraFireballRenderer::new);
        event.registerEntityRenderer(ModEntities.ALGEBRA_ORBIT_FIREBALL.get(),
                com.freshfish.mathmaster.client.entity.AlgebraOrbitFireballRenderer::new);
        event.registerEntityRenderer(ModEntities.NINE.get(), NineRenderer::new);
        event.registerEntityRenderer(ModEntities.PRIME_BULLET.get(), com.freshfish.mathmaster.client.entity.PrimeBulletRenderer::new);
        event.registerEntityRenderer(ModEntities.HARMONIC_WAVE.get(), com.freshfish.mathmaster.client.entity.HarmonicWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.Z_ALTAR_RITUAL.get(), com.freshfish.mathmaster.client.entity.ZAltarRitualRenderer::new);
        event.registerEntityRenderer(ModEntities.Q_ALTAR_RITUAL.get(), com.freshfish.mathmaster.client.entity.QAltarRitualRenderer::new);
        event.registerEntityRenderer(ModEntities.CAPTIVE_GIRL.get(), com.freshfish.mathmaster.client.entity.CaptiveGirlRenderer::new);
        event.registerEntityRenderer(ModEntities.STEVE.get(), SteveRenderer::new);
        event.registerEntityRenderer(ModEntities.WELL_KEEPER.get(), WellKeeperRenderer::new);
        event.registerEntityRenderer(ModEntities.STEVE_DISPENSER_ARROW.get(),
                net.minecraft.client.renderer.entity.TippableArrowRenderer::new);
        event.registerEntityRenderer(ModEntities.STEVE_FISHING_HOOK.get(), SteveFishingHookRenderer::new);
        event.registerEntityRenderer(ModEntities.STEVE_SLASH_WAVE.get(), SteveSlashWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.STEVE_THROWN_PEARL.get(),
                net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUR_CLONE_1.get(), com.freshfish.mathmaster.client.entity.CaptiveGirlRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUR_CLONE_2.get(), FourCrawlerRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUR_CLONE_3.get(), FourGunnerRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUR_CLONE_4.get(), FourDuelistRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUR_DUELIST_TRIDENT.get(),
                net.minecraft.client.renderer.entity.ThrownTridentRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUR.get(), com.freshfish.mathmaster.client.entity.FourRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUR_POWER_ORB.get(),
                com.freshfish.mathmaster.client.entity.FourPowerOrbRenderer::new);
        event.registerEntityRenderer(ModEntities.STEVE_POWER_ORB.get(),
                com.freshfish.mathmaster.client.entity.StevePowerOrbRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUR_STORM_BOLT.get(), com.freshfish.mathmaster.client.entity.FourStormBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUR_PLASMA_CHARGE.get(), com.freshfish.mathmaster.client.entity.FourPlasmaRenderer::new);
    }

    @SubscribeEvent
    static void onRegisterParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.WRAITH_SMOKE.get(), sprites ->
                (options, level, x, y, z, dx, dy, dz) -> new BlackWraithParticle(level, x, y, z, dx, dy, dz, sprites, false));
        event.registerSpriteSet(ModParticles.WRAITH_SEAM.get(), sprites ->
                (options, level, x, y, z, dx, dy, dz) -> new BlackWraithParticle(level, x, y, z, dx, dy, dz, sprites, true));
    }

    @SubscribeEvent
    static void onItemTooltip(ItemTooltipEvent event) {
        if (event.getToolTip().isEmpty()) {
            return;
        }
        AuthorityTooltips.add(event, DigitalPollutionMeterHud::currentPollution,
                () -> WastelandRelics.dialPhase(Minecraft.getInstance().level));
        var food = event.getItemStack().getItem();
        int purification = FoodIntelligenceHandler.purification(food);
        if (purification > 0) {
            event.getToolTip().add(Component.translatable("tooltip.mathmaster.food.purification", purification)
                    .withStyle(ChatFormatting.AQUA));
            if (FoodIntelligenceHandler.sharedDrink(food)) {
                event.getToolTip().add(Component.translatable("tooltip.mathmaster.food.shared_drink",
                        PurifyingDrinks.SHARED_SECONDS).withStyle(ChatFormatting.GRAY));
            }
        }

        if(event.getItemStack().is(ModItems.DREAM_TOP.get()))
            event.getToolTip().add(Component.translatable("tooltip.mathmaster.dream_top").withStyle(ChatFormatting.GRAY));

        if (isLingxuTool(event)) {
            event.getToolTip().add(
                    Component.translatable("tooltip.mathmaster.lingxu_tool.flow")
                            .withStyle(ChatFormatting.GRAY)
            );
        }

        if (isLingxuArmor(event)) {
            event.getToolTip().add(
                    Component.translatable("tooltip.mathmaster.lingxu_armor.flow")
                            .withStyle(ChatFormatting.GRAY)
            );
            event.getToolTip().add(
                    Component.translatable("tooltip.mathmaster.lingxu_armor.set_bonus")
                            .withStyle(ChatFormatting.DARK_PURPLE)
            );
        }

        if (event.getItemStack().is(ModItems.FIVE_SPAWN_EGG.get())) {
            event.getToolTip().add(
                    Component.translatable("tooltip.mathmaster.five_spawn_egg.experimental")
                            .withStyle(ChatFormatting.YELLOW)
            );
        }

        if (event.getItemStack().is(ModItems.MATHEMATICAL_RING.get())) {
            event.getToolTip().add(Component.translatable("tooltip.mathmaster.mathematical_ring")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            event.getToolTip().add(Component.translatable("tooltip.mathmaster.mathematical_ring.creative_only")
                    .withStyle(ChatFormatting.GRAY));
        }

        if (event.getEntity() == null) {
            return;
        }

        QuizBank bank = QuizBank.byItem(event.getItemStack().getItem());
        if (bank == null) {
            return;
        }

        event.getToolTip().add(Component.translatable("tooltip.mathmaster.quiz.purification",
                QuizPurification.points(bank), QuizPurification.DAILY_LIMIT).withStyle(ChatFormatting.AQUA));
        var progress = event.getEntity().getData(ModAttachments.QUIZ_PROGRESS);
        int total = progress.getDisplayTotalCount(bank);
        if (total < 0) {
            return;
        }

        Component suffix = Component.literal(
                " (" + progress.getDisplayCorrectCount(bank) + "/" + total + ")"
        ).withStyle(ChatFormatting.WHITE);
        event.getToolTip().set(0, event.getToolTip().get(0).copy().append(suffix));
    }

    private static boolean isLingxuTool(ItemTooltipEvent event) {
        return event.getItemStack().is(ModItems.LINGXU_SWORD.get())
                || event.getItemStack().is(ModItems.LINGXU_PICKAXE.get())
                || event.getItemStack().is(ModItems.LINGXU_AXE.get())
                || event.getItemStack().is(ModItems.LINGXU_SHOVEL.get())
                || event.getItemStack().is(ModItems.LINGXU_HOE.get());
    }

    private static boolean isLingxuArmor(ItemTooltipEvent event) {
        return event.getItemStack().is(ModItems.LINGXU_HELMET.get())
                || event.getItemStack().is(ModItems.LINGXU_CHESTPLATE.get())
                || event.getItemStack().is(ModItems.LINGXU_LEGGINGS.get())
                || event.getItemStack().is(ModItems.LINGXU_BOOTS.get());
    }
}
