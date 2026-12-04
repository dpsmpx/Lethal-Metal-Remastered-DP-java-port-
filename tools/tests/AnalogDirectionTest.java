package com.dpsmpx.lethalmetal;
public final class AnalogDirectionTest {
    private static void check(int actual,int expected){if(actual!=expected)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        AnalogDirection d=new AnalogDirection();
        check(d.update(.2f,-.1f,0,0),0);
        check(d.update(.8f,0,0,0),54);
        check(d.update(.4f,0,0,0),54);
        check(d.update(.7f,.75f,0,0),54);
        check(d.update(.2f,.9f,0,0),56);
        check(d.update(0,.34f,0,0),0);
        check(d.update(-.9f,0,0,0),52);
        check(d.update(.9f,0,0,0),54);
        check(d.update(.9f,0,0,-1),50);
        check(d.update(0,0,0,0),0);
        check(d.update(Float.NaN,Float.POSITIVE_INFINITY,0,0),0);
        System.out.println("PASS: analog dead zone, hysteresis, dominant axis, reversal and hat priority");
    }
}
