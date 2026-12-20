package com.freshfish.mathmaster.network;
import com.freshfish.mathmaster.MathMaster;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
/** One independent boolean: arm finish fade before travel, or cancel it when protected travel fails. */
public record ZenosDreamExitMusicPayload(boolean exiting) implements CustomPacketPayload {
    public static final Type<ZenosDreamExitMusicPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,"zenos_dream_exit_music"));
    public static final StreamCodec<RegistryFriendlyByteBuf,ZenosDreamExitMusicPayload> STREAM_CODEC=StreamCodec.of(
            (buf,payload)->buf.writeBoolean(payload.exiting),buf->new ZenosDreamExitMusicPayload(buf.readBoolean()));
    private static volatile Consumer<ZenosDreamExitMusicPayload> handler=payload->{};
    public static void setClientHandler(Consumer<ZenosDreamExitMusicPayload> value){handler=Objects.requireNonNull(value);}
    public static void register(RegisterPayloadHandlersEvent event){event.registrar("1").playToClient(TYPE,STREAM_CODEC,(payload,context)->context.enqueueWork(()->handler.accept(payload)));}
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
