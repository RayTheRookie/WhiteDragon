package com.peachice.whitedragon;

import android.os.SystemClock;
import org.json.*;
import javax.swing.SwingUtilities;

/** Exercises the real menu forecast, start, zero-fee typed event, progress and completion on disposable save. */
public final class DesktopWorkshopBalanceTest {
    static void check(boolean v,String msg){if(!v)throw new AssertionError(msg);}
    static Object call(Object o,String n,Class<?>[] t,Object... args)throws Exception{return DesktopSleepFallTest.call(o,n,t,args);}
    static Object get(Object o,String n)throws Exception{return DesktopSleepFallTest.get(o,n);}
    static void set(Object o,String n,Object v)throws Exception{DesktopSleepFallTest.set(o,n,v);}
    static void run()throws Exception{
        PetService s=new PetService();s.onCreate();s.onStartCommand(new android.content.Intent(s,PetService.class),0,0);
        try{
            CareModel c=(CareModel)get(s,"care");WorkshopEconomy w=(WorkshopEconomy)get(s,"workshop");DragonPhysics p=(DragonPhysics)get(s,"physics");
            ChatContext journal=(ChatContext)get(s,"chatContext");journal.clearEvents();
            c.tier=3;c.fullness=c.fitness=c.health=c.mood=100;c.coins=0;w.rawBag[9]=w.rawBag[10]=1;w.toolBag[3]=1;
            int[] materials=(int[])get(s,"craftMaterials");materials[0]=9;materials[1]=10;materials[2]=-1;set(s,"craftTool",3);set(s,"craftQty",1);
            int[] expected=w.forecast(c,materials,3,1);
            check(expected[0]>0&&expected[1]>0&&expected[2]>0&&w.processingFee(c,materials,3,1)==0,"new task has time and care costs, never an extra token fee");
            call(s,"showWorkshop",new Class[0]);
            String text=(String)call(s,"craftForecast",new Class[0]);
            check(text.contains("丝带 ×1（库存 1）")&&text.contains("水晶碎片 ×1（库存 1）")&&text.contains("工时 "+call(s,"durationLabel",new Class[]{long.class},expected[0]*1000L))&&!text.contains("加工耗材")&&!text.contains("余额不足"),"actual visible forecast: "+text);
            w.rawBag[10]=0;call(s,"startCraft",new Class[0]);check(!w.busy()&&c.coins==0&&w.rawBag[9]==1&&w.rawBag[10]==0,"actual UI start rejects insufficient ingredients atomically");
            w.rawBag[10]=1;call(s,"startCraft",new Class[0]);
            check(w.busy()&&c.coins==0&&w.rawBag[9]==0&&w.rawBag[10]==0&&w.toolBag[3]==1&&c.fitness==100-expected[2]&&c.fullness==100-expected[1],"actual craft units and stats, zero-wallet start works");
            check(w.totalMs()==expected[0]*1000L&&w.jobUnitsPerSlot()==1,"real new timer and material units");
            String active=(String)call(s,"workshopStatus",new Class[0]);
            check(active.contains("已扣材料：丝带 ×1、水晶碎片 ×1"),"actual in-flight forecast: "+active);
            String snap=journal.snapshot(c,"peek","workshop",System.currentTimeMillis());
            String req=(String)call(s,"phoneEnvelope",new Class[]{String.class,boolean.class,String.class,String.class},ChatContext.automaticEnvelope("interaction",snap),true,null,null);
            JSONObject pc=new JSONObject(req).getJSONObject("pet_context");
            JSONObject job=pc.getJSONObject("world").getJSONObject("workshop");
            check(job.getInt("material_units_per_slot")==1&&job.getInt("batch_qty")==1&&job.getJSONArray("materials").length()==2,"actual world schema preserves one material per slot");
            JSONArray events=pc.getJSONArray("pending_activity_results");boolean noFee=false;
            for(int i=0;i<events.length();i++){JSONObject e=events.getJSONObject(i);if("workshop".equals(e.optString("activity_id"))&&"started".equals(e.optString("outcome")))noFee=e.getJSONObject("game_tokens").getInt("spent")==0;}
            check(noFee,"actual zero-fee expense enters typed event journal");
            long now=SystemClock.uptimeMillis();p.state=DragonPhysics.PEEK;
            for(int i=0;i<expected[0]&&w.busy();i++)call(s,"updateWorkshop",new Class[]{long.class,long.class,boolean.class},now+i*1000L,1000L,true);
            check(!w.busy()&&c.storeBag[7]==1&&w.discovered(16)&&c.coins==0,"actual active time to unique product, no extra fee");
            System.out.println("DesktopWorkshopBalanceTest: real UI forecast/start, ingredient rejection, zero-token start, typed spend, dynamic active completion passed.");
        }finally{s.onDestroy();}
    }
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
}
