package com.dpsmpx.lethalmetal;

/** Buffer a new jump/fire/roll tap briefly until its animation can start.
 * Continuous input still drives the original per-tick state machine. A different
 * key or a screen/lifecycle transition cancels the queued intent.
 */
public final class ActionBuffer {
    private static final int FIRE=256,JUMP_LEFT=8192,JUMP_RIGHT=16384;
    private static final int ROLL_LEFT=64,ROLL_RIGHT=128;
    private static int window(int mask){
        if(mask==FIRE||mask==JUMP_LEFT||mask==JUMP_RIGHT)return 8;
        if(mask==ROLL_LEFT||mask==ROLL_RIGHT)return 5;
        return 0;
    }
    private int previous,pending,remaining;
    public int select(int mask){
        if(mask!=0&&mask!=previous){
            pending=0;remaining=0;
            remaining=window(mask);
            if(remaining>0)pending=mask;
        }
        previous=mask;
        int selected=mask!=0?mask:remaining>0?pending:0;
        if(remaining>0&&--remaining==0)pending=0;
        return selected;
    }
    /** A real release arms the next tap even when release/down share a tick. */
    public void released(int mask){if(previous==mask)previous=0;}
    public void observe(boolean accepted){if(accepted)cancelPending();}
    public void cancelPending(){pending=0;remaining=0;}
    public void clear(){previous=pending=remaining=0;}
}
