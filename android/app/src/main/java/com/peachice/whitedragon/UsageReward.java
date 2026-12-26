package com.peachice.whitedragon;
import android.app.AppOpsManager;
import android.app.usage.*;
import android.content.Context;
import android.os.*;
/** Only tracks ChatGPT activity-resumed intervals during the visible service session. */
final class UsageReward {
    static final String TARGET="com.openai.chatgpt";
    private final Context ctx; private final UsageStatsManager usage;
    private long last=0; private final UsageClock clock=new UsageClock();
    UsageReward(Context c){ctx=c;usage=c.getSystemService(UsageStatsManager.class);}
    static boolean allowed(Context c){
        AppOpsManager ops=c.getSystemService(AppOpsManager.class);if(ops==null)return false;
        try{return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.getPackageName())==AppOpsManager.MODE_ALLOWED;}catch(RuntimeException e){return false;}
    }
    void reset(){last=0;clock.reset();}
    private UsageEvents events(long from,long to){
        if(Build.VERSION.SDK_INT>=35)return usage.queryEvents(new UsageEventsQuery.Builder(from,to).setPackageNames(TARGET).setEventTypes(1,2,23).build());
        return usage.queryEvents(from,to);
    }
    long poll(boolean interactive){
        if(!interactive||usage==null||!allowed(ctx)){reset();return 0;}
        long now=System.currentTimeMillis();
        if(now<=last||now-last>60000){last=0;clock.reset();}
        long from=last==0?now-3600000:last;
        try{
            UsageEvents es=events(from,now);if(es==null){reset();return 0;}
            clock.begin(last==0?now:last,now);
            UsageEvents.Event ev=new UsageEvents.Event();
            while(es.hasNextEvent()){
                es.getNextEvent(ev);if(!TARGET.equals(ev.getPackageName()))continue;
                int typ=ev.getEventType();if(typ!=1&&typ!=2&&typ!=23)continue;
                clock.event(typ,ev.getClassName(),ev.getTimeStamp());
            }
            last=now;return Math.max(0,Math.min(60000,clock.finish()));
        }catch(RuntimeException e){reset();return 0;}
    }
}
