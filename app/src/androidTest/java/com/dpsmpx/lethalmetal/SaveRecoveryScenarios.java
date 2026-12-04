package com.dpsmpx.lethalmetal;

import android.content.SharedPreferences;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import settings.Options;
import settings.OptionsStore;
import javax.microedition.rms.RecordStore;

/** Damage fixtures affect only the test installation and restore the old options. */
final class SaveRecoveryScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static final String NAME=OptionsStore.class.getName()+"game";
    private static byte[] value(String s){return s.getBytes(StandardCharsets.UTF_8);}
    private static void raw(String x,String y,String level,String fresh,String sound)throws Exception{
        RecordStore.replaceRecords(NAME,new byte[][]{value(x),value(y),value(level),value(fresh),value(sound)});
    }
    private static void fresh(Options o,int sound){
        check(o.isNewLevel()&&o.getX()==0&&o.getY()==0&&o.getLevelNo()==1&&o.getSound()==sound,"recover checkpoint, retain valid sound");
    }
    static void run()throws Exception{
        OptionsStore store=OptionsStore.getInstance();
        Options old=store.loadGameOptions();
        SharedPreferences prefs=RuntimeBridge.context.getSharedPreferences("original-rms",0);
        try{
            raw("298","129","1","0","1");
            Options actual=store.loadGameOptions();
            check(!actual.isNewLevel()&&actual.getX()==298&&actual.getY()==129&&actual.getSound()==1,"valid checkpoint unchanged");
            raw("400","129","1","0","1");fresh(store.loadGameOptions(),1);
            raw("298","-1","1","0","1");fresh(store.loadGameOptions(),1);
            raw("298","129","11","0","1");fresh(store.loadGameOptions(),1);
            raw("400","129","2","0","1");
            actual=store.loadGameOptions();
            check(actual.getLevelNo()==2&&actual.getX()==400&&!actual.isNewLevel(),"larger campaign map checkpoint accepted");
            raw("298","129","1","9","1");fresh(store.loadGameOptions(),1);
            raw("298","129","1","0","not-a-number");
            actual=store.loadGameOptions();
            check(!actual.isNewLevel()&&actual.getX()==298&&actual.getY()==129&&actual.getSound()==0,"sound corruption must preserve checkpoint");
            raw("298","129","1","0","1");
            check(prefs.edit().putString(NAME+"/1","%%%").commit(),"damage Base64 fixture");
            fresh(store.loadGameOptions(),1);
            raw("298","129","1","0","1");
            check(prefs.edit().putInt(NAME+"/2",123).commit(),"damage typed fixture");
            fresh(store.loadGameOptions(),1);
            raw("298","129","1","0","1");
            check(prefs.edit().remove(NAME+"/3").commit(),"missing record fixture");
            fresh(store.loadGameOptions(),1);
            RecordStore.deleteRecordStore(NAME);fresh(store.loadGameOptions(),0);
            fresh(store.loadGameOptions(),0);
        }finally{store.saveGameOptions(old);}
        System.out.println("PASS: missing/corrupted RMS recovery, bounded checkpoint and independent sound preference");
    }
}
