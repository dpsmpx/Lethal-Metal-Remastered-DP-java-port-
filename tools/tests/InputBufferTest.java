import com.dpsmpx.lethalmetal.InputBuffer;
public final class InputBufferTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        InputBuffer q=new InputBuffer();
        q.offer(52,true);q.offer(52,true);q.offer(52,false);
        InputBuffer.Event e=q.poll();check(e.key==52&&e.down);
        e=q.poll();check(e.key==52&&!e.down);check(q.poll()==null);
        q.offer(-7,true);q.offer(-7,false);
        check(q.poll().key==-7);check(!q.poll().down);
        q.offer(54,true);q.reset();check(q.poll().reset);q.offer(54,false);check(q.poll()==null);
        q.offer(54,true);check(q.poll().down);
        q.reset();q.poll();for(int i=0;i<80;i++)q.offer(i,true);
        int n=0;boolean reset=false;while((e=q.poll())!=null){n++;reset|=e.reset;}
        check(n<=64&&reset);
        q.reset();q.pollTick();
        q.offer(52,true);q.offer(52,false);q.offer(54,true);q.offer(54,false);
        InputBuffer.Event[] tick=q.pollTick();
        check(tick.length==1&&tick[0].key==52&&tick[0].down);
        tick=q.pollTick();
        check(tick.length==2&&tick[0].key==52&&!tick[0].down&&tick[1].key==54&&tick[1].down);
        tick=q.pollTick();check(tick.length==1&&tick[0].key==54&&!tick[0].down);
        check(q.pollTick().length==0);
        q.offer(53,true);q.offer(53,false);q.offer(53,true);q.offer(53,false);
        check(q.pollTick().length==1);
        tick=q.pollTick();check(tick.length==2&&!tick[0].down&&tick[1].down);
        check(q.pollTick().length==1);
        q.offer(54,true);q.reset();q.offer(50,true);
        tick=q.pollTick();check(tick.length==1&&tick[0].reset);
        tick=q.pollTick();check(tick.length==1&&tick[0].key==50&&tick[0].down);
        // Gameplay movement burst: preserve releases but select latest direction.
        q.discard();
        q.offer(52,true);q.pollTick(true); // previously applied LEFT
        q.offer(52,false);q.offer(54,true);q.offer(54,false);
        q.offer(55,true);q.offer(55,false);q.offer(57,true);
        tick=q.pollTick(true);
        check(tick.length==4&&tick[0].key==52&&!tick[0].down
            &&tick[1].key==54&&!tick[1].down&&tick[2].key==55&&!tick[2].down
            &&tick[3].key==57&&tick[3].down);
        q.offer(57,false);check(q.pollTick(true).length==1);
        // Do not discard an isolated tap or skip across a FIRE/USE barrier.
        q.offer(52,true);q.offer(52,false);q.offer(53,true);q.offer(53,false);
        q.offer(54,true);q.offer(54,false);q.offer(57,true);q.offer(57,false);
        tick=q.pollTick(true);check(tick.length==1&&tick[0].key==52&&tick[0].down);
        tick=q.pollTick(true);check(tick.length==2&&tick[1].key==53&&tick[1].down);
        tick=q.pollTick(true);check(tick.length==2&&tick[1].key==54&&tick[1].down);
        tick=q.pollTick(true);check(tick.length==2&&tick[1].key==57&&tick[1].down);
        check(q.pollTick(true).length==1);
        // Menu is FIFO even if directions arrive within a single frame.
        q.offer(52,true);q.offer(52,false);q.offer(54,true);
        check(q.pollTick(false)[0].key==52);
        check(q.pollTick(false)[1].key==54);
        // Old screen commands never appear in the new screen.
        q.offer(54,false);q.offer(53,true);q.offer(53,false);
        q.discard();check(q.pollTick(true).length==0);
        q.offer(53,true);check(q.pollTick(true)[0].key==53);
        q.discard();
        // Full burst of completed movement taps ends with one intentional tick.
        for(int i=0;i<20;i++){int key=i%2==0?52:54;q.offer(key,true);q.offer(key,false);}
        tick=q.pollTick(true);
        check(tick[tick.length-1].key==54&&tick[tick.length-1].down);
        check(q.pollTick(true).length==1&&q.pollTick(true).length==0);
        System.out.println("PASS: quick taps, latest gameplay movement, action/menu ordering, screen discard, focus reset and bounded queue");
    }
}
