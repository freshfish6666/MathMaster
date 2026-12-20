package com.freshfish.mathmaster.axiom;

import com.freshfish.mathmaster.item.AxiomCaseItem;
import com.freshfish.mathmaster.item.StudyNoteItem;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;

/** Shared, read-only equipment view; legacy notes are partitioned before skills can use them. */
public final class AxiomCaseContents {
    private static final String LAYOUT_TAG = "mathmaster_axiom_case_layout";
    private AxiomCaseContents() {}

    public static boolean accepts(AxiomDefinition definition, boolean active) {
        return definition.skillType() == (active ? AxiomDefinition.AxiomSkillType.ACTIVE
                : AxiomDefinition.AxiomSkillType.PASSIVE);
    }

    public static Snapshot read(ItemStack stack) {
        int size = stack.getItem() instanceof AxiomCaseItem item ? item.sectionCapacity() : 0;
        NonNullList<ItemStack> equipped = NonNullList.withSize(size * 2, ItemStack.EMPTY);
        List<ItemStack> overflow = new ArrayList<>();
        var categories = EnumSet.noneOf(AxiomDefinition.AxiomCategory.class);
        ItemContainerContents stored = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        boolean split = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getInt(LAYOUT_TAG) == 1;
        for (int index = 0; index < stored.getSlots(); index++) {
            ItemStack note = stored.getStackInSlot(index);
            if (note.isEmpty()) continue;
            var parsed = StudyNoteItem.getAxiomNote(note);
            int slot = -1;
            if (parsed.isPresent() && parsed.get().definition().acceptsNoteLevel(parsed.get().level())) {
                AxiomDefinition axiom = parsed.get().definition();
                boolean active = axiom.isActive();
                if (accepts(axiom, active) && (!active || !categories.contains(axiom.category()))) {
                    if (split) {
                        if (index < equipped.size() && active == (index < size)) slot = index;
                    } else {
                        for (int candidate = active ? 0 : size; candidate < (active ? size : size * 2); candidate++) {
                            if (equipped.get(candidate).isEmpty()) { slot = candidate; break; }
                        }
                    }
                }
                if (slot >= 0) {
                    equipped.set(slot, note.copyWithCount(1)); note.shrink(1);
                    if (active) categories.add(axiom.category());
                }
            }
            if (!note.isEmpty()) overflow.add(note);
        }
        return new Snapshot(List.copyOf(equipped), List.copyOf(overflow));
    }

    public static void save(ItemStack stack, List<ItemStack> equipped, List<ItemStack> pendingReturns) {
        List<ItemStack> stored = new ArrayList<>(equipped);
        stored.addAll(pendingReturns);
        stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(stored));
        // Append a version marker; original container, selection and note components stay intact.
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(LAYOUT_TAG, 1));
    }

    public record Snapshot(List<ItemStack> equipped, List<ItemStack> overflow) {}
}
