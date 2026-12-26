package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.view.MotionEvent;
import android.view.View;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Live illustrated district, independent of the game/market business logic. */
final class DistrictSceneView extends View {
    DistrictSceneData data;private Bitmap scene;private final Bitmap faces;private final TownAssets art;private final String district;private boolean wide;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Typeface font;private float aspect;private final int maxHeight;
    private final Supplier<MapHudState> state;private final Consumer<String> open;
    private final String[] lines;private final Random random=new Random();private final Handler handler=new Handler();
    private String greeting;private long until,nextGreeting,nextFace=0,hoverAt=0;
    private int expression=1,pressed=-1,hover=-1;private boolean attached,drag;private float downX,downY;
    private final Runnable tick=new Runnable(){public void run(){
        if(!attached)return;long now=System.currentTimeMillis();boolean dirty=false;
        if(now>=nextGreeting){greet(now);dirty=true;}
        if(now>=nextFace){int f=state.get().expression;int next=now<until?1:random.nextInt(6)==0?2:f==4||f==5?3:0;nextFace=now+(next==2?260:1800+random.nextInt(2200));dirty|=expression!=next;expression=next;}
        if(until>0&&now>=until){until=0;dirty=true;}if(dirty)repaint();handler.postDelayed(this,180);
    }};
    DistrictSceneView(Context c,TownAssets art,String district,boolean wide,Supplier<MapHudState> state,Consumer<String> open,int maxHeight,String[] lines){
        super(c);this.art=art;this.district=district;this.wide=wide;data=DistrictSceneData.load(c,district,wide);this.state=state;this.open=open;this.maxHeight=Math.max(200,maxHeight);this.lines=lines;
        scene=art.image(data.file);Bitmap character=art.image(data.clerkFile);faces=character!=null?character:art.image("shop_clerk.png");aspect=scene==null?(wide?1.5f:.8f):scene.getWidth()/(float)scene.getHeight();font=PetFonts.cute(c);
        StringBuilder desc=new StringBuilder("场景: ");for(DistrictSceneData.Target t:data.targets)desc.append(t.label).append("、");setContentDescription(desc+"点击小龙听问候");setFocusable(true);
        greeting=lines[0];until=System.currentTimeMillis()+3300;nextGreeting=until+13000;
        setStableSurface(true);setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        java.awt.event.MouseAdapter m=new java.awt.event.MouseAdapter(){public void mouseMoved(java.awt.event.MouseEvent e){int id=hit(e.getX(),e.getY());if(hover!=id){hover=id;hoverAt=System.currentTimeMillis();repaint();}}public void mouseExited(java.awt.event.MouseEvent e){hover=-1;repaint();}};addMouseListener(m);addMouseMotionListener(m);
    }
    private void greet(long now){greeting=lines[random.nextInt(lines.length)];until=now+3400;nextGreeting=now+16000+random.nextInt(25000);expression=1;nextFace=now+1600;}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;handler.removeCallbacks(tick);handler.post(tick);}
    @Override protected void onDetachedFromWindow(){attached=false;handler.removeCallbacks(tick);super.onDetachedFromWindow();}
    @Override public java.awt.Dimension measureFor(int w){selectArtwork(w);return new java.awt.Dimension(Math.max(1,w),SceneBleed.height(this,w,aspect,maxHeight));}
    private void selectArtwork(int width){
        if(maxHeight!=Integer.MAX_VALUE)return;
        boolean next=getHeight()>0?width/(float)getHeight()>=1.10f:width/getResources().getDisplayMetrics().density>=560f;
        if(wide==next)return;
        DistrictSceneData variant=DistrictSceneData.load(getContext(),district,next);
        Bitmap b=art.image(variant.file);
        if(b==null)return;
        data=variant;scene=b;wide=next;aspect=b.getWidth()/(float)b.getHeight();
    }
    private float sw(){return maxHeight==Integer.MAX_VALUE?Math.max(1,getWidth()):Math.max(1,Math.min(getWidth(),getHeight()*aspect));}
    private float sh(){return maxHeight==Integer.MAX_VALUE?Math.max(1,getHeight()):sw()/aspect;}
    private float ox(){return (getWidth()-sw())/2;}
    private float oy(){return (getHeight()-sh())/2;}
    int hit(float x,float y){selectArtwork(getWidth());return data.hit((x-ox())/sw(),(y-oy())/sh());}
    float[] point(int target){selectArtwork(getWidth());float[] r=target==data.targets.length?data.clerk:data.targets[target].rect;return new float[]{ox()+sw()*(r[0]+r[2])/2,oy()+sh()*(r[1]+r[3])/2};}
    private void color(int i){p.setColor(i);p.setStyle(Paint.Style.FILL);}
    private void bitmap(Canvas c,Bitmap b,Rect src,float l,float t,float r,float bottom){if(b!=null){color(0xffffffff);c.drawBitmap(b,src,new RectF(l,t,r,bottom),p);}}
    private void lettering(Canvas c,String text,float x,float y,float size,float scale,int textColor,boolean plate){
        c.save();c.scale(scale,scale,x,y);
        p.setTextAlign(Paint.Align.CENTER);p.setTypeface(font);p.setTextSize(size);
        float width=Math.max(size*text.length(),p.measureText(text));float r=size*.52f;
        if(plate){color(0x332d183d);c.drawRoundRect(x-width/2-5,y-size*.96f+3,x+width/2+5,y+size*.32f+3,r,r,p);
            color(0xfffbe9c9);c.drawRoundRect(x-width/2-5,y-size*.96f,x+width/2+5,y+size*.32f,r,r,p);}
        color(0xfffdf1d7);p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth(Math.max(2,size*.12f));c.drawText(text,x,y,p);
        color(textColor);c.drawText(text,x,y,p);c.restore();
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);selectArtwork(getWidth());float w=sw(),h=sh();if(w<2||h<2)return;float W=1000,H=1000*h/w;
        if(maxHeight==Integer.MAX_VALUE)SceneBleed.draw(c,scene,p,getWidth(),getHeight(),ox(),oy(),w,h);
        c.save();c.translate(ox(),oy());c.scale(w/W,h/H);
        bitmap(c,scene,null,0,0,W,H);
        float[] r=data.clerk;if(faces!=null){
            float l=r[0]*W,top=r[1]*H,right=r[2]*W,bot=r[3]*H;
            // Preserve sprite aspect, bottom alignment precisely at the painted counter.
            float size=Math.min(right-l,bot-top);float mid=(l+right)/2;int f=Math.max(0,Math.min(3,expression)),fw=faces.getWidth()/2,fh=faces.getHeight()/2;
            float bob=pressed==data.targets.length?3:0;
            bitmap(c,faces,new Rect(f%2*fw,f/2*fh,(f%2+1)*fw,(f/2+1)*fh),mid-size/2,bot-size+bob,mid+size/2,bot+bob);
        }
        long now=System.currentTimeMillis();
        for(int i=0;i<data.targets.length;i++){
            DistrictSceneData.Target t=data.targets[i];float x=t.anchor[0]*W,y=t.anchor[1]*H;
            float size=Math.min(32,Math.max(18,(t.rect[2]-t.rect[0])*W/Math.max(6,t.label.length()+1)));
            float scale=pressed==i?.93f:hover==i?1+Math.min(1,(now-hoverAt)/150f)*.10f:1;
            if(pressed==i||hover==i){color(0xd9fff5ac);c.drawCircle(x-size*2.8f,y-size*.25f,size*.2f,p);c.drawCircle(x+size*2.8f,y-size*.25f,size*.2f,p);}
            lettering(c,t.label,x,y+size*.20f,size,scale,0xff79506d,true);
        }
        if(until>now){
            float size=aspect>1?21:30,width=Math.min(W*.66f,Math.max(size*5,greeting.length()*size+30));
            float x=Math.max(width/2+12,Math.min(W-width/2-12,data.greeting[0]*W)),y=Math.max(4,data.greeting[1]*H-size);
            CasinoSpeechBubble.compact(getContext(),c,p,font,greeting,x,y,width,size*2.65f,size,(r[0]+r[2])*.5f*W,(r[1]+(r[3]-r[1])*.30f)*H);
        }
        c.restore();if(hover>=0&&now-hoverAt<150)postInvalidateOnAnimation();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();float x=e.getX(),y=e.getY();
        if(action==MotionEvent.ACTION_DOWN){pressed=hit(x,y);downX=x;downY=y;drag=false;repaint();return pressed>=0;}
        if(action==MotionEvent.ACTION_MOVE){if(Math.abs(x-downX)+Math.abs(y-downY)>Math.max(10,sw()*.035f)){drag=true;pressed=-1;repaint();}return true;}
        if(action==MotionEvent.ACTION_CANCEL){pressed=-1;drag=false;repaint();return true;}
        if(action==MotionEvent.ACTION_UP){int id=pressed;pressed=-1;repaint();if(!drag&&id>=0&&id==hit(x,y)){if(id==data.targets.length){greet(System.currentTimeMillis());repaint();}else open.accept(data.targets[id].id);}return true;}return true;
    }
}
