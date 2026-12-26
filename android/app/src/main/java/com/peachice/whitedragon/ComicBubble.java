package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import android.view.Gravity;
import android.widget.*;

/** A single high-contrast, vector-painted balloon for all dragon speech. */
final class ComicBubble extends FrameLayout {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box=new RectF();
    private final Path shape=new Path(), tail=new Path(), detailPath=new Path();
    private int skin;
    private float anchorX=Float.NaN,anchorY=Float.NaN;
    ComicBubble(Context c,String dialogue,String detail){this(c,dialogue,detail,0,0);}
    ComicBubble(Context c,String dialogue,String detail,int skin,int font){
        super(c);
        setWillNotDraw(false);setPadding(dp(23),dp(19),dp(23),dp(19));setClipChildren(false);
        LinearLayout copy=new LinearLayout(c);copy.setOrientation(LinearLayout.VERTICAL);copy.setGravity(Gravity.CENTER);
        TextView text=new SpeechTextView(c);mainText=text;text.setTypeface(font(c,font));text.setTextColor(textColor(skin));text.setTextSize(15);text.setGravity(Gravity.CENTER);text.setText(dialogue);copy.addView(text,new LinearLayout.LayoutParams(-1,-2));
        if(detail!=null&&!detail.isEmpty()){
            TextView extra=new SpeechTextView(c);extraText=extra;extra.setText(detail);extra.setTextColor(this.skin==4?0xfff8f3ff:0xff352943);extra.setTextSize(11);extra.setTypeface(font(c,font),Typeface.ITALIC);extra.setGravity(Gravity.CENTER);copy.addView(extra,new LinearLayout.LayoutParams(-1,-2));
        }
        addView(copy,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
        setContentDescription(dialogue);setStyle(skin,font);
    }
    private static final String[] FONT_FILES={null,"fonts/QingKeHuangYou.ttf","fonts/XiaoWei.ttf","fonts/Maiyuan.ttf","fonts/Yozai.ttf","fonts/RoundPix.ttf"};
    private static final Typeface[] FONTS=new Typeface[FONT_FILES.length];
    private static final Art[] ART=new Art[6];
    private static final class Art {
        final Bitmap body,tail;final int skin;
        Art(Bitmap body,Bitmap tail,int skin){this.body=body;this.tail=tail;this.skin=skin;}
    }
    static synchronized Typeface font(Context c,int id){
        if(id<=0||id>=FONT_FILES.length)return PetFonts.cute(c);
        if(FONTS[id]==null)try{FONTS[id]=Typeface.createFromAsset(c.getAssets(),FONT_FILES[id]);}catch(RuntimeException ignored){}
        return FONTS[id]!=null?FONTS[id]:PetFonts.cute(c);
    }
    private static Bitmap bitmap(Context c,String name){
        try(java.io.InputStream in=c.getAssets().open(name)){return BitmapFactory.decodeStream(in);}
        catch(Exception e){return null;}
    }
    private static synchronized Art art(Context c,int id){
        if(id<=0||id>=ART.length)return null;
        if(ART[id]==null){
            Bitmap body=bitmap(c,"bubble_skin_"+id+".webp"),tail=bitmap(c,"bubble_tail_"+id+".webp");
            if(body!=null&&tail!=null&&body.getWidth()==640&&body.getHeight()==256&&tail.getWidth()==96&&tail.getHeight()==96)ART[id]=new Art(body,tail,id);
        }
        return ART[id];
    }
    static int horizontalPaddingDp(int skin){return skin==0?23:skin==2?36:40;}
    static int verticalPaddingDp(int skin){return skin==0?19:skin==2?32:40;}
    boolean hasArt(){return art!=null;}
    private Art art;
    static final int DEFAULT_DESKTOP_OPACITY=84,MIN_DESKTOP_OPACITY=55;
    static int clampDesktopOpacity(int value){return Math.max(MIN_DESKTOP_OPACITY,Math.min(100,value));}
    private int desktopOpacity=100;
    int desktopOpacity(){return desktopOpacity;}
    void setDesktopOpacity(int value){value=clampDesktopOpacity(value);if(desktopOpacity==value)return;desktopOpacity=value;art=overlayArt(getContext(),skin,value);invalidate();}
    private static int lastOverlaySkin=-1,lastOverlayOpacity=-1;private static Art lastOverlay;
    private static synchronized Art overlayArt(Context context,int skin,int opacity){
        Art original=art(context,skin);if(original==null||opacity>=100)return original;
        if(lastOverlay!=null&&lastOverlaySkin==skin&&lastOverlayOpacity==opacity)return lastOverlay;
        Bitmap body=bitmap(context,"bubble_overlay_skin_"+skin+".webp"),tail=bitmap(context,"bubble_overlay_tail_"+skin+".webp");
        if(body==null||tail==null||body.getWidth()!=640||body.getHeight()!=256||tail.getWidth()!=96||tail.getHeight()!=96)return original;
        lastOverlay=new Art(BubbleOpacity.adjusted(original.body,body,opacity),BubbleOpacity.adjusted(original.tail,tail,opacity),skin);
        lastOverlaySkin=skin;lastOverlayOpacity=opacity;return lastOverlay;
    }
    private int desktopFill(int color){return (color&0x00ffffff)|(Math.round(desktopOpacity*255/100f)<<24);}

    private static boolean proportional(int skin){return skin>0&&skin!=2;}
    // Compact center rectangles certified against the real 640x256 skin pixels
    // (fully opaque pale interior including a two-source-pixel safety margin).
    // Keep scene footers on their existing separately bounded layout.
    static float compactInsetX(int skin){return SpeechBubbleGeometry.x(skin);}
    static float compactInsetY(int skin){return SpeechBubbleGeometry.y(skin);}
    static int compactBodyHeight(int skin,int textHeight){return (int)Math.ceil((textHeight+4)/(1-2*compactInsetY(skin)));}
    private boolean compactPreview;
    void setCompactPreview(){compactPreview=true;invalidate();}
    private float previewBodyHeight(float available){
        if(!compactPreview||!proportional(skin)||getChildCount()==0)return available;
        int height=getChildAt(0).getHeight();
        return height>0?Math.min(available,Math.max(dp(36),compactBodyHeight(skin,height))):available;
    }
    static float customTextInsetX(int skin,RectF box,float unit){return proportional(skin)?box.width()*.24f:22*unit;}
    static float customTextInsetY(int skin,RectF box,float unit){return proportional(skin)?box.height()*.32f:18*unit;}
    private void sizePadding(int width,int height){
        if(!proportional(skin)||width<=0||height<=0)return;
        int margin=dp(14),x=SpeechBubbleGeometry.inset(width,margin,compactInsetX(skin)),y=SpeechBubbleGeometry.inset(height,margin,compactInsetY(skin));
        if(x!=getPaddingLeft()||y!=getPaddingTop())setPadding(x,y,x,y);
    }
        // Apply the final insets BEFORE child TextViews are measured. Changing
    // padding in onSizeChanged used to narrow a previously measured line,
    // clipping the first/last glyph at some phone densities.
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        if(proportional(skin)&&android.view.View.MeasureSpec.getMode(widthSpec)!=android.view.View.MeasureSpec.UNSPECIFIED){
            int w=android.view.View.MeasureSpec.getSize(widthSpec),margin=dp(14);
            int x=SpeechBubbleGeometry.inset(w,margin,compactInsetX(skin));
            int h=android.view.View.MeasureSpec.getSize(heightSpec);
            int y=android.view.View.MeasureSpec.getMode(heightSpec)==android.view.View.MeasureSpec.EXACTLY?SpeechBubbleGeometry.inset(h,margin,compactInsetY(skin)):margin;
            if(x!=getPaddingLeft()||y!=getPaddingTop())setPadding(x,y,x,y);
        }
        super.onMeasure(widthSpec,heightSpec);
    }
    void prepareWidthForMeasure(int width){
        if(!proportional(skin))return;
        int margin=dp(14),x=SpeechBubbleGeometry.inset(width,margin,compactInsetX(skin));
        setPadding(x,margin,x,margin);
    }
    int finishMeasuredHeight(int width,int measured){
        if(!proportional(skin))return measured;
        int margin=dp(14),inner=Math.max(dp(12),measured-2*margin);
        int height=2*margin+compactBodyHeight(skin,inner);
        sizePadding(width,height);return height;
    }

