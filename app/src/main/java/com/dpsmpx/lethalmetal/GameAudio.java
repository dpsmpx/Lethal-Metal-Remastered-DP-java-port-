package com.dpsmpx.lethalmetal;

import android.media.AudioAttributes;
import android.media.SoundPool;
import com.nokia.mid.sound.Sound;
import java.util.HashMap;
import java.util.HashSet;

/** Game-state audio; original startup ringtone remains separate. */
public final class GameAudio {
    private static Sound music;
    private static SoundPool effects;
    private static final HashMap<String,Integer> ids=new HashMap<>();
    private static final HashSet<Integer> ready=new HashSet<>();
    private static boolean playing;
    private static boolean effectsPaused;
    private GameAudio(){}
    public static synchronized void sync(boolean enabled,boolean game){
        if(!enabled||!game||!RuntimeBridge.isActive()){if(playing)stop();return;}
        if(playing){
            if(effects!=null&&music!=null){
                boolean pause=!music.hasFocus();
                if(pause!=effectsPaused){
                    effectsPaused=pause;
                    if(pause)effects.autoPause();else effects.autoResume();
                }
            }
            return;
        }
        playing=true;
        music=Sound.gameMusic();music.setGain(100);music.play(0);
        try{
            effects=new SoundPool.Builder().setMaxStreams(4)
                .setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            effects.setOnLoadCompleteListener((pool,id,status)->{
                synchronized(GameAudio.class){if(pool==effects&&status==0)ready.add(id);}
            });
            for(String name:new String[]{"fire","pickup","hit","lift"}){
                try(android.content.res.AssetFileDescriptor fd=RuntimeBridge.context.getAssets().openFd("dp_"+name+".wav")){
                    ids.put(name,effects.load(fd,1));
                }
            }
        }catch(Exception e){android.util.Log.w("LethalMetal","Effects setup failed",e);}
    }
    public static synchronized void effect(String name){
        if(!playing||!RuntimeBridge.isActive()||music==null||!music.hasFocus()||effects==null)return;
        Integer id=ids.get(name);
        if(id!=null&&ready.contains(id))effects.play(id,.65f,.65f,1,0,1);
    }
    public static synchronized void stop(){
        playing=false;effectsPaused=false;
        if(music!=null){music.stop();music=null;}
        if(effects!=null){effects.release();effects=null;}
        ids.clear();ready.clear();
    }
}
