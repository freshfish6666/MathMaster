package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.CrimsonMoon;
import com.freshfish.mathmaster.network.CrimsonMoonPayload;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.LunarFall;
import com.freshfish.mathmaster.dimension.MirrorClock;
import com.freshfish.mathmaster.dimension.SoleMoon;
import com.freshfish.mathmaster.dimension.SolarGravity;
import com.freshfish.mathmaster.dimension.DigitalMusicArea;
import com.freshfish.mathmaster.dimension.SolarPattern;
import com.freshfish.mathmaster.network.SolarPayload;
import com.freshfish.mathmaster.network.LunarPayload;
import com.freshfish.mathmaster.network.MirrorPayload;
import com.freshfish.mathmaster.network.SoleMoonPayload;
import com.freshfish.mathmaster.network.ZenithPayload;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** The shared clock drives a targeted solar gaze or a dimension-wide lunar event. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class ZenithSky {
    public static final ResourceLocation SUN = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/environment/zenith_sun.png");
    public static final ResourceLocation MOON = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/environment/zenith_moon_phases.png");
    private static ShaderInstance shader;
    private static ZenithSky gaze;
    private record Moonfall(ClientLevel level, long start, LunarTide tide) {
        float age(float partial) { return (level.getGameTime() - start) + partial; }
    }
    private static Moonfall fall;
    private record SoleShow(ClientLevel level, long start, SoleMoonSounds sounds) {
        double age(float partial) { return level.getGameTime() - start + (double)partial; }
    }
    private static SoleShow sole;
    private static MirrorScene mirror;
    private record CrimsonShow(ClientLevel level, long start, CrimsonSounds sounds) {
        double age(float partial) { return level.getGameTime() - start + (double)partial; }
    }
    private static CrimsonShow crimson;
    private final ClientLevel level;
    private final long start;
    private final int target;
    private boolean visible;
    private float oldLock, lock;
    private Vec3 oldEye, eye;
    private SolarPayload solar;
    private SolarPayload previous;
    private long updated;

    private ZenithSky(ClientLevel level, ZenithPayload payload) {
        this.level = level;
        start = payload.startTick();
        target = payload.targetId();
        visible = payload.visible();
        oldLock = lock = visible ? 1 : 0;
    }

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) {
        shader = null;
        try {
            var location = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "zenith");
            event.registerShader(new ShaderInstance(event.getResourceProvider(), location,
                    DefaultVertexFormat.POSITION_TEX), loaded -> shader = loaded);
        } catch (IOException ex) {
            LogUtils.getLogger().warn("Could not load the zenith shader, retaining static celestial textures", ex);
        }
    }

    public static void accept(ZenithPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level == null || !DigitalDimension.LEVEL.equals(level.dimension()) || payload.startTick() < 0) {
            if (gaze != null) clear();
        } else if (gaze != null && gaze.level == level && gaze.start == payload.startTick()
                && gaze.target == payload.targetId()) {
            gaze.visible = payload.visible();
        } else {
            clear();
            gaze = new ZenithSky(level, payload);
        }
    }

    public static void accept(LunarPayload payload) {
        var level = Minecraft.getInstance().level;
        long start = payload.startTick();
        if (level == null || !DigitalDimension.LEVEL.equals(level.dimension()) || start < 0
                || level.getGameTime() - start >= LunarFall.DURATION) {
            if (fall != null) clear();
        } else if (fall == null || fall.level != level || fall.start != start) {
            clear();
            fall = new Moonfall(level, start, new LunarTide());
            SolarGravity.beginMoon(level, start);
        }
    }

    public static void accept(SoleMoonPayload payload) {
        var level = Minecraft.getInstance().level;
        long start = payload.startTick();
        if (level == null || !DigitalDimension.LEVEL.equals(level.dimension()) || start < 0
                || level.getGameTime() - start >= SoleMoon.DURATION) {
            if (sole != null) clear();
        } else if (sole == null || sole.level != level || sole.start != start) {
            clear();
            sole = new SoleShow(level, start, new SoleMoonSounds());
        }
    }

    public static void accept(CrimsonMoonPayload payload) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        long start = payload.startTick();
        if (level == null || !DigitalDimension.LEVEL.equals(level.dimension()) || start < 0
                || level.getGameTime() - start >= CrimsonMoon.DURATION) {
            if (crimson != null) clear();
        } else if (crimson == null || crimson.level != level || crimson.start != start) {
            clear();
            crimson = new CrimsonShow(level, start, new CrimsonSounds());
            SolarGravity.beginCrimson(level, start);
            if (mc.player != null && !mc.player.isCreative() && !mc.player.isSpectator()
                    && crimson.age(0) < CrimsonMoon.END) {
                var hint = net.minecraft.network.chat.Component.translatable("message.mathmaster.crimson.shelter");
                mc.player.displayClientMessage(hint,mc.font.width(hint) < mc.getWindow().getGuiScaledWidth()-12);
            }
        }
    }

    public static void accept(MirrorPayload payload) {
        var level = Minecraft.getInstance().level;
        long start = payload.startTick();
        if (level == null || !DigitalDimension.LEVEL.equals(level.dimension()) || start < 0
                || level.getGameTime() - start >= MirrorClock.DURATION) {
            if (mirror != null) clear();
        } else if (mirror == null || mirror.level != level || mirror.start != start) {
            clear();
            mirror = new MirrorScene(level, payload);
        } else {
            mirror.update(payload.since());
        }
    }

    public static double mirrorAge(float partial) {
        return mirror != null && mirror.level == Minecraft.getInstance().level ? mirror.personal(partial) : -1;
    }

    public static float mirrorAngle(float partial) {
        return mirror == null ? 0 : mirror.disc(partial).angle();
    }

    public static void prepareMirror(ClientLevel level, float partial) {
        if (mirror != null && level == mirror.level && shader != null && CourtClient.skyAwakened()) {
            mirror.capture(partial);
        }
    }

    public static void accept(SolarPayload payload) {
        if (gaze != null && gaze.level == Minecraft.getInstance().level && gaze.start == payload.startTick()
                && !payload.equals(gaze.solar)) {
            if (gaze.pattern() != payload.pattern()) SolarGravity.begin(gaze.level, payload.pattern(), payload.startTick());
            gaze.previous = gaze.solar;
            gaze.updated = gaze.level.getGameTime();
            gaze.solar = payload;
        }
    }

    private SolarPattern pattern() {
        return solar == null ? SolarPattern.GAZE : solar.pattern();
    }

    /** Match the vanilla draw and the post-composite pass, including the court handoff. */
    public static float cloudedRain(ClientLevel level, float partialTick, float rain) {
        float cover = Math.max(.72F * FourCastWeather.strength(level, partialTick),
                WastelandWeatherEffects.cloudCover(level, partialTick));
        cover = Math.max(cover, .96F * SteveEclipseAtmosphere.strength(level, partialTick));
        cover = Math.max(cover, CourtClient.veil(partialTick));
        return rain + (1 - rain) * cover;
    }

    public static boolean lateSky() {
        return shader != null && CourtClient.skyAwakened() && ShaderCompat.active();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void afterComposite(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL && lateSky() && !ShaderCompat.shadowPass())
            PackSky.render(event, Minecraft.getInstance().level);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        // Gameplay warnings survive shader failure. Never draw stale coordinates in a new level.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !CourtClient.skyAwakened()
                || ShaderCompat.shadowPass()) return;
        if (fall != null && fall.level == Minecraft.getInstance().level) {
            float age = fall.age(event.getPartialTick().getGameTimeDeltaPartialTick(false));
            if (age >= 0 && age < LunarFall.DURATION) fall.tide.draw(event, fall.level, age);
        } else if (gaze != null && gaze.solar != null && gaze.level == Minecraft.getInstance().level) {
            SolarRenderer.draw(event, gaze.level, gaze.solar, gaze.previous, gaze.updated);
        }
    }

    private static void clear() {
        if (crimson != null) {
            SolarGravity.end(crimson.level);
            crimson.sounds.stop();
            crimson = null;
        }
        if (mirror != null) mirror.portrait.close();
        mirror = null;
        if (sole != null) sole.sounds.stop();
        sole = null;
        if (fall != null) SolarGravity.end(fall.level);
        fall = null;
        if (gaze != null) SolarGravity.end(gaze.level);
        gaze = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (crimson != null) {
            var mc = Minecraft.getInstance();
            long age = crimson.level.getGameTime() - crimson.start;
            if (mc.level != crimson.level || age >= CrimsonMoon.DURATION) clear();
            else if (age >= 0 && !mc.isPaused() && CourtClient.skyAwakened()) crimson.sounds.tick(crimson.level,(int)age);
            return;
        }
        if (mirror != null) {
            var mc = Minecraft.getInstance();
            if (mc.level != mirror.level || mirror.age(0) >= MirrorClock.DURATION) clear();
            else if (!mc.isPaused()) mirror.tick();
            return;
        }
        if (sole != null) {
            var mc = Minecraft.getInstance();
            long age = sole.level.getGameTime() - sole.start;
            if (mc.level != sole.level || age >= SoleMoon.DURATION) clear();
            else if (age >= 0 && !mc.isPaused() && CourtClient.skyAwakened()) sole.sounds.tick(sole.level, (int)age);
            return;
        }
        if (fall != null) {
            var mc = Minecraft.getInstance();
            long age = fall.level.getGameTime() - fall.start;
            if (mc.level != fall.level || age >= LunarFall.DURATION) clear();
            else if (age >= 0 && !mc.isPaused() && CourtClient.skyAwakened()) fall.tide.tick(fall.level, (int)age);
            return;
        }
        if (gaze == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level != gaze.level || mc.level.getGameTime() - gaze.start >= gaze.pattern().duration()) {
            clear();
        } else if (!mc.isPaused()) {
            gaze.follow();
        }
    }

    private void follow() {
        oldLock = lock;
        lock = Mth.approach(lock, visible ? 1 : 0, .10F);
        // Freeze the last visible direction, then let the search take over.
        if (!visible) {
            oldEye = eye;
            if (oldLock == 0) oldEye = eye = null;
            return;
        }
        // Observers outside entity tracking range still see acquisition and the pupil contract.
        Vec3 next = level.getEntity(target) instanceof Player player ? player.getEyePosition()
                : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (eye == null || eye.distanceToSqr(next) > 16*16) eye = next;
        oldEye = eye;
        eye = eye.lerp(next, .16);
    }

    /** Reuse the shared clocks even when the player has disabled sound or the sky shader failed. */
    public static DigitalMusicArea dialArea() {
        if (!CourtClient.skyAwakened() || gaze != null || fall != null || sole != null
                || mirror != null || crimson != null) return null;
        return DigitalMusicController.currentArea();
    }

    private static boolean active() {
        return gaze != null && shader != null && Minecraft.getInstance().level == gaze.level
                && CourtClient.skyAwakened() && Double.isInfinite(CourtClient.sinceSkyJoin(0));
    }

    public static float width(float original) {
        return active() && gaze.pattern().beams() > 1 ? ZenithMotion.width(gaze.pattern()) : original;
    }

    public static Vec3 tint(Vec3 color, float partial) {
        float dim = eclipse(Minecraft.getInstance().level, partial);
        if (dim > 0 && crimson != null) {
            float tide = CrimsonMotion.light(crimson.age(partial));
            return color.lerp(new Vec3(.014+.183*tide, .017-.009*tide, .052-.021*tide), .95*dim);
        }
        if (dim > 0) return color.lerp(new Vec3(.021, .023, .072), .84 * dim);
        float light = moonlight(Minecraft.getInstance().level, partial);
        if (light > 0) return color.lerp(new Vec3(.094, .205, .36), .78 * light);
        if (!active()) return color;
        double age = gaze.level.getGameTime() - gaze.start + (double)partial;
        double shade = ZenithMotion.skyShade(gaze.pattern(), age);
        if (shade <= 0) return color;
        Vec3 sky = switch (gaze.pattern()) {
            case BLESSING -> new Vec3(.97, .73, .38);
            case METEORS -> new Vec3(.19, .055, .105);
            case TWINS -> new Vec3(.50, .132, .055);
            case TRIPLE -> new Vec3(.50, .132, .055).lerp(new Vec3(.71, .258, .088),
                    ZenithMotion.suns(SolarPattern.TRIPLE, age).third());
            default -> new Vec3(.33, .068, .065);
        };
        return color.lerp(sky, .78 * shade);
    }

    static float musicGain() {
        if (crimson != null && crimson.level == Minecraft.getInstance().level) return CrimsonMotion.music(crimson.age(0));
        if (mirror != null && mirror.level == Minecraft.getInstance().level) {
            return (float)(1 - .72*MirrorMotion.silver(mirror.age(0)) - .25*MirrorClock.strain(mirrorAge(0)));
        }
        if (sole != null && sole.level == Minecraft.getInstance().level) return SoleMotion.music(sole.age(0));
        if (fall != null) return 1 - .34F * moonlight(Minecraft.getInstance().level, 0);
        return active() ? 1 - .46F * (float)ZenithMotion.shade(gaze.level.getGameTime() - gaze.start) : 1;
    }

    public static float moonlight(ClientLevel level, float partial) {
        return fall != null && fall.level == level && CourtClient.skyAwakened() ? MoonMotion.light(fall.age(partial)) : 0;
    }

    public static float eclipse(ClientLevel level, float partial) {
        if (crimson != null && crimson.level == level && CourtClient.skyAwakened()) return CrimsonMotion.eclipse(crimson.age(partial));
        if (mirror != null && mirror.level == level && CourtClient.skyAwakened()) return MirrorMotion.silver(mirror.age(partial));
        return sole != null && sole.level == level && CourtClient.skyAwakened() ? SoleMotion.eclipse(sole.age(partial)) : 0;
    }

    public static float crimsonLight(ClientLevel level, float partial) {
        return crimson != null && crimson.level == level && CourtClient.skyAwakened() ? CrimsonMotion.light(crimson.age(partial)) : 0;
    }

    static float calm(ClientLevel level, float partial) {
        return crimson != null && crimson.level == level ? CrimsonMotion.eclipse(crimson.age(partial)) : 0;
    }

    static float blessing(ClientLevel level, float partial) {
        return gaze != null && gaze.level == level && gaze.pattern() == SolarPattern.BLESSING
                ? ZenithMotion.blessing(level.getGameTime() - gaze.start + (double)partial) : 0;
    }

    private static ZenithMotion.Eye sample(ClientLevel level, double time, double sinceJoin, float partial) {
        if (!active()) return ZenithMotion.eye(time, sinceJoin, -1, 0, 0, 0);
        double u = 0, v = 0;
        if (gaze.eye != null) {
            var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 offset = gaze.oldEye.lerp(gaze.eye, partial).subtract(camera.getPosition());
            // Inverse of the vanilla Y(-90), X(day angle) rotations. A moving subject sees tracking lag.
            double angle = level.getTimeOfDay(partial) * (2 * Math.PI);
            u = offset.z;
            v = -offset.x * Math.cos(angle) - offset.y * Math.sin(angle);
        }
        return ZenithMotion.eye(time, sinceJoin, time - gaze.start, Mth.lerp(partial, gaze.oldLock, gaze.lock), u, v);
    }

    // Vanilla rotates both discs and stars with one shared matrix. Rebuild only the four moon
    // vertices, so the star field stays put. Keep the same UV winding and angular size at handoff.
    private static MeshData lunarQuad(Matrix4f view, int phase, MoonMotion.Disc disc) {
        Matrix4f pose = new Matrix4f(view).rotateY(-Mth.HALF_PI).rotateX(disc.angle());
        var quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        float r = disc.halfWidth() * .32F;
        float u = (phase % 4) * .25F, v = (phase / 4) * .5F;
        quad.addVertex(pose, -r, -32,  r).setUv(u+.25F, v+.5F);
        quad.addVertex(pose,  r, -32,  r).setUv(u,      v+.5F);
        quad.addVertex(pose,  r, -32, -r).setUv(u,      v);
        quad.addVertex(pose, -r, -32, -r).setUv(u+.25F, v);
        return quad.buildOrThrow();
    }

    private static MeshData soleMesh(Matrix4f view, SoleMotion.Frame frame) {
        Matrix4f pose = new Matrix4f(view).rotateY(-Mth.HALF_PI).rotateX(frame.angle());
        var mesh = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        SoleMotion.mesh(frame, (x, y, z, u, v) ->
                mesh.addVertex(pose, (float)x, (float)y, (float)z).setUv((float)u, (float)v));
        return mesh.buildOrThrow();
    }

    /** Only the moon draw supplies the original view matrix. Both discs retain vanilla rain opacity. */
    public static void draw(MeshData mesh, Operation<Void> original, Matrix4f moonView, float partial) {
        if (lateSky()) {
            // Some packs never submit vanilla sky geometry. Rebuild both discs from the clock later.
            mesh.close();
        } else if (shader == null || !CourtClient.skyAwakened() || CourtClient.sinceSkyJoin(partial) <= 0) {
            original.call(mesh);
        } else {
            drawDisc(mesh, data -> original.call(data), moonView, partial);
        }
    }

    static void drawAfterComposite(Matrix4f view, float partial, MeshData sun) {
        RenderSystem.setShaderTexture(0, SUN);
        drawDisc(sun, BufferUploader::drawWithShader, null, partial);
        RenderSystem.setShaderTexture(0, MOON);
        drawDisc(null, BufferUploader::drawWithShader, view, partial);
    }

    private static void drawDisc(MeshData mesh, Consumer<MeshData> draw, Matrix4f moonView, float partial) {
        var level = Minecraft.getInstance().level;
        double join = CourtClient.sinceSkyJoin(partial);
        double time = level.getGameTime() + (double)partial;
        int previousOverlay = RenderSystem.getShaderTexture(1);
        if (moonView != null) {
            int phase = level.getMoonPhase();
            double age = sole == null || sole.level != level ? -1 : sole.age(partial);
            shader.safeGetUniform("Mirror").set(0F,0F,0F,0F);
            shader.safeGetUniform("Sole").set(0F,0F,0F,0F);
            shader.safeGetUniform("Crimson").set(0F,0F,0F,0F);
            if (crimson != null && crimson.level == level) {
                double t = crimson.age(partial);
                var frame = CrimsonMotion.sample(time,t,level.getTimeOfDay(partial)*Math.TAU);
                var disc = frame.disc();
                shader.safeGetUniform("Disc").set((float)phase,disc.orbit(),0F,disc.halfWidth()/100F);
                shader.safeGetUniform("Crimson").set((float)t,frame.veil(),frame.radius(),frame.offset());
                if (mesh != null) mesh.close();
                mesh = lunarQuad(moonView,phase,disc);
            } else if (mirror != null && mirror.level == level) {
                var disc = mirror.disc(partial);
                var glass = mirror.glass(partial);
                int portrait = mirror.portrait.texture();
                shader.safeGetUniform("Disc").set((float)phase, disc.orbit(), disc.detail(), 0F);
                shader.safeGetUniform("Mirror").set(glass.silver(), glass.strain(), glass.ripple(),
                        portrait < 0 ? 0F : glass.portrait());
                if (mesh != null) mesh.close();
                mesh = lunarQuad(moonView, phase, disc);
                if (portrait >= 0) RenderSystem.setShaderTexture(1, portrait);
            } else if (age >= 0 && age < SoleMoon.DURATION) {
                var frame = SoleMotion.sample(time, age, level.getTimeOfDay(partial) * Math.TAU, phase);
                shader.safeGetUniform("Sole").set((float)age, frame.growth(), frame.pulse(), 1F);
                shader.safeGetUniform("Disc").set((float)phase, frame.orbit(), frame.detail(), 0F);
                if (mesh != null) mesh.close();
                mesh = soleMesh(moonView, frame);
            } else if (fall != null && fall.level == level && fall.age(partial) >= 0 && fall.age(partial) < LunarFall.DURATION) {
                var disc = MoonMotion.sample(time, fall.age(partial), level.getTimeOfDay(partial) * Math.TAU);
                shader.safeGetUniform("Disc").set((float)phase, disc.orbit(), disc.detail(), disc.surge());
                if (mesh != null) mesh.close();
                mesh = lunarQuad(moonView, phase, disc);
            } else {
                float orbit = ZenithMotion.orbit(time, join);
                shader.safeGetUniform("Disc").set((float)phase, orbit, 0F, 0F);
                if (mesh == null) mesh = lunarQuad(moonView, phase, new MoonMotion.Disc(
                        level.getTimeOfDay(partial) * Mth.TWO_PI, 20, orbit, 0, 0));
            }
        } else {
            var eye = sample(level, time, join, partial);
            var suns = active() ? ZenithMotion.suns(gaze.pattern(), time - gaze.start)
                    : ZenithMotion.suns(SolarPattern.GAZE, -1);
            shader.safeGetUniform("Disc").set(-1F, eye.spin(), eye.change(), eye.open());
            shader.safeGetUniform("Gaze").set(eye.x(), eye.y(), eye.focus(), eye.pulse());
            shader.safeGetUniform("Suns").set(suns.width(), suns.split(), suns.third(), suns.gift());
            shader.safeGetUniform("Flare").set(suns.left(), suns.right(), suns.middle(), suns.orbit());
        }
        var previous = RenderSystem.getShader();
        try {
            RenderSystem.setShader(() -> shader);
            // Glowing pixels add light with zero coverage. The opaque pupil must also darken the sky.
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            draw.accept(mesh);
        } finally {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.setShader(() -> previous);
            RenderSystem.setShaderTexture(1, previousOverlay);
        }
    }
}
