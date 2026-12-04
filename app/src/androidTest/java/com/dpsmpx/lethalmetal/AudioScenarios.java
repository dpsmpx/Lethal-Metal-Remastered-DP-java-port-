package com.dpsmpx.lethalmetal;

import android.content.res.AssetFileDescriptor;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import com.nokia.mid.sound.Sound;
import engine.CFeedback;
import settings.Options;
import settings.OptionsStore;
import java.io.InputStream;

/** Verifies Android can parse the original PCM asset; CI audio output is disabled. */
final class AudioScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static void run()throws Exception{
        byte[] bytes;
        try(InputStream s=RuntimeBridge.open("/sound.nokia")){
            bytes=ResourceBytes.read(s,4096);
        }
        check(bytes.length==52,"original ringtone length");
        Sound sound=new Sound(bytes,1);
        try{new Sound(new byte[0],1);throw new AssertionError("unknown ringtone accepted");}
        catch(IllegalArgumentException expected){}
        MediaExtractor extractor=new MediaExtractor();
        try(AssetFileDescriptor fd=RuntimeBridge.context.getAssets().openFd("theme1.wav")){
            extractor.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
            check(extractor.getTrackCount()==1,"audio track count");
            MediaFormat format=extractor.getTrackFormat(0);
            check("audio/raw".equals(format.getString(MediaFormat.KEY_MIME)),"PCM track");
            check(format.getInteger(MediaFormat.KEY_SAMPLE_RATE)==11025,"sample rate");
            check(format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)==2,"channel count");
            long duration=format.getLong(MediaFormat.KEY_DURATION);
            check(duration>=1940000&&duration<=1960000,"original duration "+duration);
            extractor.selectTrack(0);
            check(extractor.readSampleData(java.nio.ByteBuffer.allocate(65536),0)>0,"read PCM samples");
        }finally{extractor.release();}
        for(String name:new String[]{"music","fire","pickup","hit","lift"}){
            MediaExtractor generated=new MediaExtractor();
            try(AssetFileDescriptor fd=RuntimeBridge.context.getAssets().openFd("dp_"+name+".wav")){
                generated.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
                check(generated.getTrackCount()==1,"generated audio "+name);
                MediaFormat f=generated.getTrackFormat(0);
                check("audio/raw".equals(f.getString(MediaFormat.KEY_MIME)),"generated PCM "+name);
                check(f.getInteger(MediaFormat.KEY_SAMPLE_RATE)==16000,"generated sample rate "+name);
                long duration=f.getLong(MediaFormat.KEY_DURATION);
                check(name.equals("music")?duration>=15900000&&duration<=16100000:duration>100000&&duration<400000,"generated duration "+name);
                generated.selectTrack(0);
                check(generated.readSampleData(java.nio.ByteBuffer.allocate(65536),0)>0,"generated samples "+name);
            }finally{generated.release();}
        }
        OptionsStore store=OptionsStore.getInstance();Options saved=store.loadGameOptions();
        CFeedback feedback=CFeedback.getInstance();
        try{
            feedback.addSound("STIT");feedback.addSound("STIT");
            feedback.setSoundState(true);
            check(feedback.getSoundState()&&store.loadGameOptions().getSound()==1,"sound enabled and saved");
            feedback.setSoundState(false);
            check(!feedback.getSoundState()&&store.loadGameOptions().getSound()==0,"sound disabled and saved");
            sound.stop();check(sound.getState()==Sound.SOUND_STOPPED,"sound stop");
        }finally{feedback.setSoundState(saved.getSound()!=0);store.saveGameOptions(saved);Sound.stopAll();}
        System.out.println("PASS: original ringtone binding, Android PCM parsing, sound preference and stop");
    }
}
