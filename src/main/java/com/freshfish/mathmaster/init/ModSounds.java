package com.freshfish.mathmaster.init;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.CityHusk;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, MathMaster.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> SIX_AMBIENT = register("entity.six.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SIX_ATTACK = register("entity.six.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> SIX_HURT = register("entity.six.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SIX_DEATH = register("entity.six.death");

    public static final DeferredHolder<SoundEvent, SoundEvent> SEVEN_AMBIENT = register("entity.seven.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEVEN_ALERT = register("entity.seven.alert");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEVEN_ATTACK = register("entity.seven.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEVEN_HURT = register("entity.seven.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEVEN_DEATH = register("entity.seven.death");

    public static final DeferredHolder<SoundEvent, SoundEvent> NINE_AMBIENT = register("entity.nine.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> NINE_ALERT = register("entity.nine.alert");
    public static final DeferredHolder<SoundEvent, SoundEvent> NINE_ATTACK = register("entity.nine.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> NINE_HURT = register("entity.nine.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> NINE_DEATH = register("entity.nine.death");

    private static final ResourceLocation FAIRY_TANK_CHARGE_ID =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "entity.fairy_valley_tank.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_TANK_CHARGE =
            SOUND_EVENTS.register(FAIRY_TANK_CHARGE_ID.getPath(), () -> SoundEvent.createFixedRangeEvent(FAIRY_TANK_CHARGE_ID, 36F));
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_JET_SIREN = registerRanged("entity.fairy_canard_jet.siren", 70F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_JET_FLYOVER = registerRanged("entity.fairy_canard_jet.flyover", 72F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_JET_IMPACT = registerRanged("entity.fairy_canard_jet.impact", 72F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_MUSIC_BOX_EVEN = registerRanged("entity.fairy_flower_music_box.even", 24F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_MUSIC_BOX_TRIANGULAR = registerRanged("entity.fairy_flower_music_box.triangular", 24F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_MUSIC_BOX_FIBONACCI = registerRanged("entity.fairy_flower_music_box.fibonacci", 24F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_ULTIMATE_DRAW = registerRanged("entity.fairy_flower.ultimate_draw", 28F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_ULTIMATE_TIDE = registerRanged("entity.fairy_flower.ultimate_tide", 30F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_LEAF_HONE = registerRanged("entity.fairy_flower.leaf_hone", 20F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FITTING_MANNEQUIN_STEP =
            registerRanged("entity.fitting_mannequin.step", 14F);
    public static final DeferredHolder<SoundEvent, SoundEvent> CITY_HUSK_STEP =
            registerRanged("entity.city_husk.step", CityHusk.FOOTFALL_RANGE);
    public static final DeferredHolder<SoundEvent, SoundEvent> CITY_HUSK_ROAR =
            registerRanged("entity.city_husk.roar", 38F);
    public static final DeferredHolder<SoundEvent, SoundEvent> CITY_HUSK_GROWL =
            registerRanged("entity.city_husk.growl", 28F);
    public static final DeferredHolder<SoundEvent, SoundEvent> CITY_HUSK_HEARTBEAT =
            register("entity.city_husk.heartbeat");
    public static final DeferredHolder<SoundEvent, SoundEvent> FITTING_MANNEQUIN_BLINK_DRAW =
            registerRanged("entity.fitting_mannequin.blink_draw", 28F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FITTING_MANNEQUIN_BLINK_ARRIVE =
            registerRanged("entity.fitting_mannequin.blink_arrive", 12F);
    public static final DeferredHolder<SoundEvent, SoundEvent> BLACK_WRAITH_DRAW =
            registerRanged("entity.black_wraith.draw", 20F);
    public static final DeferredHolder<SoundEvent, SoundEvent> BLACK_WRAITH_ARRIVE =
            registerRanged("entity.black_wraith.arrive", 16F);
    public static final DeferredHolder<SoundEvent, SoundEvent> BLACK_WRAITH_RAGE_SCREAM =
            registerRanged("entity.black_wraith.rage_scream", 28F);
    public static final DeferredHolder<SoundEvent, SoundEvent> BLACK_WRAITH_DASH_ROAR =
            registerRanged("entity.black_wraith.dash_roar", 23F);
    public static final DeferredHolder<SoundEvent, SoundEvent> BLACK_WRAITH_DASH_ROAR_2 =
            registerRanged("entity.black_wraith.dash_roar_2", 23F);
    public static final DeferredHolder<SoundEvent, SoundEvent> BLACK_WRAITH_DASH_ROAR_3 =
            registerRanged("entity.black_wraith.dash_roar_3", 23F);
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_VALLEY_FAIRYTALE = register("music.fairy_valley.fairytale");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_VALLEY_REVERSE = register("music.fairy_valley.reverse");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIGITAL_BARREN_PLAIN = register("music.digital_dimension.barren_plain");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIGITAL_INVERTED_CITY = register("music.digital_dimension.the_inverted_city");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIGITAL_CITY_HUNT = register("music.digital_dimension.the_hunt_through_impossible");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIGITAL_PASTORAL_TO_SCAFFOLD = register("music.digital_dimension.pastoral_to_scaffold");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIGITAL_PRESSURE = register("music.digital_dimension.pressure_of_an_empty_room");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIGITAL_PRAYER = register("music.digital_dimension.the_unending_prayer");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIGITAL_FRACTURED_AXIOM = register("music.digital_dimension.fractured_axiom");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURT_AWAKENING = register("music.digital_dimension.court_awakening");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLE_RISE = register("weather.sole_moon.rise");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLE_SWALLOW = register("weather.sole_moon.swallow");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLE_HUSH = register("weather.sole_moon.hush");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLE_FISSURE = register("weather.sole_moon.fissure");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLE_TEETH = register("weather.sole_moon.teeth");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLE_GAZE = register("weather.sole_moon.gaze");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLE_SNAP = register("weather.sole_moon.snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRIMSON_DESCENT = register("weather.crimson_moon.descent");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRIMSON_TIDE = register("weather.crimson_moon.tide");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRIMSON_BOIL = register("weather.crimson_moon.boil");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRIMSON_LIFT = register("weather.crimson_moon.lift");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRIMSON_EYES = register("weather.crimson_moon.eyes");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRIMSON_STARE = register("weather.crimson_moon.stare");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRIMSON_HUSH = register("weather.crimson_moon.hush");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRIMSON_ECHO = register("weather.crimson_moon.echo");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEVE_PHASE_TWO_MUSIC = register("music.steve.phase_two");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEVE_PHASE_TWO_IMPACT = register("entity.steve.phase_two_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEVE_ABSORPTION = register("entity.steve.absorption");

    public static final DeferredHolder<SoundEvent, SoundEvent> EIGHT_AMBIENT = register("entity.eight.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> EIGHT_ALERT = register("entity.eight.alert");
    public static final DeferredHolder<SoundEvent, SoundEvent> EIGHT_ATTACK = register("entity.eight.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> EIGHT_HURT = register("entity.eight.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> EIGHT_DEATH = register("entity.eight.death");

    public static final DeferredHolder<SoundEvent, SoundEvent> DIGITAL_POLLUTION_WHISPER =
            register("ui.digital_pollution.whisper");

    public static final DeferredHolder<SoundEvent, SoundEvent> N_ALTAR_BLOOD_SACRIFICE = register("music.n_altar.blood_sacrifice");
    public static final DeferredHolder<SoundEvent, SoundEvent> N_ALTAR_OUTRO = register("music.n_altar.outro");

    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_AMBIENT = register("entity.geometry_holder.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_HURT = register("entity.geometry_holder.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_DEATH = register("entity.geometry_holder.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_ALERT = register("entity.geometry_holder.alert");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_PHASE_TWO = register("entity.geometry_holder.phase_two");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_HALO_CHARGE = register("entity.geometry_holder.halo_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_HALO_RELEASE = register("entity.geometry_holder.halo_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_PRISON_CHARGE = register("entity.geometry_holder.prison_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_PRISON_CUT = register("entity.geometry_holder.prison_cut");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_BEAM_CHARGE = register("entity.geometry_holder.beam_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_BEAM_FIRE = register("entity.geometry_holder.beam_fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_BEAM_SUSTAIN = register("entity.geometry_holder.beam_sustain");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_BOMB_THROW = register("entity.geometry_holder.bomb_throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_BOMB_EXPLODE = register("entity.geometry_holder.bomb_explode");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_CROSS_CHARGE = register("entity.geometry_holder.cross_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_CROSS_SWEEP = register("entity.geometry_holder.cross_sweep");

    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_BOMB_CHARGE = register("entity.geometry_holder.bomb_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> FOUR_PORTAL_WARNING = register("entity.four.portal_warning");
    public static final DeferredHolder<SoundEvent, SoundEvent> FOUR_COLUMN_START = register("entity.four.column_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> FOUR_COLUMN_PULSE = register("entity.four.column_pulse");
    public static final DeferredHolder<SoundEvent, SoundEvent> FOUR_COLUMN_REVEAL = register("entity.four.column_reveal");
    public static final DeferredHolder<SoundEvent, SoundEvent> FOUR_MUSIC_ONE = register("music.four.phase_one");
    public static final DeferredHolder<SoundEvent, SoundEvent> FOUR_MUSIC_TWO = register("music.four.phase_two");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_MUSIC_ONE = register("music.geometry_holder.phase_one");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_MUSIC_TWO = register("music.geometry_holder.phase_two");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_OUTRO_ONE = register("music.geometry_holder.outro_one");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEOMETRY_OUTRO_TWO = register("music.geometry_holder.outro_two");

    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_ROAR = register("entity.algebra_condemned.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_SUMMON_WINDUP = register("entity.algebra_condemned.summon_windup");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_SUMMON_RELEASE = register("entity.algebra_condemned.summon_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_CHARGE_WINDUP = register("entity.algebra_condemned.charge_windup");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_CHARGE_RELEASE = register("entity.algebra_condemned.charge_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_FIREBALL_WINDUP = register("entity.algebra_condemned.fireball_windup");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_FIREBALL_RELEASE = register("entity.algebra_condemned.fireball_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_FIREBALL_EXPLODE = register("entity.algebra_condemned.fireball_explode");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_ORBIT_SUMMON = register("entity.algebra_condemned.orbit_summon");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_ORBIT_RELEASE = register("entity.algebra_condemned.orbit_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_ORBIT_EXPLODE = register("entity.algebra_condemned.orbit_explode");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_SENTENCE_WINDUP = register("entity.algebra_condemned.sentence_windup");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_SENTENCE_RELEASE = register("entity.algebra_condemned.sentence_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_REST = register("entity.algebra_condemned.rest");

    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_MUSIC_1 = register("music.algebra_condemned.track_1");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_MUSIC_2 = register("music.algebra_condemned.track_2");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_MUSIC_3 = register("music.algebra_condemned.track_3");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_MUSIC_4 = register("music.algebra_condemned.track_4");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_ENDING_1 = register("music.algebra_condemned.ending_1");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_ENDING_2 = register("music.algebra_condemned.ending_2");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_ENDING_3 = register("music.algebra_condemned.ending_3");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALGEBRA_ENDING_4 = register("music.algebra_condemned.ending_4");

    public static final DeferredHolder<SoundEvent, SoundEvent> REFUTATION_SHIELD_PARRY = register("item.refutation_shield.parry");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEVE_PARRY = register("entity.steve.parry");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIME_PISTOL_COUNT = register("item.prime_pistol.count");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIME_PISTOL_FAIL = register("item.prime_pistol.fail");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIME_PISTOL_FIRE = register("item.prime_pistol.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> FOURIER_DECOMPOSITION = register("jukebox.fourier_decomposition");
    public static final DeferredHolder<SoundEvent, SoundEvent> LUOSHU_SHUTTER = register("block.luoshu_developing_table.shutter");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZENOS_DREAM_ENCOUNTER = register("music.zenos_dream.encounter");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZENOS_DREAM_PARKOUR = register("music.zenos_dream.parkour");

    private ModSounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> register(String path) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, path);
        return SOUND_EVENTS.register(path, () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> registerRanged(String path, float range) {
        var id = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, path);
        return SOUND_EVENTS.register(path, () -> SoundEvent.createFixedRangeEvent(id, range));
    }
}
