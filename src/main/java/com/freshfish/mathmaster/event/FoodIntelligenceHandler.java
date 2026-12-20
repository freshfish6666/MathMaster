package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.intelligence.IntelligenceManager;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

import java.util.Set;

public class FoodIntelligenceHandler {
    private static final Set<Item> RAW_MEATS = Set.of(
            Items.BEEF,
            Items.CHICKEN,
            Items.COD,
            Items.MUTTON,
            Items.PORKCHOP,
            Items.RABBIT,
            Items.SALMON
    );

    private static final Set<Item> COOKED_MEATS = Set.of(
            Items.COOKED_BEEF,
            Items.COOKED_CHICKEN,
            Items.COOKED_COD,
            Items.COOKED_MUTTON,
            Items.COOKED_PORKCHOP,
            Items.COOKED_RABBIT,
            Items.COOKED_SALMON
    );

    @SubscribeEvent
    public void onFoodEaten(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        Item item = event.getItem().getItem();
        int points = purification(item);
        if (points > 0) {
            if (sharedDrink(item)) player.getData(ModAttachments.PURIFYING_DRINKS).milkOrHoney(player, points);
            else DigitalPollutionManager.reduce(player, points);
        }
        int delta = getIntelligenceDelta(item);
        if (delta != 0) {
            IntelligenceManager.addExperience(player, delta);
        }
    }

    public static boolean sharedDrink(Item item) {
        return item == Items.MILK_BUCKET || item == Items.HONEY_BOTTLE;
    }

    public static int purification(Item item) {
        if (item == Items.MILK_BUCKET) return 2;
        if (item == Items.HONEY_BOTTLE || item == ModItems.PALINDROME_GUMMY.get()) return 3;
        if (item == Items.GOLDEN_APPLE) return 5;
        if (item == Items.ENCHANTED_GOLDEN_APPLE) return 30;
        if (item == ModItems.FAIRY_VALLEY_FRUIT.get()) return 1;
        return 0;
    }

    private int getIntelligenceDelta(Item item) {
        if (item == ModItems.THREE_CAT_MILK_POWDER.get()) {
            return -10;
        }
        if (item == Items.ROTTEN_FLESH || RAW_MEATS.contains(item)) {
            return -1;
        }
        if (item == Items.MILK_BUCKET) {
            return 1;
        }
        if (COOKED_MEATS.contains(item)) {
            return 1;
        }
        if (item == Items.GOLDEN_APPLE) {
            return 5;
        }
        if (item == Items.ENCHANTED_GOLDEN_APPLE) {
            return 20;
        }
        return 0;
    }
}
