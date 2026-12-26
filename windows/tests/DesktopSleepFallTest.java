package com.peachice.whitedragon;

import com.peachice.whitedragon.desktop.WindowsDesktop;
import com.peachice.whitedragon.desktop.WindowsDesktop.*;
import android.os.SystemClock;
import java.lang.reflect.*;
import java.util.List;
import javax.swing.SwingUtilities;

/** Exercises the actual host frame with synthetic desktop snapshots, isolated save and real renderer state. */
public final class DesktopSleepFallTest {
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    static void eq(float a,float b,String why){check(Math.abs(a-b)<.025f,why+": "+a+" != "+b);}
    static Field f(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    static Object get(Object o,String n)throws Exception{return f(o.getClass(),n).get(o);}
    static void set(Object o,String n,Object v)throws Exception{f(o.getClass(),n).set(o,v);}
    static Object call(Object o,String n,Class<?>[] t,Object... a)throws Exception{Method m=o.getClass().getDeclaredMethod(n,t);m.setAccessible(true);return m.invoke(o,a);}
    static Snapshot snap(Window... windows){
        Rect r=new Rect(0,0,1280,720);
        return new Snapshot(r,List.of(new Monitor("test",r,r,true)),List.of(windows),List.of(),"",0,-1,false,System.currentTimeMillis(),true);
    }
    static void cache(Snapshot s)throws Exception{f(WindowsDesktop.class,"cache").set(DesktopMain.desktop,s);}
    static void frame(PetService s,Snapshot snapshot)throws Exception{
        cache(snapshot);set(s,"lastFrame",SystemClock.uptimeMillis()-25);
        ((Runnable)get(s,"frame")).run();
    }
    static void sample(PetService s,long when)throws Exception{call(s,"desktopPhysics",new Class<?>[]{long.class,float.class},when,.016f);}
    static void nap(PetService s,PetView v)throws Exception{
        call(s,"beginSleep",new Class<?>[]{boolean.class},false);
        check((Boolean)get(s,"sleeping")&&(Boolean)get(v,"asleep"),"nap really begun");
        check((Long)get(s,"autoNapWakeAt")>0&&(Long)get(s,"lastSleepTick")>0,"sleep clocks active");
    }
    static void awake(PetService s,PetView v)throws Exception{
        check(!(Boolean)get(s,"sleeping")&&!(Boolean)get(v,"asleep"),"service and renderer awake (no ZZZ)");
        check(!(Boolean)get(s,"edgeSleeping")&&!(Boolean)get(s,"edgeNapPending"),"no edge nap pending");
        check(!(Boolean)get(v,"edgeSleeping"),"edge sleep renderer cleared");
        check((Long)get(s,"autoNapWakeAt")==0&&(Long)get(s,"lastSleepTick")==0&&(Long)get(s,"sleepStart")==0,"all nap timers zero");
    }
    static void landOn(PetService s,DragonPhysics ph,Window w)throws Exception{
        cache(snap(w));sample(s,SystemClock.uptimeMillis());
        ph.start(200,30);ph.state=DragonPhysics.FALL;ph.y=430;
        call(s,"desktopAfterStep",new Class<?>[]{long.class,float.class,float.class,boolean.class},SystemClock.uptimeMillis(),200f,30f,false);
        check((Long)get(s,"surfaceId")==w.id()&&ph.state==DragonPhysics.LAND,"actual swept window landing");
    }
    static void run()throws Exception{
        PetService s=new PetService();s.onCreate();s.onStartCommand(new android.content.Intent(s,PetService.class),0,0);
        try{
            DragonPhysics ph=(DragonPhysics)get(s,"physics");PetView v=(PetView)get(s,"pet");
            CareModel care=(CareModel)get(s,"care");care.tier=0;care.fullness=100;care.energy=20;
            set(s,"lastUse",SystemClock.uptimeMillis());set(s,"nextWander",Long.MAX_VALUE);
            Window ledge=new Window(17,"sleep ledge","test",new Rect(125,410,510,225));
            landOn(s,ph,ledge);nap(s,v);
            care.sleepCredit=4900;long before=care.sleepMillis;int energy=care.energy;
            set(s,"lastSleepTick",SystemClock.uptimeMillis()-300);frame(s,snap(ledge));
            check((Boolean)get(s,"sleeping")&&care.sleepMillis>before&&care.energy==energy+1,"stable supported nap accrues actual sleep credit");
            float x=ph.x,y=ph.y;
            Window moved=new Window(17,"sleep ledge","test",new Rect(165,455,510,205));
            frame(s,snap(moved));eq(ph.x,x+40,"valid moved window follows once");eq(ph.y,y+45,"valid moved window follows height");
            check((Boolean)get(s,"sleeping")&&(Boolean)get(v,"asleep"),"stable moved support does not interrupt nap");
            frame(s,snap(moved));eq(ph.x,x+40,"no duplicate support shift");
            // An ephemeral missing window is explicitly retained by the existing grace period.
            frame(s,snap());check((Boolean)get(s,"sleeping")&&(Long)get(s,"surfaceId")==17L,"transient gap retains sleep/support");
            set(s,"surfaceMissingSince",SystemClock.uptimeMillis()-200);
            y=ph.y;long sleep=care.sleepMillis,credit=care.sleepCredit;energy=care.energy;
            float floor=(Float)call(s,"screenMaxY",new Class<?>[0]);
            frame(s,snap());awake(s,v);
            check((Long)get(s,"surfaceId")==0L&&ph.state==DragonPhysics.FALL&&(Integer)get(v,"state")==DragonPhysics.FALL,"lost window enters actual fall and fall renderer");
            check(ph.y>y&&ph.y<floor&&ph.vy>0,"no teleport: gravity begins moving down from old ledge");
            int previous=ph.state,lands=0,landFrames=0;long landClock=-1;
            for(int i=0;i<150;i++){
                float prior=ph.y;frame(s,snap());awake(s,v);
                check(care.sleepMillis==sleep&&care.sleepCredit==credit&&care.energy==energy,"no falling or landing sleep accrual");
                check(ph.y>=prior-.02f&&ph.y<=floor+.02f,"bounded monotonic downward fall");
                if(ph.state==DragonPhysics.LAND){
                    if(previous!=DragonPhysics.LAND){lands++;landClock=(Long)get(v,"stateStart");}
                    check((Integer)get(v,"state")==DragonPhysics.LAND&&(Long)get(v,"stateStart")==landClock,"one-shot actual renderer LAND clock");
                    landFrames++;
                }
                previous=ph.state;
                if(ph.state==DragonPhysics.IDLE&&lands>0)break;
            }
            eq(ph.y,floor,"exact final screen floor");
            check(lands==1&&landFrames>=5&&ph.state==DragonPhysics.IDLE&&(Integer)get(v,"state")==DragonPhysics.IDLE,"one landing animation then awake IDLE");
            for(int i=0;i<20;i++)frame(s,snap());awake(s,v);
            check(care.sleepMillis==sleep&&care.sleepCredit==credit&&care.energy==energy,"no immediate re-sleep");
            // Normal idle logic may put her back to bed later, not a stale fall timer.
            set(s,"lastInteraction",SystemClock.uptimeMillis()-70000);set(s,"lastRoutineFinished",0L);
            set(s,"sessionTouches",0);set(s,"sessionBegan",SystemClock.uptimeMillis());set(s,"nextWander",Long.MAX_VALUE);
            frame(s,snap());check((Boolean)get(s,"sleeping"),"normal idle can sleep again");
            call(s,"wakeSleep",new Class<?>[]{boolean.class},false);awake(s,v);
            // A moved window can retain its identity yet leave the exposed desktop entirely.
            landOn(s,ph,ledge);nap(s,v);
            Window offscreen=new Window(17,"sleep ledge","test",new Rect(1800,410,510,225));
            frame(s,snap(offscreen));check((Boolean)get(s,"sleeping")&&(Long)get(s,"surfaceId")==17L,"out-of-view moved window grace");
            set(s,"surfaceMissingSince",SystemClock.uptimeMillis()-200);
            float oldHeight=ph.y;long oldSleep=care.sleepMillis;
            frame(s,snap(offscreen));awake(s,v);
            check((Long)get(s,"surfaceId")==0L&&ph.state==DragonPhysics.FALL&&ph.y>oldHeight&&ph.y<floor&&care.sleepMillis==oldSleep,"same moved-out window loses actual support and wakes");
            // The same loss method is called inside each desktopAfterStep when a ledge is no longer exposed.
            landOn(s,ph,ledge);nap(s,v);sleep=care.sleepMillis;
            set(s,"desktopSnapshot",snap());set(s,"surfaceMissingSince",-1L);
            call(s,"desktopAfterStep",new Class<?>[]{long.class,float.class,float.class,boolean.class},SystemClock.uptimeMillis(),ph.x,ph.y,false);
            awake(s,v);check(ph.state==DragonPhysics.FALL&&care.sleepMillis==sleep,"substep support loss wakes state immediately");
            // At a ledge the same height as the actual screen floor, removal does not create an airborne nap.
            ph.start(200,floor);set(s,"surfaceFloor",floor);set(s,"surfaceId",18L);nap(s,v);
            call(s,"clearDesktopSurface",new Class<?>[]{boolean.class},true);
            check((Boolean)get(s,"sleeping")&&ph.state==DragonPhysics.IDLE,"no fall when real floor remains");
            call(s,"wakeSleep",new Class<?>[]{boolean.class},false);awake(s,v);
        }finally{s.onDestroy();}
    }
    public static void main(String[] args)throws Exception{
        try{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception e){throw new RuntimeException(e);}});System.out.println("PASS supported sleeping, valid move, transient grace, true wake/timers/credit on vanished support, actual FALL→LAND→IDLE once, no re-sleep until normal idle, substep loss and unchanged floor sleep");System.exit(0);}
        catch(Throwable e){e.printStackTrace();System.exit(1);}
    }
}
