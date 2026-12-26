package com.peachice.whitedragon;
public final class ChatContextTest {
    static void check(boolean ok){if(!ok)throw new AssertionError("chat context");}
    public static void main(String[] args){
        long now=1766550000000L;
        ChatContext ctx=new ChatContext();CareModel c=new CareModel();
        for(int i=0;i<16;i++)ctx.record("food","food#"+i,"accepted",now-i*1000);
        c.tier=2;c.affection=20;c.health=65;c.mood=89;c.plumpUntil=now+10000L;
        String s=ctx.snapshot(c,"idle","study",now);
        check(s.contains("\"tier\":\"Plus\"")&&s.contains("\"effective_trust\":220")&&s.contains("\"affection\":20")&&s.contains("\"health\":65")&&s.contains("\"plump\":true"));
        check(!s.contains("\"action\":\"food#0\"")&&!s.contains("\"action\":\"food#3\"")&&s.contains("\"action\":\"food#4\"")&&s.contains("\"action\":\"food#15\""));
        int count=0;for(int ix=0;(ix=s.indexOf("\"timestamp_ms\"",ix))>=0;ix++)count++;check(count==12);
        ChatContext restored=new ChatContext();restored.restoreEvents(ctx.saveEvents());
        check(s.equals(restored.snapshot(c,"idle","study",now)));
        check(restored.snapshot(c,"idle","study",now+48L*3600000).endsWith("\"recent_events\":[]}"));
        restored.restoreEvents("bad data");
        check(restored.snapshot(c,"idle","study",now).endsWith("\"recent_events\":[]}"));
        check(ChatContext.userEnvelope("a\"\\\n\t🌟",s).startsWith("{\"message\":\"a\\\"\\\\\\n\\t\\ud83c\\udf1f\",\"pet_context\":{"));
        check(ChatContext.bounded("🍪🍪",1).equals("🍪"));
        check(ChatContext.automaticEnvelope("idle",s).startsWith("{\"trigger\":\"idle\",\"message\":\"\",\"pet_context\":{"));
        check(ChatContext.systemPrompt().contains("Free")&&ChatContext.systemPrompt().contains("最多60")&&ChatContext.systemPrompt().contains("GPT小白龙"));
        check(ChatContext.systemPrompt().contains("平常对白不要直接念出来")&&ChatContext.systemPrompt().contains("玩家明确问数值、规则或结算时可如实简短回答"));
        check(s.contains("\"hungry\":false")&&s.contains("\"hunger_prolonged\":false"));
        c.fullness=6;c.hungerMillis=CareModel.HUNGER_GRACE;String hungry=ctx.snapshot(c,"idle","idle",now);
        check(hungry.contains("\"hungry\":true")&&hungry.contains("\"hunger_prolonged\":true")&&hungry.contains("\"hunger_active_ms\":"+CareModel.HUNGER_GRACE));
        ctx.clearEvents();check(ctx.snapshot(c,"idle","idle",now).endsWith("\"recent_events\":[]}"));
        System.out.println("ChatContextTest: all eight attributes, effective trust, bounded latest events, expiry, JSON escaping and persistence verified.");
        System.out.println(s);
    }
}