    private TextView mainText,extraText;
    private int fontId=-1;
    void setStyle(int skin,int font){
        skin=skin>=0&&skin<6?skin:0;
        if(this.skin==skin&&fontId==font&&mainText!=null)return;
        this.skin=skin;fontId=font;art=overlayArt(getContext(),skin,desktopOpacity);
        setPadding(dp(horizontalPaddingDp(skin)),dp(verticalPaddingDp(skin)),dp(horizontalPaddingDp(skin)),dp(verticalPaddingDp(skin)));sizePadding(getWidth(),getHeight());
        Typeface face=font(getContext(),font);
        if(mainText!=null){mainText.setTypeface(face);mainText.setTextColor(textColor(skin));}
        if(extraText!=null){extraText.setTypeface(face,Typeface.ITALIC);extraText.setTextColor(skin==0?0xff352943:textColor(skin));}
        requestLayout();invalidate();
    }
    // Preserve corner scale and center clarity. Fixed edges are no larger than the
    // text padding outside the body or 1/3 of either axis for small viewports.
    private static void drawBody(Canvas c,Art art,RectF r,Paint p,float unit){
        int sx=art.skin==2?128:200,sy=art.skin==2?72:104;int[] xs={0,sx,640-sx,640},ys={0,sy,256-sy,256};
        float side=art.skin==2?Math.min(22*unit,r.width()/3):Math.min(Math.min(r.width()/3,r.height()*.62f),36*unit),vert=art.skin==2?Math.min(18*unit,r.height()/3):Math.min(r.height()*.45f,32*unit);
        float[] dx={r.left,r.left+side,r.right-side,r.right},dy={r.top,r.top+vert,r.bottom-vert,r.bottom};
        p.setShader(null);p.setAlpha(255);p.setStyle(Paint.Style.FILL);p.setFilterBitmap(true);
        if(art.skin!=2){c.drawBitmap(art.body,new Rect(0,0,640,256),r,p);return;}
        for(int y=0;y<3;y++)for(int x=0;x<3;x++)
            c.drawBitmap(art.body,new Rect(xs[x],ys[y],xs[x+1],ys[y+1]),new RectF(dx[x],dy[y],dx[x+1],dy[y+1]),p);
    }
    private static volatile int equippedSkin,equippedFont;
    static void equip(int skin,int font){equippedSkin=skin;equippedFont=font;}
    static int equippedSkin(){return equippedSkin;}
    static int equippedFont(){return equippedFont;}
    static float customTextInsetX(float unit){return 26*unit;}
    static float customTextInsetY(float unit){return 26*unit;}
    private static int sourcePx(float offset,float length,float edge,int original,int slice){
        float mapped;
        if(offset<edge)mapped=offset/Math.max(.01f,edge)*slice;
        else if(offset>length-edge)mapped=original-slice+(offset-(length-edge))/Math.max(.01f,edge)*slice;
        else mapped=slice+(offset-edge)/Math.max(.01f,length-2*edge)*(original-2*slice);
        return Math.max(0,Math.min(original-1,(int)mapped));
    }
    private static boolean opaqueAt(Art art,RectF r,float x,float y,float unit){
        if(x<r.left||x>=r.right||y<r.top||y>=r.bottom)return false;
        float side=art.skin==2?Math.min(22*unit,r.width()/3):Math.min(Math.min(r.width()/3,r.height()*.62f),36*unit),vert=art.skin==2?Math.min(18*unit,r.height()/3):Math.min(r.height()*.45f,32*unit);
        int sx=art.skin==2?sourcePx(x-r.left,r.width(),side,640,128):Math.min(639,(int)((x-r.left)/r.width()*640)),sy=art.skin==2?sourcePx(y-r.top,r.height(),vert,256,72):Math.min(255,(int)((y-r.top)/r.height()*256));
        return (art.body.getPixel(sx,sy)>>>24)>=96;
    }
    // Trace the visible contour of the actual illustration, not its rectangular
    // bounds. This keeps an elliptical/cloud/plush silhouette's tail attached.
    static float[] skinTailAnchor(Context context,int skin,RectF box,float anchorX,float anchorY,float unit){
        Art art=art(context,skin);if(art==null||box.width()<=0||box.height()<=0)return null;
        float cx=box.centerX(),cy=box.centerY();
        float ax=Float.isNaN(anchorX)?cx:anchorX,ay=Float.isNaN(anchorY)?box.bottom+40*unit:anchorY;
        float dx=ax-cx,dy=ay-cy,dist=(float)Math.hypot(dx,dy);if(dist<.01f)return null;
        float ux=dx/dist,uy=dy/dist;
        float reach=Math.min(Math.abs(ux)<.0001f?Float.MAX_VALUE:box.width()/2/Math.abs(ux),Math.abs(uy)<.0001f?Float.MAX_VALUE:box.height()/2/Math.abs(uy));
        float lo=0,hi=reach;
        for(int i=1;i<=32;i++){float at=reach*i/32;if(!opaqueAt(art,box,cx+ux*at,cy+uy*at,unit)){hi=at;break;}lo=at;}
        for(int i=0;i<7;i++){float mid=(lo+hi)/2;if(opaqueAt(art,box,cx+ux*mid,cy+uy*mid,unit))lo=mid;else hi=mid;}
        if(dist<=lo)return null;
        float base=Math.max(0,lo-4*unit),tip=lo+Math.min(10*unit,dist-lo);
        return new float[]{cx+ux*base,cy+uy*base,cx+ux*tip,cy+uy*tip};
    }
    /** Draw the selected skin in any scene. Caller retains default geometry and text when false. */
    static boolean drawSkin(Context context,Canvas c,int skin,RectF box,float anchorX,float anchorY,float unit,Paint p){
        return drawSkinArt(context,c,skin,art(context,skin),box,anchorX,anchorY,unit,p,false);
    }
    private static boolean drawSkinArt(Context context,Canvas c,int skin,Art art,RectF box,float anchorX,float anchorY,float unit,Paint p,boolean translucent){
        if(art==null||box.width()<=0||box.height()<=0)return false;
        float[] anchor=skinTailAnchor(context,skin,box,anchorX,anchorY,unit);
        float bx=anchor==null?0:anchor[0],by=anchor==null?0:anchor[1],dx=anchor==null?0:anchor[2]-bx,dy=anchor==null?0:anchor[3]-by;
        float length=(float)Math.hypot(dx,dy);
        if(translucent&&length>4*unit){float inset=Math.min(3*unit,length*.25f);bx+=dx/length*inset;by+=dy/length*inset;dx=anchor[2]-bx;dy=anchor[3]-by;length=(float)Math.hypot(dx,dy);}
        p.setShader(null);p.setAlpha(255);p.setStyle(Paint.Style.FILL);
        if(length>2*unit){
            float rotation=(float)Math.toDegrees(Math.atan2(dy,dx))-90f;
            float factor=length/80f,half=10*unit;
            c.save();c.translate(bx,by);c.rotate(rotation);
            c.drawBitmap(art.tail,new Rect(0,0,96,96),new RectF(-half,-8*factor,half,88*factor),p);c.restore();
        }
        drawBody(c,art,box,p,unit);return true;
    }
    /** Chat transcript assistant message uses the same skin rendering and font;
     * tail omitted in scrollable history where there is no physical pet anchor. */
    static final class ChatLine extends SpeechTextView {
        private final Art art;private final int skin;private final Paint imagePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        ChatLine(Context c,int skin){super(c);this.skin=skin;art=ComicBubble.art(c,skin);}
        boolean hasArt(){return art!=null;}
        void prepareTextWidth(int width){int x=proportional(skin)?(int)Math.ceil(width*compactInsetX(skin)):Math.round(28*getResources().getDisplayMetrics().density);int y=proportional(skin)?0:Math.round(28*getResources().getDisplayMetrics().density);setPadding(x,y,x,y);}
        int finishTextHeight(int width,int measured){if(!proportional(skin))return measured;int height=LongBubbleArt.height(skin,width,measured,compactInsetY(skin)),x=(int)Math.ceil(width*compactInsetX(skin)),y=LongBubbleArt.stretches(skin,width,height)?LongBubbleArt.padding(width,compactInsetY(skin)):(int)Math.ceil(height*compactInsetY(skin));setPadding(x,y,x,y);return height;}
        @Override protected void onDraw(Canvas c){
            if(art!=null&&getWidth()>0&&getHeight()>0){RectF bounds=new RectF(0,0,getWidth(),getHeight());if(!LongBubbleArt.draw(c,art.body,skin,bounds,imagePaint))drawBody(c,art,bounds,imagePaint,getResources().getDisplayMetrics().density);}
            super.onDraw(c);
        }
    }
    void setSpeechText(String dialogue,String detail){mainText.setText(dialogue);setContentDescription(dialogue);if(extraText!=null){extraText.setText(detail);extraText.setVisibility(detail.isEmpty()?GONE:VISIBLE);}requestLayout();}
    static int fillColor(int skin){
        switch(skin){case 1:return 0xffffffff;case 2:return 0xfffff7e9;case 3:return 0xffedfff9;case 4:return 0xfff2eeff;case 5:return 0xfff8eeff;default:return 0xfffcf6ff;}
    }
    static int textColor(int skin){
        switch(skin){case 1:return 0xff17131b;case 2:return 0xff231521;case 3:return 0xff112b25;case 4:return 0xff272044;case 5:return 0xff26123d;default:return 0xff20112f;}
    }
    static int strokeColor(int skin){
        switch(skin){case 1:return 0xff29242f;case 2:return 0xff654a59;case 3:return 0xff367b72;case 4:return 0xffdac8ff;case 5:return 0xff593b82;default:return 0xff694c8d;}
    }
    static int topColor(int skin){
        switch(skin){case 2:return 0xfffffdf9;case 3:return 0xfff8fffc;case 4:return 0xfffaf7ff;case 5:return 0xfffaf3ff;default:return 0xffffffff;}
    }
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    void setAnchor(float localX,float localY){
        if(anchorX!=localX||anchorY!=localY){anchorX=localX;anchorY=localY;invalidate();}
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float w=getWidth(),h=getHeight();if(w<dp(42)||h<dp(36))return;
        final float margin=dp(14);float bodyH=previewBodyHeight(h-2*margin),bodyY=(h-bodyH)*.5f;box.set(margin,bodyY,w-margin,bodyY+bodyH);if(art!=null&&drawSkinArt(getContext(),c,skin,art,box,anchorX,anchorY,dp(100)/100f,p,desktopOpacity<100))return;
        float radius=Math.min(box.width(),box.height())*.47f;
        shape.reset();
        if(skin==1)shape.addOval(box,Path.Direction.CW);
        else if(skin==5){
            float s=Math.min(dp(8),Math.min(box.width(),box.height())*.25f),l=box.left,t=box.top,r=box.right,b=box.bottom;
            shape.moveTo(l+s,t);shape.lineTo(r-s,t);shape.lineTo(r-s,t+s);shape.lineTo(r,t+s);shape.lineTo(r,b-s);shape.lineTo(r-s,b-s);shape.lineTo(r-s,b);shape.lineTo(l+s,b);shape.lineTo(l+s,b-s);shape.lineTo(l,b-s);shape.lineTo(l,t+s);shape.lineTo(l+s,t+s);shape.close();
        } else if(skin==2){
            float l=box.left,t=box.top,r=box.right,b=box.bottom,mx=box.centerX(),my=box.centerY();
            shape.moveTo(l+radius,t);shape.cubicTo(mx-radius,t-dp(1),mx+radius,t+dp(1),r-radius,t);
            shape.quadTo(r,t,r,my-dp(2));shape.cubicTo(r-dp(1),my+dp(3),r,b-dp(3),r-radius,b);
            shape.cubicTo(mx+radius,b+dp(1),mx-radius,b-dp(1),l+radius,b);
            shape.quadTo(l,b,l,my+dp(1));shape.quadTo(l,t,l+radius,t);shape.close();
        } else shape.addRoundRect(box,radius,radius,Path.Direction.CW);
        float ax=Float.isNaN(anchorX)?w/2:anchorX,ay=Float.isNaN(anchorY)?h+dp(40):anchorY;
        // A diagonal tip can occupy more than the nominal edge margin;
        // shortening only when necessary keeps the outlined apex inside.
        BubbleTail g=BubbleTail.compute(box.left,box.top,box.right,box.bottom,ax,ay,dp(10),dp(6),skin==1,skin==5?Math.min(dp(8),Math.min(box.width(),box.height())*.25f):radius);
        tail.reset();tail.moveTo(g.x1,g.y1);tail.lineTo(g.tipX,g.tipY);tail.lineTo(g.x2,g.y2);tail.close();
        shape.op(tail,Path.Op.UNION);
        p.setShader(null);p.setStyle(Paint.Style.FILL);
        // Soft layered shadow outside the solid balloon (not the fill).
        if(desktopOpacity==100){p.setColor(0x12583b76);c.save();c.translate(0,dp(3));c.drawPath(shape,p);c.restore();
        p.setColor(0x28583b76);c.save();c.translate(0,dp(1.5f));c.drawPath(shape,p);c.restore();}
        // Reset the alpha explicitly before assigning a gradient: paint
        // alpha multiplies shader alpha. Without this the fill is ghosted.
        p.setColor(Color.WHITE);p.setAlpha(255);
        p.setShader(new LinearGradient(0,box.top,0,box.bottom,
                new int[]{desktopFill(topColor(skin)),desktopFill(fillColor(skin)),desktopFill(fillColor(skin))},
                new float[]{0,.75f,1},Shader.TileMode.CLAMP));
        c.drawPath(shape,p);p.setShader(null);
        p.setColor(strokeColor(skin));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.6f));
        p.setStrokeJoin(skin==5?Paint.Join.MITER:Paint.Join.ROUND);c.drawPath(shape,p);
        p.setStyle(Paint.Style.FILL);
        // Tiny corner highlights lend the white-lavender skin a pearly,
        // frosted look while preserving the text area's high contrast.
        if(skin==0||skin==3||skin==4){
            p.setColor(skin==3?0xffb0ddd2:skin==4?0xffdec6ff:0xffd3bde9);
            star(c,box.left+dp(8),box.top+dp(8),dp(3));
            if(skin==4)star(c,box.right-dp(8),box.bottom-dp(8),dp(2));
        }
    }
    private void star(Canvas c,float x,float y,float r){
        detailPath.reset();detailPath.moveTo(x,y-r);detailPath.lineTo(x+r*.28f,y-r*.28f);detailPath.lineTo(x+r,y);detailPath.lineTo(x+r*.28f,y+r*.28f);detailPath.lineTo(x,y+r);detailPath.lineTo(x-r*.28f,y+r*.28f);detailPath.lineTo(x-r,y);detailPath.lineTo(x-r*.28f,y-r*.28f);detailPath.close();c.drawPath(detailPath,p);
    }
}
