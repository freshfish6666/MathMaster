package com.freshfish.mathmaster.axiom;

import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.item.AxiomCaseItem;
import com.freshfish.mathmaster.item.StudyNoteItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import top.theillusivec4.curios.api.CuriosApi;

/** A separate accessory skill: never creates a synthetic study note or changes old axiom IDs. */
public final class GeometricPrism {
    public static final String SKILL_ID = "mathmaster:charged_light";
    private static final String SELECTED = "mathmaster_prism_selected";
    private GeometricPrism() {}
    public static Optional<ItemStack> find(LivingEntity entity) {
        if (entity == null) return Optional.empty();
        return CuriosApi.getCuriosInventory(entity).flatMap(handler ->
                handler.getStacksHandler("trinkets").flatMap(slots -> {
                    var stacks=slots.getStacks();
                    for(int i=0;i<stacks.getSlots();i++) {
                        ItemStack stack=stacks.getStackInSlot(i);
                        if(handler.isSlotActive("trinkets",i) && stack.is(ModItems.GEOMETRIC_PRISM.get()))
                            return Optional.of(stack);
                    }
                    return Optional.empty();
                }));
    }
    public static boolean isEquipped(LivingEntity entity) { return find(entity).isPresent(); }
    public static boolean isGeometry(AxiomDefinition axiom) {
        return axiom.isActive() && axiom.category() == AxiomDefinition.AxiomCategory.GEOMETRY;
    }
    public static boolean isSelected(Player player) {
        return find(player).map(stack -> {
            var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            return !tag.contains(SELECTED) || tag.getBoolean(SELECTED);
        }).orElse(false);
    }
    public static void setSelected(Player player, boolean selected) {
        find(player).ifPresent(stack -> CustomData.update(DataComponents.CUSTOM_DATA, stack,
                tag -> tag.putBoolean(SELECTED, selected)));
    }
    public static Map<AxiomDefinition.AxiomCategory, String> activeSkills(Player player) {
        Map<AxiomDefinition.AxiomCategory, String> skills = new EnumMap<>(AxiomDefinition.AxiomCategory.class);
        boolean prism = isEquipped(player);
        EquippedAxiomCase.find(player).ifPresent(stack -> {
            for (var axiom : AxiomCaseItem.getAxioms(stack)) {
                if (axiom.isActive() && !(prism && isGeometry(axiom)))
                    skills.putIfAbsent(axiom.category(), axiom.id().toString());
            }
        });
        if (prism) skills.put(AxiomDefinition.AxiomCategory.GEOMETRY, SKILL_ID);
        return skills;
    }
    public static String selectedSkill(Player player) {
        if (isSelected(player)) return SKILL_ID;
        boolean prism = isEquipped(player);
        return EquippedAxiomCase.find(player).map(stack -> {
            var active = AxiomCaseItem.getAxioms(stack).stream()
                    .filter(AxiomDefinition::isActive).filter(a -> !(prism && isGeometry(a))).toList();
            return AxiomCaseItem.getSelectedAxiom(stack).filter(active::contains)
                    .orElse(active.isEmpty() ? null : active.getFirst());
        }).map(a -> a.id().toString()).orElse(prism ? SKILL_ID : "");
    }
    public static Component skillName(String id) {
        if (SKILL_ID.equals(id)) return Component.translatable("skill.mathmaster.charged_light");
        return AxiomDefinition.byId(ResourceLocation.parse(id))
                .map(a -> Component.translatable(a.translationKey())).orElse(Component.empty());
    }
    /** Return components intact. A canceled toss/spawn remains in the inactive container tail. */
    public static void returnNote(ServerPlayer player, ItemStack original, List<ItemStack> pending) {
        ItemStack remainder = original.copy();
        player.getInventory().add(remainder);
        if (!remainder.isEmpty()) {
            var dropped = player.drop(remainder.copy(), false);
            if (dropped == null || !dropped.isAddedToLevel()) pending.add(remainder);
        }
    }
    public static void ejectGeometry(ServerPlayer player, ItemStack box) {
        if (!(box.getItem() instanceof AxiomCaseItem)) return;
        var snapshot = AxiomCaseContents.read(box);
        List<ItemStack> notes = new ArrayList<>(snapshot.equipped());
        List<ItemStack> pending = new ArrayList<>(snapshot.overflow());
        boolean changed = false;
        for (int i = 0; i < notes.size(); i++) {
            ItemStack note = notes.get(i);
            if (StudyNoteItem.getAxiom(note).filter(GeometricPrism::isGeometry).isPresent()) {
                notes.set(i, ItemStack.EMPTY);
                returnNote(player, note, pending);
                changed = true;
            }
        }
        if (changed) {
            AxiomCaseContents.save(box, notes, pending);
            player.getInventory().setChanged();
        }
    }
}
