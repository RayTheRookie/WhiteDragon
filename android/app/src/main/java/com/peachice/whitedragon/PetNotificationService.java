package com.peachice.whitedragon;

import android.app.Notification;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.Arrays;

/** System-bound listener. Does not inspect, buffer, log, transmit or act on event callbacks. */
public final class PetNotificationService extends NotificationListenerService {
    private static volatile PetNotificationService connected;
    private static final int MAX=8,MAX_INSPECT=64;
    @Override public void onListenerConnected(){super.onListenerConnected();connected=this;}
    @Override public void onListenerDisconnected(){if(connected==this)connected=null;super.onListenerDisconnected();}
    @Override public void onDestroy(){if(connected==this)connected=null;super.onDestroy();}

    static boolean ready(){return connected!=null;}
    static Intent permissionIntent(){return new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);}
    private static String chars(CharSequence value){return value==null?"":value.toString();}
    private static String extra(Bundle b,String key){
        if(b==null)return "";try{return chars(b.getCharSequence(key));}catch(RuntimeException ignored){return "";}
    }
    private String label(String pkg){
        try{
            PackageManager pm=getPackageManager();
            return NotificationRedaction.app(chars(pm.getApplicationLabel(pm.getApplicationInfo(pkg,0))));
        }catch(PackageManager.NameNotFoundException|RuntimeException e){return NotificationRedaction.app(pkg);}
    }
    /** Call only following an explicit user invocation. Caller must preview and ask before sharing. */
    static String snapshot(){
        PetNotificationService service=connected;
        if(service==null)return "通知访问未连接，请在系统设置中手动授权。";
        try {return service.readLocal();}catch(RuntimeException denied){return "暂时无法读取通知，请检查通知访问权限。";}
    }
    private String readLocal(){
        StatusBarNotification[] active=getActiveNotifications();
        if(active==null||active.length==0)return "当前没有活动通知。";
        // Sort by recent time, never build a background log or preserve notification content.
        Arrays.sort(active,(a,b)->Long.compare(b==null?0:b.getPostTime(),a==null?0:a.getPostTime()));
        StringBuilder out=new StringBuilder("当前通知摘要（仅本机预览，最多8条；私密及敏感内容已过滤）：");
        int count=0,inspected=0;
        for(StatusBarNotification item:active){
            if(++inspected>MAX_INSPECT||count>=MAX)break;
            if(item==null||getPackageName().equals(item.getPackageName()))continue;
            Notification n=item.getNotification();
            if(n==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)continue;
            String title=extra(n.extras,Notification.EXTRA_TITLE);
            String text=extra(n.extras,Notification.EXTRA_BIG_TEXT);
            if(text.isEmpty())text=extra(n.extras,Notification.EXTRA_TEXT);
            boolean hidden=n.visibility==Notification.VISIBILITY_SECRET||
                (n.extras!=null&&(n.extras.containsKey(Notification.EXTRA_MESSAGES)||n.extras.containsKey(Notification.EXTRA_CONVERSATION_TITLE)));
            String line=NotificationRedaction.preview(title,text,n.category,hidden);
            out.append("\n").append(++count).append(". ").append(label(item.getPackageName())).append("：").append(line);
        }
        return count==0?"当前没有可显示的活动通知。":out.toString();
    }
}
