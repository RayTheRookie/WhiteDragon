package com.peachice.whitedragon;
import org.json.*;
public final class NicknameTest{
 static void ok(boolean b){if(!b)throw new AssertionError("nickname fixture");}
 public static void main(String[] args)throws Exception{
   ok(Nicknames.display("").equals("GPT小白龙"));ok(Nicknames.display(" 月月 ").equals("月月"));
   ok(Nicknames.clean("小龙🐉").equals("小龙🐉"));ok(Nicknames.clean("")!=null);
   for(Object v:new Object[]{"超出长度的昵称超过十二个字符了","坏\n名字","test\r","\u202efoo","<script>","{name}",7,JSONObject.NULL})ok(Nicknames.clean(v)==null);
   ok(Nicknames.requested("把昵称改成月月")&&!Nicknames.requested("不要把昵称改成月月")&&!Nicknames.requested("你的昵称是什么"));
   ok(Nicknames.requested("给自己取个名")&&Nicknames.mentions("你叫月月怎么样"));
   ChatReply r=ChatReply.parse("{\"dialogue\":\"叫我月月吧！\",\"action\":\"happy\",\"nickname\":\"月月\"}");ok("月月".equals(r.nickname));
   ok(ChatReply.parse("{\"dialogue\":\"好嘞\",\"nickname\":\"\"}").nickname.equals(""));
   ok(ChatReply.parse("{\"dialogue\":\"你好\",\"nickname\":123}").nickname==null);
   ok(ChatReply.parse("{\"dialogue\":\"你好\"}").nickname==null);
   ok(ChatReply.parse("{\"dialogue\":\"你好\",\"nickname\":\"a\",\"nickname\":\"b\"}").nickname==null);
   JSONObject state=new JSONObject(new ChatContext().snapshot(new CareModel(),"idle","idle",System.currentTimeMillis(),"月月"));
   ok(state.getString("identity").equals("GPT小白龙")&&state.getString("nickname").equals("月月"));
   System.out.println("NicknameTest: fixed GPT identity, optional nickname schema, Unicode validation, user rename intent and malformed proposal handling passed.");
 }
}
