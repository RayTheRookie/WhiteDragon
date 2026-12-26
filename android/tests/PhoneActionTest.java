package com.peachice.whitedragon;
public final class PhoneActionTest {
 static void ok(boolean b){if(!b)throw new AssertionError("PhoneAction fixture");}
 static PhoneAction read(String json){return ChatReply.parse("{\"dialogue\":\"好呀！\",\"phone_action\":"+json+"}").phoneAction;}
 static void rejected(String json){ok(read(json)==null);}
 public static void main(String[] args){
   PhoneAction open=read("{\"kind\":\"open_app\",\"target\":\"微信\"}");ok(open!=null&&open.target.equals("微信")&&open.hour==-1);
   ok(read("{\"kind\":\"open_app\",\"target\":\"com.tencent.mm\"}")!=null);
   PhoneAction alarm=read("{\"kind\":\"set_alarm\",\"hour\":7,\"minute\":30,\"label\":\"起床\"}");ok(alarm.hour==7&&alarm.minute==30&&alarm.label.equals("起床"));
   ok(read("{\"kind\":\"set_alarm\",\"hour\":0,\"minute\":0}")!=null);
   ok(read("{\"kind\":\"set_alarm\",\"hour\":23,\"minute\":59}")!=null);
   PhoneAction timer=read("{\"kind\":\"set_timer\",\"seconds\":86400}");ok(timer.seconds==86400);
   for(String kind:new String[]{"status","read_notifications","read_screen","screenshot"})ok(read("{\"kind\":\""+kind+"\"}")!=null);
   ok(read("{\"kind\":\"click\",\"target\":\"com.example:id/button\"}")!=null);
   for(String dir:new String[]{"up","down","left","right"})ok(read("{\"kind\":\"swipe\",\"direction\":\""+dir+"\"}")!=null);
   rejected("{\"kind\":\"execute_shell\",\"command\":\"ls\"}");
   rejected("{\"kind\":\"open_app\",\"target\":\"https://example.com\"}");
   rejected("{\"kind\":\"open_app\",\"target\":\"intent:#Intent;end\"}");
   rejected("{\"kind\":\"open_app\",\"target\":\"微信\",\"extra\":true}");
   rejected("{\"kind\":\"open_app\",\"target\":\"   \"}");
   rejected("{\"kind\":\"set_alarm\",\"hour\":24,\"minute\":0}");
   rejected("{\"kind\":\"set_alarm\",\"hour\":0,\"minute\":60}");
   rejected("{\"kind\":\"set_alarm\",\"hour\":\"7\",\"minute\":30}");
   rejected("{\"kind\":\"set_alarm\",\"hour\":7.0,\"minute\":30}");
   rejected("{\"kind\":\"set_alarm\",\"hour\":7,\"minute\":true}");
   rejected("{\"kind\":\"set_alarm\",\"hour\":7,\"minute\":30,\"label\":null}");
   rejected("{\"kind\":\"set_timer\",\"seconds\":0}");
   rejected("{\"kind\":\"set_timer\",\"seconds\":86401}");
   rejected("{\"kind\":\"set_timer\",\"seconds\":999999999999999999999999999}");
   rejected("{\"kind\":\"status\",\"target\":\"secret\"}");
   rejected("{\"kind\":\"swipe\",\"direction\":\"diagonal\"}");
   rejected("{\"kind\":\"swipe\",\"direction\":\"up\",\"x\":1}");
   rejected("{\"kind\":\"click\",\"target\":\"\\u202eabc\"}");
   rejected("{\"kind\":\"click\",\"target\":\"\\nabc\"}");
   rejected("[{\"kind\":\"status\"}]");
   rejected("\"status\"");
   rejected("null");
   ok(ChatReply.parse("普通短句").phoneAction==null);
   System.out.println("PhoneActionTest: allowlisted action proposal, strict shape/type/range and forbidden URI/controls passed.");
 }
}
