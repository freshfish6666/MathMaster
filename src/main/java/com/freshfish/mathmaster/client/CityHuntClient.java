package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.network.CityHuntStatePayload;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class CityHuntClient {
    private static LocalPlayer owner;
    private static CityHuntStatePayload state;

    private CityHuntClient() {}

    public static void accept(CityHuntStatePayload update) {
        owner = Minecraft.getInstance().player;
        state = update;
    }

    private static boolean inside() {
        var mc = Minecraft.getInstance();
        return state != null && owner != null && mc.player == owner && mc.level == owner.level()
                && owner.level().dimension().equals(DigitalDimension.LEVEL) && owner.isAlive()
                && !owner.isCreative() && !owner.isSpectator() && !CityHuskCinematic.active()
                && FractalCityLayout.containsCity(state.city(), owner.blockPosition());
    }

    public static boolean hunting() {
        return inside() && state.hunting();
    }

    static List<BlockPos> gold() {
        return inside() ? state.gold() : List.of();
    }

    @SubscribeEvent
    public static void respawn(ClientPlayerNetworkEvent.Clone event) {
        owner = null;
        state = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        owner = null;
        state = null;
    }
}
