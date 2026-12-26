package com.peachice.whitedragon;
import org.json.*;
public final class ChatReplyTest{
 static void ok(boolean b){if(!b)throw new AssertionError("ChatReply fixture");}
 static boolean zero(ChatReply r){for(int n:r.delta)if(n!=0)return false;return true;}
 static int total(ChatReply r){int x=0;for(int d:r.delta){ok(Math.abs(d)<=2);x+=Math.abs(d);}return x;}
 public static void main(String[] args)throws Exception{
   String json="{\"dialogue\":\"小龙很开心！\",\"action\":\"WAVE\",\"delta\":{\"affection\":999,\"health\":-999,\"fullness\":2,\"energy\":2,\"tokens\":100000,\"tier\":3}}";
   ChatReply r=ChatReply.parse(json);
   ok(r.dialogue.equals("小龙很开心！")&&r.action.equals("wave")&&r.delta.length==8);
   ok(r.delta[0]==2&&r.delta[1]==-2&&r.delta[2]==2&&r.delta[3]==0&&total(r)==6);
   ok(ChatReply.parse("```json\n"+json+"\n```").action.equals("wave"));
   ChatReply malformed=ChatReply.parse("{\"dialogue\":\"短句\",\"action\":\"wave\",\"delta\":{");ok(zero(malformed)&&malformed.action.equals("idle")&&!malformed.dialogue.contains("{"));
   ChatReply plain=ChatReply.parse("好呀！来玩吧。");ok(plain.dialogue.equals("好呀！")&&zero(plain)&&plain.action.equals("idle"));
   ChatReply bad=ChatReply.parse("{\"dialogue\":\"看我！\",\"action\":\"buy_store\",\"delta\":{\"affection\":\"2\",\"health\":1.0,\"fullness\":false,\"energy\":{\"value\":2},\"knowledge\":1,\"coins\":999}}");
   ok(bad.action.equals("idle")&&bad.delta[4]==1&&total(bad)==1);
   ok(zero(ChatReply.parse("{'dialogue':'no','delta':{'affection':2}}")));
   ok(zero(ChatReply.parse("{\"dialogue\":\"one\",\"dialogue\":\"two\",\"delta\":{\"affection\":2}}")));
   ok(zero(ChatReply.parse("{\"dialogue\":\"hi\",\"delta\":{\"affection\":2,}}")));
   ok(zero(ChatReply.parse("prefix "+json)));
   StringBuilder longText=new StringBuilder();for(int i=0;i<400;i++)longText.append("🐉");
   ChatReply bounded=ChatReply.parse(new JSONObject().put("dialogue",longText.toString()).put("action","heart").put("delta",new JSONObject()).toString());ok(bounded.dialogue.codePointCount(0,bounded.dialogue.length())==60);
   JSONObject open=new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",new JSONObject().put("content",json))));
   ok(ChatApi.extractRaw(ChatApi.OPENAI,open).equals(json));
   JSONObject claude=new JSONObject().put("content",new JSONArray().put(new JSONObject().put("type","thinking").put("thinking","秘密")).put(new JSONObject().put("type","text").put("text",json)));
   ok(ChatReply.parse(ChatApi.extractRaw(ChatApi.ANTHROPIC,claude)).action.equals("wave"));
   System.out.println("ChatReplyTest: 13 structured/fenced/plain/malformed fixtures; integer-only, whitelist, delta clamp and 60-codepoint limits passed.");
 }
}
