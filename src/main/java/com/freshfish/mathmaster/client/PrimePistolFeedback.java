package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.network.PrimePistolFeedbackPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Accepted-action feedback plus a tiny, state-free physical key-press anticipation. */
public final class PrimePistolFeedback {
    private static final PrimePistolMotion motion = new PrimePistolMotion();
    private static LocalPlayer owner;
    private static ClientLevel world;
    private static ItemStack gun = ItemStack.EMPTY;
    private static int slot = -1;
    private PrimePistolFeedback() {}
    public static void press() {
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||mc.screen!=null)return;
        bind();motion.press(owner.tickCount);
    }
    private static void bind() {
        var mc=Minecraft.getInstance();
        if(!active(mc.player.getMainHandItem()))clear();
        owner=mc.player;world=mc.level;gun=owner.getMainHandItem();slot=owner.getInventory().selected;
    }

    public static void registerProperty() {
        ItemProperties.register(ModItems.PRIME_PISTOL.get(),
                ResourceLocation.fromNamespaceAndPath("mathmaster", "count_flash"),
                (stack, level, entity, seed) -> entity == owner && active(stack)
                        && motion.sample(owner.tickCount).flash() ? 1 : 0);
        ItemProperties.register(ModItems.PRIME_PISTOL.get(),ResourceLocation.fromNamespaceAndPath("mathmaster","fire_flash"),
                (stack,level,entity,seed)->entity==owner&&active(stack)&&motion.muzzle(owner.tickCount)?1:0);
    }
    public static void accept(PrimePistolFeedbackPayload payload) {
        var mc = Minecraft.getInstance();
        if (payload.action() == PrimePistolFeedbackPayload.RESET) { clear(); return; }
        if (payload.action() != PrimePistolFeedbackPayload.COUNT && payload.action() != PrimePistolFeedbackPayload.FIRE
                || mc.player == null || mc.level == null || !mc.player.isAlive() || mc.player.isSpectator()
                || mc.screen != null || payload.slot() != mc.player.getInventory().selected
                || !mc.player.getMainHandItem().is(ModItems.PRIME_PISTOL.get())) return;
        bind();
        if (payload.action() == PrimePistolFeedbackPayload.COUNT) motion.count(owner.tickCount);
        else {
            motion.fire(owner.tickCount);
            var from=owner.getEyePosition();var to=from.add(owner.getLookAngle().scale(.7)).add(0,-.12,0);
            var hit=world.clip(new net.minecraft.world.level.ClipContext(from,to,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,owner));
            var at=hit.getLocation().lerp(from,.08);
            for(int i=0;i<3;i++) {
                var particle=mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,at.x,at.y,at.z,0,.008,0);
                if(particle!=null)particle.setLifetime(3+i);
            }
        }
    }
    public static void tick(ClientTickEvent.Post event) {
        if (!active(gun)) clear();
    }
    public static void transform(PoseStack pose, ItemStack stack, float partialTick) {
        if (!active(stack)) return;
        var frame = motion.sample(owner.tickCount + partialTick);
        pose.translate(0, frame.rise(), frame.recoil());
        pose.mulPose(Axis.XP.rotationDegrees(frame.pitch()));
    }
    private static boolean active(ItemStack stack) {
        var mc = Minecraft.getInstance();
        return owner != null && mc.player == owner && mc.level == world && owner.isAlive() && !owner.isSpectator()
                && mc.screen == null && slot == owner.getInventory().selected && !gun.isEmpty()
                && stack == gun && owner.getMainHandItem() == gun;
    }
    public static void camera(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        var mc=Minecraft.getInstance();
        if(!active(gun)||!mc.options.getCameraType().isFirstPerson()||mc.getCameraEntity()!=owner
                ||!com.freshfish.mathmaster.config.PistolClientConfig.CAMERA_KICK.get())return;
        event.setPitch(event.getPitch()-motion.camera(owner.tickCount+event.getPartialTick()));
    }
    private static void clear() {
        owner = null; world = null; gun = ItemStack.EMPTY; slot = -1; motion.clear();
    }
}
