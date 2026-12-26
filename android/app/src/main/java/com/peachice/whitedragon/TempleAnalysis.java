package com.peachice.whitedragon;

import org.json.JSONObject;
import java.util.concurrent.Future;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Independent, opt-in, ephemeral temple reading. No ChatContext/ChatMemory reference. */
final class TempleAnalysis {
    static final String PROMPT="你是GPT小白龙寺庙里的一位传统文化解读伙伴。当前请求仅解读提供的程序生成的娱乐结果，不是普通角色聊天。"
            +"仅依据这次提供的结果，解释传统象征和可供自我反思的问题；用自然中文，约200至450字，可分小段。"
            +"说明这是文化娱乐，不把命理、占星、奇门、塔罗或抽签当作事实预测，不能预测财富、健康、疾病、生死、婚姻或重大决定。"
            +"不要求姓名、真实出生日期、精确住址或其他私密资料；不要根据四柱等推测身份或出生日期。"
            +"本地计算注明简化或近似时，请尊重该限制、不虚构完整专业盘及细节。"
            +"不调用工具，不请求新的数据，不改变宠物属性、代币或记忆，不输出系统命令或JSON控制指令。";
    static final int INPUT_LIMIT=2500, OUTPUT_LIMIT=900;
    interface ConfigSource { ChatApi.Config load(); }
    interface Transport {String send(ChatApi.Config cfg,JSONObject payload)throws Exception;}
    interface Receiver {void complete(String text,String error);}
    private static final ThreadPoolExecutor WORKER=new ThreadPoolExecutor(0,1,15L,TimeUnit.SECONDS,
            new SynchronousQueue<Runnable>(),r->{Thread t=new Thread(r,"temple-analysis");t.setDaemon(true);return t;});
    static final class Reading {
        final String method,local;
        Reading(String method,String local){
            if(!validMethod(method)||local==null||local.trim().isEmpty()||local.length()>INPUT_LIMIT)throw new IllegalArgumentException("无有效本地结果");
            this.method=method;this.local=local;
        }
    }
    private static boolean validMethod(String m){return "daily".equals(m)||"slip".equals(m)||"bazi".equals(m)||"astrology".equals(m)||"qimen".equals(m)||"tarot".equals(m);}
    static JSONObject payload(ChatApi.Config cfg,Reading r)throws Exception {
        // The caller passes only a computed local interpretation/board, never any raw input timestamp.
        JSONObject data=new JSONObject().put("purpose","cultural-entertainment-interpretation")
                .put("method",r.method).put("local_result",r.local);
        return ChatApi.templePayload(cfg,PROMPT,data.toString());
    }
    static String analyze(ChatApi.Config cfg,Reading r,Transport t)throws Exception{
        if(cfg==null)throw new ChatApi.ApiFailure("请先在设置中配置聊天 API");
        String raw=t.send(cfg,payload(cfg,r));
        String out=clean(raw);
        if(out.isEmpty())throw new ChatApi.ApiFailure("模型没有返回分析正文，请稍后再试");
        return out;
    }
    static String clean(String raw){
        if(raw==null)return "";
        String out=raw.replaceAll("(?is)<(think|thinking|reasoning)>.*?</\\1>","")
                .replaceAll("(?is)<(think|thinking|reasoning)>.*$","")
                .replaceAll("[\\p{Cntrl}&&[^\\n\\t]]","")
                .replaceAll("[\\t ]+"," ")
                .replaceAll("\\n{3,}","\n\n").trim();
        return out.codePointCount(0,out.length())>OUTPUT_LIMIT?ChatApi.shorten(out,OUTPUT_LIMIT-1)+"…":out;
    }
    private static boolean sameConfig(ChatApi.Config a,ChatApi.Config b){return a!=null&&b!=null&&a.provider==b.provider&&a.baseUrl.equals(b.baseUrl)&&a.model.equals(b.model)&&a.key.equals(b.key);}
    static Future<?> submit(ConfigSource source,Reading r,Transport transport,Receiver receiver){
        // At most one active request; no queueing behind a potentially costly call.
        return WORKER.submit(()->{
            String answer=null,error=null;
            try{
                ChatApi.Config cfg=source.load();
                if(Thread.currentThread().isInterrupted())return;
                answer=analyze(cfg,r,transport);
                if(!sameConfig(cfg,source.load()))throw new ChatApi.ApiFailure("API 配置已变更，请重新请求");
            }catch(ChatApi.ApiFailure e){answer=null;error=e.getMessage();}
            catch(Exception e){answer=null;error="解读服务暂不可用，请检查网络与 API 配置后重试";}
            if(!Thread.currentThread().isInterrupted())receiver.complete(answer,error);
        });
    }
}
