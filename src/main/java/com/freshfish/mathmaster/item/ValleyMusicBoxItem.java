package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.dimension.ValleyMusicBoxes;
import com.freshfish.mathmaster.init.ModDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class ValleyMusicBoxItem extends Item {
    private static final String TOOLTIP = "tooltip.mathmaster.music_box.";
    private static final String[] VOICES = {"even", "triangular", "fibonacci"};
    private static final ChatFormatting[] COLORS = {ChatFormatting.GREEN, ChatFormatting.GOLD, ChatFormatting.LIGHT_PURPLE};
    private final int voice;

    public ValleyMusicBoxItem(Properties properties, int voice) {
        super(properties);
        this.voice = voice;
    }

    public int voice() { return voice; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(TOOLTIP + VOICES[voice]).withStyle(COLORS[voice]));
        lines.add(Component.translatable(TOOLTIP + "cycle").withStyle(ChatFormatting.GRAY));
        Long start = stack.get(ModDataComponents.MUSIC_BOX_START.get());
        if (start == null || context.level() == null) return;
        long elapsed = context.level().getGameTime() - start;
        if (elapsed < 0 || elapsed >= ValleyMusicBoxes.CYCLE) return;
        boolean playing = elapsed < ValleyMusicBoxes.DURATION;
        long left = (playing ? ValleyMusicBoxes.DURATION : ValleyMusicBoxes.CYCLE) - elapsed;
        lines.add(Component.translatable(TOOLTIP + (playing ? "playing" : "cooling"), (left + 19) / 20)
                .withStyle(playing ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
    }
}
