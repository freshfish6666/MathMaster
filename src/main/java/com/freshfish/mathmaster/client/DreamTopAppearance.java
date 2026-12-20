package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.dimension.ZenosDream;
import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** Two native sprites: world-based selection without item NBT or a packet. */
public final class DreamTopAppearance {
    private DreamTopAppearance() {}
    public static boolean spinning(Level level) { return level!=null&&spinningIn(level.dimension()); }
    public static boolean spinningIn(net.minecraft.resources.ResourceKey<Level> dimension) { return ZenosDream.LEVEL.equals(dimension); }
    public static void register() {
        ItemProperties.register(ModItems.DREAM_TOP.get(),ResourceLocation.fromNamespaceAndPath("mathmaster","in_dream"),
                (stack,level,entity,seed)->spinning(entity!=null?entity.level():level!=null?level:Minecraft.getInstance().level)?1:0);
    }
}
