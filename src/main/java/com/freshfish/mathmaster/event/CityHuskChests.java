package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.entity.CityHuskEncounter;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import com.freshfish.mathmaster.worldgen.FractalCityRewards;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Keep chest identity separate from the city's persistent set of player-opened sites. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class CityHuskChests {
    private static final String SITE = MathMaster.MODID + ":city_husk_chest";

    private CityHuskChests() {}

    public static void remember(ChestBlockEntity chest) {
        // Vanilla clears the loot table even when a hopper rolls the contents before any player visits.
        if (chest.getLevel() instanceof ServerLevel level && level.dimension().equals(DigitalDimension.LEVEL)
                && FractalCityRewards.isFixedTable(chest.getLootTable()) && FractalCityRewards.isFixedChest(chest.getBlockPos())) {
            chest.getPersistentData().putLong(SITE, chest.getBlockPos().asLong());
        }
    }

    private static boolean eligible(ServerPlayer player) {
        return player.level().dimension().equals(DigitalDimension.LEVEL) && !(player instanceof FakePlayer)
                && player.isAlive() && !player.isRemoved() && !player.isCreative() && !player.isSpectator();
    }

    private static void report(ServerPlayer player, ChestBlockEntity chest) {
        var pos = chest.getBlockPos();
        if (chest.getLevel() == player.level() && FractalCityRewards.isFixedChest(pos)
                && chest.getPersistentData().getLong(SITE) == pos.asLong()) {
            CityHuskEncounter.opened(player, pos);
        }
    }

    @SubscribeEvent
    public static void open(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)
                || !(event.getContainer() instanceof ChestMenu menu)) return;
        if (menu.getContainer() instanceof ChestBlockEntity chest && !chest.isRemoved()) {
            report(player, chest);
        } else if (menu.getContainer() instanceof CompoundContainer pair) {
            // A player may attach an ordinary chest to a fixed one and open the pair from either side.
            // Test identity only in already loaded chunks. Never ask any chest for its contents.
            var origin = FractalCityLayout.cityOrigin(player.chunkPosition());
            var chunks = player.serverLevel().getChunkSource();
            for (var pos : FractalCityRewards.fixedChests(origin)) {
                var chunk = chunks.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                if (chunk != null && chunk.getBlockEntity(pos) instanceof ChestBlockEntity chest && pair.contains(chest)) {
                    report(player, chest);
                }
            }
        }
    }

    @SubscribeEvent(receiveCanceled = true)
    public static void broken(BlockDropsEvent event) {
        // Canceling the drops doesn't undo a successful break. A vetoed break never reaches this event.
        if (event.getBreaker() instanceof ServerPlayer player && eligible(player)
                && event.getBlockEntity() instanceof ChestBlockEntity chest && chest.isRemoved()) {
            report(player, chest);
        }
    }
}
