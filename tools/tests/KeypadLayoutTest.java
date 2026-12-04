import com.dpsmpx.lethalmetal.KeypadLayout;
public final class KeypadLayoutTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        check(KeypadLayout.gameHeight(360,780,270)==244);
        check(KeypadLayout.gameHeight(360,480,270)==210);
        check(KeypadLayout.gameHeight(360,200,270)==80);
        check(KeypadLayout.gameHeight(0,100,270)==0);
        for(int w=1;w<=1000;w+=11)for(int h=1;h<=1600;h+=17){
            int g=KeypadLayout.gameHeight(w,h,270);
            check(g>=0&&g<=h&&g<=((long)w*65+95)/96);
            check(h-g>=Math.min(270,h*60/100));
        }
        check(KeypadLayout.keypadHeight(500,180,44,40)==182);
        check(KeypadLayout.keypadHeight(500,180,44,100)==456);
        check(KeypadLayout.keypadHeight(100,180,44,40)==80);
        System.out.println("PASS: independent keypad height, adaptive game geometry and compact bounds");
    }
}
