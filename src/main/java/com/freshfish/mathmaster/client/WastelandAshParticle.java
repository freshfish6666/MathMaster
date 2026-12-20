package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalWastelandWeather;
import com.freshfish.mathmaster.init.ModValleyWorldgen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class WastelandAshParticle extends TextureSheetParticle {
    private final BlockPos.MutableBlockPos column = new BlockPos.MutableBlockPos();

    private WastelandAshParticle(ClientLevel level, double x, double y, double z,
                                 double windX, double fallSpeed, double windZ, SpriteSet sprites) {
        super(level, x, y, z);
        boolean groundDust = fallSpeed > 0.0;
        setParticleSpeed(windX, fallSpeed, windZ);
        gravity = groundDust ? 0 : 0.026F;
        friction = 0.985F;
        lifetime = groundDust ? 16 + random.nextInt(10) : 22 + random.nextInt(16);
        quadSize = (groundDust ? 0.047F : 0.018F) + 0.038F * random.nextFloat();
        float gray = 0.44F + 0.24F * random.nextFloat();
        setColor(gray, gray * 0.93F, gray * 0.84F);
        setSize(0.05F, 0.05F);
        setAlpha(0.1F);
        column.set(x, y, z);
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (onGround) {
            remove();
            return;
        }
        int blockX = Mth.floor(x), blockY = Mth.floor(y), blockZ = Mth.floor(z);
        if (blockX != column.getX() || blockY != column.getY() || blockZ != column.getZ()) {
            column.set(blockX, blockY, blockZ);
            if (!DigitalWastelandWeather.isExposed(level, column)) {
                remove();
                return;
            }
        }
        setAlpha(0.76F * Mth.clamp(Math.min(age / 4.0F, (lifetime - age) / 8.0F), 0.0F, 1.0F));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @SubscribeEvent
    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModValleyWorldgen.WASTELAND_ASH.get(), sprites ->
                (type, level, x, y, z, dx, dy, dz) -> new WastelandAshParticle(level, x, y, z, dx, dy, dz, sprites));
    }
}
