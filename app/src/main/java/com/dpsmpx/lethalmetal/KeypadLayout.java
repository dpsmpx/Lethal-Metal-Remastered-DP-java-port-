package com.dpsmpx.lethalmetal;

/** Pure layout sizing; original aspect ratio with a touch area floor when space permits. */
public final class KeypadLayout {
    private KeypadLayout(){}
    public static final int DEFAULT_PERCENT=65;
    public static int keypadHeight(int remaining,int minKeypad,int spacer,int percent){
        int max=Math.max(0,remaining-Math.min(spacer,Math.max(0,remaining/5)));
        int min=Math.min(max,Math.max(0,minKeypad));
        return Math.max(min,Math.min(max,(int)((long)max*Math.max(40,Math.min(100,percent))/100)));
    }
    public static int gameHeight(int width,int height,int minKeypad){
        if(width<=0||height<=0)return 0;
        int aspect=(int)Math.min(height,((long)width*65+95)/96);
        // In extremely short multi-window bounds keep at least 40% for the scene.
        int reserve=Math.min(Math.max(0,minKeypad),(int)((long)height*60/100));
        return Math.max(0,Math.min(aspect,height-reserve));
    }
}
