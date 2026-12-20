package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.dimension.MirrorClock;
import com.freshfish.mathmaster.network.MirrorPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

/** One sky per dimension, one reflection per viewer. A heartbeat does not reset the glass. */
final class MirrorScene {
    final ClientLevel level;
    final long start;
    final MirrorPortrait portrait = new MirrorPortrait();
    private long since, lastBreak = -1;
    private boolean released, warned, locked, capturedLock;

    MirrorScene(ClientLevel level, MirrorPayload payload) {
        this.level = level;
        start = payload.startTick();
        since = payload.since();
        if (since >= 0) hint("warning");
    }

    void update(long next) {
        if (since == next) return;
        released = since >= 0 && next-since == MirrorClock.RELEASE;
        lastBreak = since >= 0 && next >= 0 ? next : -1;
        since = next;
        if (lastBreak >= 0) hint("release");
        warned = false;
        locked = false;
        capturedLock = false;
    }

    private static void hint(String key) {
        var mc = Minecraft.getInstance();
        var text = Component.translatable("message.mathmaster.mirror." + key);
        if (mc.player != null) mc.player.displayClientMessage(text,
                mc.font.width(text) < mc.getWindow().getGuiScaledWidth()-12);
    }

    double age(float partial) { return level.getGameTime()-start+(double)partial; }

    double personal(float partial) {
        var player = Minecraft.getInstance().player;
        if (player == null || !player.isAlive() || player.isSpectator() || player.isCreative()) return -1;
        int ticks = MirrorClock.age(level.getGameTime(), start, since);
        return ticks < 0 || ticks >= MirrorClock.RELEASE ? -1 : ticks+(double)partial;
    }

    void tick() {
        double age = personal(0);
        boolean frozen = age >= MirrorClock.LOCK;
        if (!warned && !frozen && age >= MirrorClock.LOCK - 100
                && since - start <= MirrorClock.DURATION - MirrorClock.RELEASE) {
            warned = true;
            hint("tight");
        }
        if (frozen && !locked) hint("lock");
        locked = frozen;
    }

    MoonMotion.Disc disc(float partial) {
        return MirrorMotion.disc(level.getGameTime()+(double)partial, age(partial), level.getTimeOfDay(partial)*Math.TAU);
    }

    MirrorMotion.Glass glass(float partial) {
        double elapsed = lastBreak < 0 ? -1 : level.getGameTime()-lastBreak+(double)partial;
        return MirrorMotion.glass(age(partial), personal(partial), elapsed, released);
    }

    void capture(float partial) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive() || age(partial) < 20) return;
        boolean frozen = personal(partial) >= MirrorClock.LOCK;
        // Keep the last rigid pose for one second even though the player has regained control.
        if (portrait.texture() >= 0 && (frozen && capturedLock
                || released && level.getGameTime()-lastBreak < 24)) return;
        var view = mc.gameRenderer.getMainCamera().getLookVector();
        float angle = disc(partial).angle();
        if (!frozen && view.x*Math.sin(angle)-view.y*Math.cos(angle) < -.42) return;
        portrait.capture(mc.player,partial);
        capturedLock = frozen;
    }
}
