package com.freshfish.mathmaster.init;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.AxiomSkillData;
import com.freshfish.mathmaster.axiom.PrimeMarkData;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.intelligence.IntelligenceData;
import com.freshfish.mathmaster.intellect.InsightResultData;
import com.freshfish.mathmaster.pollution.DigitalPollutionData;
import com.freshfish.mathmaster.pollution.PurifyingDrinks;
import com.freshfish.mathmaster.quiz.QuizProgressData;
import com.freshfish.mathmaster.reward.HighestTierRewardData;
import com.freshfish.mathmaster.reward.PersonalRewards;
import com.freshfish.mathmaster.reward.QuizPurification;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import com.freshfish.mathmaster.imprint.ImprintEffects;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

public class ModAttachments {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MathMaster.MODID);
    public static final Supplier<AttachmentType<Long>> DREAM_GENERATION =
            ATTACHMENT_TYPES.register("zenos_dream_generation", () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).build());
    public static final Supplier<AttachmentType<Long>> CAMERA_FLASH_AT =
            ATTACHMENT_TYPES.register("camera_flash_at", () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).build());
    public static final Supplier<AttachmentType<List<Integer>>> LUOSHU_ORDER =
            ATTACHMENT_TYPES.register("luoshu_order", () -> AttachmentType.<List<Integer>>builder(() -> List.of())
                    .serialize(Codec.INT.listOf()).copyOnDeath().build());
    public static final Supplier<AttachmentType<Long>> PHOTO_READY_AT =
            ATTACHMENT_TYPES.register("photo_ready_at", () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG).copyOnDeath().sync((holder, to) -> holder == to, ByteBufCodecs.VAR_LONG).build());
    public static final Supplier<AttachmentType<Integer>> PHOTO_POSE =
            ATTACHMENT_TYPES.register("photo_pose", () -> AttachmentType.builder(() -> 0)
                    .sync((holder, to) -> holder != to, ByteBufCodecs.VAR_INT).build());
    public static final Supplier<AttachmentType<Long>> MECHANICAL_HEART_READY_AT =
            ATTACHMENT_TYPES.register("mechanical_heart_ready_at",
                    () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).copyOnDeath().build());
    public static final Supplier<AttachmentType<Integer>> SOLAR_BUILD_MASK =
            ATTACHMENT_TYPES.register("solar_build_mask", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());

    public static final Supplier<AttachmentType<IntelligenceData>> INTELLIGENCE =
            ATTACHMENT_TYPES.register("intelligence",
                    () -> AttachmentType.serializable(IntelligenceData::new)
                            .copyOnDeath()
                            .sync((holder, player) -> holder == player, IntelligenceData.STREAM_CODEC)
                            .build());

    public static final Supplier<AttachmentType<HighestTierRewardData>> HIGHEST_TIER_REWARD =
            ATTACHMENT_TYPES.register("highest_tier_reward",
                    () -> AttachmentType.serializable(HighestTierRewardData::new).copyOnDeath().build());

    public static final Supplier<AttachmentType<QuizPurification>> QUIZ_PURIFICATION =
            ATTACHMENT_TYPES.register("quiz_purification", () -> AttachmentType.builder(() -> QuizPurification.EMPTY)
                    .serialize(QuizPurification.CODEC).copyOnDeath().build());

    public static final Supplier<AttachmentType<com.freshfish.mathmaster.reward.GeometrySetRewardData>> GEOMETRY_SET_REWARD =
            ATTACHMENT_TYPES.register("geometry_set_reward",
                    () -> AttachmentType.serializable(com.freshfish.mathmaster.reward.GeometrySetRewardData::new)
                            .copyOnDeath().build());

    public static final Supplier<AttachmentType<QuizProgressData>> QUIZ_PROGRESS =
            ATTACHMENT_TYPES.register("quiz_progress",
                    () -> AttachmentType.serializable(QuizProgressData::new)
                            .copyOnDeath()
                            .sync((holder, player) -> holder == player, QuizProgressData.STREAM_CODEC)
                            .build());

    public static final Supplier<AttachmentType<InsightResultData>> INSIGHT_RESULTS =
            ATTACHMENT_TYPES.register("insight_results",
                    () -> AttachmentType.serializable(InsightResultData::new)
                            .copyOnDeath()
                            .build());

    public static final Supplier<AttachmentType<ImprintEffects.CombatState>> IMPRINT_COMBAT =
            ATTACHMENT_TYPES.register("imprint_combat", () -> AttachmentType.builder(ImprintEffects.CombatState::new).build());

    public static final Supplier<AttachmentType<DigitalPollutionData>> DIGITAL_POLLUTION =
            ATTACHMENT_TYPES.register("digital_pollution",
                    () -> AttachmentType.serializable(DigitalPollutionData::new)
                            .copyOnDeath()
                            .build());

    public static final Supplier<AttachmentType<PurifyingDrinks>> PURIFYING_DRINKS =
            ATTACHMENT_TYPES.register("purifying_drinks",
                    () -> AttachmentType.serializable(PurifyingDrinks::new).copyOnDeath().build());

    public static final Supplier<AttachmentType<AxiomSkillData>> AXIOM_SKILL_DATA =
            ATTACHMENT_TYPES.register("axiom_skill_data",
                    () -> AttachmentType.serializable(AxiomSkillData::new)
                            .copyOnDeath()
                            .build());

    public static final Supplier<AttachmentType<PrimeMarkData>> PRIME_MARK =
            ATTACHMENT_TYPES.register("prime_mark",
                    () -> AttachmentType.serializable(PrimeMarkData::new)
                            .sync((holder, player) -> true, PrimeMarkData.STREAM_CODEC)
                            .build());

    public static final Supplier<AttachmentType<com.freshfish.mathmaster.axiom.AlgebraDigitizationData>> ALGEBRA_DIGITIZATION =
            ATTACHMENT_TYPES.register("algebra_digitization", () -> AttachmentType.serializable(
                    com.freshfish.mathmaster.axiom.AlgebraDigitizationData::new).build());
    public static final Supplier<AttachmentType<com.freshfish.mathmaster.item.AccessoryReturns>> ACCESSORY_RETURNS =
            ATTACHMENT_TYPES.register("accessory_returns", () -> AttachmentType.serializable(
                    com.freshfish.mathmaster.item.AccessoryReturns::new).copyOnDeath().build());

    public static final Supplier<AttachmentType<Boolean>> KILLED_CAPTIVE_GIRL =
            ATTACHMENT_TYPES.register("killed_captive_girl", () -> AttachmentType.builder(() -> false)
                    .serialize(Codec.BOOL).copyOnDeath().build());

    public static final Supplier<AttachmentType<Boolean>> FOUR_POWER =
            ATTACHMENT_TYPES.register("four_power", () -> AttachmentType.builder(() -> false)
                    .serialize(Codec.BOOL).copyOnDeath().build());

    public static final Supplier<AttachmentType<com.freshfish.mathmaster.reward.SteveRewardData>> STEVE_REWARD =
            ATTACHMENT_TYPES.register("steve_reward", () -> AttachmentType.serializable(
                    com.freshfish.mathmaster.reward.SteveRewardData::new).copyOnDeath().build());

    public static final Supplier<AttachmentType<Long>> DIGITAL_PORTAL_CONTACT =
            ATTACHMENT_TYPES.register("digital_portal_contact", () -> AttachmentType.builder(() -> -2L).build());
    public static final Supplier<AttachmentType<DigitalDimension.ReturnPoint>> DIGITAL_PORTAL_RETURN =
            ATTACHMENT_TYPES.register("digital_portal_return", () -> AttachmentType
                    .builder(() -> new DigitalDimension.ReturnPoint(Level.OVERWORLD.location(), BlockPos.ZERO))
                    .serialize(DigitalDimension.ReturnPoint.CODEC).build());

    public static final Supplier<AttachmentType<com.freshfish.mathmaster.pollution.PollutedEndStoneSpreadData>> POLLUTED_END_STONE_SPREAD =
            ATTACHMENT_TYPES.register("polluted_end_stone_spread", () -> AttachmentType.serializable(
                    com.freshfish.mathmaster.pollution.PollutedEndStoneSpreadData::new).build());

    public static final Supplier<AttachmentType<com.freshfish.mathmaster.dimension.ZenosDreamReturnData>> ZENOS_DREAM_RETURN =
            ATTACHMENT_TYPES.register("zenos_dream_return", () -> AttachmentType.serializable(
                    com.freshfish.mathmaster.dimension.ZenosDreamReturnData::new).build());

    public static final Supplier<AttachmentType<Boolean>> ZENOS_DREAM_WATER_FILLED =
            ATTACHMENT_TYPES.register("zenos_dream_water_filled", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());
    public static final Supplier<AttachmentType<UUID>> ARC_MARK_SOURCE =
            ATTACHMENT_TYPES.register("arc_mark_source", () -> AttachmentType.builder(() -> new UUID(0, 0))
                    .serialize(UUIDUtil.CODEC).build());
    public static final Supplier<AttachmentType<List<PersonalRewards.Pending>>> PENDING_QUIZ_REWARDS =
            ATTACHMENT_TYPES.register("pending_quiz_rewards", () -> AttachmentType.<List<PersonalRewards.Pending>>builder(() -> List.of())
                    .serialize(PersonalRewards.Pending.CODEC.listOf()).copyOnDeath().build());
}
