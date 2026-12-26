package com.peachice.whitedragon;

import java.io.*;
import java.util.Base64;

public final class ActivityResultTest {
    private static final long NOW=1798156800000L;
    static void check(boolean b,String detail){if(!b)throw new AssertionError(detail);}
    static int count(String s,String q){int n=0,i=0;while((i=s.indexOf(q,i))>=0){n++;i+=q.length();}return n;}
    static String snapshot(ChatContext ctx,long when){return ctx.snapshot(new CareModel(),"idle","idle",when);}
    private static String pending(String s){return s.substring(s.indexOf("\"pending_activity_results\""),s.indexOf("\"pending_activity_overflow\""));}
    private static void pendingJournal()throws Exception{
        ChatContext ctx=new ChatContext();
        for(int i=0;i<40;i++)ctx.recordResult(ActivityResult.interaction("study","started",0,0,-1,-1,0),NOW);
        String snap=snapshot(ctx,NOW);
        check(count(pending(snap),"\"event_id\":")==32&&pending(snap).contains("\"event_id\":1,")&&pending(snap).contains("\"event_id\":32,"),"FIFO batch independent of recent category caps");
        check(snap.contains("\"pending_activity_remaining\":8"),"remaining after batch reported");
        ChatContext loaded=new ChatContext();loaded.restoreEvents(ctx.saveEvents());
        check(snap.equals(snapshot(loaded,NOW)),"pending persisted with exact stable IDs");
        check(count(pending(snapshot(loaded,NOW+48*3600000L)),"\"event_id\":")==32,"unconsumed events survive recent expiry");
        // Simulate new events arriving during a request; only sent and accepted records can be removed.
        loaded.recordResult(ActivityResult.interaction("walk","cancelled",0,0,-1,-1,0),NOW-500000);
        loaded.acknowledge(32,0,25,0);
        check(count(pending(snapshot(loaded,NOW)),"\"event_id\":")==16&&pending(snapshot(loaded,NOW)).contains("\"event_id\":26,"),"partial acceptance keeps remaining and in-flight additions");
        loaded.acknowledge(32,0,999,0);
        check(count(pending(snapshot(loaded,NOW)),"\"event_id\":")==9&&pending(snapshot(loaded,NOW)).contains("\"event_id\":41,"),"ack capped at offered batch; clock rollback preserves ID");
        loaded.acknowledge(41,0,41,0);check(count(pending(snapshot(loaded,NOW)),"\"event_id\":")==0,"all accepted entries removed");
        loaded.recordResult(ActivityResult.interaction("motion","fall",0,0,-1,-1,0),NOW);
        check(pending(snapshot(loaded,NOW)).contains("\"event_id\":42,"),"identity never reset by ack");
        ChatContext full=new ChatContext();for(int i=0;i<260;i++)full.recordResult(ActivityResult.interaction("sleep","woke",0,0,-1,-1,0),NOW);
        snap=snapshot(full,NOW);
        check(snap.contains("\"pending_activity_overflow\":4")&&snap.contains("\"pending_activity_overflow_total\":4")&&pending(snap).contains("\"event_id\":5,"),"bounded FIFO overflow explicitly counted");
        full.recordResult(ActivityResult.interaction("motion","land",0,0,-1,-1,0),NOW);
        full.acknowledge(36,4,36,4);snap=snapshot(full,NOW);
        check(snap.contains("\"pending_activity_overflow\":1")&&snap.contains("\"pending_activity_overflow_total\":5"),"new overflow during dispatch retained exactly");
        ChatContext restart=new ChatContext();restart.restoreEvents(full.saveEvents());check(snap.equals(snapshot(restart,NOW)),"overflow cumulative cursor persisted");
        ByteArrayOutputStream old=new ByteArrayOutputStream();
        try(DataOutputStream w=new DataOutputStream(old)){w.writeByte(2);w.writeByte(0);w.writeLong(88);w.writeByte(1);w.writeLong(NOW);w.writeLong(82);ActivityResult.interaction("sleep","slept",0,0,-1,-1,0).write(w);}
        restart.restoreEvents(Base64.getEncoder().encodeToString(old.toByteArray()));
        check(pending(snapshot(restart,NOW)).contains("\"event_id\":82,"),"v2 recent activity migrated as pending with original ID");
        restart.recordResult(ActivityResult.interaction("study","ended",0,0,-1,-1,0),NOW);
        check(pending(snapshot(restart,NOW)).contains("\"event_id\":89,"),"migration preserves serial high water");
    }
    public static void main(String[] args)throws Exception{
        ChatContext ctx=new ChatContext();
        ctx.record("game","已有旧互动","说明",NOW-10);
        ctx.recordResult(ActivityResult.casino("roulette","win",100,3600,19),NOW-8);
        ctx.recordResult(ActivityResult.casino("sicbo","jackpot",100000,15100000,6,6,6),NOW-7);
        ctx.recordResult(ActivityResult.lottery("scratch","item",1000,0,WorkshopEconomy.FOOD,0,1),NOW-6);
        ctx.recordResult(ActivityResult.temple("slip","completed",12),NOW-5);
        ctx.recordResult(ActivityResult.templeSymbols("tarot","completed","星币王后逆位","愚人正位","死神正位","出生年份秘密"),NOW-4);
        ctx.recordResult(ActivityResult.temple("bazi","completed",1997,5,12,18,45),NOW-3);
        ctx.recordResult(ActivityResult.templeSymbols("astrology","my_api_key","rawDate1997","出生日期"),NOW-2);
        ctx.recordResult(ActivityResult.game(3,true,24,27,2000,1,new int[]{1,-3,-2,-4,1,3,1,0}),NOW-1);
        ctx.recordResult(ActivityResult.interaction("food","eaten",0,0,WorkshopEconomy.FOOD,0,-1,0,0,5,0,0,0,2,0),NOW);
        String s=snapshot(ctx,NOW);
        check(s.contains("\"activity_results_version\":1")&&s.contains("\"activity_results\":["),"additive schema");
        check(s.contains("\"received\":15100000")&&s.contains("\"net\":15000000"),"actual gross payout above wallet cap");
        check(s.contains("\"number_schema\":\"winning_number\"")&&s.contains("\"public_numbers\":[19]"),"roulette actual win");
        check(s.contains("\"item_name\":\""+CareModel.NAME[0]+"\"")&&s.contains("\"quantity\":-1"),"inventory delta typed names");
        check(s.contains("星币王后逆位")&&s.contains("\"public_numbers\":[12]")&&s.contains("\"public_reading\":{\"rating\""),"public symbol/card + full authored slip");
        check(!s.contains("rawDate")&&!s.contains("出生年份秘密")&&!s.contains("my_api_key")&&!s.contains("1997"),"birth and nonallowlisted labels excluded");
        check(s.contains("\"score\":24")&&s.contains("\"actual_stat_delta\":{")&&s.contains("\"health\":-3"),"actual game stats");
        ActivityResult rescue=ActivityResult.game(12,true,73,5,3000,0,new int[]{1,2,-2,-3,1,1,1,0});
        check(rescue!=null&&rescue.activity.equals("rescue_dragon")&&rescue.score==73&&rescue.actions==5,"new rescue stable ledger identifier");
        check(ActivityResult.game(13,true,73,5,3000,0,null)==null,"invalid mode beyond rescue rejected");
        check(ActivityResult.casino("private-app-name","win",1,2)==null,"unapproved method not accepted");
        String before=s;ChatContext restored=new ChatContext();restored.restoreEvents(ctx.saveEvents());check(before.equals(snapshot(restored,NOW)),"typed and old journal round trip");
        // Flooding ordinary touches retains distinct categories and caps touch chatter.
        for(int i=1;i<=20;i++)restored.recordResult(ActivityResult.touch(TouchZones.HEAD,TouchZones.HEAD,new int[]{1,0,0,0,0,0,1,0}),NOW+i);
        s=snapshot(restored,NOW+21);
        String recent=s.substring(0,s.indexOf("\"pending_activity_results\""));
        check(count(recent,"\"category\":\"interaction\"")==4&&recent.contains("\"activity_id\":\"roulette\"")&&recent.contains("\"activity_id\":\"tarot\""),"category diversity preserved");
        check(count(recent,"\"event_id\":")<=12,"recent global bound");
        check(snapshot(restored,NOW+48*3600000L).contains("\"activity_results\":[]"),"24h expiry");
        String corrupt=ctx.saveEvents();restored.restoreEvents(corrupt.substring(0,corrupt.length()-8));check(snapshot(restored,NOW).contains("\"activity_results\":[]"),"corrupt save fails closed");
        ByteArrayOutputStream buf=new ByteArrayOutputStream();try(DataOutputStream w=new DataOutputStream(buf)){w.writeByte(1);w.writeByte(1);w.writeLong(NOW);w.writeUTF("food");w.writeUTF("旧食物");w.writeUTF("吃完");}
        restored.restoreEvents(Base64.getEncoder().encodeToString(buf.toByteArray()));s=snapshot(restored,NOW);
        check(s.contains("旧食物")&&s.contains("\"activity_results\":[]"),"v1 legacy migration");
        restored.recordResult(ActivityResult.temple("daily","completed"),NOW);
        restored.clearEvents();s=snapshot(restored,NOW);check(s.contains("\"activity_results\":[]")&&s.endsWith("\"recent_events\":[]}"),"memory clear purges both ledgers");
        pendingJournal();
        System.out.println("ActivityResultTest: typed actual outcomes, gross payouts, prize/item and stat deltas, public oracle symbols, sensitive DOB/secret exclusion, category caps/expiry, v1-v2 migration, corrupt restore and clear passed.");
    }
}
