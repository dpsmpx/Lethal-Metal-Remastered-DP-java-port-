package com.dpsmpx.lethalmetal;
import java.util.ArrayDeque;
import java.util.HashSet;

/** Single-key legacy engine: keep a short tap alive for at least one simulation tick. */
public final class InputBuffer {
    public static final class Event {
        public final int key;
        public final boolean down, reset;
        Event(int key,boolean down,boolean reset){this.key=key;this.down=down;this.reset=reset;}
    }
    private final ArrayDeque<Event> pending = new ArrayDeque<>();
    private final HashSet<Integer> held = new HashSet<>();
    public synchronized void offer(int key, boolean down){
        if(pending.size()>=64) reset();
        if(down ? !held.add(key) : !held.remove(key)) return;
        pending.add(new Event(key,down,false));
    }
    public synchronized Event poll(){return pending.poll();}
    private static final Event[] EMPTY = new Event[0];

    /** Consume preceding releases and at most one press per tick.
     * A press always survives until the next simulation tick, even for a quick tap.
     */
    public synchronized Event[] pollTick(){return pollTick(false);}

    private static boolean movement(Event e){
        return !e.reset&&(e.key==52||e.key==54||e.key==55||e.key==57);
    }

    /** Gameplay only: when multiple movement presses accumulate before one tick,
     * keep the latest direction within the leading movement block. A single tap
     * still gets its own tick. Never cross an action, reset or menu event. */
    public synchronized Event[] pollTick(boolean latestMovement){
        if(pending.isEmpty())return EMPTY;
        if(latestMovement){
            int index=0,lastPress=-1,presses=0;
            for(Event e:pending){
                if(!movement(e))break;
                if(e.down){lastPress=index;presses++;}
                index++;
            }
            if(presses>1){
                java.util.ArrayList<Event> batch=new java.util.ArrayList<>();
                for(int i=0;i<lastPress;i++){
                    Event e=pending.removeFirst();
                    // Releases may refer to a key already delivered in a prior tick.
                    if(!e.down)batch.add(e);
                }
                batch.add(pending.removeFirst());
                return batch.toArray(new Event[0]);
            }
        }
        java.util.ArrayList<Event> batch=new java.util.ArrayList<>();
        while(!pending.isEmpty()){
            Event e=pending.removeFirst();
            batch.add(e);
            if(e.down||e.reset)break;
        }
        return batch.toArray(new Event[0]);
    }
    public synchronized void reset(){discard();pending.add(new Event(0,false,true));}
    /** A screen transition already clears engine input on its own thread. */
    public synchronized void discard(){pending.clear();held.clear();}
}
