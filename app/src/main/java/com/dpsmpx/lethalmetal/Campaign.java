package com.dpsmpx.lethalmetal;

import java.io.InputStream;

/** The native campaign contains exactly ten generated, validated map assets. */
public final class Campaign {
    public static final int COUNT=10;
    private Campaign(){}
    public static boolean validCheckpoint(int level,int x,int y){
        if(level<1||level>COUNT||x<0||y<0)return false;
        try(InputStream map=RuntimeBridge.open("/map"+level+".map")){
            int w=map.read(),h=map.read();
            return w>=25&&h>=5&&x<w*16&&y<h*16;
        }catch(Exception e){return false;}
    }
}
