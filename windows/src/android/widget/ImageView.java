package android.widget;
import android.graphics.Bitmap;
import android.content.Context;
import android.view.View;
import java.awt.*;
import java.awt.image.BufferedImage;
/** Area-aware downsampling prevents a detailed atlas or App icon aliasing into
 * noisy pixels; cache the resampled image for the actual display scale. */
public class ImageView extends View{
 public enum ScaleType{CENTER_CROP,FIT_CENTER,FIT_XY}
 Bitmap b;ScaleType scale=ScaleType.FIT_CENTER;
 private BufferedImage raster;private int rw,rh;private Bitmap last;
 public ImageView(Context c){super(c);}
 public void setImageBitmap(Bitmap x){b=x;raster=null;repaint();}
 public void setScaleType(ScaleType s){scale=s;raster=null;repaint();}
 public Dimension getPreferredSize(){return new Dimension(72,72);}
 public Dimension measureFor(int w){return new Dimension(w,Math.min(w,100));}
 private static BufferedImage resized(BufferedImage src,int w,int h){
  BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D g=out.createGraphics();
  g.setComposite(AlphaComposite.Src);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
  g.drawImage(src,0,0,w,h,null);g.dispose();return out;
 }
 // Share small immutable icon reductions across freshly created menu pages.
 private record IconKey(Bitmap source,int width,int height){}
 private static final java.util.Map<IconKey,BufferedImage> icons=new java.util.LinkedHashMap<>(96,.75f,true){
  protected boolean removeEldestEntry(java.util.Map.Entry<IconKey,BufferedImage> e){return size()>96;}
 };
 private BufferedImage rasterAt(int w,int h){
  if(raster!=null&&rw==w&&rh==h&&last==b)return raster;
  IconKey key=w<=240&&h<=240?new IconKey(b,w,h):null;
  if(key!=null){BufferedImage hit=icons.get(key);if(hit!=null){rw=w;rh=h;last=b;return raster=hit;}}
  BufferedImage p=b.image;while(p.getWidth()>w*2||p.getHeight()>h*2){
   int nw=Math.max(w,p.getWidth()/2),nh=Math.max(h,p.getHeight()/2);
   if(nw==p.getWidth()&&nh==p.getHeight())break;p=resized(p,nw,nh);
  }
  raster=resized(p,w,h);if(key!=null)icons.put(key,raster);last=b;rw=w;rh=h;return raster;
 }
 @Override protected void paintComponent(Graphics a){
  super.paintComponent(a);if(b==null||getWidth()<1||getHeight()<1)return;
  Graphics2D g=(Graphics2D)a.create();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
  float sx=(float)getWidth()/b.getWidth(),sy=(float)getHeight()/b.getHeight();
  float s=scale==ScaleType.CENTER_CROP?Math.max(sx,sy):Math.min(sx,sy);
  int w=Math.max(1,scale==ScaleType.FIT_XY?getWidth():Math.round(b.getWidth()*s)),h=Math.max(1,scale==ScaleType.FIT_XY?getHeight():Math.round(b.getHeight()*s));
  double dsx=Math.max(1,Math.abs(g.getTransform().getScaleX())),dsy=Math.max(1,Math.abs(g.getTransform().getScaleY()));
  int pw=Math.max(1,Math.min(4096,(int)Math.ceil(w*dsx))),ph=Math.max(1,Math.min(4096,(int)Math.ceil(h*dsy)));
  g.drawImage(rasterAt(pw,ph),(getWidth()-w)/2,(getHeight()-h)/2,w,h,null);g.dispose();
 }
}
