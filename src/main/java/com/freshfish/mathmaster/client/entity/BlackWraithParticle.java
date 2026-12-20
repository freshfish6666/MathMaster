package com.freshfish.mathmaster.client.entity;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;

public final class BlackWraithParticle extends TextureSheetParticle {
    private final boolean seam;
    private final float baseSize;

    public BlackWraithParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                               SpriteSet sprites, boolean seam) {
        super(level, x, y, z);
        this.seam = seam;
        pickSprite(sprites);
        hasPhysics = false;
        friction = .91F;
        lifetime = seam ? 14 : 19 + random.nextInt(13);
        baseSize = seam ? .91F : .23F + random.nextFloat() * .24F;
        quadSize = baseSize;
        xd = dx;
        yd = dy;
        zd = dz;
        roll = oRoll = seam ? 0 : (random.nextFloat() - .5F) * Mth.TWO_PI;
        setAlpha(0);
    }

    @Override
    public void tick() {
        super.tick();
        float progress = age / (float) lifetime;
        float in = Math.min(1, age / (seam ? 2F : 3F));
        setAlpha(in * (seam ? .96F * Math.min(1, (1 - progress) * 4) : .84F * (1 - progress) * (1 - progress)));
        quadSize = baseSize * (seam ? .79F + progress * .28F : .70F + progress * .91F);
        oRoll = roll;
        if (!seam) roll += .021F;
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }
}
