package com.peachice.whitedragon;
import org.json.*;
import java.util.Base64;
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
  System.out.println("ChatVisionTest: 9 provider vision payloads, historical images excluded, strict JPEG/size and ordinary text isolation passed (no live requests).");
 }
}
