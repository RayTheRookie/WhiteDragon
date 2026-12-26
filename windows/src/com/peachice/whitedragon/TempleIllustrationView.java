package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.view.View;

/** Image-led temple ritual scene. Artwork is local; no personal data or API work in the renderer. */
final class TempleIllustrationView extends View {
    private final TownAssets art;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Typeface font;
    private final int mode;
    private final Bitmap wide,portrait,prop,legacy,ritual;
    private final boolean dedicatedProp,dedicatedBackdrop;
    private final Bitmap[] attendant=new Bitmap[4];
    private final Handler ui=new Handler(android.os.Looper.getMainLooper());
    private final java.util.Random random=new java.util.Random();
    private final String[] lines={"给自己一点温柔的时间。","轻轻摇一支小故事。","时刻可以是假想的哦。","今天一起看看星星吧。","来看看九宫里的文化。","翻开三张灵感牌吧。"};
    private int expression=0;
    private long until=0,nextLine=0,nextFace=0;
    private boolean attached;
    private boolean guided,showProp=true,revealed,ritualRunning;
    private String instruction="";private long ritualStart;private RectF bubbleBounds=new RectF(),personBounds=new RectF(),propBounds=new RectF();
    private final Runnable animation=new Runnable(){public void run(){if(ritualRunning){invalidate();ui.postDelayed(this,50);}}};
    private final Runnable tick=new Runnable(){public void run(){
        if(!attached)return; long now=System.currentTimeMillis(); boolean changed=false;
        if(now>nextFace){int f=random.nextInt(7);expression=f==0?2:f==1?3:0;nextFace=now+(expression==2?240:2300+random.nextInt(2000));changed=true;}
        if(!guided&&now>nextLine){until=now+3200;nextLine=now+13000+random.nextInt(14000);expression=1;nextFace=now+1800;changed=true;}
        if(until!=0&&now>until){until=0;changed=true;}
        if(changed)invalidate();ui.postDelayed(this,220);
    }};
    TempleIllustrationView(Context c,int mode){
        super(c);this.mode=mode;art=new TownAssets(c);font=PetFonts.cute(c);
        Bitmap w=art.image("temple_scene_wide.png"),p=art.image("temple_scene_portrait.png");
        dedicatedBackdrop=w!=null&&p!=null;wide=w!=null?w:art.image("district_temple_wide.webp");portrait=p!=null?p:art.image("district_temple_portrait.webp");
        Bitmap image=art.image("temple_prop_"+mode+".png");dedicatedProp=image!=null;prop=image!=null?image:new DistrictModeArt(c).temple(mode);
        for(int i=0;i<4;i++)attendant[i]=art.image("temple_attendant_"+i+".png");
        legacy=art.image("district_temple_clerk.png");ritual=art.image("temple_ritual_"+TempleWizard.METHODS[mode]+".png");
        until=System.currentTimeMillis()+3200;setFocusable(true);setContentDescription("祈愿寺仪式场景：点击龙龙或道具开始");
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;until=System.currentTimeMillis()+3200;nextLine=until+14000;nextFace=0;ui.removeCallbacks(tick);ui.post(tick);}
    @Override protected void onDetachedFromWindow(){attached=false;ui.removeCallbacks(tick);ui.removeCallbacks(animation);super.onDetachedFromWindow();}
    boolean runtimeArtReady(){if(!dedicatedProp)return false;for(Bitmap b:attendant)if(b==null)return false;return true;}
    boolean backdropReady(){return dedicatedBackdrop;}
    Bitmap propImage(){return prop;}
    void react(){expression=1;long n=System.currentTimeMillis();until=n+3200;nextFace=n+2200;nextLine=n+18000;invalidate();}
    void wizardStep(String text,boolean propVisible,boolean result,boolean running){
        guided=true;instruction=text;showProp=propVisible;revealed=result;
        if(running&&!ritualRunning){ritualStart=System.currentTimeMillis();ui.removeCallbacks(animation);ui.post(animation);}
        else if(!running)ui.removeCallbacks(animation);
        ritualRunning=running;expression=running?1:result?1:0;invalidate();setContentDescription(text);
    }
    boolean ritualArtReady(){return ritual!=null&&ritual.getWidth()%3==0;}
    RectF bubbleBounds(){return new RectF(bubbleBounds.left,bubbleBounds.top,bubbleBounds.right,bubbleBounds.bottom);}
    RectF personBounds(){return new RectF(personBounds.left,personBounds.top,personBounds.right,personBounds.bottom);}
    RectF propBounds(){return new RectF(propBounds.left,propBounds.top,propBounds.right,propBounds.bottom);}
    @Override public java.awt.Dimension measureFor(int w){return new java.awt.Dimension(w,Math.max(1,Math.round(w*(w>=520?.65f:1.58f))));}
    private RectF fit(Canvas c,Bitmap b,Rect src,float l,float t,float r,float bot){
        if(b==null)return new RectF(l,t,r,bot);
        float bw=src==null?b.getWidth():src.width(),bh=src==null?b.getHeight():src.height();
        float k=Math.min((r-l)/bw,(bot-t)/bh),ww=bw*k,hh=bh*k;
        RectF box=new RectF((l+r-ww)/2,bot-hh,(l+r+ww)/2,bot);
        paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.FILL);c.drawBitmap(b,src,box,paint);return box;
    }
    private Rect crop(Bitmap b,float w,float h){
        float q=w/h,s=b.getWidth()/(float)b.getHeight();int cw=b.getWidth(),ch=b.getHeight();
        if(s>q)cw=Math.max(1,Math.round(ch*q));else ch=Math.max(1,Math.round(cw/q));
        int x=(b.getWidth()-cw)/2,y=(b.getHeight()-ch)/2;
        // Keep the illustrated rear edge of the altar at ~68% vertical height,
        // even when a compact landscape viewport crops the portrait artwork.
        if(dedicatedBackdrop&&ch<b.getHeight())y=Math.max(0,Math.min(b.getHeight()-ch,Math.round(b.getHeight()*(633f/1024)-ch*.68f)));
        return new Rect(x,y,x+cw,y+ch);
    }
    private Rect cover(Canvas c,Bitmap b,float w,float h){
        if(b==null){c.drawColor(0xffeadff5);return null;}
        Rect src=crop(b,w,h);paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.FILL);
        c.drawBitmap(b,src,new RectF(0,0,w,h),paint);return src;
    }
    private float stageY(Bitmap b,Rect crop,float fraction,float h){
        return (b.getHeight()*fraction-crop.top)*h/crop.height();
    }
    private void foregroundAltar(Canvas c,Bitmap b,Rect src,float w,float h){
        int rear=Math.max(src.top,Math.min(src.bottom,Math.round(b.getHeight()*633f/1024)));
        float y=(rear-src.top)*h/src.height();
        if(rear<src.bottom){
            paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.FILL);
            c.drawBitmap(b,new Rect(src.left,rear,src.right,src.bottom),new RectF(0,y,w,h),paint);
        }
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float w=getWidth(),h=getHeight();if(w<2||h<2)return;
        boolean horizontal=w>=520;
        Bitmap backdrop=horizontal?wide:portrait;
        Rect region=cover(c,backdrop,w,h);
        float rear=dedicatedBackdrop&&region!=null?stageY(backdrop,region,633f/1024,h):h*.82f;
        float front=dedicatedBackdrop&&region!=null?stageY(backdrop,region,698f/1024,h):h*.94f;
        rear=Math.max(h*.45f,Math.min(h*.88f,rear));
        front=Math.max(rear+h*.035f,Math.min(h*.96f,front));
        // Character is behind the altar; re-paint the exact original tabletop foreground
        // before the ritual prop. This conceals the torso cut without made-up graphics.
        float l=horizontal?w*.15f:(showProp?w*.025f:w*.11f),r=horizontal?w*.55f:(showProp?w*.67f:w*.89f);
        Bitmap person=attendant[expression];Rect clip=person!=null?new Rect(0,Math.round(person.getHeight()*.125f),person.getWidth(),Math.round(person.getHeight()*.99f)):null;
        if(person==null&&legacy!=null){person=legacy;int fw=person.getWidth()/2,fh=person.getHeight()/2;clip=new Rect(expression%2*fw,expression/2*fh,(expression%2+1)*fw,(expression/2+1)*fh);}
        RectF personBox=fit(c,person,clip,l,h*(horizontal?.13f:.16f),r,Math.min(front,rear+h*.075f));personBounds=personBox;
        if(dedicatedBackdrop&&region!=null)foregroundAltar(c,backdrop,region,w,h);
        float pl=horizontal?w*.44f:w*.43f,pr=horizontal?w*.83f:w*.96f;
        propBounds=new RectF();
        if(showProp){
            Bitmap activeProp=ritualArtReady()?ritual:prop;Rect part=null;
            if(activeProp==ritual&&ritualArtReady()){
                int fw=ritual.getWidth()/3;
                long elapsed=System.currentTimeMillis()-ritualStart;
                int frame=revealed?2:ritualRunning?(elapsed/160%3==0?0:1):0;
                part=new Rect(frame*fw,0,(frame+1)*fw,ritual.getHeight());
            }
            c.save();
            if(ritualRunning){float phase=(System.currentTimeMillis()-ritualStart)/1000f;float cx=(pl+pr)/2,cy=front-h*.06f;
                float angle=mode==1?(float)Math.sin(phase*28)*7f:mode==5?(float)Math.sin(phase*12)*3f:0;
                c.rotate(angle,cx,cy);float scale=1f+.04f*(float)Math.sin(phase*13);c.scale(scale,scale,cx,cy);}
            propBounds=fit(c,activeProp,part,pl,h*(horizontal?.13f:.19f),pr,front-h*.018f);c.restore();
        }
        if(guided||until>System.currentTimeMillis()){
            float density=getResources().getDisplayMetrics().density;float sz=Math.max(13*density,Math.min((horizontal?24f:18f)*density,Math.min(h*.056f,w*.051f)));
            bubbleBounds=CasinoSpeechBubble.draw(getContext(),c,paint,font,guided?instruction:lines[mode],horizontal?w*.35f:w*.50f,h*(horizontal?.035f:.20f),horizontal?w*.51f:w*.87f,sz,personBox.centerX(),personBox.top+personBox.height()*.44f);
        }
    }
}
