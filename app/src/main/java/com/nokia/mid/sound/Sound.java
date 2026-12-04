package com.nokia.mid.sound;

import android.media.MediaPlayer;
import android.media.AudioAttributes;
import android.content.res.AssetFileDescriptor;
import com.dpsmpx.lethalmetal.RuntimeBridge;
import com.dpsmpx.lethalmetal.ResourceBytes;
import java.util.Arrays;
import java.io.InputStream;
import java.io.IOException;

/** Adapter for the single author-provided Nokia ringtone and its original WAV counterpart. */
public final class Sound {
    public static final int SOUND_PLAYING=0,SOUND_STOPPED=1;
    private static Sound current;
    private final String asset;
    private MediaPlayer player;
    private int remaining;
    private float gain=1;
    public Sound(byte[] data,int format){
        if(format!=1||data==null)throw new IllegalArgumentException("Unsupported Nokia sound format");
        try(InputStream s=RuntimeBridge.open("/sound.nokia")){
            if(!Arrays.equals(data,ResourceBytes.read(s,4096)))
                throw new IllegalArgumentException("Unknown Nokia ringtone");
        }catch(IOException e){throw new IllegalStateException("Cannot verify original ringtone",e);}
        asset="theme1.wav";
    }
    public void setGain(int value){
        synchronized(Sound.class){
            gain=Math.max(0,Math.min(255,value))/255f;
            if(player!=null)player.setVolume(gain,gain);
        }
    }
    public int getState(){synchronized(Sound.class){return player!=null?SOUND_PLAYING:SOUND_STOPPED;}}
    private void release(){
        MediaPlayer old=player;player=null;remaining=0;
        if(current==this)current=null;
        if(old!=null)old.release();
    }
    public void stop(){synchronized(Sound.class){release();}}
    public static synchronized void stopAll(){if(current!=null)current.release();}
    public void play(int loops){
        if(loops<0)throw new IllegalArgumentException("Negative loop count");
        synchronized(Sound.class){
            if(!RuntimeBridge.isActive())return;
            stopAll();
            try(AssetFileDescriptor fd=RuntimeBridge.context.getAssets().openFd(asset)){
                player=new MediaPlayer();current=this;remaining=loops;
                player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                player.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
                player.setVolume(gain,gain);player.setLooping(loops==0);
                player.setOnPreparedListener(mp->{synchronized(Sound.class){
                    if(player!=mp)return;
                    if(!RuntimeBridge.isActive()){release();return;}
                    try{mp.start();}catch(IllegalStateException e){release();}
                }});
                player.setOnCompletionListener(mp->{synchronized(Sound.class){
                    if(player!=mp)return;
                    if(remaining>1&&RuntimeBridge.isActive()){
                        remaining--;
                        try{mp.seekTo(0);mp.start();}catch(IllegalStateException e){release();}
                    }else release();
                }});
                player.setOnErrorListener((mp,what,extra)->{synchronized(Sound.class){if(player==mp)release();}return true;});
                player.prepareAsync();
            }catch(Exception e){android.util.Log.w("LethalMetal","Original WAV playback failed",e);release();}
        }
    }
}
