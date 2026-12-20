package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.event.PhotoAbility;
import com.freshfish.mathmaster.event.PhotoMotion;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.network.PhotoActionPayload;
import com.freshfish.mathmaster.network.PhotoActionPayload.Action;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Predict only the local player's travel. Other players use vanilla movement and a synced render pose. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class PhotoMotionClient {
    public static final KeyMapping DASH_KEY = new KeyMapping("key.mathmaster.photo_dash",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, AxiomSkillKeyHandler.CATEGORY);
    private record Seen(int pose, int start) {}
    private static final Map<Player, Seen> REMOTE = new WeakHashMap<>();
    private static LocalPlayer owner;
    private static ClientLevel world;
    private static boolean pending, pressed, spent, rising;
    private static int readyAt, jumpTick = -1, poseStart, remaining;
    private static Vec3 direction;
    private static double fallSpeed;

    private PhotoMotionClient() {}

    private static boolean usable(Player player) {
        return PhotoAbility.mobile(player) && !CourtCinematic.active() && !CityHuskCinematic.active() && !FourSoulView.controlled()
                && !MirrorInfluence.locked() && !GeodesicClientController.active(player)
                && PhotoAbility.equipped(player);
    }

    public static boolean dashing() {
        return remaining > 0;
    }

    public static boolean suppressJump() {
        return pending || dashing();
    }

    private static void stop() {
        pending = rising = false;
        jumpTick = -1;
        remaining = 0;
        direction = null;
    }

    private static void finishDash() {
        if (direction == null) return;
        PacketDistributor.sendToServer(new PhotoActionPayload(Action.END_DASH, 0));
        if (dashing() && !owner.onGround() && PhotoAbility.mobile(owner)
                && !GeodesicClientController.active(owner) && !FourSoulView.controlled()
                && !CourtCinematic.active() && !CityHuskCinematic.active() && !MirrorInfluence.locked()) {
            owner.setDeltaMovement(0, fallSpeed, 0);
        }
        stop();
    }

    @SubscribeEvent
    public static void input(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (owner != mc.player || world != mc.level) {
            stop();
            owner = mc.player;
            world = mc.level;
            spent = pressed = false;
            readyAt = 0;
            REMOTE.clear();
        }
        pending = false;
        boolean click = false;
        while (DASH_KEY.consumeClick()) click = true;
        boolean request = click && !pressed;
        pressed = DASH_KEY.isDown();
        if (owner == null || mc.isPaused()) return;
        if (remaining == 0) {
            // Send after the last position packet, even if a wall stopped all movement on step one.
            finishDash();
            if (owner.onGround()) spent = false;
        }
        if (!(request || rising || jumpTick >= 0 || dashing())) return;
        if (!usable(owner)) {
            finishDash();
            stop();
            return;
        }
        if (!request || mc.screen != null || !mc.isWindowActive()) return;
        // Pre precedes the player tick in which the requested travel will start.
        int cooldown = Math.max(readyAt - (owner.tickCount + 1), PhotoAbility.cooldown(owner));
        if (cooldown > 0) {
            owner.displayClientMessage(Component.translatable("message.mathmaster.old_group_photo.cooldown",
                    String.format(Locale.ROOT, "%.1f", Math.ceil(cooldown / 2.0) / 10)), true);
        } else if (spent && !owner.onGround()) {
            owner.displayClientMessage(Component.translatable("message.mathmaster.old_group_photo.air"), true);
        } else {
            pending = true;
        }
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        if (event.getEntity() == owner && suppressJump()) event.getInput().jumping = false;
    }

    @SubscribeEvent
    public static void jump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != owner || !player.onGround()
                || suppressJump() || !Minecraft.getInstance().options.keyJump.isDown() || !usable(player)
                || !PhotoMotion.supported(player)) return;
        jumpTick = 0;
        rising = spent = false;
    }

    /** Only the dash replaces travel. A held jump still uses normal gravity, steering and collisions. */
    public static boolean travel(Player player) {
        if (player != owner || !(suppressJump() || rising || jumpTick >= 0)) return false;
        if (!usable(player)) {
            finishDash();
            stop();
            return false;
        }
        if (pending) {
            stop();
            float yaw = player.getYRot();
            direction = PhotoMotion.direction(yaw);
            remaining = PhotoMotion.DASH_TICKS;
            poseStart = player.tickCount;
            readyAt = poseStart + PhotoMotion.COOLDOWN;
            spent = true;
            fallSpeed = Math.min(0, player.getDeltaMovement().y);
            PacketDistributor.sendToServer(new PhotoActionPayload(Action.DASH, yaw));
        }
        if (dashing()) {
            Vec3 step = PhotoMotion.sweep(player, direction);
            PhotoMotion.dashStep(player, step);
            if (step.distanceToSqr(direction) > 1.e-10 || player.horizontalCollision) direction = Vec3.ZERO;
            if (--remaining == 0 && !player.onGround()) player.setDeltaMovement(0, fallSpeed, 0);
            return true;
        }
        Vec3 velocity = player.getDeltaMovement();
        if (velocity.y <= 0 || (jumpTick != 0 && (player.verticalCollision || player.onGround()))) {
            stop();
            return false;
        }
        if (jumpTick >= 0) {
            var mc = Minecraft.getInstance();
            if (!mc.options.keyJump.isDown() || mc.screen != null || !mc.isWindowActive()) {
                jumpTick = -1;
                return false;
            }
            if (jumpTick == 2) {
                rising = true;
                poseStart = player.tickCount;
                PacketDistributor.sendToServer(new PhotoActionPayload(Action.LIFT, 0));
            }
            if (rising) player.setDeltaMovement(velocity.x, PhotoMotion.lift(jumpTick, velocity.y), velocity.z);
            if (++jumpTick >= 8) jumpTick = -1;
        }
        return false;
    }

    public static void reject(boolean dash) {
        if (dash) {
            if (owner != null && direction != null && !owner.onGround()) owner.setDeltaMovement(0, fallSpeed, 0);
            readyAt = 0;
            spent = false;
            stop();
        } else if (rising) {
            stop();
        }
    }

    public static int visual(Player player) {
        if (player == owner) {
            // Keep the sixth dash frame until the next tick, even though its movement already ran.
            if (direction != null) return PhotoAbility.DASH;
            return rising ? PhotoAbility.RISING : PhotoAbility.NORMAL;
        }
        int pose = player.hasData(ModAttachments.PHOTO_POSE) ? player.getData(ModAttachments.PHOTO_POSE) : 0;
        if (pose == 0) {
            REMOTE.remove(player);
        } else {
            Seen seen = REMOTE.get(player);
            if (seen == null || seen.pose != pose) REMOTE.put(player, new Seen(pose, player.tickCount));
        }
        return pose;
    }

    public static int age(Player player) {
        if (player == owner) return player.tickCount - poseStart;
        Seen seen = REMOTE.get(player);
        return seen == null ? 0 : player.tickCount - seen.start;
    }
}
