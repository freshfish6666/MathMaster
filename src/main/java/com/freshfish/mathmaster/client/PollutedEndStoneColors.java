package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;

/** Atlas animation colors the complete vanilla cube; no per-face tint or chunk rebuilds. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class PollutedEndStoneColors {
    private PollutedEndStoneColors() {}
    @SubscribeEvent public static void sources(RegisterSpriteSourceTypesEvent event) {
        event.register(PollutedEndStoneSpriteSource.TYPE_ID, PollutedEndStoneSpriteSource.TYPE);
    }
}
