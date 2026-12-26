package com.peachice.whitedragon;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import javax.net.ssl.HttpsURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.Base64;

/** Bounded one-shot HTTPS dialogue and memory-summary requests. No telemetry, redirects or remote execution. */
final class ChatApi {
    static final int OPENAI=0, ANTHROPIC=1, GEMINI=2, DEEPSEEK=3, QWEN=4, KIMI=5, OPENROUTER=6, XAI=7, CUSTOM=8;
    static final String[] LABELS={"OpenAI","Anthropic Claude","Google Gemini","DeepSeek","阿里通义千问","Kimi（月之暗面）","OpenRouter","xAI Grok","自定义 OpenAI 兼容"};
    static final String[] DEFAULT_URLS={"https://api.openai.com/v1","https://api.anthropic.com/v1","https://generativelanguage.googleapis.com/v1beta/openai","https://api.deepseek.com","https://dashscope.aliyuncs.com/compatible-mode/v1","https://api.moonshot.cn/v1","https://openrouter.ai/api/v1","https://api.x.ai/v1",""};
    static final String[] DEFAULT_MODELS={"gpt-5-mini","claude-haiku-5-5","gemini-helium","deepseek-flash","qwen-plus","kimi-k3.1-pro","openai/gpt-5-mini","latest",""};
    private static final int LIMIT_BYTES=512*1024; // response only
    static final int REQUEST_BODY_LIMIT=16*1024*1024;
    static final int CURRENT_MESSAGE_LIMIT=1024*1024,SUMMARY_MESSAGE_LIMIT=2*1024*1024;
    static final int VISION_JPEG_LIMIT=500*1024;
    private static final int VISION_BODY_LIMIT=REQUEST_BODY_LIMIT+1024*1024;
    static final class Config {
        final int provider;
        final String baseUrl, model, key;
        Config(int provider,String baseUrl,String model,String key){
            this.provider=provider;
            this.baseUrl=trim(baseUrl);this.model=trim(model);this.key=trim(key);
        }
    }
    private static String trim(String s){return s==null?"":s.trim();}
    static void validate(Config cfg){
        if(cfg==null||cfg.provider<0||cfg.provider>=LABELS.length)throw new IllegalArgumentException("请选择 API 提供商");
        if(cfg.model.isEmpty()||cfg.model.length()>160||hasControl(cfg.model))throw new IllegalArgumentException("请填写有效的模型 ID");
        if(cfg.key.isEmpty()||cfg.key.length()>4096||hasControl(cfg.key)||cfg.key.indexOf(' ')>=0)throw new IllegalArgumentException("请填写有效的 API Key");
        endpoint(cfg);
    }
    private static boolean hasControl(String value){for(int i=0;i<value.length();i++)if(Character.isISOControl(value.charAt(i)))return true;return false;}
    static URL endpoint(Config cfg){
        if(cfg==null||cfg.provider<0||cfg.provider>=LABELS.length)throw new IllegalArgumentException("请选择 API 提供商");
        String raw=cfg.baseUrl;
        try{
            if(raw.length()>1200||raw.isEmpty()||hasControl(raw)||raw.indexOf('\\')>=0)throw new Exception();
            URI u=new URI(raw);
            if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||u.isOpaque())throw new Exception();
            String path=u.getRawPath()==null?"":u.getRawPath();
            while(path.endsWith("/"))path=path.substring(0,path.length()-1);
            if(path.contains("%")||path.contains("/../")||path.contains("/./")||path.endsWith("/..")||path.endsWith("/."))throw new Exception();
            String suffix=cfg.provider==ANTHROPIC?"/messages":"/chat/completions";
            if(!path.endsWith(suffix)){
                if(path.isEmpty()&&cfg.provider!=DEEPSEEK&&cfg.provider!=CUSTOM){
                    if(cfg.provider==GEMINI)path="/v1beta/openai";else if(cfg.provider==OPENROUTER)path="/api/v1";else if(cfg.provider==QWEN)path="/compatible-mode/v1";else path="/v1";
                }
                path+=suffix;
            }
            return new URI("https",null,u.getHost(),u.getPort(),path,null,null).toURL();
        }catch(Exception e){throw new IllegalArgumentException("API 地址仅支持 HTTPS，不能含账号、查询参数或片段");}
    }
    private static JSONObject turn(String role,String text)throws JSONException{
        return new JSONObject().put("role",role).put("content",text);
    }
    static JSONObject payload(Config cfg,String system,JSONArray history,String message)throws JSONException {
        return payload(cfg,system,history,message,false);
    }
    private static JSONObject payload(Config cfg,String system,JSONArray history,String message,boolean summarizing)throws JSONException {
        validate(cfg);
        if(system==null||system.length()>24000||message==null||message.length()>(summarizing?SUMMARY_MESSAGE_LIMIT:CURRENT_MESSAGE_LIMIT)||message.trim().isEmpty())throw new IllegalArgumentException("消息或上下文过长");
        JSONArray messages=new JSONArray();
        boolean anthropic=cfg.provider==ANTHROPIC;
        if(!anthropic)messages.put(turn("system",system));
        // Never accept system, developer, tool, or arbitrary content blocks from chat history.
        if(history!=null){
            for(int i=0;i<history.length();i++){
                if(i>=ChatMemory.ANCHOR*2&&i<history.length()-ChatMemory.POST_WINDOW*2)continue;
                JSONObject m=history.optJSONObject(i);if(m==null)continue;
                String role=m.optString("role","");
                Object content=m.opt("content");
                if(!("user".equals(role)||"assistant".equals(role))||!(content instanceof String))continue;
                String str=(String)content;if(str.isEmpty())continue;
                if(str.getBytes(StandardCharsets.UTF_8).length>ChatMemory.MAX_ROUND_BYTES+2048)throw new IllegalArgumentException("历史单轮过大，未截断原始记忆");
                messages.put(turn(role,str));
            }
        }
        messages.put(turn("user",message));
        JSONObject body=new JSONObject().put("model",cfg.model).put("messages",messages);
        if(anthropic){body.put("system",system).put("max_tokens",summarizing?4096:256);}
        else {
            body.put("stream",false);
            // Reasoning models can count internal tokens; allow a finite budget while clipping visible output.
            body.put(cfg.provider==OPENAI?"max_completion_tokens":"max_tokens",summarizing?4096:1024);
            if(cfg.provider==OPENAI&&cfg.model.equals("gpt-5-mini"))body.put("reasoning_effort","minimal");
        }
        return body;
    }
    /** Temple readings are independent one-shot requests, never a chat or summary. */
    static JSONObject templePayload(Config cfg,String system,String message)throws JSONException {
        JSONObject body=payload(cfg,system,null,message,false);
        body.put(cfg.provider==OPENAI?"max_completion_tokens":"max_tokens",cfg.provider==ANTHROPIC?900:1800);
        return body;
    }
    static String sendTemple(Config cfg,JSONObject request)throws Exception {
        return sendRaw(cfg,request,false);
    }
    static JSONObject summaryPayload(Config cfg,String batch)throws JSONException {
        return payload(cfg,ChatMemory.SUMMARY_PROMPT,null,batch,true);
    }
    static String summarize(Config cfg,String batch)throws Exception {
        return ChatMemory.parseSummary(sendRaw(cfg,summaryPayload(cfg,batch),false));
    }
    static String complete(Config cfg,String system,JSONArray history,String message)throws Exception {
        String raw=completeRaw(cfg,system,history,message);
        String reply=singleLine(raw);
        if(reply.isEmpty())throw new ApiFailure("模型没有返回正文，试试非推理模型或检查额度");
        return reply;
    }
    static ChatReply completeReply(Config cfg,String system,JSONArray history,String message)throws Exception {
        return ChatReply.parse(completeRaw(cfg,system,history,message));
    }
    /**
     * Separate explicit-approval path: never include captured images in ordinary history or auto chat.
     * No URL fetching: image bytes are in memory and only the current user message has an image.
     */
    static JSONObject visionPayload(Config cfg,String system,JSONArray history,String message,byte[] jpeg)throws JSONException {
        if(jpeg==null||jpeg.length<4||jpeg.length>VISION_JPEG_LIMIT||
           (jpeg[0]&255)!=255||(jpeg[1]&255)!=216||(jpeg[2]&255)!=255||
           (jpeg[jpeg.length-2]&255)!=255||(jpeg[jpeg.length-1]&255)!=217)
            throw new IllegalArgumentException("仅支持有效 JPEG 截图，最大 500 KiB");
        JSONObject body=payload(cfg,system,history,message);
        String encoded=Base64.getEncoder().encodeToString(jpeg);
        JSONArray blocks=new JSONArray().put(new JSONObject().put("type","text").put("text",message));
        if(cfg.provider==ANTHROPIC)
            blocks.put(new JSONObject().put("type","image").put("source",new JSONObject()
                    .put("type","base64").put("media_type","image/jpeg").put("data",encoded)));
        else
            blocks.put(new JSONObject().put("type","image_url").put("image_url",new JSONObject()
                    .put("url","data:image/jpeg;base64,"+encoded)));
        JSONArray messages=body.getJSONArray("messages");
        messages.getJSONObject(messages.length()-1).put("content",blocks);
        return body;
    }
    static ChatReply completeVision(Config cfg,String system,JSONArray history,String message,byte[] jpeg)throws Exception {
        JSONObject request=visionPayload(cfg,system,history,message,jpeg);
        return ChatReply.parse(sendRaw(cfg,request,true));
    }
    static VisionEvent watchVisionEvent(Config cfg,JSONArray history,String envelope,byte[] jpeg,java.util.function.BooleanSupplier allowed)throws Exception{
        JSONObject request=visionPayload(cfg,VisionEvent.WATCH_PROMPT,history,envelope,jpeg);
        return VisionEvent.parse(sendRaw(cfg,request,true,allowed),false);
    }
    static String manualVisionRaw(Config cfg,String system,JSONArray history,String envelope,byte[] jpeg)throws Exception{
        return sendRaw(cfg,visionPayload(cfg,system+"\n"+VisionEvent.MANUAL_RULES,history,envelope,jpeg),true);
    }
    static String summarize(Config cfg,String batch,java.util.function.BooleanSupplier allowed)throws Exception{
        String raw=sendRaw(cfg,summaryPayload(cfg,batch),false,allowed);
        return raw==null?null:ChatMemory.parseSummary(raw);
    }
    static String watchVision(Config cfg,byte[] jpeg,java.util.function.BooleanSupplier allowed)throws Exception{
        JSONObject request=visionPayload(cfg,WatchSession.PROMPT,new JSONArray(),"看到什么有趣的细节了吗？",jpeg);
        String reply=sendRaw(cfg,request,true,allowed);return reply==null?null:ChatApi.singleLine(reply);
    }
    private static String completeRaw(Config cfg,String system,JSONArray history,String message)throws Exception {
        return sendRaw(cfg,payload(cfg,system,history,message),false);
    }
    private static String sendRaw(Config cfg,JSONObject request,boolean vision)throws Exception {
        return sendRaw(cfg,request,vision,null);
    }
    private static String sendRaw(Config cfg,JSONObject request,boolean vision,java.util.function.BooleanSupplier allowed)throws Exception {
        if(allowed!=null&&!allowed.getAsBoolean())return null;
        byte[] data=request.toString().getBytes(StandardCharsets.UTF_8);
        if(data.length>(vision?VISION_BODY_LIMIT:REQUEST_BODY_LIMIT))throw new IOException("对话上下文过长，历史原文未截断");
        HttpsURLConnection connection=null;
        try{
            connection=(HttpsURLConnection)endpoint(cfg).openConnection();
            connection.setConnectTimeout(15000);connection.setReadTimeout(40000);
            connection.setInstanceFollowRedirects(false);connection.setUseCaches(false);
            connection.setRequestMethod("POST");connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type","application/json; charset=UTF-8");
            connection.setRequestProperty("Accept","application/json");
            if(cfg.provider==ANTHROPIC){
                connection.setRequestProperty("x-api-key",cfg.key);
                connection.setRequestProperty("anthropic-version","2026-10-21");
            }else connection.setRequestProperty("Authorization","Bearer "+cfg.key);
            connection.setFixedLengthStreamingMode(data.length);
            try(OutputStream out=connection.getOutputStream()){
                if(allowed!=null&&!allowed.getAsBoolean())return null;
                out.write(data);
            }
            int status=connection.getResponseCode();
            if(status<200||status>=300){
                if(vision&&(status==400||status==415||status==422))throw new ApiFailure("当前 API 或模型可能不支持视觉输入，请在设置中选择支持图片的模型");
                throw new ApiFailure(errorForStatus(status));
            }
            String json;try(InputStream in=connection.getInputStream()){json=readLimited(in);}
            return extractRaw(cfg.provider,new JSONObject(json));
        }catch(ApiFailure e){throw e;}
        catch(java.net.SocketTimeoutException e){throw new IOException("请求超时，请稍后再试");}
        catch(javax.net.ssl.SSLException e){throw new IOException("HTTPS 安全连接失败，请检查 API 地址");}
        catch(JSONException e){throw new IOException("API 返回格式异常，请检查模型与提供商");}
        catch(IOException e){throw new IOException("无法连接 API，请检查网络、地址或模型配置");}
        finally{if(connection!=null)connection.disconnect();}
    }
    static class ApiFailure extends IOException{private static final long serialVersionUID=1L;ApiFailure(String msg){super(msg);}}
    static String errorForStatus(int status){
        if(status==401||status==403)return "API 认证或权限失败，请检查 API Key";
        if(status==402)return "API 余额不足，请检查账户";
        if(status==429)return "API 限流或额度不足，请稍后重试";
        if(status==400||status==422)return "API 请求参数不兼容，请检查模型 ID 或上下文上限（历史原文未删减）";
        if(status==404)return "API 地址或模型不存在";
        if(status>=300&&status<400)return "API 返回重定向，已阻止以保护密钥";
        if(status>=500)return "模型服务暂时不可用";
        return "API 请求失败（HTTP "+status+"）";
    }
    private static String readLimited(InputStream in)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[4096];int count,total=0;
        while((count=in.read(buf))!=-1){total+=count;if(total>LIMIT_BYTES)throw new IOException("API 回复过大");out.write(buf,0,count);}
        return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }
    private static String textBlocks(Object o){
        if(o instanceof String)return (String)o;
        if(o instanceof JSONArray){
            StringBuilder text=new StringBuilder();JSONArray a=(JSONArray)o;
            for(int i=0;i<a.length();i++){
                JSONObject b=a.optJSONObject(i);
                if(b!=null&&"text".equals(b.optString("type"))&&b.opt("text") instanceof String)text.append(b.optString("text"));
            }
            return text.toString();
        }
        return "";
    }
    static String extract(int provider,JSONObject data)throws IOException{
        String answer=singleLine(extractRaw(provider,data));
        if(answer.isEmpty())throw new ApiFailure("模型没有返回正文，试试非推理模型或检查额度");
        return answer;
    }
    static String extractRaw(int provider,JSONObject data)throws IOException{
        String answer="";
        if(provider==ANTHROPIC)answer=textBlocks(data.opt("content"));
        else {
            JSONArray choices=data.optJSONArray("choices");
            JSONObject first=choices==null?null:choices.optJSONObject(0);
            JSONObject msg=first==null?null:first.optJSONObject("message");
            if(msg!=null)answer=textBlocks(msg.opt("content"));
        }
        if(answer.trim().isEmpty())throw new ApiFailure("模型没有返回正文，试试非推理模型或检查额度");
        return answer;
    }
    static String shorten(String s,int points){
        if(s.codePointCount(0,s.length())<=points)return s;
        return s.substring(0,s.offsetByCodePoints(0,points));
    }
    static String singleLine(String raw){
        if(raw==null)return "";
        String s=raw.replaceAll("(?is)<(think|thinking|reasoning)>.*?</\\1>","")
                    .replaceAll("(?is)<(think|thinking|reasoning)>.*$","")
                    .replaceAll("[\\p{Cntrl}\\s]+"," ").trim();
        // Keep the first meaningful sentence; decimal punctuation in IDs should not end it.
        int end=-1;
        for(int i=0;i<s.length();i++){char c=s.charAt(i);
            if(c=='。'||c=='！'||c=='？'||c=='!'||c=='?'||((c=='.')&&(i+1==s.length()||Character.isWhitespace(s.charAt(i+1))))){
                int j=i+1;while(j<s.length()&&"。！？!?~～".indexOf(s.charAt(j))>=0)j++;end=j;break;
            }
        }
        if(end>0)s=s.substring(0,end);
        return s.codePointCount(0,s.length())>60?shorten(s,59)+"…":s;
    }
}
