package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.axiom.AxiomDefinition;
import com.freshfish.mathmaster.axiom.AxiomCaseContents;
import com.freshfish.mathmaster.menu.AxiomCaseMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.ResourceLocationException;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class AxiomCaseItem extends Item {
    private static final String SELECTED_AXIOM_TAG = "mathmaster_selected_axiom";
    private final int menuCapacity;

    public AxiomCaseItem(int capacity, Properties properties) {
        super(properties.stacksTo(1).component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
        sectionCapacityForMenu(capacity);
        this.menuCapacity = capacity;
    }

    public int capacity() {
        return sectionCapacity() * 2;
    }

    public int sectionCapacity() { return sectionCapacityForMenu(this.menuCapacity); }

    public static int sectionCapacityForMenu(int capacity) {
        return switch (capacity) {
            case 3 -> 3;
            case 6 -> 4;
            case 9 -> 5;
            default -> throw new IllegalArgumentException("Unsupported axiom case tier: " + capacity);
        };
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            int sourceSlot = hand == InteractionHand.MAIN_HAND
                    ? player.getInventory().selected
                    : Inventory.SLOT_OFFHAND;
            serverPlayer.openMenu(
                    new SimpleMenuProvider(
                            (containerId, inventory, ignored) ->
                                    new AxiomCaseMenu(containerId, inventory, this.menuCapacity, sourceSlot),
                            stack.getHoverName()
                    ),
                    buffer -> {
                        // Keep the existing two-VarInt format and 3/6/9 tier tokens.
                        buffer.writeVarInt(this.menuCapacity);
                        buffer.writeVarInt(sourceSlot);
                    }
            );
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            List<Component> tooltipComponents,
            TooltipFlag tooltipFlag
    ) {
        var contents = AxiomCaseContents.read(stack);
        long active = contents.equipped().subList(0, sectionCapacity()).stream().filter(note -> !note.isEmpty()).count();
        long passive = contents.equipped().subList(sectionCapacity(), capacity()).stream().filter(note -> !note.isEmpty()).count();
        tooltipComponents.add(Component.translatable("tooltip.mathmaster.axiom_case.active_capacity", active, sectionCapacity())
                .withStyle(ChatFormatting.GOLD));
        tooltipComponents.add(Component.translatable("tooltip.mathmaster.axiom_case.passive_capacity", passive, sectionCapacity())
                .withStyle(ChatFormatting.GRAY));
        if (!contents.overflow().isEmpty()) {
            tooltipComponents.add(Component.translatable("tooltip.mathmaster.axiom_case.pending_returns")
                    .withStyle(ChatFormatting.YELLOW));
        }
        for (ItemStack note : contents.equipped()) {
            StudyNoteItem.getAxiomNote(note).ifPresent(parsed -> tooltipComponents.add(
                    Component.translatable(
                            "tooltip.mathmaster.axiom_case.entry",
                            Component.translatable(parsed.definition().translationKey()),
                            parsed.level()
                    ).withStyle(parsed.definition().category().formatting())
            ));
        }
        tooltipComponents.add(Component.translatable("tooltip.mathmaster.axiom_case.open")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    public static int getCapacity(ItemStack stack) {
        return stack.getItem() instanceof AxiomCaseItem item ? item.capacity() : 0;
    }

    public static List<AxiomDefinition> getAxioms(ItemStack stack) {
        List<AxiomDefinition> axioms = new ArrayList<>();
        for (ItemStack note : AxiomCaseContents.read(stack).equipped()) {
            StudyNoteItem.getAxiom(note).ifPresent(axioms::add);
        }
        return List.copyOf(axioms);
    }

    public static List<EquippedAxiom> getEquippedAxioms(ItemStack stack) {
        List<EquippedAxiom> axioms = new ArrayList<>();
        for (ItemStack note : AxiomCaseContents.read(stack).equipped()) {
            StudyNoteItem.getAxiomNote(note).ifPresent(parsed ->
                    axioms.add(new EquippedAxiom(parsed.definition(), parsed.level())));
        }
        return List.copyOf(axioms);
    }

    public record EquippedAxiom(AxiomDefinition definition, int level) {
    }

    public static Optional<AxiomDefinition> getSelectedAxiom(ItemStack stack) {
        String id = stack.getOrDefault(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY)
                .copyTag().getString(SELECTED_AXIOM_TAG);
        if (id.isEmpty()) {
            return Optional.empty();
        }
        try {
            return AxiomDefinition.byId(net.minecraft.resources.ResourceLocation.parse(id));
        } catch (IllegalArgumentException | ResourceLocationException ignored) {
            return Optional.empty();
        }
    }

    public static void setSelectedAxiom(ItemStack stack, AxiomDefinition axiom) {
        net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, stack,
                tag -> tag.putString(SELECTED_AXIOM_TAG, axiom.id().toString()));
    }

}
