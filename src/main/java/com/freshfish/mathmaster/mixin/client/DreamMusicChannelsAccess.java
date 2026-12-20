package com.freshfish.mathmaster.mixin.client;
import java.util.Set;
import net.minecraft.client.sounds.ChannelAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(ChannelAccess.class)
public interface DreamMusicChannelsAccess {
    @Accessor("channels") Set<ChannelAccess.ChannelHandle> mathmaster$channels();
}
