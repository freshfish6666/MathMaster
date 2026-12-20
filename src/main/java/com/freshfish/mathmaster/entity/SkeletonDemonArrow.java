package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Ordinary arrow flight/save format, with an identifiable type for speed-independent impact damage. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class SkeletonDemonArrow extends AbstractArrow {
    public SkeletonDemonArrow(EntityType<? extends SkeletonDemonArrow> type, Level level) { super(type, level); }
    public SkeletonDemonArrow(Level level, LivingEntity owner, ItemStack bow) {
        super(ModEntities.SKELETON_DEMON_ARROW.get(), owner, level, new ItemStack(Items.ARROW), bow);
        pickup = Pickup.DISALLOWED;
    }
    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(Items.ARROW); }
    @Override protected boolean canHitEntity(Entity target) {
        // Skip before impact, so the arrow keeps flying rather than rebounding or disappearing.
        // The registered projectile type also preserves this rule after its owner unloads.
        return !(target instanceof AlgebraCondemnedEntity) && super.canHitEntity(target);
    }

    public static float damage(Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> 0F;
            case EASY -> SkeletonDemonEntity.NORMAL_ARROW_DAMAGE / 2F + 1F;
            case NORMAL -> SkeletonDemonEntity.NORMAL_ARROW_DAMAGE;
            case HARD -> 10F;
        };
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onImpactDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide || !event.getSource().is(DamageTypes.ARROW)
                || !(event.getSource().getDirectEntity() instanceof SkeletonDemonArrow)
                || event.getAmount() <= 0F || !Float.isFinite(event.getAmount())) return;
        // Player.hurt has already scaled vanilla arrow damage. Normalize once, before Shannon,
        // shields, armor and invulnerability checks; never bypass or replace Entity.hurt.
        event.setAmount(damage(event.getEntity().level().getDifficulty()));
    }
}
