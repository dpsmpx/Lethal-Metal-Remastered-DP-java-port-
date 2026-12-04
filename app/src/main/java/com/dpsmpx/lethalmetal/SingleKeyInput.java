package com.dpsmpx.lethalmetal;

/** UI-thread arbiter shared by touch, accessibility and hardware keys.
 * The latest press replaces the prior one; stale releases never affect its owner.
 * No restoration of an older held key: the original interface is single-key.
 */
final class SingleKeyInput {
    interface Sink { void send(int key,boolean down); }
    private final Sink sink;
    private Object owner;
    private int code;
    SingleKeyInput(Sink sink){this.sink=sink;}
    void press(Object next,int key){
        if(next==null||key==0)throw new IllegalArgumentException("key owner");
        if(next.equals(owner)&&key==code)return;
        if(owner!=null)sink.send(code,false);
        owner=next;code=key;sink.send(code,true);
    }
    void release(Object source){
        if(source==null||!source.equals(owner))return;
        sink.send(code,false);clear();
    }
    void releaseHardwareDevice(int id){
        if(owner instanceof Long && (int)(((Long)owner).longValue()>>32)==id)release(owner);
    }
    /** Lifecycle also resets the downstream InputBuffer; never replay held input. */
    void clear(){owner=null;code=0;}
}
