package com.nokia.mid.ui;

/** Integer-only Nokia ARGB4444 conversion and pixel transforms. No Android dependency. */
public final class PixelRaster {
    public static final int FLIP_HORIZONTAL=0x2000, FLIP_VERTICAL=0x4000;
    private PixelRaster(){}
    public static int angle(int effect){
        int a=effect&0x1fff;
        if((effect&~0x7fff)!=0 || (a!=0&&a!=90&&a!=180&&a!=270))
            throw new IllegalArgumentException("Invalid transformation: "+effect);
        return a;
    }
    public static int width(int w,int h,int effect){int a=angle(effect);return a==90||a==270?h:w;}
    public static int height(int w,int h,int effect){int a=angle(effect);return a==90||a==270?w:h;}
    public static int argb(short pixel,boolean transparent){
        int v=pixel&0xffff;
        return ((transparent?(v>>>12)*17:255)<<24)|(((v>>>8)&15)*17<<16)|(((v>>>4)&15)*17<<8)|((v&15)*17);
    }
    /** Flip in source axes, then rotate counterclockwise, and optionally magnify. */
    public static void convert(short[] src,int offset,int scan,int w,int h,boolean transparent,int effect,int scale,int[] dst){
        if(w<=0||h<=0||scale<=0)throw new IllegalArgumentException("Invalid raster dimensions");
        int a=angle(effect), dw=width(w,h,effect)*scale, dh=height(w,h,effect)*scale;
        long first=offset, last=offset+(long)(h-1)*scan;
        if(Math.min(first,last)<0||Math.max(first,last)+w>src.length||(long)dw*dh>dst.length)
            throw new IndexOutOfBoundsException("Raster extent");
        boolean fx=(effect&FLIP_HORIZONTAL)!=0, fy=(effect&FLIP_VERTICAL)!=0;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int u=fx?w-1-x:x, v=fy?h-1-y:y, dx,dy;
            switch(a){
                case 90: dx=v;dy=w-1-u;break;
                case 180:dx=w-1-u;dy=h-1-v;break;
                case 270:dx=h-1-v;dy=u;break;
                default:dx=u;dy=v;
            }
            int color=argb(src[offset+y*scan+x],transparent);
            int start=dy*scale*dw+dx*scale;
            for(int sy=0;sy<scale;sy++)for(int sx=0;sx<scale;sx++)dst[start+sy*dw+sx]=color;
        }
    }
}
