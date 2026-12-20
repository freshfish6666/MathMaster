package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.ValleyMusicBoxes;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.item.ValleyMusicBoxItem;
import com.freshfish.mathmaster.network.ValleyMusicPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import org.joml.Matrix4f;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class ValleyMusicRenderer implements ICurioRenderer {
    private static final Map<Integer, Song> SONGS = new HashMap<>();
    private static ClientLevel level;
    private static boolean collecting;

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ValleyMusicPayload.setClientHandler(ValleyMusicRenderer::accept);
            CuriosRendererRegistry.register(ModItems.EVEN_MUSIC_BOX.get(), ValleyMusicRenderer::new);
            CuriosRendererRegistry.register(ModItems.TRIANGULAR_MUSIC_BOX.get(), ValleyMusicRenderer::new);
            CuriosRendererRegistry.register(ModItems.FIBONACCI_MUSIC_BOX.get(), ValleyMusicRenderer::new);
        });
    }

    private static final class Song {
        ValleyMusicPayload state;
        int lastNote = -1;
        Matrix4f torso;

        Song(ValleyMusicPayload state) { this.state = state; }

        double beatAge(double age) {
            int second = (int) (age / 20);
            return ValleyMusicBoxes.pulse(state.voice(), second) ? age - second * 20 : 20;
        }

        void sound(Player player, int age) {
            int second = age / 20;
            if (second <= lastNote || age % 20 > 2 || !ValleyMusicBoxes.pulse(state.voice(), second)) return;
            lastNote = second;
            var note = switch (state.voice()) {
                case 1 -> ModSounds.FAIRY_MUSIC_BOX_TRIANGULAR.get();
                case 2 -> ModSounds.FAIRY_MUSIC_BOX_FIBONACCI.get();
                default -> ModSounds.FAIRY_MUSIC_BOX_EVEN.get();
            };
            level.playLocalSound(player.getX(), player.getY() + .8, player.getZ(), note, SoundSource.PLAYERS,
                    player == Minecraft.getInstance().player ? .22F : .12F, 1.15F, false);
        }
    }

    private static void syncLevel(ClientLevel next) {
        if (level == next) return;
        SONGS.clear();
        collecting = false;
        level = next;
    }

    private static void accept(ValleyMusicPayload payload) {
        syncLevel(Minecraft.getInstance().level);
        if (level == null) return;
        int id = payload.musician();
        if (payload.voice() < 0 || payload.voice() > 2) {
            SONGS.remove(id);
            return;
        }
        Song song = SONGS.get(id);
        if (song == null || song.state.voice() != payload.voice() || song.state.startTick() != payload.startTick()) {
            SONGS.put(id, new Song(payload));
        } else {
            song.state = payload;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        syncLevel(Minecraft.getInstance().level);
        if (level == null || SONGS.isEmpty()) return;
        long now = level.getGameTime();
        SONGS.values().removeIf(song -> {
            long age = now - song.state.startTick();
            if (age > ValleyMusicBoxes.DURATION) return true;
            if (age >= 0 && level.getEntity(song.state.musician()) instanceof Player player && player.isAlive()) {
                song.sound(player, (int) age);
            }
            return false;
        });
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel() == level && event.getEntity() instanceof Player player) SONGS.remove(player.getId());
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { syncLevel(null); }

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext slot,
            PoseStack poses, RenderLayerParent<T, M> parent, MultiBufferSource buffers, int light,
            float walk, float stride, float partial, float ticks, float yaw, float pitch) {
        if (!(parent.getModel() instanceof HumanoidModel<?> model) || !(stack.getItem() instanceof ValleyMusicBoxItem box)
                || !(slot.entity() instanceof Player player) || player.isInvisible() || !slot.identifier().equals("body")) return;
        var song = !slot.cosmetic() && player.level() == level ? SONGS.get(player.getId()) : null;
        float age = song == null ? -1 : (level.getGameTime() - song.state.startTick()) + partial;
        boolean playing = song != null && song.state.voice() == box.voice() && age >= 0 && age < ValleyMusicBoxes.DURATION;
        poses.pushPose();
        model.body.translateAndRotate(poses);
        // The world pass gives the exact bent/swimming torso in camera-relative coordinates.
        // The inventory preview and mirror passes must not become origins for world-space digits.
        if (playing && collecting) song.torso = new Matrix4f(poses.last().pose());
        poses.translate(.23, .82, .235);
        poses.mulPose(Axis.ZP.rotationDegrees(180));
        poses.mulPose(Axis.YP.rotationDegrees(-32));
        poses.scale(.25F, .25F, .25F);
        float impulse = playing ? 1 - Mth.clamp((float) song.beatAge(age) / 9, 0, 1) : 0;
        MusicBoxModel.draw(poses, buffers, light, OverlayTexture.NO_OVERLAY, box.voice(), playing, age, impulse);
        poses.popPose();
    }

    @SubscribeEvent
    public static void ribbons(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            collecting = true;
            for (Song song : SONGS.values()) song.torso = null;
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        collecting = false;
        var mc = Minecraft.getInstance();
        if (level == null || level != mc.level || SONGS.isEmpty()) return;
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Song song : SONGS.values()) {
            var state = song.state;
            if (!(level.getEntity(state.musician()) instanceof Player player)
                    || !player.isAlive() || player.isInvisible() || player.distanceToSqr(eye) > 32 * 32) continue;
            double age = level.getGameTime() - state.startTick() + (double) partial;
            if (age < 0 || age >= ValleyMusicBoxes.DURATION) continue;
            double pulse = song.beatAge(age);
            Vec3 start;
            if (song.torso != null) {
                start = MusicSequences.joint(song.torso, .23F, .65F, .235F);
            } else if (state.voice() == 0 && player == camera.getEntity() && !camera.isDetached()) {
                // The local player has no body render in first person. Keep healing links but no near-eye spiral.
                float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
                start = player.getPosition(partial).subtract(eye)
                        .add(new Vec3(.22, .8, -.22).scale(player.getScale()).yRot(-yaw * Mth.DEG_TO_RAD));
            } else continue;
            switch (state.voice()) {
                case 0 -> {
                    heal(buffers, state.first(), eye, start, partial, age, pulse);
                    heal(buffers, state.second(), eye, start, partial, age, pulse);
                    heal(buffers, state.third(), eye, start, partial, age, pulse);
                }
                case 1 -> MusicSequences.triangle(buffers, song.torso, start, age, pulse);
                case 2 -> MusicSequences.spiral(buffers, song.torso, age, pulse);
            }
        }
        buffers.endLastBatch();
    }

    private static void heal(MultiBufferSource buffers, int id, Vec3 eye, Vec3 start,
                             float partial, double age, double beatAge) {
        if (id < 0 || !(level.getEntity(id) instanceof LivingEntity ally) || !ally.isAlive() || ally.isInvisible()) return;
        Vec3 end = ally.getPosition(partial).subtract(eye).add(0, ally.getBbHeight() * .62, 0);
        if (start.distanceToSqr(end) <= 13 * 13) MusicSequences.link(buffers, start, end, 0, 0xA8F698, age, beatAge);
    }
}
