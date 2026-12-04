package com.dpsmpx.lethalmetal;

import com.nokia.mid.ui.DirectGraphics;
import com.nokia.mid.ui.SpriteRasterCache;
import javax.microedition.lcdui.Image;

/** Compare cache output against the existing uncached raster path, pixel for pixel. */
final class SpriteCacheScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static void run(){
        SpriteRasterCache.clear();
        Object owner=new Object();
        short[] pal={0,(short)0xff00,(short)0xf0f0,(short)0xf00f};
        byte[] packed={(byte)0x21,(byte)0x03,(byte)0x12};
        short[] unpacked={pal[1],pal[2],pal[3],pal[0],pal[2],pal[1]};
        int expected=0;
        for(int rotation:new int[]{0,90,180,270})for(int flip:new int[]{0,0x2000,0x4000,0x6000})for(int zoom=1;zoom<=2;zoom++){
            Image a=Image.createImage(12,12),b=Image.createImage(12,12);
            a.getGraphics().setColor(0x123456);a.getGraphics().fillRect(0,0,12,12);
            b.getGraphics().setColor(0x123456);b.getGraphics().fillRect(0,0,12,12);
            int effect=rotation|flip;
            new DirectGraphics(a.getGraphics()).drawPixelsScaled(unpacked,true,0,3,-1,2,3,2,effect,DirectGraphics.TYPE_USHORT_4444_ARGB,zoom);
            SpriteRasterCache.draw(b.getGraphics(),owner,0,packed,pal,0,3,2,-1,2,effect,zoom);
            for(int y=0;y<12;y++)for(int x=0;x<12;x++)
                check(a.bitmap.getPixel(x,y)==b.bitmap.getPixel(x,y),"cached raster mismatch "+effect+"/"+zoom);
            SpriteRasterCache.draw(b.getGraphics(),owner,0,packed,pal,0,3,2,1,1,effect,zoom);
            expected++;
        }
        check(SpriteRasterCache.hits()==expected&&SpriteRasterCache.misses()==expected,"cache hit/miss");
        check(SpriteRasterCache.bytes()<=4*1024*1024,"cache budget");
        // Distinct owners stress the actual LRU limit, rather than only checking a tiny cache.
        short[] solid={(short)0xff00};
        byte[] square=new byte[64*64/2];
        Image dst=Image.createImage(64,64);
        for(int i=0;i<320;i++){
            SpriteRasterCache.draw(dst.getGraphics(),new Object(),0,square,solid,0,64,64,0,0,0,1);
            check(SpriteRasterCache.bytes()<=4*1024*1024,"LRU budget under churn");
        }
        check(SpriteRasterCache.bytes()>0,"populated stress cache");
        long before=SpriteRasterCache.misses();
        SpriteRasterCache.evict();
        check(SpriteRasterCache.bytes()==0&&SpriteRasterCache.misses()==before,"eviction preserves counters");
        SpriteRasterCache.draw(dst.getGraphics(),owner,0,packed,pal,0,3,2,0,0,0,1);
        check(SpriteRasterCache.misses()==before+1,"rebuild after eviction");
        check(dst.bitmap.getPixel(0,0)==0xffff0000,"reconstructed original pixel");
        SpriteRasterCache.clear();
        System.out.println("PASS: sprite cache pixels, 32 transforms/scales, LRU churn and eviction recovery");
    }
}
