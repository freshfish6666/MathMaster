package com.freshfish.mathmaster.block;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.Vec3;

public final class HarmonicJukebox {
    private static final ResourceKey<JukeboxSong> FOURIER = ResourceKey.create(Registries.JUKEBOX_SONG,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fourier_decomposition"));

    private HarmonicJukebox() {}

    public static boolean isInput(ItemStack stack) {
        return stack.is(Items.ECHO_SHARD) && !stack.has(DataComponents.JUKEBOX_PLAYABLE);
    }

    public static boolean start(Level level, JukeboxBlockEntity jukebox, ItemStack stack, Player player) {
        if (level.isClientSide) return true;
        var song = level.registryAccess().lookupOrThrow(Registries.JUKEBOX_SONG).get(FOURIER);
        if (song.isEmpty()) return false;
        // Store the actual input so breaking or extracting from the jukebox returns it unchanged.
        jukebox.setTheItem(stack.consumeAndReturn(1, player));
        jukebox.getSongPlayer().play(level, song.get());
        return true;
    }

    public static void restore(JukeboxBlockEntity jukebox, HolderLookup.Provider registries, long elapsed) {
        if (!isInput(jukebox.getTheItem())) return;
        registries.lookupOrThrow(Registries.JUKEBOX_SONG).get(FOURIER).ifPresent(song ->
                jukebox.getSongPlayer().setSongWithoutPlaying(song, Math.clamp(elapsed, 0, song.value().lengthInTicks())));
    }

    public static boolean finishIfReady(ServerLevel level, JukeboxBlockEntity jukebox) {
        if (!isInput(jukebox.getTheItem())) return false;
        var player = jukebox.getSongPlayer();
        var song = player.getSong();
        if (song == null || player.getTicksSinceSongStarted() < song.lengthInTicks()) return false;

        Vec3 position = Vec3.atBottomCenterOf(jukebox.getBlockPos()).add(0, 1.05, 0);
        var crystal = new ItemEntity(level, position.x, position.y, position.z, ModItems.HARMONIC_CORE.get().getDefaultInstance(),
                0, .18, 0);
        crystal.setDefaultPickUpDelay();
        // Keep the input and retry if an entity-join listener rejects the output.
        if (level.addFreshEntity(crystal)) jukebox.removeTheItem();
        return true;
    }
}
