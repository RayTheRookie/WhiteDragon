package com.peachice.whitedragon;
import java.util.*;
import com.peachice.whitedragon.desktop.WindowsDesktop.*;

public final class DesktopUsageIdentityTest {
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    static final String PF="C:\\Program Files";
    static final String REAL=PF+"\\WindowsApps\\OpenAI.Codex_26.1027.3384.0_x64__2p2nqsd0c76g0\\app\\ChatGPT.exe";
    static Snapshot snapshot(String process,long pid,long now,boolean available){
        Rect r=new Rect(0,0,1000,600);
        return new Snapshot(r,List.of(),List.of(new Window(11,"self-reported title",process,r,pid)),List.of(),process,11,-1,false,now,available);
    }
    public static void main(String[] a)throws Exception{
        check(UsageReward.trustedExecutable(REAL,PF),"official installed path");
        check(UsageReward.trustedExecutable(PF+"\\WindowsApps\\OpenAI.ChatGPT-Desktop_1.2.3.4_arm64__2p2nqsd0c76g0\\ChatGPT.exe",PF),"official variant");
        for(String bad:new String[]{
            "C:\\Users\\fake\\ChatGPT.exe",
            "C:\\Users\\fake\\WindowsApps\\OpenAI.Codex_26.1027.3384.0_x64__2p2nqsd0c76g0\\app\\ChatGPT.exe",
            PF+"\\WindowsApps\\Fake.Codex_26.1027.3384.0_x64__2p2nqsd0c76g0\\app\\ChatGPT.exe",
            PF+"\\WindowsApps\\OpenAI.Codex_26.1027.3384.0_x64__not-publisher\\app\\ChatGPT.exe",
            PF+"\\WindowsApps\\OpenAI.Codex_26.1027.3384.0_x64__2p2nqsd0c76g0\\app\\game.exe",
            "ChatGPT.exe",
            PF+"\\WindowsAppsFake\\OpenAI.Codex_26.1027.3384.0_x64__2p2nqsd0c76g0\\app\\ChatGPT.exe"
        })check(!UsageReward.trustedExecutable(bad,PF),"spoof path "+bad);
                long t=100000;Snapshot s=snapshot("ChatGPT",37,t,true);
        org.json.JSONObject raw=new org.json.JSONObject().put("ok",true).put("foreground","ChatGPT").put("foregroundId",11)
            .put("windows",new org.json.JSONArray().put(new org.json.JSONObject().put("id",11).put("pid",37).put("title","irrelevant").put("process","ChatGPT").put("x",0).put("y",0).put("w",1000).put("h",600)));
        var parse=com.peachice.whitedragon.desktop.WindowsDesktop.class.getDeclaredMethod("parseSnapshot",org.json.JSONObject.class,long.class);
        parse.setAccessible(true);Snapshot parsed=(Snapshot)parse.invoke(null,raw,t);
        check(parsed.windowById(11).orElseThrow().pid()==37,"existing bridge JSON PID preserved");
        if(a.length==1&&a[0].matches("[0-9]+")){
            long pid=Long.parseLong(a[0]);
            Optional<String> cmd=ProcessHandle.of(pid).flatMap(p->p.info().command());
            if(cmd.isPresent()){
                check(UsageReward.trustedExecutable(cmd.get(),PF),"actual installed app process path verified");
                System.out.println("PASS targeted installed ChatGPT process executable identity (no contents)");
            }
        }
        check(UsageReward.active(s,t+100,PF,pid->{check(pid==37,"actual foreground PID");return Optional.of(REAL);}),"native identity");
        check(!UsageReward.active(s,t+5000,PF,pid->Optional.of(REAL)),"stale snapshot no reward");
        check(!UsageReward.active(snapshot("ChatGPT",0,t,true),t+10,PF,pid->Optional.of(REAL)),"missing PID no reward");
        check(!UsageReward.active(snapshot("game",37,t,true),t+10,PF,pid->Optional.of(REAL)),"name mismatch no reward");
        check(!UsageReward.active(s,t+10,PF,pid->Optional.of("C:\\Users\\fake\\ChatGPT.exe")),"renamed fake blocked");
        check(!UsageReward.active(s,t+10,PF,pid->Optional.empty()),"unavailable proc path fails closed");
        UsageReward r=new UsageReward(new android.content.Context());
        check(r.credit(true,1000)==0&&r.credit(true,11000)==10000,"normal elapsed");
        check(r.credit(false,21000)==0&&r.credit(true,31000)==0&&r.credit(true,41000)==10000,"interruption never credited");
        check(r.credit(true,71000)==0&&r.credit(true,81000)==10000,"large gap never credited");
        r.reset();check(r.credit(true,91000)==0,"reset");
        CareModel care=new CareModel();care.award(60L*60000,2026360);
        check(care.earnedToday<=CareModel.DAILY_TOKEN_CAP,"daily model cap preserved");
        System.out.println("PASS verified installed package identity, spoof paths, foreground PID, stale/missing, interrupted elapsed and daily game-token cap");
    }
}
