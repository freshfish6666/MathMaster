package com.freshfish.mathmaster.init;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.FairyValleyTankSpawns;
import com.freshfish.mathmaster.dimension.WastelandMobSpawns;
import com.freshfish.mathmaster.entity.BlackWraith;
import com.freshfish.mathmaster.entity.CityHusk;
import com.freshfish.mathmaster.entity.EightEntity;
import com.freshfish.mathmaster.entity.FairySpiderTank;
import com.freshfish.mathmaster.entity.FairyFlowerPetal;
import com.freshfish.mathmaster.entity.FairyFlowerMusicBox;
import com.freshfish.mathmaster.entity.FairyFlowerSpikes;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.entity.FairyCanardJet;
import com.freshfish.mathmaster.entity.FairyCanardRaid;
import com.freshfish.mathmaster.entity.FairyValleyLetter;
import com.freshfish.mathmaster.entity.FairyValleyTank;
import com.freshfish.mathmaster.entity.FairyTankShell;
import com.freshfish.mathmaster.entity.FiveEntity;
import com.freshfish.mathmaster.entity.FittingMannequin;
import com.freshfish.mathmaster.entity.FourPowerOrb;
import com.freshfish.mathmaster.entity.StevePowerOrb;
import com.freshfish.mathmaster.entity.SixEntity;
import com.freshfish.mathmaster.entity.SevenEntity;
import com.freshfish.mathmaster.entity.SteveDispenserArrow;
import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.entity.SteveFishingHook;
import com.freshfish.mathmaster.entity.SteveSlashWave;
import com.freshfish.mathmaster.entity.SteveThrownPearl;
import com.freshfish.mathmaster.entity.WellKeeperEntity;
import com.freshfish.mathmaster.entity.NineEntity;
import com.freshfish.mathmaster.worldgen.BlackWraithSpawns;
import com.freshfish.mathmaster.worldgen.FractalCitySpawnFloors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MathMaster.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<CityHusk>> CITY_HUSK =
            ENTITIES.register("city_husk", () -> EntityType.Builder.of(CityHusk::new, MobCategory.MISC)
                    .sized(CityHusk.WIDTH, CityHusk.HEIGHT).eyeHeight(CityHusk.EYE_HEIGHT).clientTrackingRange(8)
                    .build("mathmaster:city_husk"));
    public static final DeferredHolder<EntityType<?>, EntityType<BlackWraith>> BLACK_WRAITH =
            ENTITIES.register("black_wraith", () -> EntityType.Builder.of(BlackWraith::new, MobCategory.AMBIENT)
                    .sized(BlackWraith.WIDTH, BlackWraith.HEIGHT).eyeHeight(1.38F).clientTrackingRange(8)
                    .updateInterval(2).fireImmune().build("mathmaster:black_wraith"));
    public static final DeferredHolder<EntityType<?>, EntityType<FittingMannequin>> FITTING_MANNEQUIN =
            ENTITIES.register("fitting_mannequin", () -> EntityType.Builder.of(FittingMannequin::new, MobCategory.MONSTER)
                    .sized(FittingMannequin.WIDTH, FittingMannequin.HEIGHT).eyeHeight(2.11F).clientTrackingRange(8)
                    .updateInterval(1).build("mathmaster:fitting_mannequin"));
    public static final DeferredHolder<EntityType<?>, EntityType<FairyValleyTank>> FAIRY_VALLEY_TANK =
            ENTITIES.register("fairy_valley_tank", () -> EntityType.Builder.of(FairyValleyTank::new, MobCategory.CREATURE)
                    .sized(FairyValleyTank.WIDTH, FairyValleyTank.HEIGHT).eyeHeight(1.9F).clientTrackingRange(10)
                    .updateInterval(2).build("mathmaster:fairy_valley_tank"));
    public static final DeferredHolder<EntityType<?>, EntityType<FairySpiderTank>> FAIRY_SPIDER_TANK =
            ENTITIES.register("fairy_spider_tank", () -> EntityType.Builder.of(FairySpiderTank::new, MobCategory.CREATURE)
                    .sized(FairySpiderTank.WIDTH, FairySpiderTank.HEIGHT).eyeHeight(.83F).clientTrackingRange(8)
                    .updateInterval(2).build("mathmaster:fairy_spider_tank"));
    public static final DeferredHolder<EntityType<?>, EntityType<FairyValleyFlower>> FAIRY_FLOWER =
            ENTITIES.register("fairy_flower", () -> EntityType.Builder.of(FairyValleyFlower::new, MobCategory.CREATURE)
                    .sized(FairyValleyFlower.WIDTH, FairyValleyFlower.HEIGHT).eyeHeight(.92F).clientTrackingRange(8)
                    .updateInterval(2).build("mathmaster:fairy_flower"));
    public static final DeferredHolder<EntityType<?>, EntityType<FairyFlowerPetal>> FAIRY_FLOWER_PETAL =
            ENTITIES.register("fairy_flower_petal", () -> EntityType.Builder.of(FairyFlowerPetal::new, MobCategory.MISC)
                    .sized(FairyFlowerPetal.SIZE, FairyFlowerPetal.SIZE).noSave().noSummon().clientTrackingRange(8)
                    .updateInterval(1).build("mathmaster:fairy_flower_petal"));
    public static final DeferredHolder<EntityType<?>, EntityType<FairyFlowerSpikes>> FAIRY_FLOWER_SPIKES =
            ENTITIES.register("fairy_flower_spikes", () -> EntityType.Builder.of(FairyFlowerSpikes::new, MobCategory.MISC)
                    .sized(.2F, .2F).noSave().noSummon().clientTrackingRange(8).updateInterval(20)
                    .build("mathmaster:fairy_flower_spikes"));
    public static final DeferredHolder<EntityType<?>, EntityType<FairyFlowerMusicBox>> FAIRY_FLOWER_MUSIC_BOX =
            ENTITIES.register("fairy_flower_music_box", () -> EntityType.Builder.of(FairyFlowerMusicBox::new, MobCategory.MISC)
                    .sized(FairyFlowerMusicBox.WIDTH, FairyFlowerMusicBox.HEIGHT).noSummon().clientTrackingRange(8)
                    .updateInterval(2).build("mathmaster:fairy_flower_music_box"));
    public static final DeferredHolder<EntityType<?>, EntityType<FairyValleyLetter>> FAIRY_QXQ =
            fairyLetter("fairy_qxq", FairyValleyLetter.Form.QXQ);
    public static final DeferredHolder<EntityType<?>, EntityType<FairyValleyLetter>> FAIRY_LETTER_Q =
            fairyLetter("fairy_letter_q", FairyValleyLetter.Form.Q);
    public static final DeferredHolder<EntityType<?>, EntityType<FairyValleyLetter>> FAIRY_LETTER_X =
            fairyLetter("fairy_letter_x", FairyValleyLetter.Form.X);
    public static final DeferredHolder<EntityType<?>, EntityType<FairyCanardJet>> FAIRY_CANARD_JET =
            ENTITIES.register("fairy_canard_jet", () -> EntityType.Builder.<FairyCanardJet>of(FairyCanardJet::new, MobCategory.MISC)
                    .sized(FairyCanardJet.WIDTH, FairyCanardJet.HEIGHT).noSave().noSummon().clientTrackingRange(10)
                    .updateInterval(1).build("mathmaster:fairy_canard_jet"));
    public static final DeferredHolder<EntityType<?>, EntityType<FairyCanardRaid>> FAIRY_CANARD_RAID =
            ENTITIES.register("fairy_canard_raid", () -> EntityType.Builder.<FairyCanardRaid>of(FairyCanardRaid::new, MobCategory.MISC)
                    .sized(.2F, .2F).noSave().noSummon().clientTrackingRange(8).updateInterval(1)
                    .build("mathmaster:fairy_canard_raid"));
    public static final DeferredHolder<EntityType<?>, EntityType<FairyTankShell>> FAIRY_TANK_SHELL =
            ENTITIES.register("fairy_tank_shell", () -> EntityType.Builder.<FairyTankShell>of(FairyTankShell::new, MobCategory.MISC)
                    .sized(FairyTankShell.SIZE, FairyTankShell.SIZE).clientTrackingRange(6)
                    .updateInterval(1).build("mathmaster:fairy_tank_shell"));
    public static final DeferredHolder<EntityType<?>, EntityType<NineEntity>> NINE =
            ENTITIES.register("nine", () -> EntityType.Builder.of(NineEntity::new, MobCategory.MONSTER)
                    .sized(NineEntity.HITBOX_WIDTH, NineEntity.HITBOX_HEIGHT)
                    .eyeHeight(1.8F).clientTrackingRange(8)
                    .build("mathmaster:nine"));
    public static final DeferredHolder<EntityType<?>, EntityType<FourPowerOrb>> FOUR_POWER_ORB =
            ENTITIES.register("four_power_orb", () -> EntityType.Builder.of(FourPowerOrb::new, MobCategory.MISC)
                    .sized(FourPowerOrb.DIAMETER, FourPowerOrb.DIAMETER)
                    .fireImmune().noSummon().clientTrackingRange(8).updateInterval(20)
                    .build("mathmaster:four_power_orb"));
    public static final DeferredHolder<EntityType<?>, EntityType<StevePowerOrb>> STEVE_POWER_ORB =
            ENTITIES.register("steve_power_orb", () -> EntityType.Builder.of(StevePowerOrb::new, MobCategory.MISC)
                    .sized(StevePowerOrb.DIAMETER, StevePowerOrb.DIAMETER)
                    .fireImmune().noSummon().clientTrackingRange(8).updateInterval(20)
                    .build("mathmaster:steve_power_orb"));
    public static final DeferredHolder<EntityType<?>, EntityType<FiveEntity>> FIVE =
            ENTITIES.register("five", () -> EntityType.Builder.of(FiveEntity::new, MobCategory.MONSTER)
                    .sized(FiveEntity.HITBOX_WIDTH, FiveEntity.HITBOX_HEIGHT)
                    .eyeHeight((float) FiveEntity.PLATFORM_HEIGHT).clientTrackingRange(32)
                    .build("mathmaster:five"));
    public static final DeferredHolder<EntityType<?>, EntityType<EightEntity>> EIGHT =
            ENTITIES.register("eight", () -> EntityType.Builder.of(EightEntity::new, MobCategory.MONSTER)
                    .sized(NineEntity.HITBOX_WIDTH, NineEntity.HITBOX_HEIGHT)
                    .eyeHeight(1.8F).clientTrackingRange(8)
                    .build("mathmaster:eight"));

    public static final DeferredHolder<EntityType<?>, EntityType<SixEntity>> SIX =
            ENTITIES.register("six", () -> EntityType.Builder.of(SixEntity::new, MobCategory.MONSTER)
                    .sized(SixEntity.HITBOX_WIDTH, SixEntity.HITBOX_HEIGHT)
                    .eyeHeight(2.65F).clientTrackingRange(10)
                    .build("mathmaster:six"));

    public static final DeferredHolder<EntityType<?>, EntityType<SevenEntity>> SEVEN =
            ENTITIES.register("seven", () -> EntityType.Builder.of(SevenEntity::new, MobCategory.MONSTER)
                    .sized(SevenEntity.COLLISION_WIDTH, NineEntity.HITBOX_HEIGHT)
                    .eyeHeight(1.8F).clientTrackingRange(8)
                    .build("mathmaster:seven"));

    private ModEntities() {}

    private static DeferredHolder<EntityType<?>, EntityType<FairyValleyLetter>> fairyLetter(String id, FairyValleyLetter.Form form) {
        return ENTITIES.register(id, () -> EntityType.Builder.<FairyValleyLetter>of(
                (type, level) -> new FairyValleyLetter(type, level, form), MobCategory.CREATURE)
                .sized(form.width, form.height).eyeHeight(form.height * .72F).clientTrackingRange(8)
                .updateInterval(2).build("mathmaster:" + id));
    }

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.GeometryHolderEntity>> GEOMETRY_HOLDER =
            ENTITIES.register("geometry_holder", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.GeometryHolderEntity::new, MobCategory.MISC)
                    .sized(com.freshfish.mathmaster.entity.GeometryHolderEntity.WIDTH,
                            com.freshfish.mathmaster.entity.GeometryHolderEntity.HEIGHT)
                    .eyeHeight(2.75F).clientTrackingRange(10).updateInterval(1).build("mathmaster:geometry_holder"));

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(CITY_HUSK.get(), CityHusk.createCityHuskAttributes().build());
        event.put(BLACK_WRAITH.get(), BlackWraith.createAttributes().build());
        event.put(FITTING_MANNEQUIN.get(), FittingMannequin.createAttributes().build());
        event.put(FAIRY_VALLEY_TANK.get(), FairyValleyTank.createAttributes().build());
        event.put(FAIRY_SPIDER_TANK.get(), FairySpiderTank.createAttributes().build());
        event.put(FAIRY_FLOWER.get(), FairyValleyFlower.createAttributes().build());
        event.put(FAIRY_FLOWER_MUSIC_BOX.get(), FairyFlowerMusicBox.createAttributes().build());
        event.put(FAIRY_QXQ.get(), FairyValleyLetter.Form.QXQ.attributes().build());
        event.put(FAIRY_LETTER_Q.get(), FairyValleyLetter.Form.Q.attributes().build());
        event.put(FAIRY_LETTER_X.get(), FairyValleyLetter.Form.X.attributes().build());
        event.put(FIVE.get(), FiveEntity.createAttributes().build());
        event.put(NINE.get(), NineEntity.createAttributes().build());
        event.put(EIGHT.get(), EightEntity.createAttributes().build());
        event.put(SIX.get(), SixEntity.createAttributes().build());
        event.put(SEVEN.get(), SevenEntity.createAttributes().build());
        event.put(GEOMETRY_HOLDER.get(), com.freshfish.mathmaster.entity.GeometryHolderEntity.createAttributes().build());
        event.put(GEOMETRY_CONSTRUCT.get(), com.freshfish.mathmaster.entity.GeometryConstructEntity.createAttributes().build());
        event.put(SKELETON_DEMON.get(), com.freshfish.mathmaster.entity.SkeletonDemonEntity.createAttributes().build());
        event.put(ALGEBRA_CONDEMNED.get(), com.freshfish.mathmaster.entity.AlgebraCondemnedEntity.createAttributes().build());
        event.put(CAPTIVE_GIRL.get(), com.freshfish.mathmaster.entity.CaptiveGirlEntity.createAttributes().build());
        event.put(STEVE.get(), SteveEntity.createAttributes().build());
        event.put(WELL_KEEPER.get(), WellKeeperEntity.createLivingAttributes().build());
        event.put(FOUR.get(), com.freshfish.mathmaster.entity.FourEntity.createAttributes().build());
        event.put(FOUR_CLONE_1.get(), com.freshfish.mathmaster.entity.FourCloneEntity.createAttributes().build());
        event.put(FOUR_CLONE_2.get(), com.freshfish.mathmaster.entity.FourCrawlerEntity.createAttributes().build());
        event.put(FOUR_CLONE_3.get(), com.freshfish.mathmaster.entity.FourGunnerEntity.createAttributes().build());
        event.put(FOUR_CLONE_4.get(), com.freshfish.mathmaster.entity.FourDuelistEntity.createAttributes().build());
    }

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.GeometryConstructEntity>> GEOMETRY_CONSTRUCT =
            ENTITIES.register("geometry_construct", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.GeometryConstructEntity::new, MobCategory.MONSTER)
                    .sized(com.freshfish.mathmaster.entity.GeometryConstructEntity.SIZE,
                            com.freshfish.mathmaster.entity.GeometryConstructEntity.SIZE)
                    .eyeHeight(.6875F).clientTrackingRange(8).updateInterval(1).build("mathmaster:geometry_construct"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.SkeletonDemonEntity>> SKELETON_DEMON =
            ENTITIES.register("skeleton_demon", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.SkeletonDemonEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.99F).eyeHeight(1.74F).clientTrackingRange(8).updateInterval(1)
                    .build("mathmaster:skeleton_demon"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.SkeletonDemonArrow>> SKELETON_DEMON_ARROW =
            ENTITIES.register("skeleton_demon_arrow", () -> EntityType.Builder.<com.freshfish.mathmaster.entity.SkeletonDemonArrow>of(
                    com.freshfish.mathmaster.entity.SkeletonDemonArrow::new, MobCategory.MISC)
                    .sized(.5F, .5F).clientTrackingRange(4).updateInterval(20)
                    .build("mathmaster:skeleton_demon_arrow"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.AlgebraCondemnedEntity>> ALGEBRA_CONDEMNED =
            ENTITIES.register("algebra_condemned", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.AlgebraCondemnedEntity::new, MobCategory.MISC)
                    .sized(com.freshfish.mathmaster.entity.AlgebraCondemnedEntity.WIDTH,
                            com.freshfish.mathmaster.entity.AlgebraCondemnedEntity.HEIGHT)
                    .fireImmune().eyeHeight(3.2F).clientTrackingRange(10).updateInterval(1)
                    .build("mathmaster:algebra_condemned"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.AlgebraFireballEntity>> ALGEBRA_FIREBALL =
            ENTITIES.register("algebra_fireball", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.AlgebraFireballEntity::new, MobCategory.MISC)
                    .sized(com.freshfish.mathmaster.entity.AlgebraFireballEntity.SIZE,
                            com.freshfish.mathmaster.entity.AlgebraFireballEntity.SIZE)
                    .fireImmune().noSave().clientTrackingRange(10).updateInterval(1)
                    .build("mathmaster:algebra_fireball"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.AlgebraOrbitFireballEntity>> ALGEBRA_ORBIT_FIREBALL =
            ENTITIES.register("algebra_orbit_fireball", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.AlgebraOrbitFireballEntity::new, MobCategory.MISC)
                    .sized(1F, 1F).fireImmune().noSave().clientTrackingRange(10).updateInterval(1)
                    .build("mathmaster:algebra_orbit_fireball"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.PrimeBulletEntity>> PRIME_BULLET =
            ENTITIES.register("prime_bullet", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.PrimeBulletEntity::new, MobCategory.MISC)
                    .sized(.125F, .125F).fireImmune().noSave().clientTrackingRange(4).updateInterval(1)
                    .build("mathmaster:prime_bullet"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.ZAltarRitualEntity>> Z_ALTAR_RITUAL =
            ENTITIES.register("z_altar_ritual", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.ZAltarRitualEntity::new, MobCategory.MISC)
                    .sized(.1F, .1F).fireImmune().noSave().noSummon().clientTrackingRange(8).updateInterval(20)
                    .build("mathmaster:z_altar_ritual"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.QAltarRitualEntity>> Q_ALTAR_RITUAL =
            ENTITIES.register("q_altar_ritual", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.QAltarRitualEntity::new, MobCategory.MISC)
                    .sized(.1F, .1F).fireImmune().noSave().noSummon().clientTrackingRange(8).updateInterval(20)
                    .build("mathmaster:q_altar_ritual"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.HarmonicWaveEntity>> HARMONIC_WAVE =
            ENTITIES.register("harmonic_wave", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.HarmonicWaveEntity::new, MobCategory.MISC)
                    .sized(.15F, .15F).noSave().noSummon().clientTrackingRange(6).updateInterval(1)
                    .build("mathmaster:harmonic_wave"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.CaptiveGirlEntity>> CAPTIVE_GIRL =
            ENTITIES.register("captive_girl", () -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.CaptiveGirlEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(8).updateInterval(3)
                    .build("mathmaster:captive_girl"));

    public static final DeferredHolder<EntityType<?>, EntityType<WellKeeperEntity>> WELL_KEEPER =
            ENTITIES.register("well_keeper", id -> EntityType.Builder.of(WellKeeperEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).eyeHeight(1.62F).fireImmune().clientTrackingRange(8).updateInterval(2)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<SteveEntity>> STEVE =
            ENTITIES.register("steve", id -> EntityType.Builder.of(SteveEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(8).updateInterval(2)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<SteveDispenserArrow>> STEVE_DISPENSER_ARROW =
            ENTITIES.register("steve_dispenser_arrow", id -> EntityType.Builder.of(SteveDispenserArrow::new, MobCategory.MISC)
                    .sized(.5F, .5F).noSave().noSummon().clientTrackingRange(8).updateInterval(1)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<SteveFishingHook>> STEVE_FISHING_HOOK =
            ENTITIES.register("steve_fishing_hook", id -> EntityType.Builder.of(SteveFishingHook::new, MobCategory.MISC)
                    .sized(.25F, .25F).noSave().noSummon().clientTrackingRange(8).updateInterval(1)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<SteveSlashWave>> STEVE_SLASH_WAVE =
            ENTITIES.register("steve_slash_wave", id -> EntityType.Builder.of(SteveSlashWave::new, MobCategory.MISC)
                    .sized(.30F, .30F).noSave().noSummon().clientTrackingRange(8).updateInterval(1)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<SteveThrownPearl>> STEVE_THROWN_PEARL =
            ENTITIES.register("steve_thrown_pearl", id -> EntityType.Builder.of(SteveThrownPearl::new, MobCategory.MISC)
                    .sized(.25F, .25F).noSave().noSummon().clientTrackingRange(8).updateInterval(1)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.FourEntity>> FOUR =
            ENTITIES.register("four", id -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.FourEntity::new, MobCategory.MISC)
                    .sized(com.freshfish.mathmaster.entity.FourEntity.WIDTH, com.freshfish.mathmaster.entity.FourEntity.HEIGHT)
                    .eyeHeight(2.72F).fireImmune().noSummon().clientTrackingRange(10).updateInterval(3)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.FourCloneEntity>> FOUR_CLONE_1 =
            ENTITIES.register("four_clone_1", id -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.FourCloneEntity::new, MobCategory.MONSTER)
                    .sized(.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(8).updateInterval(3)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.FourCrawlerEntity>> FOUR_CLONE_2 =
            ENTITIES.register("four_clone_2", id -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.FourCrawlerEntity::new, MobCategory.MONSTER)
                    .sized(com.freshfish.mathmaster.entity.FourCrawlerEntity.WIDTH,
                            com.freshfish.mathmaster.entity.FourCrawlerEntity.HEIGHT)
                    .eyeHeight(.64F).clientTrackingRange(8).updateInterval(2)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.FourGunnerEntity>> FOUR_CLONE_3 =
            ENTITIES.register("four_clone_3", id -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.FourGunnerEntity::new, MobCategory.MONSTER)
                    .sized(.72F, 1.95F).eyeHeight(1.66F).clientTrackingRange(8).updateInterval(2)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.FourDuelistEntity>> FOUR_CLONE_4 =
            ENTITIES.register("four_clone_4", id -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.FourDuelistEntity::new, MobCategory.MONSTER)
                    .sized(.62F, 1.85F).eyeHeight(1.65F).clientTrackingRange(8).updateInterval(2)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.FourDuelistTrident>> FOUR_DUELIST_TRIDENT =
            ENTITIES.register("four_duelist_trident", id -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.FourDuelistTrident::new, MobCategory.MISC)
                    .sized(.5F, .5F).noSave().noSummon().clientTrackingRange(8).updateInterval(1)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.FourStormBolt>> FOUR_STORM_BOLT =
            ENTITIES.register("four_storm_bolt", id -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.FourStormBolt::new, MobCategory.MISC)
                    .sized(.18F, .18F).noSave().noSummon().clientTrackingRange(8).updateInterval(4)
                    .build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<com.freshfish.mathmaster.entity.FourPlasmaCharge>> FOUR_PLASMA_CHARGE =
            ENTITIES.register("four_plasma_charge", id -> EntityType.Builder.of(
                    com.freshfish.mathmaster.entity.FourPlasmaCharge::new, MobCategory.MISC)
                    .sized(1.44F, 1.44F).noSave().noSummon().clientTrackingRange(8).updateInterval(4)
                    .build(id.toString()));

    static {
        // Existing prototype entities can still load and save with the new ID.
        ENTITIES.addAlias(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "unfinishedfour"), FOUR.getId());
    }

    public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(BLACK_WRAITH.get(), SpawnPlacementTypes.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlackWraithSpawns::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(FITTING_MANNEQUIN.get(), FractalCitySpawnFloors.PLACEMENT,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, FractalCitySpawnFloors::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                NINE.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ModEntities::checkDigitalMobSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
                EIGHT.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ModEntities::checkDigitalMobSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(SEVEN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> reason != MobSpawnType.NATURAL
                        || level instanceof ServerLevel server && WastelandMobSpawns.canSpawnNaturally(type, server, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(FAIRY_VALLEY_TANK.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                FairyValleyTankSpawns::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(FAIRY_SPIDER_TANK.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                FairyValleyTankSpawns::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(FAIRY_FLOWER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                FairyValleyTankSpawns::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(FAIRY_QXQ.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                FairyValleyTankSpawns::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private static <T extends NineEntity> boolean checkDigitalMobSpawnRules(
            EntityType<T> type,
            net.minecraft.world.level.ServerLevelAccessor level,
            MobSpawnType spawnType,
            net.minecraft.core.BlockPos pos,
            net.minecraft.util.RandomSource random
    ) {
        if (spawnType == MobSpawnType.NATURAL && level instanceof ServerLevel server
                && DigitalDimension.LEVEL.equals(server.dimension())) {
            return WastelandMobSpawns.canSpawnNaturally(type, server, pos, random);
        }
        // Authored trial encounters must not depend on nearby Peano equipment or ambient light.
        // Keep the existing overworld/difficulty rules and all natural-spawn conditions.
        if (spawnType == MobSpawnType.TRIAL_SPAWNER) {
            return Level.OVERWORLD.equals(level.getLevel().dimension())
                    && level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                    && Mob.checkMobSpawnRules(type, level, spawnType, pos, random);
        }
        return Level.OVERWORLD.equals(level.getLevel().dimension())
                && level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                && level.getMaxLocalRawBrightness(pos) <= 5
                && com.freshfish.mathmaster.axiom.AxiomEffectManager
                        .getPeanoSpawnMultiplier(level.getLevel(), pos) > 0.0D
                && Mob.checkMobSpawnRules(type, level, spawnType, pos, random);
    }
}
