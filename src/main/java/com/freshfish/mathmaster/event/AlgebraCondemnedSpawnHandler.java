package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = "mathmaster")
public final class AlgebraCondemnedSpawnHandler {
    private AlgebraCondemnedSpawnHandler() {}

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        // Only arm here; world interactions wait until the first server tick to avoid chunk deadlocks.
        if (!event.getLevel().isClientSide && !event.loadedFromDisk()
                && event.getEntity() instanceof AlgebraCondemnedEntity boss) boss.prepareFreshSpawn();
    }
}
