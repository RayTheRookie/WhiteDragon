package com.peachice.whitedragon;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Random;
import com.peachice.whitedragon.desktop.WindowsDesktop;

public final class PetService extends Service {
    static final String ACTION_STOP="com.peachice.whitedragon.STOP",ACTION_RESIZE="com.peachice.whitedragon.RESIZE",ACTION_RECALL="com.peachice.whitedragon.RECALL";
    private static final String CHANNEL="dragon_overlay";
    private static final int NOTICE=101;
    private static volatile boolean running=false;
    private WindowManager wm; private Context overlayContext;
    private SharedPreferences prefs;
    private WindowManager.LayoutParams layout,panelLayout;
    private FrameLayout root,petHolder; private PetView pet; private View panel;
    private int panelW,panelH,baseW,baseH,spriteW,spriteH,anchorX,anchorY,actualW,actualH;
    private boolean registered,added,dragged,longPressed,touching,panelAdded,visible,sensorsOn,menu,tiltEnabled;
    private boolean edgeNapPending=false,edgeSleeping=false; private long sessionBegan=0;private int sessionTouches=0;
    private boolean restingHidden=false,overfed=false,sleeping=false,tiltRecovery=false,escapeDrag=false,escapeTouch=false,tsundereReturn=false;
    private int lastEdgeAnim=0,layoutFailures=0,edgeFacing=0;
    private boolean layoutDirty=false;
    private float prevGravityX=Float.NaN,prevGravityY=Float.NaN;private long lastShake=0;
    private long restDeadline=0; private int offeredTier=-1;
    private final TierBehavior tierBehavior=new TierBehavior();private long behaviorInteraction=-1;
    private final ChatContext chatContext=new ChatContext();
    private final AutoChatPolicy autoChat=new AutoChatPolicy();
    private final PetTapGate tapGate=new PetTapGate();
    private final java.util.concurrent.ExecutorService chatExecutor=java.util.concurrent.Executors.newSingleThreadExecutor();
    private org.json.JSONArray chatHistory=new org.json.JSONArray();
    private ChatConfigStore chatStore;private ChatMemoryStore memoryStore;private ChatMemory chatMemory=new ChatMemory();private long memoryEpoch=-1,journalEpoch=-1;private boolean memorySaveFailed=false;private boolean chatBusy=false,chatDestroyed=false; private Object watchOwner;
    private String chatSessionKey="",pendingChatUser="";private long lastAutoCheck=0,lastForegroundCheck=0;
    private String observedApp="";private boolean phoneCapture=false;private int captureSerial=0;
    private PhoneAction pendingPhone=null;private String pendingPhoneQuestion="";private long pendingPhoneDeadline=0;
    private int pendingClickZone=TouchZones.HEAD;
    private final Runnable confirmTap=()->{if(tapGate.take()&&visible&&added){tappedZone=pendingClickZone;onTap();}};
    private View dragGhost;private WindowManager.LayoutParams dragGhostLayout;private TextView shopBalance;private TownAssets townAssets;private java.util.Map<String,TextView> shopLabels;private long idleRetreatAt=0; private View game; private WindowManager.LayoutParams gameLayout;

    private final TiltModel tiltModel=new TiltModel();
    private final DragonPhysics physics=new DragonPhysics();
    private final WorkshopEconomy workshop=new WorkshopEconomy();private final BankModel bank=new BankModel();private final CasinoModel casino=new CasinoModel();private final LotteryModel lottery=new LotteryModel();
    private final int[] craftMaterials={-1,-1,-1};private int craftTool=-1,craftQty=1;private TextView workshopProgress,marketTicker;private Runnable marketRefresh;private long marketHour=-1,lastWorkshopUi=0,lastMarketUi=0,nextWorkshopRemark=0;
    private final CareModel care=new CareModel();private final Cosmetics cosmetics=new Cosmetics(); private UsageReward rewards;
    private float gyro,downX,downY,lastTouchX,lastTouchY,startX,startY;
    private Rect bounds; private int lastState=-1;
    private long lastFrame, nextWander, lastUse,lastInteraction,nextIdle,lastSleepTick,sleepStart;
    private int sleepGained=0;private final int[] routineDelta=new int[8];
    private int tappedZone=TouchZones.HEAD;
    private final IdleRoutine idleRoutine=new IdleRoutine();private long lastRoutineFinished=0,autoNapWakeAt=0;
    private int careTask=-1,variant=-1,lastStudyVariant=-1,lastTrainVariant=-1; private long taskStarted=0,lastTaskTick=0,nextVariant=0;
    private final Random rng=new Random();
    private final DragonLines lines=new DragonLines(rng);
    private final IdleDragonTips idleTips=new IdleDragonTips();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable recover=()->{if(!visible||root==null||physics.state!=DragonPhysics.REST)return;recallNow();};
    private void scheduleRecover(long delay){
        handler.removeCallbacks(recover);restDeadline=SystemClock.elapsedRealtime()+delay;
        handler.postDelayed(recover,delay);
    }
    private void recallNow(){
        clearDesktopSurface(false);dragShake.clear();dragShaken=false;
        if(root==null||!added||!visible||game!=null)return;
        if(overfed&&care.isOverfeedSulking(System.currentTimeMillis()))return;
        handler.removeCallbacks(recover);restDeadline=0;
        if(physics.resting()){physics.recall(maxX(),maxY());tiltRecovery=true;restingHidden=false;tsundereReturn=true;updateLayout();root.setVisibility(View.VISIBLE);pet.start();}
        else if(game==null){edgeNapPending=false;wakeSleep(false);cancelCareTask();physics.start(maxX()*.7f,maxY());restingHidden=false;updateLayout();root.setVisibility(View.VISIBLE);pet.start();}
        handler.removeCallbacks(frame);lastFrame=0;handler.post(frame);
    }
    private final Runnable closeSpeech=()->{if(!menu)clearPanel();};
    private final Runnable hold=()->{if(!touching||dragged||physics.resting())return;cancelPendingTap();longPressed=true;touching=false;this.batCandidate=false;this.dragShake.clear();openTownMenu();};
    private final Runnable frame=new Runnable(){public void run(){
        if(!visible||!added)return;long now=SystemClock.uptimeMillis();
        if(game!=null){lastFrame=now;tierBehavior.tick(care.tier,now,false);if(now-lastUse>=10000){lastUse=now;care.digest(System.currentTimeMillis());saveCare();}handler.postDelayed(this,80);return;}
        long frameElapsed=lastFrame==0?0:now-lastFrame;
        float dt=lastFrame==0?.016f:Math.min(.20f,Math.max(0,frameElapsed)/1000f);lastFrame=now;
        long wall=System.currentTimeMillis();
        desktopPhysics(now,dt);
        physics.setTier(care.tier);pet.setTier(care.tier);
        if(behaviorInteraction!=lastInteraction){behaviorInteraction=lastInteraction;idleRoutine.userActivity();tierBehavior.reset(now);autoChat.observeInteraction(now);idleRetreatAt=0;}
        boolean wasRound=care.plumpUntil>0;
        if(overfed&&!care.isOverfeedSulking(wall)){
            overfed=false;care.clearExpiredOverfeed(wall);
            if(physics.state==DragonPhysics.SULK)physics.recall(maxX(),maxY());
            saveCare();
        }
        care.clearExpiredOverfeed(wall);
        // Count only the awake visible desk-pet simulation; no catch-up when
        // the device was asleep, the service stopped, or a frame stalled.
        boolean hungerActive=!workshop.busy()&&!sleeping&&!menu&&!phoneCapture&&!ChatSettingsActivity.isOpen()&&!physics.resting()&&!overfed&&!care.isPlump(wall);
        if(care.hungerTick(frameElapsed,hungerActive)){
            recordChatEvent("care","持续低饱腹","好感、心情、体能和健康轻微下降",false);saveCare();
        }
        pet.setHunger(care.hungerVisual());
        float sensitivity=FixedSpriteGeometry.sensitivity(prefs.getInt(MainActivity.TILT_SENSITIVITY,100));
        float gx=tiltModel.gx*sensitivity,gy=tiltModel.gy*sensitivity,spin=gyro*sensitivity;
        boolean motionTilt=tiltEnabled&&sensorsOn;
        boolean stable=physics.stableForGravity(maxX(),maxY(),gx,gy,motionTilt);
        updateWorkshop(now,frameElapsed,stable);
        maybeDesktopPush(now,stable);
        if(marketTicker!=null){if(wall/3600000L!=marketHour&&marketRefresh!=null){Runnable refresh=marketRefresh;refresh.run();}else if(now-lastMarketUi>1000){lastMarketUi=now;marketTicker.setText(marketClock(wall));}}
        boolean sceneActive=pet.sceneActive();
        boolean hungerMaySpeak=hungerActive&&stable&&physics.state==DragonPhysics.IDLE&&!touching&&!dragged
                &&!sceneActive&&careTask<0&&!edgeNapPending&&panel==null&&!chatBusy&&now-lastInteraction>=6000&&pet.hungerReady();
        int hungerNotice=care.hungerNotice(hungerMaySpeak,rng);
        if(hungerNotice!=CareModel.HUNGER_NONE){
            boolean pout=hungerNotice==CareModel.HUNGER_POUT;
            pet.hungerScene(pout);sceneActive=pet.sceneActive();
            recordChatEvent("care","肚肚咕咕叫",pout?"有点小脾气":"摸摸肚肚",true);
            say(lines.hunger(pout));saveCare();
        }
        int invitation=tierBehavior.tick(care.tier,now,!watching()&&!workshop.busy()&&!menu&&!touching&&!sleeping&&!sceneActive&&!edgeNapPending&&careTask<0&&!physics.resting()&&physics.state==DragonPhysics.IDLE&&stable);
        if(invitation==TierBehavior.WAVE){boolean tipReady=idleTipReady(stable,now,wall);pet.tierScene(0,2200);say(idleTips.pick(lines.pick("idle_wave","小龙来打个招呼～","有空一起摸摸小爪子吗？","今天要不要玩一局？"),care.tier,false,tipReady));}
        else if(invitation==TierBehavior.PAT){boolean tipReady=idleTipReady(stable,now,wall);pet.tierScene(care.tier>=3?3:2,2400);say(idleTips.pick(care.tier>=3?lines.pick("idle_pat3","小龙伸出爪爪，来击个掌！","小龙摆好姿势啦，轻轻拍拍就行。","想玩的时候来摸摸头吧～"):lines.pick("idle_pat2","小龙趴着等一个摸头。","小龙翻个身，伸伸小翅膀～","要不要给小龙拍拍头？"),care.tier,false,tipReady));}
        else if(invitation==TierBehavior.REST){pet.tierScene(4,1800);idleRetreatAt=now+1900;}
        if(!workshop.busy()&&idleRetreatAt>0&&now>=idleRetreatAt&&!menu&&!touching&&stable&&!physics.resting()&&careTask<0){idleRetreatAt=0;edgeNapPending=true;physics.hide(physics.x<maxX()/2?-1:1);pet.cancelAction();}
        sceneActive=pet.sceneActive();
        if(sleeping&&autoNapWakeAt>0&&now>=autoNapWakeAt&&care.energy>=65&&!touching&&!phoneCapture&&!ChatSettingsActivity.isOpen()){
            boolean atEdge=edgeSleeping;wakeSleep(false);
            if(atEdge&&physics.state==DragonPhysics.PEEK){physics.peekTalked=true;physics.tapPeek(maxX(),maxY());}
        }
        int autonomousKind=idleRoutine.tick(frameElapsed, !watching()&&!workshop.busy()&&!sceneActive&&!sleeping&&!touching&&!dragged&&!menu
                &&!edgeNapPending&&!overfed&&!care.isPlump(wall)&&!phoneCapture&&!ChatSettingsActivity.isOpen()&&!chatBusy
                &&panel==null&&careTask<0&&physics.state==DragonPhysics.IDLE&&stable&&!physics.settling&&now-lastInteraction>=6000,
                care,wall,rng);
        if(autonomousKind>=0)queueCareTask(autonomousKind);
        if(!workshop.busy()&&!sceneActive&&!sleeping&&!touching&&!menu&&careTask<0&&!physics.resting()){
            long idle=watching()?0:now-Math.max(lastInteraction,lastRoutineFinished);
            if(physics.state==DragonPhysics.PEEK&&(edgeNapPending||idle>=35000)){beginEdgeSleep(false);edgeNapPending=false;}
            else if(physics.state==DragonPhysics.IDLE&&stable){
                if(care.tier<2&&idle>=(care.energy<25?22000:55000)){
                    if(surfaceId!=0||!iconPlatform.isEmpty())beginSleep(false);else if(sessionTouches>=3||now-sessionBegan>90000){edgeNapPending=true;physics.hide(physics.x<maxX()/2?-1:1);}
                    else beginSleep(false);
                }else if(now>=nextIdle){int r=rng.nextInt(10);if(r<3)pet.idleGesture(r==0?1:0);nextIdle=now+12000+rng.nextInt(11000);}
            }
        }
        if(!workshop.busy()&&!sceneActive&&!sleeping&&!edgeNapPending&&careTask<0&&!touching&&!menu&&care.energy>=20&&physics.state==DragonPhysics.IDLE&&stable&&now>nextWander&&Math.abs(gx)<1.4f){
            physics.stroll(physics.x>maxX()/2?-1:1,48);nextWander=now+20000+rng.nextInt(20000);
        }
        boolean stillTask=careTask>=0&&taskStarted>0&&careTask!=CareModel.WALK&&!(careTask==CareModel.TRAIN&&variant==0);
        // Suppress only rolling after recovering, never suppress gravity.
        if(tiltRecovery&&!physics.resting()&&Math.abs(gx)<1.8f&&gy>-1.8f)tiltRecovery=false;
        if(tiltRecovery)physics.rollImmunity=Math.max(physics.rollImmunity,.25f);
        boolean held=MenuMotionPolicy.held(touching,escapeDrag,menu);
        boolean quiet=(stillTask||sleeping||sceneActive)&&!edgeSleeping&&!physics.resting()&&!physics.peekingTransition()&&physics.state!=DragonPhysics.PEEK;
        float remain=dt;while(remain>.0001f){float slice=Math.min(.025f,remain);remain-=slice;
            float oldX=physics.x,oldY=physics.y;
            boolean wasSleeping=sleeping;
            if(quiet&&!held){physics.settleOnly(slice,maxX(),maxY(),gx,gy,motionTilt);}
            else physics.step(slice,maxX(),maxY(),gx,gy,spin,motionTilt,held||edgeSleeping);
            desktopAfterStep(now,oldX,oldY,held||edgeSleeping);
            // Support may vanish during a substep. Drop the stationary nap path
            // immediately for the remainder of this very frame.
            if(wasSleeping&&!sleeping)quiet=false;
        }
        stable=physics.stableForGravity(maxX(),maxY(),gx,gy,motionTilt);
        if(sleeping){if(lastSleepTick>0&&(edgeSleeping||stable&&!physics.settling)){long elapsed=now-lastSleepTick;if(elapsed>0&&elapsed<1000)sleepGained=Math.min(100,sleepGained+care.sleepTick(elapsed));}lastSleepTick=now;}
        boolean activeGait=taskStarted>0&&(careTask==CareModel.WALK||(careTask==CareModel.TRAIN&&variant==0))
                &&!physics.settling&&(physics.state==DragonPhysics.WALK||physics.state==DragonPhysics.RUN||physics.state==DragonPhysics.IDLE);
        if(careTask>=0&&(!stable||physics.settling)&&!activeGait){lastTaskTick=now;}
        else         updateCareTask(now,wall);
        if(physics.state==DragonPhysics.FALL&&lastState!=DragonPhysics.FALL)recordChatEvent("motion","下落","失去支撑，正在下落",false);
        if(physics.state==DragonPhysics.LAND&&lastState!=DragonPhysics.LAND)recordChatEvent("motion","落地","已落回支撑面",false);
        if(physics.state==DragonPhysics.DIZZY&&lastState!=DragonPhysics.DIZZY){
            recordChatEvent("motion","晕乎乎","剧烈摇动后需要休息",false);wakeSleep(false);cancelCareTask();clearPanel();tsundereReturn=true;care.moodUntil=Math.max(care.moodUntil,wall+8000);
            if(!overfed&&physics.attempts==0)care.mood=CareModel.clamp(care.mood-4);
            saveCare();say(care.tier==0?lines.dizzy(overfed):care.tier==1?lines.pick("go_dizzy","哎呀，龙龙转晕啦！慢点嘛。","呼哧，小爪子没站稳！"):care.tier==2?lines.pick("plus_dizzy","又来啦？真拿这阵风没办法。","小龙先缓口气～"):lines.pick("pro_dizzy","唔，今天的地板又调皮了，先歇歇。","好啦好啦，小龙要去喘口气。"));
        }
        if(physics.state==DragonPhysics.SULK&&lastState!=DragonPhysics.SULK){
            escapeDrag=escapeTouch=touching=dragged=false;handler.removeCallbacks(hold);cancelCareTask();clearPanel();
            if(overfed){saveCare();}
            else {care.failedEscape();care.moodUntil=Math.max(care.moodUntil,wall+(long)(physics.sulkTime*1000));
                saveCare();say(care.tier==0?lines.pick("failed_escape","哼！不跑了，不理你一会儿。","又被拦住啦！本小姐先气鼓鼓。","哼哼，小龙要自己待会儿。"):care.tier==1?"哎呀，跑不掉啦！小龙歇一歇。":care.tier==2?"真拿你没办法，小龙缓口气。":"嘿咻，小龙先坐一会儿，等站稳再玩。");}
        }
        if(lastState==DragonPhysics.SULK&&physics.state!=DragonPhysics.SULK){overfed=false;care.overfeedSulkUntil=0;care.moodUntil=Math.min(care.moodUntil,wall);lastInteraction=now;nextIdle=now+12000;nextWander=now+14000;tiltRecovery=true;}
        if(physics.state==DragonPhysics.REST_APPROACH&&lastState!=DragonPhysics.REST_APPROACH){recordChatEvent("motion","跑去边缘","暂时躲起来",false);clearPanel();say(care.tier==0?lines.pick("escape_run","哼，别拦我！","我要去边上歇会儿！","小龙溜走啦！"):care.tier==1?"唔，去边上躲一小会儿！":care.tier==2?"小龙先到安稳的地方休息～":"小龙去边上理理翅膀，等会儿回来。");}
        boolean hide=physics.state==DragonPhysics.REST;
        if(hide!=restingHidden){
            restingHidden=hide;
            if(hide){clearPanel();scheduleRecover(Math.max(1000,(long)(physics.restTime*1000)));root.setVisibility(View.VISIBLE);pet.stop();}
            else{handler.removeCallbacks(recover);restDeadline=0;updateLayout();root.setVisibility(View.VISIBLE);pet.start();tiltRecovery=true;}
        }
        if(lastState==DragonPhysics.REST_ENTER&&physics.state==DragonPhysics.REST)clearPanel();
        if(lastState==DragonPhysics.REST_EXIT&&physics.state==DragonPhysics.REST_HOP){recordChatEvent("motion","探头回来","缓过来啦",false);say(lines.pick("tsundere_return","哼，才不是想出来找你。","总算不晕了……哼。","探个头看看，别再摇啦！"));overfed=false;care.moodUntil=Math.min(care.moodUntil,wall);}
        if(lastState==DragonPhysics.REST_HOP&&physics.state!=DragonPhysics.REST_HOP){lastInteraction=now;nextIdle=now+12000;nextWander=now+14000;}
        if(physics.edgeAnim!=lastEdgeAnim&&physics.edgeAnim!=DragonPhysics.EDGE_NONE&&!physics.resting()&&!touching&&!menu){
            if(physics.edgeAnim==DragonPhysics.EDGE_CORNER){say(lines.pick("corner","被卡在角角里啦！","这边没有路了嘛！","哼，墙挡住我了。"));}
            else if(physics.edgeAnim==DragonPhysics.EDGE_CHANGE&&rng.nextInt(3)==0){say(lines.pick("wall","欸？地板换方向了！","怎么跑到这里来啦！","世界翻过来啦！"));}
        }
        if(wasRound&&!care.isPlump(wall)){recordChatEvent("care","消化完成","圆肚肚恢复",false);saveCare();if(!physics.resting()&&!touching&&!menu)say(lines.pick("round_recover","呼，肚子舒服多啦。","终于能轻松活动啦！","舒服了，伸个懒腰～"));}
        lastEdgeAnim=physics.edgeAnim;lastState=physics.state;
        updateLayout(); // REST remains a one-pixel non-touchable overlay, never Invisible.
        if(!hide){
            int renderState=dragged&&dragShaken&&physics.state==DragonPhysics.DIZZY?DragonPhysics.DIZZY:
                    escapeDrag?DragonPhysics.LIFT:(physics.settling&&!edgeSleeping&&!physics.slidingEdge()?DragonPhysics.FALL:physics.state);
            pet.setLeisure((careTask==CareModel.WALK||careTask<0&&physics.autoTime>0)&&(!motionTilt||Math.abs(gx)<1.8f));
            pet.motion(renderState,physics.vx,physics.angle,physics.side,physics.peekTalked,care.isPlump(wall),overfed,baseW,baseH,physics.reveal,care.expression(),care.fitness,careTask);
            edgeFacing=EdgeOrientation.target(edgeFacing,gx,gy,motionTilt);
            // Fixed desktop gravity: the sprite's feet remain attached to the box
            // bottom even in midair, so contact cannot visibly snap by the padding.
            pet.setSupport(DragonPhysics.SUPPORT_BOTTOM,0,physics.vy,physics.edgeAnim,physics.edgeAnimTime,tsundereReturn);
        }
        if(now-lastUse>=10000){lastUse=now;care.digest(wall);java.util.Calendar date=java.util.Calendar.getInstance();
            care.award(rewards.poll(true),date.get(java.util.Calendar.YEAR)*1000+date.get(java.util.Calendar.DAY_OF_YEAR));saveCare();}
        if(!workshop.busy()&&!menu&&!touching&&!sleeping&&!physics.resting()&&careTask<0&&care.canUpgrade()&&offeredTier!=care.tier&&stable&&now-lastInteraction>4500){
            offeredTier=care.tier;showEvolutionConfirm();
        }
        if(now-lastAutoCheck>=1000){lastAutoCheck=now;maybeAutoChat(now,wall);}
        handler.postDelayed(this,hide?65:16);
    }};

