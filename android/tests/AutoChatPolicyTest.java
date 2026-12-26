package com.peachice.whitedragon;
public final class AutoChatPolicyTest{
    private static void ok(boolean b){if(!b)throw new AssertionError("auto chat policy");}
    public static void main(String[] args){
        AutoChatPolicy a=new AutoChatPolicy(101);long now=1000,wall=10_000_000;
        a.observeInteraction(now);ok(a.poll(false,now+600000,wall+600000,1)==null);
        ok("idle".equals(a.poll(true,now+AutoChatPolicy.IDLE_MAX+1,wall+600000,1)));
        a.attempted(now+600000,wall+600000,1);ok(a.used==1);ok(a.poll(true,now+610000,wall+610000,1)==null);
        int events=0;for(int i=0;i<180;i++){AutoChatPolicy p=new AutoChatPolicy(i*871L);p.event(1000);String e=p.poll(true,7000,1_000_000,2);if("interaction".equals(e))events++;}
        ok(events>20&&events<80);
        for(int i=1;i<AutoChatPolicy.DAILY_LIMIT;i++){long n=now+(i+1)*600000L;ok("idle".equals(a.poll(true,n,wall+(i+1)*600000L,1)));a.attempted(n,wall+(i+1)*600000L,1);}
        ok(a.used==12&&a.poll(true,now+20*600000L,wall+20*600000L,2)==null); // no midnight reset
        String persisted=a.saveWindow();AutoChatPolicy b=new AutoChatPolicy(2);b.restoreWindow(persisted);ok(b.currentUsed(wall+20*600000L)==12);
        ok(a.currentUsed(wall+AutoChatPolicy.DAY+600001)==11);
        a.configure(24,15);ok(a.cooldown==15000&&a.limit==24);
        AutoChatPolicy c=new AutoChatPolicy(21);c.configure(2,15);c.observeInteraction(now);ok("idle".equals(c.poll(true,now+100000,wall+100000,1)));c.attempted(now+100000,wall+100000,1);
        ok(c.poll(true,now+110000,wall+110000,1)==null);c.configure(0,15);ok(c.poll(true,now+600000,wall+600000,1)==null);
        System.out.println("AutoChatPolicyTest: "+events+"/180 randomized interactions, variable trigger delays, configurable cooldown/cap, rolling 24h not midnight reset, persist/reload, disable.");
    }
}
