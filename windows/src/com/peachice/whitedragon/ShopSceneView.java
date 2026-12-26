package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.view.MotionEvent;
import android.view.View;
import java.util.Random;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** A continuous painted shop with shelf-specific hit testing, not a grid of menu cards. */
final class ShopSceneView extends View {
    private Bitmap scene;private final Bitmap faces;private final TownAssets art;private boolean wide=true;
    private final Typeface font;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Supplier<MapHudState> state;
    private final IntConsumer choose;
    private final Handler handler=new Handler();
    private final Random random=new Random();
    private final int maxHeight;
    private float aspect;
    private final String[] greetings={"呀，爸爸来啦！","今天想吃点什么呀？","慢慢逛，我在这儿呢。","刚把货架收拾好，嘿嘿。","挑好了就来找小龙结账。","这边的货架也可以看看呀。","叮咚，欢迎回来呀！","想看看哪边？随便逛逛吧。"};
    private String greeting="欢迎光临～";
    private long speakUntil=System.currentTimeMillis()+3300,nextGreeting=System.currentTimeMillis()+14000;
    private long nextFace=0,hoverAt=0;private int face=1,hover=-1,pressed=-1;
    private float downX,downY;private boolean attached=false,drag=false;
    private final Runnable tick=new Runnable(){public void run(){
        if(!attached)return;long now=System.currentTimeMillis();boolean repaint=false;
        if(now>=nextGreeting){greet(now);repaint=true;}
        if(now>=nextFace){MapHudState s=state.get();int next=(now<speakUntil)?1:(random.nextInt(5)==0?2:s.expression==4||s.expression==5?3:0);nextFace=now+(next==2?270:2000+random.nextInt(2500));repaint|=face!=next;face=next;}
        if(speakUntil>0&&now>=speakUntil){speakUntil=0;repaint=true;}
        if(repaint)repaint();handler.postDelayed(this,180);
    }};
    ShopSceneView(Context c,TownAssets art,Supplier<MapHudState> state,IntConsumer choose,int maxHeight){
        super(c);this.art=art;this.scene=art.image("shop_scene_wide.png");this.faces=art.image("shop_clerk.png");this.font=PetFonts.cute(c);this.state=state;this.choose=choose;this.maxHeight=Math.max(200,maxHeight);
        aspect=scene==null?1.5f:scene.getWidth()/(float)scene.getHeight();
        setContentDescription("小龙百货超市，点击货架选购；收银员会问候，回收收银可出售物品。");setFocusable(true);
        setStableSurface(true);setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        java.awt.event.MouseAdapter mouse=new java.awt.event.MouseAdapter(){
            @Override public void mouseMoved(java.awt.event.MouseEvent e){int target=hit(e.getX(),e.getY());if(hover!=target){hover=target;hoverAt=System.currentTimeMillis();repaint();}}
            @Override public void mouseExited(java.awt.event.MouseEvent e){hover=-1;repaint();}
        };addMouseListener(mouse);addMouseMotionListener(mouse);
    }
    private void greet(long now){greeting=greetings[random.nextInt(greetings.length)];speakUntil=now+3800;nextGreeting=now+14000+random.nextInt(16000);face=1;nextFace=now+1500;}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;handler.removeCallbacks(tick);handler.post(tick);}
    @Override protected void onDetachedFromWindow(){attached=false;handler.removeCallbacks(tick);super.onDetachedFromWindow();}
    @Override public java.awt.Dimension measureFor(int width){selectArtwork(width);return new java.awt.Dimension(Math.max(1,width),SceneBleed.height(this,width,aspect,maxHeight));}
    private void selectArtwork(int width){
        if(maxHeight!=Integer.MAX_VALUE)return;
        boolean next=getHeight()>0?width/(float)getHeight()>=1.10f:width/getResources().getDisplayMetrics().density>=560f;
        if(next==wide)return;
        Bitmap b=art.image(next?"shop_scene_wide.png":"shop_scene.png");
        if(b==null)return;
        scene=b;wide=next;aspect=b.getWidth()/(float)b.getHeight();
    }
    private float sceneWidth(){return maxHeight==Integer.MAX_VALUE?Math.max(1,getWidth()):ShopSceneGeometry.fitWidth(getWidth(),getHeight(),aspect);}
    private float sceneHeight(){return maxHeight==Integer.MAX_VALUE?Math.max(1,getHeight()):sceneWidth()/aspect;}
    private float ox(){return (getWidth()-sceneWidth())/2;}
    private float oy(){return (getHeight()-sceneHeight())/2;}
    int hit(float x,float y){selectArtwork(getWidth());return ShopSceneGeometry.hit((x-ox())/sceneWidth(),(y-oy())/sceneHeight(),wide);}
    float[] point(int zone){selectArtwork(getWidth());float[] z=ShopSceneGeometry.zones(wide)[zone];return new float[]{ox()+sceneWidth()*(z[0]+z[2])/2,oy()+sceneHeight()*(z[1]+z[3])/2};}
    private void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
    private void bitmap(Canvas c,Bitmap b,Rect src,float x,float y,float w,float h){if(b!=null){color(0xffffffff);c.drawBitmap(b,src,new RectF(x,y,x+w,y+h),p);}}
    private void label(Canvas c,String text,float x,float y,float size,int ink,float scale){
        c.save();c.scale(scale,scale,x,y);p.setTypeface(font);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);
        color(0xfffef4dc);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(wide?4:8);p.setStrokeJoin(Paint.Join.ROUND);c.drawText(text,x,y,p);
        color(ink);c.drawText(text,x,y,p);c.restore();
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);selectArtwork(getWidth());float sw=sceneWidth(),sh=sceneHeight();if(sw<2||sh<2)return;
        final float W=1000,H=1000*sh/sw;
        if(maxHeight==Integer.MAX_VALUE)SceneBleed.draw(c,scene,p,getWidth(),getHeight(),ox(),oy(),sw,sh);
        c.save();c.translate(ox(),oy());c.scale(sw/W,sh/H);
        if(scene!=null)bitmap(c,scene,null,0,0,W,H);else{color(0xfff9ecd9);c.drawRoundRect(0,0,W,H,25,25,p);}
        // Complete cashier upper body, hands aligned to the actual counter.
        float bob=pressed==ShopSceneGeometry.CLERK?3:0;
        if(faces!=null){int fw=faces.getWidth()/2,fh=faces.getHeight()/2;int f=Math.max(0,Math.min(3,face));
            float nominal=wide?140:180, yScale=H/(1000/aspect), size=Math.min(nominal,nominal*yScale);float base=(wide?236:307)*yScale;bitmap(c,faces,new Rect(f%2*fw,f/2*fh,(f%2+1)*fw,(f/2+1)*fh),W/2-size/2,base-size+bob,size,size);}
        long n=System.currentTimeMillis();
        for(int i=0;i<=ShopSceneGeometry.CHECKOUT;i++){
            float[] z=ShopSceneGeometry.zones(wide)[i];float x=z[4]*W,y=z[5]*H;
            float hoverScale=hover==i?1+Math.min(1f,(n-hoverAt)/150f)*.10f:1;
            if(pressed==i)hoverScale=.93f;
            // Label/illustration accent, not a rectangular shadow around the entire image.
            if(hover==i||pressed==i){
                color(0xcffff0a7);c.drawOval(x-53,y-20,x+53,y+5,p);
                color(0xffedb968);c.drawCircle(x-48,y-12,4,p);c.drawCircle(x+48,y-12,4,p);
            }
            if(i!=ShopSceneGeometry.CHECKOUT){
                // Put readable lettering on the actual decorative shelf signs.
                c.save();c.scale(hoverScale,hoverScale,x,y-11);color(0xfff9e9bd);c.drawRoundRect(x-(wide?49:72),y-(wide?18:29),x+(wide?49:72),y+(wide?4:7),wide?8:12,wide?8:12,p);c.restore();
            }
            label(c,ShopSceneGeometry.LABEL[i],x, y, wide?(i==6?22:21):34,0xff704965,hoverScale);
        }
        if(speakUntil>n){
            float txt=wide?19:30,bw=wide?Math.min(365,Math.max(160,greeting.length()*21+30)):Math.min(590,Math.max(275,greeting.length()*32+48));
            float x=W/2,y=(wide?68:91)*H/(1000/aspect),anchor=(wide?175:218)*H/(1000/aspect);
            CasinoSpeechBubble.compact(getContext(),c,p,font,greeting,x,y,bw,wide?54:78,txt,x,anchor);
        }
        c.restore();
        if(hover>=0&&n-hoverAt<150)postInvalidateOnAnimation();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();float x=e.getX(),y=e.getY();
        if(action==MotionEvent.ACTION_DOWN){pressed=hit(x,y);downX=x;downY=y;drag=false;repaint();return pressed>=0;}
        if(action==MotionEvent.ACTION_MOVE){if(Math.abs(x-downX)+Math.abs(y-downY)>Math.max(10,sceneWidth()*.035f)){drag=true;pressed=-1;repaint();}return true;}
        if(action==MotionEvent.ACTION_CANCEL){pressed=-1;drag=false;repaint();return true;}
        if(action==MotionEvent.ACTION_UP){int target=pressed;pressed=-1;repaint();if(!drag&&target>=0&&target==hit(x,y)){if(target==ShopSceneGeometry.CLERK){greet(System.currentTimeMillis());repaint();}else choose.accept(target);}return true;}
        return true;
    }
}
