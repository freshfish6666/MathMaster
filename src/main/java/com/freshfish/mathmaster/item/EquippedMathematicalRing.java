package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.event.AccessoryRules;
import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.world.entity.LivingEntity;

/** Curios lookup for the creative-only ring that bypasses axiom cooldowns. */
public final class EquippedMathematicalRing {
    public static final String SLOT_ID = "ring";

    private EquippedMathematicalRing() {
    }

    public static boolean isEquipped(LivingEntity entity) {
        return AccessoryRules.firstActive(entity, SLOT_ID, stack -> stack.is(ModItems.MATHEMATICAL_RING.get())).isPresent();
    }
}
