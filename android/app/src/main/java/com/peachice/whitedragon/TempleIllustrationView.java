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
    private final Bitmap wide,portrait,prop,legacy,ritualArt;private String wizardPrompt;private int ritualPhase;private long ritualAt;private boolean tarotPicking;private TempleStageLayout stage;
    private final boolean dedicatedProp,dedicatedBackdrop;
    private final Bitmap[] attendant=new Bitmap[4];
    private final Handler ui=new Handler(android.os.Looper.getMainLooper());
    private final java.util.Random random=new java.util.Random();
    private final String[] lines={"给自己一点温柔的时间。","轻轻摇一支小故事。","时刻可以是假想的哦。","今天一起看看星星吧。","来看看九宫里的文化。","翻开三张灵感牌吧。"};
    private int expression=0;
    private long until=0,nextLine=0,nextFace=0;
    private boolean attached;
    private final Runnable tick=new Runnable(){public void run(){
        if(!attached)return; if(ritualPhase==1){ui.postDelayed(this,220);return;} long now=System.currentTimeMillis(); boolean changed=false;
        if(now>nextFace){int f=random.nextInt(7);expression=f==0?2:f==1?3:0;nextFace=now+(expression==2?240:2300+random.nextInt(2000));changed=true;}
        if(wizardPrompt==null&&now>nextLine){until=now+3200;nextLine=now+13000+random.nextInt(14000);expression=1;nextFace=now+1800;changed=true;}
        if(until!=0&&now>until){until=0;changed=true;}
        if(changed)invalidate();ui.postDelayed(this,220);
    }};
    TempleIllustrationView(Context c,int mode){
        super(c);this.mode=mode;art=new TownAssets(c);font=PetFonts.cute(c);
        Bitmap w=art.image("temple_scene_wide.png"),p=art.image("temple_scene_portrait.png");
        dedicatedBackdrop=w!=null&&p!=null;wide=w!=null?w:art.image("district_temple_wide.webp");portrait=p!=null?p:art.image("district_temple_portrait.webp");
        String[] keys={"daily","slip","bazi","astrology","qimen","tarot"};ritualArt=art.image("temple_ritual_"+keys[mode]+".png");
        Bitmap image=art.image("temple_prop_"+mode+".png");dedicatedProp=image!=null;prop=image!=null?image:new DistrictModeArt(c).temple(mode);
        for(int i=0;i<4;i++)attendant[i]=art.image("temple_attendant_"+i+".png");
        legacy=art.image("district_temple_clerk.png");
        until=System.currentTimeMillis()+3200;setFocusable(true);setContentDescription("祈愿寺仪式场景：点击龙龙或道具开始");
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;until=System.currentTimeMillis()+3200;nextLine=until+14000;nextFace=0;ui.removeCallbacks(tick);ui.post(tick);}
    @Override protected void onDetachedFromWindow(){attached=false;ui.removeCallbacks(tick);super.onDetachedFromWindow();}
    void stageGeometry(TempleStageLayout layout){stage=layout;}
    void tarotPicking(boolean picking){tarotPicking=picking;invalidate();}
    void wizardPrompt(String prompt){wizardPrompt=prompt;invalidate();}
    void ritualPhase(int phase){ritualPhase=phase;ritualAt=android.os.SystemClock.uptimeMillis();expression=phase==0?0:1;invalidate();}
    boolean runtimeArtReady(){if(!dedicatedProp)return false;for(Bitmap b:attendant)if(b==null)return false;return true;}
    boolean backdropReady(){return dedicatedBackdrop;}
    Bitmap propImage(){return prop;}
    void react(){expression=1;long n=System.currentTimeMillis();until=n+3200;nextFace=n+2200;nextLine=n+18000;invalidate();}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws);
        if(MeasureSpec.getMode(ws)==MeasureSpec.UNSPECIFIED)w=Math.round(360*getResources().getDisplayMetrics().density);
        float d=getResources().getDisplayMetrics().density;
        boolean horizontal=w/d>=560;
        boolean twoRows=mode==0||(mode>=2&&mode<=4);
        int h=Math.round(Math.min((horizontal?230:380)*d,w/(horizontal?(twoRows?3.7f:3.1f):1.12f)));
        for(android.view.ViewParent a=getParent();a!=null;a=a.getParent())if(a instanceof android.widget.ScrollView){
            int viewport=((android.widget.ScrollView)a).getHeight(),reserve=Math.round((twoRows?150:100)*d);
            if(viewport>0)h=Math.min(h,Math.max(Math.round(120*d),viewport-reserve));
            break;
        }
        setMeasuredDimension(resolveSize(w,ws),resolveSize(h,hs));
    }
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
        super.onDraw(c);float w=getWidth(),fullH=getHeight();if(w<2||fullH<2)return;
        float density=getResources().getDisplayMetrics().density;
        boolean horizontal=stage!=null?stage.wide:w/fullH>=1.12f;
        float h=stage!=null?Math.min(fullH,stage.artHeight*density):fullH;
        Bitmap backdrop=horizontal?wide:portrait;Rect region=cover(c,backdrop,w,h);
        // In portrait the lower card area extends the painted floor rather than stretching
        // character/prop proportions or leaving a blank frame beneath the original art.
        if(fullH>h&&backdrop!=null&&region!=null){paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.FILL);
            c.drawBitmap(backdrop,new Rect(region.left,region.bottom-1,region.right,region.bottom),new RectF(0,h,w,fullH),paint);}
        float rear=dedicatedBackdrop&&region!=null?stageY(backdrop,region,633f/1024,h):h*.72f;
        float front=dedicatedBackdrop&&region!=null?stageY(backdrop,region,698f/1024,h):h*.85f;
        rear=Math.max(h*.45f,Math.min(h*.88f,rear));front=Math.max(rear+h*.035f,Math.min(h*.96f,front));
        // Bubble above the dragon, sized using its exact CJK line wrapping, never a fixed
        // right-side text panel hiding the ritual equipment.
        String dialogue=wizardPrompt!=null?wizardPrompt:until>System.currentTimeMillis()?lines[mode]:"";
        float bubbleX=w*TempleStageLayout.BUBBLE_CENTER,bubbleWidth=w*TempleStageLayout.BUBBLE_WIDTH,bubbleY=8*density;
        float sz=Math.max(14*density,Math.min(21*density,w*.042f));
        float personTop=5*density;
        if(!dialogue.isEmpty()){Paint metrics=new Paint(Paint.ANTI_ALIAS_FLAG);metrics.setTypeface(font);metrics.setTextSize(sz);Paint.FontMetrics fm=metrics.getFontMetrics();
            CasinoSpeechLayout layout=new CasinoSpeechLayout(dialogue,bubbleWidth,sz,fm.descent-fm.ascent,metrics::measureText);
            personTop=bubbleY+layout.height+7*density;}
        float l=w*TempleStageLayout.DRAGON_LEFT,r=w*TempleStageLayout.DRAGON_RIGHT;
        Bitmap person=attendant[expression];Rect clip=person!=null?new Rect(0,Math.round(person.getHeight()*.125f),person.getWidth(),Math.round(person.getHeight()*.99f)):null;
        if(person==null&&legacy!=null){person=legacy;int fw=person.getWidth()/2,fh=person.getHeight()/2;clip=new Rect(expression%2*fw,expression/2*fh,(expression%2+1)*fw,(expression/2+1)*fh);}
        float personBottom=Math.min(front,rear+h*.075f);
        RectF personBox=fit(c,person,clip,l,Math.min(personTop,personBottom-40*density),r,personBottom);
        if(dedicatedBackdrop&&region!=null)foregroundAltar(c,backdrop,region,w,h);
        float pl=w*TempleStageLayout.PROP_LEFT,pr=w*TempleStageLayout.PROP_RIGHT;
        float propBottom=front-h*.007f,propTop=8*density;
        if(tarotPicking&&horizontal&&stage!=null)propBottom=Math.min(propBottom,stage.cardY*density-6*density);
        Bitmap activeProp=ritualArt!=null&&ritualArt.getWidth()%3==0?ritualArt:prop;
        Rect propFrame=activeProp==ritualArt&&ritualArt!=null?new Rect(ritualPhase*ritualArt.getWidth()/3,0,(ritualPhase+1)*ritualArt.getWidth()/3,ritualArt.getHeight()):null;
        c.save();if(ritualPhase==1){float t=(android.os.SystemClock.uptimeMillis()-ritualAt)/1000f;float x=(pl+pr)/2,y=(propTop+propBottom)/2;
            switch(mode){case 1:c.rotate((float)Math.sin(t*25)*7,x,y);break;case 3:c.rotate((float)Math.sin(t*5)*4,x,y);break;case 4:c.rotate((float)Math.sin(t*7)*3,x,y);break;case 5:c.translate((float)Math.sin(t*17)*w*.012f,0);break;default:float pulse=1f+(float)Math.sin(t*8)*.025f;c.scale(pulse,pulse,x,y);}}
        // Every method's actual equipment is visible from entry onward, including the
        // tarot deck above the selectable cards. Preserve source aspect and transparency.
        if(propBottom>propTop)fit(c,activeProp,propFrame,pl,propTop,pr,propBottom);c.restore();
        if(!dialogue.isEmpty())CasinoSpeechBubble.draw(getContext(),c,paint,font,dialogue,bubbleX,bubbleY,bubbleWidth,sz,personBox.centerX(),personBox.top+personBox.height()*.28f);
        if(ritualPhase==1&&attached)postInvalidateOnAnimation();
    }
}
