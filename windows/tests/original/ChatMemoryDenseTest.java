package com.peachice.whitedragon;

import org.json.*;
import java.nio.charset.StandardCharsets;

/** Maximum typed pending batches stay complete through append, disk, summary and real provider payload. */
public final class ChatMemoryDenseTest {
    static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    static final long WALL=1798160000000L;
    static final String DENSE="复杂记录".repeat(25);
    static String envelope(long startId,long at,long overflow)throws Exception{
        JSONArray pending=new JSONArray(),recent=new JSONArray();
        for(int i=0;i<32;i++){
            // Older than legacy 24h cutoff; monotonic IDs remain authoritative after time rollback.
            long when=at-3*ActivityResultLedger.MAX_AGE_MS-i*1000L;
            ActivityResult r=ActivityResult.game(i%13,true,999999,999999,12345,i,new int[]{1,-2,3,4,5,6,7,-8});
            pending.put(new JSONObject(r.json(when,at,startId+i)));
        }
        for(int i=0;i<12;i++)recent.put(new JSONObject().put("timestamp_ms",at-i).put("type","activity").put("action",DENSE).put("result",DENSE));
        JSONObject pc=new JSONObject().put("recent_events",recent).put("pending_activity_results",pending)
              .put("pending_activity_overflow_total",overflow).put("activity_results",new JSONArray().put(new JSONObject(ActivityResult.casino("roulette","win",10,20,7).json(at,at,999999))));
        return new JSONObject().put("message","玩家输入").put("pet_context",pc).toString();
    }
    public static void main(String[] args)throws Exception{
        ChatMemory m=new ChatMemory();String input="";
        for(int round=0;round<80;round++){
            long at=WALL+round*1000;
            input=envelope(round*32+1,at,round<40?2:5);
            check(m.append(input,"内容"+round,"小龙回应"+round,false,at),"dense append "+round);
            JSONObject row=m.raw.get(round);
            check(row.getJSONArray("activity_results").length()==32,"all pending events "+round);
            check(row.getJSONArray("activity_results").getJSONObject(0).getLong("event_id")==round*32+1,"first retained "+round);
            check(row.getJSONArray("activity_results").getJSONObject(31).getLong("event_id")==round*32+32,"last retained "+round);
        }
        check(m.lastActivityId==2560&&m.lastActivityOverflow==5&&m.raw.get(0).getInt("pending_activity_overflow")==2&&m.raw.get(40).getInt("pending_activity_overflow")==3&&!m.raw.get(41).has("pending_activity_overflow"),"overflow exactly once");
        ChatMemory r=ChatMemory.restore(m.save());
        JSONObject extra=new JSONObject(m.save());JSONObject dirty=extra.getJSONArray("raw").getJSONObject(0);
        dirty.put("unknown_payload","forbidden-unknown-raw");
        dirty.getJSONArray("interactions").getJSONObject(0).put("external_context","forbidden-external-nested");
        check(!ChatMemory.restore(extra.toString()).save().contains("forbidden-"),"restore schema excludes unknown fields");
        check(!r.loadFailed&&r.raw.size()==80&&r.lastActivityId==2560&&r.lastActivityOverflow==5,"restart keeps watermarks and all events");
        for(JSONObject row:r.raw)check(row.getJSONArray("activity_results").length()==32,"historical restore kept old events");
        JSONObject current=new JSONObject(input);current.getJSONObject("pet_context").put("world",new JSONObject().put("fixture","场景".repeat(15000)));
        String currentMsg=current.toString();
        String summaryInput=r.summaryInput();
        JSONArray batch=new JSONObject(summaryInput).getJSONArray("rounds");
        check(batch.length()==20&&batch.getJSONObject(0).getJSONArray("activity_results").length()==32,"summary full events");
        for(int p=0;p<ChatApi.LABELS.length;p++){
            ChatApi.Config cfg=ChatMemoryTest.cfg(p,"test-no-network");
            JSONObject payload=ChatApi.payload(cfg,"system",r.history(),currentMsg);
            JSONArray turns=payload.getJSONArray("messages");
            check(turns.getJSONObject(turns.length()-1).getString("content").equals(currentMsg),"live envelope exact");
            JSONObject first=new JSONObject(turns.getJSONObject(p==ChatApi.ANTHROPIC?0:1).getString("content"));
            check(first.getJSONArray("activity_results").length()==32&&first.getInt("pending_activity_overflow")==2,"first anchor full");
            check(payload.toString().getBytes(StandardCharsets.UTF_8).length<ChatApi.REQUEST_BODY_LIMIT,"bounded dense request");
            check(ChatApi.summaryPayload(cfg,summaryInput).toString().getBytes(StandardCharsets.UTF_8).length<ChatApi.REQUEST_BODY_LIMIT,"bounded summary request");
        }
        check(r.acceptSummary("总结约千字："+DENSE),"accept dense summary");
        check(r.append(input,"重复","回应",false,WALL+90000)&&r.raw.get(r.raw.size()-1).getJSONArray("activity_results").length()==0&&!r.raw.get(r.raw.size()-1).has("pending_activity_overflow"),"crash replay no duplicated events/overflow");
        long mark=r.lastActivityId;
        check(r.append(envelope(mark+1,WALL-90_000_000,5),"时钟回拨","回应",false,WALL-90_000_000),"clock rollback append");
        check(r.lastActivityId==mark+32,"monotonic IDs through rollback");
        String explicitEmpty="{\"pet_context\":{\"pending_activity_results\":[],\"activity_results\":[{\"event_id\":99999}]}}";
        check(r.append(explicitEmpty,"empty","ok",false,WALL),"empty pending");
        check(r.raw.get(r.raw.size()-1).getJSONArray("activity_results").length()==0,"explicit empty is authoritative");
        System.out.println("PASS dense memory: 80x32 events, old event timestamps, 9 providers exact anchor/current envelope, 20-round complete summary, crash replay and overflow cursor.");
    }
}
