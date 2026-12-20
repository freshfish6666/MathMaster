package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.item.SetItem;
import com.freshfish.mathmaster.menu.ZenosDreamExitMenu;
import com.freshfish.mathmaster.menu.ZenosDreamExitMenu.Result;
import com.freshfish.mathmaster.network.ZenosDreamExitMusicPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** A fixed three-piece course connected through the authored vanilla jigsaws, never random rotation. */
public final class ZenosDreamParkour {
    public static final BlockPos THIRD = new BlockPos(53, 0, 0), FOURTH = new BlockPos(99, 1, 0),
            FIFTH = new BlockPos(148, 1, 0), FINISH = new BlockPos(195, 7, 0);
    public static final int CHUNK_COUNT = 20;
    public static final double ACTIVATION_RADIUS = 2;
    private static final Rotation ROTATION = Rotation.COUNTERCLOCKWISE_90;
    private static final AABB FINISH_TOP = new AABB(FINISH.above()).contract(0, 0.99, 0);
    private ZenosDreamParkour() {}

    public static BlockPos checkpoint(int stage) {
        return switch (stage) { case 3 -> THIRD; case 4 -> FOURTH; case 5 -> FIFTH;
            default -> throw new IllegalArgumentException("Not a parkour checkpoint: " + stage); };
    }
    public static Vec3 feet(BlockPos block) { return Vec3.atBottomCenterOf(block.above()); }
    private static ResourceLocation id(int part) {
        return ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "trials/zenos_dream_parkour_0" + part);
    }
    private static StructureTemplate.StructureBlockInfo connector(PoolElementStructurePiece piece, ServerLevel level, String name) {
        return piece.getElement().getShuffledJigsawBlocks(level.getStructureManager(), piece.getPosition(),
                piece.getRotation(), RandomSource.create(0)).stream()
                .filter(info -> info.nbt() != null && name.equals(info.nbt().getString("name"))).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing parkour connector " + name));
    }

    static List<PoolElementStructurePiece> plan(ServerLevel level) {
        var pieces = new ArrayList<PoolElementStructurePiece>();
        var manager = level.getStructureManager();
        var pools = level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        BlockPos origin = THIRD.subtract(StructureTemplate.transform(new BlockPos(10, 0, 1), Mirror.NONE, ROTATION, BlockPos.ZERO));
        for (int part = 1; part <= 3; part++) {
            var pool = pools.get(id(part));
            if (pool == null || pool.size() != 1) throw new IllegalStateException("Expected one fixed parkour template: " + id(part));
            var element = pool.getRandomTemplate(RandomSource.create(0));
            if (element.getProjection() != StructureTemplatePool.Projection.RIGID) throw new IllegalStateException("Parkour must be rigid");
            if (part > 1) {
                final int segment = part;
                var out = connector(pieces.getLast(), level, "mathmaster:parkour_0" + (part - 1) + "_out");
                var in = element.getShuffledJigsawBlocks(manager, BlockPos.ZERO, ROTATION, RandomSource.create(0)).stream()
                        .filter(info -> ("mathmaster:parkour_0" + segment + "_in").equals(info.nbt().getString("name")))
                        .findFirst().orElseThrow(() -> new IllegalStateException("Missing parkour entrance"));
                if (!out.nbt().getString("pool").equals(id(part).toString()) || !JigsawBlock.canAttach(out, in))
                    throw new IllegalStateException("Parkour jigsaws do not match");
                origin = out.pos().relative(JigsawBlock.getFrontFacing(out.state())).subtract(in.pos());
            }
            var bounds = element.getBoundingBox(manager, origin, ROTATION);
            if ((bounds.minX() >> 4) < 3 || (bounds.maxX() >> 4) > 12 || (bounds.minZ() >> 4) < -1
                    || (bounds.maxZ() >> 4) > 0 || bounds.minY() < level.getMinBuildHeight()
                    || bounds.maxY() >= level.getMaxBuildHeight()) throw new IllegalStateException("Parkour exceeds its fixed placement bounds");
            pieces.add(new PoolElementStructurePiece(manager, element, origin, 0, ROTATION, bounds, LiquidSettings.IGNORE_WATERLOGGING));
        }
        var bedrocks = new ArrayList<BlockPos>();
        for (int i = 0; i < 3; i++) {
            var piece = pieces.get(i);
            bedrocks.addAll(manager.get(id(i + 1)).orElseThrow().filterBlocks(piece.getPosition(),
                    new StructurePlaceSettings().setRotation(ROTATION), Blocks.BEDROCK).stream().map(info -> info.pos()).toList());
        }
        if (!bedrocks.equals(List.of(THIRD, FOURTH, FIFTH, FINISH))) throw new IllegalStateException("Parkour bedrock anchors changed");
        return List.copyOf(pieces);
    }

    static void advance(ServerLevel level) {
        if (!ZenosDreamEncounterData.get(level).complete()) return;
        var data = ZenosDreamParkourData.get(level);
        if (!data.ready()) {
            // Fixed footprint chunks (3..12, -1..0). One chunk per loaded server tick; no permanent tickets.
            int cursor = data.placedChunks(), cx = 3 + cursor / 2, cz = -1 + cursor % 2;
            if (!ZenosDreamReset.chunkReady(level, cx, cz)) return;
            var box = new BoundingBox(cx * 16, level.getMinBuildHeight(), cz * 16, cx * 16 + 15, level.getMaxBuildHeight() - 1, cz * 16 + 15);
            var pieces = plan(level); // Validate every connector/anchor before modifying the world.
            level.getChunk(cx, cz);
            for (var piece : pieces) {
                if (!piece.getBoundingBox().intersects(box)) continue;
                if (!piece.getElement().place(level.getStructureManager(), level, level.structureManager(),
                        level.getChunkSource().getGenerator(), piece.getPosition(), piece.getPosition(), ROTATION,
                        box, RandomSource.create(0), LiquidSettings.IGNORE_WATERLOGGING, false)) return;
            }
            data.placedChunk();
        }
        if (data.ready()) {
            ZenosDreamProgress.get(level).activateParkour(3);
            ZenosDreamBlackFog.advance(level);
        }
    }

    static void playerTick(ServerPlayer player) {
        var dream = player.getServer().getLevel(ZenosDream.LEVEL);
        if (dream == null) return;
        if (!ZenosDream.isDream(player.level())) {
            if (player.isAlive() && !player.isRemoved()) deliver(player, ZenosDreamParkourData.get(dream));
            return;
        }
        if (!canPlayCourse(player)) return;
        var progress = ZenosDreamProgress.get(dream);
        for (int stage = 4; stage <= 5; stage++) {
            var block = checkpoint(stage);
            if (player.position().distanceToSqr(feet(block)) <= ACTIVATION_RADIUS * ACTIVATION_RADIUS
                    && dream.getBlockState(block).is(Blocks.BEDROCK))
                progress.activateParkour(stage);
        }
        if (!standingAtFinish(player)) return;
        var data = ZenosDreamParkourData.get(dream);
        if (!data.completed(player.getUUID())) {
            finishFirst(player, data);
        } else if (!(player.containerMenu instanceof ZenosDreamExitMenu)) {
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new ZenosDreamExitMenu(id, inventory),
                    Component.translatable("menu.mathmaster.zenos_dream_exit")));
        }
    }

    private static boolean canPlayCourse(ServerPlayer player) {
        return !ZenosDreamReset.busy() && ZenosDreamEncounter.eligible(player)
                && ZenosDreamEncounterData.get(player.serverLevel()).complete()
                && ZenosDreamParkourData.get(player.serverLevel()).ready();
    }

    private static boolean standingAtFinish(ServerPlayer player) {
        return player.onGround() && player.getOnPos().equals(FINISH)
                && FINISH_TOP.intersects(player.getBoundingBox())
                && player.serverLevel().getBlockState(FINISH).is(Blocks.BEDROCK);
    }

    public static boolean canChooseExit(ServerPlayer player) {
        return canPlayCourse(player) && standingAtFinish(player)
                && ZenosDreamParkourData.get(player.serverLevel()).completed(player.getUUID());
    }

    private static boolean returnFromFinish(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new ZenosDreamExitMusicPayload(true));
        if (!ZenosDream.leave(player)) {
            PacketDistributor.sendToPlayer(player, new ZenosDreamExitMusicPayload(false));
            return false;
        }
        MathAdvancements.award(player, "end/converge");
        return true;
    }

    private static void finishFirst(ServerPlayer player, ZenosDreamParkourData data) {
        if (returnFromFinish(player) && data.finish(player.getUUID())) {
            player.sendSystemMessage(Component.translatable("message.mathmaster.zenos_dream.finished"));
            if (!deliver(player, data)) player.displayClientMessage(Component.translatable("message.mathmaster.zenos_dream.reward_pending"), true);
        }
    }

    public static Result finishRepeat(ServerPlayer player, boolean exchange) {
        if (!canChooseExit(player)) return Result.RETURN_BLOCKED;
        if (!exchange) return returnFromFinish(player) ? Result.DONE : Result.RETURN_BLOCKED;

        var inventory = player.getInventory();
        var reward = SetItem.createParadox(1);
        var trade = findTrade(inventory, reward);
        if (trade.result() != Result.DONE) return trade.result();
        if (!returnFromFinish(player)) return Result.RETURN_BLOCKED;

        // Dimension callbacks can edit inventory. Check it again before committing both sides.
        trade = findTrade(inventory, reward);
        if (trade.result() != Result.DONE) {
            player.sendSystemMessage(Component.translatable("menu.mathmaster.zenos_dream_exit." + trade.result().key()));
            return Result.DONE;
        }
        inventory.getItem(trade.paymentSlot()).shrink(1);
        putReward(inventory, trade.rewardSlot(), reward);
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
        player.sendSystemMessage(Component.translatable("message.mathmaster.zenos_dream.exchanged"));
        return Result.DONE;
    }

    private static Trade findTrade(Inventory inventory, ItemStack reward) {
        int destination = rewardSlot(inventory, reward);
        boolean hasDiamond = false;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (!stack.is(Items.DIAMOND)) continue;
            hasDiamond = true;
            if (destination >= 0) return new Trade(Result.DONE, slot, destination);
            if (slot < inventory.items.size() && stack.getCount() == 1) return new Trade(Result.DONE, slot, slot);
        }
        return new Trade(hasDiamond ? Result.INVENTORY_FULL : Result.NO_DIAMOND, -1, -1);
    }

    private record Trade(Result result, int paymentSlot, int rewardSlot) {}

    private static boolean deliver(ServerPlayer player, ZenosDreamParkourData data) {
        if (!data.pending(player.getUUID())) return true;
        ItemStack reward = SetItem.createParadox(1);
        var inventory = player.getInventory();
        int destination = rewardSlot(inventory, reward);
        if (destination < 0) return false;
        putReward(inventory, destination, reward);
        data.delivered(player.getUUID());
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    private static int rewardSlot(Inventory inventory, ItemStack reward) {
        int empty = -1;
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            var existing = inventory.getItem(slot);
            if (existing.isEmpty()) {
                if (empty < 0) empty = slot;
            } else if (ItemStack.isSameItemSameComponents(existing, reward)
                    && existing.getCount() < existing.getMaxStackSize()) return slot;
        }
        return empty;
    }

    private static void putReward(Inventory inventory, int slot, ItemStack reward) {
        var existing = inventory.getItem(slot);
        if (existing.isEmpty()) inventory.setItem(slot, reward);
        else existing.grow(1);
    }
}
