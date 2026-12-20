package com.freshfish.mathmaster.ritual;

/** Single native looping stream with bounded startup retries, handoff fade and explicit finish release. */
public final class ZenosDreamMusicSequence {
    public interface Audio {
        boolean started(); boolean playing(); void volume(float gain); void cancel();
    }
    @FunctionalInterface public interface Player { Audio play(); }
    private final Player player;
    private Audio audio;
    private float gain;
    private double age,retry;
    private double releaseLeft,releaseDuration;
    private float releaseGain;
    public ZenosDreamMusicSequence(Player player) { this.player=player; }
    public boolean running() { return audio!=null; }
    public boolean owns(Audio candidate) { return audio==candidate; }
    public boolean releasing() { return audio!=null&&releaseLeft>0; }
    public boolean fadeOut(double seconds) {
        if(audio==null||!audio.started()||!audio.playing())return false;
        releaseLeft=releaseDuration=Math.max(.01,seconds);releaseGain=gain;return true;
    }
    public void cancelFade() { releaseLeft=releaseDuration=0; }
    public void tick(boolean requested, double seconds) {
        double dt=Double.isFinite(seconds)?Math.max(0,Math.min(.25,seconds)):0;
        if(releasing()) {
            if(!audio.playing()) {reset();return;}
            releaseLeft=Math.max(0,releaseLeft-dt);
            gain=releaseGain*(float)(releaseLeft/releaseDuration);audio.volume(gain);
            if(releaseLeft==0)reset();
            return; // A released voice never starts a replacement stream or retries outside the dream.
        }
        retry=Math.max(0,retry-dt);
        if(audio!=null) {
            age+=dt;
            if(audio.started()&&!audio.playing() || !audio.started()&&age>=5) {
                audio.cancel();audio=null;gain=0;retry=2;
            }
        }
        if(audio==null && requested && retry==0) {audio=player.play();age=0;gain=0;}
        if(audio==null)return;
        if(!audio.started() && requested)return;
        gain=requested?Math.min(1,gain+(float)dt):Math.max(0,gain-(float)dt);
        audio.volume(gain);
        if(!requested&&gain==0) {audio.cancel();audio=null;age=0;}
    }
    public void reset() { if(audio!=null)audio.cancel();audio=null;gain=0;age=0;retry=0;cancelFade(); }
}
