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
        System.out.println("PASS: quick tap, repeat suppression, softkey, focus reset, bounded queue");
    }
}
