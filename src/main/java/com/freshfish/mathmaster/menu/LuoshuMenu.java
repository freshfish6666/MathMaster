package com.freshfish.mathmaster.menu;

import com.freshfish.mathmaster.entity.CityHuskEncounter;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.init.ModMenuTypes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Only the permutation is saved. The table never takes custody of the player's negatives. */
public final class LuoshuMenu extends AbstractContainerMenu {
    public static final int CENTER = 4;
    private static final List<Integer> NUMBERS = List.of(1, 2, 3, 4, 5, 6, 7, 8, 9);
    private static final int STATUS = 9;
    private static final int PUZZLE = 0, FULL = 1, DEVELOPED = 2;
    private final SimpleContainerData view = new SimpleContainerData(10);
    private final ContainerLevelAccess access;
    private final Inventory inventory;
    private final List<Integer> order = new ArrayList<>(9);
    private final int[] source = new int[10];

    public LuoshuMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public LuoshuMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(ModMenuTypes.LUOSHU_DEVELOPING_TABLE.get(), id);
        this.access = access;
        this.inventory = inventory;
        addDataSlots(view);
        if (inventory.player instanceof ServerPlayer player) {
            var saved = player.getData(ModAttachments.LUOSHU_ORDER);
            if (saved.size() == 9 && saved.containsAll(NUMBERS)) {
                order.addAll(saved);
                // Older boards let five move. Preserve every other position except its exchange partner.
                Collections.swap(order, CENTER, order.indexOf(5));
            } else {
                order.addAll(NUMBERS);
                do {
                    Util.shuffle(order, player.getRandom());
                    Collections.swap(order, CENTER, order.indexOf(5));
                } while (aligned());
            }
            if (!order.equals(saved)) player.setData(ModAttachments.LUOSHU_ORDER, List.copyOf(order));
            readInventory();
            updateView();
        }
    }

    public int fragment(int cell) {
        return view.get(cell);
    }

    public boolean developed() {
        return view.get(STATUS) == DEVELOPED;
    }

    public boolean needsSpace() {
        return view.get(STATUS) == FULL;
    }

    public static int swapId(int first, int second) {
        return first * 9 + second;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)
                || developed() || needsSpace() || id < 0 || id >= 81) return false;
        int first = id / 9, second = id % 9;
        if (first == second || first == CENTER || second == CENTER) return false;
        readInventory();
        if (source[order.get(first)] < 0 && source[order.get(second)] < 0) return false;
        Collections.swap(order, first, second);
        player.setData(ModAttachments.LUOSHU_ORDER, List.copyOf(order));
        updatePuzzle(player);
        return true;
    }

    @Override
    public void broadcastChanges() {
        // Pickups and commands can change the inventory while the screen is open.
        if (!developed() && inventory.player instanceof ServerPlayer player
                && player.containerMenu == this && stillValid(player)) {
            readInventory();
            updatePuzzle(player);
        }
        super.broadcastChanges();
    }

    private void readInventory() {
        Arrays.fill(source, -1);
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) consider(slot);
        consider(Inventory.SLOT_OFFHAND);
    }

    private void consider(int slot) {
        ItemStack stack = inventory.getItem(slot);
        if (stack.isEmpty()) return;
        for (int number = 1; number <= 9; number++) {
            if (stack.is(ModItems.photoFragment(number))) {
                // A singleton can free the output slot even if another stack holds the same number.
                if (source[number] == -1 || stack.getCount() == 1) source[number] = slot;
                return;
            }
        }
    }

    private void updateView() {
        for (int i = 0; i < 9; i++) {
            int number = order.get(i);
            view.set(i, source[number] == -1 ? 0 : number);
        }
    }

    private void updatePuzzle(Player player) {
        view.set(STATUS, PUZZLE);
        updateView();
        if (!aligned()) return;
        int output = inventory.getFreeSlot();
        for (int number = 1; number <= 9; number++) {
            int slot = source[number];
            if (slot < 0) return;
            if (output < 0 && inventory.getItem(slot).getCount() == 1) output = slot;
        }
        if (output < 0) {
            view.set(STATUS, FULL);
            return;
        }
        // The server has verified all nine sources and an output slot before the first removal.
        view.set(STATUS, DEVELOPED);
        for (int number = 1; number <= 9; number++) inventory.removeItem(source[number], 1);
        inventory.setItem(output, new ItemStack(ModItems.OLD_GROUP_PHOTO.get()));
        inventory.setChanged();
        player.removeData(ModAttachments.LUOSHU_ORDER);
        // This menu has no slots. A full inventory update also reaches non-hotbar slots while it is open.
        player.inventoryMenu.sendAllDataToRemote();
        if (player instanceof ServerPlayer server) {
            access.execute((level, pos) -> CityHuskEncounter.developed(server, pos));
        }
    }

    private boolean aligned() {
        for (int i = 0; i < 3; i++) {
            if (!line(i * 3, 1) || !line(i, 3)) return false;
        }
        return line(0, 4) && line(2, 2);
    }

    private boolean line(int start, int step) {
        return order.get(start) + order.get(start + step) + order.get(start + 2 * step) == 15;
    }

    @Override
    public boolean stillValid(Player player) {
        return player == inventory.player && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && access.evaluate((level, pos) -> level == player.level()
                        && level.getBlockState(pos).is(ModBlocks.LUOSHU_DEVELOPING_TABLE.get())
                        && player.canInteractWithBlock(pos, 4.0), player.level().isClientSide());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
