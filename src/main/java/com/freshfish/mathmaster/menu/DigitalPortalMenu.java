package com.freshfish.mathmaster.menu;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.init.ModMenuTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The server keeps the touched gate. The client can only confirm its current menu or close it. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class DigitalPortalMenu extends AbstractContainerMenu {
    public static final int ENTER = 0;
    private static final int WAIT_TICKS = 200;
    // ChunkMap.prepareTickingChunk needs the centre and its eight FULL neighbours before sending it.
    private static final int ARRIVAL_RADIUS = 1;
    private static final TicketType<Integer> ARRIVAL_TICKET = TicketType.create(
            MathMaster.MODID + ":digital_arrival", Integer::compareTo, WAIT_TICKS + 20);
    private final ContainerLevelAccess gate;
    private ServerLevel destination;
    private long deadline = -1;

    public DigitalPortalMenu(int id, Inventory inventory) {
        this(id, ContainerLevelAccess.NULL);
    }

    public DigitalPortalMenu(int id, ContainerLevelAccess gate) {
        super(ModMenuTypes.DIGITAL_PORTAL.get(), id);
        this.gate = gate;
    }

    @Override public boolean stillValid(Player player) {
        if (!(player instanceof ServerPlayer)) return true;
        // A thin portal can be crossed by inertia while the prompt is opening.
        return gate.evaluate((level, pos) -> player.level() == level
                && !level.dimension().equals(DigitalDimension.LEVEL)
                && player.isAlive() && !player.isSpectator() && player.getData(ModAttachments.FOUR_POWER)
                && pos.closerToCenterThan(player.position(), 4.0)
                && level.getBlockState(pos).is(ModBlocks.DIGITAL_PORTAL.get()), false);
    }

    public void preload(ServerPlayer player) {
        destination = player.server.getLevel(DigitalDimension.LEVEL);
        if (destination != null) {
            destination.getChunkSource().addRegionTicket(ARRIVAL_TICKET, DigitalDimension.ARRIVAL_CHUNK, ARRIVAL_RADIUS, player.getId());
        }
    }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (action != ENTER || deadline >= 0 || !(player instanceof ServerPlayer server)
                || server.containerMenu != this || !stillValid(server)) return false;
        preload(server); // The original ticket may have expired while the player read the prompt.
        deadline = server.level().getGameTime() + WAIT_TICKS;
        tryEnter(server, true);
        return true;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof DigitalPortalMenu menu && menu.deadline >= 0) {
                if (player.hasDisconnected() || !player.connection.isAcceptingMessages() || !menu.stillValid(player)) {
                    player.closeContainer();
                } else {
                    menu.tryEnter(player, false);
                }
            }
        }
    }

    private void tryEnter(ServerPlayer player, boolean onClick) {
        if (destination == null || player.level().getGameTime() >= deadline) {
            player.closeContainer();
            player.displayClientMessage(Component.translatable("message.mathmaster.digital_portal.unavailable"), true);
            return;
        }
        // Preserve immediate entry into an already loaded chunk. On a cold start keep Cancel
        // available until the centre can be sent, without synchronously waiting on a future.
        var pos = DigitalDimension.ARRIVAL_CHUNK;
        var source = destination.getChunkSource();
        var chunk = onClick ? source.getChunkNow(pos.x, pos.z) : source.chunkMap.getChunkToSend(pos.toLong());
        if (chunk == null) return;
        var level = destination;
        player.closeContainer();
        DigitalDimension.enter(player, level, chunk);
    }

    @Override public void removed(Player player) {
        if (destination != null) {
            destination.getChunkSource().removeRegionTicket(ARRIVAL_TICKET, DigitalDimension.ARRIVAL_CHUNK, ARRIVAL_RADIUS, player.getId());
            destination = null;
        }
        super.removed(player);
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }
}
