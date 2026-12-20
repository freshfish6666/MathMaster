package com.freshfish.mathmaster.menu;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.imprint.EquipmentImprint;
import com.freshfish.mathmaster.imprint.ImprintAffix;
import com.freshfish.mathmaster.imprint.ImprintDistribution;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.init.ModDataComponents;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.init.ModMenuTypes;
import com.freshfish.mathmaster.intelligence.IntelligenceManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class DistributionImprinterMenu extends AbstractContainerMenu {
    public static final int DRAW = 4;
    public static final int ARM_REMOVAL = 5;
    public static final int CONFIRM_REMOVAL = 6;
    public static final int CANCEL_REMOVAL = 7;
    public static final int INVENTORY_X = 73;
    public static final int INVENTORY_Y = 155;

    private static final ImprintDistribution[] DISTRIBUTIONS = ImprintDistribution.values();
    private static final int ACTION_BITS = 4;
    private static final int ACTION_MASK = (1 << ACTION_BITS) - 1;
    private static final int REVISION_MASK = 0x7fff;
    private static final int FIRST_PLAYER_SLOT = 2;
    private static final int FIRST_HOTBAR_SLOT = FIRST_PLAYER_SLOT + 27;
    private static final int END_SLOT = FIRST_HOTBAR_SLOT + 9;

    public enum Receipt { NONE, AFFIX_DRAW, MULTIPLIER_DRAW, MULTIPLIER_REMOVED, AFFIXES_REMOVED }

    private final ContainerLevelAccess access;
    private final Player viewer;
    private final SimpleContainer inputs = new SimpleContainer(FIRST_PLAYER_SLOT);
    private final DataSlot selection = DataSlot.standalone();
    private final DataSlot baseIq = DataSlot.standalone();
    private final DataSlot revision = DataSlot.standalone();
    private final DataSlot confirming = DataSlot.standalone();
    private final DataSlot receipt = DataSlot.standalone();
    private final DataSlot resultLow = DataSlot.standalone();
    private final DataSlot resultHigh = DataSlot.standalone();
    private ItemStack removalSnapshot = ItemStack.EMPTY;

    public DistributionImprinterMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public DistributionImprinterMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(ModMenuTypes.DISTRIBUTION_IMPRINTER.get(), id);
        this.access = access;
        this.viewer = inventory.player;
        addSlot(new Slot(inputs, 0, 42, 56) {
            @Override public boolean mayPlace(ItemStack stack) { return !ImprintAffix.pool(stack).isEmpty(); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(new Slot(inputs, 1, 102, 56) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(ModItems.PROBABILITY_CORE.get()); }
            @Override public int getMaxStackSize() { return ImprintDistribution.MAX_CORES; }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + 9 + row * 9, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, INVENTORY_Y + 58));
        }
        addDataSlot(selection);
        addDataSlot(baseIq);
        addDataSlot(revision);
        addDataSlot(confirming);
        addDataSlot(receipt);
        addDataSlot(resultLow);
        addDataSlot(resultHigh);
        if (viewer instanceof ServerPlayer) {
            baseIq.set(currentIq());
            inputs.addListener(container -> {
                cancelRemoval();
                receipt.set(Receipt.NONE.ordinal());
                advanceRevision();
            });
        }
    }

    public ItemStack equipment() { return inputs.getItem(0); }
    public int cores() { return inputs.getItem(1).getCount(); }
    public int baseIq() { return baseIq.get(); }
    public EquipmentImprint imprint() { return EquipmentImprint.of(equipment()); }
    public ImprintDistribution distribution() { return DISTRIBUTIONS[selection.get()]; }
    public boolean confirming() { return confirming.get() != 0; }
    public Receipt receipt() { return Receipt.values()[receipt.get()]; }

    public int result() {
        return (resultHigh.get() & 0xffff) << 16 | resultLow.get() & 0xffff;
    }

    public int buttonId(int action) {
        return revision.get() << ACTION_BITS | action;
    }

    public boolean canDraw() {
        EquipmentImprint imprint = imprint();
        return !confirming() && !ImprintAffix.pool(equipment()).isEmpty() && (imprint == null || !imprint.active())
                && distribution().available(baseIq(), cores());
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.DISTRIBUTION_IMPRINTER.get());
    }

    @Override
    public void broadcastChanges() {
        if (viewer instanceof ServerPlayer && currentIq() != baseIq()) {
            baseIq.set(currentIq());
            advanceRevision();
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || player != viewer || player.containerMenu != this || !stillValid(player)
                || id >>> ACTION_BITS != revision.get()) return false;

        int action = id & ACTION_MASK;
        if (action < DISTRIBUTIONS.length) {
            if (confirming()) return false;
            selection.set(action);
        } else {
            switch (action) {
                case DRAW -> {
                    if (!draw()) return false;
                    if (receipt() == Receipt.MULTIPLIER_DRAW && result() > 0)
                        MathAdvancements.award(serverPlayer, "digital/imprint");
                }
                case ARM_REMOVAL -> {
                    if (confirming() || imprint() == null) return false;
                    removalSnapshot = equipment().copy();
                    confirming.set(1);
                }
                case CONFIRM_REMOVAL -> {
                    if (!removeLayer()) return false;
                }
                case CANCEL_REMOVAL -> {
                    if (!confirming()) return false;
                    cancelRemoval();
                }
                default -> { return false; }
            }
        }
        advanceRevision();
        return true;
    }

    private boolean draw() {
        int iq = currentIq();
        ItemStack item = equipment();
        EquipmentImprint existing = imprint();
        int count = cores();
        if (confirming() || item.getCount() != 1 || ImprintAffix.pool(item).isEmpty()
                || existing != null && existing.active() || !inputs.getItem(1).is(ModItems.PROBABILITY_CORE.get())
                || !distribution().available(iq, count)) return false;

        int result = distribution().draw(iq, count, viewer.getRandom());
        if (result > 0) {
            EquipmentImprint updated = existing == null
                    ? EquipmentImprint.choose(item, result, viewer.getRandom()) : existing.withMultiplier(result);
            ItemStack output = item.copy();
            output.set(ModDataComponents.EQUIPMENT_IMPRINT.get(), updated);
            inputs.setItem(0, output);
        }
        inputs.removeItem(1, count);
        resultLow.set((short) result);
        resultHigh.set((short) (result >>> 16));
        receipt.set((existing == null ? Receipt.AFFIX_DRAW : Receipt.MULTIPLIER_DRAW).ordinal());
        return true;
    }

    private boolean removeLayer() {
        EquipmentImprint existing = imprint();
        if (!confirming() || existing == null || !ItemStack.matches(removalSnapshot, equipment())) return false;
        ItemStack output = equipment().copy();
        if (existing.active()) output.set(ModDataComponents.EQUIPMENT_IMPRINT.get(), existing.withMultiplier(0));
        else output.remove(ModDataComponents.EQUIPMENT_IMPRINT.get());
        inputs.setItem(0, output);
        receipt.set((existing.active() ? Receipt.MULTIPLIER_REMOVED : Receipt.AFFIXES_REMOVED).ordinal());
        return true;
    }

    private void cancelRemoval() {
        confirming.set(0);
        removalSnapshot = ItemStack.EMPTY;
    }

    private int currentIq() { return IntelligenceManager.get(viewer).getIq(); }
    private void advanceRevision() { revision.set((revision.get() + 1) & REVISION_MASK); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();

        if (index < FIRST_PLAYER_SLOT) {
            if (!moveItemStackTo(stack, FIRST_PLAYER_SLOT, END_SLOT, true)) return ItemStack.EMPTY;
        } else if (getSlot(1).mayPlace(stack)) {
            if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
        } else if (getSlot(0).mayPlace(stack) && !getSlot(0).hasItem()) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (index < FIRST_HOTBAR_SLOT) {
            if (!moveItemStackTo(stack, FIRST_HOTBAR_SLOT, END_SLOT, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, FIRST_PLAYER_SLOT, FIRST_HOTBAR_SLOT, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) clearContainer(player, inputs);
    }
}
