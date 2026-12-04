import com.dpsmpx.lethalmetal.ActionBuffer;
public final class ActionBufferTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        ActionBuffer b=new ActionBuffer();
        check(b.select(256)==256);
        for(int i=0;i<7;i++)check(b.select(0)==256);
        check(b.select(0)==0);
        check(b.select(16384)==16384);b.observe(true);check(b.select(0)==0);
        check(b.select(8192)==8192);check(b.select(32)==32);check(b.select(0)==0);
        check(b.select(256)==256);b.clear();check(b.select(0)==0);
        check(b.select(256)==256);b.observe(true);
        check(b.select(256)==256);check(b.select(0)==0);
        check(b.select(1024)==1024);check(b.select(0)==0);
        b.clear();check(b.select(256)==256);b.observe(true);
        b.released(256);check(b.select(256)==256);
        check(b.select(0)==256);b.observe(true);check(b.select(0)==0);
        b.clear();check(b.select(64)==64);
        for(int i=0;i<4;i++)check(b.select(0)==64);
        check(b.select(0)==0);
        check(b.select(128)==128);b.observe(true);check(b.select(0)==0);
        check(b.select(16384)==16384);b.cancelPending();
        check(b.select(16384)==16384);check(b.select(0)==0);
        b.clear();check(b.select(256)==256);check(b.select(8192)==8192);
        check(b.select(0)==8192);
        System.out.println("PASS: bounded jump/fire/roll buffering, consumption, cancellation, release/repress and reset");
    }
}
