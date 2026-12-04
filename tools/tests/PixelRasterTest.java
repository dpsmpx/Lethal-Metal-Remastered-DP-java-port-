import com.nokia.mid.ui.PixelRaster;
import java.util.Arrays;
public final class PixelRasterTest {
    private static final short A=(short)0xf100,B=(short)0xf200,C=(short)0xf300,D=(short)0xf400,E=(short)0xf500,F=(short)0xf600;
    private static final short[] src={A,B,C,D,E,F};
    private static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    private static void expect(int effect,short... expected){
        int[] got=new int[6],want=new int[6];
        PixelRaster.convert(src,0,3,3,2,true,effect,1,got);
        for(int i=0;i<6;i++)want[i]=PixelRaster.argb(expected[i],true);
        check(Arrays.equals(got,want),"transform "+effect+" "+Arrays.toString(got));
    }
    public static void main(String[] args){
        check(PixelRaster.argb((short)0x8abc,true)==0x88aabbcc,"ARGB");
        check(PixelRaster.argb((short)0x0123,false)==0xff112233,"opaque");
        check(PixelRaster.argb((short)0,true)==0,"transparent");
        for(int v=0;v<=65535;v++){
            int n=PixelRaster.argb((short)v,true);
            for(int i=0;i<4;i++)check(((n>>>(i*8))&255)==((v>>>(i*4))&15)*17,"nibble");
        }
        int H=PixelRaster.FLIP_HORIZONTAL,V=PixelRaster.FLIP_VERTICAL;
        expect(0,A,B,C,D,E,F);expect(H,C,B,A,F,E,D);expect(V,D,E,F,A,B,C);expect(H|V,F,E,D,C,B,A);
        expect(90,C,F,B,E,A,D);expect(180,F,E,D,C,B,A);expect(270,D,A,E,B,F,C);
        expect(H|90,A,D,B,E,C,F);expect(V|90,F,C,E,B,D,A);
        expect(H|270,F,C,E,B,D,A);expect(V|270,A,D,B,E,C,F);
        expect(H|180,D,E,F,A,B,C);expect(V|180,C,B,A,F,E,D);
        expect(H|V|90,D,A,E,B,F,C);expect(H|V|180,A,B,C,D,E,F);expect(H|V|270,C,F,B,E,A,D);
        int[] got=new int[24];
        PixelRaster.convert(src,0,3,3,2,true,0,2,got);
        for(int y=0;y<4;y++)for(int x=0;x<6;x++)check(got[y*6+x]==PixelRaster.argb(src[(y/2)*3+x/2],true),"2x last column");
        PixelRaster.convert(src,3,-3,3,2,true,0,1,got);
        check(got[0]==PixelRaster.argb(D,true)&&got[5]==PixelRaster.argb(C,true),"negative stride");
        PixelRaster.convert(new short[]{0,A,B,0,C,D,0},1,3,2,2,true,0,1,got);
        check(got[0]==PixelRaster.argb(A,true)&&got[3]==PixelRaster.argb(D,true),"offset/stride");
        boolean failed=false;try{PixelRaster.convert(src,1,3,3,2,true,0,1,got);}catch(IndexOutOfBoundsException e){failed=true;}check(failed,"bounds");
        System.out.println("PASS: all 65536 ARGB4444 values; 16 transforms; 2x scale; offset/stride/bounds");
    }
}
