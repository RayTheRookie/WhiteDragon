package com.peachice.whitedragon;
import java.util.*;

final class IdleDragonTipsTest {
  private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  private static final String NORMAL="普通招呼";
  public static void main(String[] args){
    int total=IdleDragonTips.ENTRIES.length;check(total>=35&&total<=60,"line count");
    Map<String,IdleDragonTips.Entry> catalog=new HashMap<>();
    for(IdleDragonTips.Entry e:IdleDragonTips.ENTRIES){check(catalog.put(e.text,e)==null,"duplicate text");check(e.text.length()<=36,"long line");}
    for(int tier=0;tier<4;tier++)for(boolean android:new boolean[]{false,true}){
      IdleDragonTips a=new IdleDragonTips(81),b=new IdleDragonTips(81);
      int ordinary=0,substitutions=0,last=-1,previous=-1;String lastLine="";
      Set<String> seen=new HashSet<>();ArrayDeque<String> recent=new ArrayDeque<>();
      for(int i=0;i<24000;i++){
        for(int j=0;j<3;j++)check(a.pick(NORMAL,tier,android,false).equals(NORMAL),"blocked");
        String s=a.pick(NORMAL,tier,android,true),t=b.pick(NORMAL,tier,android,true);
        check(s.equals(t),"blocked gate/randomness altered output");
        if(s.equals(NORMAL)){ordinary++;continue;}
        IdleDragonTips.Entry e=catalog.get(s);check(e!=null&&e.allowed(tier,android),"locked/other platform");
        check(ordinary>=IdleDragonTips.MIN_ORDINARY,"cadence");
        check(!s.equals(lastLine)&&e.topic!=last&&e.topic!=previous,"recent topic/line");
        check(e.game<0||CareModel.gameTier(e.game)<=tier,"wrong game tier");
        check(!recent.contains(s),"last 12 lines repeated");recent.add(s);if(recent.size()>12)recent.remove();
        seen.add(s);substitutions++;ordinary=0;previous=last;last=e.topic;lastLine=s;
      }
      check(substitutions>=2880&&substitutions<=4320,"distribution "+substitutions);
      int eligible=0;for(IdleDragonTips.Entry e:IdleDragonTips.ENTRIES)if(e.allowed(tier,android))eligible++;
      check(seen.size()==eligible,"catalog coverage "+seen.size()+"/"+eligible);
    }
    // Existing scheduler outputs must remain exactly identical, including rest,
    // regardless of text RNG/eligibility. The helper does not share a timer or RNG.
    for(int tier=0;tier<4;tier++){
      TierBehavior a=new TierBehavior(15),b=new TierBehavior(15);IdleDragonTips tips=new IdleDragonTips(633);
      for(long now=0;now<3600000;now+=100){
        if(now%120000==0){a.reset(now);b.reset(now);}
        boolean eligible=now%7000<5500;
        int x=a.tick(tier,now,eligible),y=b.tick(tier,now,eligible);check(x==y,"tier invitation schedule changed");
        if(x==TierBehavior.WAVE||x==TierBehavior.PAT)tips.pick(NORMAL,tier,true,eligible);
      }
    }
    for(int tier=0;tier<4;tier++){
      CareModel c=new CareModel();c.tier=tier;c.fullness=c.energy=c.health=90;
      IdleRoutine a=new IdleRoutine(),b=new IdleRoutine();Random ar=new Random(18),br=new Random(18);
      IdleDragonTips tips=new IdleDragonTips(18);int completions=0;
      for(long now=1000;now<7200000;now+=1000){
        boolean eligible=now%11000<9000;
        int x=a.tick(1000,eligible,c,now,ar),y=b.tick(1000,eligible,c,now,br);
        check(x==y,"routine scheduling changed");
        boolean ac=a.advance(1000),bc=b.advance(1000);
        check(ac==bc&&a.remaining()==b.remaining(),"routine timing changed");
        if(ac){a.stop(ar);b.stop(br);tips.pick(NORMAL,tier,true,eligible);completions++;}
      }
      check(completions>10,"routine timing fixture");
    }
    System.out.println("PASS IdleDragonTips: "+total+" authored lines; 8 tier/platform cases; 192000 eligible draws, 576000 blocked draws; exact reproducibility, 12-18% substitution, >=3 ordinary gap, last 12 lines and last 2 topics excluded, complete eligible rotation, unchanged TierBehavior/IdleRoutine cadence");
  }
}
