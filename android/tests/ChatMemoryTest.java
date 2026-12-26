package com.peachice.whitedragon;
import org.json.*;
public final class ChatMemoryTest{
 static void require(boolean x,String m){if(!x)throw new AssertionError(m);}
 static String envelope(int i,boolean auto)throws JSONException{
   long t=1000L+i*1000;
   JSONArray ev=new JSONArray().put(new JSONObject().put("timestamp_ms",t).put("type","food").put("action","草莓"+i).put("result","吃喝完成"));
   ev.put(new JSONObject().put("timestamp_ms",t).put("type","phone").put("action","private-phone-data").put("result","sensitive"));
   JSONObject o=new JSONObject().put("message",auto?"":"玩家原文"+i).put("pet_context",new JSONObject().put("recent_events",ev)).put("phone_context",new JSONObject().put("foreground_app","private-app"));
   if(auto)o.put("trigger","interaction");return o.toString();
 }
 static void add(ChatMemory m,int i)throws Exception{boolean auto=i%5==0;require(m.append(envelope(i,auto),auto?"":"玩家原文"+i,"小龙回复"+i,auto,1000L+i*1000),"append "+i);}
 static ChatApi.Config cfg(int p,String key){return new ChatApi.Config(p,p==ChatApi.CUSTOM?"https://example.test/v1":ChatApi.DEFAULT_URLS[p],p==ChatApi.CUSTOM?"m":ChatApi.DEFAULT_MODELS[p],key);}
 public static void main(String[] args)throws Exception{
   ChatMemory m=new ChatMemory();for(int i=1;i<=40;i++)add(m,i);
   require(m.anchors()==40&&m.postAnchor()==0&&m.history().length()==80&&!m.due(41000),"first40 pinned");
   String[] pinned=new String[40];for(int i=0;i<40;i++)pinned[i]=m.raw.get(i).toString();
   for(int i=41;i<=60;i++)add(m,i);
   require(m.raw.size()==60&&m.history().length()==120&&!m.due(61000),"latest20 after anchors");
   for(int i=61;i<=79;i++)add(m,i);
   require(m.raw.size()==79&&!m.due(80000),"pending19");
   add(m,80);require(m.due(81000),"first post-anchor 20 aged out");
   JSONObject req=new JSONObject(m.summaryInput());JSONArray round=req.getJSONArray("rounds");
   require(round.length()==20&&round.getJSONObject(0).getString("message").equals("玩家原文41")&&round.getJSONObject(19).getString("dialogue").equals("小龙回复60"),"oldest post-anchor exact batch");
   require(!req.toString().contains("private-phone-data")&&!req.toString().contains("private-app"),"private fields absent");
   require(round.getJSONObject(4).getString("message").isEmpty()&&round.getJSONObject(4).getString("trigger").equals("interaction"),"auto not impersonating");
   require(round.getJSONObject(0).getJSONArray("interactions").getJSONObject(0).getString("action").equals("草莓41"),"real pet event retained");
   m.fail(81000);require(!m.due(81001)&&m.raw.size()==80,"failure preserves");
   require(m.due(81000+ChatMemory.RETRY_MS),"bounded retry");
   ChatMemory restored=ChatMemory.restore(m.save());require(restored.raw.size()==80&&restored.retryAfter==m.retryAfter,"durable anchor/raw and retry");
   require(!restored.acceptSummary("x".repeat(1201))&&restored.raw.size()==80,"overlong summary leaves raw untouched");
   require(restored.acceptSummary("玩家偏好草莓；已总结20轮。"),"summary commit");
   require(restored.summarized==20&&restored.raw.size()==60&&restored.history().length()==120,"anchors and latest20 intact");
   for(int i=0;i<40;i++)require(restored.raw.get(i).toString().equals(pinned[i]),"anchor unchanged "+i);
   require(restored.history().getJSONObject(80).getString("content").contains("玩家原文61"),"post-anchor raw61 onward");
   String merged=restored.withSummary("{\"message\":\"继续\"}");
   require(new JSONObject(merged).getJSONObject("past_memory").getLong("summarized_rounds")==20,"summary inserted as data");
   for(int i=81;i<=100;i++)add(restored,i);
   String batch=restored.summaryInput();
   require(!new JSONObject(batch).has("previous_summary")&&!new JSONObject(batch).has("summaries")&&new JSONObject(batch).getInt("level")==1&&new JSONObject(batch).getJSONArray("rounds").getJSONObject(0).getString("message").equals("玩家原文61"),"second L1 is independent");
   require(restored.chunks.size()==1&&restored.chunks.get(0).first==41&&restored.chunks.get(0).last==60,"first L1 remains separate");
   for(int p=0;p<ChatApi.LABELS.length;p++){
     JSONObject normal=ChatApi.payload(cfg(p,"key"),"system",restored.history(),"{\"message\":\"continue\"}");
     JSONArray turns=normal.getJSONArray("messages");
     require(turns.length()==(p==ChatApi.ANTHROPIC?161:162),"all 80 retained raw rounds reach transport");
     require(turns.getJSONObject(p==ChatApi.ANTHROPIC?0:1).getString("content").contains("玩家原文1"),"first anchor reaches provider "+p);
     require(turns.toString().contains("小龙回复100"),"latest reaches provider "+p);
     JSONObject summary=ChatApi.summaryPayload(cfg(p,"key"),batch);JSONArray msg=summary.getJSONArray("messages");
     require(msg.length()==(p==ChatApi.ANTHROPIC?1:2)&&msg.getJSONObject(msg.length()-1).getString("content").equals(batch),"separate summary request");
     require(summary.getInt(p==ChatApi.OPENAI?"max_completion_tokens":"max_tokens")==4096,"summary output budget");
   }
   require(restored.acceptSummary(ChatMemory.parseSummary("{\"summary\":\"累计40轮，草莓和游戏偏好。\"}"))&&restored.summarized==40&&restored.raw.size()==60,"second commit");
   ChatMemory copy=restored.copy();require(copy.summarized==40&&copy.raw.size()==60&&copy.chunks.size()==2&&copy.chunks.get(0).text.equals(restored.chunks.get(0).text)&&copy.chunks.get(1).first==61,"copy and restart");
   for(int i=0;i<40;i++)require(copy.raw.get(i).toString().equals(pinned[i]),"pin survives twice summarized "+i);
   // Failed summary backlog remains durable; request includes anchors and newest forty only.
   ChatMemory stalled=copy.copy();for(int i=101;i<=140;i++)add(stalled,i);
   require(stalled.raw.size()==100&&stalled.history().length()==160&&stalled.history().getJSONObject(0).getString("content").contains("玩家原文1")&&stalled.history().toString().contains("小龙回复140"),"backlog context anchors + latest");
   require(ChatMemory.restore(stalled.save()).raw.size()==100&&new JSONObject(stalled.summaryInput()).getJSONArray("rounds").getJSONObject(0).getString("message").equals("玩家原文81"),"failed backlog never evicted");
   // Legacy v1 data already summarized cannot be recovered: keep its summary and all available raw.
   JSONObject legacy=new JSONObject(copy.save()).put("version",1).put("summary","旧".repeat(2000)).put("summarized",40);
   JSONArray available=new JSONArray();for(int i=40;i<60;i++)available.put(copy.raw.get(i));legacy.put("raw",available);
   ChatMemory migrated=ChatMemory.restore(legacy.toString());
   require(!migrated.loadFailed&&migrated.anchors()==20&&migrated.legacySummarized==40&&migrated.summary.length()==2000,"legacy available raw pinned; prior long summary kept");
   for(int i=101;i<=120;i++)add(migrated,i);
   require(migrated.anchors()==40&&migrated.postAnchor()==0&&!migrated.due(130000)&&ChatMemory.restore(migrated.save()).legacySummarized==40,"legacy anchor filled from subsequent raw");
   require(!copy.append("{\"message\":\"x\",\"external_context\":{\"data\":\"secret\"}}","x","answer",false,90000),"confirmed phone data never retained");
   require(!copy.save().contains("private-phone-data")&&!copy.save().contains("private-app"),"no private data in persisted memory");
   for(String bad:new String[]{"", "not JSON","{\"summary\":\"\"}","{\"summary\":\"ok\",\"phone_action\":{}}","{\"summary\":\"ok\"} trailing"}){try{ChatMemory.parseSummary(bad);throw new AssertionError("malformed accepted: "+bad);}catch(JSONException expected){}}
   require(ChatMemory.restore("corrupt").loadFailed,"bad storage not overwritten");
   require(!ChatMemory.scope(cfg(0,"one")).equals(ChatMemory.scope(cfg(0,"two")))&&!ChatMemory.scope(cfg(0,"one")).equals(ChatMemory.scope(cfg(1,"one"))),"scope changes, no cross-provider history");
   require(copy.display().length()==36,"auto has no synthetic user bubble");
   hierarchy();
   System.out.println("ChatMemoryTest: 40/60/80/100 anchor and post-anchor batch boundaries, exact recent turns, independent L1, hierarchical L2/L3, 9 providers, failure/retry, persistence, scope, and phone-context exclusion verified.");
 }
 static void hierarchy()throws Exception{
   ChatMemory m=new ChatMemory();
   for(int i=1;i<=460;i++){
      add(m,i);
      if(i>=80&&(i-80)%20==0){
        JSONObject plan=new JSONObject(m.summaryInput());long first=41L+(i-80);
        require(plan.getInt("level")==1&&plan.getLong("first_round")==first&&plan.getLong("last_round")==first+19&&!plan.has("previous_summary")&&!plan.has("summaries")&&plan.getJSONArray("rounds").length()==20,"independent L1 "+i);
        require(m.acceptSummary("L1-"+first),"accept L1");
      }
   }
   require(m.raw.size()==60&&m.anchors()==40&&m.summarized==400&&m.chunks.size()==20&&m.due(999999),"twentieth L1 at 460");
   JSONObject higher=new JSONObject(m.summaryInput());require(higher.getInt("level")==2&&!higher.has("rounds")&&!higher.has("previous_summary")&&higher.getJSONArray("summaries").length()==20&&higher.getLong("first_round")==41&&higher.getLong("last_round")==440,"L2 groups exactly 20 peer summaries");
   for(int i=0;i<20;i++){JSONObject child=higher.getJSONArray("summaries").getJSONObject(i);require(child.getInt("level")==1&&child.getLong("first_round")==41+20*i&&child.getString("summary").equals("L1-"+(41+20*i)),"child chronological "+i);}
   String before=m.save();require(!m.acceptSummary("x".repeat(2001))&&m.save().equals(before),"overlong parent rejected atomically");
   m.fail(999999);require(!m.due(999999+1)&&m.chunks.size()==20,"failure preserves inputs");
   ChatMemory retry=ChatMemory.restore(m.save());require(!retry.loadFailed&&retry.chunks.size()==20&&retry.due(999999+ChatMemory.RETRY_MS),"restart retry complete peer group");
   require(retry.acceptSummary("L2 covering 400")&&retry.raw.size()==60&&retry.summarized==400&&retry.chunks.size()==1&&retry.chunks.get(0).level==2,"L2 replaces peers, not raw or tally");
   JSONObject past=new JSONObject(retry.withSummary("{\"message\":\"continue\"}")).getJSONObject("past_memory");
   require(past.getJSONArray("summaries").length()==1&&past.getJSONArray("summaries").getJSONObject(0).getString("summary").equals("L2 covering 400")&&!past.has("legacy_summary"),"no duplicate child summaries in regular context");
   for(int i=461;i<=480;i++)add(retry,i);require(retry.summaryLevel()==1&&retry.acceptSummary("L1-441"),"later raw L1");
   require(retry.chunks.size()==2&&retry.chunks.get(0).level==2&&retry.chunks.get(1).level==1&&retry.chunks.get(1).first==441,"chronological disjoint mixed levels");
   // Genuine v3 persisted fixture: 19 L2 peers + 20 L1 peers -> one L2 -> one L3.
   ChatMemory seed=new ChatMemory();for(int i=1;i<=60;i++)add(seed,i);
   JSONObject fixture=new JSONObject(seed.save());JSONArray chunks=new JSONArray();long at=41;
   for(int level:new int[]{2,1})for(int i=0;i<(level==2?19:20);i++){
       long span=ChatMemory.levelSpan(level);chunks.put(new JSONObject().put("level",level).put("first_round",at).put("last_round",at+span-1).put("summary","S"+at));at+=span;
   }
   fixture.put("summaries",chunks).put("summarized",8000);
   ChatMemory cascade=ChatMemory.restore(fixture.toString());require(!cascade.loadFailed&&cascade.summaryLevel()==2,"L3 fixture valid");
   int[] calls={0};require(cascade.compactDue(input->{JSONObject q=new JSONObject(input);int level=q.getInt("level");require(level==calls[0]+2&&q.getJSONArray("summaries").length()==20,"cascade level "+level);calls[0]++;return "hierarchy "+level;},()->true),"cascade attempted");
   require(calls[0]==2&&cascade.chunks.size()==1&&cascade.chunks.get(0).level==3&&cascade.chunks.get(0).first==41&&cascade.chunks.get(0).last==8040&&cascade.summarized==8000&&cascade.raw.size()==60,"bounded cascade L2/L3 concrete range");
   require(!ChatMemory.restore(cascade.save()).loadFailed,"L3 persisted");
   JSONObject corrupt=new JSONObject(cascade.save());corrupt.getJSONArray("summaries").getJSONObject(0).put("first_round",42);require(ChatMemory.restore(corrupt.toString()).loadFailed,"gap/overlap cannot silently restore");
   // v2 old rollup is isolated, never fed to an independent new L1.
   JSONObject v2=new JSONObject(seed.save()).put("version",2).put("summary","old rolling").put("summarized",20);
   ChatMemory old=ChatMemory.restore(v2.toString());for(int i=61;i<=80;i++)add(old,i);
   require(!old.loadFailed&&old.legacySummarized==20&&old.chunks.isEmpty()&&old.summaryInput().indexOf("old rolling")<0&&old.withSummary("{}").contains("old rolling"),"v2 rollup preserved only in regular context");
 }

}
