package com.dpsmpx.lethalmetal;

/** Convert normalized analog/hat axes to one legacy direction. Hysteresis
 * rejects drift and avoids oscillation at diagonal boundaries. */
final class AnalogDirection {
    private int key;
    int update(float x,float y,float hatX,float hatY){
        if(!Float.isFinite(x))x=0;if(!Float.isFinite(y))y=0;
        if(!Float.isFinite(hatX))hatX=0;if(!Float.isFinite(hatY))hatY=0;
        if(Math.max(Math.abs(hatX),Math.abs(hatY))>=0.55f){x=hatX;y=hatY;}
        float ax=Math.abs(x),ay=Math.abs(y);
        float current=key==52?-x:key==54?x:key==50?-y:key==56?y:0;
        if(current>=0.35f&&Math.max(ax,ay)<=current+0.10f)return key;
        if(Math.max(ax,ay)<0.55f){
            if(current<0.35f)key=0;
            return key;
        }
        key=ax>=ay?(x<0?52:54):(y<0?50:56);
        return key;
    }
    int key(){return key;}
}
