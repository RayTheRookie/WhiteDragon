package com.peachice.whitedragon;
import org.json.*;
public final class ActivityResultPayloadTest {
    static final long NOW=1798156800000L;
    static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
    static String envelope(ChatContext ctx,long t){return ChatContext.userEnvelope("刚刚结果怎么样？",ctx.snapshot(new CareModel(),"idle","idle",t));}
    public static void main(String[] args)throws Exception{
        ChatContext ctx=new ChatContext();
        ctx.recordResult(ActivityResult.casino("blackjack","push",100,100,18,18),NOW);
        ctx.recordResult(ActivityResult.lottery("ssq","tier_6",200,200,-1,-1,0,1,2,3,4,5,6,7),NOW);
        ctx.recordResult(ActivityResult.templeSymbols("tarot","completed","愚人正位","高塔逆位","圣杯三正位"),NOW);
        String input=envelope(ctx,NOW);ChatApi.Config cfg=new ChatApi.Config(ChatApi.OPENAI,ChatApi.DEFAULT_URLS[ChatApi.OPENAI],ChatApi.DEFAULT_MODELS[ChatApi.OPENAI],"mock-not-sent-key");
        JSONObject body=ChatApi.payload(cfg,ChatContext.systemPrompt(),null,input);
        JSONArray msgs=body.getJSONArray("messages");JSONObject message=new JSONObject(msgs.getJSONObject(msgs.length()-1).getString("content"));
        JSONArray results=message.getJSONObject("pet_context").getJSONArray("activity_results");
        check(results.length()==3&&results.getJSONObject(0).getJSONObject("game_tokens").getInt("net")==0&&results.getJSONObject(1).getString("outcome").equals("tier_6")&&results.getJSONObject(2).getJSONArray("public_symbols").length()==3,"mock normal request receives real ledger");
        check(!body.toString().contains("mock-not-sent-key"),"credentials never included in JSON body");
        ChatMemory m=new ChatMemory();check(m.append(input,"刚刚结果怎么样？","都是刚才的游戏结果呀。",false,NOW),"append");
        check(m.raw.get(0).getJSONArray("activity_results").length()==3,"historical results recorded");
        check(m.append(input,"继续","好呀。",false,NOW+1)&&m.raw.get(1).getJSONArray("activity_results").length()==0,"do not duplicate same results");
        ctx.recordResult(ActivityResult.game(0,true,8,8,600,0,new int[]{1,2,-2,-1,0,1,1,0}),NOW);
        check(m.append(envelope(ctx,NOW+2),"一起投篮","刚刚八分。",false,NOW+2)&&m.raw.get(2).getJSONArray("activity_results").length()==1,"same-millisecond distinct serial captured");
        ChatMemory restored=ChatMemory.restore(m.save());check(!restored.loadFailed&&restored.history().getJSONObject(0).getString("content").contains("activity_results"),"history persistence");
        JSONObject old=new JSONObject(m.save());old.remove("last_activity_at");old.remove("last_activity_id");JSONArray raw=old.getJSONArray("raw");for(int i=0;i<raw.length();i++)raw.getJSONObject(i).remove("activity_results");
        ChatMemory legacy=ChatMemory.restore(old.toString());check(!legacy.loadFailed&&legacy.raw.size()==3,"v1 old saves without typed results");
        // Extra unrecognized nested fields cannot get copied to rolling history.
        JSONObject hostile=new JSONObject(envelope(ctx,NOW+3));
        JSONObject extra=new JSONObject().put("timestamp_ms",NOW+3).put("event_id",90).put("category","temple").put("activity_id","bazi").put("outcome","completed")
          .put("public_symbols",new JSONArray().put("1999-12-24 18:00")).put("raw_birth","sensitive-birth-datetime").put("api_key","private-api-key");
        hostile.getJSONObject("pet_context").getJSONArray("pending_activity_results").put(extra);
        check(restored.append(hostile.toString(),"刚才算过八字","仅供娱乐。",false,NOW+3),"typed reconstruction");
        String saved=restored.save();check(!saved.contains("sensitive-birth-datetime")&&!saved.contains("private-api-key")&&!saved.contains("1999-12-24"),"private extra fields excluded");
        check(restored.raw.get(3).getJSONArray("activity_results").length()==1&&!restored.raw.get(3).getJSONArray("activity_results").getJSONObject(0).has("public_symbols"),"birth-derived result method only");
        // Dense ledger + long explicit message still fits normal request; historical turns bounded.
        for(int i=0;i<12;i++){StringBuilder a=new StringBuilder();for(int j=0;j<100;j++)a.append("测");ctx.record("activity",a.toString(),a.toString(),NOW+i);}
        for(int i=0;i<4;i++){ctx.recordResult(ActivityResult.casino("holdem","win",100,200,i),NOW+i);ctx.recordResult(ActivityResult.templeSymbols("tarot","completed","世界正位","星星逆位","权杖国王正位"),NOW+i);}
        StringBuilder longMsg=new StringBuilder();for(int i=0;i<4000;i++)longMsg.append('问');
        ChatApi.payload(cfg,ChatContext.systemPrompt(),restored.history(),ChatContext.userEnvelope(longMsg.toString(),ctx.snapshot(new CareModel(),"idle","idle",NOW+10)));
        for(int i=0;i<80;i++){long t=NOW+100+i*1000;check(restored.append(envelope(ctx,t),"继续","好。",false,t),"bounded round");}
        String summary=restored.summaryInput();ChatApi.summaryPayload(cfg,summary);check(summary.contains("activity_results"),"historical summary input retains sanitized structured facts");
        System.out.println("ActivityResultPayloadTest: normal mock request, exact recent ledger, historical de-duplication and same-ms IDs, legacy memory migration, sensitive nested fields removed and payload budgets passed.");
    }
}
