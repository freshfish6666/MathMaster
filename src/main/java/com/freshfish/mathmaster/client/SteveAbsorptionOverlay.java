package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.reward.SteveRewardData;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class SteveAbsorptionOverlay {
    private static final int END = SteveRewardData.CINEMATIC_TICKS * 50;
    private static final int[] HITS = {2480, 3570, 4690};
    private static final float[] BLACKOUT = {.28F, .35F, .37F};
    private static final int GOLD = 6810;
    private static final int PHOTOS = 7500;
    private static final int SELF = PHOTOS + 393;
    private static final int FLASH = SELF + 1430;
    private static final int[] PHOTO_ENDS = {7558, 7616, 7676, 7733, 7796, SELF};
    private static final int PHOTO_BLEND = 14;
    private static final ResourceLocation[] GLASS = {
            art("glass_1"), art("glass_2"), art("glass_3")
    };
    private static final ResourceLocation[] MEMORIES = {
            art("nine"), art("geometry_holder"), art("algebra_condemned"), art("five"), art("four"), art("steve")
    };
    private static final ResourceLocation LIGHT = art("light");
    private static final ResourceLocation GOLD_FRONT = art("gold_front");
    private static final ResourceLocation PAPER = art("paper");
    private static final ResourceLocation DREAM_BORDER = art("dream_border");
    private static final ResourceLocation BLOOD_ZH = art("got_you_zh");
    private static final ResourceLocation BLOOD_EN = art("got_you_en");
    private static final Component ABSORBED =
            Component.translatable("message.mathmaster.steve.absorbed").withStyle(ChatFormatting.BOLD);

    private static LocalPlayer viewer;
    private static ClientLevel level;
    private static long startedAt;
    private static SoundInstance sound;
    private static PlayerModel<LocalPlayer> actor;
    private static PlayerSkin.Model actorShape;

    private SteveAbsorptionOverlay() {}

    public static void start() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || age(mc) >= 0) return;
        viewer = mc.player;
        level = mc.level;
        startedAt = Util.getMillis();
        sound = new SimpleSoundInstance(ModSounds.STEVE_ABSORPTION.get().getLocation(), SoundSource.AMBIENT,
                .87F, 1F, RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        mc.getSoundManager().play(sound);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (viewer != null && age(Minecraft.getInstance()) < 0) clear();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        long elapsed = age(mc);
        if (elapsed < 0 || elapsed >= GOLD) return;
        float kick = shakeAmount(elapsed) * mc.options.screenEffectScale().get().floatValue();
        event.setRoll(event.getRoll() + kick * 4.2F * Mth.sin(elapsed * .074F));
        event.setYaw(event.getYaw() + kick * 2.1F * Mth.cos(elapsed * .058F));
        event.setPitch(event.getPitch() + kick * 2.5F * Mth.sin(elapsed * .061F));
    }

    static float musicGain() {
        long elapsed = age(Minecraft.getInstance());
        return elapsed < 0 ? 1 : .16F + .84F * (1 - ramp(elapsed, 0, 420) + ramp(elapsed, FLASH, END));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderGuiEvent.Pre event) {
        var mc = Minecraft.getInstance();
        long elapsed = age(mc);
        if (elapsed < 0) return;
        event.setCanceled(true);
        var gui = event.getGuiGraphics();
        int w = gui.guiWidth();
        int h = gui.guiHeight();
        if (elapsed < HITS[0]) {
            opening(mc, gui, elapsed, w, h);
        } else if (elapsed < GOLD + 650) {
            fracture(mc, gui, elapsed, w, h);
        }
        if (elapsed >= GOLD && elapsed < SELF) {
            memories(gui, elapsed, w, h);
        }
        if (elapsed >= SELF) {
            reflection(mc, gui, elapsed, w, h);
        }
    }

    private static void opening(Minecraft mc, GuiGraphics gui, long elapsed, int w, int h) {
        float white = 1 - ramp(elapsed, 550, 1250);
        wash(gui, w, h, 0xFFF8E8, white);
        wash(gui, w, h, 0x10111B, .50F * (1 - white));
        float opacity = ramp(elapsed, 1000, 1330);
        if (opacity < .025F) return;
        int width = mc.font.width(ABSORBED);
        float scale = Math.min(w * .74F / width, h / 137F);
        var pose = gui.pose();
        pose.pushPose();
        try {
            pose.translate(w * .5F, h * .52F, 0);
            pose.scale(scale, scale, 1);
            gui.drawString(mc.font, ABSORBED, -width / 2, -mc.font.lineHeight / 2,
                    color(0xFFF8EA, opacity), true);
        } finally {
            pose.popPose();
        }
    }

    private static void fracture(Minecraft mc, GuiGraphics gui, long elapsed, int w, int h) {
        float darkness = .50F;
        for (int i = 0; i < HITS.length; i++) {
            darkness += BLACKOUT[i] * ramp(elapsed, HITS[i], HITS[i] + 270);
        }
        wash(gui, w, h, 0x080509, Math.min(1, darkness));
        float kick = shakeAmount(elapsed) * mc.options.screenEffectScale().get().floatValue();
        int x = Math.round(5 * kick * Mth.cos(elapsed * .071F));
        int y = Math.round(4 * kick * Mth.sin(elapsed * .083F));
        float melt = 1 - ramp(elapsed, GOLD, GOLD + 650);
        for (int i = 0; i < HITS.length; i++) {
            if (elapsed < HITS[i]) break;
            float strike = 1 - ramp(elapsed, HITS[i] + 35, HITS[i] + 250);
            texture(gui, GLASS[i], x - 4, y - 4, w + 8, h + 8, 1280, 720,
                    melt * (.52F + .48F * strike));
            wash(gui, w, h, 0x7594B5, .14F * strike * melt);
        }
        if (elapsed < HITS[2]) return;
        float ink = ramp(elapsed, HITS[2], HITS[2] + 90);
        int letterWidth = Math.min(Math.round(w * .65F), Math.round(h * 1.31F));
        int letterHeight = Math.round(letterWidth * 3F / 8F);
        int left = (w - letterWidth) / 2 + x;
        int top = (h - letterHeight) / 2 + y;
        float trail = Mth.lerp(ramp(elapsed, HITS[2] + 90, HITS[2] + 1000), .66F, 1F);
        gui.enableScissor(left, top, left + letterWidth, top + Math.round(letterHeight * trail));
        try {
            boolean chinese = mc.getLanguageManager().getSelected().startsWith("zh_");
            texture(gui, chinese ? BLOOD_ZH : BLOOD_EN, left, top, letterWidth, letterHeight,
                    1024, 384, ink * melt);
        } finally {
            gui.disableScissor();
        }
    }

    private static void memories(GuiGraphics gui, long elapsed, int w, int h) {
        float opening = ramp(elapsed, GOLD, PHOTOS + 160);
        wash(gui, w, h, 0x211314, .99F * opening);
        float radius = .12F + 1.38F * opening;
        if (elapsed >= PHOTOS) radius += .06F * Mth.sin((elapsed - PHOTOS) * .002F);
        int spread = Math.round(Math.max(w, h) * radius);
        texture(gui, LIGHT, (w - spread) / 2, (h - spread) / 2, spread, spread, 512, 512, opening);
        float wave = ramp(elapsed, GOLD, GOLD + 1040);
        int front = Math.round(Math.max(w, h) * (.07F + 1.87F * wave));
        texture(gui, GOLD_FRONT, (w - front) / 2, (h - front) / 2, front, front, 512, 512,
                ramp(elapsed, GOLD, GOLD + 125) * (1 - ramp(elapsed, GOLD + 650, GOLD + 1095)));
        if (elapsed < PHOTOS) return;

        int index = 0;
        while (elapsed >= PHOTO_ENDS[index]) index++;
        long start = index == 0 ? PHOTOS : PHOTO_ENDS[index - 1];
        float transition = ramp(elapsed, start, start + PHOTO_BLEND);
        int width = Math.min(Math.round(w * .74F), Math.round(h * 1.385F));
        int height = Math.round(width * 9F / 16F);
        int left = (w - width) / 2;
        int top = (h - height) / 2;
        washFrame(gui, left - 1, top - 1, width + 2, height + 2, 0xFFD676, .6F + .3F * (1 - transition));
        if (index > 0 && transition < 1) {
            texture(gui, MEMORIES[index - 1], left, top, width, height, 960, 540, 1);
        }
        texture(gui, MEMORIES[index], left, top, width, height, 960, 540, transition);
        washFrame(gui, left, top, width, height, 0xFFBF6C, .17F * (1 - transition));
    }

    private static void reflection(Minecraft mc, GuiGraphics gui, long elapsed, int w, int h) {
        if (elapsed >= FLASH) {
            wash(gui, w, h, 0xFFFFFF, 1 - ramp(elapsed, FLASH + 180, END));
            return;
        }

        wash(gui, w, h, 0xFFFFFF, 1);
        texture(gui, PAPER, 0, 0, w, h, 768, 432, 1);
        drawDreamBorder(gui, elapsed - SELF, w, h);

        var skin = viewer.getSkin();
        if (actor == null || actorShape != skin.model()) {
            actorShape = skin.model();
            boolean slim = actorShape == PlayerSkin.Model.SLIM;
            actor = new PlayerModel<>(mc.getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
        }
        drawReflection(gui, skin, elapsed, w, h);
    }

    private static void drawDreamBorder(GuiGraphics gui, long elapsed, int w, int h) {
        float motion = elapsed * .0018F;
        float pulse = .90F + .10F * Mth.sin(motion);
        texture(gui, DREAM_BORDER, 0, 0, w, h, 960, 540, pulse);
        int glow = Math.round(h * .49F);
        int drift = Math.round(w * .047F * Mth.sin(motion + 1F));
        texture(gui, LIGHT, w / 8 - glow / 2 + drift, -glow / 2, glow, glow, 512, 512,
                .40F + .11F * Mth.cos(motion));
        texture(gui, LIGHT, w * 7 / 8 - glow / 2 - drift, h - glow / 2, glow, glow, 512, 512,
                .34F - .11F * Mth.cos(motion));
    }

    private static void drawReflection(GuiGraphics gui, PlayerSkin skin, long elapsed, int w, int h) {
        float turn = ramp(elapsed, SELF, FLASH);
        float glance = ramp(elapsed, FLASH - 120, FLASH);
        float breath = Mth.sin((elapsed - SELF) * .005F);
        actor.hat.visible = viewer.isModelPartShown(PlayerModelPart.HAT);
        actor.jacket.visible = viewer.isModelPartShown(PlayerModelPart.JACKET);
        actor.leftSleeve.visible = viewer.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        actor.rightSleeve.visible = viewer.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        actor.leftPants.visible = viewer.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        actor.rightPants.visible = viewer.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
        actor.head.yRot = (58 * turn + 17 * glance) * Mth.DEG_TO_RAD;
        actor.head.xRot = -.10F + .09F * turn;
        actor.hat.copyFrom(actor.head);
        actor.body.yRot = .16F * turn;
        actor.jacket.copyFrom(actor.body);
        actor.leftArm.zRot = -.045F - .05F * turn;
        actor.rightArm.zRot = .048F;
        actor.leftArm.xRot = -.045F + breath * .011F;
        actor.rightArm.xRot = .055F - .07F * turn;
        actor.leftSleeve.copyFrom(actor.leftArm);
        actor.rightSleeve.copyFrom(actor.rightArm);
        actor.leftLeg.xRot = .035F;
        actor.rightLeg.xRot = -.035F;
        actor.leftPants.copyFrom(actor.leftLeg);
        actor.rightPants.copyFrom(actor.rightLeg);

        var pose = gui.pose();
        var buffer = gui.bufferSource();
        var layer = RenderType.entityCutoutNoCull(skin.texture());
        float scale = h * Mth.lerp(turn, .465F, .84F);
        gui.flush();
        Lighting.setupForEntityInInventory();
        pose.pushPose();
        try {
            pose.translate(w * .5F, h * Mth.lerp(turn, .183F, -.075F) + .41F * breath, 180);
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.YP.rotationDegrees(8 + 21 * turn));
            actor.renderToBuffer(pose, buffer.getBuffer(layer), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            buffer.endBatch(layer);
        } finally {
            pose.popPose();
            Lighting.setupFor3DItems();
        }
    }

    private static float shakeAmount(long elapsed) {
        float strength = 0;
        for (int i = 0; i < HITS.length; i++) {
            if (elapsed >= HITS[i]) strength = (.66F + .17F * i) * (1 - ramp(elapsed, HITS[i], HITS[i] + 425));
        }
        return strength;
    }

    private static long age(Minecraft mc) {
        if (viewer == null || viewer != mc.player || level != mc.level || !viewer.isAlive()) return -1;
        long elapsed = Util.getMillis() - startedAt;
        return elapsed < END ? elapsed : -1;
    }

    private static void clear() {
        viewer = null;
        level = null;
        actor = null;
        if (sound != null) {
            Minecraft.getInstance().getSoundManager().stop(sound);
            sound = null;
        }
    }

    private static float ramp(long t, long from, long to) {
        float x = Mth.clamp((t - from) / (float) (to - from), 0F, 1F);
        return x * x * (3 - 2 * x);
    }

    private static int color(int rgb, float opacity) {
        return (Math.round(255 * Mth.clamp(opacity, 0F, 1F)) << 24) | rgb;
    }

    private static void wash(GuiGraphics gui, int w, int h, int rgb, float opacity) {
        washFrame(gui, 0, 0, w, h, rgb, opacity);
    }

    private static void washFrame(GuiGraphics gui, int x, int y, int w, int h, int rgb, float opacity) {
        if (opacity > .004F) gui.fill(x, y, x + w, y + h, color(rgb, opacity));
    }

    private static void texture(GuiGraphics gui, ResourceLocation sprite, int x, int y, int w, int h,
                                int sourceWidth, int sourceHeight, float opacity) {
        if (opacity < .004F) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        gui.setColor(1, 1, 1, Mth.clamp(opacity, 0F, 1F));
        try {
            gui.blit(sprite, x, y, w, h, 0F, 0F, sourceWidth, sourceHeight, sourceWidth, sourceHeight);
        } finally {
            gui.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
    }

    private static ResourceLocation art(String name) {
        return ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/gui/steve_absorption/" + name + ".png");
    }
}
