package com.peachice.whitedragon;
import java.lang.reflect.Method;
import java.util.Random;
import javax.swing.SwingUtilities;
public final class DesktopAutoRoutineTest {
    static void ok(boolean b,String detail){if(!b)throw new AssertionError(detail);}
    static Method method(String name,Class<?>... args)throws Exception{Method m=PetService.class.getDeclaredMethod(name,args);m.setAccessible(true);return m;}
    public static void main(String[] args)throws Exception{
        Throwable[] err={null};
        SwingUtilities.invokeAndWait(()->{
            PetService p=null;
            try{
                p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
                CareModel c=(CareModel)DesktopNavigationTest.field(p,"care");
                IdleRoutine routine=(IdleRoutine)DesktopNavigationTest.field(p,"idleRoutine");
                DragonPhysics physics=(DragonPhysics)DesktopNavigationTest.field(p,"physics");
                c.fullness=100;c.energy=95;c.health=85;c.knowledge=c.fitness=0;int coins=c.coins;
                long wall=System.currentTimeMillis(),now=android.os.SystemClock.uptimeMillis();Random rng=new Random(43);int task=-1;
                for(int i=0;i<50&&task<0;i++)task=routine.tick(1000,true,c,wall,rng);
                ok(task>=0,"eligible idle chooses actual task");
                Method queue=method("queueCareTask",int.class),update=method("updateCareTask",long.class,long.class);
                queue.invoke(p,task);physics.state=DragonPhysics.IDLE;update.invoke(p,now,wall);
                ok((Integer)DesktopNavigationTest.field(p,"careTask")==task&&routine.running(),"actual PetService enters queued idle animation routine");
                ok(c.knowledge==0&&c.fitness==0,"no reward at activity start");
                for(int i=1;i<110&&routine.running();i++)update.invoke(p,now+i*1000,wall+i*1000);
                ok(!routine.running()&&(Integer)DesktopNavigationTest.field(p,"careTask")==-1,"routine finishes and returns idle");
                ok(c.knowledge+c.fitness>0&&c.coins==coins&&c.fullness<=100,"normal activity increments, no automatic purchase");
                System.out.println("PASS DesktopAutoRoutine: actual service queue, animated routine start, real-duration stat updates, finite return to idle; no automatic food or tokens.");
            }catch(Throwable t){t.printStackTrace();err[0]=t;}finally{if(p!=null)p.onDestroy();}
        });
        System.exit(err[0]==null?0:1);
    }
}
