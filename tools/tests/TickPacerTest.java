import com.dpsmpx.lethalmetal.TickPacer;
public final class TickPacerTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        long p=TickPacer.PERIOD_NS;
        check(p==33_333_333L);
        check(TickPacer.remaining(100,100)==p);
        check(TickPacer.remaining(100,100+10_000_000)==p-10_000_000);
        check(TickPacer.remaining(100,100+p)==0);
        check(TickPacer.remaining(100,100+p*4)==0);
        System.out.println("PASS: fixed 30 Hz pacing, work-time compensation and no catch-up burst");
    }
}
