package com.nokia.mid.sound;

import android.media.MediaPlayer;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioFocusRequest;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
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
    private AudioManager audioManager;
    private AudioManager.OnAudioFocusChangeListener focusListener;
    private Object focusRequest;
    private static final AudioAttributes ATTRIBUTES=new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    private int remaining;
    private boolean persistentMusic,prepared,focusPaused;
    private float gain=1;
    public Sound(byte[] data,int format){
        if(format!=1||data==null)throw new IllegalArgumentException("Unsupported Nokia sound format");
        try(InputStream s=RuntimeBridge.open("/sound.nokia")){
            if(!Arrays.equals(data,ResourceBytes.read(s,4096)))
                throw new IllegalArgumentException("Unknown Nokia ringtone");
        }catch(IOException e){throw new IllegalStateException("Cannot verify original ringtone",e);}
        asset="theme1.wav";
    }
    private Sound(String asset){this.asset=asset;}
    /** New port-only soundtrack, distinct from the original author ringtone. */
    public static Sound gameMusic(){Sound sound=new Sound("dp_music.wav");sound.persistentMusic=true;return sound;}
    public boolean hasFocus(){synchronized(Sound.class){return player!=null&&!focusPaused;}}
    public void setGain(int value){
        synchronized(Sound.class){
            gain=Math.max(0,Math.min(255,value))/255f;
            if(player!=null)player.setVolume(gain,gain);
        }
    }
    public int getState(){synchronized(Sound.class){return player!=null?SOUND_PLAYING:SOUND_STOPPED;}}
    // A focus callback belongs to a single playback attempt, not just a Sound object.
    // Old callbacks delivered after replacement or stop must never stop the new attempt.
    private boolean requestFocus(){
        audioManager=(AudioManager)RuntimeBridge.context.getSystemService(android.content.Context.AUDIO_SERVICE);
        if(audioManager==null)return false;
        focusListener=new AudioManager.OnAudioFocusChangeListener(){
            @Override public void onAudioFocusChange(int change){
                synchronized(Sound.class){
                    if(focusListener!=this||current!=Sound.this)return;
                    // The title cue still stops permanently on loss. Gameplay
                    // music retains a transient focus lease and resumes on gain.
                    if(change==AudioManager.AUDIOFOCUS_LOSS){release();return;}
                    if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT||
                       change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){
                        if(!persistentMusic){release();return;}
                        focusPaused=true;
                        if(prepared&&player!=null)try{player.pause();}catch(IllegalStateException e){release();}
                    }else if(change==AudioManager.AUDIOFOCUS_GAIN&&persistentMusic&&focusPaused){
                        if(!RuntimeBridge.isActive()){release();return;}
                        focusPaused=false;
                        if(prepared&&player!=null)try{player.start();}catch(IllegalStateException e){release();}
                    }
                }
            }
        };
        if(Build.VERSION.SDK_INT>=26){
            focusRequest=Focus26.create(focusListener,persistentMusic);
            return Focus26.request(audioManager,focusRequest)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        return audioManager.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,
            persistentMusic?AudioManager.AUDIOFOCUS_GAIN:AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }
    @android.annotation.TargetApi(26)
    private static final class Focus26 {
        static Object create(AudioManager.OnAudioFocusChangeListener listener,boolean persistent){
            return new AudioFocusRequest.Builder(persistent?AudioManager.AUDIOFOCUS_GAIN:AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(ATTRIBUTES).setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(listener,new Handler(Looper.getMainLooper())).build();
        }
        static int request(AudioManager manager,Object request){
            return manager.requestAudioFocus((AudioFocusRequest)request);
        }
        static void abandon(AudioManager manager,Object request){
            manager.abandonAudioFocusRequest((AudioFocusRequest)request);
        }
    }
    private void release(){
        MediaPlayer old=player;player=null;remaining=0;prepared=false;focusPaused=false;
        AudioManager manager=audioManager;audioManager=null;
        AudioManager.OnAudioFocusChangeListener listener=focusListener;focusListener=null;
        Object request=focusRequest;focusRequest=null;
        if(current==this)current=null;
        try{if(old!=null)old.release();}
        finally{
            if(manager!=null&&listener!=null){
                if(Build.VERSION.SDK_INT>=26&&request!=null)Focus26.abandon(manager,request);
                else manager.abandonAudioFocus(listener);
            }
        }
    }
    public void stop(){synchronized(Sound.class){release();}}
    public static synchronized void stopAll(){if(current!=null)current.release();}
    public void play(int loops){
        if(loops<0)throw new IllegalArgumentException("Negative loop count");
        synchronized(Sound.class){
            if(!RuntimeBridge.isActive())return;
            stopAll();
            try(AssetFileDescriptor fd=RuntimeBridge.context.getAssets().openFd(asset)){
                current=this;
                if(!requestFocus()||!RuntimeBridge.isActive()){release();return;}
                player=new MediaPlayer();remaining=loops;
                player.setAudioAttributes(ATTRIBUTES);
                player.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
                player.setVolume(gain,gain);player.setLooping(loops==0);
                player.setOnPreparedListener(mp->{synchronized(Sound.class){
                    if(player!=mp)return;
                    if(!RuntimeBridge.isActive()){release();return;}
                    prepared=true;
                    if(!focusPaused)try{mp.start();}catch(IllegalStateException e){release();}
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
