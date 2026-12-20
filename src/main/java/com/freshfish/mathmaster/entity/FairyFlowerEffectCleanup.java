package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class FairyFlowerEffectCleanup {
    private static final Map<MinecraftServer, List<Entity>> PENDING = new IdentityHashMap<>();

    private FairyFlowerEffectCleanup() {}

    static void discardAfterTick(ServerLevel level, Entity entity) {
        // Stop-tracking callbacks run while the chunk manager is iterating a live entity section.
        if (!entity.isRemoved()) PENDING.computeIfAbsent(level.getServer(), ignored -> new ArrayList<>()).add(entity);
    }

    @SubscribeEvent
    public static void afterServerTick(ServerTickEvent.Post event) {
        var entities = PENDING.remove(event.getServer());
        if (entities != null) entities.forEach(Entity::discard);
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        PENDING.remove(event.getServer());
    }
}
