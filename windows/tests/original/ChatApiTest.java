package com.peachice.whitedragon;
import org.json.*;
public final class ChatApiTest {
    private static void ok(boolean b){if(!b)throw new AssertionError("ChatApi fixture");}
    private static ChatApi.Config cfg(int i){return new ChatApi.Config(i,i==ChatApi.CUSTOM?"https://example.test/v1":ChatApi.DEFAULT_URLS[i],i==ChatApi.CUSTOM?"text-model":ChatApi.DEFAULT_MODELS[i],"test-only-key");}
    public static void main(String[] args)throws Exception{
        JSONArray history=new JSONArray().put(new JSONObject().put("role","system").put("content","not allowed"))
                .put(new JSONObject().put("role","user").put("content","你好"))
                .put(new JSONObject().put("role","assistant").put("content","好呀"));
        for(int i=0;i<ChatApi.LABELS.length;i++){
            ChatApi.Config c=cfg(i);
            ChatApi.validate(c);
            String endpoint=ChatApi.endpoint(c).toString();
            ok(endpoint.endsWith(i==ChatApi.ANTHROPIC?"/messages":"/chat/completions"));
            ok(endpoint.startsWith("https://"));
            JSONObject body=ChatApi.payload(c,"系统",history,"玩什么");
            ok(!body.toString().contains("test-only-key")&&!body.toString().contains("not allowed"));
            JSONArray turns=body.getJSONArray("messages");
            ok(turns.getJSONObject(turns.length()-1).getString("content").equals("玩什么"));
            ok(turns.length()==(i==ChatApi.ANTHROPIC?3:4));
            if(i==ChatApi.ANTHROPIC)ok(body.getString("system").equals("系统")&&body.has("max_tokens"));
            else ok(turns.getJSONObject(0).getString("role").equals("system")&&body.has(i==ChatApi.OPENAI?"max_completion_tokens":"max_tokens"));
        }
        for(String bad:new String[]{"http://example.test/v1","https://user:pass@example.test/v1","https://example.test/v1?key=x","https://example.test/#fragment","https://example.test/../v1","https://example.test/%2f"}){
            boolean rejected=false;try{ChatApi.endpoint(new ChatApi.Config(ChatApi.CUSTOM,bad,"model","test"));}catch(IllegalArgumentException e){rejected=true;}ok(rejected);
        }
        ok(ChatApi.endpoint(new ChatApi.Config(ChatApi.CUSTOM,"https://example.test/v1/chat/completions/","model","key")).toString().equals("https://example.test/v1/chat/completions"));
        JSONObject open=new JSONObject("{\"choices\":[{\"message\":{\"content\":\"<think>秘密</think>小龙来啦！第二句不要\",\"reasoning_content\":\"思考\"}}]}");
        ok(ChatApi.extract(ChatApi.OPENAI,open).equals("小龙来啦！"));
        JSONObject claude=new JSONObject("{\"content\":[{\"type\":\"thinking\",\"thinking\":\"秘密\"},{\"type\":\"text\",\"text\":\"来摸摸头吧。再说一句\"}]}");
        ok(ChatApi.extract(ChatApi.ANTHROPIC,claude).equals("来摸摸头吧。"));
        JSONObject block=new JSONObject("{\"choices\":[{\"message\":{\"content\":[{\"type\":\"text\",\"text\":\"哈喽～\"}]}}]}");
        ok(ChatApi.extract(ChatApi.CUSTOM,block).equals("哈喽～"));
        boolean empty=false;try{ChatApi.extract(ChatApi.OPENAI,new JSONObject("{\"choices\":[{\"message\":{\"reasoning_content\":\"only\"}}]}"));}catch(java.io.IOException e){empty=true;}
        ok(empty);
        StringBuilder longReply=new StringBuilder();for(int i=0;i<120;i++)longReply.append("🐉");
        ok(ChatApi.singleLine(longReply.toString()).codePointCount(0,ChatApi.singleLine(longReply.toString()).length())==60);
        ok(ChatApi.errorForStatus(302).contains("重定向"));
        System.out.println("ChatApiTest: 9 provider payloads, HTTPS validation and synthetic response fixtures passed without provider calls.");
    }
}
