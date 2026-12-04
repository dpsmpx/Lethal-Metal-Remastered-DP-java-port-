package com.dpsmpx.lethalmetal;

/** Pure layout sizing; original aspect ratio with a touch area floor when space permits. */
public final class KeypadLayout {
    private KeypadLayout(){}
    public static int gameHeight(int width,int height,int minKeypad){
        if(width<=0||height<=0)return 0;
        int aspect=(int)Math.min(height,((long)width*65+95)/96);
        // In extremely short multi-window bounds keep at least 40% for the scene.
        int reserve=Math.min(Math.max(0,minKeypad),(int)((long)height*60/100));
        return Math.max(0,Math.min(aspect,height-reserve));
    }
}
