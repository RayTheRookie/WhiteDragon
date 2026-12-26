package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.io.InputStream;

/** A time-based renderer; movement, pose and particle clocks are independent. */
final class PetView extends View {
    static final int HEART=1,COOKIE=2,SPARKLE=3,BOOK=4,BUBBLE=5,PINK=6;
    private static Bitmap denseAtlas,coreHD,sequence,plumpCore,plumpActions,plumpSports;
    private Bitmap atlas,poses,peekAtlas,activities,idleAtlas,plumpStudy,workshopAtlas;
    private final boolean preview;
    private static final java.util.concurrent.Executor DECODER=new java.util.concurrent.ThreadPoolExecutor(
            0,1,10,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.LinkedBlockingQueue<Runnable>());
    private static AtlasCache<Bitmap> extras;
    private static AtlasCache<Bitmap> makeCache(final Context app){
        return new AtlasCache<>(24*1024*1024,DECODER,new AtlasCache.Loader<Bitmap>(){
            public Bitmap read(String name){return PetView.read(app,name);}
            public int bytes(Bitmap b){return b.getAllocationByteCount();}
        });
    }
    static void trimExtras(){if(extras!=null)extras.clear();}
    // Rendering and simulation have separate clocks: a still awake pet still
    // breathes at display cadence even when its physics updates are throttled.
    private void scheduleDraw(){
        if(!running)return;
        long now=SystemClock.uptimeMillis();
        if(asleep&&now-sleepClock>1100&&!needsFastFrames(now))postInvalidateDelayed(32);
        else postInvalidateOnAnimation();
    }
    boolean needsFastFrames(long now){
        return pendingVisual!=null||workshop||now<touchEnd||now<actionEnd||now<wakeEnd||now<idleEnd||now<sceneEnd||
               now<hungerSceneEnd||edgeSeconds>0||Math.abs(Math.IEEEremainder(supportVisual-supportTarget,360))>1||
               (hungerLevel>0&&state==DragonPhysics.IDLE&&now%16000<2100)||
               (asleep&&now-sleepClock<1100)||now-stateStart<450||now-talkStart<1200;
    }
    private final AtlasCache.Selection<Bitmap> scenePick=new AtlasCache.Selection<>(),touchPick=new AtlasCache.Selection<>(),
        moodPick=new AtlasCache.Selection<>(),sulkPick=new AtlasCache.Selection<>(),strollPick=new AtlasCache.Selection<>(),
        hungerPick=new AtlasCache.Selection<>(),routinePick=new AtlasCache.Selection<>(),
        annoyedPick=new AtlasCache.Selection<>(),sleepPick=new AtlasCache.Selection<>();
    private long edgeEpoch=0;
    private boolean motionDominant=false;
    private Bitmap preparedRoutine;private int preparedKind=-1;
    private java.util.function.Consumer<Bitmap> pendingVisual;
    private String pendingAtlas;
    private long visualDeadline=0;
    private void prefetch(String... names){if(!preview&&extras!=null)for(String name:names)extras.request(name);}
    void prefetchInteraction(){prefetch("trust_touch.webp","touch_tier.webp");}
    void prefetchCare(){prefetch("care_luxury.webp","touch_tier.webp");}
    void prefetchDaily(){prefetch("stroll.webp","study_hd.webp","exercise_hd.webp","edge_sleep.webp");}
    void prefetchRoutine(int kind){
        if(kind==CareModel.READ)prefetch("study_hd.webp");
        else if(kind==CareModel.TRAIN)prefetch("exercise_hd.webp");
        else if(kind==CareModel.WALK)prefetch("stroll.webp");
        else if(kind==CareModel.NAP)prefetch("edge_sleep.webp");
    }
    boolean routineReady(int kind,long elapsed){
        if(kind!=CareModel.READ&&kind!=CareModel.TRAIN)return true;
        String name=kind==CareModel.READ?"study_hd.webp":"exercise_hd.webp";
        preparedRoutine=extras==null?null:extras.request(name);preparedKind=kind;
        return preparedRoutine!=null||extras==null||extras.failed(name)||elapsed>=1500;
    }
    void prefetchEdge(){prefetch("edge_sleep.webp","tsundere_peek.webp");}
    private void prefetchRecovery(){prefetch("mood_motion.webp","tsundere_peek.webp");}
    void prefetchIdle(){prefetch("stroll.webp");}
    // Explicit reactions wait briefly for their artwork instead of displaying
    // an unrelated fallback followed by a sudden pose switch. If the asset is
    // genuinely unavailable, the fallback is selected for the whole reaction.
    private void queueVisual(String name,java.util.function.Consumer<Bitmap> start){
        discardPending();
        Bitmap ready=extras==null?null:extras.request(name);
        if(ready!=null||extras==null||extras.failed(name)){start.accept(ready);invalidate();return;}
        pendingAtlas=name;pendingVisual=start;visualDeadline=SystemClock.uptimeMillis()+1500;invalidate();
    }
    private void pumpPending(long now){
        if(pendingVisual==null)return;
        Bitmap ready=extras==null?null:extras.request(pendingAtlas);
        if(ready==null&&extras!=null&&!extras.failed(pendingAtlas)&&now<visualDeadline)return;
        java.util.function.Consumer<Bitmap> start=pendingVisual;
        discardPending();start.accept(ready);
    }
    private void discardPending(){pendingVisual=null;pendingAtlas=null;visualDeadline=0;}
    private Bitmap pick(AtlasCache.Selection<Bitmap> selection,String name,long segment){
        return selection.select(extras,preview?null:name,segment);
    }
    private void clearPicks(){
        scenePick.clear();touchPick.clear();moodPick.clear();sulkPick.clear();
        strollPick.clear();hungerPick.clear();routinePick.clear();annoyedPick.clear();sleepPick.clear();preparedRoutine=null;preparedKind=-1;
    }
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Rect src=new Rect();private final RectF dest=new RectF();private final Path path=new Path();
    private boolean running=false,plump=false,peekTalk=false,grumpy=false;
    private int state=DragonPhysics.IDLE,side=0,gesture=0,kind=0,pose=-1,expression=0,fitness=0,careTask=-1;
    private long talkStart=0,idleStart=0,idleEnd=0,touchEnd=0,touchStart=0,sleepClock=0,wakeEnd=0;
    private int routineKind=-1,routineVariant=-1,oldRoutineVariant=-1,oldRoutineFrame=0;
    private long routineStart=0,routineNudge=0;
    private int idleKind=0,touchKind=0;private boolean asleep=false;
    private float fullW=0,fullH=0,reveal=1;
    private boolean tsundere=false,edgeSleeping=false,leisure=false;private int trustKind=-1;
    private float nominalW=0,nominalH=0,hitSpriteX=0,hitSpriteY=0,hitSpriteW=1,hitSpriteH=1;private float edgeSeconds=0,supportVisual=0,verticalSpeed=0;private int supportEdge=0,edgeGesture=0,supportTarget=0;private float hitFit=1,hitOffsetX=0,hitOffsetY=0,hitAngle=0;
    private float speed=0,roll=0,swing=0,lean=0,shapeX=1,shapeY=1,peek=1;
    private long actionStart=0,actionEnd=0,stateStart=0,lastDraw=0;
    private int sceneType=-1,sceneRow=-1,petTier=0,hitPoseRow=-1,hitPoseFrame=0;private long sceneStart,sceneEnd;
    private boolean workshop=false,workshopLeft=true;private long workshopStart=0;private float workshopBlend=0;
    private int hungerLevel=0;private boolean hungerPout=false;private long hungerSceneStart=0,hungerSceneEnd=0;
    private static final int[] PING={0,1,2,3,2,1};
    boolean sceneActive(){long now=SystemClock.uptimeMillis();pumpPending(now);return pendingVisual!=null||now<sceneEnd||now<hungerSceneEnd;}
    void setHunger(int level){
        int old=hungerLevel;hungerLevel=Math.max(0,Math.min(2,level));
        if(hungerLevel==0){hungerSceneEnd=0;if("hunger.webp".equals(pendingAtlas))discardPending();}
        else if(old==0)prefetch("hunger.webp");
    }
    boolean hungerReady(){
        long now=SystemClock.uptimeMillis();
        return !asleep&&hungerLevel>0&&state==DragonPhysics.IDLE&&!sceneActive()&&now>=actionEnd&&now>=touchEnd&&now>=idleEnd&&now>=wakeEnd;
    }
    void hungerScene(boolean pout){
        if(!hungerReady())return;
        // This is a two-second visual reaction only; gravity, feeding and user interactions still win.
        queueVisual("hunger.webp",bitmap->{
            hungerPout=pout;hungerSceneStart=SystemClock.uptimeMillis();hungerSceneEnd=hungerSceneStart+2250;
            hungerPick.pin("hunger.webp",hungerSceneStart,bitmap);
        });
    }
    void setTier(int value){int next=Math.max(0,Math.min(3,value));if(next!=petTier&&next>0)prefetch("touch_tier.webp");petTier=next;}
    void careScene(int row,long duration){beginScene(0,row,duration);}
    void tierScene(int row,long duration){beginScene(1,row,duration);}
    private void beginScene(int type,int row,long duration){
        cancelAction();
        String name=type==0?"care_luxury.webp":"touch_tier.webp";
        queueVisual(name,bitmap->{
            sceneType=type;sceneRow=row;sceneStart=SystemClock.uptimeMillis();sceneEnd=sceneStart+duration;
            kind=type==0?(row<2?BUBBLE:row==4?SPARKLE:COOKIE):(row==4?0:petTier>=2?PINK:HEART);
            actionStart=sceneStart;actionEnd=sceneEnd;scenePick.pin(name,sceneStart,bitmap);
            // If an unavailable sheet has no detailed pose, use a consistent
            // original reaction for the entire action.
            if(bitmap==null){if(type==0&&row>=2)pose=4;else gesture=3;}
        });
    }
    private int sceneFrame(long now){long step=sceneType==0?(sceneRow==3?390:sceneRow==1?285:240):185;if(now>=sceneEnd-220)return 0;return PING[(int)((Math.max(0,now-sceneStart)/step)%PING.length)];}
    PetView(Context c){this(c,false);}
    PetView(Context c,boolean preview){
        super(c);
        this.preview=preview;
        if(denseAtlas==null)denseAtlas=optional(c,"core_dense.png");
        // The control-center preview is always idle and shares just this one sheet.
        if(!preview||denseAtlas==null)atlas=read(c,"dragon.png");
        if(!preview){
            if(extras==null)extras=makeCache(c.getApplicationContext());
            poses=read(c,"poses.png");
            if(sequence==null)sequence=read(c,"animation.png");
            peekAtlas=read(c,"peek.png");
            activities=read(c,"activities.png");
            idleAtlas=read(c,"idle.png");
            if(plumpCore==null)plumpCore=optional(c,"plump_core.png");
            if(plumpActions==null)plumpActions=optional(c,"plump_actions.png");
            if(plumpSports==null)plumpSports=optional(c,"plump_sports.png");
            plumpStudy=optional(c,"plump_study.png");
            workshopAtlas=optional(c,"work_edge.webp");
            // Warm tiny, common interaction atlases only. Larger activity and
            // recovery sheets remain lazy and are queued by their entry points.
            prefetch("trust_touch.webp","stroll.webp","touch_tier.webp");
        }
        setContentDescription("小白龙，轻点摸头，长按养成菜单，拖动或倾斜");
    }
    private static Bitmap read(Context c,String n){
        String asset=n.endsWith(".png")?n.substring(0,n.length()-4)+".webp":n;
        try(InputStream s=c.getAssets().open(asset)){Bitmap b=BitmapFactory.decodeStream(s);if(b==null)throw new IllegalStateException(asset);return b;}
        catch(Exception e){try(InputStream s=c.getAssets().open(n)){Bitmap b=BitmapFactory.decodeStream(s);if(b==null)throw new IllegalStateException(n);return b;}catch(Exception ex){throw new IllegalStateException(n,ex);}}
    }
    static Bitmap coreBitmap(){return denseAtlas!=null?denseAtlas:coreHD;}
    static Bitmap jumpBitmap(){return sequence;}
    static Bitmap plumpCoreBitmap(){return plumpCore;}
    static Bitmap plumpActionBitmap(){return plumpActions;}
    static Bitmap plumpSportsBitmap(){return plumpSports;}
    private Bitmap optional(Context c,String n){try{return read(c,n);}catch(RuntimeException ex){return null;}}
    void setRoutine(int kind,int variant){
        long now=SystemClock.uptimeMillis();
        if(kind==routineKind&&variant==routineVariant)return;
        oldRoutineVariant=kind==routineKind?routineVariant:-1;oldRoutineFrame=routineFrame(now);
        Bitmap previous=null;String name=null;
        if(kind==CareModel.READ||kind==CareModel.TRAIN){
            name=kind==CareModel.READ?"study_hd.webp":"exercise_hd.webp";
            // Reuse the active sheet across variant changes, even after an
            // LRU pressure event. Hold a prefetched ready reference from the
            // service's readiness check as well.
            if(oldRoutineVariant>=0)previous=pick(routinePick,name,routineStart);
            if(previous==null&&kind==preparedKind)previous=preparedRoutine;
            if(previous==null&&extras!=null)previous=extras.request(name);
            if(oldRoutineVariant>=0&&pick(routinePick,name,routineStart)==null)oldRoutineVariant=-1;
        }
        routineKind=kind;routineVariant=variant;routineStart=now;routineNudge=0;
        if(name!=null)routinePick.pin(name,routineStart,previous);else routinePick.clear();
        preparedRoutine=null;preparedKind=-1;invalidate();
    }
    void interactRoutine(){routineNudge+=180;invalidate();}
    private int routineFrame(long now){
        long length=routineKind==CareModel.READ?420:180;return (int)(((Math.max(0,now-routineStart)+routineNudge)/length)%4);
    }
    private void hdSprite(Canvas c,Bitmap bitmap,int row,int frame,float w,float h,float x,float y,float alpha,boolean mirror){
        int cw=bitmap.getWidth()/4,ch=bitmap.getHeight()/4;
        src.set(frame*cw,row*ch,(frame+1)*cw,(row+1)*ch);dest.set(x,y,x+w,y+h);
        paint.setColor(Color.WHITE);paint.setAlpha(Math.max(0,Math.min(255,(int)(alpha*255))));
        if(mirror){c.save();c.scale(-1,1,x+w/2,y+h/2);c.drawBitmap(bitmap,src,dest,paint);c.restore();}
        else c.drawBitmap(bitmap,src,dest,paint);paint.setAlpha(255);
    }
    void start(){running=true;lastDraw=0;invalidate();}
    void stop(){running=false;discardPending();clearPicks();invalidate();}
    void motion(int s,float v,float a,int edge,boolean talked,boolean fat,boolean angry,float bw,float bh,float fraction,int mood,int fit,int task){
        boolean changed=state!=s;
        if(changed){
            state=s;stateStart=SystemClock.uptimeMillis();
            if(s==DragonPhysics.ROLL||s==DragonPhysics.DIZZY||s==DragonPhysics.SULK||s==DragonPhysics.REST_APPROACH)prefetchRecovery();
            if(s==DragonPhysics.PEEK_APPROACH||s==DragonPhysics.PEEK_ENTER||s==DragonPhysics.PEEK)prefetchEdge();
        }
        if(talked&&!peekTalk)talkStart=SystemClock.uptimeMillis();
        speed=v;roll=a;side=edge;peekTalk=talked;expression=mood;fitness=fit;careTask=task;plump=fat;grumpy=angry;fullW=bw;fullH=bh;reveal=fraction;
        // A running view already has one VSYNC-driven draw stream. Do not
        // force a second invalidation on every simulation tick.
        if(changed||!running)invalidate();
    }
    void setNominalSize(float w,float h){if(w==nominalW&&h==nominalH)return;nominalW=w;nominalH=h;invalidate();}
    void setLeisure(boolean value){if(value&&!leisure)prefetch("stroll.webp");leisure=value;}
    void setEdgeSleeping(boolean value){if(value&&!edgeSleeping)prefetch("edge_sleep.webp");edgeSleeping=value;invalidate();}
    /** Keeps the crafting animation within the same peek-window geometry; physics remains in charge. */
    void setWorkshop(boolean working,boolean left){
        if(workshop==working&&workshopLeft==left)return;
        if(working&&!workshop)workshopStart=SystemClock.uptimeMillis();
        workshop=working;workshopLeft=left;invalidate();
    }
    void setSupport(int edge,int angle,float vy,int gesture,float time,boolean annoyed){
        if(time>0&&(edgeSeconds<=0||gesture!=edgeGesture||time>edgeSeconds+.05f)){edgeEpoch++;prefetch("mood_motion.webp");}
        supportEdge=edge;supportTarget=angle;verticalSpeed=vy;edgeGesture=gesture;edgeSeconds=time;tsundere=annoyed;
    }
    private void gridSprite(Canvas c,Bitmap bitmap,int cols,int rows,int row,int frame,float w,float h,float x,float y,boolean mirror){
        int cw=bitmap.getWidth()/cols,ch=bitmap.getHeight()/rows;frame=Math.max(0,Math.min(cols-1,frame));
        src.set(frame*cw,row*ch,(frame+1)*cw,(row+1)*ch);dest.set(x,y,x+w,y+h);paint.setColor(Color.WHITE);paint.setAlpha(255);
        if(mirror){c.save();c.scale(-1,1,x+w/2,y+h/2);c.drawBitmap(bitmap,src,dest,paint);c.restore();}
        else c.drawBitmap(bitmap,src,dest,paint);
    }
    /** Visible head position in this window after support-edge rotation and fitting. */
    float[] speechAnchor(){
        float w=getWidth(),h=getHeight();
        if(w<=0||h<=0)return new float[]{w*.5f,h*.45f};
        if(state==DragonPhysics.PEEK||state==DragonPhysics.PEEK_ENTER||state==DragonPhysics.PEEK_EXIT||state==DragonPhysics.REST_ENTER||state==DragonPhysics.REST_EXIT)
            return new float[]{w*.5f,state==DragonPhysics.PEEK&&workshop&&workshopAtlas!=null&&!asleep?h*.32f:h*.44f};
        float nx=.50f,ny=.31f;
        if(hitPoseRow==2&&(hitPoseFrame==1||hitPoseFrame==2)){nx=.30f;ny=.70f;}
        float sx=(hitSpriteX+hitSpriteW*nx-w/2)*hitFit,sy=(hitSpriteY+hitSpriteH*ny-h/2)*hitFit;
        double a=Math.toRadians(hitAngle);
        float x=(float)(sx*Math.cos(a)-sy*Math.sin(a))+w/2+hitOffsetX;
        float y=(float)(sx*Math.sin(a)+sy*Math.cos(a))+h/2+hitOffsetY;
        return new float[]{Math.max(0,Math.min(w,x)),Math.max(0,Math.min(h,y))};
    }
    int hitZone(float x,float y){
        double a=Math.toRadians(hitAngle);float dx=x-getWidth()/2f-hitOffsetX,dy=y-getHeight()/2f-hitOffsetY;
        float localX=(float)(dx*Math.cos(a)+dy*Math.sin(a))/Math.max(.2f,hitFit)+getWidth()/2f;
        float localY=(float)(-dx*Math.sin(a)+dy*Math.cos(a))/Math.max(.2f,hitFit)+getHeight()/2f;
        return TouchZones.poseClassify(hitPoseRow,hitPoseFrame,(localX-hitSpriteX)/Math.max(1,hitSpriteW),(localY-hitSpriteY)/Math.max(1,hitSpriteH));
    }
    void setMotionDominant(boolean value){if(motionDominant!=value){motionDominant=value;invalidate();}}
    void interruptAmbientMotion(){cancelAction();wakeEnd=0;setMotionDominant(true);invalidate();}
    void cancelAction(){discardPending();scenePick.clear();touchPick.clear();hungerPick.clear();actionEnd=0;pose=-1;kind=0;idleEnd=touchEnd=0;trustKind=-1;sceneEnd=0;hungerSceneEnd=0;sceneType=sceneRow=-1;}
    void chatNap(){cancelAction();idleKind=4;idleStart=SystemClock.uptimeMillis();idleEnd=idleStart+2200;invalidate();}
    void idleGesture(int which){if(asleep||SystemClock.uptimeMillis()<actionEnd)return;idleKind=which;idleStart=SystemClock.uptimeMillis();idleEnd=idleStart+1800;invalidate();}
    void trustReaction(int which){
        cancelAction();
        queueVisual("trust_touch.webp",bitmap->{
            trustKind=which;touchKind=which;touchStart=SystemClock.uptimeMillis();touchEnd=touchStart+1500;
            touchPick.pin("trust_touch.webp",touchStart,bitmap);
            if(which==0||which==1){kind=HEART;actionStart=touchStart;actionEnd=touchEnd;}
        });
    }
    void touchReaction(int which){cancelAction();touchKind=which;touchStart=SystemClock.uptimeMillis();touchEnd=touchStart+1200;if(which==0){kind=HEART;actionStart=touchStart;actionEnd=touchEnd;}invalidate();}
    void setSleeping(boolean value){if(asleep==value)return;if(value&&edgeSleeping)prefetch("edge_sleep.webp");asleep=value;cancelAction();sleepClock=SystemClock.uptimeMillis();if(!value)wakeEnd=sleepClock+650;invalidate();}
    private void idleSprite(Canvas c,int row,int frame,float w,float h,float x,float y){
        int cw=idleAtlas.getWidth()/4,ch=idleAtlas.getHeight()/3;src.set(frame*cw,row*ch,(frame+1)*cw,(row+1)*ch);dest.set(x,y,x+w,y+h);paint.setColor(Color.WHITE);paint.setAlpha(255);c.drawBitmap(idleAtlas,src,dest,paint);
    }
    void lift(float dx,float dy){swing=Math.max(-30f,Math.min(30f,-dx*.75f));}
    void react(int row,int effect,int loops){discardPending();gesture=row;kind=effect;pose=-1;actionStart=SystemClock.uptimeMillis();actionEnd=actionStart+Math.min(4000,Math.max(900,loops*900));invalidate();}
    void eat(int food){discardPending();pose=4;kind=COOKIE;actionStart=SystemClock.uptimeMillis();actionEnd=actionStart+2400;invalidate();}
    void sulk(){discardPending();pose=7;kind=0;actionStart=SystemClock.uptimeMillis();actionEnd=actionStart+1700;invalidate();}
    void wave(){react(3,SPARKLE,1);}
    private void sprite(Canvas c,int row,int frame,boolean extra,float w,float h,float x,float y){
        int cw=extra?poses.getWidth()/4:192,ch=extra?poses.getHeight()/2:208;
        src.set(frame*cw,row*ch,(frame+1)*cw,(row+1)*ch);dest.set(x,y,x+w,y+h);
        paint.setColor(Color.WHITE);paint.setAlpha(255);c.drawBitmap(extra?poses:atlas,src,dest,paint);
    }
    private void sequence(Canvas c,int row,int frame,float w,float h,float x,float y){
        int cw=sequence.getWidth()/4,ch=sequence.getHeight()/3;src.set(frame*cw,row*ch,(frame+1)*cw,(row+1)*ch);dest.set(x,y,x+w,y+h);paint.setColor(Color.WHITE);paint.setAlpha(255);c.drawBitmap(sequence,src,dest,paint);
    }
    private void activitySprite(Canvas c,int row,int frame,float w,float h,float x,float y){
        int cw=activities.getWidth()/4,ch=activities.getHeight()/3;src.set(frame*cw,row*ch,(frame+1)*cw,(row+1)*ch);dest.set(x,y,x+w,y+h);paint.setColor(Color.WHITE);paint.setAlpha(255);c.drawBitmap(activities,src,dest,paint);
    }
    private void peekSprite(Canvas c,int side,int frame,float w,float h,float reveal,float alpha){
        int row=side<0?0:1,cw=peekAtlas.getWidth()/3,ch=peekAtlas.getHeight()/2;float dw=h*cw/ch;
        float x=side<0?-(1-reveal)*dw:w-dw+(1-reveal)*dw;
        src.set(frame*cw,row*ch,(frame+1)*cw,(row+1)*ch);dest.set(x,0,x+dw,h);
        paint.setColor(Color.WHITE);paint.setAlpha((int)(255*alpha));c.drawBitmap(peekAtlas,src,dest,paint);paint.setAlpha(255);
    }
    private void annoyedPeek(Canvas c,int side,int phase,float w,float h,float reveal,float alpha){
        Bitmap tsundereAtlas=pick(annoyedPick,"tsundere_peek.webp",stateStart);
        if(tsundereAtlas==null){peekSprite(c,side,Math.min(2,phase),w,h,reveal,alpha);return;}
        int row=side<0?0:1,cw=tsundereAtlas.getWidth()/4,ch=tsundereAtlas.getHeight()/2;float dw=h*cw/ch;
        float x=side<0?-(1-reveal)*dw:w-dw+(1-reveal)*dw;
        phase=Math.max(0,Math.min(3,phase));src.set(phase*cw,row*ch,(phase+1)*cw,(row+1)*ch);dest.set(x,0,x+dw,h);
        paint.setColor(Color.WHITE);paint.setAlpha((int)(255*alpha));c.drawBitmap(tsundereAtlas,src,dest,paint);paint.setAlpha(255);
    }
    private void drawWorkshop(Canvas c,float w,float h,long now,float alpha){
        if(workshopAtlas==null)return;
        int cw=workshopAtlas.getWidth()/4,ch=workshopAtlas.getHeight()/2;
        if(cw<=0||ch<=0)return;
        long elapsed=Math.max(0,now-workshopStart);
        long cycle=elapsed%12000L;
        int row=cycle>=10200L?1:0;
        int frame=row==0?PING[(int)((cycle/170)%PING.length)]:Math.min(3,(int)((cycle-10200L)/450L));
        float scale=Math.min(w/cw,h/ch),dw=cw*scale,dh=ch*scale;
        boolean left=side==0?workshopLeft:side<0;
        float x=left?0:w-dw,y=Math.max(0,h-dh);
        src.set(frame*cw,row*ch,(frame+1)*cw,(row+1)*ch);dest.set(x,y,x+dw,y+dh);
        paint.setColor(Color.WHITE);paint.setAlpha(Math.max(0,Math.min(255,(int)(255*alpha))));
        if(!left){c.save();c.scale(-1,1,x+dw/2,y+dh/2);c.drawBitmap(workshopAtlas,src,dest,paint);c.restore();}
        else c.drawBitmap(workshopAtlas,src,dest,paint);
        paint.setAlpha(255);
    }
    private void drawEdgeSleep(Canvas c,float w,float h,long now){
        float sec=(now-sleepClock)/1000f;
        int frame=sec<.30f?0:sec<.60f?1:((now-sleepClock)/850%2==0?2:3);
        float dw=h*270/384f, x=side<0?0:w-dw;
        Bitmap edgeSleepAtlas=pick(sleepPick,"edge_sleep.webp",sleepClock);
        if(edgeSleepAtlas!=null)gridSprite(c,edgeSleepAtlas,4,2,side<0?0:1,frame,dw,h,x,0,false);
        else peekSprite(c,side,0,w,h,1,1);
        if(sec>.6f){
            float pulse=.5f+.5f*(float)Math.sin(sec*2.5f);
            float bx=x+dw*(side<0?(frame==2?.18f:.17f):.88f),by=h*(side<0?(frame==2?.57f:.59f):(frame==2?.55f:.57f)),r=h*(.025f+pulse*.027f);
            paint.setColor(Color.argb(120,183,213,249));c.drawOval(bx-r,by-r,bx+r,by+r*1.1f,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,h*.013f));paint.setColor(Color.argb(160,208,233,255));c.drawOval(bx-r,by-r,bx+r,by+r*1.1f,paint);paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(190,255,255,255));c.drawCircle(bx-r*.30f,by-r*.35f,r*.27f,paint);
            paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD_ITALIC));paint.setTextSize(h*.15f);
            for(int j=0;j<3;j++){float t=((now+j*650)%2400)/2400f;paint.setColor(Color.argb((int)(185*Math.sin(t*Math.PI)),134,101,172));float zx=side<0?w*(.58f+t*.15f):w*(.24f-t*.15f);c.drawText("z",zx,h*(.38f-.31f*t),paint);}paint.setAlpha(255);
        }
    }
    @Override protected void onDraw(Canvas c){
        hitPoseRow=-1;hitPoseFrame=0;long now=SystemClock.uptimeMillis();pumpPending(now);
        float dt=lastDraw==0?.016f:Math.min(.05f,(now-lastDraw)/1000f);lastDraw=now;
        float ease=1-(float)Math.exp(-dt*13);float t=(now-stateStart)/1000f,phase=now%2400/2400f*6.283185f;
        float w=getWidth(),h=getHeight();int row=0,f=0,ext=-1,seqRow=-1,seqFrame=0,activityRow=-1,activityFrame=0,idleRow=-1,idleFrame=0,hdRow=-1,hdFrame=0,denseRow=-1,denseFrame=0,moodRow=-1,moodFrame=0,strollFrame=-1,hungerRow=-1,hungerFrame=0;boolean coreMirror=false,drawRoutine=false,moodMirror=false,drawTrust=false;
        float targetLean=0,targetX=1,targetY=1,bob=0;
        boolean active=now<actionEnd;
        boolean quietVisual=state==DragonPhysics.IDLE&&!motionDominant;
        boolean sleepVisual=asleep&&!motionDominant&&MotionPriority.sleepVisual(state);
        boolean routineVisual=!motionDominant&&MotionPriority.routineVisual(state,routineKind,routineVariant);
        boolean stableScene=quietVisual&&!sleepVisual&&edgeSeconds<=0;
        // Keep one immutable selection for each logical reaction. No asset
        // arrival or LRU eviction can swap different sprites mid-animation.
        boolean special=stableScene&&now<sceneEnd;
        boolean sulk=state==DragonPhysics.SULK;
        if(state!=DragonPhysics.REST_EXIT)annoyedPick.clear();
        if(!(edgeSleeping&&sleepVisual))sleepPick.clear();
        Bitmap careAtlas=null,tierAtlas=null;
        if(now<sceneEnd){
            Bitmap scene=pick(scenePick,sceneType==0?"care_luxury.webp":"touch_tier.webp",sceneStart);
            if(special){if(sceneType==0)careAtlas=scene;else tierAtlas=scene;}
        }else scenePick.clear();
        if(!plump&&sulk&&petTier>0)tierAtlas=pick(sulkPick,"touch_tier.webp",stateStart);
        else sulkPick.clear();
        Bitmap moodAtlas=pick(moodPick,(state==DragonPhysics.DIZZY||sulk||state==DragonPhysics.REST||edgeSeconds>0)
                ?"mood_motion.webp":null,edgeSeconds>0&&state!=DragonPhysics.DIZZY&&!sulk&&state!=DragonPhysics.REST?Long.MIN_VALUE+edgeEpoch:stateStart);
        Bitmap trustAtlas=pick(touchPick,now<touchEnd&&trustKind>=0?"trust_touch.webp":null,touchStart);
        Bitmap strollAtlas=pick(strollPick,state==DragonPhysics.WALK&&leisure?"stroll.webp":null,stateStart);
        boolean explicitHunger=now<hungerSceneEnd;
        boolean cycleHunger=hungerLevel>0&&state==DragonPhysics.IDLE&&now%16000<2100;
        if(hungerLevel>0&&state==DragonPhysics.IDLE&&now%16000>=14800)prefetch("hunger.webp");
        Bitmap hungerAtlas=pick(hungerPick,explicitHunger||cycleHunger?"hunger.webp":null,explicitHunger?hungerSceneStart:Long.MIN_VALUE+now/16000);
        Bitmap hd=null;
        Bitmap sceneBitmap=stableScene&&now<sceneEnd?(sceneType==0?careAtlas:tierAtlas):null;
        int specialRow=sceneRow,specialFrame=sceneFrame(now);
        if(!plump&&state==DragonPhysics.SULK&&petTier>0&&tierAtlas!=null){sceneBitmap=tierAtlas;specialRow=4;specialFrame=petTier==1?Math.min(2,(int)(t*2)):petTier==2?Math.min(3,1+(int)(t*2)):2+(int)(t*1.5)%2;}
        
        if(state!=DragonPhysics.PEEK)workshopBlend=0;
        if(state==DragonPhysics.REST_ENTER||state==DragonPhysics.REST_EXIT||state==DragonPhysics.PEEK_ENTER||state==DragonPhysics.PEEK_EXIT){
            float whole=nominalW>0?nominalW:fullW>0?fullW:h*192/208f,height=nominalH>0?nominalH:fullH>0?fullH:h;float top=Math.max(0,h-height);
            float shift=side<0?w-whole:0;c.save();c.clipRect(0,0,w,h);
            if(state==DragonPhysics.REST_ENTER||state==DragonPhysics.PEEK_ENTER){int walkRow=side<0?2:1;int frame=(int)((now%100000L)*8/1000)%8;
                c.translate(0,-h*.032f*(float)Math.abs(Math.sin((now%10000)*.012)));
                if(plump&&plumpCore!=null)gridSprite(c,plumpCore,4,4,state==DragonPhysics.REST_ENTER?2:1,frame%4,whole,height,shift,top,side<0);else if(denseAtlas!=null)gridSprite(c,denseAtlas,8,3,state==DragonPhysics.REST_ENTER?2:1,frame,whole,height,shift,top,side<0);else sprite(c,walkRow,frame,false,whole,height,shift,top);
            }else{
                // A real partial-head pose holds on the edge, then the body slides out for the jump.
                float blend=state==DragonPhysics.PEEK_EXIT?DragonPhysics.smooth((reveal-.62f)/.34f):DragonPhysics.smooth((reveal-.48f)/.34f);
                if(blend<1){
                    if(state==DragonPhysics.REST_EXIT&&tsundere)annoyedPeek(c,side,reveal<.22f?0:t<.75f?1:t<1.2f?2:3,w,height*.68f,Math.min(1,reveal/.46f),1-blend);
                    else peekSprite(c,side,reveal<.32f?0:state==DragonPhysics.PEEK_EXIT?2:1,w,height*.68f,Math.min(1,reveal/.46f),1-blend);
                }
                if(blend>0){c.saveLayerAlpha(0,0,w,h,(int)(blend*255));int look=side<0?0:8;if(plump&&plumpCore!=null)gridSprite(c,plumpCore,4,4,0,0,whole,height,shift,top,side<0);else sprite(c,9+look/8,look%8,false,whole,height,shift,top);c.restore();}
            }
            c.restore();scheduleDraw();return;
        }
        if(state==DragonPhysics.PEEK){
            if(edgeSleeping&&sleepVisual){drawEdgeSleep(c,w,h,now);scheduleDraw();return;}
            float intro=DragonPhysics.smooth(t/.42f);
            int frame=peekTalk?((now-talkStart)<180?1:((now-talkStart)/170%4==0?1:2)):0;
            float p=peekTalk?1f:.96f;peek+=(p-peek)*ease;
            c.save();c.clipRect(0,0,w,h);
            // Keep ordinary peek visible during the entrance; blend into crafting instead of swapping abruptly.
            float want=workshop&&workshopAtlas!=null&&!asleep?1f:0f;
            workshopBlend+=(want-workshopBlend)*(1-(float)Math.exp(-dt*9));
            if(Math.abs(workshopBlend-want)<.015f)workshopBlend=want;
            float blend=workshopBlend*intro;
            if(blend<1f)peekSprite(c,side,frame,w,h,intro*peek,1f-blend);
            if(blend>0f)drawWorkshop(c,w,h,now,blend);
            c.restore();
            scheduleDraw();return;
        }
        if(state==DragonPhysics.ROLL){ext=3;targetLean=roll;targetX=targetY=.86f;bob=-h*.035f*(float)Math.abs(Math.sin(roll*Math.PI/180));}
        else if(state==DragonPhysics.WOBBLE){
            // Tiny recoil, blinking and a little body sway, never curl into a ball.
            f=(int)(t*10)%7;targetLean=(float)Math.sin(t*12)*4f;
            bob=-h*.006f*(float)Math.abs(Math.sin(t*10));
        }
        else if(state==DragonPhysics.STAGGER){
            // A distinct stumble: alternating steps with a wider counter-lean.
            float tangent=EdgeOrientation.tangent(speed,verticalSpeed,supportTarget);
            row=tangent<0?2:1;f=(int)(t*9)%8;coreMirror=tangent<0;
            if(denseAtlas!=null){denseRow=1;denseFrame=f;}
            targetLean=(float)Math.sin(t*10)*13f;
            bob=-h*.022f*(float)Math.abs(Math.sin(t*13));targetY=.97f+.03f*(float)Math.sin(t*13);
        }
        else if(state==DragonPhysics.LIFT){seqRow=1;seqFrame=(int)(t*9)%4;targetLean=swing;targetY=1.025f;bob=-h*.025f*(float)Math.sin(phase*2);swing*=Math.exp(-dt*3);}
        else if(state==DragonPhysics.FALL||state==DragonPhysics.REST_HOP){seqRow=2;seqFrame=t<.18f?0:1;targetLean=Math.max(-12,Math.min(12,speed*.07f));targetY=1.04f;}
        else if(state==DragonPhysics.LAND){seqRow=2;seqFrame=t<.14f?2:3;targetX=1.07f;targetY=.92f;bob=h*.025f;}
        else if(state==DragonPhysics.PEEK_APPROACH){row=side<0?2:1;f=(int)((now%100000L)*11/1000)%8;bob=-h*.025f*(float)Math.abs(Math.sin(t*15));}
        else if(state==DragonPhysics.DIZZY){
            if(moodAtlas!=null){moodRow=0;moodFrame=(int)(t*7)%6;}else ext=6;
            targetLean=(float)Math.sin(t*8)*10;bob=-h*.018f*(float)Math.abs(Math.sin(t*11));
        }
        else if(state==DragonPhysics.REST_APPROACH){
            if(denseAtlas!=null){denseRow=2;denseFrame=(int)(t*15)%8;coreMirror=side<0;}
            else{row=side<0?2:1;f=(int)(t*15)%8;}
            bob=-h*.045f*(float)Math.abs(Math.sin(t*13));
        }
        else if(state==DragonPhysics.SULK){
            if(moodAtlas!=null){moodRow=1;moodFrame=t<1.3f?Math.min(5,(int)(t*5)):t%5<3?5:4;}else ext=7;
            targetLean=0;targetY+=.007f*(float)Math.sin(phase);
        }
        else if(state==DragonPhysics.REST){if(moodAtlas!=null){moodRow=1;moodFrame=5;}else ext=7;}
        else if(edgeSeconds>0&&moodAtlas!=null&&state==DragonPhysics.IDLE){
            moodRow=edgeGesture==DragonPhysics.EDGE_CORNER?2:3;
            moodFrame=Math.min(5,Math.max(0,(int)((1-Math.min(1,edgeSeconds/1.2f))*6)));
            moodMirror=(supportEdge&1)!=0;bob=-h*.015f*(float)Math.abs(Math.sin(edgeSeconds*10));
        }
        else if(sleepVisual){
            activityRow=2;float sec=(now-sleepClock)/1000f;activityFrame=sec<.55f?0:sec<1.1f?1:2;
            targetY+=.012f*(float)Math.sin(phase);
        }
        else if(quietVisual&&now<wakeEnd){activityRow=2;activityFrame=3;}
        else if(quietVisual&&now<touchEnd&&trustKind>=0&&trustAtlas!=null){drawTrust=true;targetY+=.018f*(float)Math.sin((now-touchStart)*.013f);}
        else if(quietVisual&&now<touchEnd){idleRow=2;idleFrame=touchKind;targetLean=touchKind==1?-5:touchKind==3?5:0;bob=-h*.016f*(float)Math.abs(Math.sin((now-touchStart)*.017));}
        else if(routineVisual&&routineVariant>=0&&(routineKind==CareModel.READ||routineKind==CareModel.TRAIN)){
            hd=pick(routinePick,routineKind==CareModel.READ?"study_hd.webp":"exercise_hd.webp",routineStart);
            if(hd!=null){drawRoutine=true;
                float period=routineKind==CareModel.READ?1680f:720f;
                float u=((now-routineStart+routineNudge)%(long)period)/period;
                if(routineKind==CareModel.TRAIN){
                    if(routineVariant==0||routineVariant==3)bob=-h*.035f*(float)Math.abs(Math.sin(u*Math.PI*2));
                    else if(routineVariant==1)targetY=.99f+.025f*(float)Math.sin(u*6.283f);
                    else targetLean=(float)Math.sin(u*6.283f)*2;
                }else targetY+=.006f*(float)Math.sin(u*6.283f);
            }else{activityRow=routineKind==CareModel.READ?0:1;activityFrame=routineFrame(now);}
        }
        else if(quietVisual&&active&&careTask==CareModel.NAP){
            activityRow=2;float sec=(now-actionStart)/1000f;activityFrame=sec<.45f?0:sec<.95f?1:sec<3.1f?2:3;
            targetY+=.012f*(float)Math.sin(phase);
        }
        else if(quietVisual&&active&&pose>=0){if(pose==4){seqRow=0;seqFrame=Math.min(3,(int)((now-actionStart)/240)%4);}else ext=pose;bob=pose==4?-h*.012f*(float)Math.sin((now-actionStart)*.027f):0;}
        else if(state==DragonPhysics.RUN||state==DragonPhysics.WALK){
            float tangent=EdgeOrientation.tangent(speed,verticalSpeed,supportTarget);
            row=tangent>=0?1:2;float fps=(state==DragonPhysics.RUN?14:9)*(1+fitness*.002f);
            f=(int)((now%100000L)*fps/1000)%8;targetLean=Math.copySign(state==DragonPhysics.RUN?3:1.5f,tangent);
            bob=-h*(state==DragonPhysics.RUN?.045f:.022f)*(float)Math.abs(Math.sin(now*fps*Math.PI/4000));
            coreMirror=tangent<0;
            if(state==DragonPhysics.WALK&&leisure&&strollAtlas!=null){
                strollFrame=(int)(t*6.0f)%8;targetLean=0;bob=-h*.008f*(float)Math.abs(Math.sin(t*Math.PI*3));
            }else if(denseAtlas!=null){denseRow=state==DragonPhysics.RUN?2:1;denseFrame=f;}
            else if(coreHD!=null){hdRow=state==DragonPhysics.RUN?2:1;hdFrame=f%4;}
        }else if(quietVisual&&active&&gesture>=3){row=gesture;f=Math.min(AnimationController.COUNTS[row]-1,(int)((now-actionStart)/130)%AnimationController.COUNTS[row]);if(careTask==CareModel.TRAIN)bob=-h*(.025f+fitness*.0007f)*(float)Math.abs(Math.sin((now-actionStart)*.010));}
        else if(state==DragonPhysics.IDLE&&!plump&&hungerLevel>0&&now<hungerSceneEnd){
            if(hungerAtlas!=null){hungerRow=hungerPout?1:0;hungerFrame=PING[(int)((now-hungerSceneStart)/240%PING.length)];}
            else{ext=hungerPout?7:5;}
            targetLean=hungerPout?0:-2;bob=h*.010f*(float)Math.sin((now-hungerSceneStart)*.013f);
        }
        else if(quietVisual&&now<idleEnd){
            int fr=Math.min(3,(int)((now-idleStart)/450));
            if(idleKind==0||idleKind==1){idleRow=idleKind;idleFrame=fr;}
            else if(idleKind==2){row=3;f=fr;}
            else if(idleKind==4){activityRow=2;activityFrame=fr;}
            else {row=0;f=(int)((now-idleStart)/260)%7;targetLean=(float)Math.sin((now-idleStart)*.007)*4;}
        }
        else{
            long blink=now%4700;
            if(quietVisual&&expression==1&&now%18000<900){activityRow=2;activityFrame=0;}
            else if(quietVisual&&expression==3&&now%17000<700){ext=7;}
            else if(hungerLevel>0&&state==DragonPhysics.IDLE&&now%16000<2100){
                if(hungerAtlas!=null){hungerRow=0;hungerFrame=PING[(int)(now%16000/280%PING.length)];}
                else{ext=5;}
                bob=h*.008f*(float)Math.sin(now*.008f);
            }
            else{
                if(denseAtlas!=null){denseRow=0;denseFrame=blink<560?Math.min(7,(int)(blink/70)):0;}
                else if(coreHD!=null){hdRow=0;hdFrame=blink<380?Math.min(3,(int)(blink/100)):0;}
                else f=blink<400?Math.min(6,(int)(blink/65)):0;
            }
            targetY+=.008f*(float)Math.sin(phase);
        }
        Bitmap roundAtlas=null;int roundRow=0,roundFrame=0,roundRows=4;boolean roundMirror=false;
        if(plump&&plumpCore!=null){
            roundAtlas=plumpCore;
            // No whole-body widening. Each rounded pose is actually drawn.
            targetX=targetY=1;
            if(state==DragonPhysics.ROLL&&plumpActions!=null){roundAtlas=plumpActions;roundRow=2;roundFrame=0;}
            else if(state==DragonPhysics.LIFT&&plumpActions!=null){roundAtlas=plumpActions;roundRow=0;roundFrame=0;}
            else if((state==DragonPhysics.FALL||state==DragonPhysics.REST_HOP)&&plumpActions!=null){roundAtlas=plumpActions;roundRow=0;roundFrame=1;}
            else if(state==DragonPhysics.LAND&&plumpActions!=null){roundAtlas=plumpActions;roundRow=0;roundFrame=t<.14f?2:3;}
            else if(state==DragonPhysics.WOBBLE){roundRow=0;roundFrame=(int)(t*5)%3;}
            else if(state==DragonPhysics.STAGGER){roundRow=1;roundFrame=(int)(t*9)%4;roundMirror=speed<0;}
            else if(state==DragonPhysics.SULK||state==DragonPhysics.DIZZY||state==DragonPhysics.REST){
                roundRow=3;roundFrame=t<1.4f?Math.min(3,(int)(t*3f)):((int)(t*.75f)%2==0?2:3);
            }else if(state==DragonPhysics.REST_APPROACH||state==DragonPhysics.PEEK_APPROACH){
                roundRow=state==DragonPhysics.REST_APPROACH?2:1;roundFrame=(int)(t*8)%4;roundMirror=side<0;
            }else if((sleepVisual||quietVisual&&(now<wakeEnd||active&&careTask==CareModel.NAP))&&plumpActions!=null){
                roundAtlas=plumpActions;roundRow=2;roundFrame=now<wakeEnd?3:(now-sleepClock<800?2:(int)((now-sleepClock)/1000)%2);
            }else if(quietVisual&&active&&(pose==4||sceneType==0&&sceneRow==2)&&plumpActions!=null){
                roundAtlas=plumpActions;roundRow=1;roundFrame=Math.min(3,(int)((now-actionStart)/300)%4);
            }else if(routineVisual&&routineVariant>=0&&routineKind==CareModel.READ&&plumpStudy!=null){
                roundAtlas=plumpStudy;roundRows=2;roundRow=0;roundFrame=Math.max(0,Math.min(3,routineVariant));bob=-h*.004f*(float)Math.sin(phase);
            }else if(routineVisual&&routineVariant>=0&&routineKind==CareModel.TRAIN&&plumpActions!=null){
                if(routineVariant==0){roundRow=2;roundFrame=(int)(t*10)%4;roundMirror=speed<0;}
                else{roundAtlas=plumpActions;roundRow=3;roundFrame=routineVariant;bob=-h*.012f*(float)Math.abs(Math.sin(phase*2));}
            }else if(state==DragonPhysics.WALK||state==DragonPhysics.RUN){
                roundRow=state==DragonPhysics.RUN?2:1;roundFrame=(int)(t*(state==DragonPhysics.RUN?10:leisure?5:7))%4;roundMirror=EdgeOrientation.tangent(speed,verticalSpeed,supportTarget)<0;
                if(leisure){targetLean=0;bob=-h*.007f*(float)Math.abs(Math.sin(t*Math.PI*2));}
            }else if(quietVisual&&now<idleEnd&&idleKind==4&&plumpActions!=null){roundAtlas=plumpActions;roundRow=2;roundFrame=Math.min(3,(int)((now-idleStart)/500));}
            else if(quietVisual&&plumpStudy!=null&&(now<touchEnd||active&&kind!=0||now<idleEnd)){
                roundAtlas=plumpStudy;roundRows=2;roundRow=1;
                roundFrame=now<touchEnd?(trustKind>=0||touchKind==0?0:1):active?2:3;
                bob=-h*.008f*(float)Math.abs(Math.sin(phase*2));
            }else if((active&&pose==7)||expression==3||now%11500<1900){
                // Periodic concerned glance down at the full tummy, without repeated speech.
                roundRow=3;roundFrame=(int)(now%11500/475)%4;
            }else{
                roundRow=0;long blink=now%4700;roundFrame=blink<300?(int)(blink/100)%3:0;
            }
        }
        // Rotation is continuous during rolling, eased at all other transitions.
        if(state==DragonPhysics.ROLL)lean=targetLean;else{if(Math.abs(lean)>180)lean%=360;if(lean>180)lean-=360;if(lean<-180)lean+=360;lean+=(targetLean-lean)*ease;}
        shapeX+=(targetX-shapeX)*ease;shapeY+=(targetY-shapeY)*ease;
        float s=Math.min(w/192,h/208),dw=nominalW>0?nominalW:192*s,dh=nominalH>0?nominalH:208*s;
        // Reserve small padding for swing and rolling rotation.
        if(state==DragonPhysics.ROLL&&!plump){dw*=.92f;dh*=.92f;}
        float x=(w-dw)/2,y=(h-dh)/2;
        // At rest, feet face the selected edge at exactly 0/90/180/-90 degrees.
        // A brief transition between edges is smooth; raw sensor tilt never rotates the artwork.
        supportVisual=EdgeOrientation.approach(supportVisual,supportTarget,dt);
        float rotatedW=FixedSpriteGeometry.rotatedWidth(dw,dh,supportVisual);
        float rotatedH=FixedSpriteGeometry.rotatedHeight(dw,dh,supportVisual);
        float fit=nominalW>0?1:Math.min(1,Math.min(w/Math.max(1,rotatedW),h/Math.max(1,rotatedH)));
        float freeX=Math.max(0,(w-rotatedW*fit)/2),freeY=Math.max(0,(h-rotatedH*fit)/2);
        float offsetX=(supportEdge&1)!=0?-freeX:(supportEdge&2)!=0?freeX:0;
        float offsetY=(supportEdge&4)!=0?-freeY:(supportEdge&8)!=0?freeY:(nominalW==0?freeY:0);
        hitFit=fit;hitOffsetX=offsetX;hitOffsetY=offsetY;hitAngle=supportVisual;hitSpriteX=x;hitSpriteY=y;hitSpriteW=dw;hitSpriteH=dh;
        c.save();c.translate(offsetX,offsetY);c.rotate(supportVisual,w/2,h/2);c.scale(fit,fit,w/2,h/2);
        paint.setColor(Color.argb(35,48,38,65));c.drawOval(x+dw*.25f,y+dh*.955f,x+dw*.75f,y+dh*.99f,paint);
        c.save();c.translate(0,bob);c.rotate(lean,w/2,state==DragonPhysics.ROLL?y+dh*.64f:state==DragonPhysics.LIFT?y+dh*.23f:y+dh*.86f);
        c.scale(shapeX,shapeY,w/2,y+dh*.93f);
        if(sceneBitmap!=null&&(!plump||sceneType==0&&sceneRow!=2)){
            int sw=sceneBitmap.getWidth()/4,sh=sceneBitmap.getHeight()/5;float ww=Math.min(dw,dh*sw/sh),hh=ww*sh/sw;
            hitSpriteX=x+(dw-ww)/2;hitSpriteY=y+dh-hh;hitSpriteW=ww;hitSpriteH=hh;if(sceneBitmap==tierAtlas){hitPoseRow=specialRow;hitPoseFrame=specialFrame;}
            gridSprite(c,sceneBitmap,4,5,Math.max(0,Math.min(4,specialRow)),specialFrame,ww,hh,hitSpriteX,hitSpriteY,false);
        }else if(roundAtlas!=null)gridSprite(c,roundAtlas,4,roundRows,roundRow,roundFrame,dw,dh,x,y,roundMirror);
        else if(drawRoutine){
            int frame=routineFrame(now);boolean mirror=routineKind==CareModel.TRAIN&&routineVariant==0&&speed<0;
            float blend=oldRoutineVariant<0?1:DragonPhysics.smooth((now-routineStart)/220f);
            if(blend<1)hdSprite(c,hd,oldRoutineVariant,oldRoutineFrame,dw,dh,x,y,1-blend,false);
            hdSprite(c,hd,routineVariant,frame,dw,dh,x,y,blend,mirror);
        }
        else if(drawTrust){
            int base=trustKind%2*2, r=trustKind/2, f2=base+(int)((now-touchStart)/250%2);
            gridSprite(c,trustAtlas,4,2,r,f2,dw,dh,x,y,false);
        }
        else if(hungerRow>=0)gridSprite(c,hungerAtlas,4,2,hungerRow,hungerFrame,dw,dh,x,y,false);
        else if(moodRow>=0)gridSprite(c,moodAtlas,6,4,moodRow,moodFrame,dw,dh,x,y,moodMirror);
        else if(strollFrame>=0)gridSprite(c,strollAtlas,4,2,strollFrame/4,strollFrame%4,dw,dh,x,y,coreMirror);
        else if(denseRow>=0)gridSprite(c,denseAtlas,8,3,denseRow,denseFrame,dw,dh,x,y,coreMirror);
        else if(hdRow>=0)hdSprite(c,coreHD,hdRow,hdFrame,dw,dh,x,y,1,coreMirror);
        else if(idleRow>=0)idleSprite(c,idleRow,idleFrame,dw,dh,x,y);else if(activityRow>=0)activitySprite(c,activityRow,activityFrame,dw,dh,x,y);else if(seqRow>=0)sequence(c,seqRow,seqFrame,dw,dh,x,y);else if(ext>=0)sprite(c,ext/4,ext%4,true,dw,dh,x,y);else sprite(c,row,f,false,dw,dh,x,y);
        c.restore();c.restore();
        if(quietVisual&&active&&kind!=0)drawEffect(c,w,h,(now-actionStart)/(float)Math.max(1,actionEnd-actionStart));
        if(sleepVisual&&now-sleepClock>1100){
            paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD_ITALIC));paint.setTextSize(w*.12f);
            for(int i=0;i<3;i++){float z=((now+i*650)%2400)/2400f;paint.setColor(Color.argb((int)(130*Math.sin(z*Math.PI)),143,104,183));c.drawText("z",w*(.66f+z*.16f),h*(.43f-z*.26f),paint);}
            paint.setAlpha(255);
        }
        scheduleDraw();
    }
    private void drawEffect(Canvas c,float w,float h,float t){
        float r=Math.max(4,w*.04f);int alpha=(int)(255*Math.min(1,(1-t)*3));
        for(int i=0;i<3;i++){
            float x=w*(.24f+i*.26f)+(float)Math.sin(t*5+i)*r,y=h*(.55f-.42f*t)-i*r;
            paint.setColor((kind==HEART||kind==PINK)?Color.rgb(240,119,175):kind==COOKIE?Color.rgb(224,167,88):Color.rgb(244,194,89));paint.setAlpha(alpha);
            if(kind==HEART||kind==PINK&&i%2==0){path.reset();path.moveTo(x,y+r);path.cubicTo(x-r*2,y-r*.4f,x-r,y-r*1.7f,x,y-r*.6f);path.cubicTo(x+r,y-r*1.7f,x+r*2,y-r*.4f,x,y+r);path.close();c.drawPath(path,paint);}
            else if(kind==COOKIE)c.drawCircle(x,y,r,paint);
            else if(kind==BUBBLE||kind==PINK){
                float br=r*(1.15f+.3f*i);paint.setColor(kind==PINK?Color.argb(alpha*2/5,247,164,205):Color.argb(alpha*2/5,148,224,240));c.drawCircle(x,y,br,paint);
                paint.setColor(kind==PINK?Color.argb(alpha,235,132,185):Color.argb(alpha,144,205,231));paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,r*.22f));c.drawCircle(x,y,br,paint);paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.argb(alpha,255,255,255));c.drawCircle(x-br*.33f,y-br*.35f,br*.25f,paint);
            }
            else{path.reset();path.moveTo(x,y-r);path.lineTo(x+r*.25f,y-r*.25f);path.lineTo(x+r,y);path.lineTo(x+r*.25f,y+r*.25f);path.lineTo(x,y+r);path.lineTo(x-r*.25f,y+r*.25f);path.lineTo(x-r,y);path.lineTo(x-r*.25f,y-r*.25f);path.close();c.drawPath(path,paint);}
        }
        paint.setAlpha(255);
    }
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
}
