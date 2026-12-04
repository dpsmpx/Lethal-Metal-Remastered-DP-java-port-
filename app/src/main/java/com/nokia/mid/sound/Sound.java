package com.nokia.mid.sound;
import android.media.MediaPlayer;
import android.content.res.AssetFileDescriptor;
import com.dpsmpx.lethalmetal.RuntimeBridge;
public final class Sound {
    public static final int SOUND_PLAYING=0,SOUND_STOPPED=1;
    private MediaPlayer player;
    private float gain=1;
    public Sound(byte[] data,int format){} // Nokia ringtone adaptation uses the author's MIDI asset.
    public void setGain(int value){gain=Math.max(0,Math.min(255,value))/255f;}
    public int getState(){return player!=null&&player.isPlaying()?SOUND_PLAYING:SOUND_STOPPED;}
    public void stop(){if(player!=null){player.release();player=null;}}
    public void play(int loops){
        stop();try(AssetFileDescriptor fd=RuntimeBridge.context.getAssets().openFd("theme1.mid")){
            player=new MediaPlayer();player.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());player.setVolume(gain,gain);player.setLooping(loops==0);player.prepare();player.start();
        }catch(Exception e){android.util.Log.w("LethalMetal","Original MIDI playback failed",e);stop();}
    }
}
