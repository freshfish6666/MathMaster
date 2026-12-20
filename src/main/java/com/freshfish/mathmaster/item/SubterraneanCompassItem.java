package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.worldgen.ZeroWellStructure;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;

public final class SubterraneanCompassItem extends Item {
    public SubterraneanCompassItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResultHolder.success(stack);
        if (!DigitalDimension.LEVEL.equals(level.dimension())) {
            player.displayClientMessage(Component.translatable("message.mathmaster.subterranean_compass.outside"), true);
            return InteractionResultHolder.fail(stack);
        }

        player.getCooldowns().addCooldown(this, 60);
        player.displayClientMessage(Component.translatable("message.mathmaster.subterranean_compass.searching"), true);
        ZeroWellStructure.findNearest(serverLevel, player.blockPosition()).whenCompleteAsync((well, error) -> {
            if (error != null) MathMaster.LOGGER.warn("Could not locate a zero well", error);
            // A dropped, swapped or transferred compass must never bind another player's stack.
            if (!player.isAlive() || player.level() != serverLevel || player.getItemInHand(hand) != stack) return;
            if (error != null || well.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.mathmaster.subterranean_compass.missing"), true);
                return;
            }
            // Four blocks before the first stair, on solid ground.
            var target = GlobalPos.of(level.dimension(), well.get().south(38).atY(101));
            stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(target), false));
            player.displayClientMessage(Component.translatable("message.mathmaster.subterranean_compass.found"), true);
        }, serverLevel.getServer());
        return InteractionResultHolder.consume(stack);
    }
}
