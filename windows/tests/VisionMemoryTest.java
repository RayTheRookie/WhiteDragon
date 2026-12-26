package com.peachice.whitedragon;
import org.json.*;
import java.util.Base64;
public final class VisionMemoryTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args)throws Exception{
        ChatMemory m=new ChatMemory();
        String env="{\"message\":\"\",\"pet_context\":{\"recent_events\":[]},\"external_context\":{\"data\":\"raw_secret\"},\"phone_context\":{\"foreground_app\":\"private_window\"}}";
        String normal="{\"message\":\"hi\",\"pet_context\":{\"recent_events\":[]}}";
        for(int i=0;i<80;i++){
            if(i%2==0)check(m.append(normal,"对话"+i,"回应"+i,false,100000+i),"chat");
            else {
                VisionEvent e=VisionEvent.parse("{\"event\":\"编译出现错误"+i+"\",\"dialogue\":\"\"}",false);
                check(m.appendVision(env,"",e,false,100000+i),"silent view");
            }
        }
        check(m.raw.size()==80&&m.due(200000),"mixed counts");
        check(m.display().length()==20,"silent views no fake bubble");
        check(m.history().length()==160&&m.history().getJSONObject(2).getString("content").contains("编译出现错误1"),"next chat sees visual text");
        check(!m.save().contains("raw_secret")&&!m.save().contains("private_window"),"no raw external content");
        JSONObject batch=new JSONObject(m.summaryInput());
        check(batch.getJSONArray("rounds").length()==20&&batch.getJSONArray("rounds").getJSONObject(1).getString("visual_event").contains("编译"),"summary merges mixed order");
        m.fail(200000);check(!m.due(200001)&&m.raw.size()==80,"failure safe");
        ChatMemory r=ChatMemory.restore(m.save());
        check(!r.loadFailed&&r.raw.size()==80&&r.acceptSummary("先前编译报错，并进行普通聊天。"),"reload and compact");
        check(r.raw.size()==60&&r.summarized==20&&r.withSummary(normal).contains("先前编译报错")&&r.recentVision().contains("编译出现错误79"),"old summary and latest raw");
        VisionEvent redacted=VisionEvent.parse("{\"event\":\"sk-abc123456789\",\"dialogue\":\"SKIP\"}",false);
        check(!redacted.event.contains("sk-")&&redacted.dialogue.isEmpty(),"redact key");
        check(r.appendVision(env,"看看屏幕",VisionEvent.parse("{\"event\":\"出现胜利提示\",\"dialogue\":\"好耶！\",\"action\":\"happy\"}",true),true,200001),"manual screenshot");
        check(r.display().toString().contains("看看屏幕")&&r.display().toString().contains("好耶")&&r.recentVision().contains("出现胜利"),"manual display");
        for(String bad:new String[]{"{}","{\"event\":\"x\",\"dialogue\":\"\",\"action\":\"open_app\"}","{\"event\":\"x\",\"dialogue\":5}","{\"event\":\"x\",\"dialogue\":\"\"} trailing"}){
            try{VisionEvent.parse(bad,false);throw new AssertionError("bad accepted");}catch(JSONException ok){}
        }
        byte[] jpeg=Base64.getDecoder().decode(WindowCompanionTest.jpeg(false).substring(5));
        for(int p=0;p<ChatApi.LABELS.length;p++){
            ChatApi.Config c=ChatMemoryTest.cfg(p,"dummy");
            JSONObject req=ChatApi.visionPayload(c,VisionEvent.WATCH_PROMPT,r.history(),r.withSummary(normal),jpeg);
            JSONArray msgs=req.getJSONArray("messages");
            check(msgs.toString().contains("编译出现错误")&&msgs.toString().contains("先前编译报错")&&msgs.toString().contains("base64"),"vision sees shared memory provider"+p);
            for(int i=0;i<msgs.length()-1;i++)check(msgs.getJSONObject(i).get("content") instanceof String,"no historical images");
            check(ChatApi.watchVisionEvent(c,r.history(),normal,jpeg,()->false)==null,"cancel no request");
        }
        ChatMemory legacy=new ChatMemory();legacy.append(normal,"old","oldreply",false,1);
        check(!ChatMemory.restore(legacy.save()).loadFailed,"4.5.8 migration");
        System.out.println("PASS mixed anchor40 + chat/vision20+20, silent observations, privacy marker, timestamps, summary/retry, compatibility, 9 provider payloads, cancellation");
    }
}
