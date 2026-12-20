package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public final class SetItem extends Item {
    private static final String TYPE_KEY = "mathmaster_set_type";
    private static final String GEOMETRY = "geometry";
    private static final String ALGEBRA = "algebra";
    private static final String PARADOX = "paradox";
    private static final String RUSSELL = "russell";
    public static final ResourceKey<LootTable> REWARDS = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "rewards/geometry_set"));
    public static final ResourceKey<LootTable> ALGEBRA_REWARDS = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "rewards/algebra_set"));
    private static final ResourceKey<LootTable> PARADOX_REWARDS = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "rewards/paradox_set"));

    private static final ResourceKey<LootTable> RUSSELL_REWARDS = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "rewards/russell_set"));

    public SetItem(Properties properties) { super(properties.stacksTo(64).fireResistant()); }

    public static boolean isGeometry(ItemStack stack) {
        return stack.is(ModItems.SET.get()) && GEOMETRY.equals(stack.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag().getString(TYPE_KEY));
    }

    public static ItemStack createGeometry(int count) {
        return createTyped(count, GEOMETRY);
    }
    public static boolean isAlgebra(ItemStack stack) {
        return stack.is(ModItems.SET.get()) && ALGEBRA.equals(stack.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag().getString(TYPE_KEY));
    }
    public static ItemStack createAlgebra(int count) { return createTyped(count, ALGEBRA); }
    public static boolean isParadox(ItemStack stack) {
        return stack.is(ModItems.SET.get()) && PARADOX.equals(stack.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag().getString(TYPE_KEY));
    }
    public static ItemStack createParadox(int count) { return createTyped(count, PARADOX); }
    public static boolean isRussell(ItemStack stack) {
        return stack.is(ModItems.SET.get()) && RUSSELL.equals(stack.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag().getString(TYPE_KEY));
    }

    public static ItemStack createRussell(int count) { return createTyped(count, RUSSELL); }

    private static ItemStack createTyped(int count, String type) {
        ItemStack stack = new ItemStack(ModItems.SET.get(), count);
        CompoundTag tag = new CompoundTag(); tag.putString(TYPE_KEY, type);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    @Override public Component getName(ItemStack stack) {
        if (isRussell(stack)) return Component.translatable("item.mathmaster.russell_set");
        if (isParadox(stack)) return Component.translatable("item.mathmaster.paradox_set");
        return isAlgebra(stack) ? Component.translatable("item.mathmaster.algebra_set")
                : isGeometry(stack) ? Component.translatable("item.mathmaster.geometry_set") : super.getName(stack);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack bag = player.getItemInHand(hand);
        ResourceKey<LootTable> rewardTable;
        if (isGeometry(bag)) rewardTable = REWARDS;
        else if (isAlgebra(bag)) rewardTable = ALGEBRA_REWARDS;
        else if (isParadox(bag)) rewardTable = PARADOX_REWARDS;
        else if (isRussell(bag)) rewardTable = RUSSELL_REWARDS;
        else return InteractionResultHolder.pass(bag);
        if (bag.isEmpty() || !player.isAlive() || player.isSpectator())
            return InteractionResultHolder.fail(bag);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.sidedSuccess(bag, true);
        var params = new LootParams.Builder(serverPlayer.serverLevel())
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.GIFT);
        var rewards = new ArrayList<>(level.getServer().reloadableRegistries().getLootTable(rewardTable).getRandomItems(params));
        boolean geometry = rewardTable.equals(REWARDS);
        var progress = geometry ? player.getData(ModAttachments.GEOMETRY_SET_REWARD) : null;
        boolean prism = rewards.stream().anyMatch(stack -> stack.is(ModItems.GEOMETRIC_PRISM.get()) && !stack.isEmpty());
        if (geometry && progress.isPrismGuaranteed() && !prism) {
            rewards.add(new ItemStack(ModItems.GEOMETRIC_PRISM.get()));
            prism = true;
        }
        if (rewards.isEmpty() || !deliver(serverPlayer, bag, rewards)) {
            player.displayClientMessage(Component.translatable("message.mathmaster.geometry_set.failed"), true);
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        if (geometry) progress.recordOpening(prism);
        player.awardStat(Stats.ITEM_USED.get(this));
        level.playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, .8F, 1.1F);
        Component contents = Component.empty();
        for (ItemStack reward : rewards) {
            if (reward.isEmpty()) continue;
            if (!contents.getSiblings().isEmpty()) contents = contents.copy().append(Component.translatable("message.mathmaster.geometry_set.separator"));
            contents = contents.copy().append(Component.translatable("message.mathmaster.geometry_set.reward",
                    reward.getHoverName(), reward.getCount()));
        }
        String openedMessage = "message.mathmaster.geometry_set.opened";
        if (rewardTable.equals(RUSSELL_REWARDS)) openedMessage = "message.mathmaster.russell_set.opened";
        else if (rewardTable.equals(PARADOX_REWARDS)) openedMessage = "message.mathmaster.paradox_set.opened";
        player.displayClientMessage(Component.translatable(openedMessage, contents), false);
        player.inventoryMenu.broadcastChanges();
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), false);
    }

    /** Commit one bag only if every reward reaches the inventory or world. Roll back canceled spawns. */
    private static boolean deliver(ServerPlayer player, ItemStack bag, List<ItemStack> rewards) {
        var inventory = player.getInventory();
        List<ItemStack> original = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) original.add(inventory.getItem(slot).copy());
        List<ItemEntity> spawned = new ArrayList<>();
        bag.shrink(1); // The last bag frees its slot for a reward; creative opening consumes one too.
        for (ItemStack reward : rewards) {
            ItemStack remaining = reward.copy();
            // Inventory.add discards overflow in creative mode. Explicit capacity checks avoid that.
            for (int pass = 0; pass < 2; pass++) {
                for (int slot = 0; slot < inventory.items.size() && !remaining.isEmpty(); slot++) {
                    ItemStack existing = inventory.getItem(slot);
                    if (pass == 0 && !existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                        int count = Math.min(remaining.getCount(), Math.max(0, existing.getMaxStackSize() - existing.getCount()));
                        existing.grow(count); remaining.shrink(count);
                    } else if (pass == 1 && existing.isEmpty()) {
                        inventory.setItem(slot, remaining.split(Math.min(remaining.getCount(), remaining.getMaxStackSize())));
                    }
                }
            }
            if (remaining.isEmpty()) continue;
            var entity = new ItemEntity(player.level(), player.getX(), player.getY() + .2, player.getZ(), remaining);
            entity.setTarget(player.getUUID());
            entity.setDefaultPickUpDelay();
            if (!player.serverLevel().addFreshEntity(entity) || !entity.isAddedToLevel()) {
                entity.discard(); spawned.forEach(ItemEntity::discard);
                for (int slot = 0; slot < original.size(); slot++) inventory.setItem(slot, original.get(slot));
                inventory.setChanged(); player.inventoryMenu.broadcastChanges();
                return false;
            }
            spawned.add(entity);
        }
        inventory.setChanged();
        return true;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (isGeometry(stack)) {
            lines.add(Component.translatable("tooltip.mathmaster.geometry_set.pity").withStyle(ChatFormatting.GRAY));
        } else if (isRussell(stack)) {
            lines.add(Component.translatable("tooltip.mathmaster.russell_set.open").withStyle(ChatFormatting.GRAY));
        } else if (isParadox(stack)) {
            lines.add(Component.translatable("tooltip.mathmaster.paradox_set.open").withStyle(ChatFormatting.GRAY));
        }
    }
}
