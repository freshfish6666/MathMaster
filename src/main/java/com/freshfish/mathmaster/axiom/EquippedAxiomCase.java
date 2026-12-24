package com.freshfish.mathmaster.axiom;

import com.freshfish.mathmaster.event.AccessoryRules;
import com.freshfish.mathmaster.item.AxiomCaseItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public final class EquippedAxiomCase {
    public static final String SLOT_ID = "axiom_case";

    private EquippedAxiomCase() {
    }

    public static Optional<ItemStack> find(LivingEntity entity) {
        return AccessoryRules.firstActive(entity, SLOT_ID, stack -> stack.getItem() instanceof AxiomCaseItem);
    }
}
