package com.peachice.whitedragon;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.*;
import javax.imageio.ImageIO;
import org.json.JSONArray;

/** Fake window and model. No network or real display is used. */
public final class WindowCompanionTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static String jpeg(boolean blank)throws Exception{
        BufferedImage b=new BufferedImage(160,120,BufferedImage.TYPE_INT_RGB);
        if(!blank)for(int x=0;x<80;x++)for(int y=0;y<120;y++)b.setRGB(x,y,0xffffff);
        ByteArrayOutputStream out=new ByteArrayOutputStream();ImageIO.write(b,"jpeg",out);
        return "JPEG "+Base64.getEncoder().encodeToString(out.toByteArray());
    }
    static int serial;
    static class Fixture{
        long now;
        int frames,sends;
        String state="READY",data;
        boolean switchAfterCapture,stopDuringSend,expireDuringSend;
        byte[] observed;
        WatchSession s;
        Fixture(String data){
            this.data=data;
            var prefs=android.content.SharedPreferences.get("test-watch-"+(++serial));
            prefs.edit().remove("frames").remove("limit").commit();
            WatchBudget quota=new WatchBudget(prefs,new Random(17),0);
            s=new WatchSession(17,quota,()->now,(id,frame)->{
                check(id==17,"wrong target");
                if(frame){frames++;if(switchAfterCapture)state="PAUSE";return this.data;}
                return state;
            },(bytes,gate)->{
                check(gate.getAsBoolean(),"stale upload");
                sends++;observed=bytes;
                if(stopDuringSend)s.stop();
                if(expireDuringSend)now+=WatchBudget.DAY;
                return "又在修这个括号呀？";
            });
        }
    }
    public static void main(String[] a)throws Exception{
        String image=jpeg(false);
        Fixture f=new Fixture(image);f.now=15000;
        check(f.s.poll()==null&&f.frames==0,"not explicitly available");
        f.s.available=true;f.now=7999;
        check(f.s.poll()==null&&f.frames==0,"grace");
        f.now=301000;f.state="PAUSE";
        check(f.s.poll()==null&&f.frames==0,"unfocused");
        f.state="READY";
        check(f.s.poll()!=null&&f.frames==1&&f.sends==1,"focus resume");
        for(byte b:f.observed)check(b==0,"raw byte retention");
        f.now+=89999;check(f.s.poll()==null&&f.frames==1,"throttle");
        f.now=12000000;check(f.s.poll()==null&&f.frames==2&&f.sends==1,"duplicate");
        f.now=WatchBudget.DAY;check(f.s.poll()==null&&!f.s.live()&&f.frames==2,"time limit");
        for(int i=0;i<7;i++){
            f=new Fixture(image);f.now=301000;f.s.available=true;
            switch(i){
                case 0:f.switchAfterCapture=true;break;
                case 1:f.data=jpeg(true);break;
                case 2:f.data="BLOCKED";break;
                case 3:f.state="CLOSED";break;
                case 4:f.s.stop();break;
                case 5:f.stopDuringSend=true;break;
                case 6:f.expireDuringSend=true;break;
            }
            check(f.s.poll()==null&&f.sends==(i<5?0:1),"unsafe dispatch "+i);
            if(i>=2)check(!f.s.live(),"should stop "+i);
        }
        var prefs=android.content.SharedPreferences.get("test-watch-roll");
        prefs.edit().remove("frames").remove("limit").commit();
        WatchBudget b=new WatchBudget(prefs,new Random(4),100);
        check(!b.configure(0)&&!b.configure(1441)&&b.configure(2),"input limit");
        check(b.record(100)&&b.record(200)&&!b.record(300),"hard cap");
        b=new WatchBudget(prefs,new Random(5),301);
        check(b.limit()==2&&b.count()==2&&!b.free(301)&&!b.free(50),"restart or clock rollback bypass");
        check(!b.free(WatchBudget.DAY+99)&&b.free(WatchBudget.DAY+100)&&b.count()==1,"sliding expiry");
        check(b.record(WatchBudget.DAY+101)&&!b.free(WatchBudget.DAY+199)&&b.free(WatchBudget.DAY+200),"sliding boundary");
        check(b.configure(1)&&!b.free(WatchBudget.DAY+202),"lowering cap");
        check(b.configure(1440)&&b.free(WatchBudget.DAY+202),"raising cap");
        Set<Long> intervals=new HashSet<>();
        for(int i=0;i<200;i++){long d=b.randomDelay(false);check(d>=30000&&d<90000,"random interval");intervals.add(d);}
        check(intervals.size()>180,"randomized timing");
        var cap=android.content.SharedPreferences.get("test-watch-blank");
        cap.edit().remove("frames").putInt("limit",1).commit();
        long[] t={100};int[] samples={0};String black=jpeg(true);
        WatchSession test=new WatchSession(7,new WatchBudget(cap,new Random(2),100),()->t[0],
            (id,frame)->{if(frame){samples[0]++;return black;}return "READY";},(bytes,gate)->{throw new AssertionError("blank sent");});
        test.available=true;
        for(int minute=1;minute<=1440;minute++){t[0]+=60000;test.poll();}
        check(!test.live()&&samples[0]==1,"one daily glance including skipped images");
        ChatApi.Config cfg=new ChatApi.Config(0,"https://example.invalid/v1","test","dummy");
        byte[] bytes=Base64.getDecoder().decode(image.substring(5));
        check(ChatApi.watchVision(cfg,bytes,()->false)==null,"cancel before connection");
        var body=ChatApi.visionPayload(cfg,WatchSession.PROMPT,new JSONArray(),"inspect",bytes);
        check(!body.has("tools")&&body.getJSONArray("messages").length()==2,"isolated payload");
        System.out.println("PASS: rolling daily quota, restart, limit, 24h expiry, timed target, focus, cooldown, unchanged/blank, closure, cancellation, late replies, isolated vision payload");
    }
}
