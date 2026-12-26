package com.peachice.whitedragon;

import android.app.KeyguardManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.provider.AlarmClock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.json.JSONObject;

/** On-demand local phone helpers. No arbitrary URI/Intent execution, package listing upload,
 * or background collection. Alarm/timer intents always keep the system UI visible. */
final class PhoneTools {
    private PhoneTools(){}
    private static final long LOOKBACK=30L*60L*1000L;
    static boolean validAlarm(int hour,int minute){return hour>=0&&hour<24&&minute>=0&&minute<60;}
    // Android Clock supports at most 24 hours for ACTION_SET_TIMER.
    static boolean validTimer(int seconds){return seconds>=1&&seconds<=86400;}
    static String foregroundLabel(Context c){
        if(c==null||!UsageReward.allowed(c))return "";
        try {
            PowerManager power=c.getSystemService(PowerManager.class);
            KeyguardManager lock=c.getSystemService(KeyguardManager.class);
            if(power==null||!power.isInteractive()||(lock!=null&&lock.isKeyguardLocked()))return "";
            UsageStatsManager manager=c.getSystemService(UsageStatsManager.class);
            if(manager==null)return "";
            long now=System.currentTimeMillis();
            UsageEvents events=manager.queryEvents(Math.max(0,now-LOOKBACK),now);
            if(events==null)return "";
            UsageEvents.Event event=new UsageEvents.Event();
            String recent="";
            long at=0;
            while(events.hasNextEvent()){
                events.getNextEvent(event);
                String name=event.getPackageName();
                if(name==null||event.getTimeStamp()<at)continue;
                // 1 = activity resumed, 2 = activity paused, 23 = activity stopped.
                // Event types are compatible with API 26 MOVE_TO_FOREGROUND/BACKGROUND.
                int kind=event.getEventType();
                if(kind==1){recent=name;at=event.getTimeStamp();}
                else if((kind==2||kind==23)&&recent.equals(name)){recent="";at=event.getTimeStamp();}
            }
            if(recent.isEmpty()||recent.equals(c.getPackageName())||
                    recent.equals("android")||recent.equals("com.android.systemui")||
                    recent.equals("com.android.settings"))return "";
            PackageManager pm=c.getPackageManager();
            // Only reveal a user-launchable application's display label, not an internal package ID.
            if(pm.getLaunchIntentForPackage(recent)==null)return "";
            return ChatContext.bounded(pm.getApplicationLabel(pm.getApplicationInfo(recent,0)).toString(),80);
        }catch(Exception ignored){return "";}
    }
    static String status(Context c,boolean foregroundEnabled){
        JSONObject out=new JSONObject();
        try {
            Intent b=c.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
            int scale=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
            if(level>=0&&scale>0)out.put("battery_percent",Math.max(0,Math.min(100,Math.round(level*100f/scale))));
            int charging=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
            if(charging>=0)out.put("charging",charging==BatteryManager.BATTERY_STATUS_CHARGING||charging==BatteryManager.BATTERY_STATUS_FULL);
            out.put("local_time",DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.now().atZone(ZoneId.systemDefault())));
            if(foregroundEnabled){String name=foregroundLabel(c);if(!name.isEmpty())out.put("foreground_app",name);}
        }catch(Exception ignored){}
        return out.toString();
    }
    private static final class LaunchTarget{
        final String label;final Intent intent;
        LaunchTarget(String label,Intent intent){this.label=label;this.intent=intent;}
    }
    private static LaunchTarget resolve(Context c,String target){
        if(target==null||target.trim().isEmpty()||target.length()>160)return null;
        String wanted=target.trim();
        // Restrict to exact labels or package names from launcher-discoverable activities.
        // Multiple matching packages must be disambiguated by the human, not guessed.
        try{
            PackageManager pm=c.getPackageManager();
            Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            Map<String,LaunchTarget> candidates=new LinkedHashMap<>();
            java.util.Set<String> ambiguous=new java.util.HashSet<>();
            for(ResolveInfo info:pm.queryIntentActivities(query,0)){
                if(info.activityInfo==null||!info.activityInfo.exported||!info.activityInfo.enabled)continue;
                String pkg=info.activityInfo.packageName;
                if(pkg==null||pkg.equals(c.getPackageName()))continue;
                CharSequence app=pm.getApplicationLabel(info.activityInfo.applicationInfo),activity=info.loadLabel(pm);
                String label=app==null?"":app.toString().trim(),activityLabel=activity==null?"":activity.toString().trim();
                if(!wanted.equals(pkg)&&!wanted.equalsIgnoreCase(label)&&!wanted.equalsIgnoreCase(activityLabel))continue;
                Intent launch=pm.getLaunchIntentForPackage(pkg);
                if(launch==null)continue;
                // getLaunchIntentForPackage may choose CATEGORY_INFO. Require actual launcher as queried.
                Intent explicit=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                explicit.setComponent(new ComponentName(pkg,info.activityInfo.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                String shown=label.isEmpty()?activityLabel:label;
                if(shown.isEmpty())continue;
                boolean packageOrApp=wanted.equals(pkg)||wanted.equalsIgnoreCase(label);
                if(packageOrApp){
                    // For an exact app/package match, use the normal launcher entry only, if it
                    // is itself a launcher activity in the query results.
                    if(launch.getComponent()==null||!launch.getComponent().equals(explicit.getComponent()))continue;
                }
                LaunchTarget old=candidates.get(pkg);
                if(old!=null&&!old.intent.getComponent().equals(explicit.getComponent()))ambiguous.add(pkg);
                else candidates.put(pkg,new LaunchTarget(shown,explicit));
            }
            return candidates.size()==1&&ambiguous.isEmpty()?candidates.values().iterator().next():null;
        }catch(Exception ignored){return null;}
    }
    static String describeOpen(Context c,String target){LaunchTarget resolved=resolve(c,target);return resolved==null?"":resolved.label;}
    static String openApp(Context c,String target){
        LaunchTarget launch=resolve(c,target);
        if(launch==null)return "找不到唯一对应的可启动应用，请提供准确应用名。";
        try{c.startActivity(launch.intent);return "已请求打开 "+launch.label+"。";}
        catch(RuntimeException e){return "系统未能打开该应用，请手动尝试。";}
    }
    private static String safeLabel(String label){return ChatContext.bounded(label==null?"":label,80);}
    static String alarm(Context c,int hour,int minute,String label){
        if(!validAlarm(hour,minute))return "闹钟时间无效。";
        Intent intent=new Intent(AlarmClock.ACTION_SET_ALARM).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(AlarmClock.EXTRA_HOUR,hour).putExtra(AlarmClock.EXTRA_MINUTES,minute)
                .putExtra(AlarmClock.EXTRA_SKIP_UI,false);
        String name=safeLabel(label);if(!name.isEmpty())intent.putExtra(AlarmClock.EXTRA_MESSAGE,name);
        try{c.startActivity(intent);return String.format(Locale.ROOT,"已打开系统闹钟 %02d:%02d，请在时钟中确认。",hour,minute);}
        catch(RuntimeException e){return "系统没有可用的闹钟处理应用。";}
    }
    static String timer(Context c,int seconds,String label){
        if(!validTimer(seconds))return "计时器须在1秒到24小时之间。";
        Intent intent=new Intent(AlarmClock.ACTION_SET_TIMER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(AlarmClock.EXTRA_LENGTH,seconds).putExtra(AlarmClock.EXTRA_SKIP_UI,false);
        String name=safeLabel(label);if(!name.isEmpty())intent.putExtra(AlarmClock.EXTRA_MESSAGE,name);
        try{c.startActivity(intent);return "已打开系统计时器（"+seconds+" 秒），请在时钟中确认。";}
        catch(RuntimeException e){return "系统没有可用的计时器处理应用。";}
    }
}
