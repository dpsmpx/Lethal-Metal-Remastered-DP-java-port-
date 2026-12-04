package com.dpsmpx.lethalmetal;

import android.app.Instrumentation;
import android.media.AudioManager;
import com.nokia.mid.sound.Sound;
import java.io.InputStream;
import java.lang.reflect.Field;

/** Actual MediaPlayer/focus acquisition plus synthetic loss callbacks.
 * Emulator audio is disabled; audible output is still a manual hardware gate.
 */
final class AudioFocusScenarios {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static AudioManager.OnAudioFocusChangeListener listener(Sound sound){
        try{
            Field field=Sound.class.getDeclaredField("focusListener");field.setAccessible(true);
            return (AudioManager.OnAudioFocusChangeListener)field.get(sound);
        }catch(Exception e){throw new AssertionError(e);}
    }
    static void run(Instrumentation ins)throws Exception{
        byte[] data;
        try(InputStream stream=RuntimeBridge.open("/sound.nokia")){
            data=ResourceBytes.read(stream,4096);
        }
        Sound sound=new Sound(data,1),other=new Sound(data,1);
        final String[] outcome={"not_completed"};
        ins.runOnMainSync(()->{
            Sound.stopAll();
            try{
                check(RuntimeBridge.isActive(),"audio test active Activity");
                sound.play(0);
                if(sound.getState()==Sound.SOUND_STOPPED){
                    // Android can legitimately deny focus. No stale lease is allowed.
                    check(listener(sound)==null,"focus denial cleanup");
                    outcome[0]="unavailable";
                    System.out.println("QA audio focus acquisition unavailable; loss-callback checks skipped");
                    return;
                }
                AudioManager.OnAudioFocusChangeListener stale=listener(sound);
                check(stale!=null,"playback owns focus listener");
                sound.play(0);
                check(sound.getState()==Sound.SOUND_PLAYING,"replacement playback");
                AudioManager.OnAudioFocusChangeListener live=listener(sound);
                check(live!=null&&live!=stale,"new playback attempt owns a distinct listener");
                stale.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS);
                check(sound.getState()==Sound.SOUND_PLAYING,"stale loss must not stop replacement");
                live.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK);
                check(sound.getState()==Sound.SOUND_STOPPED&&listener(sound)==null,"current loss releases focus and player");
                live.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN);
                check(sound.getState()==Sound.SOUND_STOPPED,"no automatic replay on gain");
                other.play(0);
                if(other.getState()==Sound.SOUND_PLAYING){
                    AudioManager.OnAudioFocusChangeListener last=listener(other);
                    check(last!=null,"other playback focus");
                    Sound.stopAll();
                    check(other.getState()==Sound.SOUND_STOPPED&&listener(other)==null,"stopAll releases owner");
                    last.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN);
                    check(other.getState()==Sound.SOUND_STOPPED,"stale gain ignored");
                }else check(listener(other)==null,"second focus denial cleanup");
                Sound music=Sound.gameMusic();
                try{
                    music.play(0);
                    if(music.hasFocus()){
                        AudioManager.OnAudioFocusChangeListener callback=listener(music);
                        callback.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
                        check(!music.hasFocus()&&music.getState()==Sound.SOUND_PLAYING,"music retains transient focus lease");
                        callback.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN);
                        check(music.hasFocus(),"music resumes on focus gain");
                        callback.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS);
                        check(music.getState()==Sound.SOUND_STOPPED&&!music.hasFocus(),"permanent loss stops music");
                    }
                }finally{music.stop();}
                outcome[0]="pass";
                System.out.println("PASS: audio focus replacement, loss, stale callback and stop cleanup");
            }finally{sound.stop();other.stop();Sound.stopAll();}
        });
        java.io.File dir=new java.io.File(ins.getTargetContext().getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"audio report directory");
        try(java.io.PrintWriter report=new java.io.PrintWriter(new java.io.File(dir,"audio-focus.txt"),"UTF-8")){
            report.println("focus_callback_test="+outcome[0]);
            report.println("audible_output_verified=false");
            check(!report.checkError(),"audio report");
        }
    }
}