    static boolean isRunning(){return running;}
    private float density(){return getResources().getDisplayMetrics().density;}
    private int dp(float v){return Math.round(v*density());}
    private float maxX(){return Math.max(0,(bounds.width()-baseW)/density());}
    private long lastExternalId=0;private String lastExternalProcess="";
    private long surfaceId=0;private String surfaceProcess="",iconPlatform="";
    private float surfaceFloor=-1;private int surfaceX,surfaceY;
    private long lastIcon=0,surfaceMissingSince=-1;
    private WindowsDesktop.Snapshot desktopSnapshot;
    private final DragShakeDetector dragShake=new DragShakeDetector();
    private boolean dragShaken=false,batCandidate=false;
    private long nextPushProbe=0,nextPush=0,lastBatQuip=0;
    private void maybeDesktopPush(long now,boolean stable){
        if(now<nextPush||now<nextPushProbe||now-lastInteraction<3500||!stable||sleeping||menu||touching||dragged
                ||careTask>=0||workshop.busy()||phoneCapture||chatBusy||watching()||panel!=null||edgeNapPending||
                ChatSettingsActivity.isOpen()||physics.state!=DragonPhysics.IDLE||!pet.desktopPushReady())return;
        nextPushProbe=now+750;
        double bottom=bottomFor(physics.y)-baseH*.12;
        DesktopPlay.Push target=DesktopPlay.nearby(desktopSnapshot,centerFor(physics.x),bottom-spriteH*.65,bottom,spriteW*.34,
                prefs.getBoolean("desktop_surfaces",true),prefs.getBoolean("desktop_icons",true));
        if(target==null)return;
        nextPush=now+17000+rng.nextInt(18000);lastIcon=now;
        physics.autoTime=0;physics.vx=physics.vy=0;pet.desktopPush(target.direction());
        say(target.icon()?lines.pick("push_icon","咦，这个小图标这么重？","嘿咻……怎么推不动嘛！","小图标，你挪一下呀！"):
                lines.pick("push_window","嘿咻！窗口怎么纹丝不动！","好重呀，小龙使出全力啦！","这扇窗怎么比龙龙还倔！"));
        recordChatEvent("motion",target.icon()?"尝试推桌面图标":"尝试推窗口","没推动，只做了个玩耍动作",false);
    }
    private boolean batDesktopPet(float localX){
        if(!batCandidate||menu||sleeping||physics.resting()||!physics.canDesktopBat())return false;
        float horizontal=(baseW*.5f-localX)/Math.max(1,spriteW*.32f);
        if(!physics.desktopBat(horizontal,maxX(),screenMaxY()))return false;
        clearDesktopSurface(false);cancelPendingTap();pet.cancelAction();cancelCareTask();clearPanel();
        lastInteraction=SystemClock.uptimeMillis();nextIdle=lastInteraction+6000;
        recordChatEvent("motion","被拍成小龙球","在桌面弹跳起来了",true);
        if(lastInteraction-lastBatQuip>=1300||lastBatQuip==0){
            lastBatQuip=lastInteraction;say(lines.pick("desktop_bat","喂喂，本小姐不是乒乓球！","呜哇，飞得好高！","爸爸！龙龙变成球啦！","哼，小龙也要学会反弹！"));
        }
        return true;
    }
    private float screenMaxY(){return Math.max(0,(bounds.height()-baseH)/density());}
    private float maxY(){return surfaceFloor>=0?Math.min(screenMaxY(),surfaceFloor):screenMaxY();}
    private boolean hasDesktopSurface(){return surfaceFloor>=0;}
    private float floorFor(WindowsDesktop.Rect r){return (r.y()-bounds.top-baseH)/density();}
    private double centerFor(float x){return bounds.left+x*density()+baseW*.5;}
    private double bottomFor(float y){return bounds.top+y*density()+baseH;}
    private double footRadius(){return Math.max(8,Math.min(32,spriteW*.22));}
    private double iconFootRadius(){return Math.max(7,Math.min(13,spriteW*.12));}
    private boolean desktopSurfaceState(){
        int s=physics.state;
        return !dragged&&!physics.peekingTransition()&&s!=DragonPhysics.LIFT&&s!=DragonPhysics.PEEK
                &&s!=DragonPhysics.REST&&s!=DragonPhysics.REST_APPROACH
                &&s!=DragonPhysics.REST_ENTER&&s!=DragonPhysics.REST_EXIT;
    }
    private void clearDesktopSurface(boolean fall){
        boolean had=hasDesktopSurface();
        surfaceId=0;surfaceProcess="";iconPlatform="";surfaceFloor=-1;surfaceMissingSince=-1;
        if(had&&fall){
            // A nap is a real stationary activity, not merely a sleep sprite.
            // An unsupported sleeper must wake before entering normal FALL, so
            // neither sleep accrual nor settleOnly can swallow the LAND transition.
            if(sleeping&&!edgeSleeping){
                // A ledge exactly at the screen floor has not actually left the
                // character unsupported. Continue the nap on the real floor.
                if(physics.y>=screenMaxY()-.35f&&Math.abs(physics.vy)<4f)return;
                wakeSleep(false);
            }
            physics.loseDesktopSurface();
        }
    }
    private WindowsDesktop.DesktopIcon trackedDesktopIcon(){
        if(iconPlatform.isEmpty()||desktopSnapshot==null)return null;
        WindowsDesktop.DesktopIcon best=null;double dist=Double.POSITIVE_INFINITY;int matches=0;
        for(var icon:desktopSnapshot.icons())if(icon.name().equals(iconPlatform)){
            matches++;double d=Math.hypot(icon.bounds().x()-surfaceX,icon.bounds().y()-surfaceY);
            if(d<dist){dist=d;best=icon;}
        }
        // A unique moved icon can be followed; ambiguous labels cannot jump to a different icon.
        return matches==1||dist<120?best:null;
    }
    private boolean exposedAt(float x,boolean retain){
        if(desktopSnapshot==null||!desktopSnapshot.available())return false;
        double center=centerFor(x);
        if(surfaceId!=0)return desktopSnapshot.windowLedgeExposed(surfaceId,center,footRadius(),retain);
        var icon=trackedDesktopIcon();
        return icon!=null&&desktopSnapshot.iconLedgeExposed(icon,center,iconFootRadius(),retain);
    }
    private void missingDesktopSurface(long now){
        // Native sampling is asynchronous; don't oscillate on one transient
        // snapshot (title bar redraw, moving window, shell refresh).
        if(surfaceMissingSince<0)surfaceMissingSince=now;
        if(now-surfaceMissingSince>=175)clearDesktopSurface(true);
    }
    private void desktopPhysics(long now,float dt){
        boolean allowIcons=prefs.getBoolean("desktop_icons",true),allowWindows=prefs.getBoolean("desktop_surfaces",true);
        DesktopMain.desktop.setIconsEnabled(allowIcons);
        DesktopMain.desktop.refresh(hasDesktopSurface()||dragged||physics.state==DragonPhysics.FALL||physics.desktopBall()||physics.settling);
        desktopSnapshot=DesktopMain.desktop.snapshot();
        var snap=desktopSnapshot;
        if(snap.foregroundId()!=0&&!snap.foregroundProcess().isEmpty()){lastExternalId=snap.foregroundId();lastExternalProcess=snap.foregroundProcess();}
        if(!desktopSurfaceState()){
            clearDesktopSurface(false);return;
        }
        if(!snap.available()){clearDesktopSurface(true);return;}
        if(hasDesktopSurface()){
            if((surfaceId!=0&&!allowWindows)||(!iconPlatform.isEmpty()&&!allowIcons)){
                clearDesktopSurface(true);return;
            }
            WindowsDesktop.Rect rect=null;
            if(surfaceId!=0){
                var current=snap.windowById(surfaceId);
                if(current.isPresent()&&surfaceProcess.equals(current.get().process()))rect=current.get().bounds();
            }else{
                var icon=trackedDesktopIcon();
                if(icon!=null)rect=icon.bounds();
            }
            if(rect==null){missingDesktopSurface(now);return;}
            float floor=floorFor(rect);
            if(floor<0||floor>screenMaxY()){
                clearDesktopSurface(true);return;
            }
            float nx=DragonPhysics.clamp(physics.x+(rect.x()-surfaceX)/density(),0,maxX());
            // Support identity persists when tapped, moved, or when two windows
            // have almost the same top. Follow each measured move only once.
            if(!exposedAt(nx,true)){missingDesktopSurface(now);return;}
            surfaceMissingSince=-1;
            physics.x=nx;physics.y=floor;physics.vy=0;
            surfaceX=rect.x();surfaceY=rect.y();surfaceFloor=floor;return;
        }

    }
    /** Resolve the actual integrated movement for every substep, never a speculative
     * maximum floor. A falling sprite can cross multiple ledges in one slow frame. */
    private void desktopAfterStep(long now,float oldX,float oldY,boolean held){
        if(!desktopSurfaceState()){clearDesktopSurface(false);return;}
        if(held||desktopSnapshot==null||!desktopSnapshot.available())return;
        if(hasDesktopSurface()){
            if(surfaceMissingSince>=0)return;
            if(!exposedAt(physics.x,true)){
                if(physics.autoTime>0&&exposedAt(oldX,true)){
                    physics.turnAtDesktopLedge(oldX);
                }else clearDesktopSurface(true);
            }
            return;
        }
        if(physics.y<=oldY+1e-5f)return;
        var hit=desktopSnapshot.sweptLedge(centerFor(oldX),centerFor(physics.x),footRadius(),iconFootRadius(),
                bottomFor(oldY),bottomFor(physics.y),bounds.top+baseH,bounds.bottom,
                prefs.getBoolean("desktop_surfaces",true),prefs.getBoolean("desktop_icons",true));
        if(hit.isEmpty())return;
        var ledge=hit.get();var b=ledge.bounds();float f=floorFor(b);
        if(f<0||f>screenMaxY())return;
        physics.x=DragonPhysics.clamp((float)((ledge.center()-bounds.left-baseW*.5)/density()),0,maxX());
        if(physics.desktopBallBounce(f))return;
        surfaceFloor=f;surfaceX=b.x();surfaceY=b.y();surfaceMissingSince=-1;
        if(ledge.window()!=null){
            surfaceId=ledge.window().id();surfaceProcess=ledge.window().process();iconPlatform="";
        }else{
            surfaceId=0;surfaceProcess="";iconPlatform=ledge.icon().name();
            if(now-lastIcon>5000){lastIcon=now;pet.wave();say(lines.pick("desktop_ico","哇，踩到一颗小图标！","这里可以当小龙的落脚点呀！","嘿嘿，小小的台阶～"));}
        }
        physics.landOnDesktopSurface(f);
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){super.onCreate();prefs=getSharedPreferences(MainActivity.PREFS,MODE_PRIVATE);overlayContext=this;wm=getSystemService(WindowManager.class);tiltEnabled=false;rewards=new UsageReward(this);chatStore=new ChatConfigStore(this);memoryStore=new ChatMemoryStore(this);loadCare();art();mapDistrict=TownMapGeometry.valid(prefs.getInt("map_district",TownMapGeometry.HOME));chatContext.restoreEvents(prefs.getString("chat_pet_events",""));journalEpoch=memoryStore.epoch();autoChat.restore(prefs.getInt("auto_chat_day",0),prefs.getInt("auto_chat_count",0),prefs.getLong("auto_chat_last",0));autoChat.restoreWindow(prefs.getString("auto_chat_window",""));configureAutoChat();}
    @Override public int onStartCommand(Intent intent,int flags,int startId){String action=intent==null?null:intent.getAction();if(ACTION_STOP.equals(action)){stopSelf();return START_NOT_STICKY;}if(root==null){makeOverlay();running=true;setVisible(true);warmMenu();GameArt.preload(overlayContext);}else if(ACTION_RECALL.equals(action)){if(!visible)setVisible(true);recallNow();}else if(ACTION_RESIZE.equals(action)){clearDesktopSurface(false);refreshBounds();physics.x=DragonPhysics.clamp(physics.x,0,maxX());physics.y=screenMaxY();updateLayout();}return START_STICKY;}
    private GradientDrawable bg(int color,int corner){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(corner));return d;
    }

    private void refreshBounds(){
        bounds=availableBounds();FixedSpriteGeometry g=FixedSpriteGeometry.compute(dp(AnimationController.clamp(prefs.getInt(MainActivity.SIZE,118),80,160)),bounds.width(),bounds.height());
        spriteW=g.spriteW;spriteH=g.spriteH;baseW=baseH=g.window;if(pet!=null)pet.setNominalSize(spriteW,spriteH);
    }
    private void restoreOverfeedSulk(){
        long now=System.currentTimeMillis();care.clearExpiredOverfeed(now);
        overfed=care.isOverfeedSulking(now);
        if(overfed)physics.sulkOnly(Math.max(.05f,(care.overfeedSulkUntil-now)/1000f));
    }
    private void makeOverlay(){
        root=new FrameLayout(overlayContext);root.setClipChildren(true);
        petHolder=new FrameLayout(overlayContext);root.addView(petHolder,new FrameLayout.LayoutParams(-1,-1));pet=new PetView(overlayContext);pet.setClickable(true);petHolder.addView(pet,new FrameLayout.LayoutParams(-1,-1));
        refreshBounds();physics.start(maxX()*.7f,maxY());restoreOverfeedSulk();sessionBegan=SystemClock.uptimeMillis();sessionTouches=0;
        layout=new WindowManager.LayoutParams(baseW,baseH,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        layout.gravity=Gravity.TOP|Gravity.LEFT;
        pet.setPressFeedbackEnabled(false);pet.setOnClickListener(v->handlePetTap());pet.addMouseListener(new java.awt.event.MouseAdapter(){public void mousePressed(java.awt.event.MouseEvent e){if(javax.swing.SwingUtilities.isRightMouseButton(e)){cancelPendingTap();openTownMenu();}}});
        pet.setOnTouchListener((v,e)->{
            if(physics.state==DragonPhysics.REST||physics.state==DragonPhysics.REST_EXIT||physics.state==DragonPhysics.REST_HOP||physics.peekingTransition())return true;
            switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                batCandidate=!menu&&!sleeping&&physics.canDesktopBat();
                escapeTouch=physics.canDragSpecial();escapeDrag=false;edgeNapPending=false;sessionTouches++;
                lastInteraction=SystemClock.uptimeMillis();tappedZone=pet.hitZone(e.getX(),e.getY());
                touching=true;downX=lastTouchX=e.getRawX();downY=lastTouchY=e.getRawY();startX=physics.state==DragonPhysics.PEEK?(physics.side<0?0:maxX()):physics.x;startY=physics.y;dragged=false;longPressed=false;dragShaken=false;
                dragShake.begin(downX/density(),downY/density(),e.getEventTime());
                if(!escapeTouch)handler.postDelayed(hold,650);return true;
            case MotionEvent.ACTION_MOVE:
                float dx=e.getRawX()-downX,dy=e.getRawY()-downY;if(longPressed||!touching)return true;
                if(!dragged&&Math.hypot(dx,dy)>ViewConfiguration.get(this).getScaledTouchSlop()){
                    startX=physics.x-(lastTouchX-downX)/density();startY=physics.y-(lastTouchY-downY)/density();
                    clearDesktopSurface(false);pet.cancelDesktopPush();cancelPendingTap();wakeSleep(false);cancelCareTask();dragged=true;escapeDrag=escapeTouch&&physics.canDragSpecial();handler.removeCallbacks(hold);clearPanel();
                }
                if(dragged){
                    float nx=startX+dx/density(),ny=startY+dy/density();
                    if(escapeDrag)physics.moveDuringEscape(nx,ny,maxX(),maxY());
                    else if(!physics.resting())physics.lift(nx,ny,maxX(),maxY());
                    float shake=dragShake.sample(e.getRawX()/density(),e.getRawY()/density(),e.getEventTime());
                    if(shake>0&&physics.dragShake(shake)){
                        dragShaken=physics.state==DragonPhysics.DIZZY;escapeDrag=physics.canDragSpecial();
                    }
                    if(!dragShaken)pet.lift(e.getRawX()-lastTouchX,e.getRawY()-lastTouchY);
                    updateLayout();
                }
                lastTouchX=e.getRawX();lastTouchY=e.getRawY();return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(hold);boolean hadTouch=touching;touching=false;nextWander=SystemClock.uptimeMillis()+15000;
                boolean interrupted=escapeDrag;
                escapeDrag=escapeTouch=false;
                if(dragged){
                    if(e.getActionMasked()==MotionEvent.ACTION_UP)recordChatEvent("motion","拖起并放下小龙",dragShaken?"来回剧烈摇晃，晕乎乎":interrupted?"打断了躲藏":"落回桌面",true);
                    if(interrupted)physics.interruptEscape(physics.x,physics.y,maxX(),maxY());
                    else if(!physics.resting()){physics.release(maxX(),screenMaxY(),14);if(physics.peekingTransition())say("嘘……藏这里啦。");}
                }else if(hadTouch&&e.getActionMasked()==MotionEvent.ACTION_UP&&!longPressed&&!physics.resting()&&!batDesktopPet(e.getX()))v.performClick();
                batCandidate=false;
                if(e.getActionMasked()==MotionEvent.ACTION_CANCEL)cancelPendingTap();
                dragged=false;dragShaken=false;dragShake.clear();return true;
            default:return true;
            }
        });
        updateLayout();wm.addView(root,layout);added=true;
    }
    private Rect availableBounds(){java.awt.Rectangle b=WindowManager.workArea();return new Rect(b.x,b.y,b.x+b.width,b.y+b.height);}

    private void updateLayout(){
        if(root==null||layout==null||bounds==null)return;
        physics.x=DragonPhysics.clamp(physics.x,0,maxX());physics.y=DragonPhysics.clamp(physics.y,0,maxY());
        boolean hide=physics.state==DragonPhysics.REST;
        boolean peek=physics.state==DragonPhysics.PEEK&&!escapeDrag;boolean sliding=physics.slidingEdge()&&!escapeDrag;
        actualW=hide?1:sliding?Math.max(1,Math.round(baseW*physics.reveal)):peek?Math.min(baseW,Math.max(dp(38),spriteW*62/100)):baseW;
        actualH=hide?1:peek?Math.min(baseH,Math.max(dp(48),spriteH*68/100)):baseH;
        anchorX=(hide||peek||sliding)?(physics.side<0?bounds.left:bounds.right-actualW):bounds.left+dp(physics.x);
        anchorY=AnimationController.clamp(bounds.top+dp(physics.y),bounds.top,bounds.bottom-actualH);
        float alpha=hide?0f:1f;int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if(hide)flags|=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        boolean changed=layoutDirty||layout.width!=actualW||layout.height!=actualH||layout.x!=anchorX||layout.y!=anchorY||layout.flags!=flags||layout.alpha!=alpha;
        layout.width=actualW;layout.height=actualH;layout.x=anchorX;layout.y=anchorY;layout.alpha=alpha;layout.flags=flags;
        if(added&&changed)try{wm.updateViewLayout(root,layout);layoutDirty=false;layoutFailures=0;}
        catch(RuntimeException ex){
            if(!Settings.canDrawOverlays(this)){stopSelf();return;}
            layoutDirty=true;layoutFailures++;
            // Re-attach after a stale/suspended vendor window token rather than silently losing the pet.
            if(layoutFailures>=3){try{wm.removeViewImmediate(root);}catch(RuntimeException ignored){}
                try{wm.addView(root,layout);layoutDirty=false;layoutFailures=0;}catch(RuntimeException ignored){layoutFailures=0;}}
        }
        if(panelAdded)positionPanel();
    }
    private void positionPanel(){
        if(panel==null||panelLayout==null||bounds==null)return;
        PanelGeometry g;
        float[] head=null;
        if(panel instanceof ComicBubble||panel instanceof ChatBubbleView){
            head=pet==null||pet.getWidth()<=0||pet.getHeight()<=0?new float[]{actualW*.5f,actualH*.43f}:pet.speechAnchor();
            // Clamp against the current window, including the first frame of a resize.
            head[0]=Math.max(0,Math.min(actualW,head[0]));head[1]=Math.max(0,Math.min(actualH,head[1]));
        }
        if(panel instanceof ChatBubbleView){
            int w=Math.max(1,Math.min(panelW,bounds.width())),h=Math.max(1,Math.min(panelH,bounds.height()));
            g=PanelGeometry.compute(bounds.left,bounds.top,bounds.right,bounds.bottom,anchorX,anchorY,actualW,actualH,w,h,dp(8));
        }else if(panel instanceof ComicBubble){
            // Face is about one fifth of the nominal sprite in radius. The
            // tail projects into the margin, so it stops next to the face.
            int clearance=Math.max(dp(8),Math.min(Math.round(spriteH*.21f),Math.min(actualW,actualH)/3));
            int facing=edgeFacing==90?1:edgeFacing==180?2:edgeFacing==-90?3:0;
            if(physics.state==DragonPhysics.PEEK||physics.slidingEdge())facing=physics.side<0?1:3;
            g=PanelGeometry.computeSpeech(bounds.left,bounds.top,bounds.right,bounds.bottom,anchorX+Math.round(head[0]),anchorY+Math.round(head[1]),panelW,panelH,clearance,facing);
        }else if(panel instanceof DesktopShell){
            int w=Math.min(panelW,bounds.width()),h=Math.min(panelH,bounds.height());
            g=new PanelGeometry(bounds.left+(bounds.width()-w)/2,bounds.top+(bounds.height()-h)/2,w,h);
        }else g=PanelGeometry.compute(bounds.left,bounds.top,bounds.right,bounds.bottom,anchorX,anchorY,actualW,actualH,panelW,panelH,dp(5));
        boolean changed=panelLayout.x!=g.x||panelLayout.y!=g.y||panelLayout.width!=g.w||panelLayout.height!=g.h;
        panelLayout.x=g.x;panelLayout.y=g.y;panelLayout.width=g.w;panelLayout.height=g.h;
        // All geometry is in the same screen coordinate system as the pet overlay.
        if(head!=null){
            float targetX=anchorX+head[0]-g.x,targetY=anchorY+head[1]-g.y;
            if(panel instanceof ComicBubble)((ComicBubble)panel).setAnchor(targetX,targetY);
            else ((ChatBubbleView)panel).setAnchor(targetX,targetY);
        }
        if(panelAdded&&changed)try{wm.updateViewLayout(panel,panelLayout);}catch(RuntimeException ex){clearPanel();}
    }
    private void cancelPendingTap(){tapGate.clear();handler.removeCallbacks(confirmTap);}
    private void handlePetTap(){
        if(!visible||!added||physics.resting())return;
        if(menu&&!(panel instanceof ChatBubbleView)){cancelPendingTap();onTap();return;}
        int zone=tappedZone;long timeout=ViewConfiguration.getDoubleTapTimeout();
        int decision=tapGate.offer(SystemClock.uptimeMillis(),downX,downY,timeout,dp(45));
        handler.removeCallbacks(confirmTap);
        if(decision==PetTapGate.DOUBLE){showChat();return;}
        if(decision==PetTapGate.REPLACE){tappedZone=pendingClickZone;onTap();tappedZone=zone;}
        pendingClickZone=zone;handler.postDelayed(confirmTap,timeout+15);
    }
    private void onTap(){
        if(physics.ignoring()||physics.resting())return;
        if(menu){clearPanel();return;}
        pet.cancelDesktopPush();
        if(sleeping){boolean atEdge=edgeSleeping;wakeSleep(true);if(atEdge&&physics.state==DragonPhysics.PEEK)physics.peekTalked=true;return;}
        if(careTask>=0){pet.interactRoutine();say(careTask==CareModel.READ?lines.study(Math.max(0,variant)):careTask==CareModel.TRAIN?lines.train(Math.max(0,variant)):lines.pick("walktap","陪我散步呀！","今天的小路真舒服。","慢一点，欣赏风景～"));return;}
        if(workshop.busy()&&physics.state==DragonPhysics.PEEK){showWorkshop();return;}
        if(physics.state==DragonPhysics.PEEK){if(physics.tapPeek(maxX(),maxY())){clearPanel();say(lines.peek(true));}
            else say(care.tier>=2?lines.pick("higher_peek","探出小脑袋，挥挥爪～","嘿嘿，小龙探头！","看，小翅膀也藏在边上啦！"):lines.peek(false));return;}
        touchPart(tappedZone);
    }
    private void pat(){wakeSleep(false);touchPart(TouchZones.HEAD);}
    private void touchPart(int zone){
        lastInteraction=SystemClock.uptimeMillis();nextIdle=lastInteraction+6000;
        int[] beforeStats=ActivityResult.stats(care);int result=care.touch(zone,System.currentTimeMillis());if(result==0)return;
        recordActivityResult(ActivityResult.touch(zone,result,ActivityResult.changed(beforeStats,care)));
        recordChatEvent("touch",touchName(zone),result==TouchZones.ANNOYED?"有点不舒服":result==TouchZones.BELLY_SHY?"有点不好意思":result>=TouchZones.HORN_HAPPY||zone==TouchZones.HEAD?"开心回应":"轻轻碰了一下",true);saveCare();
        if(result==TouchZones.HORN_HAPPY)pet.trustReaction(0);
        else if(result==TouchZones.BELLY_HAPPY)pet.trustReaction(1);
        else if(result==TouchZones.WING_HAPPY)pet.trustReaction(2);
        else if(result==TouchZones.TAIL_HAPPY)pet.trustReaction(3);
        else if(result==TouchZones.BELLY_SHY)pet.idleGesture(1);
        else if(result==TouchZones.FEET_HAPPY)pet.react(4,PetView.SPARKLE,1);
        else if(result==TouchZones.HEAD)pet.touchReaction(0);
        else if(result==TouchZones.HORN)pet.touchReaction(1);
        else if(result==TouchZones.WING)pet.touchReaction(2);
        else if(result==TouchZones.TAIL)pet.touchReaction(3);
        else if(result==7)pet.sulk();
        else if(result==TouchZones.FEET)pet.react(4,0,1);
        else pet.react(3,0,1);
        if(care.tier>=1 && (result==TouchZones.HEAD||result==TouchZones.HORN_HAPPY||result==TouchZones.WING_HAPPY||result==TouchZones.BELLY_HAPPY||result==TouchZones.TAIL_HAPPY||result==TouchZones.FEET_HAPPY)){
            int row=1;
            if(care.tier>=2){if(result==TouchZones.BELLY_HAPPY)row=2;else if(result==TouchZones.WING_HAPPY||result==TouchZones.HORN_HAPPY)row=3;else if(care.tier==3&&rng.nextInt(3)==0)row=3;else if(care.tier>=2&&rng.nextInt(4)==0)row=2;}
            if(physics.state==DragonPhysics.RUN||physics.state==DragonPhysics.WALK){physics.autoTime=0;physics.vx=physics.vy=0;physics.state=DragonPhysics.IDLE;}pet.tierScene(row,care.tier==1?1600:care.tier==2?2200:2800);
            say(care.tier==3?lines.pick("pro_touch","小龙伸出爪爪，轮到我给你拍拍手！","嘿嘿，趴好啦，这次摸摸头顶！","小龙换个姿势，扑棱小翅膀～","呼噜呼噜，给爸爸一颗小星星！","嘿咻，来击个掌！"):care.tier==2?lines.pick("plus_touch","小龙翻个身，翅膀也伸展开啦。","嘿嘿，摸摸毛茸茸的小龙！","尾巴摇呀摇，开心得要打滚！","换个方向，拍拍小爪子！"):lines.pick("go_touch","小龙开心地眯起眼睛。","嘿嘿，尾巴摇起来啦！","好舒服，冒粉色泡泡～"));
        }else say(lines.touch(result,care.tier>0?Math.min(100,care.effectiveAffection()):care.affection));
    }
    private void beginEdgeSleep(boolean selected){
        if(physics.state!=DragonPhysics.PEEK||sleeping)return;sleepGained=0;recordChatEvent("activity","边缘小憩","开始活动",false);
        boolean autoNap=!selected&&edgeNapPending;cancelCareTask();if(!menu)clearPanel();edgeNapPending=false;edgeSleeping=true;sleeping=true;sleepStart=SystemClock.uptimeMillis();autoNapWakeAt=autoNap?sleepStart+90000L+rng.nextInt(90001):0;lastSleepTick=sleepStart;pet.setEdgeSleeping(true);pet.setSleeping(true);
        if(selected&&MenuMotionPolicy.routineSpeech(menu))say(lines.pick("edge_nap","在这里缩一会儿，呼噜……","小龙在边上睡啦。"));
    }
    private void beginSleep(boolean selected){
        if(sleeping)return;
        if(physics.state==DragonPhysics.PEEK){beginEdgeSleep(selected);return;}
        if(physics.resting()||physics.peekingTransition()||physics.state==DragonPhysics.FALL){if(selected){careTask=CareModel.NAP;taskStarted=0;}return;}
        cancelCareTask();if(!menu)clearPanel();physics.autoTime=0;physics.vx=physics.vy=0;physics.state=DragonPhysics.IDLE;
        sleepGained=0;recordChatEvent("activity","睡觉","开始活动",selected);edgeSleeping=false;sleeping=true;sleepStart=SystemClock.uptimeMillis();autoNapWakeAt=!selected?sleepStart+90000L+rng.nextInt(90001):0;lastSleepTick=sleepStart;pet.setEdgeSleeping(false);pet.setSleeping(true);
        if(selected&&MenuMotionPolicy.routineSpeech(menu))say(lines.sleep());
    }
    private void wakeSleep(boolean speak){
        if(!sleeping)return;recordChatEvent("activity","醒来","结束小憩",false,new int[]{0,0,0,sleepGained,0,0,0,0});sleepGained=0;sleeping=false;edgeSleeping=false;edgeNapPending=false;autoNapWakeAt=0;sleepStart=0;pet.setEdgeSleeping(false);lastSleepTick=0;lastInteraction=SystemClock.uptimeMillis();nextIdle=lastInteraction+5500;nextWander=lastInteraction+16000;pet.setSleeping(false);saveCare();
        if(speak)say(lines.wake());
    }
    private void feed(int i,boolean force){
        wakeSleep(false);lastInteraction=SystemClock.uptimeMillis();cancelCareTask();long now=System.currentTimeMillis();int[] beforeStats=ActivityResult.stats(care);int result=care.useFood(i,force,now);
        if(result==1||result==3)recordActivityResult(ActivityResult.interaction("food",result==3?"overfed":"eaten",0,0,WorkshopEconomy.FOOD,i,-1,ActivityResult.changed(beforeStats,care)));if(result==1||result==3)recordChatEvent("food",CareModel.NAME[i],result==3?"吃撑了":"吃喝完成",true);saveCare();
        if(result==0)say("背包里没有这份食物啦。");
        else if(result==2){showOverfeed(i);}
        else if(result==3){
            overfed=true;if(!(quickConsume&&quickTownOrigin!=null))clearPanel();pet.cancelAction();pet.sulk();
            physics.sulkOnly((care.overfeedSulkUntil-now)/1000f);
            say(care.tier==0?lines.pick("overfed_round","唔……肚子好撑！先不理你。","哼！肚子圆滚滚了……歇会儿。"):care.tier==1?"呜，吃撑啦，稍微歇歇嘛。":care.tier==2?"真拿你没办法……小龙先消化一下。":"呼噜，小肚肚装满了，小龙先休息一会儿。");
        }
        else if(result==4)say("先休息一下，待会儿再吃。");
        else if(result==5)say("进化到更高档位才能解锁这份食物哦。");
        else{if(physics.state==DragonPhysics.PEEK){physics.side=0;physics.state=DragonPhysics.IDLE;physics.y=maxY();}physics.autoTime=0;physics.vx=0;nextWander=SystemClock.uptimeMillis()+15000;
            int anim=CareModel.FOOD_KIND[i];long duration=anim==3?6500:anim==4?4300:2400;
            if(physics.state==DragonPhysics.RUN||physics.state==DragonPhysics.WALK)physics.state=DragonPhysics.IDLE;pet.eat(i);pet.careScene(anim,duration);
            say(CareModel.NAME[i]+"！"+(anim==3?lines.pick("meal","把餐桌摆好啦，本小姐慢慢享用。","小口吃，慢慢嚼～","今天也是精致的用餐时间。"):anim==4?lines.pick("drink","捧起茶杯，咕嘟～","慢慢喝，香香的。","杯杯拿稳啦！"):lines.pick("eat","咔嚓咔嚓～","好香呀！","小口慢慢吃。","嘿嘿，满足了！")));}
    }
    private void showOverfeed(int i){
        final QuickTownOrigin previous=currentTownPage==null?null:new QuickTownOrigin(currentTownPage);
        if(previous!=null){TownPage confirm=new TownPage("确认喂食",BAG_BG,"#B18B66",false,()->restoreTownOrigin(previous));
            marginAdd(confirm.card,textLine("已经吃饱啦！再吃会扣健康、好感并暂时变胖。",15,color(INK),true),-2,8);
            addRow(confirm.card,"不喂了",()->restoreTownOrigin(previous),"仍然喂食",()->useQuickItem(true,i,true));confirm.open(300,210);return;}
        LinearLayout card=new LinearLayout(overlayContext);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(8),dp(7),dp(8),dp(7));card.setBackground(bg(Color.parseColor("#F6F2FB"),15));
        TextView label=new TextView(overlayContext);label.setText("已经吃饱啦！再吃会扣健康、好感并暂时变胖。");label.setTextColor(Color.parseColor("#30263F"));card.addView(label,new LinearLayout.LayoutParams(-1,dp(55)));
        addRow(card,"不喂了",previous==null?this::showBag:()->restoreTownOrigin(previous),"仍然喂食",()->useQuickItem(true,i,true));setPanel(card,dp(260),dp(128),true);
    }
    private void play(){startCareTask(CareModel.TRAIN);}
    private void read(){startCareTask(CareModel.READ);}
    private void stroll(){startCareTask(CareModel.WALK);}
    private void nap(){stopWatching();if(workshop.busy()){showWorkshop();return;}clearPanel();lastInteraction=SystemClock.uptimeMillis();beginSleep(true);}
    private void startCareTask(int kind){
        if(workshop.busy()){showWorkshop();return;}
        wakeSleep(false);lastInteraction=SystemClock.uptimeMillis();long wall=System.currentTimeMillis();int check=care.activityCheck(kind,wall);
        if(check!=0){if(kind==CareModel.TRAIN&&(check==1||check==2)&&care.repeatedTrainingRequest(wall)){saveCare();say(check==1?"哎呀，爪爪都酸啦，先歇会儿嘛！":"哼，肚子还饿着呢，等吃饱再练嘛。");return;}say(check==1?"有点累了，先打个盹吧。":check==2?"肚子空空的，先吃点东西！":check==3?"稍微歇一歇再做下一项～":"我正在休息呢。");return;}
        cancelCareTask();queueCareTask(kind);
    }
    private void queueCareTask(int kind){gameActionRoutineSpeech=false;
        clearPanel();
        if(physics.state==DragonPhysics.PEEK){physics.peekTalked=true;physics.tapPeek(maxX(),maxY());}
        physics.autoTime=0;physics.angle=0;
        if(physics.y>=maxY()-.3f&&physics.state!=DragonPhysics.FALL&&!physics.peekingTransition()){physics.state=DragonPhysics.IDLE;physics.vx=physics.vy=0;}
        careTask=kind;taskStarted=0;lastTaskTick=0;variant=-1;nextWander=SystemClock.uptimeMillis()+25000;
    }
    private void chooseVariant(long now){
        boolean first=variant<0;int old=variant<0?(careTask==CareModel.READ?lastStudyVariant:lastTrainVariant):variant;
        variant=old<0?rng.nextInt(4):(old+1+rng.nextInt(3))%4;
        if(careTask==CareModel.READ)lastStudyVariant=variant;else lastTrainVariant=variant;
        long cycle=careTask==CareModel.READ?1680:720;long duration=12000+rng.nextInt(6500);
        nextVariant=now+((duration+cycle-1)/cycle)*cycle;
        physics.autoTime=0;physics.vx=physics.vy=0;physics.state=DragonPhysics.IDLE;
        pet.setRoutine(careTask,variant);
        if(careTask==CareModel.TRAIN&&variant==0)physics.stroll(physics.x>maxX()/2?-1:1,165);
        if((!idleRoutine.running()||first)&&!(first&&gameActionRoutineSpeech)&&MenuMotionPolicy.routineSpeech(menu))say(careTask==CareModel.READ?lines.study(variant):lines.train(variant));
    }
    // Only substitute already-due local speech; no scheduler, model or shared RNG.
    private boolean idleTipReady(boolean stable,long now,long wall){
        return visible&&added&&stable&&physics.state==DragonPhysics.IDLE&&!physics.settling&&!physics.resting()
                &&!physics.desktopBall()&&!tiltRecovery&&!watching()&&!sleeping&&!touching&&!dragged&&!menu
                &&!workshop.busy()&&!overfed&&!care.isPlump(wall)&&care.fullness>=CareModel.HUNGER_LOW
                &&!edgeNapPending&&careTask<0&&panel==null&&pet!=null&&!pet.sceneActive()&&game==null&&!chatBusy
                &&!phoneCapture&&!ChatSettingsActivity.isOpen()&&now-lastInteraction>=6000;
    }
    private boolean idleTipReady(long now,long wall){
        float sensitivity=FixedSpriteGeometry.sensitivity(prefs.getInt(MainActivity.TILT_SENSITIVITY,100));
        return idleTipReady(physics.stableForGravity(maxX(),maxY(),tiltModel.gx*sensitivity,tiltModel.gy*sensitivity,tiltEnabled&&sensorsOn),now,wall);
    }
    private void updateCareTask(long now,long wall){
        if(careTask<0)return;
        if(idleRoutine.shouldStop(care)){finishCareTask("ended");return;}
        if(physics.resting()||physics.state==DragonPhysics.LIFT){cancelCareTask();return;}
        if(taskStarted==0){
            if(physics.state==DragonPhysics.FALL||physics.state==DragonPhysics.LAND||physics.peekingTransition())return;
            physics.state=DragonPhysics.IDLE;physics.vx=physics.vy=0;physics.autoTime=0;
            if(careTask==CareModel.NAP){careTask=-1;beginSleep(true);return;}
            java.util.Arrays.fill(routineDelta,0);taskStarted=lastTaskTick=now;recordChatEvent("activity",activityName(careTask),idleRoutine.running()?"自己开始活动":"开始活动",!idleRoutine.running());
            if(careTask==CareModel.READ||careTask==CareModel.TRAIN)chooseVariant(now);
            else {physics.stroll(physics.x>maxX()/2?-1:1,48);if(!gameActionRoutineSpeech&&MenuMotionPolicy.routineSpeech(menu))say(lines.pick("walk","慢慢散步，伸展小翅膀。","小龙出门转一圈。","走一走，放松一下。","今天风景不错哦。"));}
            gameActionRoutineSpeech=false;return;
        }
        if(MenuMotionPolicy.pauseTask(touching,menu)){lastTaskTick=now;return;}
        long elapsed=now-lastTaskTick;lastTaskTick=now;
        if(elapsed>0&&elapsed<=2000&&!tickCareActivity(elapsed,wall)){
            finishCareTask("ended");saveCare();if(MenuMotionPolicy.routineSpeech(menu))say(care.fullness<18?lines.pick("hungry","肚子咕咕叫，先休息吧。","小龙饿啦，晚点再继续。"):lines.pick("tired","呼，今天先到这里。","有点累了，歇一会儿吧。"));return;
        }
        if(idleRoutine.advance(elapsed)){
            finishCareTask("completed");lastRoutineFinished=now;
            nextIdle=now+9000;nextWander=now+16000;
            if(MenuMotionPolicy.routineSpeech(menu))say(idleTips.pick(lines.pick("auto_routine_done","小龙活动完啦，歇会儿～","今天也有好好打理自己！","呼，放松一下再出发。"),care.tier,false,idleTipReady(now,wall)));return;
        }
        if((careTask==CareModel.READ||careTask==CareModel.TRAIN)&&now>=nextVariant)chooseVariant(now);
        else if((careTask==CareModel.WALK||(careTask==CareModel.TRAIN&&variant==0))&&physics.autoTime<.12f){
            int direction=physics.x>maxX()/2?-1:1;physics.stroll(direction,careTask==CareModel.WALK?48:165);
        }
    }
    private boolean tickCareActivity(long elapsed,long wall){
        int[] before=ActivityResult.stats(care);
        boolean active=care.activityTick(careTask,elapsed,wall);
        if(active){int[] changes=ActivityResult.changed(before,care);for(int i=0;i<8;i++)routineDelta[i]=Math.max(-100,Math.min(100,routineDelta[i]+changes[i]));}
        return active;
    }
    private void cancelCareTask(){gameActionRoutineSpeech=false;finishCareTask("cancelled");}
    private void finishCareTask(String outcome){
        if(careTask>=0){
            if(taskStarted>0&&careTask!=CareModel.NAP)
                recordChatEvent("activity",activityName(careTask),"completed".equals(outcome)?"自主活动完成":"ended".equals(outcome)?"活动结束":"活动中断",false,routineDelta);
            java.util.Arrays.fill(routineDelta,0);
            if(idleRoutine.running()){idleRoutine.stop(rng);lastRoutineFinished=SystemClock.uptimeMillis();}careTask=-1;taskStarted=lastTaskTick=0;variant=-1;physics.autoTime=0;
            if(pet!=null){pet.setRoutine(-1,-1);pet.cancelAction();}saveCare();}
    }
    private void hideAtEdge(){if(workshop.busy()){showWorkshop();return;}recordChatEvent("activity","边缘探头","在边缘休息",true);edgeNapPending=false;wakeSleep(false);lastInteraction=SystemClock.uptimeMillis();cancelCareTask();clearPanel();physics.hide(physics.x<maxX()/2?-1:1);}
    private void loadCare(){
        MainActivity.migrateTokenUnits(prefs);
        cosmetics.load(prefs.getInt("cosmetic_owned_skins",1),prefs.getInt("cosmetic_owned_fonts",1),prefs.getInt("cosmetic_skin",0),prefs.getInt("cosmetic_font",0));ComicBubble.equip(cosmetics.skin,cosmetics.font);
        care.tier=Math.max(0,Math.min(3,prefs.getInt("tier",0)));care.cleanliness=CareModel.clamp(prefs.getInt("cleanliness",100));care.lastClean=prefs.getLong("last_clean",0);care.affectionCredit=prefs.getInt("affection_credit",0);care.knowledgeCredit=prefs.getInt("knowledge_credit",0);
        for(int i=0;i<care.foodBag.length;i++)care.foodBag[i]=CareModel.stack(prefs.getInt("bag_food_"+i,0));
        for(int i=0;i<care.storeBag.length;i++)care.storeBag[i]=CareModel.stack(prefs.getInt("bag_store_"+i,0));
        care.coins=prefs.getInt("coins",CareModel.START_TOKEN);care.affection=prefs.getInt("affection",0);care.health=prefs.getInt("health",85);care.fullness=prefs.getInt("fullness",25);care.earnedToday=prefs.getInt("earned_today",0);care.day=prefs.getInt("credit_day",0);
        care.gameTokensToday=prefs.getInt("game_tokens_today",0);care.gameTokenDay=prefs.getInt("game_token_day",0);
        care.knowledge=prefs.getInt("knowledge",0);care.fitness=prefs.getInt("fitness",0);care.energy=prefs.getInt("energy",90);care.mood=prefs.getInt("mood_score",75);care.lastEnergy=prefs.getLong("energy_time",0);care.lastActivity=prefs.getLong("last_activity",0);
        care.readMillis=prefs.getLong("read_ms",0);care.walkMillis=prefs.getLong("walk_ms",0);care.trainMillis=prefs.getLong("train_ms",0);care.gameMillis=prefs.getLong("game_ms",0);for(int i=0;i<care.bestScores.length;i++)care.bestScores[i]=prefs.getInt("best_game_"+i,0);
        care.sleepMillis=prefs.getLong("sleep_ms",0);care.sleepCredit=prefs.getLong("sleep_credit",0);
        care.useMillis=prefs.getLong("use_ms",0);care.creditMillis=prefs.getLong("credit_ms",0);care.lastDigest=prefs.getLong("digest",0);care.lastPat=prefs.getLong("last_pat",0);care.plumpUntil=prefs.getLong("plump",0);care.overfeedSulkUntil=prefs.getLong("overfeed_sulk_until",0);care.plumpTrainBase=prefs.getLong("plump_train_base",care.trainMillis);care.moodUntil=prefs.getLong("mood",0);care.digest(System.currentTimeMillis());
        care.restoreHunger(prefs.getLong("hunger_active_ms",0),prefs.getLong("hunger_next_notice_ms",CareModel.HUNGER_FIRST_NOTICE),prefs.getInt("hunger_penalty_steps",0));
        workshop.restore(prefs.getString("workshop_v1",""));bank.restore(prefs.getString("bank_v1",""));casino.restore(prefs.getString("casino_v1",""));lottery.restore(prefs.getString("lottery_v1",""));
    }
    private void saveCare(){bank.observe(System.currentTimeMillis());lottery.observe(System.currentTimeMillis());SharedPreferences.Editor editor=prefs.edit().putString("lottery_v1",lottery.save()).putString("workshop_v1",workshop.save()).putString("bank_v1",bank.save()).putString("casino_v1",casino.save()).putInt("cosmetic_owned_skins",cosmetics.ownedSkins).putInt("cosmetic_owned_fonts",cosmetics.ownedFonts).putInt("cosmetic_skin",cosmetics.skin).putInt("cosmetic_font",cosmetics.font).putInt("tier",care.tier).putInt("cleanliness",care.cleanliness).putLong("last_clean",care.lastClean).putInt("affection_credit",care.affectionCredit).putInt("knowledge_credit",care.knowledgeCredit).putInt("token_units_version",1).putInt("coins",care.coins).putInt("affection",care.affection).putInt("health",care.health).putInt("fullness",care.fullness).putInt("earned_today",care.earnedToday).putInt("game_tokens_today",care.gameTokensToday).putInt("game_token_day",care.gameTokenDay).putInt("credit_day",care.day)
          .putLong("hunger_active_ms",care.hungerMillis).putLong("hunger_next_notice_ms",care.hungerNextNotice).putInt("hunger_penalty_steps",care.hungerPenaltySteps)
          .putInt("knowledge",care.knowledge).putInt("fitness",care.fitness).putInt("energy",care.energy).putInt("mood_score",care.mood).putLong("energy_time",care.lastEnergy).putLong("last_activity",care.lastActivity).putLong("read_ms",care.readMillis).putLong("walk_ms",care.walkMillis).putLong("train_ms",care.trainMillis).putLong("game_ms",care.gameMillis).putLong("sleep_ms",care.sleepMillis).putLong("sleep_credit",care.sleepCredit).putLong("use_ms",care.useMillis).putLong("credit_ms",care.creditMillis).putLong("digest",care.lastDigest).putLong("last_pat",care.lastPat).putLong("plump",care.plumpUntil).putLong("overfeed_sulk_until",care.overfeedSulkUntil).putLong("plump_train_base",care.plumpTrainBase).putLong("mood",care.moodUntil);for(int i=0;i<care.bestScores.length;i++)editor.putInt("best_game_"+i,care.bestScores[i]);for(int i=0;i<care.foodBag.length;i++)editor.putInt("bag_food_"+i,care.foodBag[i]);for(int i=0;i<care.storeBag.length;i++)editor.putInt("bag_store_"+i,care.storeBag[i]);editor.apply();}
    private int worldGameId=-1;private long worldGameStarted=0;
    private Runnable gameReturn;
    // Direct launches return to the arcade landing; menu tiles supply their exact parent page.
    private void startGame(int mode){startGame(mode,this::showPlayground);}
    private void startGame(int mode,Runnable returnTo){
        if(game!=null||physics.resting()||mode<0||mode>=care.bestScores.length)return;
        if(!care.gameUnlocked(mode)){say("进化到 "+CareModel.TIER_NAMES[CareModel.gameTier(mode)]+" 才能解锁这个游戏。");return;}
        long wall=System.currentTimeMillis();care.digest(wall);
        if(care.fullness<10||care.energy<10){say("先吃点东西、休息一下，再来玩吧～");return;}
        gameReturn=returnTo;
        clearPanel();wakeSleep(false);cancelCareTask();physics.autoTime=0;physics.vx=physics.vy=0;rewards.reset();
        GameView.Listener listener=new GameView.Listener(){
            private String summary="";
            @Override public void onResult(int kind,int score,int actions,long activeMs,boolean finished){onResult(kind,score,actions,activeMs,finished,0);}
            @Override public void onResult(int kind,int score,int actions,long activeMs,boolean finished,int collisions){
                CareModel.GameResult outcome=care.settleGame(kind,score,actions,activeMs,finished,collisions,calendarDay());
                if(actions>0||collisions>0)recordActivityResult(ActivityResult.game(kind,finished,score,actions,outcome.token,collisions,new int[]{outcome.affection,outcome.health,outcome.fullness,outcome.energy,outcome.knowledge,outcome.fitness,outcome.mood,0}));if(actions>0)recordChatEvent("game",ALL_GAME_NAMES[kind],"分数 "+score+"，"+(finished?"结束":"提前退出")+"，"+outcome.summary(),true);saveCare();
                summary=outcome.summary();
                if(outcome.any())android.widget.Toast.makeText(PetService.this,outcome.details(),Toast.LENGTH_LONG).show();
            }
            @Override public String resultSummary(){return summary;}
            @Override public boolean plumpAppearance(){return care.isPlump(System.currentTimeMillis());}
            @Override public boolean canRestart(){
                care.digest(System.currentTimeMillis());summary="";
                return care.fullness>=10&&care.energy>=10;
            }
            @Override public void onClose(){closeGameWindow();}
        };
        View view=mode==4?new GomokuView(overlayContext,mode,listener):mode==5?new SkiView(overlayContext,mode,listener):mode<=5?new GameView(overlayContext,mode,listener):mode<=7?new ActionArcadeView(overlayContext,mode,listener):mode<=9?new PhysicsArcadeView(overlayContext,mode,listener):mode==CareModel.RESCUE_GAME?new RescueDragonView(overlayContext,mode,listener):new PuzzleArcadeView(overlayContext,mode,listener);
        int gh=Math.min(bounds.height()-40,820),gw=Math.min(bounds.width()-40,Math.round(gh*360f/640));gameLayout=new WindowManager.LayoutParams(gw,gh,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        gameLayout.gravity=Gravity.TOP|Gravity.LEFT;gameLayout.x=bounds.left+(bounds.width()-gameLayout.width)/2;gameLayout.y=bounds.top+(bounds.height()-gameLayout.height)/2;
        view.setGameSurface(true);game=view;worldGameId=mode;worldGameStarted=SystemClock.uptimeMillis();
        try{wm.addView(view,gameLayout);view.setFocusable(true);view.requestFocusInWindow();root.setVisibility(View.INVISIBLE);pet.stop();}
        catch(RuntimeException ex){gameReturn=null;game=null;gameLayout=null;root.setVisibility(View.VISIBLE);pet.start();say("小游戏暂时打不开，重试一下吧。");}
    }
    private static int calendarDay(){java.util.Calendar d=java.util.Calendar.getInstance();return d.get(java.util.Calendar.YEAR)*1000+d.get(java.util.Calendar.DAY_OF_YEAR);}
    private void closeActiveGame(){
        // Recall, hide, configuration changes and shutdown must not create a new menu.
        gameReturn=null;
        View current=game;
        if(current instanceof SkiView)((SkiView)current).close();
        else if(current instanceof GomokuView)((GomokuView)current).close();
        else if(current instanceof GameView)((GameView)current).close();
        else if(current instanceof ActionArcadeView)((ActionArcadeView)current).close();
        else if(current instanceof PhysicsArcadeView)((PhysicsArcadeView)current).close();
        else if(current instanceof PuzzleArcadeView)((PuzzleArcadeView)current).close();
        else if(current instanceof RescueDragonView)((RescueDragonView)current).close();
    }
    private void closeGameWindow(){
        Runnable returnTo=gameReturn;gameReturn=null;
        View old=game;game=null;gameLayout=null;
        if(old!=null)try{wm.removeViewImmediate(old);}catch(RuntimeException ignored){}
        rewards.reset();lastInteraction=SystemClock.uptimeMillis();nextIdle=lastInteraction+4000;nextWander=lastInteraction+16000;
        if(visible&&root!=null){root.setVisibility(View.VISIBLE);pet.start();updateLayout();if(old!=null&&returnTo!=null)returnTo.run();}
    }
    private String activityName(int kind){switch(kind){case CareModel.READ:return "学习";case CareModel.WALK:return "散步";case CareModel.TRAIN:return "锻炼";case CareModel.NAP:return "睡觉";default:return "闲着";}}
    private String touchName(int zone){switch(zone){case TouchZones.HEAD:return "摸头";case TouchZones.HORN:return "摸龙角";case TouchZones.WING:return "摸翅膀";case TouchZones.TAIL:return "摸尾巴";case TouchZones.BELLY:return "摸肚肚";case TouchZones.FEET:return "摸小爪";default:return "轻触小龙";}}
    private void syncJournalEpoch(){
        if(memoryStore==null)return;
        long epoch=memoryStore.epoch();
        if(journalEpoch!=-1&&epoch!=journalEpoch){chatContext.clearEvents();java.util.Arrays.fill(routineDelta,0);sleepGained=0;if(prefs!=null)prefs.edit().remove("chat_pet_events").apply();}
        journalEpoch=epoch;
    }
    private void recordActivityResult(ActivityResult result){
        if(result==null)return;
        syncJournalEpoch();chatContext.recordResult(result,System.currentTimeMillis());
        if(prefs!=null)prefs.edit().putString("chat_pet_events",chatContext.saveEvents()).apply();
    }
    private void recordChatEvent(String kind,String action,String result,boolean chance){recordChatEvent(kind,action,result,chance,new int[0]);}
    private void recordChatEvent(String kind,String action,String result,boolean chance,int[] actualDelta){
        syncJournalEpoch();long when=System.currentTimeMillis();chatContext.record(kind,action,result,when);
        // Meaningful local activity transitions, not arbitrary chat text, notification data or prompts.
        if("activity".equals(kind)){
            String id="学习".equals(action)?"study":"散步".equals(action)?"walk":"锻炼".equals(action)?"train":
                "睡觉".equals(action)||"边缘小憩".equals(action)||"醒来".equals(action)?"sleep":"activity";
            String status="醒来".equals(action)?"woke":"开始活动".equals(result)||"自己开始活动".equals(result)?"started":
                "活动中断".equals(result)?"cancelled":"活动结束".equals(result)?"ended":"自主活动完成".equals(result)?"completed":"started";
            chatContext.recordResult(ActivityResult.interaction(id,status,0,0,-1,-1,0,actualDelta),when);
        }else if("motion".equals(kind)&&"晕乎乎".equals(action))
            chatContext.recordResult(ActivityResult.interaction("motion","dizzy",0,0,-1,-1,0),when);
        else if("motion".equals(kind)&&("下落".equals(action)||"落地".equals(action)))
            chatContext.recordResult(ActivityResult.interaction("motion","下落".equals(action)?"fall":"land",0,0,-1,-1,0),when);
        if(prefs!=null)prefs.edit().putString("chat_pet_events",chatContext.saveEvents()).apply();
        if(chance&&prefs!=null&&prefs.getBoolean("auto_chat_enabled",false))autoChat.event(SystemClock.uptimeMillis());
    }
    private String currentPetState(){
        if(sleeping)return edgeSleeping?"edge_sleep":"sleeping";
        switch(physics.state){case DragonPhysics.WALK:return "walk";case DragonPhysics.RUN:return "run";case DragonPhysics.ROLL:return "roll";case DragonPhysics.LIFT:return "lift";case DragonPhysics.FALL:return "fall";case DragonPhysics.LAND:return "land";case DragonPhysics.PEEK:return "peek";case DragonPhysics.DIZZY:return "dizzy";case DragonPhysics.SULK:return "sulk";case DragonPhysics.REST:return "hidden";default:return physics.resting()?"returning":"idle";}
    }
    private String apiActivity(){if(game!=null)return "game";if(workshop.busy())return "workshop";if(sleeping)return "nap";switch(careTask){case CareModel.READ:return "study";case CareModel.WALK:return "walk";case CareModel.TRAIN:return "train";case CareModel.NAP:return "nap";default:return pet.sceneActive()?"care_animation":"idle";}}
    private String sessionKey(ChatApi.Config cfg){return ChatMemory.scope(cfg);}
    private void ensureChatSession(ChatApi.Config cfg){
        syncJournalEpoch();String key=sessionKey(cfg);long epoch=memoryStore.epoch();
        if(!key.equals(chatSessionKey)||epoch!=memoryEpoch){chatSessionKey=key;memoryEpoch=epoch;chatMemory=memoryStore.load(key);chatHistory=chatMemory.display();memorySaveFailed=false;pendingPhone=null;}
    }
    private void persistMemoryAndAcknowledge(String envelope){
        persistMemory();
        if(!memorySaveFailed&&!chatMemory.loadFailed&&!chatSessionKey.isEmpty()){
            try{
                org.json.JSONObject pc=new org.json.JSONObject(envelope).optJSONObject("pet_context");
                org.json.JSONArray batch=pc==null?null:pc.optJSONArray("pending_activity_results");
                if(batch==null)return;
                long offered=0;for(int i=0;i<batch.length();i++){
                    org.json.JSONObject e=batch.optJSONObject(i);if(e!=null)offered=Math.max(offered,e.optLong("event_id",0));
                }
                chatContext.acknowledge(offered,pc.optLong("pending_activity_overflow_total",0),chatMemory.lastActivityId,chatMemory.lastActivityOverflow);
                if(prefs!=null)prefs.edit().putString("chat_pet_events",chatContext.saveEvents()).apply();
            }catch(org.json.JSONException ignored){}
        }
    }
    private void persistMemory(){
        if(chatSessionKey.isEmpty()||chatMemory.loadFailed)return;
        memorySaveFailed=!memoryStore.save(chatSessionKey,chatMemory);
    }
    private String nickname(){return Nicknames.value(prefs.getString(Nicknames.KEY,""));}
    private boolean changeNickname(String candidate,ChatBubbleView bubble){
        String name=Nicknames.clean(candidate);if(name==null)return false;
        if(!prefs.edit().putString(Nicknames.KEY,name).commit()){if(bubble!=null)bubble.error("昵称保存失败，请重试。");return false;}
        recordChatEvent("identity",name.isEmpty()?"恢复本名":"昵称改为 "+name,"昵称已更新，身份仍是GPT小白龙",false);
        if(bubble!=null){bubble.setNickname(name);bubble.render(chatHistory);bubble.status("昵称 "+Nicknames.display(name)+" · "+memoryStatus());}return true;
    }
    private void proposeNickname(String candidate,ChatBubbleView bubble,String user){
        if(!Nicknames.mentions(user))return;
        if(Nicknames.requested(user)){changeNickname(candidate,bubble);return;}
        String name=Nicknames.display(candidate);
        bubble.offerAction("更新小龙昵称","昵称： "+name+"。固定身份仍然是 GPT小白龙。","使用此昵称",null,()->{if(panel==bubble&&!chatBusy)changeNickname(candidate,bubble);},()->{});
    }
    private String memoryStatus(){return memorySaveFailed?"记忆保存失败 · 本次会话仍可用":chatMemory.status();}
    private void confirmClearMemory(ChatBubbleView b){
        if(chatBusy){Toast.makeText(this,"等当前请求完成再清空。",Toast.LENGTH_SHORT).show();return;}
        b.offerAction("清空当前记忆？","会清除当前模型配置的聊天原文、视觉事件、旧摘要与近期互动记录。不会影响养成、背包或游戏Tokens。","清空记忆",null,()->{
            if(chatBusy)return;
            if(!chatSessionKey.isEmpty()&&!memoryStore.clear(chatSessionKey)){b.error("记忆删除失败，请重试。");return;}
            chatMemory=new ChatMemory();chatHistory=chatMemory.display();chatContext.clearEvents();prefs.edit().remove("chat_pet_events").apply();memorySaveFailed=false;pendingPhone=null;b.render(chatHistory);b.status(memoryStatus());
        },()->{});
    }
    private void openChatSettings(){stopWatching();pendingPhone=null;autoChat.resetTransient();cancelPendingTap();clearPanel();try{startActivity(new Intent(this,ChatSettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException ex){Toast.makeText(this,"无法打开 API 设置",Toast.LENGTH_SHORT).show();}}
    private void showChat(){showChat(true);}
    private void showChat(boolean focusKeyboard){
        if(!visible||physics.resting()||game!=null)return;
        cancelPendingTap();lastInteraction=SystemClock.uptimeMillis();ChatApi.Config cfg=chatStore.load();ensureChatSession(cfg);
        ChatBubbleView bubble=new ChatBubbleView(overlayContext,art().portrait(),care.tierName(),nickname(),cfg!=null,chatHistory,chatBusy,cosmetics.skin,cosmetics.font,new ChatBubbleView.Listener(){
            @Override public void send(String text){sendChat(text);}
            @Override public void close(){clearPanel();}
            @Override public void settings(){openChatSettings();}
            @Override public void clearHistory(){if(panel instanceof ChatBubbleView)confirmClearMemory((ChatBubbleView)panel);}
        });
        setChatPanel(bubble);
        if(cfg!=null&&!chatBusy)bubble.status(memoryStatus());
        if(chatBusy&&!pendingChatUser.isEmpty())bubble.pending(pendingChatUser);
        if(pendingPhone!=null&&SystemClock.uptimeMillis()<=pendingPhoneDeadline)renderPhoneProposal(bubble);else pendingPhone=null;
        if(!focusKeyboard){bubble.setFocusableInTouchMode(true);bubble.requestFocus();}
        if(cfg!=null&&focusKeyboard)bubble.postDelayed(()->{if(panel==bubble){bubble.editor().requestFocus();android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(imm!=null)imm.showSoftInput(bubble.editor(),android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);}},180);
    }
    private void setChatPanel(ChatBubbleView bubble){
        clearPanel();panel=bubble;menu=true;panelW=uiDp(440);panelH=uiDp(365);
        panelLayout=new WindowManager.LayoutParams(panelW,panelH,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        panelLayout.gravity=Gravity.TOP|Gravity.LEFT;panelLayout.softInputMode=WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN;
        bubble.setOnApplyWindowInsetsListener((v,insets)->{if(Build.VERSION.SDK_INT>=30&&panel==bubble&&panelLayout!=null&&bounds!=null){int ime=insets.getInsets(WindowInsets.Type.ime()).bottom;int h=Math.max(dp(185),Math.min(uiDp(365),bounds.height()-ime-dp(8)));if(panelH!=h){panelH=h;positionPanel();}}return insets;});
        positionPanel();try{wm.addView(bubble,panelLayout);panelAdded=true;bubble.setAlpha(0);bubble.setScaleX(.96f);bubble.setScaleY(.96f);bubble.animate().alpha(1).scaleX(1).scaleY(1).setDuration(170).start();}catch(RuntimeException ex){clearPanel();Toast.makeText(this,"聊天窗口暂时打不开，请重试。",Toast.LENGTH_SHORT).show();}
    }
    private void sendChat(String text){
        if(chatBusy||chatDestroyed||phoneCapture)return;pendingPhone=null;text=ChatContext.bounded(text,400);if(text.isEmpty())return;
        ChatApi.Config cfg=chatStore.load();if(cfg==null){if(panel instanceof ChatBubbleView)((ChatBubbleView)panel).error("先在齿轮菜单配置 API Key。");return;}
        ensureChatSession(cfg);care.digest(System.currentTimeMillis());saveCare();lastInteraction=SystemClock.uptimeMillis();
        String snapshot=chatContext.snapshot(care,currentPetState(),apiActivity(),System.currentTimeMillis(),nickname());
        String envelope=phoneEnvelope(ChatContext.userEnvelope(text,snapshot),false,null,null);
        chatBusy=true;pendingChatUser=text;
        if(panel instanceof ChatBubbleView){ChatBubbleView b=(ChatBubbleView)panel;b.pending(text);b.setBusy(true);}
        dispatchChat(cfg,envelope,text,0,null,false);
    }
    private void configureAutoChat(){autoChat.configure(prefs.getInt("auto_chat_limit",12),prefs.getInt("auto_chat_cooldown",180));}
    private boolean phoneEnabled(){return prefs.getBoolean("phone_tools_enabled",false);}
    private boolean observeEnabled(){return prefs.getBoolean("phone_observe_enabled",false);}
    /** Snapshot only the in-game state. It never reads external app data, mutates currency, or advances draws. */
    private org.json.JSONObject currentWorld(long wall)throws org.json.JSONException{
        long now=SystemClock.uptimeMillis();
        String ui="desktop",page="",activity=apiActivity(),status="idle";
        int gameId=-1;
        boolean auto=false;long elapsed=-1;Long remaining=null;
        if(game!=null){ui="minigame";gameId=worldGameId;status="active";elapsed=Math.max(0,now-worldGameStarted);}
        else if(panel instanceof ChatBubbleView){ui="chat";}
        else if(currentTownPage!=null&&panelAdded){ui=currentTownPage.gameInterior?"town_game":"town_page";page=currentTownPage.title;}
        else if(panelAdded){ui="panel";}
        if(game==null){
            if(workshop.busy()){
                boolean working=visible&&added&&physics.state==DragonPhysics.PEEK&&!touching&&!dragged&&!sleeping&&!phoneCapture&&!ChatSettingsActivity.isOpen();
                status=working?"active":"paused";elapsed=Math.max(0,workshop.totalMs()-workshop.remainingMs());remaining=workshop.remainingMs();
            }else if(sleeping){
                status="active";elapsed=sleepStart>0?Math.max(0,now-sleepStart):-1;auto=autoNapWakeAt>0;
                // autoNapWakeAt is an eligibility threshold, not a guaranteed end time.
            }else if(careTask>=0){
                status=taskStarted==0?"queued":"active";elapsed=taskStarted>0?Math.max(0,now-taskStarted):0;
                auto=idleRoutine.running();if(auto)remaining=idleRoutine.remaining();
            }else if(pet.sceneActive())status="active";
        }
        String district=TownMapGeometry.routeKey(TownMapGeometry.valid(mapDistrict));
        if(game==null&&mapScene!=null&&currentTownPage!=null){ui="town_map";page=currentTownPage.title;}
        org.json.JSONObject world=WorldSnapshot.capture(care,workshop,bank,lottery,cosmetics,wall,district,ui,page,gameId,activity,status,elapsed,remaining,auto);
        org.json.JSONObject location=world.getJSONObject("location");
        String sceneId=ui.equals("minigame")?"playground":ui.equals("town_map")?"map":ui;
        if(currentTownPage!=null&&panelAdded&&game==null&&!ui.equals("town_map")&&!ui.equals("chat")){
            sceneId=currentTownPage.worldScene.isEmpty()?WorldSnapshot.sceneForPage(page):currentTownPage.worldScene;
            if(!currentTownPage.worldSubscene.isEmpty())location.put("subscene_id",ChatContext.bounded(currentTownPage.worldSubscene,40));
        }
        location.put("scene_id",sceneId);return world;
    }
    private String phoneEnvelope(String envelope,boolean automatic,String kind,String data){
        try{
            org.json.JSONObject obj=new org.json.JSONObject(envelope);
            org.json.JSONObject pc=obj.optJSONObject("pet_context");if(pc!=null){org.json.JSONObject world=currentWorld(System.currentTimeMillis());pc.put("schema_version",2).put("world",world).put("workshop",world.getJSONObject("workshop"));}
            obj.put("phone_tools_enabled",!automatic&&phoneEnabled());
            if(phoneEnabled()||observeEnabled()){
                org.json.JSONObject status=new org.json.JSONObject(PhoneTools.status(this,observeEnabled()));obj.put("phone_context",status);
            }
            if(!automatic&&kind!=null)obj.put("external_context",new org.json.JSONObject().put("kind",kind).put("data",data==null?"":ChatContext.bounded(data,5000)).put("source","explicit_user_confirmation"));
            return obj.toString();
        }catch(org.json.JSONException e){return envelope;}
    }
    private WindowCompanion viewer;
    private boolean watching(){return viewer!=null&&viewer.active();}
    private void stopWatching(){if(viewer!=null){viewer.stop();viewer=null;}}
    private void toggleWatching(){
        if(watching()){stopWatching();showSettings();return;}
        stopWatching();clearPanel();
        viewer=new WindowCompanion(chatStore::load,
            ()->canWatch()&&(!chatBusy||watchOwner!=null),
            text->showModelSpeech(text,""),
            ()->{wakeSleep(false);edgeNapPending=false;idleRetreatAt=0;lastInteraction=SystemClock.uptimeMillis();},
            this::watchWithMemory);
        viewer.open();
    }
    private boolean canWatch(){return visible&&added&&!chatDestroyed&&!phoneCapture&&!touching&&panel==null&&game==null&&!physics.resting()&&!sleeping&&!ChatSettingsActivity.isOpen();}
    private static final class WatchTurn{
        final ChatMemory memory;final String key,envelope;final long epoch,at;final WindowCompanion owner;
        WatchTurn(ChatMemory memory,String key,String envelope,long epoch,long at,WindowCompanion owner){this.memory=memory;this.key=key;this.envelope=envelope;this.epoch=epoch;this.at=at;this.owner=owner;}
    }
    private boolean commitWatchMemory(WatchTurn t,Object token,boolean acceptedRound)throws Exception{
        final ChatMemory snapshot=t.memory.copy();
        java.util.concurrent.FutureTask<Boolean> commit=new java.util.concurrent.FutureTask<>(()->{
            if(chatDestroyed||watchOwner!=token||viewer!=t.owner||!watching()||!t.key.equals(sessionKey(chatStore.load()))||t.epoch!=memoryStore.epoch())return false;
            chatMemory=snapshot;if(acceptedRound)persistMemoryAndAcknowledge(t.envelope);else persistMemory();chatHistory=chatMemory.display();return !memorySaveFailed;
        });
        javax.swing.SwingUtilities.invokeLater(commit);
        return commit.get();
    }
    /** Reserve the same memory transaction used by text chat. Network runs only on the watch worker. */
    private String watchWithMemory(ChatApi.Config cfg,byte[] jpeg,java.util.function.BooleanSupplier allowed)throws Exception{
        final Object token=new Object();
        java.util.concurrent.FutureTask<WatchTurn> claim=new java.util.concurrent.FutureTask<>(()->{
            if(!canWatch()||chatBusy||!watching()||!sessionKey(cfg).equals(sessionKey(chatStore.load())))return null;
            ensureChatSession(cfg);if(chatMemory.loadFailed)return null;
            long at=System.currentTimeMillis();
            String snap=chatContext.snapshot(care,currentPetState(),apiActivity(),at,nickname());
            org.json.JSONObject input=new org.json.JSONObject(ChatContext.automaticEnvelope("idle",snap)).put("trigger","vision").put("observation_time_ms",at);
            org.json.JSONObject world=currentWorld(at);
            input.getJSONObject("pet_context").put("schema_version",2).put("world",world).put("workshop",world.getJSONObject("workshop"));
            String env=input.toString();
            WatchTurn turn=new WatchTurn(chatMemory.copy(),chatSessionKey,env,memoryEpoch,at,viewer);
            watchOwner=token;chatBusy=true;return turn;
        });
        javax.swing.SwingUtilities.invokeLater(claim);
        try{
            WatchTurn t=claim.get();if(t==null||!allowed.getAsBoolean())return null;
            java.util.function.BooleanSupplier gate=()->!Thread.currentThread().isInterrupted()&&t.key.equals(sessionKey(chatStore.load()))&&t.epoch==memoryStore.epoch()&&allowed.getAsBoolean();
            if(!gate.getAsBoolean())return null;
            if(t.memory.compactDue(input->ChatApi.summarize(cfg,input,gate),gate)){
                if(!gate.getAsBoolean()||!commitWatchMemory(t,token,false))return null;
            }
            if(!gate.getAsBoolean())return null;
            if(t.memory.full())throw new ChatApi.ApiFailure("记忆整理暂时失败，原文已保留");
            VisionEvent vision=ChatApi.watchVisionEvent(cfg,t.memory.history(),t.memory.withSummary(t.envelope),jpeg,gate);
            if(vision==null||!gate.getAsBoolean())return null;
            if(!t.memory.appendVision(t.envelope,"",vision,false,t.at))return null;
            return commitWatchMemory(t,token,true)?vision.dialogue:null;
        }finally{
            claim.cancel(false);
            javax.swing.SwingUtilities.invokeLater(()->{
                if(watchOwner!=token)return;
                watchOwner=null;chatBusy=false;
                if(panel instanceof ChatBubbleView){ChatBubbleView b=(ChatBubbleView)panel;b.render(chatHistory);b.setBusy(false);b.status(memoryStatus());}
            });
        }
    }
    private void maybeAutoChat(long now,long wall){
        if(watching())return;
        configureAutoChat();
        if(!prefs.getBoolean("auto_chat_enabled",false)||chatBusy||chatDestroyed||phoneCapture||ChatSettingsActivity.isOpen()||!visible||!added||menu||touching||game!=null||physics.resting()||panel instanceof ComicBubble)return;
        if(observeEnabled()&&now-lastForegroundCheck>=30000){lastForegroundCheck=now;String app=PhoneTools.foregroundLabel(this);if(!app.isEmpty()&&!app.equals(observedApp)){observedApp=app;autoChat.event(now);}else observedApp=app;}
        String trigger=autoChat.poll(true,now,wall,calendarDay());if(trigger==null)return;
        if(chatStore.activeProvider()<0){autoChat.resetTransient();return;}
        ChatApi.Config cfg=chatStore.load();if(cfg==null){autoChat.resetTransient();return;}
        ensureChatSession(cfg);care.digest(wall);String snapshot=chatContext.snapshot(care,currentPetState(),apiActivity(),wall,nickname());
        autoChat.attempted(now,wall,calendarDay());prefs.edit().putInt("auto_chat_day",autoChat.day).putInt("auto_chat_count",autoChat.used).putLong("auto_chat_last",autoChat.lastWall).putString("auto_chat_window",autoChat.saveWindow()).apply();
        chatBusy=true;pendingChatUser="";
        dispatchChat(cfg,phoneEnvelope(ChatContext.automaticEnvelope(trigger,snapshot),true,null,null),"","interaction".equals(trigger)?1:2,null,false);
    }
    private void animateChatAction(String action){
        if(!visible||!added||game!=null||physics.resting()||sleeping||touching||physics.state==DragonPhysics.ROLL||physics.state==DragonPhysics.LIFT||physics.state==DragonPhysics.FALL)return;
        // Short visual gestures only; no task, inventory, hiding or physics control via model output.
        if(careTask<0&&(physics.state==DragonPhysics.RUN||physics.state==DragonPhysics.WALK)&&physics.stableForGravity(maxX(),maxY(),tiltModel.gx,tiltModel.gy,tiltEnabled&&sensorsOn)){physics.autoTime=0;physics.vx=physics.vy=0;physics.state=DragonPhysics.IDLE;}
        switch(action==null?"idle":action){
            case "wave": if(care.tier>0)pet.tierScene(0,1500);else pet.wave();break;
            case "happy": if(care.tier>0)pet.tierScene(1,1900);else pet.react(4,PetView.SPARKLE,2);break;
            case "heart": if(care.tier>=2)pet.tierScene(1,2100);else pet.react(4,PetView.HEART,2);break;
            case "think":pet.idleGesture(1);break;
            case "pout":if(care.tier>0)pet.tierScene(4,1700);else pet.sulk();break;
            case "stretch":pet.idleGesture(0);break;
            case "head_pat":if(care.tier>=2)pet.tierScene(3,1700);else pet.touchReaction(0);break;
            case "wing":if(care.tier>0)pet.tierScene(3,1700);else pet.touchReaction(2);break;
            case "nap":pet.chatNap();break;
            case "peek":if(care.tier>0)pet.tierScene(0,1500);else pet.wave();break;
            default:break;
        }
    }
    private void showModelSpeech(String dialogue,String result){if(menu||touching||!visible||!added)return;showComic(dialogue,result);}
    private void showComic(String dialogue,String changes){
        if(panel instanceof ChatBubbleView||phoneCapture)return;
        if(dialogue==null||dialogue.isEmpty())return;
        dialogue=limitBubbleText(dialogue,240);changes=limitBubbleText(changes==null?"":changes,120);int chars=dialogue.codePointCount(0,dialogue.length());
        // Measure using the actual selected font to keep all Chinese lines fully legible.
        TextPaintForBubble measure=new TextPaintForBubble(overlayContext,cosmetics.font,Math.round(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,15,getResources().getDisplayMetrics())));
        int maxSpeechWidth=cosmetics.skin==0||cosmetics.skin==2?220:300;int maxW=Math.min(dp(maxSpeechWidth),bounds==null?dp(maxSpeechWidth):bounds.width());
        TextPaintForBubble small=new TextPaintForBubble(overlayContext,cosmetics.font,Math.round(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,11,getResources().getDisplayMetrics())));
        float desired=android.text.Layout.getDesiredWidth(dialogue,measure.paint);
        if(changes!=null&&!changes.isEmpty())desired=Math.max(desired,android.text.Layout.getDesiredWidth(changes,small.paint));
        // Short quips deserve small balloons; long replies keep the full width.
        int skin=cosmetics.skin,padX=ComicBubble.horizontalPaddingDp(skin),padY=ComicBubble.verticalPaddingDp(skin);
        int bubbleW=Math.min(maxW,Math.max(dp(skin==0?110:180),(int)Math.ceil(desired)+dp(2*padX+7)));
        int content=Math.max(1,bubbleW-dp(2*padX+2));
        android.text.StaticLayout layoutText=android.text.StaticLayout.Builder.obtain(dialogue,0,dialogue.length(),measure.paint,content).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setIncludePad(true).build();
        int detailH=changes==null||changes.isEmpty()?0:android.text.StaticLayout.Builder.obtain(changes,0,changes.length(),small.paint,content).setIncludePad(true).build().getHeight();
        int h=Math.max(dp(skin==0?64:88),layoutText.getHeight()+dp(2*padY+7)+detailH);
        ComicBubble bubble=new ComicBubble(overlayContext,dialogue,changes,cosmetics.skin,cosmetics.font);bubble.setDesktopOpacity(prefs.getInt("desktop_bubble_opacity",ComicBubble.DEFAULT_DESKTOP_OPACITY));int limit=bounds==null?dp(240):Math.max(1,Math.min(Math.min(dp(240),bounds.height()),Math.max(dp(90),bounds.height()/2+dp(16))));
        h=fitBubble(bubble,bubbleW,limit,dialogue,changes);setPanel(bubble,bubbleW,h,false);
        handler.postDelayed(closeSpeech,Math.min(7000,3200+chars*50));
    }
    private static String limitBubbleText(String value,int codepoints){return SpeechLineBreak.truncate(value,codepoints);}
    private int bubbleHeight(ComicBubble bubble,int width){bubble.prepareWidthForMeasure(width);return bubble.finishMeasuredHeight(width,bubble.measureFor(width).height+dp(4));}
    private int fitBubble(ComicBubble bubble,int width,int limit,String speech,String detail){
        int h=bubbleHeight(bubble,width);if(h<=limit)return h;
        String shownDetail=detail;
        if(!detail.isEmpty()){
            shownDetail="…";bubble.setSpeechText(speech,shownDetail);h=bubbleHeight(bubble,width);
            if(h<=limit)return h;
            shownDetail="";speech=speech+"…";bubble.setSpeechText(speech,shownDetail);h=bubbleHeight(bubble,width);
            if(h<=limit)return h;
        }
        int lo=1,hi=Math.max(1,speech.codePointCount(0,speech.length())),best=1;
        while(lo<=hi){int mid=(lo+hi)/2;bubble.setSpeechText(limitBubbleText(speech,mid),shownDetail);if(bubbleHeight(bubble,width)<=limit){best=mid;lo=mid+1;}else hi=mid-1;}
        bubble.setSpeechText(limitBubbleText(speech,best),shownDetail);
        return Math.min(limit,bubbleHeight(bubble,width));
    }
    private static final class TextPaintForBubble{final android.text.TextPaint paint=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);TextPaintForBubble(Context c,int font,int size){paint.setTypeface(ComicBubble.font(c,font));paint.setTextSize(size);}}
    // Only a live manual-chat request can perform a typed town action. Tests can
    // exercise the actual dispatch callback through a deterministic local transport.
    interface ChatReplyTransport { ChatReply complete(ChatApi.Config cfg,String system,org.json.JSONArray history,String envelope)throws Exception; }
    private ChatReplyTransport chatReplyTransport=ChatApi::completeReply;
    interface VisionReplyTransport { String complete(ChatApi.Config cfg,String system,org.json.JSONArray history,String envelope,byte[] jpeg)throws Exception; }
    private VisionReplyTransport visionReplyTransport=ChatApi::manualVisionRaw;
    private long chatRequestSequence,activeChatRequest;private boolean gameActionRoutineSpeech;
    private int[][] actionInventory(){
        int[][] counts=new int[5][];
        for(int kind=0;kind<counts.length;kind++){counts[kind]=new int[kindCount(kind)];for(int i=0;i<counts[kind].length;i++)counts[kind][i]=workshop.count(care,kind,i);}
        return counts;
    }
    private int actionActivity(String activity){
        if("study".equals(activity))return CareModel.READ;if("walk".equals(activity))return CareModel.WALK;
        if("exercise".equals(activity))return CareModel.TRAIN;if("sleep".equals(activity))return CareModel.NAP;return -1;
    }
    private static final class GameActionOutcome {final boolean success;final String receipt;GameActionOutcome(boolean success,String receipt){this.success=success;this.receipt=receipt;}}
    private GameActionOutcome gameActionResult(GameAction action,String user,ChatBubbleView origin,int[][] beforeInventory){
        if(action==null)return new GameActionOutcome(false,"小龙没收到能执行的操作，这次没有动任何东西。");
        if(!action.authorizedBy(user))return new GameActionOutcome(false,"这次没有执行操作，等你明确告诉我想做什么哦。");
        if(origin==null||panel!=origin||!visible||!added||!running||chatDestroyed||phoneCapture||game!=null||touching||dragged||watching()||ChatSettingsActivity.isOpen())
            return new GameActionOutcome(false,"刚刚的操作没执行，等小龙回到聊天里再试一次吧。");
        long now=System.currentTimeMillis();care.digest(now);
        if("start_activity".equals(action.kind)){
            int kind=actionActivity(action.activity);
            if(kind<0)return new GameActionOutcome(false,"没认出要开始的活动，这次没有执行。");
            if(workshop.busy()||physics.resting()||physics.state==DragonPhysics.LIFT||careTask>=0||sleeping)
                return new GameActionOutcome(false,"小龙正在忙或休息，先结束当前活动再开始吧。");
            int check=care.activityCheck(kind,now);
            if(check!=0)return new GameActionOutcome(false,check==1?"体力不够，先休息一会儿吧。":check==2?"肚子太空了，先吃点东西吧。":"现在还不能开始这项活动哦。");
            if(kind==CareModel.NAP)nap();else startCareTask(kind);
            if(kind==CareModel.NAP?(sleeping||careTask==kind):careTask==kind){
                gameActionRoutineSpeech=kind!=CareModel.NAP;
                return new GameActionOutcome(true,(kind==CareModel.NAP?"小龙准备睡觉啦。":"小龙已经安排好"+activityName(kind)+"啦，开始活动时会正常累计属性。"));}
            return new GameActionOutcome(false,"这次活动没能开始，小龙稍后再试吧。");
        }
        if("stop_activity".equals(action.kind)){
            int active=sleeping?CareModel.NAP:careTask,target=action.activity==null||action.activity.isEmpty()?active:actionActivity(action.activity);
            if(active<0||target!=active)return new GameActionOutcome(false,"目前没有这项正在进行的日常活动哦。");
            String label=activityName(active);
            if(sleeping)wakeSleep(false);else cancelCareTask();
            saveCare();return new GameActionOutcome(true,"已经结束"+label+"啦。");
        }
        if("check_in".equals(action.kind)){
            int earned=workshop.signIn(care,now);
            if(earned<=0)return new GameActionOutcome(false,workshop.signedToday(now)?"今天已经签到过啦，不能重复领取。":"钱包余额已到上限，签到没有领取。");
            saveCare();recordActivityResult(ActivityResult.interaction("sign_in","claimed",0,earned,-1,-1,0));
            recordChatEvent("care","每日签到","领取 "+tokens(earned),false);
            return new GameActionOutcome(true,"签到成功，已到账 "+tokens(earned)+"！");
        }
        if(action.itemId==null)return new GameActionOutcome(false,"没认出要操作的物品，这次没有执行。");
        String[] parts=action.itemId.split(":",-1);int item;
        if(parts.length!=2)return new GameActionOutcome(false,"没认出要操作的物品，这次没有执行。");
        try{item=Integer.parseInt(parts[1]);}catch(NumberFormatException invalid){return new GameActionOutcome(false,"没认出要操作的物品，这次没有执行。");}
        String category=parts[0];
        if("equip_item".equals(action.kind)){
            boolean skin="skin".equals(category);if(!skin&&!"font".equals(category))return new GameActionOutcome(false,"这不是可以装备的气泡或字体。");
            if(!cosmetics.owns(skin,item))return new GameActionOutcome(false,"还没有拥有这件装扮，不能直接装备。");
            if(cosmetics.purchaseOrEquip(care,skin,item)!=2)return new GameActionOutcome(false,"这次没能换上装扮。");
            ComicBubble.equip(cosmetics.skin,cosmetics.font);saveCare();
            return new GameActionOutcome(true,"已换上"+(skin?Cosmetics.SKIN_NAMES[item]:Cosmetics.FONT_NAMES[item])+"。");
        }
        int kind;
        switch(category){case "food":kind=WorkshopEconomy.FOOD;break;case "goods":kind=WorkshopEconomy.GOODS;break;
            case "materials":kind=WorkshopEconomy.RAW;break;case "tools":kind=WorkshopEconomy.TOOL;break;case "waste":kind=WorkshopEconomy.TRASH;break;
            default:return new GameActionOutcome(false,"这类物品不支持这项操作。");}
        if(item<0||item>=kindCount(kind)||!workshop.unlocked(care,kind,item))return new GameActionOutcome(false,"这件物品不存在或当前成长档位还没解锁。");
        String name=WorkshopEconomy.name(kind,item);int have=workshop.count(care,kind,item);
        if("sell_item".equals(action.kind)||"buy_item".equals(action.kind)){
            boolean buying="buy_item".equals(action.kind);
            if(action.quantity==0&&!buying&&(beforeInventory==null||have!=beforeInventory[kind][item]))
                return new GameActionOutcome(false,"等待回复时库存变了，我先没有卖出，重新告诉我数量吧。");
            int qty=action.quantity==0&&!buying?have:action.quantity;
            if(qty<1||qty>CareModel.MAX_STACK||!buying&&qty>have)return new GameActionOutcome(false,"背包数量不足或数量不合适，没有成交。");
            if(!buying&&kind==WorkshopEconomy.TOOL&&workshop.busy()&&workshop.jobTool()==item&&have-qty<1)return new GameActionOutcome(false,"这件工具正在加工中，至少要留下一件哦。");
            int unit=buying?workshop.buyPrice(kind,item,now):workshop.sellPrice(kind,item,now);
            if(unit<=0)return new GameActionOutcome(false,"这件物品不能进行这项交易。");
            if(buying&&(long)unit*qty>care.coins)return new GameActionOutcome(false,"Tokens 不够，这次没买。");
            if(!buying&&(long)unit*qty+care.coins>CareModel.MAX_TOKEN)return new GameActionOutcome(false,"钱包余额快满了，这次没卖。");
            int wallet=care.coins;
            if(!trade(kind,item,qty,buying,now))return new GameActionOutcome(false,"交易没有成交，可能是库存、价格或容量发生变化，重新核对一下吧。");
            return new GameActionOutcome(true,buying?"已经买好 "+name+" ×"+qty+"，花了 "+tokens(wallet-care.coins)+"。":"已经卖出 "+name+" ×"+qty+"，收到 "+tokens(care.coins-wallet)+"！");
        }
        if(!"use_item".equals(action.kind))return new GameActionOutcome(false,"这项操作暂不支持。");
        if(action.quantity!=1)return new GameActionOutcome(false,"使用物品时一次只能用一件，这次没有消耗。");
        if(have<1)return new GameActionOutcome(false,"背包里已经没有 "+name+" 啦。");
        if(workshop.busy()||physics.resting()||physics.state==DragonPhysics.LIFT||System.currentTimeMillis()<care.moodUntil||pet.sceneActive())
            return new GameActionOutcome(false,"小龙现在还不方便使用物品，稍后再试吧。");
        if(kind==WorkshopEconomy.FOOD){
            if(care.fullness+CareModel.FOOD[item]>100)return new GameActionOutcome(false,"再吃就会撑坏啦，这次没有吃，也没有扣掉食物。");
            feed(item,false);
        }else if(kind==WorkshopEconomy.GOODS){
            useBagStore(item);
        }else if(kind==WorkshopEconomy.TRASH&&WorkshopEconomy.canUseOdd(item)){
            int[] stats=ActivityResult.stats(care);
            if(!workshop.useOdd(care,item))return new GameActionOutcome(false,"这件实验物品没有使用成功。");
            saveCare();recordActivityResult(ActivityResult.interaction("odd_item","used",0,0,kind,item,-1,ActivityResult.changed(stats,care)));
            recordChatEvent("workshop","使用 "+name,WorkshopEconomy.TRASH_DETAILS[item],true);
        }else return new GameActionOutcome(false,"这件物品不能直接使用哦。");
        if(workshop.count(care,kind,item)==have-1)return new GameActionOutcome(true,"已经使用 "+name+" ×1 啦。");
        return new GameActionOutcome(false,"这次没有成功使用物品，背包没有扣除。");
    }
    private void dispatchChat(ChatApi.Config cfg,String envelope,String user,int mode,byte[] jpeg,boolean privateRound){
        final String key=sessionKey(cfg);final long epoch=memoryEpoch;final boolean automatic=mode!=0;final String originalNickname=nickname();
        final long request=++chatRequestSequence;activeChatRequest=request;final ChatBubbleView actionOrigin=!automatic&&!privateRound&&panel instanceof ChatBubbleView?(ChatBubbleView)panel:null;
        final int[][] actionInventoryAtSend=actionOrigin==null?null:actionInventory();
        final ChatMemory working=chatMemory.copy();final boolean visualRound=privateRound&&jpeg!=null;
        chatExecutor.execute(()->{
            VisionEvent visual=null;ChatReply answer=null;String error=null;boolean attemptedSummary=false;
            // Independent raw batch; compact only completed sets of twenty peer summaries.
            java.util.function.BooleanSupplier memoryAllowed=()->key.equals(sessionKey(chatStore.load()))&&epoch==memoryStore.epoch()&&!Thread.currentThread().isInterrupted();
            if(!privateRound||visualRound)
                attemptedSummary=working.compactDue(input->ChatApi.summarize(cfg,input),memoryAllowed);
            try{
                if(!key.equals(sessionKey(chatStore.load()))||epoch!=memoryStore.epoch()||Thread.currentThread().isInterrupted())throw new ChatApi.ApiFailure("API 配置或记忆已变更");
                if((!privateRound||visualRound)&&(working.full()||working.loadFailed))throw new ChatApi.ApiFailure(working.loadFailed?"记忆读取失败：可清空记忆后继续。":"历史整理暂时失败，原文已保留；稍后重试或清空记忆。");
                String withMemory=working.withSummary(envelope);
                org.json.JSONArray history=working.history();
                if(visualRound){
                    String raw=visionReplyTransport.complete(cfg,ChatContext.systemPrompt(),history,withMemory,jpeg);
                    visual=VisionEvent.parse(raw,true);if(visual==null)throw new ChatApi.ApiFailure("视觉模型没有返回事件记录");
                    answer=ChatReply.parse(raw);
                }else answer=chatReplyTransport.complete(cfg,ChatContext.systemPrompt(),history,withMemory);
            }catch(Exception e){error=e.getMessage();if(error==null||error.trim().isEmpty())error="聊天请求失败，请检查网络和 API 设置。";}finally{if(jpeg!=null)java.util.Arrays.fill(jpeg,(byte)0);}
            final ChatReply reply=answer;final VisionEvent observation=visual;final String fail=error;final boolean summarized=attemptedSummary;
            handler.post(()->{
                if(chatDestroyed||activeChatRequest!=request)return;activeChatRequest=0;chatBusy=false;pendingChatUser="";
                // No stale response or memory may be transferred to a new API configuration or resurrected after clearing.
                ChatApi.Config active=chatStore.load();boolean same=active!=null&&key.equals(sessionKey(active))&&epoch==memoryStore.epoch();
                if(!same){ensureChatSession(active);if(panel instanceof ChatBubbleView){ChatBubbleView b=(ChatBubbleView)panel;b.render(chatHistory);b.setBusy(false);b.status("API 配置或记忆已变更");}return;}
                if(summarized){chatMemory=working;persistMemory();}
                if(automatic){
                    if(reply!=null&&prefs.getBoolean("auto_chat_enabled",false)&&visible&&added&&!menu&&!touching&&!physics.resting()&&game==null&&!ChatSettingsActivity.isOpen()){
                        String dialogue=reply.gameActionPresent?"这次没有执行小镇操作，要等你主动告诉我才行。":reply.dialogue;
                        if(chatMemory.append(envelope,"",dialogue,true,System.currentTimeMillis())){persistMemoryAndAcknowledge(envelope);chatHistory=chatMemory.display();}
                        String changes=reply.gameActionPresent?"":ChatEffects.apply(care,reply.delta,mode);saveCare();recordChatEvent("chat","主动对白",changes.isEmpty()?"小龙主动说了一句":changes,false);if(!reply.gameActionPresent)animateChatAction(reply.action);showModelSpeech(dialogue,changes);
                    }
                    if(panel instanceof ChatBubbleView){ChatBubbleView b=(ChatBubbleView)panel;b.setBusy(false);b.render(chatHistory);b.status(memoryStatus());}
                    return;
                }
                String changes="";String grounded=null;String spoken=null;GameActionOutcome outcome=null;int skinBefore=cosmetics.skin,fontBefore=cosmetics.font;
                if(reply!=null){
                    if(reply.gameActionPresent){
                        outcome=privateRound?new GameActionOutcome(false,"这次只解读资料，没有执行小镇操作。"):gameActionResult(reply.gameAction,user,actionOrigin,actionInventoryAtSend);grounded=outcome.receipt;
                        if(!privateRound)recordChatEvent("game_action","小镇指令",grounded,false);
                    }else changes=ChatEffects.apply(care,reply.delta,0);saveCare();
                    spoken=outcome==null||outcome.success?reply.dialogue:grounded;
                    if(visualRound&&!reply.gameActionPresent){
                        if(chatMemory.appendVision(envelope,user,observation,true,System.currentTimeMillis())){persistMemoryAndAcknowledge(envelope);chatHistory=chatMemory.display();}
                    }else if(privateRound){
                        // Private phone-derived answer is visible for this session only, never in persistent/model history.
                        try{chatHistory=chatMemory.display().put(new org.json.JSONObject().put("role","user").put("content","已确认查看本次资料")).put(new org.json.JSONObject().put("role","assistant").put("content",spoken));}catch(org.json.JSONException ignored){}
                    }else if(outcome==null?chatMemory.append(envelope,user,spoken,false,System.currentTimeMillis()):chatMemory.appendGameAction(envelope,user,spoken,reply.gameAction==null?"invalid":reply.gameAction.kind,outcome.success,grounded,System.currentTimeMillis())){persistMemoryAndAcknowledge(envelope);chatHistory=chatMemory.display();}
                    recordChatEvent("chat","发送一条对话",changes.isEmpty()?"小龙已回复":changes,false);if(!reply.gameActionPresent)animateChatAction(reply.action);
                }
                if(grounded!=null&&!privateRound&&panel instanceof ChatBubbleView&&(skinBefore!=cosmetics.skin||fontBefore!=cosmetics.font))showChat(false);
                if(panel instanceof ChatBubbleView){ChatBubbleView b=(ChatBubbleView)panel;b.render(chatHistory);b.setBusy(false);b.status(grounded!=null?grounded+" · "+memoryStatus():changes.isEmpty()?memoryStatus():changes+" · "+memoryStatus());if(reply==null){b.error(fail==null?"API 请求失败":fail);if(!privateRound)b.editor().setText(user);}else if(!reply.gameActionPresent&&!privateRound&&reply.nickname!=null&&originalNickname.equals(nickname())&&Nicknames.mentions(user)){proposeNickname(reply.nickname,b,user);}else if(!reply.gameActionPresent&&!privateRound&&reply.phoneAction!=null&&phoneEnabled()){pendingPhone=reply.phoneAction;pendingPhoneQuestion=user;pendingPhoneDeadline=SystemClock.uptimeMillis()+120000;renderPhoneProposal(b);}}
                else if(grounded!=null&&!privateRound)showModelSpeech(spoken,outcome!=null&&outcome.success?grounded:"");
                else if(reply!=null&&!reply.gameActionPresent&&!privateRound&&reply.nickname!=null&&originalNickname.equals(nickname())&&Nicknames.requested(user))changeNickname(reply.nickname,null);
            });
        });
    }
    private void phoneResult(String result){recordChatEvent("phone","桌面助手","本次操作已处理",false);if(panel instanceof ChatBubbleView)((ChatBubbleView)panel).error(result);else Toast.makeText(this,result,Toast.LENGTH_LONG).show();}
    private void openSystemPermission(String action){clearPanel();startActivity(new Intent(this,MainActivity.class));}
    private void showPhoneToolsSettings(){TownPage page=new TownPage("桌面助手",SETTINGS_BG,"#7592AD",false,this::showSettings);LinearLayout card=page.card;banner(page,4,"桌面助手控制","只执行你确认的操作，不自动读取屏幕内容。","#63839E");Switch enable=new Switch(overlayContext);enable.setText("允许提出桌面操作");enable.setChecked(phoneEnabled());card.addView(enable);enable.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean("phone_tools_enabled",b).apply());Switch observe=new Switch(overlayContext);observe.setText("允许模型知道前台应用名称");observe.setChecked(prefs.getBoolean("phone_observe_enabled",false));card.addView(observe);observe.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean("phone_observe_enabled",b).apply());marginAdd(card,settingTile("当前状态","电量、时间与已授权应用名称","查看",()->{showChat(false);phoneResult(prettyStatus());}),-2,7);marginAdd(card,settingTile("预览屏幕文字","仅当前普通窗口可见控件","预览",()->startRead("read_screen","看看屏幕")),-2,7);marginAdd(card,settingTile("单次截图","预览后才决定发送给模型","预览",()->startRead("screenshot","看看屏幕")),-2,7);marginAdd(card,textLine("Windows 通知中心读取暂不支持；滚动需要目标应用支持 UI Automation；其余能力需单独确认。",12,color(MUTED),false),-2,7);page.open(330,520);}
    private String prettyStatus(){
        try{org.json.JSONObject j=new org.json.JSONObject(PhoneTools.status(this,observeEnabled()));StringBuilder b=new StringBuilder();
            if(j.has("battery_percent"))b.append("电量 ").append(j.optInt("battery_percent")).append("% ").append(j.optBoolean("charging")?"充电中":"");
            b.append(" · ").append(new java.text.SimpleDateFormat("HH:mm",java.util.Locale.getDefault()).format(new java.util.Date()));String app=j.optString("foreground_app");if(!app.isEmpty())b.append(" · ").append(app);return b.toString();
        }catch(Exception e){return "当前状态暂时不可用";}
    }
    private void renderPhoneProposal(ChatBubbleView b){
        PhoneAction a=pendingPhone;if(a==null||SystemClock.uptimeMillis()>pendingPhoneDeadline||!phoneEnabled()){pendingPhone=null;return;}
        String title,detail,confirm="确认";
        switch(a.kind){
            case "open_app":String name=PhoneTools.describeOpen(this,a.target);if(name.isEmpty()){b.error("未找到唯一的应用："+a.target+"，请说出准确的应用名称。");pendingPhone=null;return;}title="打开 "+name;detail="仅匹配精确的开始菜单应用名称。";break;
            case "set_alarm":title=String.format(java.util.Locale.ROOT,"设置 %02d:%02d 闹钟",a.hour,a.minute);detail=a.label+" · 小龙运行期间会提醒。";break;
            case "set_timer":title="设置 "+a.seconds+" 秒计时器";detail=a.label+" · 小龙运行期间会提醒。";break;
            case "status":title="查看电脑状态";detail="读取电量、当前时间和已授权应用名称。";break;
            case "read_notifications":title="查看当前通知";detail="仅本地脱敏预览。确认发送后才共享给模型。";confirm="预览";break;
            case "read_screen":title="读取当前屏幕";detail="仅普通页面的可见节点；先预览再决定是否发送。";confirm="预览";break;
            case "screenshot":title="单次截图";detail="暂时收起小龙，截取普通应用画面，预览后再确认是否发送。";confirm="截取预览";break;
            case "click":title="准备点击 "+a.target;detail="先定位唯一普通按钮，再显示具体确认，不直接执行。";confirm="定位";break;
            case "swipe":title="准备滚动 "+directionName(a.direction);detail="仅在已确认的当前普通应用中尝试滚动。";confirm="定位";break;
            default:pendingPhone=null;return;
        }
        final PhoneAction proposed=a;String question=pendingPhoneQuestion;
        b.offerAction(title,detail,confirm,null,()->{
            if(pendingPhone!=proposed||SystemClock.uptimeMillis()>pendingPhoneDeadline||!phoneEnabled()||!visible||game!=null){pendingPhone=null;return;}
            pendingPhone=null;runPhoneAction(proposed,question);
        },()->pendingPhone=null);
    }
    private String directionName(String d){switch(d){case "up":return "向上";case "down":return "向下";case "left":return "向左";case "right":return "向右";default:return d;}}
    private void runPhoneAction(PhoneAction a,String user){if(!phoneEnabled()||!visible||game!=null)return;switch(a.kind){case "open_app":clearPanel();DesktopMain.desktop.openApp(a.target,true).thenAccept(r->handler.post(()->phoneResult(r.message())));return;case "set_alarm":clearPanel();phoneResult(DesktopMain.desktop.alarm(a.hour,a.minute,a.label,true,()->handler.post(()->say("闹钟响啦！"+a.label))).message());return;case "set_timer":clearPanel();phoneResult(DesktopMain.desktop.timer(a.seconds,a.label,true,()->handler.post(()->say("计时完成啦！"+a.label))).message());return;case "status":phoneResult(prettyStatus());return;case "read_notifications":phoneResult(DesktopMain.desktop.readNotifications().message());return;case "read_screen":case "screenshot":startRead(a.kind,user);return;case "click":case "swipe":prepareGesture(a);return;}}
    private void prepareGesture(PhoneAction a){
        long id=lastExternalId;String process=lastExternalProcess;
        if(id==0){phoneResult("请先打开需要操作的普通应用，再回来确认。");return;}
        clearPanel();
        if(a.kind.equals("swipe")){handler.postDelayed(()->{if(!visible||!phoneEnabled())return;DesktopMain.desktop.scroll(id,a.direction,true).thenAccept(r->handler.post(()->phoneResult(r.message())));},650);return;}
        handler.postDelayed(()->DesktopMain.desktop.prepareButton(id,a.target,true).thenAccept(p->handler.post(()->{
            if(!phoneEnabled()||!visible)return;showChat(false);if(!(panel instanceof ChatBubbleView))return;ChatBubbleView b=(ChatBubbleView)panel;
            if(p.isEmpty()){b.error("无法定位唯一普通按钮，请确认目标窗口仍在前台。");return;}
            var proposal=p.get();b.offerAction("确认执行","在 "+process+" 中点击 "+proposal.target()+"。如果页面改变，本次操作取消。","执行",null,()->{
                clearPanel();handler.postDelayed(()->{if(!visible||!phoneEnabled())return;DesktopMain.desktop.invokeButton(proposal,true).thenAccept(r->handler.post(()->phoneResult(r.message())));},650);
            },()->{});
        })),650);
    }
    private void startRead(String kind,String user){if(!visible||phoneCapture||chatBusy||!phoneEnabled())return;if(kind.equals("read_notifications")){phoneResult(DesktopMain.desktop.readNotifications().message());return;}long id=lastExternalId;clearPanel();phoneCapture=true;if(root!=null){root.setVisibility(View.INVISIBLE);pet.stop();}handler.postDelayed(()->{if(kind.equals("read_screen")){DesktopMain.desktop.readControls(id,true).thenAccept(result->handler.post(()->{restoreAfterCapture();showChat(false);if(result.isPresent())offerTextPreview("screen_nodes",user,String.join("\n",result.get().lines()));else phoneResult("无法读取当前窗口。");}));}else{var shot=DesktopMain.desktop.screenshot(true);restoreAfterCapture();showChat(false);if(shot.isPresent()){Bitmap b=new Bitmap(shot.get());int longest=Math.max(b.getWidth(),b.getHeight());if(longest>768)b=Bitmap.createScaledBitmap(b,Math.max(1,b.getWidth()*768/longest),Math.max(1,b.getHeight()*768/longest),true);offerImagePreview(user,b);}else phoneResult("截图未成功。");}},550);}
    private void restoreAfterCapture(){phoneCapture=false;if(visible&&added&&root!=null){root.setVisibility(View.VISIBLE);if(!physics.resting())pet.start();updateLayout();}}
    private void offerTextPreview(String kind,String user,String content){
        if(!(panel instanceof ChatBubbleView))return;ChatBubbleView bubble=(ChatBubbleView)panel;
        final String data=ChatContext.bounded(content,5000);
        // Exact preview of the limited local text which the user can approve sending.
        long deadline=SystemClock.uptimeMillis()+120000;
        bubble.offerAction("仅本机预览",data,"发送给模型",null,()->{if(SystemClock.uptimeMillis()<=deadline&&visible)sendApprovedContext(user,kind,data,null);},()->{});
    }
    private void offerImagePreview(String user,Bitmap bitmap){
        if(bitmap==null)return;if(!(panel instanceof ChatBubbleView)){bitmap.recycle();return;}
        ChatBubbleView bubble=(ChatBubbleView)panel;long deadline=SystemClock.uptimeMillis()+120000;
        bubble.offerAction("截图仅在本机预览","仅在你确认后发送这一张截图；不保存原图，仅保存非敏感事件摘要到同一聊天记忆，供后续 API 使用。请先检查画面。","发送截图",bitmap,()->{
            if(SystemClock.uptimeMillis()>deadline||!visible){bitmap.recycle();return;}
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.JPEG,78,bytes);bitmap.recycle();
            byte[] jpeg=bytes.toByteArray();if(jpeg.length>500*1024){phoneResult("截图过大，请重试。");return;}sendApprovedContext(user,"screenshot","用户本次已确认发送图像",jpeg);
        },()->{if(!bitmap.isRecycled())bitmap.recycle();});
    }
    private void sendApprovedContext(String user,String kind,String data,byte[] jpeg){
        if(chatBusy||chatDestroyed||!visible){if(jpeg!=null)java.util.Arrays.fill(jpeg,(byte)0);return;}ChatApi.Config cfg=chatStore.load();if(cfg==null){if(jpeg!=null)java.util.Arrays.fill(jpeg,(byte)0);phoneResult("请先配置聊天API。");return;}
        ensureChatSession(cfg);care.digest(System.currentTimeMillis());String snapshot=chatContext.snapshot(care,currentPetState(),apiActivity(),System.currentTimeMillis(),nickname());
        String question=ChatContext.bounded(user,400);if(question.isEmpty())question="请根据本次确认的资料回答。";
        String envelope=phoneEnvelope(ChatContext.userEnvelope(question,snapshot),false,kind,data);
        chatBusy=true;pendingChatUser="已确认共享本次资料";if(panel instanceof ChatBubbleView){ChatBubbleView b=(ChatBubbleView)panel;b.pending(pendingChatUser);b.setBusy(true);}
        dispatchChat(cfg,envelope,"已确认查看资料："+question,0,jpeg,true);
    }
    private void clearPanelState(){
        clearGhost();shopBalance=null;shopLabels=null;workshopProgress=null;marketTicker=null;marketRefresh=null;handler.removeCallbacks(closeSpeech);
        if(mapScene!=null){mapScene.cancelTravel();mapScene=null;}
    }
    private void clearPanel(){
        if(panel instanceof ChatBubbleView){try{android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(imm!=null)imm.hideSoftInputFromWindow(panel.getWindowToken(),0);}catch(RuntimeException ignored){}}
        clearPanelState();currentTownPage=null;townChrome=null;if(!preserveTownQuick&&!quickConsume)quickTownOrigin=null;
        if(panelAdded&&panel!=null)try{wm.removeViewImmediate(panel);}catch(RuntimeException ignored){}
        panelAdded=false;panel=null;panelLayout=null;menu=false;
    }
    private void setPanel(View view,int width,int height,boolean isMenu){
        clearPanel();
        panel=view;panelW=width;panelH=height;menu=isMenu;
        int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if(!menu)flags|=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;else flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        panelLayout=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags,PixelFormat.TRANSLUCENT);
        panelLayout.gravity=Gravity.TOP|Gravity.LEFT;
        // Compact separate bubble. Below Android's default maximum obscuring opacity.
        if(!menu){
            // The fill itself is fully painted; respect Android's click-through
            // opacity threshold rather than making the entire underlying window untouchable.
            float max=1f;
            panelLayout.alpha=max;
        }
        positionPanel();
        try{if(isMenu)wm.addDismissibleView(view,panelLayout,()->dragGhost!=null||game!=null,()->{if(panel==view&&menu&&game==null)clearPanel();});else wm.addView(panel,panelLayout);panelAdded=true;if(isMenu&&!(view instanceof DesktopShell)){view.setAlpha(1);}}catch(RuntimeException ex){clearPanel();}
    }
    private void say(String text){if(quickConsume&&quickTownOrigin!=null){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();returnQuickTown();return;}showComic(text,"");}

    private float uiScale(){
        int percent=AnimationController.clamp(prefs.getInt("desktop_ui_scale",110),80,145);
        float requested=percent/100f;
        if(bounds==null)return requested;
        // Keep readable controls on smaller work areas while preserving user preference.
        return Math.max(.72f,Math.min(requested,Math.min(bounds.width()/620f,bounds.height()/490f)));
    }
    private int uiDp(float v){return Math.round(v*uiScale());}
    private android.graphics.Typeface desktopFont(){
        String platform=System.getProperty("os.name","");String family=platform.startsWith("Windows")?"Microsoft YaHei UI":"Noto Sans CJK SC";
        return android.graphics.Typeface.create(family,android.graphics.Typeface.NORMAL);
    }
    private GradientDrawable uiBg(int color,int corner){
        return bg(color,uiDp(corner));
    }
    private TextView textLine(String text,float size,int color,boolean bold){
        TextView v=new TextView(overlayContext);v.setText(text);v.setTextSize(Math.max(11,(size+1.0f)*uiScale()));v.setTextColor(color);v.setTypeface(bold?PetFonts.cute(overlayContext):desktopFont(),bold?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL);if(bold&&size>=17)v.setFloatingTitle(true);return v;
    }
    private int color(String hex){return Color.parseColor(hex);}
    private GradientDrawable gradient(String a,String b,int corner){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{color(a),color(b)});g.setCornerRadius(uiDp(corner));return g;}
    private void section(LinearLayout card,String text){
        TextView v=textLine(text,11,color("#89749D"),true);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,uiDp(24));p.topMargin=uiDp(9);card.addView(v,p);v.setGravity(Gravity.CENTER_VERTICAL);
    }
    private void statRow(LinearLayout parent,String a,int av,String b,int bv,String hueA,String hueB){
        LinearLayout row=new LinearLayout(overlayContext);row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams la=new LinearLayout.LayoutParams(0,-2,1);la.rightMargin=uiDp(6);
        row.addView(stat(a,av,hueA),la);row.addView(stat(b,bv,hueB),new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=uiDp(6);parent.addView(row,p);
    }
    private View stat(String label,int value,String accent){
        int i=java.util.Arrays.asList(MapHudState.LABELS).indexOf(label);
        int fill=i<0?color(accent):DesktopTownMap.STAT_FILL[i];
        LinearLayout row=new LinearLayout(overlayContext){
            @Override protected void paintComponent(java.awt.Graphics graphics){
                super.paintComponent(graphics);
                java.awt.Graphics2D g=(java.awt.Graphics2D)graphics.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                int w=getWidth(),h=getHeight(),r=uiDp(18);
                g.setColor(new java.awt.Color(0xF2EDF8));g.fillRoundRect(0,0,w,h,r,r);
                g.clipRect(0,0,Math.round(w*CareModel.clamp(value)/100f),h);
                g.setColor(new java.awt.Color(fill));g.fillRoundRect(0,0,w,h,r,r);g.dispose();
            }
        };
        row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(uiDp(9),uiDp(8),uiDp(9),uiDp(8));
        row.addView(textLine(label,12,color("#503D67"),true),new LinearLayout.LayoutParams(0,-2,1));
        row.addView(textLine(value+"/100",11,color("#503D67"),true));return row;
    }
    private void grid(LinearLayout parent,View... views){
        LinearLayout row=horizontal();row.setGravity(Gravity.TOP);
        for(int i=0;i<views.length;i++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i+1<views.length)lp.rightMargin=uiDp(10);row.addView(views[i]==null?new View(overlayContext):views[i],lp);}
        marginAdd(parent,row,-2,10);
    }
    // The home dashboard deliberately contains only status & navigation.
    private static final String INK="#332E3D",MUTED="#736B81";
    private static final String HOME_BG="#F6F4F9",SHOP_BG="#F7F6F3",PLAY_BG="#F8F4FA",DAILY_BG="#F7F5F1",SETTINGS_BG="#F4F6FA",BAG_BG="#F8F5F1";
    private static final String[] DISTRICT_ART={"town_shop.webp","town_bag.webp","town_play.webp","town_daily.webp","town_settings.webp","town_bank.webp","town_workshop.webp","town_lottery.webp","town_casino.webp","town_temple.webp"};
    private static final int[] DISTRICT_TINT={0xfff9fcf6,0xfffffaf7,0xfffcf5ff,0xfffefaf3,0xfff6f5fe,0xfff8f4ff,0xfffcf6ef,0xfffff3ed,0xfff7efff,0xfff4f8f5};
    private int menuWidth(boolean roomy){
        int width=uiDp(roomy?920:810),screen=bounds==null?1280:bounds.width();
        int availableH=(bounds==null?800:bounds.height())-uiDp(12)-menuTrim()-8;
        int fit=Math.round(availableH*TownMapGeometry.ASPECT)+menuSides()+8;
        return Math.min(Math.min(width,Math.max(uiDp(600),fit)),screen-uiDp(12));
    }
    private int menuSides(){return 2*uiDp(18)+2*uiDp(12);}
    private int menuTrim(){return 2*uiDp(18)+uiDp(55)+uiDp(1)+uiDp(9)+uiDp(10);}
    private int menuHeight(int width){
        return Math.min((bounds==null?800:bounds.height())-uiDp(12),
            menuTrim()+8+Math.round((width-menuSides()-8)/TownMapGeometry.ASPECT));
    }
    private void warmMenu(){
        // Capture geometry on the EDT; the loader reads no live Swing controls.
        int width=menuWidth(prefs.getBoolean("desktop_roomy_menu",false))
            -2*uiDp(18)-2*uiDp(24);
        int radius=uiDp(18),cap=uiDp(128),large=uiDp(152);
        TownAssets cache=art();
        Thread loader=new Thread(()->{
            cache.prewarm();
            for(int i=0;i<DISTRICT_ART.length;i++)
                DesktopBanner.prime(cache.image(DISTRICT_ART[i]),width,radius,cap,DISTRICT_TINT[i]);
            DesktopBanner.prime(cache.bankArt(),width,radius,large,0xfff8f4ff);
            DesktopBanner.prime(cache.image("town_workshop.webp"),width,radius,large,0xfffcf6ef);
        },"dragon-illustrations");
        loader.setDaemon(true);loader.setPriority(Thread.MIN_PRIORITY);loader.start();
    }
    private TownAssets art(){if(townAssets==null)townAssets=new TownAssets(overlayContext);return townAssets;}
    private LinearLayout column(){LinearLayout v=new LinearLayout(overlayContext);v.setOrientation(LinearLayout.VERTICAL);v.setClipChildren(false);v.setClipToPadding(false);return v;}
    private LinearLayout horizontal(){LinearLayout v=new LinearLayout(overlayContext);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);v.setClipChildren(false);v.setClipToPadding(false);return v;}
    private GradientDrawable outlined(String fill,String border,int radius){GradientDrawable d=uiBg(color(fill),radius);d.setStroke(uiDp(1),color(border));return d;}
    private void marginAdd(LinearLayout parent,View v,int height,int top){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height<0?height:uiDp(height));lp.topMargin=uiDp(top);parent.addView(v,lp);}
    private void space(LinearLayout parent,int pixels){parent.addView(new View(overlayContext),new LinearLayout.LayoutParams(-1,uiDp(pixels)));}
    private TextView centered(String s,float size,String hue,boolean bold){TextView t=textLine(s,size,color(hue),bold);t.setGravity(Gravity.CENTER);return t;}
    private TextView pill(String s,String fg,String fill){TextView v=centered(s,12,fg,true);v.setPadding(uiDp(8),uiDp(4),uiDp(8),uiDp(4));v.setBackground(uiBg(color(fill),12));return v;}
    private void pressable(View v,Runnable action){
        v.setClickable(true);v.setFocusable(true);
        v.setOnClickListener(view->action.run());
    }
    private ImageView picture(Bitmap bitmap,boolean cover,int radius){
        ImageView v=new ImageView(overlayContext);v.setImageBitmap(bitmap);v.setScaleType(cover?ImageView.ScaleType.CENTER_CROP:ImageView.ScaleType.FIT_CENTER);v.setBackground(uiBg(color("#F2E9F8"),radius));v.setClipToOutline(true);return v;
    }
    private ImageView productIcon(boolean food,int item,int radius){
        ImageView iv=picture(art().product(food,item),false,radius);iv.setBackground(uiBg(color("#FFFDF9"),radius));iv.setContentDescription(food?CareModel.NAME[item]:CareModel.STORE_NAME[item]);return iv;
    }
    private final String[] NAV_LABELS={"小镇地图","百货超市","背包","游乐场","日常","手作工坊","小龙银行","设置","彩票屋","游艺赌场","祈愿寺","小龙之家"};
    private int navActive(String title){
        if(title.contains("彩票"))return 8;
        if(title.contains("赌场"))return 9;
        if(title.contains("寺")||title.contains("祈愿"))return 10;
        if(title.contains("地图"))return 0;
        if(title.contains("之家"))return 11;
        if(title.contains("背包"))return 2;
        if(title.contains("游乐")||title.contains("游戏"))return 3;
        if(title.contains("日常"))return 4;
        if(title.contains("手作")||title.contains("配方")||(title.contains("选择原料")||title.contains("选择工具"))||title.contains("加工"))return 5;
        if(title.contains("银行")||title.contains("存入")||title.contains("赎回")||title.contains("理财"))return 6;
        if(title.contains("设置")||title.contains("助手"))return 7;
        return 1;
    }
    private Runnable navAction(int i){return switch(i){case 0->this::showMenu;case 1->this::showShop;case 2->this::showBag;case 3->this::showPlayground;case 4->this::showDaily;case 5->this::showWorkshop;case 6->this::showBank;case 8->this::showLottery;case 9->this::showCasino;case 10->this::showTemple;case 11->this::showHome;default->this::showSettings;};}
    private TownPage currentTownPage;
    private boolean preserveTownQuick,quickConsume;
    private QuickTownOrigin quickTownOrigin;
    private final class QuickTownOrigin{
        final TownPage page;final int scrollY;
        final TextView balance=shopBalance,ticker=marketTicker,progress=workshopProgress;
        final java.util.Map<String,TextView> labels=shopLabels;
        final Runnable refresh=marketRefresh;final long hour=marketHour;
        QuickTownOrigin(TownPage page){this.page=page;scrollY=page.scroll.getScrollY();}
    }
    private void quickTown(int utility){
        TownPage page=currentTownPage;if(page==null||game!=null||page.gameInterior)return;
        if((utility==1&&page.utility==1)||(utility==2&&page.utility==2)){if(quickTownOrigin!=null)returnQuickTown();return;}
        if(quickTownOrigin==null)quickTownOrigin=new QuickTownOrigin(page);
        if(utility==1)showBag();else showSettings();
    }
    private Runnable utilityBack(Runnable normal){return quickTownOrigin==null?normal:this::returnQuickTown;}
    private void returnQuickTown(){
        QuickTownOrigin old=quickTownOrigin;if(old==null){showMenu();return;}
        quickTownOrigin=null;restoreTownOrigin(old);
    }
    private void restoreTownOrigin(QuickTownOrigin old){
        old.page.open(330,520);
        if(currentTownPage!=old.page)return;
        shopBalance=old.balance;shopLabels=old.labels;marketTicker=old.ticker;marketRefresh=old.refresh;marketHour=old.hour;workshopProgress=old.progress;
        if(shopBalance!=null)shopBalance.setText("✦ "+tokens(care.coins));
        if(shopLabels!=null){TextView bag=shopLabels.get("bagLink");if(bag!=null)bag.setText("背包 "+bagCount());
            for(int i=0;i<care.foodBag.length;i++){TextView t=shopLabels.get("f"+i);if(t!=null)t.setText("×"+care.foodBag[i]);}
            for(int i=0;i<care.storeBag.length;i++){TextView t=shopLabels.get("g"+i);if(t!=null)t.setText("×"+care.storeBag[i]);}}
        if(old.page.shopSync!=null)old.page.shopSync.run();
        old.page.scroll.post(()->old.page.scroll.scrollTo(0,old.scrollY));
    }
    private void useQuickItem(boolean food,int item,boolean force){
        boolean previous=quickConsume;quickConsume=quickTownOrigin!=null;
        try{if(food)feed(item,force);else useBagStore(item);}finally{quickConsume=previous;}
    }
    private ImageView floatingTownIcon(String asset,String label,int action){
        ImageView v=new ImageView(overlayContext);v.setImageBitmap(art().image(asset));v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setPadding(uiDp(3),uiDp(3),uiDp(3),uiDp(3));
        v.setContentDescription(label);pressable(v,()->quickTown(action));return v;
    }

    private DesktopTownMap mapScene;
    private int mapDistrict;
    private boolean fadeFromMap;
    /** Page registration is independent of authored map positions, sprites and road graph. */
    private final java.util.Map<String,Runnable> mapPages=new java.util.HashMap<>();
    private void registerMapPages(){
        if(!mapPages.isEmpty())return;
        mapPages.put("home",this::showHome);mapPages.put("shop",this::showShop);
        mapPages.put("playground",this::showPlayground);mapPages.put("bank",this::showBank);
        mapPages.put("lottery",this::showLottery);mapPages.put("casino",this::showCasino);
        mapPages.put("temple",this::showTemple);mapPages.put("settings",this::showSettings);
        mapPages.put("inventory",this::showBag);
    }
    private String pageKeyForNav(int nav){return switch(nav){case 1->"shop";case 3->"playground";case 6->"bank";case 8->"lottery";case 9->"casino";case 10->"temple";case 4,5,11->"home";default->"";};}
    private void setMapDistrict(int id){
        if(!TownMapGeometry.known(id))return;
        mapDistrict=id;prefs.edit().putInt("map_district",id).apply();
    }
    private void openMapBuilding(int building){
        registerMapPages();
        String key=building==TownMapGeometry.SETTINGS?"settings":building==TownMapGeometry.INVENTORY?"inventory":TownMapGeometry.routeKey(building);
        Runnable target=mapPages.get(key);
        if(target==null){say("这里还在装修呢～");return;}
        fadeFromMap=true;
        try{target.run();}finally{fadeFromMap=false;}
    }
    private MapHudState mapHud(){return MapHudState.capture(care,sleeping,physics.state==DragonPhysics.DIZZY,physics.state==DragonPhysics.SULK||overfed,workshop.busy()||careTask>=0);}
    private TownChrome townChrome;
    private int minimizedTown=-1;
    private void openTownMenu(){
        int target=minimizedTown;minimizedTown=-1;
        if(target>=0)navAction(target).run();else showMenu();
    }
    private void minimizeTown(){
        int target=currentTownPage==null?0:currentTownPage.active;
        clearPanel();minimizedTown=target;
    }
    private void closeTown(){minimizedTown=-1;clearPanel();}
    /** Keep the same peer and work-area anchor across all destinations. */
    private final class TownChrome{
        final DesktopShell outer;final FrameLayout content;final TextView title;
        final DesktopWindowControl backButton;final TownHudStatus compact,details;final ImageView settingIcon,bagIcon;
        DesktopWindowControl back(){
            return new DesktopWindowControl(overlayContext,DesktopWindowControl.BACK,"返回上一页",()->{
                if(currentTownPage!=null)currentTownPage.back.run();
            });
        }
        final float scale;TownChrome(DesktopShell reused){
            scale=uiScale();outer=reused==null?new DesktopShell(overlayContext,uiDp(18)):reused;
            outer.setInset(uiDp(18));outer.removeAllViews();outer.setClipChildren(false);outer.setClipToPadding(false);
            LinearLayout surface=column();surface.setStableSurface(true);surface.setBackground(outlined("#F8F7FA","#DED9E6",20));surface.setClipToOutline(true);outer.addView(surface,new FrameLayout.LayoutParams(-1,-1));
            LinearLayout toolbar=horizontal();toolbar.setStableSurface(true);toolbar.setPadding(uiDp(20),uiDp(8),uiDp(15),uiDp(8));toolbar.setBackground(uiBg(color("#FAF9FC"),0));
            toolbar.addView(new DesktopMark(overlayContext),new LinearLayout.LayoutParams(uiDp(27),uiDp(27)));
            backButton=back();LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(uiDp(37),uiDp(37));bp.leftMargin=uiDp(12);toolbar.addView(backButton,bp);
            title=textLine("",16,color(INK),true);title.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);title.setPadding(uiDp(10),0,0,0);toolbar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            for(DesktopWindowControl ctrl:new DesktopWindowControl[]{
                new DesktopWindowControl(overlayContext,DesktopWindowControl.MINIMIZE,"最小化菜单（保留小龙）",PetService.this::minimizeTown),
                new DesktopWindowControl(overlayContext,DesktopWindowControl.ROOMY,"切换宽敞布局",()->{prefs.edit().putBoolean("desktop_roomy_menu",!prefs.getBoolean("desktop_roomy_menu",false)).apply();if(currentTownPage!=null)navAction(currentTownPage.active).run();}),
                new DesktopWindowControl(overlayContext,DesktopWindowControl.CLOSE,"关闭菜单",PetService.this::closeTown)}){
                LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(uiDp(35),uiDp(34));cp.leftMargin=uiDp(5);toolbar.addView(ctrl,cp);
            }
            surface.addView(toolbar,new LinearLayout.LayoutParams(-1,uiDp(55)));
            View separator=new View(overlayContext);separator.setBackgroundColor(color("#E9E5ED"));surface.addView(separator,new LinearLayout.LayoutParams(-1,uiDp(1)));
            content=new FrameLayout(overlayContext){
                // The full-page viewport and floating status/utility controls
                // overlap. Swing's default optimized drawing assumes siblings
                // never overlap; a dirty opaque scroll child can therefore
                // overwrite the corner controls until their next repaint.
                // Promote descendant dirty rectangles to this compositor so
                // the clipped area is always painted in the real z order.
                @Override public boolean isOptimizedDrawingEnabled(){return false;}
                @Override protected boolean isPaintingOrigin(){return true;}
                @Override public void doLayout(){
                    int w=getWidth(),h=getHeight(),cw=Math.min(uiDp(248),Math.max(1,Math.round(w*.58f))),ch=Math.min(uiDp(70),Math.round(cw*.2823f));
                    adjust(compact,cw,ch,uiDp(5));adjust(details,Math.min(uiDp(290),Math.round(w*.80f)),Math.min(uiDp(158),Math.max(1,h-ch-uiDp(15))),ch+uiDp(7));
                    adjust(settingIcon,Math.min(uiDp(57),Math.round(w*.14f)),Math.min(uiDp(57),Math.round(w*.14f)),0);
                    adjust(bagIcon,Math.min(uiDp(57),Math.round(w*.14f)),Math.min(uiDp(57),Math.round(w*.14f)),0);
                    if(currentTownPage!=null){adjust(currentTownPage.sceneInfo,Math.min(uiDp(245),Math.round(w*.35f)),-2,uiDp(8));adjust(currentTownPage.sceneExtra,Math.min(uiDp(250),Math.round(w*.58f)),-2,0);}
                    super.doLayout();
                }
                private void adjust(View v,int w,int h,int t){if(v!=null&&v.getParent()==this&&v.getLayoutParams() instanceof FrameLayout.LayoutParams p){p.width=w;p.height=h;p.topMargin=t;}}
            };content.setStableSurface(true);surface.addView(content,new LinearLayout.LayoutParams(-1,0,1));
            compact=new TownHudStatus(overlayContext,art(),PetService.this::mapHud,false);
            details=new TownHudStatus(overlayContext,art(),PetService.this::mapHud,true);
            settingIcon=floatingTownIcon(TownMapGeometry.settingsFile(),"打开设置",2);
            bagIcon=floatingTownIcon(TownMapGeometry.backpackFile(),"打开背包",1);
            pressable(compact,()->{details.setVisibility(details.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);content.repaint();});
        }
        void switchTo(TownPage page){
            title.setText(page.title);backButton.setVisibility(page.home?View.GONE:View.VISIBLE);
            boolean townHud=!page.home&&!page.gameInterior;
            content.removeAllViews();details.setVisibility(View.GONE);
            content.addView(page.illustration==null?page.scroll:page.illustration,new FrameLayout.LayoutParams(-1,-1));
            compact.setVisibility(townHud?View.VISIBLE:View.GONE);settingIcon.setVisibility(townHud?View.VISIBLE:View.GONE);bagIcon.setVisibility(townHud?View.VISIBLE:View.GONE);
            if(townHud){
                if(page.illustration!=null&&page.sceneInfo!=null)
                    overlay(page.sceneInfo,uiDp(245),-2,Gravity.TOP|Gravity.LEFT,8,8,0,0);
                if(page.sceneExtra!=null)overlay(page.sceneExtra,uiDp(250),-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,0,0,0,8);
            }
                overlay(details,uiDp(290),uiDp(158),Gravity.TOP|Gravity.RIGHT,0,72,8,0);
                overlay(compact,uiDp(248),uiDp(70),Gravity.TOP|Gravity.RIGHT,0,5,8,0);
                overlay(settingIcon,uiDp(57),uiDp(57),Gravity.BOTTOM|Gravity.LEFT,6,0,0,6);
                overlay(bagIcon,uiDp(57),uiDp(57),Gravity.BOTTOM|Gravity.RIGHT,0,0,6,6);
        }
        private void overlay(View child,int w,int h,int gravity,int l,int t,int r,int b){
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(w,h,gravity);
            p.setMargins(uiDp(l),uiDp(t),uiDp(r),uiDp(b));content.addView(child,p);content.setComponentZOrder(child,0);
        }
    }
    private final class ScenePageColumn extends LinearLayout {
        Bitmap stageWide,stagePortrait;
        final Paint stagePaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        ScenePageColumn(){super(overlayContext);setOrientation(VERTICAL);setClipChildren(false);setClipToPadding(false);setWillNotDraw(false);}
        void stage(String wide,String portrait){stageWide=art().image(wide);stagePortrait=art().image(portrait);invalidate();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            Bitmap b=getWidth()/getResources().getDisplayMetrics().density>=560f?stageWide:stagePortrait;
            if(b==null)b=stageWide!=null?stageWide:stagePortrait;
            if(b==null||getWidth()<1||getHeight()<1)return;
            int iw=b.getWidth(),ih=b.getHeight();
            // Continue the illustrated floor under an aspect-preserving stage. Foreground scene draws over it.
            c.drawBitmap(b,new Rect((int)(iw*.3f),(int)(ih*.65f),(int)(iw*.7f),(int)(ih*.88f)),new RectF(0,0,getWidth(),getHeight()),stagePaint);
            if(getChildCount()>0){
                View panel=getChildAt(0);
                if(panel instanceof LinearLayout){
                    LinearLayout l=(LinearLayout)panel;
                    if(l.getChildCount()>0){
                        View front=l.getChildAt(0);
                        int seam=panel.getY()+front.getY();
                        if(seam>0)c.drawBitmap(b,new Rect(0,0,iw,1),new RectF(0,0,getWidth(),seam+1),stagePaint);
                    }
                }
            }
        }
    }
    private final class TownPage{
        final LinearLayout card;final ScrollView scroll;final int active;final String title;
        final boolean home,topLevel;final Runnable back;final int utility;boolean gameInterior;View illustration,sceneInfo,sceneExtra;String worldScene="",worldSubscene="";Runnable shopSync;
        TownPage(String title,String background,String accent,boolean home,Runnable back){
            this.title=title;this.home=home;this.back=back;active=navActive(title);utility=title.equals("小龙背包")?1:title.contains("设置")?2:0;
            topLevel=title.equals("小龙小镇地图")||title.equals("小龙之家")||title.equals("小龙百货")||title.equals("小龙背包")||title.equals("星光游乐场")||title.equals("小龙的日常")||title.equals("龙龙手作工坊")||title.equals("小龙银行")||title.equals("桌宠设置")||title.equals("小龙彩票屋")||title.equals("星夜游艺赌场")||title.equals("小龙祈愿寺");
            scroll=new ScrollView(overlayContext);scroll.setStableSurface(true);scroll.setBackground(uiBg(color(background),0));scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
            card=new ScenePageColumn();card.setPadding(uiDp(24),uiDp(76),uiDp(24),uiDp(70));scroll.addView(card,new ScrollView.LayoutParams(-1,-2));scroll.setMenuSurface(color(background));
        }
        // Illustrated pages use the whole content viewport; list/details keep their normal margins.
        void withoutTownHud(){gameInterior=true;}
        void fullBleed(){card.setPadding(0,0,0,0);scroll.setFillViewport(true);}
        void addScene(View scene){fullBleed();if(scene instanceof DistrictSceneView||scene instanceof ShopSceneView){illustration=scene;return;}card.addView(scene,new LinearLayout.LayoutParams(-1,-2,1f));}
        void open(int oldWidth,int oldHeight){
            int w=menuWidth(prefs.getBoolean("desktop_roomy_menu",false)),h=menuHeight(w);
            boolean reuse=panelAdded&&panel instanceof DesktopShell&&townChrome!=null&&panel==townChrome.outer;
            if(reuse){
                clearPanelState();
                if(Math.abs(townChrome.scale-uiScale())>.001f)townChrome=new TownChrome(townChrome.outer);
                currentTownPage=this;townChrome.switchTo(this);panelW=w;panelH=h;menu=true;
                positionPanel();wm.relayoutView(panel,panelLayout);
            }else{
                TownChrome chrome=new TownChrome(null);chrome.switchTo(this);boolean old=preserveTownQuick;preserveTownQuick=true;try{setPanel(chrome.outer,w,h,true);}finally{preserveTownQuick=old;}
                if(panelAdded){townChrome=chrome;currentTownPage=this;}
            }
            minimizedTown=-1;
            if(panelAdded&&currentTownPage==this){
                if(!fadeFromMap){String key=pageKeyForNav(active);for(TownMapGeometry.Site site:TownMapGeometry.sites())if(!key.isEmpty()&&key.equals(site.name)){setMapDistrict(site.id);break;}}

            }
        }
    }
    private void artBanner(TownPage page,Bitmap image,String title,String subtitle,String extra,String accent,String tint){
        artBanner(page,image,title,subtitle,extra,accent,color(tint));
    }
    private void artBanner(TownPage page,Bitmap image,String title,String subtitle,String extra,String accent,int tint){
        artBanner(page,image,title,subtitle,extra,accent,tint,false);
    }
    private void artBanner(TownPage page,Bitmap image,String title,String subtitle,String extra,String accent,int tint,boolean adaptiveFullArt){
        LinearLayout copy=column();copy.setPadding(uiDp(20),uiDp(10),uiDp(9),uiDp(10));
        copy.addView(textLine(title,22,color(accent),true));copy.addView(textLine(subtitle,13,color(MUTED),false));
        if(extra!=null&&!extra.isEmpty())marginAdd(copy,textLine(extra,12,color(accent),true),-2,6);
        DesktopBanner banner=new DesktopBanner(overlayContext,image,tint,uiDp(extra==null?128:152),uiDp(18),copy,adaptiveFullArt);
        marginAdd(page.card,banner,-2,0);
    }
    private void banner(TownPage page,int district,String title,String subtitle,String accent){
        artBanner(page,art().image(DISTRICT_ART[district]),title,subtitle,null,accent,DISTRICT_TINT[district]);
    }
    private void groupHeading(LinearLayout card,String title,String sub,String hue){
        LinearLayout row=horizontal();row.setPadding(uiDp(2),uiDp(6),uiDp(2),uiDp(4));
        View dot=new View(overlayContext);dot.setBackground(uiBg(color(hue),3));row.addView(dot,new LinearLayout.LayoutParams(uiDp(5),uiDp(16)));TextView t=textLine("  "+title,15,color(hue),true);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        if(sub!=null)row.addView(textLine(sub,11,color(MUTED),false),new LinearLayout.LayoutParams(-2,-2));marginAdd(card,row,36,8);
    }
    private void pair(LinearLayout parent,View a,View b,int height){
        LinearLayout row=horizontal();row.setGravity(Gravity.TOP);LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,height<0?height:uiDp(height),1);left.rightMargin=uiDp(7);row.addView(a,left);if(b==null)b=new View(overlayContext);row.addView(b,new LinearLayout.LayoutParams(0,height<0?height:uiDp(height),1));marginAdd(parent,row,-2,7);
    }
    private DesktopCardGrid cardGrid(LinearLayout parent,int min,int max){
        DesktopCardGrid grid=new DesktopCardGrid(overlayContext,uiScale(),min,max);
        marginAdd(parent,grid,-2,3);return grid;
    }
    private boolean narrowUI(){return bounds!=null&&bounds.width()/uiScale()<720;}
    private View districtTile(int id,String label,String sub,Runnable action){
        LinearLayout tile=column();tile.setBackground(outlined("#FFFFFF","#E5E0EB",15));tile.setClipToOutline(true);tile.setElevation(uiDp(2));
        ImageView im=picture(art().image(DISTRICT_ART[id]),true,0);tile.addView(im,new LinearLayout.LayoutParams(-1,uiDp(76)));
        LinearLayout cap=horizontal();cap.setOrientation(LinearLayout.VERTICAL);cap.setPadding(uiDp(11),uiDp(8),uiDp(11),uiDp(9));TextView t=textLine(label,14,color(INK),true);cap.addView(t,new LinearLayout.LayoutParams(-1,-2));cap.addView(textLine(sub,11,color(MUTED),false),new LinearLayout.LayoutParams(-1,-2));tile.addView(cap,new LinearLayout.LayoutParams(-1,-2));tile.setPressNavigation(true);pressable(tile,action);tile.setContentDescription(label+"，"+sub);return tile;
    }
    /** Long-press and map navigation share one entry. Map travel swaps only page content. */
    private void showMenu(){
        quickTownOrigin=null;utilityFromHome=false;
        if(physics.ignoring()||physics.resting())return;
        care.digest(System.currentTimeMillis());
        final TownPage page=new TownPage("小龙小镇地图","#F7F3FC","#9870BD",true,this::clearPanel);
        LinearLayout card=page.card;
        card.setPadding(uiDp(12),uiDp(9),uiDp(12),uiDp(10));
        boolean roomy=prefs.getBoolean("desktop_roomy_menu",false);
        int h=menuHeight(menuWidth(roomy))-menuTrim();
        DesktopTownMap view=new DesktopTownMap(overlayContext,art(),mapDistrict,h,PetFonts.cute(overlayContext),building->{
            if(panelAdded&&currentTownPage==page&&mapScene!=null){
                if(TownMapGeometry.known(building))setMapDistrict(building);
                openMapBuilding(building);
            }
        },System::currentTimeMillis,this::mapHud);
        card.addView(view,new LinearLayout.LayoutParams(-1,h));
        page.open(330,610);
        if(panelAdded&&currentTownPage==page)mapScene=view;
        else view.cancelTravel();
    }
    private TextView sceneBadge(String label){TextView v=centered(label,12,"#785D92",true);v.setPadding(uiDp(8),uiDp(5),uiDp(8),uiDp(5));v.setBackground(uiBg(0xeafff7ef,12));return v;}
    private void districtScene(TownPage page,String key,java.util.function.Consumer<String> route,String... greetings){
        page.worldScene=key;DistrictSceneView scene=new DistrictSceneView(overlayContext,art(),key,true,this::mapHud,route,Integer.MAX_VALUE,greetings);
        page.addScene(scene);
        page.card.removeAllViews();
    }
    private boolean utilityFromHome;
    private void showHome(){
        utilityFromHome=false;
        if(physics.ignoring()||physics.resting())return;

        care.digest(System.currentTimeMillis());
        TownPage page=new TownPage("小龙之家",HOME_BG,"#9870BD",false,this::showMenu);
        marginAdd(page.card,centered("✦ "+tokens(care.coins)+"  ·  "+care.tierName()+"  ·  好感 "+care.affection,13,"#8E70AC",true),30,0);
        districtScene(page,"home",id->{switch(id){
            case "daily":showDaily();break;case "workshop":showWorkshop();break;
            case "progress":showHomeProgress();break;case "bag":utilityFromHome=true;showBag();break;case "settings":utilityFromHome=true;showSettings();break;
        }},"欢迎回家～","今天的小窝也暖乎乎！","要不要休息一下？","和我一起做点什么吧！");
        page.open(365,640);
    }
    private void showHomeProgress(){
        if(physics.ignoring()||physics.resting())return;
        care.digest(System.currentTimeMillis());
        TownPage page=new TownPage("小龙之家 · 养成记录",HOME_BG,"#9870BD",false,this::showHome);LinearLayout card=page.card;
        LinearLayout hero=horizontal();hero.setPadding(uiDp(16),uiDp(10),uiDp(18),uiDp(10));hero.setBackground(gradient(TIER_DARK[care.tier],TIER_LIGHT[care.tier],20));hero.setElevation(uiDp(2));
        ImageView avatar=picture(art().appIcon(),false,14);avatar.setBackground(uiBg(0x30FFFFFF,14));hero.addView(avatar,new LinearLayout.LayoutParams(uiDp(77),uiDp(80)));
        LinearLayout identity=column();identity.setPadding(uiDp(16),0,0,0);LinearLayout nameRow=horizontal();nameRow.addView(textLine(Nicknames.display(nickname()),23,Color.WHITE,true),new LinearLayout.LayoutParams(0,-2,1));identity.addView(nameRow);
        if(!nickname().isEmpty())identity.addView(textLine("身份 · GPT小白龙",10,color("#F9EEFF"),false));
        TextView wallet=textLine("✦ "+CareModel.tokenLabel(care.coins)+" Tokens",22,Color.WHITE,true);identity.addView(wallet);
        String mood=care.energy<20?"困困的":care.fullness<12?"肚子饿了":care.cleanliness<35?"该洗澡啦":care.mood>=85?"心情超好":care.mood<35?"有点闷闷的":"精神不错";
        identity.addView(textLine(care.tierName()+"  ·  "+(sleeping?"呼噜…":mood),11,color("#F9EEFF"),false));hero.addView(identity,new LinearLayout.LayoutParams(0,-2,1));LinearLayout overview=horizontal();overview.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams heroLp=new LinearLayout.LayoutParams(0,-2,2.1f);heroLp.rightMargin=uiDp(10);overview.addView(hero,heroLp);
        LinearLayout reward=column();reward.setPadding(uiDp(13),uiDp(12),uiDp(13),uiDp(12));reward.setBackground(outlined("#FFFFFF","#E6E0ED",18));reward.addView(textLine("每日签到",14,color(INK),true));reward.addView(textLine("+3,000 Tokens",19,color("#9B77C5"),true));
        boolean signed=workshop.signedToday(System.currentTimeMillis());TextView claim=pill(signed?"已签到":"领取","#7655A0","#EDE4F8");marginAdd(reward,claim,33,8);
        pressable(claim,()->{int earned=workshop.signIn(care,System.currentTimeMillis());if(earned<=0){Toast.makeText(this,workshop.signedToday(System.currentTimeMillis())?"今天已签到":"钱包已满",Toast.LENGTH_SHORT).show();return;}saveCare();recordActivityResult(ActivityResult.interaction("sign_in","claimed",0,earned,-1,-1,0));recordChatEvent("care","每日签到","领取 "+tokens(earned),false);Toast.makeText(this,"签到成功，+"+tokens(earned),Toast.LENGTH_SHORT).show();setChangedText(wallet,"✦ "+CareModel.tokenLabel(care.coins)+" Tokens");setChangedText(claim,"已签到");});
        overview.addView(reward,new LinearLayout.LayoutParams(0,-2,1));if(narrowUI()){overview.removeView(hero);overview.removeView(reward);marginAdd(card,hero,-2,0);marginAdd(card,reward,-2,8);}else marginAdd(card,overview,-2,0);
        if(care.fullness<8)marginAdd(card,rationTile(),-2,6);
        groupHeading(card,"小龙状态","日常养成","#876CB0");
        grid(card,stat("好感",care.affection,"#C276A3"),stat("健康",care.health,"#579F8A"),stat("饱腹",care.fullness,"#C99B53"),stat("精力",care.energy,"#8B73BF"));
        grid(card,stat("知识",care.knowledge,"#7298C7"),stat("体能",care.fitness,"#A282C5"),stat("心情",care.mood,"#CD8199"),stat("洁净",care.cleanliness,"#68A9B6"));
        if(care.isPlump(System.currentTimeMillis()))marginAdd(card,textLine("圆滚滚 · "+Math.max(1,(care.plumpUntil-System.currentTimeMillis()+999)/1000)+" 秒自然恢复",11,color(MUTED),false),-2,5);
        LinearLayout evolution=horizontal();evolution.setPadding(uiDp(9),uiDp(5),uiDp(8),uiDp(5));evolution.setBackground(outlined("#FFF8E9","#F1E2C6",12));String next=care.tier>=3?"最高阶 · Pro":("进化至 "+CareModel.TIER_NAMES[care.tier+1]);
        LinearLayout evoCopy=column();evoCopy.addView(textLine("✦ "+next,13,color("#9E743F"),true));
        evoCopy.addView(textLine(care.tier>=3?"信赖 "+care.effectiveAffection():care.affection+"/100 好感 · "+care.knowledge+"/100 知识",10,color("#B49670"),false));evolution.addView(evoCopy,new LinearLayout.LayoutParams(0,-2,1));if(care.tier<3){evolution.addView(pill(care.canUpgrade()?"进化 →":"条件 →","#8F6238","#F6E3BF"));pressable(evolution,this::showEvolutionConfirm);}marginAdd(card,evolution,-2,7);
        page.shopSync=()->{setChangedText(wallet,"✦ "+CareModel.tokenLabel(care.coins)+" Tokens");setChangedText(claim,workshop.signedToday(System.currentTimeMillis())?"已签到":"领取");};
        page.open(330,610);
    }
    private void showLottery(){

        if(physics.resting())return;
        TownPage page=new TownPage("小龙彩票屋","#FFF6EF","#CB8E67",false,this::showMenu);
        marginAdd(page.card,centered("✦ "+tokens(care.coins)+"  · 仅限虚拟游戏",12,"#AA7152",true),30,0);
        page.sceneInfo=sceneBadge("仅限虚拟游戏");districtScene(page,"lottery",this::showLotteryMode,"来啦！我把纸票都整理好啦。","纸票别忘了收好！","今天柜台也擦得亮亮的。","等开完奖，记得把票拿给我看看。");
        page.open(365,640);
    }
    private void showLotteryMode(String id){
        TownPage page=new TownPage(id.equals("scratch")?"刮刮卡":id.equals("tickets")?"纸票领取":"双色球","#FFF6EF","#CB8E67",false,this::showLottery);page.worldScene="lottery";page.worldSubscene=id;
        if(id.equals("tickets")){
            page.card.addView(new LotteryTicketPouch(overlayContext,care,workshop,lottery,this::saveCare,this::recordActivityResult,()->{}),new LinearLayout.LayoutParams(-1,-2));
        }else{
            LotteryView view=new LotteryView(overlayContext,care,workshop,lottery,this::saveCare,this::recordActivityResult);
            view.openSceneMode(id.equals("scratch"));page.fullBleed();page.addScene(view);
        }
        page.open(360,610);
    }
    private void showCasino(){

        if(physics.resting())return;
        TownPage page=new TownPage("星夜游艺赌场","#F7F0FC","#9170B8",false,this::showMenu);
        marginAdd(page.card,centered("✦ "+tokens(care.coins)+"  · 仅游戏 Tokens，不兑现",12,"#805DA5",true),30,0);
        page.sceneInfo=sceneBadge("仅游戏 Tokens，不兑现");districtScene(page,"casino",this::showCasinoMode,"哎呀，星星灯都亮啦！","星星都亮起来了～","慢慢玩，量力而行。","今晚的灯真好看呀。");
        page.open(365,640);
    }
    private void showCasinoMode(String id){
        String[] keys={"roulette","dice","blackjack","poker","slots"},labels={"欧洲轮盘","三骰骰宝","二十一点","德州扑克","三轮老虎机"};
        int i=java.util.Arrays.asList(keys).indexOf(id);if(i<0)return;if(casino.mode()==CasinoModel.BLACKJACK)i=2;else if(casino.mode()==CasinoModel.POKER)i=3;
        TownPage page=new TownPage(labels[i],"#F7F0FC","#9170B8",false,this::showCasino);page.worldScene="casino";page.worldSubscene=keys[i];page.withoutTownHud();
        CasinoPanel view=new CasinoPanel(overlayContext,care,casino,this::saveCare,this::recordActivityResult,uiScale());
        view.openSceneMode(i+1);page.fullBleed();ScenePageColumn c=(ScenePageColumn)page.card;
        String[] wide={"roulette_background.png","dice_bg_wide.png","blackjack_bg_wide.png","poker_bg_wide.png","slots_bg_wide.png"};
        String[] portrait={"roulette_background_portrait.png","dice_bg_portrait.png","blackjack_bg_portrait.png","poker_bg_portrait.png","slots_bg_portrait.png"};
        c.stage(wide[i],portrait[i]);page.addScene(view);page.open(360,610);
    }
    private void showTemple(){

        if(physics.resting())return;
        TownPage page=new TownPage("小龙祈愿寺","#F4F8F5","#759F91",false,this::showMenu);
        marginAdd(page.card,centered("今日小故事 · 占卜仅为游戏娱乐",12,"#598A7C",true),30,0);
        districtScene(page,"temple",this::showTempleMode,"今天想算什么呀？","给自己一点温柔的时间。","今日有什么想许的愿呢？","星星和签文都是小故事呀。");
        page.open(365,640);
    }
    private void showTempleMode(String id){
        String[] keys={"daily","slip","bazi","astrology","qimen","tarot"},labels={"今日运势","灵签","四柱八字","西方占星","奇门九宫","塔罗三牌"};
        int i=java.util.Arrays.asList(keys).indexOf(id);if(i<0)return;
        TownPage page=new TownPage(labels[i],"#F4F8F5","#759F91",false,this::showTemple);page.worldScene="temple";page.worldSubscene=keys[i];
        TempleView view=new TempleView(overlayContext,chatStore::load,this::recordActivityResult,uiScale());view.openSceneMode(i);
        page.addScene(view);page.open(360,610);
    }
    private static final String[] ALL_GAME_NAMES={"投篮","跳绳","桌面冰球","飞翔小龙","五子棋","滑雪大冒险","愤怒的小龙","超级马里龙","跳一跳","合成大龙娘","消消龙","龙了个龙","拯救小龙"};
    private View gameTile(int game){
        boolean enabled=care.gameUnlocked(game);String tier=CareModel.TIER_NAMES[CareModel.gameTier(game)];
        String info=enabled?(game==4?"胜场 "+care.bestScores[game]:"最高 "+care.bestScores[game]):"锁 · "+tier;
        DistrictArtCard tile=new DistrictArtCard(overlayContext,art().game(game),ALL_GAME_NAMES[game],info,enabled,uiScale());
        pressable(tile,()->{if(enabled)startGame(game,()->showPlaygroundZone(CareModel.gameTier(game)));else Toast.makeText(this,"进化至 "+tier+" 后解锁",Toast.LENGTH_SHORT).show();});
        tile.setContentDescription(ALL_GAME_NAMES[game]+"，"+(enabled?"最高分 "+care.bestScores[game]:"需要 "+tier));return tile;
    }
    private void showPlayground(){

        care.gameDay(calendarDay());saveCare();
        TownPage page=new TownPage("星光游乐场",PLAY_BG,"#BF77A9",false,this::showMenu);LinearLayout card=page.card;
        LinearLayout reward=horizontal();reward.setPadding(uiDp(9),uiDp(7),uiDp(9),uiDp(7));reward.setBackground(outlined("#FFF0D7","#F5DFC3",13));reward.addView(textLine("✦ 今日游戏奖励",12,color("#B17C45"),true),new LinearLayout.LayoutParams(0,-2,1));reward.addView(textLine(CareModel.tokenLabel(care.gameTokensToday)+"/"+CareModel.tokenLabel(care.dailyGameCap())+" Tokens",11,color("#B17C45"),true));marginAdd(card,reward,-2,8);
        page.sceneInfo=sceneBadge("今日奖励 "+CareModel.tokenLabel(care.gameTokensToday)+"/"+CareModel.tokenLabel(care.dailyGameCap()));districtScene(page,"playground",id->{int tier=java.util.Arrays.asList("free","go","plus","pro").indexOf(id);if(tier>=0)showPlaygroundZone(tier);},"走，看看今天想玩什么～","准备好一起玩了吗？","我刚刚看见那个滑雪小坡啦！","想去哪个游玩区呢？");
        page.open(365,640);
    }
    private void showPlaygroundZone(int tier){
        if(tier<0||tier>3)return;
        String[] groups={"自由乐园","弹跳救援","星光棋盘","冒险天地"};
        TownPage page=new TownPage("游乐场 · "+groups[tier],PLAY_BG,"#BF77A9",false,this::showPlayground);page.worldScene="playground";page.worldSubscene="tier_"+tier;LinearLayout card=page.card;
        LinearLayout reward=horizontal();reward.setPadding(uiDp(9),uiDp(7),uiDp(9),uiDp(7));reward.setBackground(outlined("#FFF0D7","#F5DFC3",13));reward.addView(textLine("✦ 今日游戏奖励",12,color("#B17C45"),true),new LinearLayout.LayoutParams(0,-2,1));reward.addView(textLine(CareModel.tokenLabel(care.gameTokensToday)+"/"+CareModel.tokenLabel(care.dailyGameCap())+" Tokens",11,color("#B17C45"),true));marginAdd(card,reward,-2,8);
        java.util.List<Integer> modes=TownCatalog.games(tier);groupHeading(card,groups[tier],CareModel.TIER_NAMES[tier]+" · "+modes.size()+"款","#C080B1");
        DesktopCardGrid games=cardGrid(card,170,228);
        for(int mode:modes)games.append(gameTile(mode));
        page.open(330,610);
    }
    private View dailyTile(int icon,String label,String desc,String badge,Runnable action){
        Bitmap illustration=art().daily(icon);
        DistrictArtCard tile=new DistrictArtCard(overlayContext,illustration,label,badge,true,uiScale());
        tile.setContentDescription(label+"，"+desc+"，"+badge);
        pressable(tile,action);return tile;
    }
    private void showDaily(){
        TownPage page=new TownPage("小龙的日常",DAILY_BG,"#B28461",false,this::showHome);LinearLayout card=page.card;
        banner(page,3,"小龙的日常","散步、读书、睡个午觉","#A77D51");
        groupHeading(card,"陪伴时光","TODAY","#B58A60");
        DesktopCardGrid daily=cardGrid(card,170,228);
        daily.append(dailyTile(0,"摸摸头","亲切拍拍，柔软的小龙毛","好感",this::pat));
        daily.append(dailyTile(1,"学习","看书、写字、敲电脑","知识",this::read));
        daily.append(dailyTile(2,"散步","闲庭信步，舒展小翅膀","体能",this::stroll));
        daily.append(dailyTile(3,"锻炼","跑步、举哑铃、做操","健康",this::play));
        daily.append(dailyTile(4,"睡个好觉","软乎乎的午觉，渐渐恢复精力","精力",this::nap));
        daily.append(dailyTile(5,"边缘探头","到屏幕边上安静待一会儿","休息",this::hideAtEdge));
        groupHeading(card,"生活记录",null,"#B58A60");
        LinearLayout records=column();records.setPadding(uiDp(11),uiDp(9),uiDp(11),uiDp(9));records.setBackground(outlined("#FFFCF7","#EEDFCC",14));records.addView(textLine("学习 "+care.readMillis/1000+" 秒  ·  散步 "+care.walkMillis/1000+" 秒",12,color(MUTED),false));records.addView(textLine("锻炼 "+care.trainMillis/1000+" 秒  ·  睡眠 "+care.sleepMillis/1000+" 秒",12,color(MUTED),false));marginAdd(card,records,-2,4);
        page.open(330,580);
    }
    void showSettings(){
        TownPage page=new TownPage("桌宠设置",SETTINGS_BG,"#7592AD",false,utilityBack(utilityFromHome?this::showHome:this::showMenu));LinearLayout card=page.card;
        banner(page,4,"桌宠控制中心","调整动作、显示与权限。\n养成数据保存在本机。","#63839E");
        groupHeading(card,"界面与大小","APPEARANCE","#876CB0");
        LinearLayout zoom=column();zoom.setPadding(uiDp(15),uiDp(10),uiDp(15),uiDp(14));zoom.setBackground(outlined("#FFFFFF","#E3DDEA",15));
        int initial=AnimationController.clamp(prefs.getInt("desktop_ui_scale",110),80,145);
        TextView scaling=textLine("界面缩放 · "+initial+"%",15,color(INK),true);zoom.addView(scaling);
        zoom.addView(textLine("调整菜单、图标和文字大小；可设为 80%–145%。",12,color(MUTED),false));
        SeekBar scaleBar=new SeekBar(overlayContext);scaleBar.setMax(65);scaleBar.setProgress(initial-80);marginAdd(zoom,scaleBar,42,4);
        scaleBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean u){scaling.setText("界面缩放 · "+(n+80)+"%");}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        addRow(zoom,"恢复默认",()->{prefs.edit().putInt("desktop_ui_scale",110).apply();showSettings();},"应用缩放",()->{prefs.edit().putInt("desktop_ui_scale",scaleBar.getProgress()+80).apply();showSettings();});
        marginAdd(card,zoom,-2,8);
        LinearLayout opacity=column();opacity.setPadding(uiDp(12),uiDp(10),uiDp(12),uiDp(8));opacity.setBackground(outlined("#FFFFFF","#E3DDEA",14));
        int speechOpacity=ComicBubble.clampDesktopOpacity(prefs.getInt("desktop_bubble_opacity",ComicBubble.DEFAULT_DESKTOP_OPACITY));
        TextView opacityLabel=textLine("桌面气泡背景不透明度 · "+speechOpacity+"%",14,color(INK),true);opacity.addView(opacityLabel);
        opacity.addView(textLine("只影响桌面悬浮气泡，场景和聊天记录保持不透明。",11,color(MUTED),false));
        SeekBar opacityBar=new SeekBar(overlayContext);opacityBar.setMax(100-ComicBubble.MIN_DESKTOP_OPACITY);opacityBar.setProgress(speechOpacity-ComicBubble.MIN_DESKTOP_OPACITY);opacityBar.setContentDescription("桌面气泡背景不透明度");marginAdd(opacity,opacityBar,40,4);
        opacityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){int percent=n+ComicBubble.MIN_DESKTOP_OPACITY;setChangedText(opacityLabel,"桌面气泡背景不透明度 · "+percent+"%");if(user)prefs.edit().putInt("desktop_bubble_opacity",percent).apply();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){prefs.edit().putInt("desktop_bubble_opacity",b.getProgress()+ComicBubble.MIN_DESKTOP_OPACITY).apply();}});
        marginAdd(card,opacity,-2,7);
        groupHeading(card,"桌面物理","DESKTOP","#7896B2");
        Switch windowSense=new Switch(overlayContext);windowSense.setText("允许在窗口边缘活动");windowSense.setChecked(prefs.getBoolean("desktop_surfaces",true));windowSense.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean("desktop_surfaces",b).apply());marginAdd(card,windowSense,-2,7);
        Switch iconSense=new Switch(overlayContext);iconSense.setText("与桌面图标互动");iconSense.setChecked(prefs.getBoolean("desktop_icons",true));iconSense.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean("desktop_icons",b).apply());marginAdd(card,iconSense,-2,7);
        LinearLayout petSize=column();petSize.setPadding(uiDp(15),uiDp(10),uiDp(15),uiDp(13));petSize.setBackground(outlined("#FFFFFF","#E3DDEA",15));
        int currentSize=AnimationController.clamp(prefs.getInt(MainActivity.SIZE,118),80,160);
        TextView petSizeLabel=textLine("小龙大小 · "+currentSize,15,color(INK),true);petSize.addView(petSizeLabel);petSize.addView(textLine("只缩放桌面上的小龙，不影响菜单尺寸。",12,color(MUTED),false));
        SeekBar petSlider=new SeekBar(overlayContext);petSlider.setMax(80);petSlider.setProgress(currentSize-80);marginAdd(petSize,petSlider,40,4);
        petSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){petSizeLabel.setText("小龙大小 · "+(n+80));}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){prefs.edit().putInt(MainActivity.SIZE,b.getProgress()+80).apply();onStartCommand(new Intent(PetService.this,PetService.class).setAction(ACTION_RESIZE),0,0);}});
        marginAdd(card,petSize,-2,8);
        groupHeading(card,"大模型聊天","AI","#9F78C8");
        int apiProvider=chatStore.activeProvider();String apiState=apiProvider>=0?ChatApi.LABELS[apiProvider]:"未配置";
        marginAdd(card,settingTile("API 聊天工坊","双击小龙打开聊天 · 独立 API Key",apiState,this::openChatSettings),-2,7);
        marginAdd(card,settingTile("窗口陪看","指定窗口 · 24 小时随机看 · 自定上限",watching()?"停止陪看":"选择窗口 →",this::toggleWatching),-2,7);
        LinearLayout autoRow=column();autoRow.setPadding(uiDp(11),uiDp(8),uiDp(11),uiDp(8));autoRow.setBackground(outlined("#FFFFFF","#E7D9F2",14));
        LinearLayout autoTop=horizontal();LinearLayout autoCopy=column();autoCopy.addView(textLine("主动聊天气泡",14,color(INK),true));autoCopy.addView(textLine("互动后随机回应，或闲时开口",11,color(MUTED),false));autoTop.addView(autoCopy,new LinearLayout.LayoutParams(0,-2,1));Switch autoSwitch=new Switch(overlayContext);autoSwitch.setChecked(prefs.getBoolean("auto_chat_enabled",false));autoTop.addView(autoSwitch);autoRow.addView(autoTop);
        configureAutoChat();autoChat.currentUsed(System.currentTimeMillis());autoRow.addView(textLine("滚动24小时 "+autoChat.used+" / "+autoChat.limit+" 次 · 冷却 "+autoChat.cooldown/1000+" 秒。频率在聊天工坊可调，可能产生API费用。",11,color(MUTED),false));
        autoSwitch.setOnCheckedChangeListener((v,checked)->{prefs.edit().putBoolean("auto_chat_enabled",checked).apply();autoChat.resetTransient();if(checked)Toast.makeText(this,"已开启本地主动气泡，可随时关闭。",Toast.LENGTH_SHORT).show();});marginAdd(card,autoRow,-2,7);
        marginAdd(card,settingTile("桌面助手","启动应用、闹钟计时器、通知、读屏与点击滑动",phoneEnabled()?"已开启":"设置 →",this::showPhoneToolsSettings),-2,7);
        groupHeading(card,"权限与应用","LOCAL","#7896B2");
        LinearLayout usage=column();usage.setPadding(uiDp(15),uiDp(10),uiDp(15),uiDp(13));usage.setBackground(outlined("#FFFFFF","#E3DDEA",15));Switch usageSwitch=new Switch(overlayContext);usageSwitch.setText("允许 ChatGPT 前台使用时长奖励");usageSwitch.setChecked(UsageReward.allowed(this));usageSwitch.setOnCheckedChangeListener((v,c)->prefs.edit().putBoolean("desktop_usage",c).apply());usage.addView(usageSwitch);usage.addView(textLine("今日 "+CareModel.tokenLabel(care.earnedToday)+" / 60,000 Tokens · 已用 "+care.useMillis/60000+" 分钟",12,color(MUTED),false));marginAdd(card,usage,-2,7);
        marginAdd(card,settingTile("打开 ChatGPT","打开 ChatGPT 网页，不影响桌宠数据","打开 →",()->{clearPanel();openChatGPT(this);}),-2,7);
        groupHeading(card,"桌宠开关",null,"#7896B2");
        marginAdd(card,settingTile("停止桌宠","可随时从应用重新启动","停止",this::stopSelf),-2,7);
        page.open(330,570);
    }
    private View settingTile(String title,String subtitle,String tag,Runnable action){
        LinearLayout row=horizontal();row.setPadding(uiDp(10),uiDp(10),uiDp(9),uiDp(10));row.setBackground(outlined("#FFFFFF","#DDE6F0",14));LinearLayout copy=column();copy.addView(textLine(title,14,color(INK),true));copy.addView(textLine(subtitle,11,color(MUTED),false));row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));row.addView(pill(tag,"#6A86A2","#E7EFF8"));row.setPressNavigation(true);pressable(row,action);return row;
    }
    private static final String[] TIER_DARK={"#7956B3","#477EA8","#9A5BB3","#B1813D"};
    private static final String[] TIER_LIGHT={"#AC8AD4","#8CC6D2","#E49BC5","#E7BC70"};
    private static final String[] EXTRA_GAMES={"愤怒的小龙","超级马里龙","跳一跳","合成大龙娘","消消龙","龙了个龙","拯救小龙"};
    private void showEvolutionConfirm(){
        if(care.tier>=3){showHome();return;}
        final int tier=care.tier;
        LinearLayout card=new LinearLayout(overlayContext);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(uiDp(16),uiDp(16),uiDp(16),uiDp(10));card.setBackground(gradient("#FFF9FF","#EEE4FC",22));
        TextView title=textLine("✦  "+care.tierName()+" → "+CareModel.TIER_NAMES[tier+1],21,color("#6D478C"),true);title.setGravity(Gravity.CENTER);card.addView(title);
        card.addView(textLine("好感 "+care.affection+"/100 · 知识 "+care.knowledge+"/100",15,color("#56436C"),true));
        card.addView(textLine("需要 "+CareModel.tokenLabel(care.upgradeCost())+" Tokens  ·  持有 "+CareModel.tokenLabel(care.coins),13,color("#796689"),false));
        card.addView(textLine("进化后两项重新养成，其余属性保留。新等级解锁商品、小游戏和互动表现。仅限桌宠游戏，不购买真实会员。",13,color("#796689"),false));
        StringBuilder unlocked=new StringBuilder("解锁：");for(int i=6;i<CareModel.GAME_COUNT;i++)if(CareModel.gameTier(i)==tier+1){if(unlocked.length()>3)unlocked.append("、");unlocked.append(EXTRA_GAMES[i-6]);}
        card.addView(textLine(unlocked.toString(),13,color("#8156A1"),true));
        addRow(card,"稍后再说",this::showMenu,care.canUpgrade()?"确认进化":"条件未满足",()->{
            int[] beforeStats=ActivityResult.stats(care);int walletBefore=care.coins;if(care.tier!=tier||!care.upgrade()){say("进化条件还没有全部满足哦。");return;}
            recordActivityResult(ActivityResult.interaction("evolution","upgraded",Math.max(0,walletBefore-care.coins),0,-1,-1,0,ActivityResult.changed(beforeStats,care)));
            recordChatEvent("evolution","进化至 "+care.tierName(),"解锁新等级",true);saveCare();wakeSleep(false);cancelCareTask();pet.react(4,PetView.SPARKLE,1);
            int next=care.tier;
            EvolutionView ritual=new EvolutionView(overlayContext,tier,next,()->{if(panel instanceof EvolutionView){clearPanel();say("进化成功！"+care.tierName()+" 小龙登场～");}});
            setPanel(ritual,uiDp(300),uiDp(360),true);
        });setPanel(card,uiDp(310),uiDp(280),true);
    }
    private String workshopLastResult="";
    private String durationLabel(long ms){long sec=Math.max(0,(ms+999)/1000);if(sec>=3600)return (sec/3600)+"时"+((sec%3600)/60)+"分";if(sec>=60)return (sec/60)+"分"+(sec%60)+"秒";return sec+"秒";}
    private void updateWorkshop(long now,long elapsed,boolean stable){
        pet.setWorkshop(workshop.busy(),physics.side<0);
        if(!workshop.busy()){nextWorkshopRemark=0;return;}
        if(!menu&&!touching&&!dragged&&!sleeping&&!physics.resting()&&careTask<0&&physics.state==DragonPhysics.IDLE&&stable){
            edgeNapPending=false;idleRetreatAt=0;pet.cancelAction();physics.hide(physics.x<maxX()/2?-1:1);
        }
        boolean working=physics.state==DragonPhysics.PEEK&&!touching&&!dragged&&!sleeping&&!phoneCapture&&!ChatSettingsActivity.isOpen();
        if(!working)return;
        int kind=workshop.jobKind(),id=workshop.jobId(),qty=workshop.batchQty();
        int event=workshop.tick(care,elapsed);
        if(event!=0){
            workshopLastResult=(kind==WorkshopEconomy.TRASH&&id==0?"呜，做出来一坨垃圾！":"加工完成 · "+WorkshopEconomy.name(kind,id))+" ×"+qty;
            recordActivityResult(ActivityResult.interaction("workshop",kind==WorkshopEconomy.TRASH&&id==0?"waste":"crafted",0,0,kind,id,qty));recordChatEvent("workshop","加工完成",workshopLastResult,true);saveCare();pet.setWorkshop(false,physics.side<0);lastInteraction=now;nextIdle=now+12000;nextWander=now+15000;
            if(physics.state==DragonPhysics.PEEK){physics.peekTalked=true;physics.tapPeek(maxX(),maxY());}
            if(workshopProgress!=null&&currentTownPage!=null&&currentTownPage.shopSync!=null)currentTownPage.shopSync.run();else if(!menu&&!touching)say(workshopLastResult+" · 已放进背包。");
            return;
        }
        if(workshopProgress!=null&&now-lastWorkshopUi>=750){lastWorkshopUi=now;setChangedText(workshopProgress,workshopStatus());}
        if(nextWorkshopRemark==0)nextWorkshopRemark=now+16000+rng.nextInt(18000);
        if(now>=nextWorkshopRemark&&workshop.remainingMs()>6000&&!menu&&panel==null&&!chatBusy){
            nextWorkshopRemark=now+20000+rng.nextInt(26000);
            say(lines.pick("craft_work","嘿咻，再仔细加工一下！","唔，这个配方到底会变成什么呢？","小龙认真做手工呢，爪爪好忙！","呼，批量加工还真需要点耐心。"));
        }
    }
    private String workshopStatus(){
        long total=workshop.totalMs(),remain=workshop.remainingMs();
        int progress=total>0?(int)Math.min(100,Math.max(0,100L*(total-remain)/total)):0;
        return ("加工中 · 成品 ×"+workshop.batchQty()+"\n已扣材料："+craftMaterialSummary(new int[]{workshop.jobA(),workshop.jobB(),workshop.jobC()},workshop.jobUnitsPerSlot()*workshop.batchQty(),false))+"\n"+(workshop.jobTool()>=0?"工具："+WorkshopEconomy.TOOL_NAME[workshop.jobTool()]+" · ":"")+progress+"% · 剩余 "+durationLabel(remain);
    }
    private void beginWorkshop(){
        edgeNapPending=false;wakeSleep(false);cancelCareTask();idleRetreatAt=0;lastInteraction=SystemClock.uptimeMillis();nextWorkshopRemark=0;workshopLastResult="";clearPanel();pet.cancelAction();
        if(physics.state!=DragonPhysics.PEEK)physics.hide(physics.x<maxX()/2?-1:1);pet.setWorkshop(true,physics.side<0);
        saveCare();recordChatEvent("workshop","开始加工","预计用时 "+durationLabel(workshop.totalMs()),true);
        say("开工啦！小龙去屏幕边缘做手工～");
    }
    private void showWorkshop(){
        if(physics.resting())return;
        care.digest(System.currentTimeMillis());
        TownPage page=new TownPage("龙龙手作工坊","#F9F3EB","#A98162",false,this::showHome);LinearLayout card=page.card;
        artBanner(page,art().image("town_workshop.webp"),"龙龙的手作工坊","加工原料，解锁新配方",null,"#876552","#FCF6EF");
        TextView summary=textLine("",12,color("#876552"),true);marginAdd(card,summary,-2,6);
        TextView last=textLine("",13,color("#619174"),true);marginAdd(card,last,-2,6);
        LinearLayout signSlot=column(),rationSlot=column(),workArea=column();
        marginAdd(card,signSlot,-2,7);marginAdd(card,rationSlot,-2,6);marginAdd(card,workArea,-2,0);
        final TextView[] activeProgress={null},forecastRef={null};final Runnable[] refreshHeader={null};
        refreshHeader[0]=()->{
            setChangedText(summary,tokens(care.coins)+"   饱食 "+care.fullness+"   体能 "+care.fitness);
            setChangedText(last,workshopLastResult);setShown(last,!workshopLastResult.isEmpty());
            signSlot.removeAllViews();View sign=dailySignInTile(refreshHeader[0]);sign.setPressNavigation(false);
            signSlot.addView(sign,new LinearLayout.LayoutParams(-1,-2));
            rationSlot.removeAllViews();rationSlot.addView(rationTile(),new LinearLayout.LayoutParams(-1,-2));
            if(forecastRef[0]!=null)setChangedText(forecastRef[0],craftForecast());
        };
        // The workshop's own subtree changes after a job completes; the mounted shell,
        // scroll container, artwork and HUD remain the same. Also refresh on utility return.
        Runnable refresh=()->{
            refreshHeader[0].run();workArea.removeAllViews();forecastRef[0]=null;
            activeProgress[0]=buildWorkshopBody(workArea,forecastRef);
            if(currentTownPage==page&&panelAdded){
                workshopProgress=activeProgress[0];page.card.requestLayout();page.scroll.requestLayout();page.scroll.doLayout();page.scroll.repaint();
            }
        };
        page.shopSync=refresh;refresh.run();page.open(330,610);workshopProgress=activeProgress[0];
    }
    private TextView buildWorkshopBody(LinearLayout card,TextView[] forecastRef){
        if(workshop.busy()){
            groupHeading(card,"正在工作",null,"#B18B66");
            LinearLayout progress=column();progress.setPadding(uiDp(12),uiDp(12),uiDp(12),uiDp(10));progress.setBackground(outlined("#FFFFFF","#EFDDCB",15));
            TextView label=textLine(workshopStatus(),16,color(INK),true);progress.addView(label);
            progress.addView(textLine("小龙在边缘加工。锁屏、停止桌宠或玩游戏会暂停，完成后成品自动进入背包。",12,color(MUTED),false));marginAdd(card,progress,-2,6);
            addRow(card,"收起继续",this::clearPanel,"取消加工",this::showCancelWorkshop);
            marginAdd(card,settingTile("去交易所","查看成品的当前出售价格","出售",this::showSellMarket),-2,6);
            return label;
        }
        groupHeading(card,"配方实验台","一格一件 · 可重复选材料 · 工具可留空","#B18B66");
        LinearLayout combine=column();combine.setGravity(Gravity.CENTER_HORIZONTAL);combine.setPadding(uiDp(4),uiDp(5),uiDp(4),uiDp(5));combine.setBackground(outlined("#F3E9DA","#E5D2BC",18));
        LinearLayout workRow=horizontal();workRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams leftSlot=new LinearLayout.LayoutParams(0,-2,1);leftSlot.rightMargin=uiDp(5);
        workRow.addView(craftSlot(craftMaterials[0],0),leftSlot);
        workRow.addView(craftSlot(craftTool,-1),new LinearLayout.LayoutParams(0,-2,1.45f));
        LinearLayout.LayoutParams rightSlot=new LinearLayout.LayoutParams(0,-2,1);rightSlot.leftMargin=uiDp(5);
        workRow.addView(craftSlot(craftMaterials[1],1),rightSlot);
        combine.addView(workRow,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams lowerSlot=new LinearLayout.LayoutParams(uiDp(92),-2);lowerSlot.topMargin=uiDp(6);lowerSlot.gravity=Gravity.CENTER_HORIZONTAL;
        combine.addView(craftSlot(craftMaterials[2],2),lowerSlot);marginAdd(card,combine,-2,5);
        TextView batchLabel=textLine("批量加工 ×"+craftQty,14,color(INK),true);marginAdd(card,batchLabel,-2,10);
        TextView forecast=textLine(craftForecast(),12,color("#927A67"),false);marginAdd(card,forecast,-2,4);forecastRef[0]=forecast;
        SeekBar batch=new SeekBar(overlayContext);batch.setMax(WorkshopEconomy.MAX_BATCH-1);batch.setProgress(craftQty-1);
        batch.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean user){craftQty=v+1;batchLabel.setText("批量加工 ×"+craftQty);forecast.setText(craftForecast());}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        marginAdd(card,batch,37,0);
        TextView start=pill("开始加工 · 探索组合","#815E99","#EADBF2");marginAdd(card,start,40,6);pressable(start,()->startCraft());
        card.addView(textLine("每批按已选材料格逐件扣料，重复材料放在不同格；批量只把数量乘以批数。工具不扣库存。未知组合或错用工具会做出废料；废料也能继续实验，或许能发现奇怪彩蛋。持续加工超过1分钟后逐渐消耗健康与心情。",11,color(MUTED),false));
        marginAdd(card,settingTile("配方图鉴","已发现 "+workshop.discoveredCount()+" / "+WorkshopEconomy.recipeCount(),"查看",this::showRecipeBook),-2,8);
        marginAdd(card,settingTile("原料与工具","买原料、准备可重复使用的工具","选购",this::showSupplyMarket),-2,6);
        return null;
    }
    private View craftSlot(int id,int pos){
        boolean tool=pos<0;int side=tool?72:47;
        LinearLayout slot=column();slot.setGravity(Gravity.CENTER_HORIZONTAL);slot.setPadding(uiDp(4),uiDp(tool?10:6),uiDp(4),uiDp(tool?10:6));
        slot.setBackground(outlined(tool?"#FFF4E3":"#FFFCF7",tool?"#D5B790":"#E9D8C5",tool?18:14));
        String title=tool?"可复用工具":"材料 "+(char)('A'+pos);
        slot.addView(centered(title,tool?13:11,"#9C7F62",true));
        if(id>=0){
            int kind=tool?WorkshopEconomy.TOOL:WorkshopEconomy.materialKind(id),item=tool?id:WorkshopEconomy.materialItem(id);
            slot.addView(marketIcon(kind,item,side),new LinearLayout.LayoutParams(uiDp(side),uiDp(side)));
            slot.addView(centered(WorkshopEconomy.name(kind,item),tool?13:11,INK,true));
            slot.addView(centered(tool?"不消耗 · 库存 "+workshop.count(care,kind,item):"每批 1 件 · 库存 "+workshop.count(care,kind,item),10,MUTED,false));
        }else{
            slot.addView(centered("＋",tool?36:25,"#BDAAC6",true),new LinearLayout.LayoutParams(-1,uiDp(side)));
            slot.addView(centered(tool?"可留空 · 不消耗":"一格放一件",10,MUTED,false));
        }
        slot.setContentDescription(title+"，"+(id>=0?(tool?WorkshopEconomy.TOOL_NAME[id]:WorkshopEconomy.materialName(id)):"未选择"));
        pressable(slot,()->showRawPicker(pos));return slot;
    }
    // One item per occupied slot, multiplied only by batch count.
    private String craftMaterialSummary(int[] materials,int perSlot,boolean showStock){
        java.util.LinkedHashMap<Integer,Integer> needed=new java.util.LinkedHashMap<>();
        for(int m:materials)if(m>=0&&m<WorkshopEconomy.MATERIAL_COUNT)needed.put(m,(needed.containsKey(m)?needed.get(m):0)+perSlot);
        StringBuilder out=new StringBuilder();
        for(java.util.Map.Entry<Integer,Integer> e:needed.entrySet()){
            if(out.length()>0)out.append("、");
            int m=e.getKey(),n=e.getValue(),have=workshop.materialCount(care,m);
            out.append(WorkshopEconomy.materialName(m)).append(" ×").append(n);
            if(showStock)out.append("（库存 ").append(have).append(have<n?" · 缺 "+(n-have):"").append("）");
        }
        return out.toString();
    }
    private String craftForecast(){
        int[] time=workshop.forecast(care,craftMaterials,craftTool,craftQty);
        if(time[0]==0)return "至少放入一件材料；工具可以留空。";
        int fee=workshop.processingFee(care,craftMaterials,craftTool,craftQty);
        Integer estimate=workshop.knownGrossMargin(care,craftMaterials,craftTool,craftQty,System.currentTimeMillis());
        return "本次共用材料："+craftMaterialSummary(craftMaterials,craftQty,true)+"\n工时 "+durationLabel(time[0]*1000L)+" · 饱腹 −"+time[1]+" · 体能 −"+time[2]+(craftTool>=0?"\n工具："+WorkshopEconomy.TOOL_NAME[craftTool]+"（可复用）"+(workshop.count(care,WorkshopEconomy.TOOL,craftTool)<1?" · 库存不足":""):"")+(fee>0?"\n加工耗材费 "+tokens(fee)+(care.coins<fee?" · 余额不足":""):"")
               +(estimate==null?"":"\n当前行情估算毛利 "+(estimate>=0?"+":"−")+tokens(Math.abs(estimate))+"（未计属性恢复）");
    }
    private void showRawPicker(int slot){
        boolean tool=slot<0;
        TownPage page=new TownPage(tool?"选择工具":"选择原料 "+(char)('A'+slot),SHOP_BG,"#B18B66",false,this::showWorkshop);LinearLayout card=page.card;
        marginAdd(card,settingTile(tool?"不用工具":"清空该材料位","允许空位 · 点击移除当前选择","留空",()->{if(tool)craftTool=-1;else craftMaterials[slot]=-1;showWorkshop();}),-2,6);
        int n=tool?WorkshopEconomy.TOOL_NAME.length:WorkshopEconomy.MATERIAL_COUNT;
        DesktopCardGrid materials=cardGrid(card,165,210);
        for(int i=0;i<n;i++)materials.append(rawPickTile(i,slot));
        marginAdd(card,settingTile("原料货架","原料或工具不够？先选购一点","购买",this::showSupplyMarket),-2,7);page.open(330,570);
    }
    private View rawPickTile(int i,int slot){
        boolean tool=slot<0;
        int kind=tool?WorkshopEconomy.TOOL:WorkshopEconomy.materialKind(i),item=tool?i:WorkshopEconomy.materialItem(i);
        LinearLayout tile=column();tile.setGravity(Gravity.CENTER_HORIZONTAL);tile.setPadding(uiDp(3),uiDp(5),uiDp(3),uiDp(5));int have=workshop.count(care,kind,item),other=0;
        if(!tool)for(int pos=0;pos<craftMaterials.length;pos++)if(pos!=slot&&craftMaterials[pos]==i)other++;
        boolean usable=workshop.unlocked(care,kind,item)&&have>other;
        tile.addView(marketIcon(kind,item,62),new LinearLayout.LayoutParams(uiDp(66),uiDp(62)));
        tile.addView(centered(WorkshopEconomy.name(kind,item),14,INK,true));
        tile.addView(centered("库存 "+have+(tool?" · 不消耗":" · 其他格 "+other),10,MUTED,false));
        tile.addView(centered(CareModel.TIER_NAMES[WorkshopEconomy.tier(kind,item)],10,MUTED,false));
        if(!tool&&usable&&have<(other+1)*craftQty)tile.addView(centered("当前批量库存不足",10,"#A84F49",false));
        tile.setAlpha(usable?1f:.5f);
        if(usable)pressable(tile,()->{if(tool)craftTool=i;else craftMaterials[slot]=i;showWorkshop();});return tile;
    }
    private void startCraft(){
        care.digest(System.currentTimeMillis());int[] beforeStats=ActivityResult.stats(care);int beforeCoins=care.coins;int result=workshop.start(care,craftMaterials,craftTool,craftQty);
        if(result==1){recordActivityResult(ActivityResult.interaction("workshop","started",Math.max(0,beforeCoins-care.coins),0,-1,-1,0,ActivityResult.changed(beforeStats,care)));beginWorkshop();return;}
        Toast.makeText(this,result==-1?"请选择至少一份真实材料":result==-2?"所选原料、工具库存不足或成品格已满":result==-3?"饱腹或体能不够；可以先吃饭、散步或锻炼":result==-5?"Tokens 不够支付本次加工耗材":"正在加工，请先完成当前任务",Toast.LENGTH_LONG).show();
    }
    private void showCancelWorkshop(){
        TownPage page=new TownPage("取消当前任务？",DAILY_BG,"#AE8062",false,this::showWorkshop);LinearLayout card=page.card;
        card.addView(textLine("取消后，已经消耗的原料、体能、饱腹与时间不会退还，其他已扣消耗也不会返还。",14,color(INK),false));
        addRow(card,"继续加工",this::showWorkshop,"确认取消",()->{if(workshop.cancel(care)){saveCare();pet.setWorkshop(false,physics.side<0);workshopLastResult="已取消本次加工";if(physics.state==DragonPhysics.PEEK){physics.peekTalked=true;physics.tapPeek(maxX(),maxY());}}showWorkshop();});page.open(300,230);
    }
    private void showRecipeBook(){
        TownPage page=new TownPage("手作配方图鉴","#F8F1E7","#AA8C76",false,this::showWorkshop);LinearLayout card=page.card;
        card.addView(textLine("发现 "+workshop.discoveredCount()+" / "+WorkshopEconomy.recipeCount()+" · 成功完成加工后才解锁",15,color(INK),true));
        for(int tier=0;tier<4;tier++){groupHeading(card,CareModel.TIER_NAMES[tier]+" 配方",null,"#B18B66");for(int i=0;i<WorkshopEconomy.recipeCount();i++){
            WorkshopEconomy.Recipe r=WorkshopEconomy.recipeAt(i);if(r.tier!=tier)continue;boolean known=workshop.discovered(i);
            LinearLayout row=horizontal();row.setPadding(uiDp(7),uiDp(6),uiDp(7),uiDp(6));row.setBackground(outlined("#FFFCF7","#ECE1D4",12));
            if(known)row.addView(marketIcon(r.kind,r.id,52),new LinearLayout.LayoutParams(uiDp(54),uiDp(54)));else row.addView(centered("?",27,"#BAA6BB",true),new LinearLayout.LayoutParams(uiDp(54),uiDp(54)));
            LinearLayout copy=column();copy.setPadding(uiDp(6),0,0,0);copy.addView(textLine(known?WorkshopEconomy.name(r.kind,r.id):"未发现的配方",14,color(INK),true));copy.addView(textLine(known?craftMaterialSummary(new int[]{r.a,r.b,r.c},1,false)+(r.tool>=0?" · 工具："+WorkshopEconomy.TOOL_NAME[r.tool]:" · 无工具"):"等待一次成功的实验……",11,color(MUTED),false));row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));if(known)pressable(row,()->{craftMaterials[0]=r.a;craftMaterials[1]=r.b;craftMaterials[2]=r.c;craftTool=r.tool;craftQty=1;showWorkshop();});marginAdd(card,row,-2,7);
        }}
        page.open(330,610);
    }
    private View bankProductTile(int product){
        BankModel.Product p=BankModel.PRODUCTS[product];String rate=BankModel.percent(p.rateBps);
        String sub=p.risky?p.termMinutes/60+"h · 期望 "+BankModel.percent(BankModel.expectedBps(product))+" · 可亏损":p.termMinutes==0?"每小时 "+rate+" · 随取":"固定 "+rate+" · "+p.termMinutes/60+"小时";
        int index=product>=BankModel.FIRST_PRODUCT?product-BankModel.FIRST_PRODUCT:7;
        DistrictArtCard tile=new DistrictArtCard(overlayContext,art().bankProduct(index),p.name,sub,true,uiScale());
        tile.setContentDescription(p.name+"，"+p.detail+"，存入 Tokens");pressable(tile,()->showBankDeposit(product));return tile;
    }
    private void showBank(){

        if(physics.resting())return;
        int prior=bank.defaults();bank.observe(System.currentTimeMillis());if(prior!=bank.defaults())saveCare();
        TownPage page=new TownPage("小龙银行","#F4F4FC","#8973AD",false,this::showMenu);
        marginAdd(page.card,centered("钱包 "+tokens(care.coins)+"  ·  本金 "+tokens(bank.principalTotal()),12,"#785DA1",true),30,0);
        page.sceneInfo=sceneBadge("本金 "+tokens(bank.principalTotal()));districtScene(page,"bank",this::showBankSection,"嘘，账本已经准备好啦。","今天也来看看账本吧。","我把账本翻出来给你看。","这一页是存款，那一页是借款。慢慢看嘛。");
        page.open(365,640);
    }
    private void showBankSection(String id){
        if(physics.resting())return;
        int prior=bank.defaults();bank.observe(System.currentTimeMillis());if(prior!=bank.defaults())saveCare();
        String title=id.equals("products")?"理财产品":id.equals("loans")?"抵押贷款":"我的持有";
        TownPage page=new TownPage("小龙银行 · "+title,"#F4F4FC","#8973AD",false,this::showBank);page.worldScene="bank";page.worldSubscene=id;LinearLayout card=page.card;
        artBanner(page,art().bankArt(),"小龙银行","钱包 "+tokens(care.coins)+" · 本金 "+tokens(bank.principalTotal()),"仅限游戏币，无真实交易","#785DA1","#F8F4FF");
        if(id.equals("loans")){showBankLoans(card);}
        else if(id.equals("products")){
        groupHeading(card,"理财产品","基准 8% / 8h","#9877B8");
        marginAdd(card,textLine("基准为8小时有效收益率。短期到期可自行续存，不自动复利；风险产品期望并非保证收益。",12,color(MUTED),false),-2,5);
        DesktopCardGrid products=cardGrid(card,170,228);
        for(int i=BankModel.FIRST_PRODUCT;i<BankModel.PRODUCTS.length;i++)products.append(bankProductTile(i));
        }else{
        groupHeading(card,"我的持有",bank.positions().size()+" 笔","#9877B8");
        java.util.List<BankModel.Position> positions=bank.positions();
        if(positions.isEmpty())marginAdd(card,centered("还没有存款，随时可以来小龙银行。",12,MUTED,false),45,3);
        for(BankModel.Position pos:positions){
            LinearLayout row=column();row.setPadding(uiDp(11),uiDp(9),uiDp(11),uiDp(9));row.setBackground(outlined("#FFFFFF","#E7DDF3",15));
            row.addView(textLine(BankModel.positionName(pos.product)+" · 本金 "+tokens(pos.principal),14,color(INK),true));
            TextView quote=textLine(bankPositionText(pos),12,color(MUTED),false);marginAdd(row,quote,-2,4);
            TextView withdraw=pill("取出 / 查看结算","#78599C","#EBDDFA");marginAdd(row,withdraw,32,4);pressable(withdraw,()->showBankWithdraw(pos.id));marginAdd(card,row,-2,7);
            Runnable refresh=new Runnable(){public void run(){if(currentTownPage!=page||!panelAdded)return;quote.setText(bankPositionText(pos));handler.postDelayed(this,1000);}};handler.postDelayed(refresh,1100);
        }
        }
        page.open(350,610);
    }
    private String bankPositionText(BankModel.Position pos){
        BankModel.Quote q=bank.quote(pos.id,System.currentTimeMillis());if(q==null)return "已结清";
        String time=q.mature?(BankModel.PRODUCTS[pos.product].termMinutes==0?"即时可取":"已到期"):"距到期 "+durationLabel(q.remainingMs);
        return time+" · 可取 "+tokens(q.payout)+(q.fee>0?"（手续费 "+tokens(q.fee)+"）":" · 净收益 "+(q.profit>=0?"+":"")+CareModel.tokenLabel(q.profit)+" Tokens");
    }
    private void showBankDeposit(int product){
        if(!BankModel.offeredProduct(product))return;
        TownPage page=new TownPage("存入虚拟 Tokens","#F4F4FC","#8973AD",false,()->showBankSection("products"));LinearLayout card=page.card;BankModel.Product p=BankModel.PRODUCTS[product];
        card.addView(textLine(p.name,19,color(INK),true));marginAdd(card,textLine(p.detail,13,color(MUTED),false),-2,6);marginAdd(card,textLine("钱包余额 "+tokens(care.coins)+" · 每笔最少500 Tokens",13,color(INK),true),-2,6);
        int max=Math.min(BankModel.MAX_DEPOSIT,Math.min(care.coins,BankModel.MAX_TOTAL_DEPOSIT-bank.principalTotal()));
        if(max<BankModel.MIN_DEPOSIT){marginAdd(card,centered("余额或持仓额度不足，暂时不能存入。",13,MUTED,false),48,8);page.open(300,270);return;}
        final int steps=max/100;final int[] amount={Math.min(steps,10)*100};
        TextView number=centered(tokens(amount[0]),24,"#78599C",true);marginAdd(card,number,48,7);
        SeekBar slider=new SeekBar(overlayContext);slider.setMax(Math.max(0,steps-5));slider.setProgress(Math.max(0,amount[0]/100-5));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int n,boolean user){amount[0]=(n+5)*100;number.setText(tokens(amount[0]));}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        marginAdd(card,slider,40,0);
        LinearLayout choices=horizontal();for(int preset:new int[]{500,1000,10000}){int n=Math.min(steps,preset/100);TextView chip=pill(tokens(n*100),"#78599C","#EBDDFA");LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=uiDp(4);choices.addView(chip,lp);pressable(chip,()->slider.setProgress(n-5));}TextView maxChip=pill("最大","#78599C","#EBDDFA");choices.addView(maxChip,new LinearLayout.LayoutParams(-2,-2));pressable(maxChip,()->slider.setProgress(steps-5));marginAdd(card,choices,-2,4);
        if(p.risky)marginAdd(card,textLine("注意：收益浮动，可能损失游戏本金；提前取出也有手续费。",12,color("#AD724B"),true),-2,9);
        addRow(card,"取消",()->showBankSection("products"),"确认存入",()->{int result=bank.deposit(care,product,amount[0],System.currentTimeMillis());if(result==1){saveCare();recordActivityResult(ActivityResult.interaction("bank","deposited",amount[0],0,-1,-1,0));recordChatEvent("bank","存入 "+p.name,"本金 "+tokens(amount[0]),false);Toast.makeText(this,"存入成功",Toast.LENGTH_SHORT).show();showBankSection("products");}else Toast.makeText(this,result==0?"Tokens 不够":result==-2?"持仓额度已满":"不能存入",Toast.LENGTH_SHORT).show();});
        page.open(310,370);
    }
    private void showBankWithdraw(long id){
        BankModel.Position found=null;for(BankModel.Position p:bank.positions())if(p.id==id)found=p;
        BankModel.Quote q=bank.quote(id,System.currentTimeMillis());if(found==null||q==null){showBankSection("holdings");return;}
        BankModel.Product p=BankModel.PRODUCTS[found.product];TownPage page=new TownPage("取出游戏 Tokens","#F4F4FC","#8973AD",false,()->showBankSection("holdings"));LinearLayout card=page.card;
        card.addView(textLine(BankModel.positionName(found.product),19,color(INK),true));marginAdd(card,textLine(p.detail,12,color(MUTED),false),-2,5);card.addView(textLine("存入本金 "+tokens(q.principal),14,color(MUTED),false));
        final BankModel.Quote[] shown={q};
        TextView maturity=textLine("",13,color("#72917C"),true);marginAdd(card,maturity,-2,5);
        TextView payout=textLine("",20,color("#78599C"),true);marginAdd(card,payout,-2,8);
        TextView fees=textLine("",13,color(MUTED),false);card.addView(fees);
        TextView early=textLine("提前取出会永久结束本笔存款。可等待到期以免手续费。",12,color("#AD724B"),false);marginAdd(card,early,-2,6);
        java.util.function.Consumer<BankModel.Quote> updateQuote=fresh->{
            shown[0]=fresh;setChangedText(maturity,fresh.mature?"已到期或可随时支取":"提前支取 · 剩余 "+durationLabel(fresh.remainingMs));
            maturity.setTextColor(color(fresh.mature?"#72917C":"#AD724B"));
            setChangedText(payout,"可取出 "+tokens(fresh.payout));
            setChangedText(fees,"手续费 "+tokens(fresh.fee)+" · 净收益 "+(fresh.profit>=0?"+":"")+CareModel.tokenLabel(fresh.profit)+" Tokens");setShown(early,!fresh.mature);
        };updateQuote.accept(q);
        addRow(card,"再等等",()->showBankSection("holdings"),"确认取出",()->{BankModel.Quote confirmed=shown[0];int result=bank.withdraw(care,id,System.currentTimeMillis(),confirmed.payout);if(result==1){saveCare();recordActivityResult(ActivityResult.interaction("bank","withdrawn",0,confirmed.payout,-1,-1,0));recordChatEvent("bank","取出 "+p.name,"到账 "+tokens(confirmed.payout),false);Toast.makeText(this,"已到账 "+tokens(confirmed.payout),Toast.LENGTH_SHORT).show();showBankSection("holdings");}else if(result==-3){Toast.makeText(this,"结算金额已变，请重新确认。",Toast.LENGTH_SHORT).show();BankModel.Quote fresh=bank.quote(id,System.currentTimeMillis());if(fresh==null)showBankSection("holdings");else updateQuote.accept(fresh);}else{Toast.makeText(this,result==-2?"钱包将超过上限，存款仍保留。":"存款已结束",Toast.LENGTH_SHORT).show();showBankSection("holdings");}});
        page.open(310,330);
    }

    /** A deposit/loan is completely local and uses fictional Tokens only. */
    private String loanItems(java.util.List<BankModel.Pledge> items){
        StringBuilder b=new StringBuilder();
        for(BankModel.Pledge p:items){if(b.length()>0)b.append("、");b.append(WorkshopEconomy.name(p.kind,p.item)).append(" ×").append(p.quantity);}
        return b.toString();
    }
    private void showBankLoans(LinearLayout card){
        groupHeading(card,"抵押贷款","60% 市价 · 24小时","#9877B8");
        marginAdd(card,textLine("抵押背包物品可借到其当前回收价总额的60%。24小时内偿还本金与36%固定利息（提前还款不减息）；到期未还，抵押品归银行，不再额外追讨。",12,color(MUTED),false),-2,5);
        DistrictArtCard loanCard=new DistrictArtCard(overlayContext,art().bankProduct(6),"申请抵押贷款","60% 市价 · 24小时",true,uiScale());
        loanCard.setContentDescription("申请抵押贷款，选择背包物品");pressable(loanCard,this::showBankLoanBuilder);
        LinearLayout loanInfo=column();loanInfo.setGravity(Gravity.CENTER_VERTICAL);
        loanInfo.addView(textLine("当前借款本金",12,color(MUTED),false));
        loanInfo.addView(textLine(tokens(bank.debtTotal()),17,color("#78599C"),true));
        marginAdd(loanInfo,textLine("轻点左侧插画选择背包抵押物。",11,color(MUTED),false),-2,5);
        DesktopCardGrid loanTiles=cardGrid(card,170,228);loanTiles.append(loanCard);loanTiles.append(loanInfo);
        if(bank.defaults()>0)marginAdd(card,textLine("历史逾期 "+bank.defaults()+" 笔（抵押品已结清，无额外欠款）",11,color("#AD724B"),true),-2,4);
        for(BankModel.Loan loan:bank.loans()){
            LinearLayout row=column();row.setPadding(uiDp(11),uiDp(9),uiDp(11),uiDp(9));row.setBackground(outlined("#FFFFFF","#E7DDF3",15));
            row.addView(textLine(loan.repaid?"已还款 · 可领回抵押品":"借款本金 "+tokens(loan.principal),16,color(INK),true));
            marginAdd(row,textLine(loanItems(loan.collateral),12,color(MUTED),false),-2,5);
            if(!loan.repaid)marginAdd(row,textLine("应还 "+tokens(loan.due())+" · 利息 "+BankModel.percent(loan.feeBps)+" · 剩余 "+durationLabel(loan.remaining(bank.observe(System.currentTimeMillis()))),13,color("#78599C"),true),-2,4);
            TextView action=pill(loan.repaid?"取回抵押品":"查看 / 还款","#78599C","#EBDDFA");
            marginAdd(row,action,34,7);pressable(action,()->showBankRepayment(loan.id));marginAdd(card,row,-2,7);
        }
    }
    private void showBankLoanBuilder(){
        TownPage page=new TownPage("小龙银行 · 抵押贷款","#F4F4FC","#8973AD",false,()->showBankSection("loans"));
        LinearLayout card=page.card;long wall=bank.observe(System.currentTimeMillis());
        marginAdd(card,textLine("选择抵押物（最多12种物品），可抵押多份同一物品。正在用于加工的工具不可抵押。",13,color(MUTED),false),-2,5);
        final java.util.LinkedHashMap<Integer,BankModel.Pledge> picks=new java.util.LinkedHashMap<>();
        final TextView quote=centered("尚未选择物品",14,"#78599C",true);marginAdd(card,quote,-2,8);
        Runnable refresh=()->{
            int value=bank.collateralValue(care,workshop,new java.util.ArrayList<>(picks.values()),wall);
            int principal=BankModel.loanPrincipal(value);
            quote.setText(picks.isEmpty()?"尚未选择物品":"抵押市价 "+tokens(value)+"\n可借 "+tokens(principal)+" · 应还 "+tokens(BankModel.loanDue(principal)));
        };
        TextView next=pill("核对贷款明细","#78599C","#EBDDFA");marginAdd(card,next,39,7);
        pressable(next,()->{
            java.util.ArrayList<BankModel.Pledge> items=new java.util.ArrayList<>(picks.values());
            int value=bank.collateralValue(care,workshop,items,bank.observe(System.currentTimeMillis()));
            if(BankModel.loanPrincipal(value)<BankModel.MIN_LOAN){Toast.makeText(this,"至少可借 "+tokens(BankModel.MIN_LOAN)+" 才能申请",Toast.LENGTH_SHORT).show();return;}
            showBankBorrowConfirm(items,value);
        });
        boolean any=false;
        String[] sections={"食物","礼物和用品","加工原料","工作工具","废料与奇妙产物"};
        for(int kind=WorkshopEconomy.FOOD;kind<=WorkshopEconomy.TRASH;kind++){
            boolean header=false;
            for(int item=0;item<kindCount(kind);item++){
                int available=workshop.count(care,kind,item);
                if(available<=0||!workshop.canPledge(care,kind,item,1))continue;
                if(!header){groupHeading(card,sections[kind],null,"#9877B8");header=true;}any=true;
                final int k=kind,id=item,key=k*1000+id,limit=available;
                LinearLayout row=horizontal();row.setPadding(uiDp(7),uiDp(6),uiDp(7),uiDp(6));row.setBackground(outlined("#FFFFFF","#E7DDF3",12));
                row.addView(marketIcon(k,id,48),new LinearLayout.LayoutParams(uiDp(54),uiDp(54)));
                LinearLayout copy=column();copy.setPadding(uiDp(6),0,0,0);
                copy.addView(textLine(WorkshopEconomy.name(k,id)+" ×"+available,14,color(INK),true));
                copy.addView(textLine("每件可借约 "+tokens(BankModel.loanPrincipal(workshop.sellPrice(k,id,wall))),11,color(MUTED),false));
                row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
                TextView minus=pill("−","#78599C","#EBDDFA"), number=centered("0",13,"#78599C",true), plus=pill("+","#78599C","#EBDDFA");
                row.addView(minus,new LinearLayout.LayoutParams(uiDp(30),uiDp(32)));
                row.addView(number,new LinearLayout.LayoutParams(uiDp(30),uiDp(32)));
                row.addView(plus,new LinearLayout.LayoutParams(uiDp(30),uiDp(32)));
                pressable(minus,()->{
                    BankModel.Pledge old=picks.get(key);if(old==null)return;int q=old.quantity-1;
                    if(q==0)picks.remove(key);else picks.put(key,new BankModel.Pledge(k,id,q));number.setText(String.valueOf(q));refresh.run();
                });
                pressable(plus,()->{
                    BankModel.Pledge old=picks.get(key);int q=old==null?1:old.quantity+1;
                    if(q>limit)return;
                    if(old==null&&picks.size()>=BankModel.MAX_COLLATERAL_STACKS){Toast.makeText(this,"最多选择12种",Toast.LENGTH_SHORT).show();return;}
                    if(!workshop.canPledge(care,k,id,q)){Toast.makeText(this,"物品数量不足或正在使用中",Toast.LENGTH_SHORT).show();return;}
                    picks.put(key,new BankModel.Pledge(k,id,q));number.setText(String.valueOf(q));refresh.run();
                });
                final TextView fill=pill("全选","#78599C","#EBDDFA");
                LinearLayout wrapper=column();wrapper.addView(row);
                if(available>1){marginAdd(wrapper,fill,29,2);pressable(fill,()->{
                    if(!picks.containsKey(key)&&picks.size()>=BankModel.MAX_COLLATERAL_STACKS)return;
                    if(workshop.canPledge(care,k,id,limit)){
                        picks.put(key,new BankModel.Pledge(k,id,limit));number.setText(String.valueOf(limit));refresh.run();
                    }
                });}
                marginAdd(card,wrapper,-2,6);
            }
        }
        if(!any)marginAdd(card,centered("背包没有可抵押的物品。",13,MUTED,false),60,6);
        TextView back=pill("返回银行","#78599C","#EBDDFA");marginAdd(card,back,34,9);pressable(back,()->showBankSection("loans"));
        page.open(350,610);
    }
    private void showBankBorrowConfirm(java.util.List<BankModel.Pledge> chosen,int value){
        TownPage page=new TownPage("小龙银行 · 贷款确认","#F4F4FC","#8973AD",false,this::showBankLoanBuilder);LinearLayout card=page.card;
        final int[] shown={value};
        marginAdd(card,textLine("抵押品",18,color(INK),true),-2,0);
        marginAdd(card,textLine(loanItems(chosen),14,color(MUTED),false),-2,6);
        TextView detail=textLine("",15,color(INK),true);marginAdd(card,detail,-2,8);
        TextView due=centered("",19,"#78599C",true);marginAdd(card,due,54,6);
        java.util.function.IntConsumer updateQuote=fresh->{
            shown[0]=fresh;int principal=BankModel.loanPrincipal(fresh);
            setChangedText(detail,"当前回收总价 "+tokens(fresh)+"\n抵押率60% · 可借 "+tokens(principal));
            setChangedText(due,"24小时内应还 "+tokens(BankModel.loanDue(principal)));
        };updateQuote.accept(value);
        marginAdd(card,textLine("抵押物会从背包中暂时移走；贷款固定利息36%（提前还款不减息），逾期后全部抵押物将被银行收走。仅限游戏 Tokens。",13,color("#AD724B"),true),-2,6);
        addRow(card,"重新选择",this::showBankLoanBuilder,"确认抵押",()->{
            int principal=BankModel.loanPrincipal(shown[0]);int walletBefore=care.coins;int result=bank.borrow(care,workshop,chosen,System.currentTimeMillis(),shown[0]);
            if(result==1){saveCare();recordActivityResult(ActivityResult.interaction("bank","borrowed",0,Math.max(0,care.coins-walletBefore),-1,-1,0));recordChatEvent("bank","抵押贷款","借到 "+tokens(principal),false);Toast.makeText(this,"贷款成功，已发放 "+tokens(principal),Toast.LENGTH_SHORT).show();showBankSection("loans");}
            else if(result==-3){int fresh=bank.collateralValue(care,workshop,chosen,bank.observe(System.currentTimeMillis()));Toast.makeText(this,"行情已变，请重新核对",Toast.LENGTH_SHORT).show();if(fresh<=0)showBankLoanBuilder();else updateQuote.accept(fresh);}
            else {Toast.makeText(this,result==-2?"贷款或钱包已达额度上限":"物品不足或不符合贷款条件",Toast.LENGTH_SHORT).show();showBankLoanBuilder();}
        });page.open(340,390);
    }
    private void showBankRepayment(long id){
        long now=bank.observe(System.currentTimeMillis());BankModel.Loan found=null;
        for(BankModel.Loan l:bank.loans())if(l.id==id)found=l;
        if(found==null){saveCare();Toast.makeText(this,"此笔贷款已结清或逾期",Toast.LENGTH_SHORT).show();showBankSection("loans");return;}
        final BankModel.Loan loan=found;
        TownPage page=new TownPage("小龙银行 · "+(loan.repaid?"领取抵押品":"偿还贷款"),"#F4F4FC","#8973AD",false,()->showBankSection("loans"));LinearLayout card=page.card;
        marginAdd(card,textLine("抵押品： "+loanItems(loan.collateral),14,color(INK),true),-2,3);
        if(loan.repaid){
            marginAdd(card,textLine("还款已完成。请预留足够背包空间取回全部抵押品，保管不设期限。",13,color(MUTED),false),-2,8);
            addRow(card,"返回",()->showBankSection("loans"),"全部领回",()->{
                int result=bank.claim(care,workshop,id);
                if(result==1){saveCare();recordActivityResult(ActivityResult.interaction("bank","claimed",0,0,-1,-1,0));Toast.makeText(this,"抵押品已归还",Toast.LENGTH_SHORT).show();showBankSection("loans");}
                else Toast.makeText(this,"背包空间不足，抵押品仍在银行",Toast.LENGTH_SHORT).show();
            });
        }else{
            marginAdd(card,textLine("本金 "+tokens(loan.principal)+" · 利息 "+tokens(loan.due()-loan.principal),13,color(MUTED),false),-2,8);
            marginAdd(card,centered("应还 "+tokens(loan.due()),22,"#78599C",true),52,6);
            marginAdd(card,textLine("钱包 "+tokens(care.coins)+" · 剩余 "+durationLabel(loan.remaining(now)),14,color(INK),true),-2,7);
            addRow(card,"返回",()->showBankSection("loans"),"确认还款",()->{
                int walletBefore=care.coins;int result=bank.repay(care,workshop,id,System.currentTimeMillis());saveCare();
                if(result>=1){recordActivityResult(ActivityResult.interaction("bank","repaid",Math.max(0,walletBefore-care.coins),0,-1,-1,0));recordChatEvent("bank","偿还贷款","已还 "+tokens(loan.due()),false);Toast.makeText(this,result==1?"已还款并取回抵押品":"已还款，腾出背包空间后可领取抵押品",Toast.LENGTH_SHORT).show();showBankSection("loans");}
                else if(result==0)Toast.makeText(this,"钱包余额不足",Toast.LENGTH_SHORT).show();
                else {Toast.makeText(this,"贷款已到期，抵押品已结清",Toast.LENGTH_SHORT).show();showBankSection("loans");}
            });
        }page.open(340,330);
    }
    private String tokens(int n){return CareModel.tokenLabel(n)+" Tokens";}
    private String marketClock(long wall){long s=(3600000L-Math.floorMod(wall,3600000L)+999L)/1000;return "每小时更新 · 距下次行情 "+String.format(java.util.Locale.ROOT,"%02d:%02d",s/60,s%60);}
    private void registerMarket(TextView ticker,long wall,Runnable refresh){marketTicker=ticker;marketHour=WorkshopEconomy.hour(wall);marketRefresh=refresh;lastMarketUi=0;}
    private TextView marketHeader(LinearLayout card,long wall){
        TextView ticker=centered(marketClock(wall),11,"#7A9382",true);marginAdd(card,ticker,28,4);return ticker;
    }
    private View dailySignInTile(Runnable refresh){
        long wall=System.currentTimeMillis();boolean claimed=workshop.signedToday(wall),available=workshop.canSignIn(care,wall);
        int reward=Math.min(WorkshopEconomy.SIGN_IN_REWARD,Math.max(0,CareModel.MAX_TOKEN-care.coins));
        return settingTile("每日签到",claimed?"今天的签到奖励已领取":"每天签到一次，奖励 "+tokens(reward),claimed?"已签到":available?"领取":"余额已满",()->{
            int earned=workshop.signIn(care,System.currentTimeMillis());
            if(earned<=0){Toast.makeText(this,workshop.signedToday(System.currentTimeMillis())?"今天已签到":"钱包已满",Toast.LENGTH_SHORT).show();return;}
            saveCare();recordActivityResult(ActivityResult.interaction("sign_in","claimed",0,earned,-1,-1,0));recordChatEvent("care","每日签到","领取 "+tokens(earned),false);Toast.makeText(this,"签到成功，+"+tokens(earned),Toast.LENGTH_SHORT).show();refresh.run();
        });
    }
    private View rationTile(){
        long wall=System.currentTimeMillis();int left=workshop.rationsLeft(wall);boolean allowed=workshop.canEmergencyRation(care,wall);
        return settingTile("应急小餐 · 剩 "+left+"/2",left==0?"今天补给用完，明天会刷新。":"低饱腹、无食物且买不起时免费恢复到25。",allowed?"领取":left==0?"已用完":"条件不足",this::giveRation);
    }
    private void giveRation(){
        care.digest(System.currentTimeMillis());int[] beforeStats=ActivityResult.stats(care);if(!workshop.emergencyRation(care,System.currentTimeMillis())){Toast.makeText(this,workshop.rationsLeft(System.currentTimeMillis())==0?"今天的应急餐已经用完，明天刷新。":"目前还有食物、买得起食物或饱腹不够低。",Toast.LENGTH_SHORT).show();return;}
        saveCare();recordActivityResult(ActivityResult.interaction("ration","claimed",0,0,-1,-1,0,ActivityResult.changed(beforeStats,care)));recordChatEvent("care","领取应急小餐","饱腹恢复到25",false);wakeSleep(false);clearPanel();say("嗷呜！应急小餐吃饱啦，先慢慢来。");
    }
    private static final String[] SHELF_ART={"shelf_food.webp","shelf_drink.webp","shelf_bath.webp","shelf_gift.webp","shelf_supply.webp","shelf_style.webp","shelf_checkout.webp"};
    private static final String[] SHELF_SUBTITLE={"甜点、主食与小零食","香茶、果汁与饮料","干净香香的洗护用品","送给小龙的小惊喜","新鲜原料与手作材料","自己的气泡与字体","按当前报价回收闲置物品"};
    private void shelfBanner(TownPage page,int zone,String title,String subtitle){
        String accent=zone==ShopSceneGeometry.STYLE?"#75559F":zone==ShopSceneGeometry.CHECKOUT?"#A17C57":"#73926D";
        String tint=zone==ShopSceneGeometry.STYLE?"#FBF6FF":zone==ShopSceneGeometry.CHECKOUT?"#FCF7EF":"#F8FBF4";
        artBanner(page,art().image(SHELF_ART[zone]),title,subtitle,null,accent,tint);
    }
    private void showShop(){showShop(0);}
    private void showShop(int scrollY){
        quickTownOrigin=null;utilityFromHome=false;
        care.digest(System.currentTimeMillis());final long wall=System.currentTimeMillis();
        TownPage page=new TownPage("小龙百货",SHOP_BG,"#77A48A",false,this::showMenu);LinearLayout card=page.card;
        LinearLayout balanceBar=horizontal();balanceBar.setPadding(uiDp(9),uiDp(6),uiDp(8),uiDp(6));balanceBar.setBackground(outlined("#FFF1D5","#F0DDB6",13));TextView balance=textLine("✦ "+tokens(care.coins),14,color("#9D713F"),true);balanceBar.addView(balance,new LinearLayout.LayoutParams(0,-2,1));TextView bagLink=pill("背包 "+bagCount(),"#618D73","#E4F1E3");balanceBar.addView(bagLink);pressable(bagLink,()->quickTown(1));marginAdd(card,balanceBar,-2,9);
        TextView ticker=marketHeader(card,wall);
        page.worldScene="shop";ShopSceneView scene=new ShopSceneView(overlayContext,art(),this::mapHud,this::openShopShelf,Integer.MAX_VALUE);
        page.addScene(scene);

        card.removeView(ticker);ticker.setBackground(uiBg(0xeafff7ef,12));page.sceneInfo=ticker;if(care.fullness<8)page.sceneExtra=rationTile();page.open(365,640);shopBalance=balance;shopLabels=new java.util.HashMap<>();shopLabels.put("bagLink",bagLink);
        registerMarket(ticker,wall,()->{long now=System.currentTimeMillis();marketHour=WorkshopEconomy.hour(now);setChangedText(ticker,marketClock(now));});if(scrollY>0)page.scroll.post(()->page.scroll.scrollTo(0,scrollY));
    }
    private void openShopShelf(int zone){
        if(zone==ShopSceneGeometry.SUPPLY){showSupplyMarket();return;}
        if(zone==ShopSceneGeometry.STYLE){showAppearance(0);return;}
        if(zone==ShopSceneGeometry.CHECKOUT){showSellMarket();return;}
        if(zone>=0&&zone<=ShopSceneGeometry.GIFT)showShopShelf(zone,0);
    }
    private void showShopShelf(int zone,int scrollY){
        if(zone<0||zone>ShopSceneGeometry.GIFT)return;
        care.digest(System.currentTimeMillis());long wall=System.currentTimeMillis();
        String title=ShopSceneGeometry.LABEL[zone];
        boolean food=zone==ShopSceneGeometry.FOOD||zone==ShopSceneGeometry.DRINK;
        java.util.List<Integer> ids=food?TownCatalog.food(zone==ShopSceneGeometry.DRINK):TownCatalog.goods(zone==ShopSceneGeometry.BATH);
        TownPage page=new TownPage(title,SHOP_BG,"#77A48A",false,this::showShop);page.worldScene="shop";page.worldSubscene=new String[]{"food","drink","bath","gift"}[zone];LinearLayout card=page.card;
        shelfBanner(page,zone,title,SHELF_SUBTITLE[zone]);
        LinearLayout balanceBar=horizontal();balanceBar.setPadding(uiDp(9),uiDp(6),uiDp(8),uiDp(6));balanceBar.setBackground(outlined("#FFF1D5","#F0DDB6",13));TextView balance=textLine("✦ "+tokens(care.coins),14,color("#9D713F"),true);balanceBar.addView(balance,new LinearLayout.LayoutParams(0,-2,1));TextView bagLink=pill("背包 "+bagCount(),"#618D73","#E4F1E3");balanceBar.addView(bagLink);pressable(bagLink,()->quickTown(1));marginAdd(card,balanceBar,-2,9);
        TextView ticker=marketHeader(card,wall);
        groupHeading(card,title,ids.size()+" 件","#7DAD8C");
        java.util.Map<String,TextView> labels=new java.util.HashMap<>();
        ShopSession session=new ShopSession(page,balance,ticker,wall);session.updates.add(()->setChangedText(bagLink,"背包 "+bagCount()));
        shelfSelected(card,food,ids,labels,session);
        page.open(350,610);shopBalance=balance;shopLabels=labels;shopLabels.put("bagLink",bagLink);
        session.bind();
        if(scrollY>0)page.scroll.post(()->page.scroll.scrollTo(0,scrollY));
    }
    private void showAppearance(int scrollY){
        if(physics.resting())return;
        TownPage page=new TownPage("装扮工坊","#FBF5FF","#A779C7",false,this::showShop);LinearLayout card=page.card;
        shelfBanner(page,ShopSceneGeometry.STYLE,"小龙的漫画工坊","气泡和字体独立选购，自由搭配");
        TextView balance=textLine("余额 "+tokens(care.coins),14,color("#8055B3"),true);marginAdd(card,balance,-2,6);
        LinearLayout styles=column();marginAdd(card,styles,-2,0);
        final java.util.List<Runnable> updates=new java.util.ArrayList<>();
        Runnable refresh=()->{setChangedText(balance,"余额 "+tokens(care.coins));for(Runnable update:updates)update.run();};
        groupHeading(styles,"当前搭配",null,"#A77FC9");
        TextView active=textLine("",12,color("#8055B3"),true);marginAdd(styles,active,-2,2);
        ComicBubble current=new ComicBubble(overlayContext,"嘿嘿，今天换个新造型！","",cosmetics.skin,cosmetics.font);
        FrameLayout currentBack=new FrameLayout(overlayContext);currentBack.setBackground(gradient("#E6D9F4","#D7EAE9",14));current.setCompactPreview();currentBack.addView(current,new FrameLayout.LayoutParams(-1,-1));marginAdd(styles,currentBack,136,5);
        current.post(()->current.setAnchor(current.getWidth()*.67f,current.getHeight()+uiDp(24)));
        updates.add(()->{setChangedText(active,Cosmetics.SKIN_NAMES[cosmetics.skin]+"  +  "+Cosmetics.FONT_NAMES[cosmetics.font]);current.setStyle(cosmetics.skin,cosmetics.font);});
        groupHeading(styles,"气泡衣柜",Cosmetics.SKIN_NAMES.length+" 款","#A77FC9");
        for(int i=0;i<Cosmetics.SKIN_NAMES.length;i++)appearanceCard(styles,true,i,refresh,updates);
        groupHeading(styles,"字体书架",Cosmetics.FONT_NAMES.length+" 款","#A77FC9");
        for(int i=0;i<Cosmetics.FONT_NAMES.length;i++)appearanceCard(styles,false,i,refresh,updates);
        refresh.run();page.open(350,610);page.shopSync=refresh;if(scrollY>0)page.scroll.post(()->page.scroll.scrollTo(0,scrollY));
    }
    private void appearanceCard(LinearLayout target,boolean skin,int index,Runnable refresh,java.util.List<Runnable> updates){
        String name=(skin?Cosmetics.SKIN_NAMES:Cosmetics.FONT_NAMES)[index];int price=(skin?Cosmetics.SKIN_PRICE:Cosmetics.FONT_PRICE)[index];
        LinearLayout card=column();card.setPadding(uiDp(8),uiDp(7),uiDp(8),uiDp(9));card.setBackground(outlined("#FFFFFF","#EADFF2",15));card.setElevation(uiDp(2));
        LinearLayout heading=horizontal();heading.addView(textLine(name,15,color(INK),true),new LinearLayout.LayoutParams(0,-2,1));TextView state=pill("","#7F56AF","#F1E8F9");heading.addView(state);card.addView(heading);
        FrameLayout backing=new FrameLayout(overlayContext);backing.setBackground(gradient("#E6D9F4","#D7EAE9",14));
        ComicBubble sample=new ComicBubble(overlayContext,skin?"爸爸，今天也很开心呀！":"小龙和星星 123 ABC","",skin?index:cosmetics.skin,skin?cosmetics.font:index);sample.setCompactPreview();backing.addView(sample,new FrameLayout.LayoutParams(-1,-1));sample.post(()->sample.setAnchor(sample.getWidth()*.67f,sample.getHeight()+uiDp(24)));
        marginAdd(card,backing,136,5);
        TextView action=pill("","#6E4F96","#E5D2F6");marginAdd(card,action,34,4);
        pressable(action,()->{
            if((skin?cosmetics.skin:cosmetics.font)==index)return;
            int result=cosmetics.purchaseOrEquip(care,skin,index);
            if(result==0){Toast.makeText(this,"Tokens 还不够哦。",Toast.LENGTH_SHORT).show();return;}
            if(result<0)return;ComicBubble.equip(cosmetics.skin,cosmetics.font);saveCare();Toast.makeText(this,result==1?"解锁并装备成功！":"已切换外观",Toast.LENGTH_SHORT).show();refresh.run();
        });
        updates.add(()->{boolean owned=cosmetics.owns(skin,index),equipped=(skin?cosmetics.skin:cosmetics.font)==index;
            setChangedText(state,equipped?"装备中":owned?"已解锁":tokens(price));setChangedText(action,equipped?"正在使用":owned?"装备":"解锁并装备  "+tokens(price));
            if(action.isEnabled()==equipped)action.setEnabled(!equipped);
            sample.setStyle(skin?index:cosmetics.skin,skin?cosmetics.font:index);
        });
        marginAdd(target,card,-2,7);
    }
    private int currentShopScroll(){return currentTownPage==null?0:currentTownPage.scroll.getScrollY();}
    private void shelfSelected(LinearLayout container,boolean food,java.util.List<Integer> ids,java.util.Map<String,TextView> labels,ShopSession session){
        DesktopCardGrid products=cardGrid(container,173,225);
        for(int item:ids)products.append(productCard(food,item,labels,session));
    }
    private View productCard(boolean food,int item,java.util.Map<String,TextView> labels,ShopSession session){
        int kind=food?WorkshopEconomy.FOOD:WorkshopEconomy.GOODS,tier=WorkshopEconomy.tier(kind,item);boolean unlocked=workshop.unlocked(care,kind,item);
        int price=workshop.buyPrice(kind,item,session.wall),bid=workshop.sellPrice(kind,item,session.wall);String name=itemName(food,item),detail=itemEffect(food,item);
        LinearLayout tile=column();tile.setGravity(Gravity.CENTER_HORIZONTAL);tile.setPadding(uiDp(5),uiDp(5),uiDp(5),uiDp(6));tile.setBackground(outlined("#FFFEFA",unlocked?"#ECE4CE":"#E8DFDB",12));tile.setElevation(uiDp(2));
        LinearLayout tags=horizontal();TextView level=pill(CareModel.TIER_NAMES[tier],unlocked?"#628866":"#9B8698",unlocked?"#E5F1DF":"#EEE7EB");tags.addView(level);TextView qty=textLine("×"+workshop.count(care,kind,item),10,color("#A18B78"),true);qty.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);tags.addView(qty,new LinearLayout.LayoutParams(0,-2,1));labels.put((food?"f":"g")+item,qty);tile.addView(tags,new LinearLayout.LayoutParams(-1,-2));
        ImageView icon=looseItemIcon(food,item);icon.setAlpha(unlocked?1f:.58f);tile.addView(icon,new LinearLayout.LayoutParams(uiDp(94),uiDp(88)));
        TextView label=centered(name,13,INK,true);tile.addView(label,new LinearLayout.LayoutParams(-1,uiDp(26)));Runnable details=()->{session.leave();showItemDetail(food,item,false,currentShopScroll(),session::resume);};pressable(icon,details);pressable(label,details);
        TextView note=centered(detail,10,"#9D8E7D",false);tile.addView(note,new LinearLayout.LayoutParams(-1,uiDp(34)));
        TextView ask=pill(unlocked?"购 "+tokens(price):"锁 · "+CareModel.TIER_NAMES[tier],"#5D856A","#E4F2DE");marginAdd(tile,ask,30,3);if(unlocked)pressable(ask,()->{if(trade(kind,item,1,true,session.wall))session.sync();});
        TextView sell=pill("售 "+tokens(bid),"#A17B57","#F6E9D3");marginAdd(tile,sell,29,4);if(unlocked)pressable(sell,()->{if(trade(kind,item,1,false,session.wall))session.sync();});else sell.setAlpha(.5f);
        session.updates.add(()->{setChangedText(qty,"×"+workshop.count(care,kind,item));if(unlocked){setChangedText(ask,"购 "+tokens(workshop.buyPrice(kind,item,session.wall)));setChangedText(sell,"售 "+tokens(workshop.sellPrice(kind,item,session.wall)));} });
        return tile;
    }
    private int bagCount(){return lottery.ticketCount()+ordinaryBagCount();}
    private int ordinaryBagCount(){int count=workshop.trashBag;for(int n:workshop.oddBag)count+=n;for(int n:care.foodBag)count+=n;for(int n:care.storeBag)count+=n;for(int n:workshop.rawBag)count+=n;for(int n:workshop.toolBag)count+=n;return count;}
    private boolean trade(int kind,int item,int amount,boolean buying,long quoteWall){
        long now=System.currentTimeMillis();
        if(WorkshopEconomy.hour(now)!=WorkshopEconomy.hour(quoteWall)){Toast.makeText(this,"新一小时行情已更新，请核对价格。",Toast.LENGTH_SHORT).show();if(marketRefresh!=null)marketRefresh.run();return false;}
        int walletBefore=care.coins;int result=buying?workshop.buy(care,kind,item,amount,now):workshop.sell(care,kind,item,amount,now);String name=WorkshopEconomy.name(kind,item);
        if(result==1){saveCare();recordActivityResult(ActivityResult.interaction("market",buying?"bought":"sold",Math.max(0,walletBefore-care.coins),Math.max(0,care.coins-walletBefore),kind,item,buying?amount:-amount));recordChatEvent("market",buying?"购入 "+name:"售出 "+name,"数量 ×"+amount,false);
            if(shopBalance!=null)shopBalance.setText("✦ "+tokens(care.coins));
            if(shopLabels!=null){TextView count=shopLabels.get((kind==WorkshopEconomy.FOOD?"f":"g")+item);if(count!=null)count.setText("×"+workshop.count(care,kind,item));TextView bag=shopLabels.get("bagLink");if(bag!=null)bag.setText("背包 "+bagCount());}
        }
        String msg=result==1?(buying?"已购入 ":"已售出 ")+name+" ×"+amount:result==-3?"这件工具正在加工中，不能出售":result==-2?"库存或余额已达上限":result==-1?"未解锁或无法交易":buying?"Tokens 不够啦":"库存不足";
        Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();return result==1;
    }
    private int kindCount(int kind){switch(kind){case WorkshopEconomy.FOOD:return care.foodBag.length;case WorkshopEconomy.GOODS:return care.storeBag.length;case WorkshopEconomy.RAW:return workshop.rawBag.length;case WorkshopEconomy.TOOL:return workshop.toolBag.length;case WorkshopEconomy.TRASH:return WorkshopEconomy.TRASH_COUNT;default:return 0;}}
    private View marketIcon(int kind,int item,int size){
        Bitmap bmp=kind==WorkshopEconomy.TRASH?art().junk(item):kind==WorkshopEconomy.FOOD||kind==WorkshopEconomy.GOODS?art().product(kind==WorkshopEconomy.FOOD,item):art().workshop(kind==WorkshopEconomy.TOOL,item);
        ImageView v=new ImageView(overlayContext);v.setImageBitmap(bmp);v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setContentDescription(WorkshopEconomy.name(kind,item));return v;
    }
    private void showSupplyMarket(){showSupplyMarket(0);}
    private void setChangedText(TextView v,String text){if(v!=null&&!text.equals(v.getText().toString()))v.setText(text);}
    private static void setShown(View v,boolean shown){int visibility=shown?View.VISIBLE:View.GONE;if(v.getVisibility()!=visibility)v.setVisibility(visibility);}
    private final class ShopSession{
        final TownPage page;final TextView balance,ticker;long wall;int returnScroll;
        final java.util.List<Runnable> updates=new java.util.ArrayList<>();
        ShopSession(TownPage page,TextView balance,TextView ticker,long wall){this.page=page;this.balance=balance;this.ticker=ticker;this.wall=wall;}
        void sync(){wall=System.currentTimeMillis();setChangedText(balance,"✦ "+tokens(care.coins));setChangedText(ticker,marketClock(wall));for(Runnable update:updates)update.run();if(currentTownPage==page)marketHour=WorkshopEconomy.hour(wall);}
        void bind(){page.shopSync=this::sync;registerMarket(ticker,wall,this::sync);sync();}
        void leave(){returnScroll=page.scroll.getScrollY();}
        void resume(){page.open(350,610);bind();page.scroll.post(()->page.scroll.scrollTo(0,returnScroll));}
    }
    private void showSupplyMarket(int scrollY){
        long wall=System.currentTimeMillis();TownPage page=new TownPage("原料与工具",SHOP_BG,"#8DA080",false,this::showShop);LinearLayout card=page.card;
        shelfBanner(page,ShopSceneGeometry.SUPPLY,"原料与工具","新鲜原料与手作材料");
        TextView balance=textLine("✦ "+tokens(care.coins),16,color("#9D713F"),true);card.addView(balance);TextView ticker=marketHeader(card,wall);
        ShopSession session=new ShopSession(page,balance,ticker,wall);
        groupHeading(card,"新鲜原料与手作材料","12 种","#77A48A");marginAdd(card,textLine("面粉、鸡蛋、茶叶、蜂蜜是超低价的入门材料。",11,color("#789879"),true),-2,3);
        for(int i=0;i<kindCount(WorkshopEconomy.RAW);i++)marginAdd(card,stableMarketRow(WorkshopEconomy.RAW,i,true,session),-2,6);
        groupHeading(card,"可重复使用的工具","4 种","#A78E75");
        for(int i=0;i<kindCount(WorkshopEconomy.TOOL);i++)marginAdd(card,stableMarketRow(WorkshopEconomy.TOOL,i,true,session),-2,6);
        page.open(350,610);session.bind();if(scrollY>0)page.scroll.post(()->page.scroll.scrollTo(0,scrollY));
    }
    private void showSellMarket(){showSellMarket(0);}
    private void showSellMarket(int scrollY){
        long wall=System.currentTimeMillis();TownPage page=new TownPage("回收交易所",SHOP_BG,"#B48D60",false,this::showShop);LinearLayout card=page.card;
        shelfBanner(page,ShopSceneGeometry.CHECKOUT,"回收交易所","成品、原料与回收物按当前报价结算");
        TextView balance=textLine("✦ "+tokens(care.coins),16,color("#9D713F"),true);card.addView(balance);TextView ticker=marketHeader(card,wall);
        ShopSession session=new ShopSession(page,balance,ticker,wall);
        String[] sections={"食物与饮料","洗护与礼物","原料","工具","实验产物与废料"};
        for(int kind=0;kind<sections.length;kind++){
            final int k=kind;LinearLayout section=column();groupHeading(section,sections[kind],null,"#AC8A6B");
            for(int i=0;i<kindCount(kind);i++)marginAdd(section,stableMarketRow(kind,i,false,session),-2,6);
            marginAdd(card,section,-2,0);
            session.updates.add(()->{boolean any=false;for(int i=0;i<kindCount(k);i++)if(workshop.count(care,k,i)>0){any=true;break;}setShown(section,any);});
        }
        TextView empty=centered("暂无可出售物品。试试每日签到或前往工作台加工。",13,MUTED,false);marginAdd(card,empty,65,8);
        session.updates.add(()->setShown(empty,ordinaryBagCount()==0));
        marginAdd(card,settingTile("手作工作台","加工后在这里出售成品","进入",this::showWorkshop),-2,8);
        page.open(350,610);session.bind();if(scrollY>0)page.scroll.post(()->page.scroll.scrollTo(0,scrollY));
    }
    private View stableMarketRow(int kind,int item,boolean canBuy,ShopSession session){
        int tier=WorkshopEconomy.tier(kind,item);boolean unlocked=workshop.unlocked(care,kind,item);
        LinearLayout row=horizontal();row.setPadding(uiDp(6),uiDp(5),uiDp(6),uiDp(7));row.setBackground(outlined("#FFFEFA","#E9DFC9",13));row.setElevation(uiDp(1));
        row.addView(marketIcon(kind,item,54),new LinearLayout.LayoutParams(uiDp(56),uiDp(56)));
        LinearLayout copy=column();copy.setPadding(uiDp(7),0,0,0);
        TextView quantity=textLine("",14,color(INK),true);copy.addView(quantity);
        copy.addView(textLine(CareModel.TIER_NAMES[Math.min(3,tier)]+" · "+(kind==WorkshopEconomy.TOOL?"可重复使用":kind==WorkshopEconomy.RAW?"加工材料":kind==WorkshopEconomy.TRASH?(item==0?"加工或回收":WorkshopEconomy.canUseOdd(item)?"可使用或回收":"收藏或回收"):"可直接使用"),10,color(MUTED),false));
        LinearLayout actions=horizontal();TextView buy=pill("","#608C72","#E4F1E3");
        if(canBuy){actions.addView(buy,new LinearLayout.LayoutParams(0,-2,1));if(unlocked)pressable(buy,()->{if(trade(kind,item,1,true,session.wall))session.sync();});}
        TextView sell=pill("","#A17B57","#F6E9D3");LinearLayout.LayoutParams sl=new LinearLayout.LayoutParams(0,-2,1);sl.leftMargin=uiDp(canBuy?4:0);actions.addView(sell,sl);if(unlocked)pressable(sell,()->{if(trade(kind,item,1,false,session.wall))session.sync();});
        TextView all=pill("卖全部","#9F7654","#F0E1D4");if(!canBuy){LinearLayout.LayoutParams al=new LinearLayout.LayoutParams(-2,-2);al.leftMargin=uiDp(4);actions.addView(all,al);if(unlocked)pressable(all,()->{session.leave();showBulkSell(kind,item,workshop.count(care,kind,item),session.wall,session::resume);});}
        marginAdd(copy,actions,-2,5);
        if(canBuy&&kind==WorkshopEconomy.RAW&&unlocked){TextView bulk=pill("批量购入","#6C886F","#E6F2DF");marginAdd(copy,bulk,28,4);pressable(bulk,()->{session.leave();showBulkBuy(kind,item,session.wall,session::resume);});}
        session.updates.add(()->{int count=workshop.count(care,kind,item);setChangedText(quantity,WorkshopEconomy.name(kind,item)+"  ×"+count);setChangedText(buy,unlocked?"购 "+tokens(workshop.buyPrice(kind,item,session.wall)):"未解锁");setChangedText(sell,"售 "+tokens(workshop.sellPrice(kind,item,session.wall)));if(!canBuy){setShown(row,count>0);/* keep horizontal geometry stable */if(all.isEnabled()!=(count>1&&unlocked)){all.setEnabled(count>1&&unlocked);all.setAlpha(count>1?1f:.4f);}}});
        row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));session.updates.get(session.updates.size()-1).run();return row;
    }
    private void showBulkBuy(int kind,int item,long wall,Runnable back){
        int unit=workshop.buyPrice(kind,item,wall);int max=unit>0?Math.min(CareModel.MAX_STACK-workshop.count(care,kind,item)-workshop.reserved(kind,item),care.coins/unit):0;
        if(max<=0){Toast.makeText(this,"余额不足或库存格已满",Toast.LENGTH_SHORT).show();return;}
        TownPage page=new TownPage("批量购入",SHOP_BG,"#77A48A",false,back);LinearLayout card=page.card;final int[] qty={Math.min(max,5)};
        card.addView(textLine(WorkshopEconomy.name(kind,item),19,color(INK),true));
        TextView total=centered("×"+qty[0]+" · "+tokens(qty[0]*unit),20,"#608C72",true);marginAdd(card,total,48,5);
        SeekBar slider=new SeekBar(overlayContext);slider.setMax(max-1);slider.setProgress(qty[0]-1);slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int n,boolean u){qty[0]=n+1;total.setText("×"+qty[0]+" · "+tokens(qty[0]*unit));}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        marginAdd(card,slider,40,4);TextView clock=marketHeader(card,wall);
        addRow(card,"取消",back,"确认购入",()->{if(trade(kind,item,qty[0],true,wall))back.run();});page.open(300,270);registerMarket(clock,wall,back);
    }
    private void showBulkSell(int kind,int item,int count,long wall,Runnable back){
        TownPage page=new TownPage("批量出售",SHOP_BG,"#B48D60",false,back);LinearLayout card=page.card;
        card.addView(textLine(WorkshopEconomy.name(kind,item)+" ×"+count,19,color(INK),true));card.addView(textLine("预计收入 "+CareModel.tokenLabel(count*workshop.sellPrice(kind,item,wall))+" Tokens。成交前会核对当前小时行情。",13,color(MUTED),false));
        addRow(card,"取消",back,"确认出售",()->{if(trade(kind,item,count,false,wall))back.run();});page.open(300,220);registerMarket(marketHeader(card,wall),wall,back);
    }
    private void showBag(){showBag(0);}
    private void showBag(int scrollY){
        if(physics.resting())return;
        TownPage page=new TownPage("小龙背包",BAG_BG,"#B18B66",false,utilityBack(utilityFromHome?this::showHome:this::showMenu));LinearLayout card=page.card;
        // The inventory itself is an airy grid, not a stack of merchandise cards.
        banner(page,1,"小龙背包","拖给小龙，轻点看详情","#A9815D");TextView bagHeader=textLine("携带 "+bagCount()+" 件物品",15,color("#A9815D"),true);marginAdd(card,bagHeader,-2,5);
        TextView goShop=pill("去超市补货 →","#8B795A","#F5E8D3");marginAdd(card,goShop,32,7);pressable(goShop,this::showShop);
        // Paper tickets are real backpack contents, not consumable food or market goods.
        LinearLayout inventory=column();
        BagSession bag=new BagSession(page,inventory,bagHeader);Runnable refreshInventory=bag::sync;
        if(lottery.ticketCount()>0){groupHeading(card,"双色球纸票","开奖后领取","#AA8A60");marginAdd(card,new LotteryTicketPouch(overlayContext,care,workshop,lottery,this::saveCare,this::recordActivityResult,refreshInventory),-2,3);}
        marginAdd(card,inventory,-2,4);refreshInventory.run();
        page.open(300,430);page.shopSync=refreshInventory;if(scrollY>0)page.scroll.post(()->page.scroll.scrollTo(0,scrollY));
    }
    private final class BagSession {
        final TownPage page;final LinearLayout inventory;final TextView header;int scrollY;
        final java.util.List<Runnable> updates=new java.util.ArrayList<>();String presence="";
        BagSession(TownPage page,LinearLayout inventory,TextView header){this.page=page;this.inventory=inventory;this.header=header;}
        void sync(){
            setChangedText(header,"携带 "+bagCount()+" 件物品");StringBuilder next=new StringBuilder();
            for(int k=0;k<=WorkshopEconomy.TRASH;k++)for(int i=0;i<kindCount(k);i++)if(workshop.count(care,k,i)>0)next.append(k).append(':').append(i).append(',');
            if(!presence.equals(next.toString())||inventory.getChildCount()==0){presence=next.toString();updates.clear();bagInventory(this,inventory);}
            for(Runnable update:updates)update.run();
        }
        void leave(){scrollY=page.scroll.getScrollY();}
        void resume(){sync();page.open(300,430);page.shopSync=this::sync;page.scroll.post(()->page.scroll.scrollTo(0,scrollY));}
    }
    private void bagInventory(BagSession bag,LinearLayout inventory){
        inventory.removeAllViews();
        if(ordinaryBagCount()==0){marginAdd(inventory,centered("还没有其他物品，去超市挑点好东西吧。",13,MUTED,false),54,10);return;}
        bagSection(bag,inventory,true,"食物与饮品");bagSection(bag,inventory,false,"沐浴与礼物");
        workshopBagSection(bag,inventory,WorkshopEconomy.RAW,"基础原料");workshopBagSection(bag,inventory,WorkshopEconomy.TOOL,"工具");workshopBagSection(bag,inventory,WorkshopEconomy.TRASH,"实验产物与废料");
    }
    private void bagSection(BagSession bag,LinearLayout inventory,boolean food,String title){
        int[] stock=food?care.foodBag:care.storeBag;java.util.List<Integer> ids=new java.util.ArrayList<>();
        for(int i=0;i<stock.length;i++)if(stock[i]>0)ids.add(i);
        if(ids.isEmpty())return;groupHeading(inventory,title,null,"#AA8A60");
        DesktopCardGrid slots=cardGrid(inventory,165,200);
        for(int item:ids)slots.append(bagItem(bag,food,item,stock[item]));
    }
    private void workshopBagSection(BagSession bag,LinearLayout inventory,int kind,String title){
        java.util.List<Integer> ids=new java.util.ArrayList<>();for(int i=0;i<kindCount(kind);i++)if(workshop.count(care,kind,i)>0)ids.add(i);if(ids.isEmpty())return;
        groupHeading(inventory,title,null,"#AA8A60");
        DesktopCardGrid slots=cardGrid(inventory,165,200);
        for(int item:ids)slots.append(workshopBagSlot(kind,item,bag));
    }
    private View workshopBagSlot(int kind,int item,BagSession bag){
        LinearLayout slot=column();slot.setGravity(Gravity.CENTER_HORIZONTAL);slot.setPadding(uiDp(2),uiDp(2),uiDp(2),uiDp(7));
        slot.addView(marketIcon(kind,item,70),new LinearLayout.LayoutParams(uiDp(80),uiDp(76)));
        TextView holding=centered(WorkshopEconomy.name(kind,item)+" ×"+workshop.count(care,kind,item),14,INK,true);slot.addView(holding);bag.updates.add(()->setChangedText(holding,WorkshopEconomy.name(kind,item)+" ×"+workshop.count(care,kind,item)));slot.addView(centered(kind==WorkshopEconomy.TRASH?(item==0?"加工或回收":WorkshopEconomy.canUseOdd(item)?"使用或回收":"收藏或回收"):kind==WorkshopEconomy.TOOL?"手作工具":"工作台原料",10,MUTED,false));
        pressable(slot,()->{bag.leave();showWorkshopItem(kind,item,bag.page.scroll.getScrollY(),bag::resume);});return slot;
    }
    private void showWorkshopItem(int kind,int item,int scrollY,Runnable returnAction){
        long wall=System.currentTimeMillis();TownPage page=new TownPage("物品详情",BAG_BG,"#B18B66",false,returnAction);LinearLayout card=page.card;
        LinearLayout top=column();top.setGravity(Gravity.CENTER_HORIZONTAL);top.addView(marketIcon(kind,item,105),new LinearLayout.LayoutParams(uiDp(105),uiDp(105)));top.addView(centered(WorkshopEconomy.name(kind,item),19,INK,true));TextView holdings=centered("持有 ×"+workshop.count(care,kind,item),12,MUTED,true);top.addView(holdings);marginAdd(card,top,-2,0);
        card.addView(textLine(kind==WorkshopEconomy.TRASH?WorkshopEconomy.TRASH_DETAILS[item]:kind==WorkshopEconomy.TOOL?"可重复使用的工作台工具。选错工具也能开工，但可能变成废料；加工中的工具不能出售。":"工作台原料。一格放一件，同种原料可放在不同格。工具可留空，结果可自行探索解锁。",13,color(MUTED),false));
        TextView ticker=centered(marketClock(wall),11,"#7A9382",true);ShopSession session=new ShopSession(page,null,ticker,wall);
        if(kind==WorkshopEconomy.TRASH&&WorkshopEconomy.canUseOdd(item)){
            TextView use=pill("使用一次","#815E99","#EADBF2");marginAdd(card,use,40,6);pressable(use,()->{
                int[] beforeStats=ActivityResult.stats(care);if(workshop.useOdd(care,item)){
                    saveCare();recordActivityResult(ActivityResult.interaction("odd_item","used",0,0,WorkshopEconomy.TRASH,item,-1,ActivityResult.changed(beforeStats,care)));recordChatEvent("workshop","使用 "+WorkshopEconomy.name(kind,item),WorkshopEconomy.TRASH_DETAILS[item],true);
                    Toast.makeText(this,"已使用 · "+WorkshopEconomy.TRASH_DETAILS[item],Toast.LENGTH_LONG).show();returnAction.run();
                }else Toast.makeText(this,"没有库存啦",Toast.LENGTH_SHORT).show();
            });
            session.updates.add(()->setShown(use,workshop.count(care,kind,item)>0));
        }
        marginAdd(card,stableMarketRow(kind,item,false,session),-2,8);
        TextView balance=centered("",12,"#9D713F",true);marginAdd(card,balance,-2,4);
        session.updates.add(()->{setChangedText(holdings,"持有 ×"+workshop.count(care,kind,item));setChangedText(balance,"✦ "+tokens(care.coins));});
        marginAdd(card,settingTile("工作台","选择原料与加工批量","进入",this::showWorkshop),-2,8);
        marginAdd(card,ticker,28,4);page.open(300,400);session.bind();
    }
    private String itemName(boolean food,int item){return food?CareModel.NAME[item]:CareModel.STORE_NAME[item];}
    private String itemEffect(boolean food,int item){
        if(food)return "饱腹 +"+CareModel.FOOD[item]+" · 健康 +"+CareModel.HEAL[item];
        return (CareModel.STORE_KIND[item]==0?"洁净 +":"好感原始值 +")+CareModel.STORE_GAIN[item];
    }
    private ImageView looseItemIcon(boolean food,int item){
        ImageView v=new ImageView(overlayContext);v.setImageBitmap(art().product(food,item));v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setContentDescription(itemName(food,item));return v;
    }
    private View bagItem(BagSession bag,boolean food,int item,int count){
        String name=itemName(food,item);LinearLayout slot=column();slot.setGravity(Gravity.CENTER_HORIZONTAL);slot.setPadding(uiDp(2),uiDp(3),uiDp(2),uiDp(5));
        FrameLayout iconBox=new FrameLayout(overlayContext);iconBox.setClipChildren(false);iconBox.setClipToPadding(false);
        ImageView icon=looseItemIcon(food,item);iconBox.addView(icon,new FrameLayout.LayoutParams(uiDp(79),uiDp(79),Gravity.CENTER));
        TextView quantity=centered("×"+count,12,"#806292",true);quantity.setElevation(uiDp(1));FrameLayout.LayoutParams q=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);q.topMargin=uiDp(3);q.rightMargin=uiDp(2);iconBox.addView(quantity,q);
        slot.addView(iconBox,new LinearLayout.LayoutParams(uiDp(94),uiDp(84)));
        TextView title=centered(name,14,INK,true);title.setMaxLines(2);slot.addView(title,new LinearLayout.LayoutParams(-1,-2));
        TextView effect=centered(itemEffect(food,item),10,"#8C7D9D",false);effect.setMaxLines(2);slot.addView(effect,new LinearLayout.LayoutParams(-1,-2));
        Runnable details=()->{bag.leave();showItemDetail(food,item,true,bag.page.scroll.getScrollY(),bag::resume);};
        pressable(title,details);pressable(effect,details);
        iconBox.setContentDescription(name+"，"+count+" 件，"+itemEffect(food,item)+"，拖动使用");
        bag.updates.add(()->{int n=(food?care.foodBag:care.storeBag)[item];setChangedText(quantity,"×"+n);iconBox.setContentDescription(name+"，"+n+" 件，"+itemEffect(food,item)+"，拖动使用");});
        iconBox.setPressFeedbackEnabled(false);iconBox.setClickable(true);iconBox.setFocusable(true);iconBox.setOnClickListener(v->details.run());
        iconBox.setOnTouchListener(new View.OnTouchListener(){final InventoryGesture gesture=new InventoryGesture();
            @Override public boolean onTouch(View v,MotionEvent e){float xx=e.getRawX(),yy=e.getRawY();
                switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:gesture.begin(e.getPointerId(0),xx,yy,ViewConfiguration.get(PetService.this).getScaledTouchSlop());icon.animate().scaleX(.93f).scaleY(.93f).setDuration(80).start();return true;
                case MotionEvent.ACTION_POINTER_DOWN:gesture.cancel();clearGhost();icon.setAlpha(1f);return true;
                case MotionEvent.ACTION_MOVE:
                    if(gesture.move(e.getPointerId(0),xx,yy)){icon.setAlpha(.35f);createGhost(food,item,xx,yy);}
                    if(gesture.dragging())moveGhost(xx,yy);return true;
                case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
                    icon.animate().scaleX(1f).scaleY(1f).setDuration(130).start();icon.setAlpha(1f);clearGhost();
                    if(e.getActionMasked()==MotionEvent.ACTION_CANCEL){gesture.cancel();return true;}
                    int result=gesture.finish(e.getPointerId(0),xx,yy);
                    if(result==InventoryGesture.DROP){
                            if(InventoryDrop.accepts(visible&&added,physics.resting(),xx,yy,anchorX,anchorY,actualW,actualH,uiDp(8))){
                                lastInteraction=SystemClock.uptimeMillis();useQuickItem(food,item,false);
                            }else Toast.makeText(PetService.this,"物品留在背包啦。",Toast.LENGTH_SHORT).show();
                    }else if(result==InventoryGesture.TAP)v.performClick();
                    return true;
                default:return true;}
            }});
        // The box receives touch across the entire illustration, including its transparent margin.
        icon.setClickable(false);icon.setFocusable(false);
        return slot;
    }
    private void showItemDetail(boolean food,int item,boolean inBag,int scrollY){
        showItemDetail(food,item,inBag,scrollY,inBag?()->showBag(scrollY):()->showShopShelf(ShopSceneGeometry.productShelf(food,item),scrollY));
    }
    private void showItemDetail(boolean food,int item,boolean inBag,int scrollY,Runnable returnAction){
        if(physics.resting())return;
        TownPage page=new TownPage("物品详情",BAG_BG,"#B18B66",false,returnAction);LinearLayout card=page.card;
        int tier=food?CareModel.FOOD_TIER[item]:CareModel.STORE_TIER[item];int count=(food?care.foodBag:care.storeBag)[item];
        long quoteWall=System.currentTimeMillis();int kind=food?WorkshopEconomy.FOOD:WorkshopEconomy.GOODS;int price=workshop.buyPrice(kind,item,quoteWall),bid=workshop.sellPrice(kind,item,quoteWall);String name=itemName(food,item);
        LinearLayout info=column();info.setPadding(uiDp(12),uiDp(12),uiDp(12),uiDp(12));info.setGravity(Gravity.CENTER_HORIZONTAL);info.setBackground(outlined("#FFFFFF","#EADFF0",19));info.setElevation(uiDp(3));
        ImageView icon=looseItemIcon(food,item);info.addView(icon,new LinearLayout.LayoutParams(uiDp(108),uiDp(108)));
        info.addView(centered(name,21,INK,true));TextView holdings=centered(CareModel.TIER_NAMES[tier]+" · 持有 ×"+count+" · "+CareModel.tokenLabel(price)+" Tokens",11,MUTED,false);info.addView(holdings);
        TextView description=textLine(CareModel.productDescription(food,item),14,color("#655473"),false);description.setLineSpacing(uiDp(3),1f);marginAdd(info,description,-2,12);
        groupHeading(info,"物品效果",null,"#A77FC9");
        TextView effects=textLine(itemEffect(food,item),13,color("#655473"),true);marginAdd(info,effects,-2,0);
        String extra=food?"正常食用：好感原始值 +"+(3+care.tier)+" · 心情 +"+(4+care.tier)+"。饱腹超过 100 会先确认。":CareModel.STORE_KIND[item]==0?"健康 +"+(2+care.tier*2)+" · 心情 +"+(5+care.tier)+"。":"心情 +"+(8+care.tier*3)+"；好感按当前档位养成倍率结算。";
        marginAdd(info,textLine(extra,12,color(MUTED),false),-2,5);marginAdd(card,info,-2,0);
        TextView ticker=centered(marketClock(quoteWall),11,"#7A9382",true);
        ShopSession session=new ShopSession(page,null,ticker,quoteWall);
        TextView use=pill(food?"喂给小龙":"给小龙使用","#795B98","#E9DDF5");
        if(inBag){marginAdd(card,use,38,6);pressable(use,()->useQuickItem(food,item,false));TextView tip=centered("返回背包，拖动物品图标到小龙身上使用。",12,"#90799F",false);marginAdd(card,tip,42,8);TextView back=pill("返回背包","#795B98","#E9DDF5");marginAdd(card,back,38,4);pressable(back,returnAction);}
        TextView buy=pill("","#795B98","#E9DDF5");if(!inBag){marginAdd(card,buy,38,8);if(care.tier>=tier)pressable(buy,()->{if(trade(kind,item,1,true,session.wall))session.sync();});}
        TextView sell=pill("","#A17B57","#F6E9D3");marginAdd(card,sell,38,5);pressable(sell,()->{if(trade(kind,item,1,false,session.wall))session.sync();});
        TextView wallet=centered("",12,"#9D713F",true);if(!inBag)marginAdd(card,wallet,-2,4);
        session.updates.add(()->{
            int have=workshop.count(care,kind,item);setChangedText(holdings,CareModel.TIER_NAMES[tier]+" · 持有 ×"+have+" · "+tokens(workshop.buyPrice(kind,item,session.wall)));
            setChangedText(buy,care.tier>=tier?"购买 · "+tokens(workshop.buyPrice(kind,item,session.wall)):"进化至 "+CareModel.TIER_NAMES[tier]+" 解锁");
            setChangedText(sell,"出售 1 件 · "+tokens(workshop.sellPrice(kind,item,session.wall)));setShown(sell,have>0);
            if(inBag)setShown(use,have>0);else setChangedText(wallet,"✦ "+tokens(care.coins));
        });
        marginAdd(card,ticker,28,4);session.updates.get(0).run();page.open(300,480);session.bind();
    }
    private void createGhost(boolean food,int item,float x,float y){
        clearGhost();ImageView icon=looseItemIcon(food,item);dragGhost=icon;
        dragGhostLayout=new WindowManager.LayoutParams(uiDp(78),uiDp(78),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);dragGhostLayout.gravity=Gravity.TOP|Gravity.LEFT;dragGhostLayout.alpha=.8f;dragGhostLayout.x=(int)x-uiDp(39);dragGhostLayout.y=(int)y-uiDp(39);
        try{wm.addView(dragGhost,dragGhostLayout);}catch(RuntimeException e){dragGhost=null;dragGhostLayout=null;}
    }
    private void moveGhost(float x,float y){if(dragGhost==null||dragGhostLayout==null)return;dragGhostLayout.x=(int)x-uiDp(39);dragGhostLayout.y=(int)y-uiDp(39);try{wm.updateViewLayout(dragGhost,dragGhostLayout);}catch(RuntimeException ex){clearGhost();}}
    private void clearGhost(){if(dragGhost!=null){try{wm.removeViewImmediate(dragGhost);}catch(RuntimeException ignored){}}dragGhost=null;dragGhostLayout=null;}
    private void useBagStore(int item){
        int kind=CareModel.STORE_KIND[item];int[] beforeStats=ActivityResult.stats(care);int result=care.useStore(item,System.currentTimeMillis());if(result==1)recordActivityResult(ActivityResult.interaction(kind==0?"bath":"gift","used",0,0,WorkshopEconomy.GOODS,item,-1,ActivityResult.changed(beforeStats,care)));if(result==1)recordChatEvent(kind==0?"bath":"gift",CareModel.STORE_NAME[item],kind==0?"洗干净啦":"收到礼物",true);saveCare();
        if(result!=1){say(result==-1?"还没解锁这件商品。":"背包里没有这件商品啦。");return;}
        wakeSleep(false);cancelCareTask();if(!(quickConsume&&quickTownOrigin!=null))clearPanel();physics.autoTime=0;physics.vx=physics.vy=0;
        if(physics.state==DragonPhysics.PEEK){physics.side=0;physics.state=DragonPhysics.IDLE;physics.y=maxY();}
        if(physics.state==DragonPhysics.RUN||physics.state==DragonPhysics.WALK)physics.state=DragonPhysics.IDLE;
        if(kind==0){int anim=CareModel.STORE_ANIMATION[item];pet.careScene(anim,anim==0?3900:6500);
            say(anim==0?lines.pick("plain_bath","好啦，用肥皂搓一搓小翅膀。","泡泡小小的，洗干净就好～"):lines.pick("lux_bath","哇，这么多香香的泡泡！","哼哼，本小姐要好好享受温泉。","小龙洗完香喷喷，舒服得眯起眼睛！","今天是高级沐浴时间～"));
        }else{if(care.tier>0)pet.tierScene(1,2800);else pet.react(4,PetView.HEART,3);
            say(lines.pick("gift","哇！这是给小龙的小礼物吗？","嘿嘿，认真收好啦！","礼物拆开啦，开心到尾巴打圈！"));}
    }
    private void addRow(LinearLayout card,String a,Runnable ac,String b,Runnable bc){
        LinearLayout row=new LinearLayout(overlayContext);row.setOrientation(LinearLayout.HORIZONTAL);row.setClipChildren(false);row.setClipToPadding(false);row.setPadding(uiDp(2),uiDp(3),uiDp(2),uiDp(5));
        LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,uiDp(43),1);left.rightMargin=uiDp(7);
        row.addView(menuButton(a,ac),left);
        row.addView(menuButton(b,bc),new LinearLayout.LayoutParams(0,uiDp(43),1));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,uiDp(51));lp.topMargin=uiDp(3);card.addView(row,lp);
    }
    private Button menuButton(String text,Runnable action){
        Button b=new Button(overlayContext);b.setText(PetFonts.accent(text,text.contains("  ")?text.indexOf("  ")+2:-1,color("#9681AE"),.77f));b.setTypeface(desktopFont());b.setTextSize(16*uiScale());b.setAllCaps(false);b.setTextColor(color("#443456"));b.setPadding(uiDp(4),0,uiDp(4),0);b.setMinHeight(0);b.setMinimumHeight(0);b.setElevation(uiDp(3));b.setStateListAnimator(null);
        GradientDrawable base=gradient("#F8F2FF","#EDE2F8",12);base.setStroke(uiDp(1),color("#E4D8F2"));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(color("#64B599D7")),base,null));

        b.setOnClickListener(v->action.run());return b;
    }

    private void toggleTilt(){} private void startSensors(){}private void stopSensors(){}
    private void setVisible(boolean show){
        if(root==null)return;visible=show;handler.removeCallbacks(frame);rewards.reset();lastUse=0;lastFrame=0;
        if(!show){stopWatching();pendingPhone=null;captureSerial++;phoneCapture=false;cancelPendingTap();autoChat.resetTransient();if(game!=null)closeActiveGame();lastSleepTick=0;saveCare();cancelCareTask();touching=false;if(escapeDrag)physics.interruptEscape(physics.x,physics.y,maxX(),maxY());escapeDrag=escapeTouch=dragged=false;dragShaken=false;dragShake.clear();stopSensors();handler.removeCallbacks(hold);clearPanel();pet.stop();root.setVisibility(View.INVISIBLE);if(physics.state==DragonPhysics.LIFT)physics.release(maxX(),screenMaxY(),14);}
        else {if(physics.state==DragonPhysics.REST&&restDeadline>0&&SystemClock.elapsedRealtime()>=restDeadline){physics.recall(maxX(),maxY());restDeadline=0;tiltRecovery=true;tsundereReturn=true;}
            restingHidden=physics.state==DragonPhysics.REST;root.setVisibility(View.VISIBLE);updateLayout();if(!restingHidden)pet.start();
            else scheduleRecover(restDeadline>0?Math.max(100,restDeadline-SystemClock.elapsedRealtime()):Math.max(1000,(long)(physics.restTime*1000)));startSensors();lastInteraction=SystemClock.uptimeMillis();nextIdle=lastInteraction+9000;nextWander=lastInteraction+12000;lastSleepTick=0;handler.post(frame);}
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);if(game!=null)closeActiveGame();refreshBounds();tiltModel.reset();physics.x=DragonPhysics.clamp(physics.x,0,maxX());physics.y=DragonPhysics.clamp(physics.y,0,maxY());updateLayout();}
    static void openChatGPT(Context c){try{java.awt.Desktop.getDesktop().browse(java.net.URI.create("https://chatgpt.com/"));}catch(Exception e){Toast.makeText(c,"无法打开 ChatGPT",Toast.LENGTH_SHORT).show();}}

    @Override public void stopSelf(){onDestroy();DesktopMain.desktop.close();System.exit(0);}
    @Override public void onDestroy(){stopWatching();chatDestroyed=true;chatExecutor.shutdownNow();cancelPendingTap();running=false;visible=false;if(game!=null)closeActiveGame();cancelCareTask();handler.removeCallbacks(frame);stopSensors();saveCare();clearPanel();added=false;handler.removeCallbacksAndMessages(null);
        if(pet!=null)pet.stop();if(root!=null)try{wm.removeViewImmediate(root);}catch(RuntimeException ignored){}
        root=null;super.onDestroy();}
}
