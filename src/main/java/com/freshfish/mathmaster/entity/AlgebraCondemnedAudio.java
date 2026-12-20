package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Short positional cues; windups are owned by the client's cancellable sound channel. */
public final class AlgebraCondemnedAudio {
    private AlgebraCondemnedAudio() {}
    public enum Cue {
        ROAR(ModSounds.ALGEBRA_ROAR, 1.5F),
        SUMMON_WINDUP(ModSounds.ALGEBRA_SUMMON_WINDUP, .65F),
        SUMMON_RELEASE(ModSounds.ALGEBRA_SUMMON_RELEASE, .9F),
        CHARGE_WINDUP(ModSounds.ALGEBRA_CHARGE_WINDUP, .85F),
        CHARGE_RELEASE(ModSounds.ALGEBRA_CHARGE_RELEASE, 1.1F),
        FIREBALL_WINDUP(ModSounds.ALGEBRA_FIREBALL_WINDUP, .85F),
        FIREBALL_RELEASE(ModSounds.ALGEBRA_FIREBALL_RELEASE, 1F),
        FIREBALL_EXPLODE(ModSounds.ALGEBRA_FIREBALL_EXPLODE, 1.15F),
        ORBIT_SUMMON(ModSounds.ALGEBRA_ORBIT_SUMMON, .8F),
        ORBIT_RELEASE(ModSounds.ALGEBRA_ORBIT_RELEASE, .65F),
        ORBIT_EXPLODE(ModSounds.ALGEBRA_ORBIT_EXPLODE, .8F),
        SENTENCE_WINDUP(ModSounds.ALGEBRA_SENTENCE_WINDUP, 1F),
        SENTENCE_RELEASE(ModSounds.ALGEBRA_SENTENCE_RELEASE, 1.5F),
        REST(ModSounds.ALGEBRA_REST, .55F);

        private final DeferredHolder<SoundEvent, SoundEvent> sound;
        public final float volume;
        Cue(DeferredHolder<SoundEvent, SoundEvent> sound, float volume) { this.sound = sound; this.volume = volume; }
        public SoundEvent sound() { return sound.get(); }
        public void play(Entity source) { play(source, source.getBoundingBox().getCenter()); }
        public void play(Entity source, Vec3 position) {
            if (source.level().isClientSide || source.isSilent()
                    || source instanceof Projectile ball && ball.getOwner() != null && ball.getOwner().isSilent()) return;
            Entity owner = source instanceof Projectile ball ? ball.getOwner() : source;
            float gain = owner instanceof AlgebraCondemnedEntity boss ? boss.shortAudioGain(this) : 1F;
            source.level().playSound(null, position.x, position.y, position.z, sound(), SoundSource.HOSTILE, volume * gain, 1F);
        }
    }
}
