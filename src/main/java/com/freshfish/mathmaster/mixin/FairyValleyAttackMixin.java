package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.FairyValleyEcology;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
public abstract class FairyValleyAttackMixin {
    @WrapMethod(method = "attack")
    private void mathmaster$oneValleyRollPerSwing(Entity target, Operation<Void> original) {
        if ((Object) this instanceof ServerPlayer player && DigitalDimension.LEVEL.equals(player.level().dimension())) {
            FairyValleyEcology.withMeleeRoll(player, () -> original.call(target));
        } else original.call(target);
    }
}
