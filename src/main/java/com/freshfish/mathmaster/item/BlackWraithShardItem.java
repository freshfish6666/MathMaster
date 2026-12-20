package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.network.CityChestScanPayload;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import com.freshfish.mathmaster.worldgen.FractalCityRewards;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class BlackWraithShardItem extends Item {
    public static final int DURATION = 16 * 20;
    public static final int RADIUS = 36;
    private record Scan(long until, List<BlockPos> last) {}
    private static final Map<ServerPlayer, Scan> SCANS = new WeakHashMap<>();

    public BlackWraithShardItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer owner) {
            stack.consume(1, owner);
            owner.awardStat(Stats.ITEM_USED.get(this));
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 0.6F);
            if (level.dimension().equals(DigitalDimension.LEVEL)) {
                update(owner, level.getGameTime() + DURATION, null);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Scan scan = SCANS.get(player);
        if (scan == null) return;
        long now = player.level().getGameTime();
        if (now >= scan.until || !player.isAlive() || player.isSpectator()
                || !player.level().dimension().equals(DigitalDimension.LEVEL)) {
            SCANS.remove(player);
            if (!scan.last.isEmpty()) send(player, 0, List.of());
        } else if ((scan.until - now) % 4 == 0) {
            update(player, scan.until, scan.last);
        }
    }

    private static void update(ServerPlayer player, long until, List<BlockPos> previous) {
        var level = player.serverLevel();
        var positions = unopened(level, player.position());
        if (positions.equals(previous)) return;
        SCANS.put(player, new Scan(until, positions));
        send(player, (int) (until - level.getGameTime()), positions);
    }

    private static void send(ServerPlayer player, int ticks, List<BlockPos> positions) {
        if (player.connection != null && player.connection.hasChannel(CityChestScanPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new CityChestScanPayload(ticks, positions));
        }
    }

    public static List<BlockPos> unopened(ServerLevel level, Vec3 center) {
        if (!level.dimension().equals(DigitalDimension.LEVEL)) return List.of();
        var origin = FractalCityLayout.cityOrigin(new ChunkPos(BlockPos.containing(center)));
        // Never read inventory slots or isEmpty(): both would roll loot and consume the unopened marker.
        return FractalCityRewards.fixedChests(origin).stream().filter(pos -> {
            if (pos.distToCenterSqr(center) > RADIUS * RADIUS) return false;
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk != null && chunk.getBlockEntity(pos) instanceof ChestBlockEntity chest
                    && FractalCityRewards.isFixedTable(chest.getLootTable());
        }).toList();
    }
}
