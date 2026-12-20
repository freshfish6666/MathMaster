package com.freshfish.mathmaster.init;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.item.MathBookItem;
import com.freshfish.mathmaster.item.CanardJetSpawnEggItem;
import com.freshfish.mathmaster.item.LingxuMirrorItem;
import com.freshfish.mathmaster.item.GraduationCapItem;
import com.freshfish.mathmaster.item.StudyNoteItem;
import com.freshfish.mathmaster.item.AxiomCaseItem;
import com.freshfish.mathmaster.item.PrimeCoreItem;
import com.freshfish.mathmaster.item.PrimeArmorItem;
import com.freshfish.mathmaster.item.EmptySetItem;
import com.freshfish.mathmaster.item.ValleyMusicBoxItem;
import com.freshfish.mathmaster.item.FairyValleyTeaItem;
import com.freshfish.mathmaster.item.BlackWraithShardItem;
import com.freshfish.mathmaster.item.DisposableCameraItem;
import com.freshfish.mathmaster.item.QChainItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SmithingTemplateItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;

import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, MathMaster.MODID);

    public static final Supplier<Item> DIGITALLY_POLLUTED_WATER_BUCKET =
            ITEMS.register("digitally_polluted_water_bucket", () -> new BucketItem(
                    ModFluids.DIGITALLY_POLLUTED_WATER.get(), new Item.Properties()
                    .craftRemainder(Items.BUCKET).stacksTo(1)));

    public static final Supplier<Item> ADVANCED_MATH_WORKBOOK =
            ITEMS.register("advanced_math_workbook",
                    () -> new MathBookItem(
                            new Item.Properties(),
                            20,
                            0x2E7D32,
                            "description.mathmaster.advanced_math_workbook",
                            "verse.mathmaster.advanced_math_workbook"
                    ));

    public static final Supplier<Item> ELEMENTARY_GRADE_2_MATH =
            ITEMS.register("elementary_grade_2_math",
                    () -> new MathBookItem(
                            new Item.Properties(),
                            1,
                            0x64B5F6,
                            "description.mathmaster.elementary_grade_2_math",
                            "verse.mathmaster.elementary_grade_2_math",
                            "hint.mathmaster.elementary_grade_2_math"
                    ));

    public static final Supplier<Item> JUNIOR_HIGH_MATH =
            ITEMS.register("junior_high_math",
                    () -> new MathBookItem(
                            new Item.Properties(),
                            5,
                            0xFF9800,
                            "description.mathmaster.junior_high_math",
                            "verse.mathmaster.junior_high_math"
                    ));

    public static final Supplier<Item> SENIOR_HIGH_MATH =
            ITEMS.register("senior_high_math",
                    () -> new MathBookItem(
                            new Item.Properties(),
                            10,
                            0x673AB7,
                            "description.mathmaster.senior_high_math",
                            "verse.mathmaster.senior_high_math"
                    ));

    public static final Supplier<Item> MILLENNIUM_PROBLEMS_MATH =
            ITEMS.register("millennium_problems_math",
                    () -> new MathBookItem(
                            new Item.Properties(),
                            30,
                            0xC62828,
                            "description.mathmaster.millennium_problems_math",
                            "verse.mathmaster.millennium_problems_math"
                    ));

    public static final Supplier<Item> ADVANCED_MATH_STUDY_NOTE =
            ITEMS.register("advanced_math_study_note",
                    () -> new StudyNoteItem(new Item.Properties()));

    public static final Supplier<Item> GRADE_2_MATH_STUDY_NOTE =
            ITEMS.register("grade_2_math_study_note",
                    () -> new StudyNoteItem(new Item.Properties()));

    public static final Supplier<Item> JUNIOR_HIGH_MATH_STUDY_NOTE =
            ITEMS.register("junior_high_math_study_note",
                    () -> new StudyNoteItem(new Item.Properties()));

    public static final Supplier<Item> SENIOR_HIGH_MATH_STUDY_NOTE =
            ITEMS.register("senior_high_math_study_note",
                    () -> new StudyNoteItem(new Item.Properties()));

    public static final Supplier<Item> MILLENNIUM_PROBLEMS_STUDY_NOTE =
            ITEMS.register("millennium_problems_study_note",
                    () -> new StudyNoteItem(new Item.Properties()));

    public static final Supplier<Item> THREE_CAT_MILK_POWDER =
            ITEMS.register("three_cat_milk_powder",
                    () -> new Item(new Item.Properties().food(
                            new FoodProperties.Builder()
                                    .nutrition(3)
                                    .saturationModifier(0.6F)
                                    .alwaysEdible()
                                    .build()
                    )));

    public static final Supplier<Item> LINGXU_INGOT =
            ITEMS.register("lingxu_ingot",
                    () -> new Item(new Item.Properties()));

    public static final Supplier<Item> LINGXU_NUGGET =
            ITEMS.register("lingxu_nugget",
                    () -> new Item(new Item.Properties()));

    public static final Supplier<Item> PRIME_INGOT =
            ITEMS.register("prime_ingot",
                    () -> new Item(new Item.Properties()));

    public static final Supplier<Item> PRIME_NUGGET =
            ITEMS.register("prime_nugget",
                    () -> new Item(new Item.Properties()));

    public static final Supplier<Item> CORONA_SHARD =
            ITEMS.register("corona_shard",
                    () -> new Item(new Item.Properties()));

    public static final Supplier<Item> CORONA_CRYSTAL = ITEMS.register("corona_crystal",
            () -> new Item(new Item.Properties().component(DataComponents.LORE, new ItemLore(List.of(
                    Component.translatable("tooltip.mathmaster.corona_crystal.light").withStyle(ChatFormatting.GOLD),
                    Component.translatable("tooltip.mathmaster.corona_crystal.fire").withStyle(ChatFormatting.GRAY))))));

    public static final Supplier<Item> DREAM_TOP = ITEMS.register("dream_top", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final Supplier<Item> REFUTATION_SHIELD = ITEMS.register("refutation_shield",
            () -> new com.freshfish.mathmaster.item.RefutationShieldItem(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final Supplier<Item> PRIME_PISTOL = ITEMS.register("prime_pistol",
            () -> new com.freshfish.mathmaster.item.PrimePistolItem(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final Supplier<Item> PRIME_BLOCK =
            ITEMS.register("prime_block",
                    () -> new BlockItem(ModBlocks.PRIME_BLOCK.get(), new Item.Properties().fireResistant()));

    public static final Supplier<Item> WELL_GILT = ITEMS.register("well_gilt",
            () -> new BlockItem(ModBlocks.WELL_GILT.get(), new Item.Properties()));

    public static final Supplier<Item> PRIME_CORE =
            ITEMS.register("prime_core",
                    () -> new PrimeCoreItem(new Item.Properties()));

    public static final Supplier<Item> SET =
            ITEMS.register("set",
                    () -> new com.freshfish.mathmaster.item.SetItem(new Item.Properties()));

    public static final Supplier<Item> EMPTY_SET =
            ITEMS.register("empty_set",
                    () -> new EmptySetItem(new Item.Properties()));

    public static final Supplier<Item> PARADOX_EMBLEM = ITEMS.register("paradox_emblem",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant()));

    public static final Supplier<Item> LINGXU_BLOCK =
            ITEMS.register("lingxu_block",
                    () -> new BlockItem(ModBlocks.LINGXU_BLOCK.get(), new Item.Properties().fireResistant()));

    public static final Supplier<Item> DIGITAL_PORTAL_FRAME = ITEMS.register("digital_portal_frame",
            () -> new BlockItem(ModBlocks.DIGITAL_PORTAL_FRAME.get(), new Item.Properties()));
    public static final Supplier<Item> FAIRY_VALLEY_BOOKMARK = ITEMS.register("fairy_valley_bookmark",
            () -> new com.freshfish.mathmaster.item.FairyValleyBookmarkItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> SUBTERRANEAN_COMPASS = ITEMS.register("subterranean_compass",
            () -> new com.freshfish.mathmaster.item.SubterraneanCompassItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
                    .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mathmaster.subterranean_compass")
                            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC))))));
    public static final Supplier<Item> RETURNING_HOURGLASS = ITEMS.register("returning_hourglass",
            () -> new com.freshfish.mathmaster.item.ReturningHourglassItem(new Item.Properties().rarity(Rarity.EPIC)));
    public static final Supplier<Item> CELESTIAL_DIAL = ITEMS.register("celestial_dial",
            () -> new com.freshfish.mathmaster.item.CelestialDialItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final Supplier<Item> FAIRY_VALLEY_TRUNK = ITEMS.register("fairy_valley_trunk",
            () -> new BlockItem(ModBlocks.FAIRY_VALLEY_TRUNK.get(), new Item.Properties()));
    public static final Supplier<Item> FAIRY_VALLEY_PLANKS = ITEMS.register("fairy_valley_planks",
            () -> new BlockItem(ModBlocks.FAIRY_VALLEY_PLANKS.get(), new Item.Properties()));
    public static final Supplier<Item> FAIRY_VALLEY_STICK = ITEMS.register("fairy_valley_stick",
            () -> new Item(new Item.Properties()));
    public static final Supplier<Item> FAIRY_VALLEY_FRUIT = ITEMS.register("fairy_valley_fruit",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(3).saturationModifier(0.3F).build())));
    public static final Supplier<Item> FAIRY_VALLEY_TEA = ITEMS.register("fairy_valley_tea",
            () -> new FairyValleyTeaItem(new Item.Properties().stacksTo(16)));
    public static final Supplier<Item> PALINDROME_GUMMY = ITEMS.register("palindrome_gummy",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(6).saturationModifier(0.6F)
                    .effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1), 0.2F).build())
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("tooltip.mathmaster.palindrome_gummy.effect").withStyle(ChatFormatting.AQUA),
                            Component.translatable("tooltip.mathmaster.palindrome_gummy.lore").withStyle(ChatFormatting.GRAY))))));
    public static final Supplier<Item> MECHANICAL_HEART = ITEMS.register("mechanical_heart",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("tooltip.mathmaster.mechanical_heart.trigger").withStyle(ChatFormatting.GOLD),
                            Component.translatable("tooltip.mathmaster.mechanical_heart.effect").withStyle(ChatFormatting.GRAY),
                            Component.translatable("tooltip.mathmaster.mechanical_heart.cooldown").withStyle(ChatFormatting.GRAY))))));
    public static final Supplier<Item> FLOWER_MASK = ITEMS.register("flower_mask",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("tooltip.mathmaster.flower_mask.tier1").withStyle(ChatFormatting.YELLOW),
                            Component.translatable("tooltip.mathmaster.flower_mask.tier2").withStyle(ChatFormatting.GOLD),
                            Component.translatable("tooltip.mathmaster.flower_mask.tier3").withStyle(ChatFormatting.RED))))));
    public static final Supplier<Item> Q_CHAIN = ITEMS.register("q_chain", QChainItem::new);
    public static final Supplier<Item> TENTH_SLOT = ITEMS.register("tenth_slot",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("tooltip.mathmaster.tenth_slot.echo").withStyle(ChatFormatting.GOLD),
                            Component.translatable("tooltip.mathmaster.tenth_slot.attack").withStyle(ChatFormatting.AQUA),
                            Component.translatable("tooltip.mathmaster.tenth_slot.charge").withStyle(ChatFormatting.GRAY),
                            Component.translatable("tooltip.mathmaster.tenth_slot.damage").withStyle(ChatFormatting.GRAY),
                            Component.translatable("tooltip.mathmaster.tenth_slot.memory").withStyle(ChatFormatting.DARK_GRAY))))));
    public static final Supplier<Item> MANNEQUIN_JOINT = ITEMS.register("mannequin_joint",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("tooltip.mathmaster.mannequin_joint.still").withStyle(ChatFormatting.GOLD),
                            Component.translatable("tooltip.mathmaster.mannequin_joint.sight").withStyle(ChatFormatting.AQUA),
                            Component.translatable("tooltip.mathmaster.mannequin_joint.cancel").withStyle(ChatFormatting.GRAY))))));
    public static final Supplier<Item> BLACK_WRAITH_SHARD = ITEMS.register("black_wraith_shard",
            () -> new BlackWraithShardItem(new Item.Properties().rarity(Rarity.UNCOMMON)
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("tooltip.mathmaster.black_wraith_shard.scan").withStyle(ChatFormatting.AQUA),
                            Component.translatable("tooltip.mathmaster.black_wraith_shard.duration").withStyle(ChatFormatting.GRAY))))));
    public static final Supplier<Item> DISPOSABLE_CAMERA = ITEMS.register("disposable_camera",
            () -> new DisposableCameraItem(new Item.Properties().durability(9).rarity(Rarity.RARE)
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("tooltip.mathmaster.disposable_camera.flash").withStyle(ChatFormatting.GOLD),
                            Component.translatable("tooltip.mathmaster.disposable_camera.stun").withStyle(ChatFormatting.AQUA),
                            Component.translatable("tooltip.mathmaster.disposable_camera.husk").withStyle(ChatFormatting.GRAY),
                            Component.translatable("tooltip.mathmaster.disposable_camera.precise").withStyle(ChatFormatting.GRAY),
                            Component.translatable("tooltip.mathmaster.disposable_camera.film").withStyle(ChatFormatting.GRAY))))));
    private static final List<Supplier<Item>> PHOTO_FRAGMENTS = IntStream.rangeClosed(1, 9)
            .<Supplier<Item>>mapToObj(number -> ITEMS.register("photo_fragment_" + number,
                    () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)
                            .component(DataComponents.LORE, new ItemLore(List.of(
                                    Component.translatable("tooltip.mathmaster.photo_fragment").withStyle(ChatFormatting.GRAY)))))))
            .toList();

    public static Item photoFragment(int number) {
        return PHOTO_FRAGMENTS.get(number - 1).get();
    }

    public static final Supplier<Item> OLD_GROUP_PHOTO = ITEMS.register("old_group_photo",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("tooltip.mathmaster.old_group_photo.parabola",
                                    Component.keybind("key.jump")).withStyle(ChatFormatting.GOLD),
                            Component.translatable("tooltip.mathmaster.old_group_photo.tangent",
                                    Component.keybind("key.mathmaster.photo_dash")).withStyle(ChatFormatting.AQUA),
                            Component.translatable("tooltip.mathmaster.old_group_photo.recovery").withStyle(ChatFormatting.GRAY))))));
    public static final Supplier<Item> LUOSHU_DEVELOPING_TABLE = ITEMS.register("luoshu_developing_table",
            () -> new BlockItem(ModBlocks.LUOSHU_DEVELOPING_TABLE.get(), new Item.Properties()));
    public static final Supplier<Item> EVEN_MUSIC_BOX = ITEMS.register("even_music_box",
            () -> new ValleyMusicBoxItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), 0));
    public static final Supplier<Item> TRIANGULAR_MUSIC_BOX = ITEMS.register("triangular_music_box",
            () -> new ValleyMusicBoxItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), 1));
    public static final Supplier<Item> FIBONACCI_MUSIC_BOX = ITEMS.register("fibonacci_music_box",
            () -> new ValleyMusicBoxItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), 2));
    public static final Supplier<Item> FAIRY_VALLEY_SAPLING = ITEMS.register("fairy_valley_sapling",
            () -> new BlockItem(ModBlocks.FAIRY_VALLEY_SAPLING.get(), new Item.Properties()));
    public static final Supplier<Item> FAIRY_VALLEY_CROWN = ITEMS.register("fairy_valley_crown",
            () -> new BlockItem(ModBlocks.FAIRY_VALLEY_CROWN.get(), new Item.Properties()));
    public static final Supplier<Item> FAIRY_VALLEY_BLOOM = ITEMS.register("fairy_valley_bloom",
            () -> new BlockItem(ModBlocks.FAIRY_VALLEY_BLOOM.get(), new Item.Properties()));
    public static final Supplier<Item> FAIRY_VALLEY_BELL = ITEMS.register("fairy_valley_bell",
            () -> new BlockItem(ModBlocks.FAIRY_VALLEY_BELL.get(), new Item.Properties()));
    public static final Supplier<Item> FAIRY_VALLEY_FERN = ITEMS.register("fairy_valley_fern",
            () -> new BlockItem(ModBlocks.FAIRY_VALLEY_FERN.get(), new Item.Properties()));

    public static final Supplier<Item> AXIOM_DEDUCTION_TABLE =
            ITEMS.register("axiom_deduction_table",
                    () -> new BlockItem(ModBlocks.AXIOM_DEDUCTION_TABLE.get(), new Item.Properties()));

    public static final Supplier<Item> DISTRIBUTION_IMPRINTER =
            ITEMS.register("distribution_imprinter",
                    () -> new BlockItem(ModBlocks.DISTRIBUTION_IMPRINTER.get(), new Item.Properties()));

    public static final Supplier<Item> PROBABILITY_CORE =
            ITEMS.register("probability_core", () -> new Item(new Item.Properties()));

    public static final Supplier<Item> DIGITALLY_CORRUPTED_BLOCK =
            ITEMS.register("digitally_corrupted_block",
                    () -> new BlockItem(ModBlocks.DIGITALLY_CORRUPTED_BLOCK.get(), new Item.Properties()));

    public static final Supplier<Item> DIGITALLY_POLLUTED_END_STONE = ITEMS.register("digitally_polluted_end_stone",
            () -> new BlockItem(ModBlocks.DIGITALLY_POLLUTED_END_STONE.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_PLANKS =
            ITEMS.register("collatz_planks", () -> new BlockItem(ModBlocks.COLLATZ_PLANKS.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_SLAB =
            ITEMS.register("collatz_slab", () -> new BlockItem(ModBlocks.COLLATZ_SLAB.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_STAIRS =
            ITEMS.register("collatz_stairs", () -> new BlockItem(ModBlocks.COLLATZ_STAIRS.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_FENCE =
            ITEMS.register("collatz_fence", () -> new BlockItem(ModBlocks.COLLATZ_FENCE.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_FENCE_GATE =
            ITEMS.register("collatz_fence_gate", () -> new BlockItem(ModBlocks.COLLATZ_FENCE_GATE.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_DOOR =
            ITEMS.register("collatz_door", () -> new BlockItem(ModBlocks.COLLATZ_DOOR.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_TRAPDOOR =
            ITEMS.register("collatz_trapdoor", () -> new BlockItem(ModBlocks.COLLATZ_TRAPDOOR.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_BUTTON =
            ITEMS.register("collatz_button", () -> new BlockItem(ModBlocks.COLLATZ_BUTTON.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_PRESSURE_PLATE =
            ITEMS.register("collatz_pressure_plate", () -> new BlockItem(ModBlocks.COLLATZ_PRESSURE_PLATE.get(), new Item.Properties()));

    public static final Supplier<Item> N_ALTAR =
            ITEMS.register("n_altar", () -> new BlockItem(ModBlocks.N_ALTAR.get(), new Item.Properties()));

    public static final Supplier<Item> Z_ALTAR = ITEMS.register("z_altar",
            () -> new com.freshfish.mathmaster.item.ZAltarBlockItem(ModBlocks.Z_ALTAR.get(), new Item.Properties()));

    public static final Supplier<Item> Q_ALTAR = ITEMS.register("q_altar",
            () -> new com.freshfish.mathmaster.item.QAltarBlockItem(ModBlocks.Q_ALTAR.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_FRUIT =
            ITEMS.register("collatz_fruit", () -> new Item(new Item.Properties()));

    public static final Supplier<Item> COLLATZ_SAPLING =
            ITEMS.register("collatz_sapling", () -> new BlockItem(ModBlocks.COLLATZ_SAPLING.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_ROOT =
            ITEMS.register("collatz_root", () -> new BlockItem(ModBlocks.COLLATZ_ROOT.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_LOG =
            ITEMS.register("collatz_log", () -> new BlockItem(ModBlocks.COLLATZ_LOG.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_NODE =
            ITEMS.register("collatz_node", () -> new BlockItem(ModBlocks.COLLATZ_NODE.get(), new Item.Properties()));

    public static final Supplier<Item> COLLATZ_LEAVES =
            ITEMS.register("collatz_leaves", () -> new BlockItem(ModBlocks.COLLATZ_LEAVES.get(), new Item.Properties()));

    public static final Supplier<Item> FRUITING_COLLATZ_LEAVES =
            ITEMS.register("fruiting_collatz_leaves", () -> new BlockItem(ModBlocks.FRUITING_COLLATZ_LEAVES.get(), new Item.Properties()));

    public static final Supplier<Item> AXIOM_CASE =
            ITEMS.register("axiom_case", () -> new AxiomCaseItem(3, new Item.Properties()));

    public static final Supplier<Item> ORACLE_CASE =
            ITEMS.register("oracle_case", () -> new AxiomCaseItem(6, new Item.Properties()));

    public static final Supplier<Item> TRUTH_CASE =
            ITEMS.register("truth_case", () -> new AxiomCaseItem(9, new Item.Properties()));

    public static final Supplier<Item> LINGXU_SWORD =
            ITEMS.register("lingxu_sword",
                    () -> new SwordItem(
                            ModToolTiers.LINGXU,
                            new Item.Properties()
                                    .fireResistant()
                                    .attributes(SwordItem.createAttributes(ModToolTiers.LINGXU, 5, -2.1F))
                    ));

    public static final Supplier<Item> HARMONIC_SWORD = ITEMS.register("harmonic_sword",
            () -> new com.freshfish.mathmaster.item.HarmonicSwordItem(new Item.Properties()));
    public static final Supplier<Item> HARMONIC_CORE = ITEMS.register("harmonic_core",
            () -> new Item(new Item.Properties()));

    public static final Supplier<Item> LINGXU_PICKAXE =
            ITEMS.register("lingxu_pickaxe",
                    () -> new PickaxeItem(
                            ModToolTiers.LINGXU,
                            new Item.Properties()
                                    .fireResistant()
                                    .attributes(PickaxeItem.createAttributes(ModToolTiers.LINGXU, 3.0F, -2.5F))
                    ));

    public static final Supplier<Item> LINGXU_AXE =
            ITEMS.register("lingxu_axe",
                    () -> new AxeItem(
                            ModToolTiers.LINGXU,
                            new Item.Properties()
                                    .fireResistant()
                                    .attributes(AxeItem.createAttributes(ModToolTiers.LINGXU, 7.0F, -2.7F))
                    ));

    public static final Supplier<Item> LINGXU_SHOVEL =
            ITEMS.register("lingxu_shovel",
                    () -> new ShovelItem(
                            ModToolTiers.LINGXU,
                            new Item.Properties()
                                    .fireResistant()
                                    .attributes(ShovelItem.createAttributes(ModToolTiers.LINGXU, 3.5F, -2.7F))
                    ));

    public static final Supplier<Item> LINGXU_HOE =
            ITEMS.register("lingxu_hoe",
                    () -> new HoeItem(
                            ModToolTiers.LINGXU,
                            new Item.Properties()
                                    .fireResistant()
                                    .attributes(HoeItem.createAttributes(ModToolTiers.LINGXU, -2.0F, 0.3F))
                    ));

    public static final Supplier<Item> LINGXU_MIRROR =
            ITEMS.register("lingxu_mirror",
                    () -> new LingxuMirrorItem(new Item.Properties().stacksTo(1)));

    public static final Supplier<Item> DIGITAL_POLLUTION_METER =
            ITEMS.register("digital_pollution_meter",
                    () -> new Item(new Item.Properties().stacksTo(1)));

    public static final Supplier<Item> MATHEMATICAL_RING =
            ITEMS.register("mathematical_ring",
                    () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final Supplier<Item> GEOMETRIC_PRISM = ITEMS.register("geometric_prism",
            () -> new com.freshfish.mathmaster.item.GeometricPrismItem(new Item.Properties().rarity(Rarity.EPIC)));
    public static final Supplier<Item> ALGEBRA_RING = ITEMS.register("algebra_ring",
            () -> new com.freshfish.mathmaster.item.AlgebraRingItem(new Item.Properties().rarity(Rarity.EPIC)));

    public static final Supplier<Item> LINGXU_HELMET =
            ITEMS.register("lingxu_helmet", () -> createLingxuArmor(ArmorItem.Type.HELMET));

    public static final Supplier<Item> LINGXU_CHESTPLATE =
            ITEMS.register("lingxu_chestplate", () -> createLingxuArmor(ArmorItem.Type.CHESTPLATE));

    public static final Supplier<Item> LINGXU_LEGGINGS =
            ITEMS.register("lingxu_leggings", () -> createLingxuArmor(ArmorItem.Type.LEGGINGS));

    public static final Supplier<Item> LINGXU_BOOTS =
            ITEMS.register("lingxu_boots", () -> createLingxuArmor(ArmorItem.Type.BOOTS));

    public static final Supplier<Item> PRIME_HELMET =
            ITEMS.register("prime_helmet", () -> new PrimeArmorItem(ArmorItem.Type.HELMET));
    public static final Supplier<Item> PRIME_CHESTPLATE =
            ITEMS.register("prime_chestplate", () -> new PrimeArmorItem(ArmorItem.Type.CHESTPLATE));
    public static final Supplier<Item> PRIME_LEGGINGS =
            ITEMS.register("prime_leggings", () -> new PrimeArmorItem(ArmorItem.Type.LEGGINGS));
    public static final Supplier<Item> PRIME_BOOTS =
            ITEMS.register("prime_boots", () -> new PrimeArmorItem(ArmorItem.Type.BOOTS));
    public static final Supplier<Item> PRIME_UPGRADE_SMITHING_TEMPLATE =
            ITEMS.register("prime_upgrade_smithing_template", ModItems::createPrimeUpgradeTemplate);

    public static final Supplier<Item> GRADUATION_CAP =
            ITEMS.register("graduation_cap",
                    () -> new GraduationCapItem(
                            ModArmorMaterials.GRADUATION_CAP,
                            new Item.Properties().durability(365)
                    ));

    public static final Supplier<Item> GOTHAM_BAT_ICON =
            ITEMS.register("gotham_bat_icon", () -> new Item(new Item.Properties()));

    // Display-only advancement icons, following the existing bat icon pattern.
    public static final Supplier<Item> POLLUTION_EFFECT_ICON =
            ITEMS.register("pollution_effect_icon", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> POLLUTION_HIGH_TOWER_FALLS_ICON =
            ITEMS.register("pollution_high_tower_falls_icon", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> POLLUTION_LAST_BREATH_ICON =
            ITEMS.register("pollution_last_breath_icon", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> POLLUTION_IRON_TO_DUST_ICON =
            ITEMS.register("pollution_iron_to_dust_icon", () -> new Item(new Item.Properties()));

    public static final Supplier<Item> NINE_SPAWN_EGG = ITEMS.register("nine_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.NINE, 0x363B40, 0x835C35, new Item.Properties()));
    public static final Supplier<Item> FAIRY_VALLEY_TANK_SPAWN_EGG = ITEMS.register("fairy_valley_tank_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FAIRY_VALLEY_TANK, 0xDBACC5, 0x68687D, new Item.Properties()));
    public static final Supplier<Item> FAIRY_SPIDER_TANK_SPAWN_EGG = ITEMS.register("fairy_spider_tank_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FAIRY_SPIDER_TANK, 0xC89BBE, 0x504958, new Item.Properties()));
    public static final Supplier<Item> FAIRY_FLOWER_SPAWN_EGG = ITEMS.register("fairy_flower_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FAIRY_FLOWER, 0xFFB80F, 0x4DB342, new Item.Properties()));
    public static final Supplier<Item> FITTING_MANNEQUIN_SPAWN_EGG = ITEMS.register("fitting_mannequin_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FITTING_MANNEQUIN, 0xD0B68F, 0x5B4B40, new Item.Properties()));
    public static final Supplier<Item> BLACK_WRAITH_SPAWN_EGG = ITEMS.register("black_wraith_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.BLACK_WRAITH, 0x16121B, 0x713541, new Item.Properties()));
    public static final Supplier<Item> CITY_HUSK_SPAWN_EGG = ITEMS.register("city_husk_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.CITY_HUSK, 0x49443F, 0x9C8064, new Item.Properties()));
    public static final Supplier<CanardJetSpawnEggItem> FAIRY_CANARD_JET_SPAWN_EGG = ITEMS.register("fairy_canard_jet_spawn_egg",
            () -> new CanardJetSpawnEggItem(new Item.Properties()));
    public static final Supplier<Item> FAIRY_QXQ_SPAWN_EGG = ITEMS.register("fairy_qxq_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FAIRY_QXQ, 0x5CE0AE, 0x25785F, new Item.Properties()));
    public static final Supplier<Item> FOUR_SPAWN_EGG = ITEMS.register("four_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FOUR, 0xE9D5CD, 0x913D57, new Item.Properties()));
    public static final Supplier<Item> FOUR_CLONE_1_SPAWN_EGG = ITEMS.register("four_clone_1_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FOUR_CLONE_1, 0xD9A2AC, 0x913D57, new Item.Properties()));

    public static final Supplier<Item> FOUR_CLONE_2_SPAWN_EGG = ITEMS.register("four_clone_2_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FOUR_CLONE_2, 0xA85F75, 0xE7B3BB, new Item.Properties()));

    public static final Supplier<Item> FOUR_CLONE_3_SPAWN_EGG = ITEMS.register("four_clone_3_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FOUR_CLONE_3, 0x56425E, 0xD58A65, new Item.Properties()));

    public static final Supplier<Item> FOUR_CLONE_4_SPAWN_EGG = ITEMS.register("four_clone_4_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FOUR_CLONE_4, 0xD9A2AC, 0x6A9C95, new Item.Properties()));
    public static final Supplier<Item> FIVE_SPAWN_EGG = ITEMS.register("five_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FIVE, 0x48151B, 0x56706A, new Item.Properties()));

    public static final Supplier<Item> EIGHT_SPAWN_EGG = ITEMS.register("eight_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.EIGHT, 0x34363A, 0xBEC2C5, new Item.Properties()));
    public static final Supplier<Item> SIX_SPAWN_EGG = ITEMS.register("six_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.SIX, 0x5E1118, 0xF20A12, new Item.Properties()));
    public static final Supplier<Item> GEOMETRY_HOLDER_SPAWN_EGG = ITEMS.register("geometry_holder_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.GEOMETRY_HOLDER, 0x527E87, 0x26DAED, new Item.Properties()));
    public static final Supplier<Item> SEVEN_SPAWN_EGG = ITEMS.register("seven_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.SEVEN, 0xC29A40, 0x42D6CB, new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_PLANKS =
            ITEMS.register("purple_collatz_planks", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_PLANKS.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_SLAB =
            ITEMS.register("purple_collatz_slab", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_SLAB.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_STAIRS =
            ITEMS.register("purple_collatz_stairs", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_STAIRS.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_FENCE =
            ITEMS.register("purple_collatz_fence", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_FENCE.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_FENCE_GATE =
            ITEMS.register("purple_collatz_fence_gate", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_FENCE_GATE.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_DOOR =
            ITEMS.register("purple_collatz_door", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_DOOR.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_TRAPDOOR =
            ITEMS.register("purple_collatz_trapdoor", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_TRAPDOOR.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_BUTTON =
            ITEMS.register("purple_collatz_button", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_BUTTON.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_PRESSURE_PLATE =
            ITEMS.register("purple_collatz_pressure_plate", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_PRESSURE_PLATE.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_SAPLING =
            ITEMS.register("purple_collatz_sapling", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_SAPLING.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_ROOT =
            ITEMS.register("purple_collatz_root", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_ROOT.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_LOG =
            ITEMS.register("purple_collatz_log", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_LOG.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_NODE =
            ITEMS.register("purple_collatz_node", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_NODE.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_COLLATZ_LEAVES =
            ITEMS.register("purple_collatz_leaves", () -> new BlockItem(ModBlocks.PURPLE_COLLATZ_LEAVES.get(), new Item.Properties()));

    public static final Supplier<Item> PURPLE_FRUITING_COLLATZ_LEAVES =
            ITEMS.register("purple_fruiting_collatz_leaves", () -> new BlockItem(ModBlocks.PURPLE_FRUITING_COLLATZ_LEAVES.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_PLANKS =
            ITEMS.register("blue_collatz_planks", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_PLANKS.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_SLAB =
            ITEMS.register("blue_collatz_slab", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_SLAB.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_STAIRS =
            ITEMS.register("blue_collatz_stairs", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_STAIRS.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_FENCE =
            ITEMS.register("blue_collatz_fence", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_FENCE.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_FENCE_GATE =
            ITEMS.register("blue_collatz_fence_gate", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_FENCE_GATE.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_DOOR =
            ITEMS.register("blue_collatz_door", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_DOOR.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_TRAPDOOR =
            ITEMS.register("blue_collatz_trapdoor", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_TRAPDOOR.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_BUTTON =
            ITEMS.register("blue_collatz_button", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_BUTTON.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_PRESSURE_PLATE =
            ITEMS.register("blue_collatz_pressure_plate", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_PRESSURE_PLATE.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_SAPLING =
            ITEMS.register("blue_collatz_sapling", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_SAPLING.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_ROOT =
            ITEMS.register("blue_collatz_root", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_ROOT.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_LOG =
            ITEMS.register("blue_collatz_log", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_LOG.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_NODE =
            ITEMS.register("blue_collatz_node", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_NODE.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_COLLATZ_LEAVES =
            ITEMS.register("blue_collatz_leaves", () -> new BlockItem(ModBlocks.BLUE_COLLATZ_LEAVES.get(), new Item.Properties()));

    public static final Supplier<Item> BLUE_FRUITING_COLLATZ_LEAVES =
            ITEMS.register("blue_fruiting_collatz_leaves", () -> new BlockItem(ModBlocks.BLUE_FRUITING_COLLATZ_LEAVES.get(), new Item.Properties()));

    public static final Supplier<Item> GEOMETRY_CORE = ITEMS.register("geometry_core", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> SKELETON_DEMON_SPAWN_EGG = ITEMS.register("skeleton_demon_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.SKELETON_DEMON, 0xBDB5A0, 0x4F3438, new Item.Properties()));
    public static final Supplier<Item> ALGEBRA_CONDEMNED_SPAWN_EGG = ITEMS.register("algebra_condemned_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.ALGEBRA_CONDEMNED, 0x62534A, 0xBC301D, new Item.Properties()));

    public static final Supplier<Item> GEOMETRY_CONSTRUCT_SPAWN_EGG = ITEMS.register("geometry_construct_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.GEOMETRY_CONSTRUCT, 0x465E6B, 0x49DDEB, new Item.Properties()));
    public static final Supplier<Item> GEOMETRY_ALTAR = ITEMS.register("geometry_altar",
            () -> new BlockItem(ModBlocks.GEOMETRY_ALTAR.get(), new Item.Properties()));

    public static final Supplier<Item> CAPTIVE_GIRL_SPAWN_EGG = ITEMS.register("captive_girl_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.CAPTIVE_GIRL, 0xD9A2AC, 0xEEE1D2, new Item.Properties()));
    public static final Supplier<Item> STEVE_SPAWN_EGG = ITEMS.register("steve_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.STEVE, 0x00AFAF, 0x463AA5, new Item.Properties()));

    private static SmithingTemplateItem createPrimeUpgradeTemplate() {
        String key = "item.mathmaster.prime_upgrade_smithing_template.";
        return new SmithingTemplateItem(
                Component.translatable(key + "applies_to").withStyle(ChatFormatting.BLUE),
                Component.translatable("item.mathmaster.prime_ingot").withStyle(ChatFormatting.BLUE),
                Component.translatable(key + "upgrade").withStyle(ChatFormatting.GRAY),
                Component.translatable(key + "base_slot"),
                Component.translatable(key + "additions_slot"),
                List.of(ResourceLocation.withDefaultNamespace("item/empty_armor_slot_helmet"),
                        ResourceLocation.withDefaultNamespace("item/empty_armor_slot_chestplate"),
                        ResourceLocation.withDefaultNamespace("item/empty_armor_slot_leggings"),
                        ResourceLocation.withDefaultNamespace("item/empty_armor_slot_boots")),
                List.of(ResourceLocation.withDefaultNamespace("item/empty_slot_ingot")));
    }

    private static ArmorItem createLingxuArmor(ArmorItem.Type type) {
        ArmorMaterial netherite = ArmorMaterials.NETHERITE.value();
        EquipmentSlotGroup slot = EquipmentSlotGroup.bySlot(type.getSlot());
        ResourceLocation modifierId = ResourceLocation.withDefaultNamespace("armor." + type.getName());
        // Explicit attributes preserve fractional defense and replace the integer material defaults.
        ItemAttributeModifiers attributes = ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, new AttributeModifier(
                        modifierId, netherite.getDefense(type) * 1.5D, AttributeModifier.Operation.ADD_VALUE
                ), slot)
                .add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(
                        modifierId, netherite.toughness() * 1.5D, AttributeModifier.Operation.ADD_VALUE
                ), slot)
                .build();
        return new ArmorItem(ModArmorMaterials.LINGXU, type, new Item.Properties()
                .durability(Math.round(type.getDurability(37) * 1.5F))
                .fireResistant()
                .attributes(attributes));
    }
}
