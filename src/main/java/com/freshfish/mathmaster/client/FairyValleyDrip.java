package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.block.FairyValleyPlants;
import com.freshfish.mathmaster.init.ModValleyWorldgen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FairyValleyDrip extends TextureSheetParticle {
    private FairyValleyDrip(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        gravity = 0.13F;
        friction = 0.96F;
        xd = 0;
        yd = -0.025;
        zd = 0;
        lifetime = 24 + random.nextInt(12);
        quadSize = 0.07F + 0.045F * random.nextFloat();
        setSize(0.035F, 0.07F);
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (onGround) remove();
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_OPAQUE; }

    @SubscribeEvent
    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModValleyWorldgen.BLOOD_DRIP.get(), sprites ->
                (type, level, x, y, z, dx, dy, dz) -> new FairyValleyDrip(level, x, y, z, sprites));
    }

    static void scatter(ClientLevel level, BlockPos center) {
        var rng = level.random;
        var pos = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 22; attempt++) {
            pos.setWithOffset(center, rng.nextInt(23) - 11, rng.nextInt(10), rng.nextInt(23) - 11);
            if (!FairyValleyModels.unveiled(level, pos)) continue;
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof FairyValleyPlants.Crown) || state.getValue(FairyValleyPlants.FAIRY_ONLY)
                    || !level.getBlockState(pos.below()).isAir()) continue;
            level.addParticle(ModValleyWorldgen.BLOOD_DRIP.get(),
                    pos.getX() + 0.15 + rng.nextDouble() * 0.7, pos.getY() - 0.04,
                    pos.getZ() + 0.15 + rng.nextDouble() * 0.7, 0, 0, 0);
            return;
        }
    }
}
