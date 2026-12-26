package com.peachice.whitedragon;
import java.lang.reflect.*;
import java.awt.image.BufferedImage;
import javax.swing.SwingUtilities;

/** Drives the same long press and frame loop as the desk pet without a native window. */
public final class DesktopMenuMotionTest {
    static Field field(Class<?> type,String n)throws Exception{Field f=type.getDeclaredField(n);f.setAccessible(true);return f;}
    static Object get(Object o,String n)throws Exception{return field(o.getClass(),n).get(o);}
    static void set(Object o,String n,Object v)throws Exception{field(o.getClass(),n).set(o,v);}
    static Method method(Class<?> type,String n,Class<?>... args)throws Exception{Method m=type.getDeclaredMethod(n,args);m.setAccessible(true);return m;}
    static void call(PetService p,String n)throws Exception{method(PetService.class,n).invoke(p);}
    static void ok(boolean b,String s){if(!b)throw new AssertionError(s);}
    static void open(PetService p)throws Exception{set(p,"touching",true);set(p,"dragged",false);((Runnable)get(p,"hold")).run();ok((Boolean)get(p,"menu")&&!(Boolean)get(p,"touching"),"long press leaves a menu, not a stuck drag");}
    static void step(PetService p)throws Exception{set(p,"lastFrame",android.os.SystemClock.uptimeMillis()-125L);((Runnable)get(p,"frame")).run();}
    static int imageHash(PetView view){BufferedImage img=new BufferedImage(Math.max(1,view.getWidth()),Math.max(1,view.getHeight()),BufferedImage.TYPE_INT_ARGB);java.awt.Graphics2D g=img.createGraphics();view.paint(g);g.dispose();return java.util.Arrays.hashCode(img.getRGB(0,0,img.getWidth(),img.getHeight(),null,0,img.getWidth()));}
    public static void main(String[] args)throws Exception{final Throwable[] fail={null};SwingUtilities.invokeAndWait(()->{PetService p=null;try{
        p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        CareModel c=(CareModel)get(p,"care");DragonPhysics physics=(DragonPhysics)get(p,"physics");PetView view=(PetView)get(p,"pet");
        c.fullness=100;c.energy=100;c.health=100;c.knowledge=0;
        Method queue=method(PetService.class,"queueCareTask",int.class),update=method(PetService.class,"updateCareTask",long.class,long.class);
        float mx=(Float)method(PetService.class,"maxX").invoke(p),my=(Float)method(PetService.class,"maxY").invoke(p);
        physics.start(mx*.5f,my);physics.state=DragonPhysics.IDLE;
        long now=android.os.SystemClock.uptimeMillis(),wall=System.currentTimeMillis();
        queue.invoke(p,CareModel.READ);physics.state=DragonPhysics.IDLE;update.invoke(p,now,wall);
        long routineStart=(Long)get(view,"routineStart");int routineVariant=(Integer)get(view,"routineVariant");
        int initial=imageHash(view);
        open(p);Object menu=get(p,"panel");
        ok((Integer)get(p,"careTask")==CareModel.READ&&(Integer)get(view,"routineVariant")==routineVariant,"opening resets read routine");
        Thread.sleep(500);
        long after=android.os.SystemClock.uptimeMillis();update.invoke(p,after,System.currentTimeMillis());
        step(p);int during=imageHash(view);
        ok((Long)get(view,"routineStart")==routineStart&&c.readMillis>0&&get(p,"panel")==menu,"read clock or menu interrupted");
        ok(initial!=during,"actual rendered read frame unchanged");
        call(p,"onTap");ok(!(Boolean)get(p,"menu")&&(Integer)get(p,"careTask")==CareModel.READ,"closing interrupted read");
        long before=c.readMillis;Thread.sleep(500);update.invoke(p,android.os.SystemClock.uptimeMillis(),System.currentTimeMillis());
        ok(c.readMillis>before&&(Long)get(view,"routineStart")==routineStart,"read stopped after close");
        call(p,"cancelCareTask");physics.start(mx*.5f,my);physics.state=DragonPhysics.IDLE;
        queue.invoke(p,CareModel.WALK);physics.state=DragonPhysics.IDLE;update.invoke(p,android.os.SystemClock.uptimeMillis(),System.currentTimeMillis());
        open(p);float auto=physics.autoTime;float x=physics.x;step(p);
        ok((Integer)get(p,"careTask")==CareModel.WALK&&(physics.autoTime<auto||physics.x!=x),"walk trajectory froze in menu");
        call(p,"clearPanel");call(p,"cancelCareTask");physics.start(mx*.5f,my);physics.state=DragonPhysics.IDLE;
        method(PetService.class,"beginSleep",boolean.class).invoke(p,true);long sleep=(Long)get(view,"sleepClock");open(p);
        set(p,"lastSleepTick",android.os.SystemClock.uptimeMillis()-500L);long sleepBefore=c.sleepMillis;step(p);
        ok((Boolean)get(p,"sleeping")&&(Long)get(view,"sleepClock")==sleep&&c.sleepMillis>sleepBefore,"menu interrupted sleep");
        call(p,"onTap");ok(!(Boolean)get(p,"menu")&&(Boolean)get(p,"sleeping"),"closing menu woke sleeping pet");
        System.out.println("PASS DesktopMenuMotion: long press preserves study frames/clock, task time, walk trajectory and sleep; ordinary menu stays open, closing does not reset.");
    }catch(Throwable e){fail[0]=e;e.printStackTrace();}finally{if(p!=null)p.onDestroy();}});System.exit(fail[0]==null?0:1);}
}
