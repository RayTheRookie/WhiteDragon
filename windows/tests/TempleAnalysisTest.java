package com.peachice.whitedragon;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public final class TempleAnalysisTest{
    static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);}
    private static ChatApi.Config config(int provider){String url=ChatApi.DEFAULT_URLS[provider];if(url.isEmpty())url="https://example.invalid/v1";return new ChatApi.Config(provider,url,"mock-model","mock-secret");}
    public static void main(String[] args)throws Exception{
        TempleModel.Moment date=new TempleModel.Moment(1987,6,21,13,37);
        TempleAnalysis.Reading r=new TempleAnalysis.Reading("bazi",TempleModel.bazi(date));
        for(int p=0;p<ChatApi.LABELS.length;p++){
            ChatApi.Config cfg=config(p);
            JSONObject req=TempleAnalysis.payload(cfg,r);
            JSONArray messages=req.getJSONArray("messages");
            check(req.getString("model").equals(cfg.model),"current model");
            check(messages.length()==(p==ChatApi.ANTHROPIC?1:2),"single isolated request");
            JSONObject user=messages.getJSONObject(messages.length()-1);
            check("user".equals(user.getString("role")),"single user");
            JSONObject data=new JSONObject(user.getString("content"));
            check(data.length()==3&&data.getString("purpose").equals("cultural-entertainment-interpretation")&&data.getString("method").equals("bazi"),"purpose and method");
            check(data.getString("local_result").contains("年柱")&&!data.toString().contains("1987")&&!data.toString().contains("13:37"),"raw birth data not in payload");
            check(!req.toString().contains("mock-secret")&&!req.toString().contains("recent_events")&&!req.toString().contains("chat_history"),"no key or chat context in body");
            int max=req.getInt(p==ChatApi.OPENAI?"max_completion_tokens":"max_tokens");check(max>=900&&max<=1800,"bounded generation");
            AtomicInteger calls=new AtomicInteger();
            String reply=TempleAnalysis.analyze(cfg,r,(used,payload)->{calls.incrementAndGet();check(used==cfg,"same selected provider configuration");check(payload.toString().contains("local_result"),"mock real payload");return "<think>not displayed</think> 第一段。\n第二段。";});
            check(calls.get()==1&&reply.equals("第一段。\n第二段。"),"no chained request, sanitized multiline reply");
        }
        String[] methods={"daily","slip","bazi","astrology","qimen","tarot"};
        for(String method:methods){TempleAnalysis.Reading x=new TempleAnalysis.Reading(method,"娱乐结果");check(new JSONObject(TempleAnalysis.payload(config(0),x).getJSONArray("messages").getJSONObject(1).getString("content")).getString("method").equals(method),"valid method");}
        try{new TempleAnalysis.Reading("ordinary_chat","history");throw new AssertionError("unknown method accepted");}catch(IllegalArgumentException ok){}
        try{new TempleAnalysis.Reading("slip",repeat("太",2501));throw new AssertionError("oversize accepted");}catch(IllegalArgumentException ok){}
        try{TempleAnalysis.analyze(null,r,(cfg,req)->{throw new AssertionError("network without API");});throw new AssertionError("no config accepted");}catch(ChatApi.ApiFailure ok){}
        check(TempleAnalysis.clean(repeat("龙",5000)).codePointCount(0,TempleAnalysis.clean(repeat("龙",5000)).length())==TempleAnalysis.OUTPUT_LIMIT,"reply cap");
        check(TempleAnalysis.clean("<think>only thinking").isEmpty(),"incomplete chain hidden");
        AtomicReference<ChatApi.Config> cfg=new AtomicReference<>(config(0));
        AtomicReference<String> error=new AtomicReference<>(),response=new AtomicReference<>();
        AtomicInteger calls=new AtomicInteger();CountDownLatch started=new CountDownLatch(1),release=new CountDownLatch(1),done=new CountDownLatch(1);
        Future<?> future=TempleAnalysis.submit(cfg::get,r,(used,req)->{calls.incrementAndGet();started.countDown();check(release.await(2,TimeUnit.SECONDS),"release mock");return "旧配置回复";},(answer,e)->{error.set(e);response.set(answer);done.countDown();});
        check(started.await(2,TimeUnit.SECONDS),"worker starts");
        try{TempleAnalysis.submit(cfg::get,r,(c,p)->"extra",(a,e)->{});throw new AssertionError("unbounded parallel request");}catch(RejectedExecutionException ok){}
        cfg.set(config(1));release.countDown();
        check(done.await(2,TimeUnit.SECONDS)&&response.get()==null&&error.get().contains("配置已变更"),"discard stale provider reply");
        future.get(2,TimeUnit.SECONDS);
        check(calls.get()==1,"only one call");
        ActivityResult event=ActivityResult.templeSymbols("bazi","completed","甲子","庚辰");
        String js=event.json(1,1,1);check(!js.contains("甲子")&&!js.contains("庚辰")&&!js.contains("public_symbols"),"birth symbols discarded from ledger");
        System.out.println("PASS TempleAnalysis: all nine provider payloads isolated and current-model, six modes, no DOB/history/key body, bounded/sanitized output, mock network, single worker, changed-config discard, birth ledger privacy.");
    }
    private static String repeat(String s,int n){StringBuilder b=new StringBuilder();for(int i=0;i<n;i++)b.append(s);return b.toString();}
}
