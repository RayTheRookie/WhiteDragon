package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.FrameLayout;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
/**
 * Extend the border palette into a separate frosted backdrop, then composite
 * the original artwork OVER it. Gaussian masks operate only outside the art.
 * No crop, opacity change, or blur is ever applied to the fitted illustration.
 */
final class DesktopBanner extends FrameLayout {
    private final Bitmap artwork;private final int fill,height,radius;private final View copy;private final boolean adaptiveFullArt;
    private BufferedImage cached;private int cachedW,cachedH;
    private record CacheKey(BufferedImage source,int width,int height,int fill,int radius,boolean stacked){}
    private static final Map<CacheKey,BufferedImage> backgrounds=new LinkedHashMap<>(24,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<CacheKey,BufferedImage> e){return size()>24;}
    };
    DesktopBanner(Context c,Bitmap artwork,int fill,int height,int radius,View copy){
        this(c,artwork,fill,height,radius,copy,false);
    }
    DesktopBanner(Context c,Bitmap artwork,int fill,int height,int radius,View copy,boolean adaptiveFullArt){
        super(c);this.artwork=artwork;this.fill=fill;this.height=height;this.radius=radius;this.copy=copy;this.adaptiveFullArt=adaptiveFullArt;
        addView(copy,new FrameLayout.LayoutParams(-2,-2));setOpaque(false);setRaisedSurface(true);
    }
    // Casino's unusually panoramic artwork and long localized copy need a
    // vertical layout when the side-by-side fit would turn into an inset strip.
    boolean stackedAt(int w){return adaptiveFullArt&&artwork!=null&&w<Math.max(620,height*4.2f);}
    private static int stackedArtHeight(BufferedImage src,int w){return Math.max(1,(int)Math.round(w*src.getHeight()/(double)src.getWidth()));}
    private int stackedGap(){return Math.max(7,(int)Math.round(radius*.42));}

    static Rectangle artworkBounds(int w,int h,int radius,BufferedImage source){
        int padding=Math.max(2,Math.min((int)Math.ceil(radius*.31)+1,Math.min(w,h)/8));
        double maxW=Math.max(1,w*(w<350?.53:.61)-padding),maxH=Math.max(1,h-2*padding);
        double fit=Math.min(maxW/source.getWidth(),maxH/source.getHeight());
        int aw=Math.max(1,(int)Math.round(source.getWidth()*fit)),ah=Math.max(1,(int)Math.round(source.getHeight()*fit));
        aw=Math.min(aw,Math.max(1,(int)maxW));ah=Math.min(ah,Math.max(1,(int)maxH));
        return new Rectangle(Math.max(0,w-padding-aw),Math.max(0,(h-ah)/2),aw,ah);
    }
    private int copyWidth(int w,int h){return artwork==null?w:Math.max(1,artworkBounds(w,h,radius,artwork.image).x-Math.max(8,radius));}
    private static int naturalHeight(BufferedImage artwork,int w,int radius,int height){
        int preferred=height;
        if(artwork!=null){
            int pad=Math.max(2,(int)Math.ceil(radius*.31)+1);
            int iw=Math.max(1,(int)(w*(w<350?.53:.61))-pad);
            preferred=Math.min(height,(int)Math.round(iw*artwork.getHeight()/(double)artwork.getWidth())+pad*2);
            preferred=Math.max(90,preferred);
        }
        return preferred;
    }
    @Override public Dimension measureFor(int w){
        if(stackedAt(w))return new Dimension(w,stackedArtHeight(artwork.image,w)+stackedGap()+copy.measureFor(w).height);
        int preferred=naturalHeight(artwork==null?null:artwork.image,w,radius,height);
        int ch=copy.measureFor(copyWidth(w,preferred)).height+14;
        return new Dimension(w,Math.max(preferred,ch));
    }
    @Override public void doLayout(){
        int w=Math.max(1,getWidth()),h=Math.max(1,getHeight());
        if(stackedAt(w)){
            int top=Math.min(h,stackedArtHeight(artwork.image,w)+stackedGap());
            copy.setBounds(0,top,w,Math.min(Math.max(0,h-top),copy.measureFor(w).height));copy.doLayout();return;
        }
        int cw=copyWidth(w,h);
        int ch=Math.min(h,copy.measureFor(cw).height);copy.setBounds(0,Math.max(0,(h-ch)/2),cw,ch);copy.doLayout();
    }
    static BufferedImage fitArtwork(BufferedImage source,int w,int h){
        // Multi-stage shrinking avoids aliasing without cropping or changing aspect.
        BufferedImage im=source;
        while(im.getWidth()>w*2||im.getHeight()>h*2){
            int nw=Math.max(w,im.getWidth()/2),nh=Math.max(h,im.getHeight()/2);
            if(nw==im.getWidth()&&nh==im.getHeight())break;im=resize(im,nw,nh);
        }
        return resize(im,w,h);
    }
    private static BufferedImage resize(BufferedImage src,int w,int h){
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D g=img.createGraphics();
        g.setComposite(AlphaComposite.Src);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src,0,0,w,h,null);g.dispose();return img;
    }
    private static int clamp(int x,int a,int b){return Math.max(a,Math.min(b,x));}
    private static double clamp01(double x){return Math.max(0,Math.min(1,x));}
    private static double ease(double x){x=clamp01(x);return x*x*(3-2*x);}
    private static int rgb(double r,double g,double b){return 0xff000000|(clamp((int)Math.round(r),0,255)<<16)|(clamp((int)Math.round(g),0,255)<<8)|clamp((int)Math.round(b),0,255);}
    private static int mix(int a,int b,double t){
        t=clamp01(t);double u=1-t;return rgb(((a>>16)&255)*u+((b>>16)&255)*t,((a>>8)&255)*u+((b>>8)&255)*t,(a&255)*u+(b&255)*t);
    }
    /** True separable Gaussian convolution; edge-clamped to avoid dark halos. */
    static BufferedImage gaussian(BufferedImage src,double sigma){
        int w=src.getWidth(),h=src.getHeight(),radius=Math.max(1,(int)Math.ceil(3*sigma));
        double[] weights=new double[2*radius+1];double total=0;
        for(int k=-radius;k<=radius;k++){double a=Math.exp(-(k*k)/(2*sigma*sigma));weights[k+radius]=a;total+=a;}
        for(int i=0;i<weights.length;i++)weights[i]/=total;
        int[] data=src.getRGB(0,0,w,h,null,0,w),tmp=new int[w*h],out=new int[w*h];
        for(int pass=0;pass<2;pass++){
            int[] in=pass==0?data:tmp,dst=pass==0?tmp:out;
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                double r=0,g=0,b=0;
                for(int k=-radius;k<=radius;k++){
                    int p=in[pass==0?y*w+clamp(x+k,0,w-1):clamp(y+k,0,h-1)*w+x];double weight=weights[k+radius];
                    r+=((p>>16)&255)*weight;g+=((p>>8)&255)*weight;b+=(p&255)*weight;
                }
                dst[y*w+x]=rgb(r,g,b);
            }
        }
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);result.setRGB(0,0,w,h,out,0,w);return result;
    }
    // A compact pyramid keeps the per-pixel work independent of the blur radius.
    // Only the left strip is filtered; the fitted illustration is composited once.
    private static final class Level {
        final int[] pixels;
        final int w,h;
        Level(BufferedImage image){
            w=image.getWidth();h=image.getHeight();
            pixels=image.getRGB(0,0,w,h,null,0,w);
        }
        int sample(double x,double y){
            x=Math.max(0,Math.min(w-1,x));y=Math.max(0,Math.min(h-1,y));
            int i=(int)x,j=(int)y,ix=Math.min(i+1,w-1),jy=Math.min(j+1,h-1);
            int top=mix(pixels[j*w+i],pixels[j*w+ix],x-i);
            int bottom=mix(pixels[jy*w+i],pixels[jy*w+ix],x-i);
            return mix(top,bottom,y-j);
        }
    }
    // Smear the boundary out of the frame. Never mirror the top of a head or
    // a character's feet into the spare letterbox space on tall banners.
    private static void extendRim(int[] out,int w,int h,Rectangle a,BufferedImage art){
        int[] rgb=art.getRGB(0,0,a.width,a.height,null,0,a.width);
        for(int y=0;y<h;y++){
            int sy=clamp(y-a.y,0,a.height-1);
            boolean horizontal=y<a.y||y>=a.y+a.height;
            for(int x=horizontal?a.x:a.x+a.width;x<w;x++){
                int sx=Math.min(a.width-1,x-a.x);
                int d=Math.max(Math.abs(y-a.y-sy),x-a.x-sx)-1;
                int mid=sy*a.width+sx;
                if(d<=0){out[y*w+x]=rgb[mid];continue;}
                int size=Math.min(32,d);
                int r=0,g=0,b=0,n=0;
                for(int k=-size;k<=size;k++){
                    int pixel=rgb[horizontal?sy*a.width+clamp(sx+k,0,a.width-1):clamp(sy+k,0,a.height-1)*a.width+sx];
                    int weight=size+1-Math.abs(k);
                    r+=weight*((pixel>>16)&255);g+=weight*((pixel>>8)&255);b+=weight*(pixel&255);n+=weight;
                }
                out[y*w+x]=rgb(r/n,g/n,b/n);
            }
        }
    }
    private static void extend(BufferedImage dest,BufferedImage art,Rectangle a,int fill){
        int w=dest.getWidth(),h=dest.getHeight(),left=a.x;
        int[] out=((java.awt.image.DataBufferInt)dest.getRaster().getDataBuffer()).getData();
        int sw=Math.max(1,(int)Math.ceil(a.width*.31));
        BufferedImage strip=art.getSubimage(0,0,sw,a.height);
        Level[] levels=new Level[6];
        for(int i=0;i<levels.length;i++){
            if(i>0){
                strip=resize(strip,Math.max(1,(strip.getWidth()+1)/2),Math.max(1,(strip.getHeight()+1)/2));
                strip=gaussian(strip,.87);
            }
            levels[i]=new Level(strip);
        }
        // Preserve the boundary row/column exactly, then defocus over ~50 logical px.
        double reach=Math.min(.45*left,Math.max(32,h*.45));
        for(int x=0;x<left;x++){
            int d=left-1-x;
            double t=d/(double)Math.max(1,left-1);
            double depth=Math.min(5,Math.log1p(29*d/Math.max(1,reach))/Math.log(2));
            int i=Math.min(4,(int)depth);
            Level fine=levels[i],coarse=levels[i+1];
            double lens=ease(depth-i);
            double sx=Math.min(sw-1, d*(.46+.02*t));
            double fx=(sx+.5)*fine.w/sw-.5,cx=(sx+.5)*coarse.w/sw-.5;
            double milk=.48*ease(d/(reach*.98))+.27*ease(d/(reach*2.65))+.11*ease(t);
            for(int y=0;y<h;y++){
                int sy=clamp(y-a.y,0,a.height-1);
                double v=(sy+.5)/(double)a.height;
                int color=mix(fine.sample(fx,v*fine.h-.5),coarse.sample(cx,v*coarse.h-.5),lens);
                // A pale glass wash keeps text contrast high without muddying the edges.
                int tint=mix(fill,0xffffffff,.48);
                double haze=ease(d/(reach*1.15));
                int glow=levels[3].sample(levels[3].w*(.12+.78*t),v*(levels[3].h-1));
                color=mix(color,glow,haze*.65);
                double lift=.08*ease(d/(reach*.45))*(1-ease(d/(reach*1.6)));
                out[y*w+x]=mix(color,tint,milk+lift*(1.5-v));
            }
        }
        extendRim(out,w,h,a,art);
    }
    static BufferedImage renderBackdrop(BufferedImage source,int w,int h,int fill,int radius){
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Shape outline=new RoundRectangle2D.Float(.5f,.5f,w-1f,h-1f,2f*radius,2f*radius);
        g.setColor(new Color(fill,true));g.fill(outline);
        if(source!=null){
            Rectangle a=artworkBounds(w,h,radius,source);
            BufferedImage art=fitArtwork(source,a.width,a.height);
            BufferedImage field=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
            extend(field,art,a,fill);
            g.setComposite(AlphaComposite.SrcAtop);g.drawImage(field,0,0,null);
            g.drawImage(art,a.x,a.y,null);
        }
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(new Color(0x28735788,true));g.setStroke(new BasicStroke(1f));g.draw(outline);
        g.dispose();return result;
    }
    /** Panoramic casino card: native aspect across the entire top edge;
     *  no internal image rectangle, no crop except the card's rounded corner mask.
     *  The bottom edge palette transitions softly into a readable text strip. */
    static BufferedImage renderStackedBackdrop(BufferedImage source,int w,int h,int fill,int radius){
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Shape outline=new RoundRectangle2D.Float(.5f,.5f,w-1f,h-1f,2f*radius,2f*radius);
        g.setColor(new Color(fill,true));g.fill(outline);
        int artH=Math.min(h,stackedArtHeight(source,w));
        BufferedImage art=fitArtwork(source,w,artH);
        BufferedImage field=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D f=field.createGraphics();f.drawImage(art,0,0,null);
        if(artH<h){
            // Extend the final pixel row through a short Gaussian defocus, then
            // blend to the lower tint only. Nothing is blurred within the art.
            int n=h-artH;BufferedImage rim=new BufferedImage(w,Math.max(1,Math.min(32,n)),BufferedImage.TYPE_INT_ARGB_PRE);
            for(int y=0;y<rim.getHeight();y++)for(int x=0;x<w;x++)rim.setRGB(x,y,art.getRGB(x,artH-1));
            BufferedImage soft=gaussian(rim,Math.max(1.5,radius*.25));
            int transition=Math.max(8,(int)Math.round(radius*.75));
            for(int y=0;y<n;y++){
                double t=ease(y/(double)transition);
                for(int x=0;x<w;x++){
                    int edge=art.getRGB(x,artH-1),blur=soft.getRGB(x,0);
                    field.setRGB(x,artH+y,mix(mix(edge,blur,t),fill,t));
                }
            }
        }f.dispose();
        g.setComposite(AlphaComposite.SrcAtop);g.drawImage(field,0,0,null);
        g.setComposite(AlphaComposite.SrcOver);g.setColor(new Color(0x28735788,true));g.setStroke(new BasicStroke(1f));g.draw(outline);g.dispose();
        return result;
    }
    // Bounded LRU, shared with the artwork loader. Do expensive work outside
    // the lock; the EDT must never wait for the rest of a prewarm batch.
    static void prime(Bitmap bitmap,int w,int radius,int cap,int tint){
        if(bitmap==null||w<2)return;
        int h=naturalHeight(bitmap.image,w,radius,cap);
        imageFor(new CacheKey(bitmap.image,w,h,tint,radius,false));
    }
    private static BufferedImage imageFor(CacheKey key){
        synchronized(backgrounds){
            BufferedImage found=backgrounds.get(key);
            if(found!=null)return found;
        }
        BufferedImage image=key.stacked?renderStackedBackdrop(key.source,key.width,key.height,key.fill,key.radius):renderBackdrop(key.source,key.width,key.height,key.fill,key.radius);
        synchronized(backgrounds){backgrounds.put(key,image);}
        return image;
    }
    @Override protected void paintComponent(Graphics graphics){
        int w=getWidth(),h=getHeight();if(w<2||h<2)return;
        if(cached==null||cachedW!=w||cachedH!=h){
            BufferedImage src=artwork==null?null:artwork.image;CacheKey key=new CacheKey(src,w,h,fill,radius,stackedAt(w));
            cached=imageFor(key);
            cachedW=w;cachedH=h;
        }
        graphics.drawImage(cached,0,0,null);
    }
}
