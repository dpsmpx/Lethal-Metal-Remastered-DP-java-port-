package javax.microedition.lcdui;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import com.dpsmpx.lethalmetal.RuntimeBridge;
import java.io.*;
public final class Image {
    public final Bitmap bitmap;
    public Image(Bitmap b){if(b==null)throw new IllegalArgumentException("Invalid image");bitmap=b;bitmap.setDensity(Bitmap.DENSITY_NONE);}
    public static Image createImage(int w,int h){return new Image(Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888));}
    public static Image createImage(String path)throws IOException{try(InputStream in=RuntimeBridge.open(path)){return new Image(BitmapFactory.decodeStream(in));}}
    public int getWidth(){return bitmap.getWidth();}
    public int getHeight(){return bitmap.getHeight();}
    public Graphics getGraphics(){return new Graphics(new android.graphics.Canvas(bitmap));}
}
