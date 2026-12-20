package com.freshfish.mathmaster.menu;

import com.freshfish.mathmaster.dimension.ZenosDreamParkour;
import com.freshfish.mathmaster.init.ModMenuTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

public final class ZenosDreamExitMenu extends AbstractContainerMenu {
    public static final int EXCHANGE = 0;
    public static final int LEAVE = 1;

    public enum Result {
        DONE(""), NO_DIAMOND("no_diamond"), INVENTORY_FULL("inventory_full"), RETURN_BLOCKED("return_blocked");

        private final String key;
        Result(String key) { this.key = key; }
        public String key() { return key; }
    }

    private final DataSlot result = DataSlot.standalone();

    public ZenosDreamExitMenu(int containerId, Inventory inventory) {
        super(ModMenuTypes.ZENOS_DREAM_EXIT.get(), containerId);
        addDataSlot(result);
    }

    public Result result() {
        return Result.values()[result.get()];
    }

    @Override
    public boolean stillValid(Player player) {
        return !(player instanceof ServerPlayer serverPlayer) || ZenosDreamParkour.canChooseExit(serverPlayer);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || player.containerMenu != this || !stillValid(player)
                || (id != EXCHANGE && id != LEAVE)) return false;
        Result attempt = ZenosDreamParkour.finishRepeat(serverPlayer, id == EXCHANGE);
        if (attempt == Result.DONE) {
            if (serverPlayer.containerMenu == this) serverPlayer.closeContainer();
        } else {
            result.set(attempt.ordinal());
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }
}
