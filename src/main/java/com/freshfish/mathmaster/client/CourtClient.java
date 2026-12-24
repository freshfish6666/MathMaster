package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.CourtPuzzle;
import com.freshfish.mathmaster.dimension.CourtRewards;
import com.freshfish.mathmaster.dimension.CourtShow;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.network.CourtShowPayload;
import com.freshfish.mathmaster.network.CourtStatePayload;
import com.freshfish.mathmaster.network.CourtWatchPayload;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class CourtClient {
    private static ClientLevel level;
    private static CourtStatePayload state = CourtStatePayload.outside(false);
    private static long searchStart;
    private static boolean hintShown;
    private static long start = -1;
    private static double side;
    private static boolean announced;
    private static boolean resonance;
    private static CourtShowPayload lastScore;
    private static SimpleSoundInstance score;

    private CourtClient() {}

    public static boolean skyAwakened() {
        return state.sky() && level != null && Minecraft.getInstance().level == level;
    }

    public static void acceptWatch(CourtWatchPayload update) {
        if (!update.watching()) {
            CourtCinematic.end(update);
            return;
        }
        var court = state.court().orElse(null);
        if (court == null || !court.origin().equals(update.origin()) || start != update.startTick()
                || level != Minecraft.getInstance().level || !CourtCinematic.begin(level, court, update)) {
            CourtCinematic.decline(update);
        }
    }

    public static void acceptShow(CourtShowPayload show) {
        var mc = Minecraft.getInstance();
        if (level == null || level != mc.level || state.solved() != CourtPuzzle.ALL || state.court().isEmpty()
                || !state.court().get().origin().equals(show.origin()) || show.startTick() < 0
                || show.startTick() == start) return;
        stopShow();
        start = show.startTick();
        var court = state.court().get();
        var center = CourtPuzzle.center(court);
        Vec3 normal = Vec3.atCenterOf(court.at(70, 45, 83)).subtract(center);
        // Keep the release on the same side if the viewer walks through the mirror.
        var eye = mc.player == null ? mc.gameRenderer.getMainCamera().getPosition() : mc.player.getEyePosition();
        side = normal.dot(eye.subtract(center)) >= 0 ? 1 : -1;
        long age = level.getGameTime() - start;
        announced = age >= CourtShow.SKY;
        // Capture the sky on entry. Its dimension-wide handoff must not change a running show.
        resonance = state.sky();
        if (age >= -8 && age <= 8 && !show.equals(lastScore)) {
            lastScore = show;
            score = DigitalMusicController.createAmbientVoice(ModSounds.COURT_AWAKENING.get());
            mc.getSoundManager().play(score);
        }
    }

    public static float veil(float partial) {
        if (start < 0 || resonance || level != Minecraft.getInstance().level) return 0;
        return (float) CourtShow.veil(level.getGameTime() - start + (double) partial);
    }

    static double sinceSkyJoin(float partial) {
        if (start < 0 || resonance || level != Minecraft.getInstance().level) return Double.POSITIVE_INFINITY;
        return Math.max(0, level.getGameTime() - start + (double) partial - (CourtShow.SKY + 20));
    }

    static float musicGain() {
        if (score == null) return 1;
        double age = level.getGameTime() - start;
        return (float)(1 - .91 * CourtShow.ease(0, 14, age) * (1 - CourtShow.ease(374, CourtShow.DURATION, age)));
    }

    private static void stopShow() {
        CourtCinematic.leave();
        if (score != null) Minecraft.getInstance().getSoundManager().stop(score);
        score = null;
        start = -1;
    }

    public static void accept(CourtStatePayload next) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !DigitalDimension.LEVEL.equals(mc.level.dimension())) return;
        boolean same = level == mc.level && next.court().equals(state.court());
        level = mc.level;
        var old = state;
        state = next;
        if (!same) {
            stopShow();
            CourtRenderer.releaseBuffers();
        }
        if (next.court().isEmpty()) return;
        if (!same || next.station() != old.station() || next.solved() != old.solved()) {
            searchStart = level.getGameTime();
            hintShown = false;
        }
        if (next.rewards() == CourtRewards.ALL && same && old.rewards() != CourtRewards.ALL) {
            hint("treasure");
        } else if (same && next.solved() != old.solved()) {
            if (next.solved() == CourtPuzzle.ALL) hint("awakening");
            else hint("found", Integer.bitCount(next.solved()), CourtPuzzle.ROUNDS);
        } else if (next.solved() != CourtPuzzle.ALL) {
            if (!same) hint("arrival", Integer.bitCount(next.solved()), CourtPuzzle.ROUNDS);
            else if (next.ticks() > 0) hint("focus", next.ticks() * 100 / CourtPuzzle.HOLD_TICKS);
        }
    }

    private static void hint(String name, Object... args) {
        Minecraft.getInstance().gui.setOverlayMessage(Component.translatable("message.mathmaster.court." + name, args), false);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (level == null) return;
        var mc = Minecraft.getInstance();
        if (level != mc.level) {
            clear();
            return;
        }
        if (start >= 0) {
            CourtCinematic.tick();
            long age = level.getGameTime() - start;
            if (age >= CourtShow.DURATION || mc.player == null || !mc.player.isAlive()) stopShow();
            else if (!announced && age >= CourtShow.SKY) {
                announced = true;
                hint("complete");
            }
        }
        if (state.court().isEmpty() || mc.player == null || mc.player.isSpectator() || hintShown
                || state.ticks() > 0 || state.solved() == CourtPuzzle.ALL || state.station() < 0) return;
        var active = CourtPuzzle.station(state.station());
        if (active != null && CourtPuzzle.hintVisible(state.solved(), level.getGameTime() - searchStart)) {
            String key = "message.mathmaster.court.site." + active.name().toLowerCase(Locale.ROOT);
            hint("align", Component.translatable(key));
            hintShown = true;
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        var stage = event.getStage();
        boolean late = stage == RenderLevelStageEvent.Stage.AFTER_LEVEL;
        if ((!late && stage != RenderLevelStageEvent.Stage.AFTER_ENTITIES) || level == null
                || level != Minecraft.getInstance().level || state.court().isEmpty()
                || late != ShaderCompat.active() || ShaderCompat.shadowPass()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + (double) partial;
        CourtRenderer.draw(event, level, state, time, time - searchStart,
                start < 0 ? -1 : Math.max(0, time - start), CourtCinematic.active() ? 1 : side, partial, resonance);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    private static void clear() {
        stopShow();
        CourtRenderer.releaseBuffers();
        lastScore = null;
        state = CourtStatePayload.outside(false);
        level = null;
    }
}
