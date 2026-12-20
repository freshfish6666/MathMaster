package com.freshfish.mathmaster.item;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Lossless overflow for legacy duplicate accessories, including full creative inventories. */
public final class AccessoryReturns implements INBTSerializable<CompoundTag> {
    private final List<ItemStack> pending = new ArrayList<>();
    public void add(ItemStack stack) { if (!stack.isEmpty()) pending.add(stack.copy()); }
    public boolean empty() { return pending.isEmpty(); }
    public void deliver(ServerPlayer player) {
        boolean changed = false;
        for (var it = pending.iterator(); it.hasNext();) {
            ItemStack stack = it.next();
            while (!stack.isEmpty()) {
                int slot = player.getInventory().getFreeSlot();
                if (slot < 0) break;
                player.getInventory().setItem(slot, stack.split(Math.min(stack.getCount(), stack.getMaxStackSize())));
                changed = true;
            }
            if (stack.isEmpty()) it.remove();
        }
        if (changed) { player.getInventory().setChanged(); player.inventoryMenu.broadcastChanges(); }
    }
    @Override public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var tag = new CompoundTag(); var list = new ListTag();
        for (ItemStack stack : pending) list.add(stack.save(provider));
        tag.put("pending", list); return tag;
    }
    @Override public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        pending.clear();
        for (Tag entry : tag.getList("pending", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.parseOptional(provider, (CompoundTag)entry);
            if (!stack.isEmpty()) pending.add(stack);
        }
    }
}
