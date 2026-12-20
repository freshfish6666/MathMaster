package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.world.entity.LivingEntity;
import top.theillusivec4.curios.api.CuriosApi;

public final class EquippedDigitalPollutionMeter {
    public static final String SLOT_ID = "trinkets";

    private EquippedDigitalPollutionMeter() {
    }

    public static boolean isEquipped(LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity)
                .map(handler -> handler.getStacksHandler(SLOT_ID).map(slots -> {
                    var stacks = slots.getStacks();
                    for (int index = 0; index < stacks.getSlots(); index++) {
                        if (handler.isSlotActive(SLOT_ID, index)
                                && stacks.getStackInSlot(index).is(ModItems.DIGITAL_POLLUTION_METER.get())) return true;
                    }
                    return false;
                }).orElse(false))
                .orElse(false);
    }
}
