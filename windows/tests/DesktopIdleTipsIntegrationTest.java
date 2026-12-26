package com.peachice.whitedragon;
import android.view.View;
import javax.swing.SwingUtilities;
import java.lang.reflect.*;
import java.util.*;

/** Exercises genuine frame-driven idle speech, then tests the static exclusion gate. */
public final class DesktopIdleTipsIntegrationTest {
    static Field field(Object owner,String key)throws Exception{Field f=owner.getClass().getDeclaredField(key);f.setAccessible(true);return f;}
    static void set(Object owner,String key,Object value)throws Exception{field(owner,key).set(owner,value);}
    static Object get(Object owner,String key)throws Exception{return field(owner,key).get(owner);}
    static Method method(String name,Class<?>... args)throws Exception{Method m=PetService.class.getDeclaredMethod(name,args);m.setAccessible(true);return m;}
    static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
    static boolean ready(PetService p,long now,long wall)throws Exception{return (Boolean)method("idleTipReady",boolean.class,long.class,long.class).invoke(p,true,now,wall);}
    static void block(PetService p,String key,long now,long wall)throws Exception{
        boolean original=(Boolean)get(p,key);set(p,key,true);check(!ready(p,now,wall),key+" must block");set(p,key,original);
    }
    public static void main(String[] args)throws Exception{
        Throwable[] err={null};SwingUtilities.invokeAndWait(()->{PetService p=null;try{
            p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
            CareModel c=(CareModel)get(p,"care");DragonPhysics physics=(DragonPhysics)get(p,"physics");
            c.fullness=c.energy=c.health=100;c.tier=3;
            long wall=System.currentTimeMillis(),now=android.os.SystemClock.uptimeMillis();
            set(p,"lastInteraction",now-10000);set(p,"behaviorInteraction",now-10000);
            set(p,"lastRoutineFinished",now);set(p,"nextIdle",now+120000);set(p,"nextWander",now+120000);
            set(p,"nextPushProbe",now+120000);set(p,"lastFrame",now);
            float maxY=((Number)method("maxY").invoke(p)).floatValue();physics.start(((Number)method("maxX").invoke(p)).floatValue()/2,maxY);
            check(ready(p,now,wall),"static eligible fixture");
            for(String flag:new String[]{"sleeping","touching","dragged","menu","chatBusy","phoneCapture","edgeNapPending","overfed","tiltRecovery"})block(p,flag,now,wall);
            for(int state:new int[]{DragonPhysics.LIFT,DragonPhysics.FALL,DragonPhysics.WALK,DragonPhysics.DIZZY,DragonPhysics.SULK,DragonPhysics.PEEK}){
                physics.state=state;check(!ready(p,now,wall),"motion state "+state);
            }
            physics.state=DragonPhysics.IDLE;physics.settling=true;check(!ready(p,now,wall),"settling");physics.settling=false;
            c.fullness=CareModel.HUNGER_LOW-1;check(!ready(p,now,wall),"hungry");c.fullness=100;
            set(p,"careTask",CareModel.READ);check(!ready(p,now,wall),"routine active");set(p,"careTask",-1);
            set(p,"lastInteraction",now);check(!ready(p,now,wall),"recent interaction");set(p,"lastInteraction",now-10000);
            check(!(Boolean)method("idleTipReady",boolean.class,long.class,long.class).invoke(p,false,now,wall),"unstable");
            // Seed an imminent, deterministic substitution; the frame must reveal it via actual comic bubble.
            IdleDragonTips tips=null;String expected=null;
            for(long seed=0;seed<100;seed++){
                IdleDragonTips probe=new IdleDragonTips(seed);for(int i=0;i<3;i++)probe.pick("ordinary",3,false,true);
                String candidate=probe.pick("ordinary",3,false,true);
                if(!candidate.equals("ordinary")){expected=candidate;tips=new IdleDragonTips(seed);break;}
            }
            check(tips!=null,"deterministic seed");
            for(int i=0;i<3;i++)tips.pick("ordinary",3,false,true);
            set(p,"idleTips",tips);
            TierBehavior tier=(TierBehavior)get(p,"tierBehavior");
            set(tier,"activeTier",3);set(tier,"phase",0);set(tier,"remaining",0L);set(tier,"last",now-100);
            ((Runnable)get(p,"frame")).run();
            View bubble=(View)get(p,"panel");check(bubble instanceof ComicBubble,"actual WAVE should show comic bubble");
            check(expected.equals(bubble.getToolTipText()),"real idle utterance substituted");
            check(!ready(p,now,wall),"active speech/scene cannot substitute another tip");
            check(c.tier==3&&c.fullness==100,"no tier/food changes");
            System.out.println("PASS DesktopIdleTipsIntegration: actual frame WAVE comic bubble, all state/motion exclusions, no new care mutations.");
        }catch(Throwable t){err[0]=t;t.printStackTrace();}finally{if(p!=null)p.onDestroy();}});System.exit(err[0]==null?0:1);
    }
}
