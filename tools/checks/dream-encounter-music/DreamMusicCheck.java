package com.freshfish.mathmaster.ritual;

import java.nio.file.*;
import java.util.ArrayList;

/** Pure playback policy check: no sound device, window or client launch. */
public final class DreamMusicCheck {
    private static int checks;
    private static final class Audio implements ZenosDreamMusicSequence.Audio {
        boolean started,playing=true,canceled;
        float gain;
        public boolean started(){return started;}
        public boolean playing(){return playing&&!canceled;}
        public void volume(float value){gain=value;}
        public void cancel(){canceled=true;}
    }
    public static void main(String[] args)throws Exception {
        var path=Path.of(args[0]);if(Files.exists(path))throw new IllegalStateException("Preserve previous result");
        var voices=new ArrayList<Audio>();var sequence=new ZenosDreamMusicSequence(()->{var a=new Audio();voices.add(a);return a;});
        for(int i=0;i<20;i++)sequence.tick(false,.25);
        require(voices.isEmpty()&&!sequence.running(),"no music before encounter");
        sequence.tick(true,.25);require(voices.size()==1&&sequence.running()&&voices.getFirst().gain==0,"request starts one silent loading stream");
        for(int i=0;i<8;i++)sequence.tick(true,.25);
        require(voices.size()==1&&!voices.getFirst().canceled&&voices.getFirst().gain==0,"loading stream does not restart or fade in early");
        var first=voices.getFirst();first.started=true;for(int i=0;i<4;i++)sequence.tick(true,.25);
        require(first.gain==1,"fade reaches full volume after actual start");
        for(int i=0;i<1200;i++)sequence.tick(true,.25);
        require(voices.size()==1&&first.gain==1,"over two full song lengths and wave gaps retain same native looping stream");
        sequence.tick(false,.25);require(first.gain>.0f&&first.gain<1&&!first.canceled,"fifth-wave handoff begins fade");
        for(int i=0;i<4;i++)sequence.tick(false,.25);
        require(first.canceled&&!sequence.running()&&voices.size()==1,"handoff releases music without a second encounter voice");
        sequence.tick(true,.25);var second=voices.getLast();second.started=true;sequence.tick(true,.25);sequence.reset();
        require(second.canceled&&!sequence.running(),"death/disconnect/world-change reset is immediate");
        var failed=new ArrayList<Audio>();var retry=new ZenosDreamMusicSequence(()->{var a=new Audio();failed.add(a);return a;});
        retry.tick(true,0);for(int i=0;i<20;i++)retry.tick(true,.25);
        require(failed.size()==1&&failed.getFirst().canceled,"failed audio startup has a bounded timeout");
        for(int i=0;i<7;i++)retry.tick(true,.25);require(failed.size()==1,"retry delay prevents repeated requests each tick");
        retry.tick(true,.25);require(failed.size()==2,"startup failure can recover after two seconds");
        var recovered=failed.getLast();recovered.started=true;retry.tick(true,.25);recovered.playing=false;retry.tick(true,.25);
        require(recovered.canceled&&!retry.running(),"unexpected engine stop is cleaned up");
        for(int i=0;i<8;i++)retry.tick(true,.25);
        require(failed.size()==3,"stopped engine stream retries without requiring a new wave");retry.reset();
        var releaseVoices=new ArrayList<Audio>();var release=new ZenosDreamMusicSequence(()->{var a=new Audio();releaseVoices.add(a);return a;});
        require(!release.fadeOut(3)&&!release.running(),"finish without audio never starts a song");
        release.tick(true,0);var tail=releaseVoices.getFirst();tail.started=true;
        for(int i=0;i<4;i++)release.tick(true,.25);
        require(release.fadeOut(3)&&release.owns(tail),"finish releases the existing voice");
        release.tick(false,.25);require(tail.gain>0&&tail.gain<1&&!tail.canceled,"finish first step fades instead of stopping");
        for(int i=0;i<10;i++)release.tick(false,.25);
        require(release.running()&&!tail.canceled&&tail.gain>0,"finish voice survives most of three-second outside-dimension tail");
        release.tick(false,.25);require(!release.running()&&tail.canceled&&releaseVoices.size()==1,"three seconds releases same channel without restart");
        release.tick(false,.25);require(releaseVoices.size()==1,"released music cannot restart outside dream");
        release.tick(true,0);tail=releaseVoices.getLast();tail.started=true;for(int i=0;i<4;i++)release.tick(true,.25);
        release.fadeOut(3);release.tick(false,.25);release.cancelFade();release.tick(true,.25);
        require(!release.releasing()&&tail.gain==1&&!tail.canceled,"protected exit cancellation restores normal music");
        release.fadeOut(3);release.reset();require(!release.running()&&tail.canceled,"disconnect/death reset still stops immediately");
        var text="PASS: "+checks+" headless encounter-music assertions; no audio device or in-game listening validation.";
        Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(path,text);System.out.println(text);
    }
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);checks++;}
}
