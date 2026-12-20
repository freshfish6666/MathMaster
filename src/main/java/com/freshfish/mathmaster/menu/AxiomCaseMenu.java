package com.freshfish.mathmaster.menu;

import com.freshfish.mathmaster.axiom.AxiomDefinition;
import com.freshfish.mathmaster.axiom.AxiomCaseContents;
import com.freshfish.mathmaster.init.ModMenuTypes;
import com.freshfish.mathmaster.item.AxiomCaseItem;
import com.freshfish.mathmaster.item.StudyNoteItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public final class AxiomCaseMenu extends AbstractContainerMenu {
    private static final int PLAYER_SLOT_COUNT = 36;
    public static final int ACTIVE_SLOT_Y = 36;
    public static final int PASSIVE_SLOT_Y = 74;
    public static final int PLAYER_INVENTORY_Y = 140;
    public static final int HOTBAR_Y = 198;
    public static final int IMAGE_HEIGHT = 222;

    private final Inventory playerInventory;
    private final SimpleContainer contents;
    private final ItemStack sourceStack;
    private final int capacity;
    private final int sectionCapacity;
    private final int sourceSlot;
    private final List<ItemStack> pendingReturns = new ArrayList<>();

    public AxiomCaseMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, buffer.readVarInt(), buffer.readVarInt(), true);
    }

    public AxiomCaseMenu(int containerId, Inventory inventory, int capacity, int sourceSlot) {
        this(containerId, inventory, capacity, sourceSlot, false);
    }

    private AxiomCaseMenu(
            int containerId,
            Inventory inventory,
            int capacity,
            int sourceSlot,
            boolean clientSide
    ) {
        super(ModMenuTypes.AXIOM_CASE.get(), containerId);
        this.playerInventory = inventory;
        this.sectionCapacity = AxiomCaseItem.sectionCapacityForMenu(capacity);
        this.capacity = this.sectionCapacity * 2;
        this.sourceSlot = sourceSlot;
        this.sourceStack = clientSide ? ItemStack.EMPTY : inventory.getItem(sourceSlot);
        this.contents = new SimpleContainer(this.capacity);

        if (!clientSide) {
            var snapshot = AxiomCaseContents.read(this.sourceStack);
            for (int index = 0; index < this.capacity; index++) {
                this.contents.setItem(index, snapshot.equipped().get(index));
            }
            for (ItemStack original : snapshot.overflow()) {
                ItemStack returned = original.copy();
                inventory.add(returned);
                if (!returned.isEmpty()) {
                    var dropped = inventory.player.drop(returned.copy(), false);
                    if (dropped == null || !dropped.isAddedToLevel()) this.pendingReturns.add(returned);
                }
            }
            saveContents();
            this.contents.addListener(ignored -> saveContents());
        }

        int caseStartX = 8 + (9 - this.sectionCapacity) * 9;
        for (int index = 0; index < this.capacity; index++) {
            int slotIndex = index;
            boolean active = index < this.sectionCapacity;
            this.addSlot(new Slot(this.contents, slotIndex,
                    caseStartX + index % this.sectionCapacity * 18, active ? ACTIVE_SLOT_Y : PASSIVE_SLOT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return StudyNoteItem.getAxiomNote(stack)
                            .filter(note -> note.definition().acceptsNoteLevel(note.level()))
                            .map(note -> AxiomCaseContents.accepts(note.definition(), active)
                                    && !(com.freshfish.mathmaster.axiom.GeometricPrism.isGeometry(note.definition())
                                            && com.freshfish.mathmaster.axiom.GeometricPrism.isEquipped(inventory.player))
                                    && (!active || !hasActiveCategory(note.definition().category(), slotIndex)))
                            .orElse(false);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                int inventorySlot = column + row * 9 + 9;
                this.addSlot(playerSlot(inventory, inventorySlot, 8 + column * 18, PLAYER_INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(playerSlot(inventory, column, 8 + column * 18, HOTBAR_Y));
        }
        if (!clientSide && inventory.player instanceof net.minecraft.server.level.ServerPlayer player
                && com.freshfish.mathmaster.axiom.GeometricPrism.isEquipped(player)) ejectGeometry(player);
    }

    private Slot playerSlot(Inventory inventory, int inventorySlot, int x, int y) {
        return new Slot(inventory, inventorySlot, x, y) {
            @Override
            public boolean mayPickup(Player player) {
                return inventorySlot != AxiomCaseMenu.this.sourceSlot && super.mayPickup(player);
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return inventorySlot != AxiomCaseMenu.this.sourceSlot && super.mayPlace(stack);
            }
        };
    }

    public boolean isSource(ItemStack stack) { return this.sourceStack == stack; }

    public void ejectGeometry(net.minecraft.server.level.ServerPlayer player) {
        boolean changed = false;
        for (int index = 0; index < this.capacity; index++) {
            ItemStack note = this.contents.getItem(index);
            if (StudyNoteItem.getAxiom(note).filter(com.freshfish.mathmaster.axiom.GeometricPrism::isGeometry).isPresent()) {
                this.contents.setItem(index, ItemStack.EMPTY);
                com.freshfish.mathmaster.axiom.GeometricPrism.returnNote(player, note, this.pendingReturns);
                changed = true;
            }
        }
        if (changed) {
            saveContents();
            broadcastChanges();
        }
    }

    private void saveContents() {
        if (!this.sourceStack.isEmpty()) {
            AxiomCaseContents.save(this.sourceStack, this.contents.getItems(), this.pendingReturns);
            this.playerInventory.setChanged();
        }
    }

    public int getCapacity() {
        return this.capacity;
    }

    public int getSectionCapacity() { return this.sectionCapacity; }

    public int getStoredCount(boolean active) {
        int count = 0;
        for (int index = active ? 0 : this.sectionCapacity; index < (active ? this.sectionCapacity : this.capacity); index++) {
            if (!this.contents.getItem(index).isEmpty()) count++;
        }
        return count;
    }

    public ItemStack getCaseItem(int index) {
        return index >= 0 && index < this.contents.getContainerSize()
                ? this.contents.getItem(index)
                : ItemStack.EMPTY;
    }

    public boolean conflictsWithEquippedActive(ItemStack stack) {
        return StudyNoteItem.getAxiom(stack)
                .filter(AxiomDefinition::isActive)
                .map(axiom -> hasActiveCategory(axiom.category(), -1))
                .orElse(false);
    }

    public AxiomDefinition.AxiomCategory carriedConflictCategory() {
        return StudyNoteItem.getAxiom(this.getCarried())
                .filter(AxiomDefinition::isActive)
                .filter(axiom -> hasActiveCategory(axiom.category(), -1))
                .map(AxiomDefinition::category)
                .orElse(null);
    }

    private boolean hasActiveCategory(AxiomDefinition.AxiomCategory category, int excludedSlot) {
        for (int index = 0; index < this.sectionCapacity; index++) {
            if (index == excludedSlot) {
                continue;
            }
            var axiom = StudyNoteItem.getAxiom(this.contents.getItem(index));
            if (axiom.isPresent() && axiom.get().isActive() && axiom.get().category() == category) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level().isClientSide()) {
            return true;
        }
        return this.playerInventory.getItem(this.sourceSlot) == this.sourceStack
                && AxiomCaseItem.getCapacity(this.sourceStack) == this.capacity;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        // Number-key/offhand swaps must not move the case out of its locked source slot.
        if (clickType == ClickType.SWAP && button == this.sourceSlot) return;
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int playerStart = this.capacity;
        int playerInventoryEnd = playerStart + 27;
        int hotbarEnd = playerStart + PLAYER_SLOT_COUNT;

        if (index < this.capacity) {
            if (!this.moveItemStackTo(stack, playerStart, hotbarEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else if (StudyNoteItem.hasAxiom(stack)) {
            var axiom = StudyNoteItem.getAxiom(stack).orElseThrow();
            int start = axiom.isActive() ? 0 : this.sectionCapacity;
            int end = axiom.isActive() ? this.sectionCapacity : this.capacity;
            if (!this.moveItemStackTo(stack, start, end, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index < playerInventoryEnd) {
            if (!this.moveItemStackTo(stack, playerInventoryEnd, hotbarEnd, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, playerStart, playerInventoryEnd, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        this.saveContents();
        return original;
    }

    @Override
    public void removed(Player player) {
        this.saveContents();
        super.removed(player);
    }
}
