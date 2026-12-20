package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.dimension.FairyValleyCanardFlights;
import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class CanardJetSpawnEggItem extends SpawnEggItem {
    @SuppressWarnings("deprecation")
    public CanardJetSpawnEggItem(Properties properties) {
        // A flight needs a route and tick owner, so skip vanilla's automatic egg spawning.
        super(null, 0xB1C6C3, 0x57728E, properties);
    }

    @Override
    public EntityType<?> getType(ItemStack stack) {
        return getDefaultType();
    }

    @Override
    protected EntityType<?> getDefaultType() {
        // Creative tab filtering reads feature flags through this method independently of spawning.
        return ModEntities.FAIRY_CANARD_JET.get();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var level = context.getLevel();
        var clicked = context.getClickedPos();
        var stack = context.getItemInHand();
        var face = context.getClickedFace();
        if (player == null || !level.mayInteract(player, clicked)
                || !player.mayUseItemAt(clicked.relative(face), face, stack)) return InteractionResult.FAIL;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;

        var anchor = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.above();
        var result = FairyValleyCanardFlights.launchFromEgg(server, Vec3.atBottomCenterOf(anchor));
        if (result != FairyValleyCanardFlights.EggLaunch.STARTED) {
            player.displayClientMessage(Component.translatable(result == FairyValleyCanardFlights.EggLaunch.BUSY
                    ? "item.mathmaster.fairy_canard_jet_spawn_egg.busy"
                    : "item.mathmaster.fairy_canard_jet_spawn_egg.no_route"), true);
            return InteractionResult.FAIL;
        }

        stack.consume(1, player);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }
}
