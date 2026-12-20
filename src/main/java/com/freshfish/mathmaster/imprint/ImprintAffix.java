package com.freshfish.mathmaster.imprint;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

import java.util.List;
import java.util.function.Supplier;

public enum ImprintAffix implements StringRepresentable {
    ATTACK_DAMAGE("attack_damage", 0.5, () -> Attributes.ATTACK_DAMAGE),
    ATTACK_SPEED("attack_speed", 0.05, () -> Attributes.ATTACK_SPEED),
    ARMOR("armor", 0.5, () -> Attributes.ARMOR),
    ARMOR_TOUGHNESS("armor_toughness", 0.25, () -> Attributes.ARMOR_TOUGHNESS),
    KNOCKBACK_RESISTANCE("knockback_resistance", 0.02, () -> Attributes.KNOCKBACK_RESISTANCE),
    MAX_HEALTH("max_health", 1, () -> Attributes.MAX_HEALTH),
    MOVEMENT_SPEED("movement_speed", 0.04, () -> Attributes.MOVEMENT_SPEED),
    SAFE_FALL_DISTANCE("safe_fall_distance", 0.5, () -> Attributes.SAFE_FALL_DISTANCE),
    INSIGHT_WEAKNESS("insight_weakness", 0.5, null),
    POLLUTION_TOLERANCE("pollution_tolerance", 0.05, null),
    AXIOM_GUARD("axiom_guard", 2, null);

    public static final StringRepresentable.EnumCodec<ImprintAffix> CODEC = StringRepresentable.fromEnum(ImprintAffix::values);
    public static final int MAX_POOL_SIZE = 6;

    private static final List<ImprintAffix> WEAPON = List.of(ATTACK_DAMAGE, ATTACK_SPEED, INSIGHT_WEAKNESS);
    private static final List<ImprintAffix> HELMET = List.of(ARMOR, ARMOR_TOUGHNESS, KNOCKBACK_RESISTANCE, MAX_HEALTH, POLLUTION_TOLERANCE);
    private static final List<ImprintAffix> CHESTPLATE = List.of(ARMOR, ARMOR_TOUGHNESS, KNOCKBACK_RESISTANCE, MAX_HEALTH, AXIOM_GUARD);
    private static final List<ImprintAffix> LEGGINGS = List.of(ARMOR, ARMOR_TOUGHNESS, KNOCKBACK_RESISTANCE, MAX_HEALTH);
    private static final List<ImprintAffix> BOOTS = List.of(ARMOR, ARMOR_TOUGHNESS, KNOCKBACK_RESISTANCE, MAX_HEALTH, MOVEMENT_SPEED, SAFE_FALL_DISTANCE);

    private final String key;
    private final double baseline;
    private final Supplier<Holder<Attribute>> attribute;

    ImprintAffix(String key, double baseline, Supplier<Holder<Attribute>> attribute) {
        this.key = key;
        this.baseline = baseline;
        this.attribute = attribute;
    }

    @Override
    public String getSerializedName() { return key; }
    public Component label() { return Component.translatable("imprint.mathmaster.affix." + key); }
    public double value(int multiplier) { return baseline * multiplier; }
    public boolean isAttribute() { return attribute != null; }
    public Holder<Attribute> attribute() { return attribute.get(); }

    public AttributeModifier.Operation operation() {
        return this == MOVEMENT_SPEED ? AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL : AttributeModifier.Operation.ADD_VALUE;
    }

    public Component valueLabel(int multiplier) {
        boolean percentage = this == MOVEMENT_SPEED || this == KNOCKBACK_RESISTANCE || this == POLLUTION_TOLERANCE;
        var value = java.math.BigDecimal.valueOf(baseline * (percentage ? 100 : 1))
                .multiply(java.math.BigDecimal.valueOf(multiplier)).stripTrailingZeros().toPlainString();
        String unit = this == KNOCKBACK_RESISTANCE ? "percentage_points"
                : percentage ? "percent" : this == SAFE_FALL_DISTANCE ? "blocks" : "points";
        return Component.translatable("imprint.mathmaster.value." + unit, value);
    }

    public static EquipmentSlot slot(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) return armor.getEquipmentSlot();
        if (stack.is(ItemTags.HEAD_ARMOR)) return EquipmentSlot.HEAD;
        if (stack.is(ItemTags.CHEST_ARMOR)) return EquipmentSlot.CHEST;
        if (stack.is(ItemTags.LEG_ARMOR)) return EquipmentSlot.LEGS;
        if (stack.is(ItemTags.FOOT_ARMOR)) return EquipmentSlot.FEET;
        if (stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES))
            return EquipmentSlot.MAINHAND;
        return null;
    }

    public static List<ImprintAffix> pool(ItemStack stack) {
        EquipmentSlot slot = slot(stack);
        if (slot == null) return List.of();
        return switch (slot) {
            case MAINHAND -> WEAPON;
            case HEAD -> HELMET;
            case CHEST -> CHESTPLATE;
            case LEGS -> LEGGINGS;
            case FEET -> BOOTS;
            default -> List.of();
        };
    }
}
