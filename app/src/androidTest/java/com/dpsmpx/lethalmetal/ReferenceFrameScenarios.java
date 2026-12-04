package com.dpsmpx.lethalmetal;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.util.zip.CRC32;
import javax.microedition.lcdui.Image;
import android.graphics.Bitmap;

final class ReferenceFrameScenarios {
    private final int[] port=new int[96*65],reference=new int[96*65];
    private final File dir;
    ReferenceFrameScenarios(File dir){this.dir=dir;}
    private static long checksum(int[] pixels){
        CRC32 crc=new CRC32();
        for(int p:pixels){crc.update(p>>>24);crc.update(p>>>16);crc.update(p>>>8);crc.update(p);}
        return crc.getValue();
    }
    private void save(Bitmap b,String name)throws Exception{
        try(FileOutputStream s=new FileOutputStream(new File(dir,name))){
            if(!b.compress(Bitmap.CompressFormat.PNG,100,s))throw new AssertionError("PNG encoding failed");
        }
    }
    void compare(PrintWriter out,int tick,Image a,Image b)throws Exception{
        a.bitmap.getPixels(port,0,96,0,0,96,65);
        b.bitmap.getPixels(reference,0,96,0,0,96,65);
        int mismatches=0,first=-1;
        for(int i=0;i<port.length;i++)if(port[i]!=reference[i]){if(first<0)first=i;mismatches++;}
        out.println(tick+","+checksum(port)+","+checksum(reference)+","+mismatches);out.flush();
        if(tick==0||tick==45||tick==90||mismatches>0){
            save(a.bitmap,"parity-port-"+tick+".png");
            save(b.bitmap,"parity-reference-"+tick+".png");
        }
        if(mismatches>0)throw new AssertionError("Frame divergence tick "+tick+" pixels="+mismatches+" first="+first);
    }
}
