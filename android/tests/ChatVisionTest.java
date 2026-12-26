package com.peachice.whitedragon;
import org.json.*;
import java.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.cert.Certificate;
import javax.net.ssl.HttpsURLConnection;
public final class ChatVisionTest{
 static void require(boolean b){if(!b)throw new AssertionError("vision payload");}
 public static void main(String[] a)throws Exception{
  byte[] jpeg={(byte)0xff,(byte)0xd8,(byte)0xff,1,2,(byte)0xff,(byte)0xd9};
  JSONArray history=new JSONArray().put(new JSONObject().put("role","user").put("content","hello"))
      .put(new JSONObject().put("role","user").put("content",new JSONArray().put("not valid historical content")));
  String encoded=Base64.getEncoder().encodeToString(jpeg);
  for(int i=0;i<ChatApi.LABELS.length;i++){
   ChatApi.Config config=new ChatApi.Config(i,i==ChatApi.CUSTOM?"https://example.invalid/v1":ChatApi.DEFAULT_URLS[i],i==ChatApi.CUSTOM?"model":ChatApi.DEFAULT_MODELS[i],"fake-key");
   JSONObject body=ChatApi.visionPayload(config,"sys",history,"only now",jpeg);
   JSONArray m=body.getJSONArray("messages"); JSONArray content=m.getJSONObject(m.length()-1).getJSONArray("content");
   require(content.length()==2&&content.getJSONObject(0).getString("text").equals("only now"));
   JSONObject image=content.getJSONObject(1);
   if(i==ChatApi.ANTHROPIC){JSONObject src=image.getJSONObject("source");require(image.getString("type").equals("image")&&src.getString("type").equals("base64")&&src.getString("media_type").equals("image/jpeg")&&src.getString("data").equals(encoded));}
   else require(image.getString("type").equals("image_url")&&image.getJSONObject("image_url").getString("url").equals("data:image/jpeg;base64,"+encoded));
   for(int j=0;j<m.length()-1;j++)require(m.getJSONObject(j).get("content") instanceof String);
   JSONObject normal=ChatApi.payload(config,"sys",history,"ordinary");
   require(normal.getJSONArray("messages").getJSONObject(normal.getJSONArray("messages").length()-1).get("content") instanceof String);
   for(byte[] invalid:new byte[][]{null,new byte[]{1,2,3,4},new byte[]{(byte)255,(byte)216,(byte)255,0},new byte[ChatApi.VISION_JPEG_LIMIT+1]}){
    try{ChatApi.visionPayload(config,"sys",history,"test",invalid);throw new AssertionError("invalid image accepted");}
    catch(IllegalArgumentException ok){}
   }
  }
  approvedMemory(jpeg);
  System.out.println("ChatVisionTest: 9 provider vision payloads, historical images excluded, strict JPEG/size and ordinary text isolation passed (no live requests).");
 }
 /** Actual ChatApi transport with a fake HTTPS connection; no credentials or network. */
 static ByteArrayOutputStream sent;
 static String response;
 static int calls;
 static void approvedMemory(byte[] jpeg)throws Exception{
  URL.setURLStreamHandlerFactory(protocol->"https".equals(protocol)?new URLStreamHandler(){
   protected URLConnection openConnection(URL url){
    return new HttpsURLConnection(url){
     public void connect(){}
     public void disconnect(){}
     public boolean usingProxy(){return false;}
     public String getCipherSuite(){return "mock";}
     public Certificate[] getLocalCertificates(){return null;}
     public Certificate[] getServerCertificates(){return null;}
     public OutputStream getOutputStream(){calls++;sent=new ByteArrayOutputStream();return sent;}
     public int getResponseCode(){return 200;}
     public InputStream getInputStream(){return new ByteArrayInputStream(response.getBytes(StandardCharsets.UTF_8));}
    };
   }
  }:null);
  ChatApi.Config cfg=new ChatApi.Config(ChatApi.CUSTOM,"https://example.invalid/v1","mock","fake-key");
  String raw=new JSONObject().put("event","正在调试编译错误").put("dialogue","加油呀！").put("action","wave").put("delta",new JSONObject()).toString();
  response=mockResponse(raw);
  ChatMemory memory=new ChatMemory();
  String envelope=new JSONObject().put("message","看看屏幕").put("external_context",new JSONObject().put("kind","screenshot").put("data","private screenshot marker")).put("phone_context",new JSONObject().put("app","private phone marker")).toString();
  String returned=ChatApi.manualVisionRaw(cfg,"sys",memory.history(),envelope,jpeg);
  require(calls==1&&returned.equals(raw));
  JSONObject payload=new JSONObject(sent.toString("UTF-8"));
  JSONArray msgs=payload.getJSONArray("messages");
  require(msgs.getJSONObject(0).getString("content").contains(VisionEvent.MANUAL_RULES));
  JSONArray blocks=msgs.getJSONObject(msgs.length()-1).getJSONArray("content");
  require(blocks.getJSONObject(1).getJSONObject("image_url").getString("url").endsWith(Base64.getEncoder().encodeToString(jpeg)));
  VisionEvent vision=VisionEvent.parse(returned,true);
  require(vision.event.equals("正在调试编译错误")&&ChatReply.parse(returned).action.equals("wave"));
  require(memory.appendVision(envelope,"看看屏幕",vision,true,1730000000000L));
  require(memory.raw.size()==1&&memory.raw.get(0).getString("trigger").equals("vision_manual"));
  String save=memory.save();
  require(save.contains("visual_event")&&save.contains("正在调试编译错误")&&!save.contains("private screenshot marker")&&!save.contains("private phone marker")&&!save.contains(Base64.getEncoder().encodeToString(jpeg)));
  memory=ChatMemory.restore(save);require(!memory.loadFailed&&memory.raw.size()==1);
  response=mockResponse(new JSONObject().put("dialogue","好呀").put("action","idle").put("delta",new JSONObject()).toString());
  require(ChatApi.completeReply(cfg,"sys",memory.history(),"继续吧").dialogue.equals("好呀"));
  payload=new JSONObject(sent.toString("UTF-8"));require(calls==2&&payload.toString().contains("正在调试编译错误")&&!payload.toString().contains("private screenshot marker")&&!payload.toString().contains("data:image"));
  for(int i=0;i<payload.getJSONArray("messages").length();i++)require(payload.getJSONArray("messages").getJSONObject(i).get("content") instanceof String);
  VisionEvent sensitive=VisionEvent.parse(new JSONObject().put("event","sk-sensitive123456").put("dialogue","user@example.com").toString(),true);
  require(!sensitive.event.contains("sk-sensitive")&&sensitive.dialogue.isEmpty());
  require(!memory.append(envelope,"不保存","私人资料",false,1730000000100L)&&memory.raw.size()==1);
  try{VisionEvent.parse("{\"event\":\"bad\"}",true);throw new AssertionError("malformed vision accepted");}catch(JSONException expected){}
  try{VisionEvent.parse("[1,2]",true);throw new AssertionError("nonobject vision accepted");}catch(JSONException expected){}
  require(new ChatMemory().history().length()==0);
  System.out.println("Android manual vision HTTPS mock: one authorized image request, derived event persisted/restored, later text request no pixels or private context, sensitive fields rejected.");
 }
 static String mockResponse(String raw)throws JSONException{
  return new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",new JSONObject().put("content",raw)))).toString();
 }
}
