package com.nokia.mid.sound;
import android.media.MediaPlayer;
import android.content.res.AssetFileDescriptor;
import com.dpsmpx.lethalmetal.RuntimeBridge;

public final class Sound {
    public static final int SOUND_PLAYING=0,SOUND_STOPPED=1;
    private static Sound current;
    private MediaPlayer player;
    private float gain=1;
    public Sound(byte[] data,int format){} // The upstream MIDI substitutes the absent STIT chunk.
    public void setGain(int value){synchronized(Sound.class){gain=Math.max(0,Math.min(255,value))/255f;}}
    public int getState(){synchronized(Sound.class){return player!=null?SOUND_PLAYING:SOUND_STOPPED;}}
    private void release(){if(player!=null){player.release();player=null;}if(current==this)current=null;}
    public void stop(){synchronized(Sound.class){release();}}
    public static synchronized void stopAll(){if(current!=null)current.release();}
    public void play(int loops){
        synchronized(Sound.class){
            if(!RuntimeBridge.isActive())return;
            stopAll();
            try(AssetFileDescriptor fd=RuntimeBridge.context.getAssets().openFd("theme1.mid")){
                player=new MediaPlayer();current=this;
                player.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
                player.setVolume(gain,gain);player.setLooping(loops==0);
                player.setOnPreparedListener(mp->{synchronized(Sound.class){if(player==mp){if(RuntimeBridge.isActive())mp.start();else release();}}});
                player.setOnCompletionListener(mp->{synchronized(Sound.class){if(player==mp)release();}});
                player.setOnErrorListener((mp,what,extra)->{synchronized(Sound.class){if(player==mp)release();}return true;});
                player.prepareAsync();
            }catch(Exception e){android.util.Log.w("LethalMetal","Original MIDI playback failed",e);release();}
        }
    }
}
