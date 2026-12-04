package com.dpsmpx.lethalmetal;
public final class SingleKeyInputTest {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static void event(InputBuffer q,int code,boolean down){
        InputBuffer.Event e=q.poll();check(e!=null&&e.key==code&&e.down==down&&!e.reset,"event "+code+" "+down);
    }
    public static void main(String[] args){
        InputBuffer q=new InputBuffer();
        SingleKeyInput a=new SingleKeyInput(q::offer);
        Object touch=new Object(),otherTouch=new Object();
        Long hardware=123L,alias=456L;
        a.press(touch,54);a.press(hardware,53);a.release(touch);a.release(hardware);
        event(q,54,true);event(q,54,false);event(q,53,true);event(q,53,false);check(q.poll()==null,"stale touch");
        a.press(hardware,53);a.press(alias,53);a.release(hardware);a.release(alias);
        event(q,53,true);event(q,53,false);event(q,53,true);event(q,53,false);check(q.poll()==null,"physical aliases");
        a.press(touch,52);a.press(otherTouch,54);a.release(otherTouch);a.release(touch);
        event(q,52,true);event(q,52,false);event(q,54,true);event(q,54,false);check(q.poll()==null,"no old key restoration");
        a.press(hardware,53);a.press(Long.valueOf(123L),53);event(q,53,true);check(q.poll()==null,"duplicate press");
        a.clear();q.reset();check(q.poll().reset,"focus reset");a.release(hardware);check(q.poll()==null,"stale release after reset");
        a.press(touch,54);a.release(touch);InputBuffer.Event[] tick=q.pollTick();
        check(tick.length==1&&tick[0].down&&tick[0].key==54,"accessibility tap survives tick");
        tick=q.pollTick();check(tick.length==1&&!tick[0].down,"tap release");
        System.out.println("PASS: shared single-key ownership, mixed input, aliases, stale releases and focus reset");
    }
}
