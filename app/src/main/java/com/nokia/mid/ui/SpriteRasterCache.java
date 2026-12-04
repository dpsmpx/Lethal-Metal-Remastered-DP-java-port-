package com.nokia.mid.ui;

import android.graphics.Bitmap;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.LruCache;
import javax.microedition.lcdui.Graphics;

/** Bounded raster cache for immutable original sprite cells, not mutable drawPixels arrays. */
public final class SpriteRasterCache {
    private static final int LIMIT=4*1024*1024;
    private static final class Key {
        final Object owner;final int cell,effect,scale;
        Key(Object owner,int cell,int effect,int scale){this.owner=owner;this.cell=cell;this.effect=effect;this.scale=scale;}
        @Override public int hashCode(){return (((System.identityHashCode(owner)*31+cell)*31+effect)*31+scale);}
        @Override public boolean equals(Object other){
            if(!(other instanceof Key))return false;
            Key k=(Key)other;return owner==k.owner&&cell==k.cell&&effect==k.effect&&scale==k.scale;
        }
    }
    private static final LruCache<Key,Bitmap> CACHE=new LruCache<Key,Bitmap>(LIMIT){
        @Override protected int sizeOf(Key key,Bitmap image){return image.getAllocationByteCount();}
    };
    private static final ThreadLocal<Paint> PAINT=new ThreadLocal<Paint>(){
        @Override protected Paint initialValue(){Paint p=new Paint();p.setFilterBitmap(false);p.setAntiAlias(false);p.setDither(false);return p;}
    };
    private static final ThreadLocal<Rect> RECT=new ThreadLocal<Rect>(){
        @Override protected Rect initialValue(){return new Rect();}
    };
    private static long hits,misses;
    private SpriteRasterCache(){}
    public static synchronized long hits(){return hits;}
    public static synchronized long misses(){return misses;}
    public static synchronized int bytes(){return CACHE.size();}
    /** Drop derived entries while retaining diagnostic counters. In-flight draws keep
     * their own bitmap reference, so eviction never recycles a bitmap. */
    public static synchronized void evict(){CACHE.evictAll();}
    public static synchronized void clear(){evict();hits=misses=0;}
    private static synchronized Bitmap cell(Object owner,int index,byte[] packed,short[] palette,int offset,int w,int h,int effect,int scale){
        Key key=new Key(owner,index,effect,scale);
        Bitmap found=CACHE.get(key);
        if(found!=null){hits++;return found;}
        misses++;
        short[] source=new short[w*h];
        for(int i=0;i<source.length;i++){
            int b=packed[offset+(i>>1)]&255;
            source[i]=palette[(i&1)==0?b&15:b>>>4];
        }
        int dw=PixelRaster.width(w,h,effect)*scale,dh=PixelRaster.height(w,h,effect)*scale;
        int[] pixels=new int[dw*dh];
        PixelRaster.convert(source,0,w,w,h,true,effect,scale,pixels);
        Bitmap bitmap=Bitmap.createBitmap(pixels,dw,dh,Bitmap.Config.ARGB_8888);
        bitmap.setDensity(Bitmap.DENSITY_NONE);
        CACHE.put(key,bitmap);
        return bitmap;
    }
    public static void draw(Graphics g,Object owner,int index,byte[] packed,short[] palette,int offset,int w,int h,int x,int y,int effect,int scale){
        if(w<=0||h<=0)return;
        Bitmap image=cell(owner,index,packed,palette,offset,w,h,effect,scale);
        Rect dst=RECT.get();dst.set(x,y,x+image.getWidth(),y+image.getHeight());
        g.canvas.drawBitmap(image,null,dst,PAINT.get());
    }
}
