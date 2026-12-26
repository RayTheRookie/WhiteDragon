package com.peachice.whitedragon;

import org.json.*;
import android.os.SystemClock;
import java.util.Random;
import javax.swing.SwingUtilities;

/** Actual service activity lifecycle through scheduler, model ticks, journal and explicit cancellation. */
public final class DesktopActivityJournalTest {
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    static JSONArray journal(PetService s,CareModel care)throws Exception{
        ChatContext c=(ChatContext)DesktopSleepFallTest.get(s,"chatContext");
        return new JSONObject(c.snapshot(care,"idle","idle",System.currentTimeMillis())).getJSONArray("pending_activity_results");
    }
    static void event(JSONArray a,int index,String id,String outcome)throws Exception{
        JSONObject e=a.getJSONObject(index);
        check(id.equals(e.getString("activity_id"))&&outcome.equals(e.getString("outcome")),id+" "+outcome+": "+e);
    }
    static void run()throws Exception{
        PetService s=new PetService();s.onCreate();s.onStartCommand(new android.content.Intent(s,PetService.class),0,0);
        try{
            CareModel c=(CareModel)DesktopSleepFallTest.get(s,"care");
            DragonPhysics ph=(DragonPhysics)DesktopSleepFallTest.get(s,"physics");
            ChatContext ctx=(ChatContext)DesktopSleepFallTest.get(s,"chatContext");ctx.clearEvents();
            IdleRoutine idle=(IdleRoutine)DesktopSleepFallTest.get(s,"idleRoutine");
            c.knowledge=100;c.energy=45;c.fullness=40;c.health=90;c.fitness=10;c.walkMillis=29000;
            long wall=System.currentTimeMillis(),now=SystemClock.uptimeMillis();
            Random rng=new Random(14);int kind=-1;
            for(int i=0;i<60&&kind<0;i++)kind=idle.tick(1000,true,c,wall,rng);
            check(kind==CareModel.WALK,"actual idle scheduler selects walk");
            ph.state=DragonPhysics.IDLE;
            DesktopSleepFallTest.call(s,"queueCareTask",new Class[]{int.class},kind);
            DesktopSleepFallTest.call(s,"updateCareTask",new Class[]{long.class,long.class},now,wall);
            JSONArray a=journal(s,c);check(a.length()==1,"start only");event(a,0,"walk","started");
            int fitness=c.fitness,energy=c.energy,fullness=c.fullness;
            for(int i=0;i<100&&idle.running();i++){
                now+=1000;wall+=1000;
                DesktopSleepFallTest.call(s,"updateCareTask",new Class[]{long.class,long.class},now,wall);
            }
            check(!idle.running()&&(Integer)DesktopSleepFallTest.get(s,"careTask")==-1,"auto completed");
            a=journal(s,c);check(a.length()==2,"exactly one start and completion");event(a,1,"walk","completed");
            JSONObject delta=a.getJSONObject(1).getJSONObject("actual_stat_delta");
            check(delta.getInt("fitness")==c.fitness-fitness&&delta.getInt("energy")==c.energy-energy&&delta.getInt("fullness")==c.fullness-fullness&&delta.getInt("fitness")>0,"only actual care tick deltas");
            ph.state=DragonPhysics.IDLE;
            DesktopSleepFallTest.call(s,"queueCareTask",new Class[]{int.class},CareModel.WALK);
            DesktopSleepFallTest.call(s,"cancelCareTask",new Class[0]);
            check(journal(s,c).length()==2,"queued but not started activity never claims completion or cancellation");
            DesktopSleepFallTest.call(s,"queueCareTask",new Class[]{int.class},CareModel.WALK);
            DesktopSleepFallTest.call(s,"updateCareTask",new Class[]{long.class,long.class},now,wall);
            c.walkMillis=59000;
            DesktopSleepFallTest.call(s,"updateCareTask",new Class[]{long.class,long.class},now+1000,wall+1000);
            DesktopSleepFallTest.call(s,"cancelCareTask",new Class[0]);
            a=journal(s,c);check(a.length()==4,"manual start+one cancellation");event(a,2,"walk","started");event(a,3,"walk","cancelled");
            check(a.getJSONObject(3).getJSONObject("actual_stat_delta").getInt("fitness")==1,"cancelled activity retains earned actual delta");
            DesktopSleepFallTest.call(s,"cancelCareTask",new Class[0]);check(journal(s,c).length()==4,"idempotent cancel");
            ph.state=DragonPhysics.IDLE;DesktopSleepFallTest.call(s,"queueCareTask",new Class[]{int.class},CareModel.WALK);
            DesktopSleepFallTest.call(s,"updateCareTask",new Class[]{long.class,long.class},now+1000,wall+1000);
            c.fullness=0;DesktopSleepFallTest.call(s,"updateCareTask",new Class[]{long.class,long.class},now+2000,wall+2000);
            a=journal(s,c);event(a,4,"walk","started");event(a,5,"walk","ended");
            check(a.getJSONObject(5).getJSONObject("actual_stat_delta").getInt("fitness")==0,"refused tick adds no stat");
            ph.state=DragonPhysics.IDLE;DesktopSleepFallTest.call(s,"beginSleep",new Class[]{boolean.class},false);
            a=journal(s,c);event(a,6,"sleep","started");
            DesktopSleepFallTest.call(s,"wakeSleep",new Class[]{boolean.class},false);
            a=journal(s,c);event(a,7,"sleep","woke");check(a.getJSONObject(7).getJSONObject("actual_stat_delta").getInt("energy")==0,"no unearned sleep reward");
            System.out.println("DesktopActivityJournalTest: actual idle scheduler and start/complete/cancel/ended, earned stat deltas only, queued cancellation, sleep start+wake passed.");
        }finally{s.onDestroy();}
    }
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception ex){throw new RuntimeException(ex);}});System.exit(0);}
}
