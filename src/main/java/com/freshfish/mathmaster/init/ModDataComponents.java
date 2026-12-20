package com.freshfish.mathmaster.init;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.imprint.EquipmentImprint;
import com.mojang.serialization.Codec;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MathMaster.MODID);

    public static final Supplier<DataComponentType<EquipmentImprint>> EQUIPMENT_IMPRINT =
            COMPONENTS.register("equipment_imprint", () -> DataComponentType.<EquipmentImprint>builder()
                    .persistent(EquipmentImprint.CODEC).build());

    public static final Supplier<DataComponentType<GlobalPos>> RETURN_POINT =
            COMPONENTS.register("hourglass_return_point", () -> DataComponentType.<GlobalPos>builder()
                    .persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());

    public static final Supplier<DataComponentType<Long>> MUSIC_BOX_START =
            COMPONENTS.register("music_box_start", () -> DataComponentType.<Long>builder()
                    .persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());

    private ModDataComponents() {}
}
