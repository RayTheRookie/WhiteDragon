package com.peachice.whitedragon;
import java.util.Random;

public final class TrustTouchTest {
 private static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 private static CareModel pet(int affection){CareModel c=new CareModel();c.affection=affection;c.mood=50;return c;}
 private static final long T=100_000L;
 public static void main(String[] args){
  require(CareModel.trustTier(0)==CareModel.LOW&&CareModel.trustTier(29)==CareModel.LOW,"low bounds");
  require(CareModel.trustTier(30)==CareModel.WARM&&CareModel.trustTier(64)==CareModel.WARM,"warm bounds");
  require(CareModel.trustTier(65)==CareModel.TRUSTING&&CareModel.trustTier(84)==CareModel.TRUSTING,"trust bounds");
  require(CareModel.trustTier(85)==CareModel.VERY_HIGH&&CareModel.trustTier(100)==CareModel.VERY_HIGH,"high bounds");

  CareModel zeroTime=pet(85);require(zeroTime.touch(TouchZones.HORN,0)==TouchZones.HORN_HAPPY&&zeroTime.affection==86,"time zero valid");
  require(zeroTime.touch(TouchZones.BELLY,700)==TouchZones.BELLY_HAPPY&&zeroTime.affection==86,"time zero reward rate limited");
  CareModel low=pet(0);
  require(low.touch(TouchZones.HORN,T)==TouchZones.HORN&&low.affection==0&&low.mood==50,"low horn surprise");
  require(low.touch(TouchZones.HORN,T+200)==TouchZones.NONE&&low.mood==50,"rapid taps ignored");
  require(low.touch(TouchZones.HORN,T+1000)==TouchZones.ANNOYED&&low.mood==47,"repeat horn annoyed");
  require(low.touch(TouchZones.HORN,T+1700)==TouchZones.ANNOYED&&low.mood==47,"penalty rate-limited");
  require(low.touch(TouchZones.BELLY,T+4000)==TouchZones.BELLY_SHY&&low.affection==0&&low.mood==47,"low belly neutral");
  require(low.touch(TouchZones.HEAD,T+5000)==TouchZones.HEAD&&low.affection==1&&low.mood==48,"head always gentle");

  CareModel warm=pet(30);
  require(warm.touch(TouchZones.HORN,T)==TouchZones.HORN&&warm.affection==30&&warm.mood==51,"warm horn curiosity");
  require(warm.touch(TouchZones.BELLY,T+5000)==TouchZones.BELLY_SHY,"belly not unlocked warm");
  CareModel trust=pet(65);
  require(trust.touch(TouchZones.HORN,T)==TouchZones.HORN_HAPPY&&trust.affection==67&&trust.mood==53,"trusting horn welcomed");
  require(trust.touch(TouchZones.BELLY,T+700)==TouchZones.BELLY_HAPPY&&trust.affection==67&&trust.mood==53,"same cooldown across zones");
  require(trust.touch(TouchZones.BELLY,T+30000)==TouchZones.BELLY_HAPPY&&trust.affection==68&&trust.mood==55,"belly unlocked with trust");

  CareModel high=pet(85);
  require(high.touch(TouchZones.HORN,T)==TouchZones.HORN_HAPPY&&high.affection==86&&high.mood==53,"highest horn reward");
  require(high.touch(TouchZones.BELLY,T+60000)==TouchZones.BELLY_HAPPY&&high.affection==87&&high.mood==55,"high belly reward less than horn");
  require(high.touch(TouchZones.WING,T+120000)==TouchZones.WING_HAPPY&&high.affection==87&&high.mood==57,"high wing reward");
  require(high.touch(TouchZones.TAIL,T+180000)==TouchZones.TAIL_HAPPY&&high.affection==88&&high.mood==59,"high tail reward");
  require(high.touch(TouchZones.FEET,T+240000)==TouchZones.FEET_HAPPY&&high.affection==88&&high.mood==60,"feet happy");
  require(high.touch(TouchZones.HEAD,T+300000)==TouchZones.HEAD&&high.affection==88&&high.mood==61,"high head remains gentle");
  require(high.touch(TouchZones.HORN_HAPPY,T+330000)==TouchZones.NONE,"reaction codes cannot become hit zones");
  high.affection=99;high.mood=99;require(high.touch(TouchZones.HORN,T+360000)==TouchZones.HORN_HAPPY&&high.affection==100&&high.mood==100,"stat cap");

  require(TouchZones.classify(.25f,.12f)==TouchZones.HORN,"horn remains");
  require(TouchZones.classify(.50f,.32f)==TouchZones.HEAD,"head remains");
  require(TouchZones.classify(.31f,.60f)==TouchZones.WING,"wing overlap wins belly");
  require(TouchZones.classify(.68f,.76f)==TouchZones.TAIL,"tail overlap wins belly");
  require(TouchZones.classify(.50f,.65f)==TouchZones.BELLY,"belly center");
  require(TouchZones.classify(.5f,.91f)==TouchZones.FEET,"feet remains");
  require(TouchZones.classify(.5f,.52f)==TouchZones.BODY,"upper torso remains body");
  require(TouchZones.classify(Float.NaN,.65f)==TouchZones.NONE&&TouchZones.classify(-.1f,.65f)==TouchZones.NONE,"invalid coordinates rejected");

  DragonLines lines=new DragonLines(new Random(42));
  int[] codes={TouchZones.HEAD,TouchZones.HORN,TouchZones.WING,TouchZones.TAIL,TouchZones.FEET,TouchZones.BODY,TouchZones.ANNOYED,TouchZones.HORN_HAPPY,TouchZones.BELLY_HAPPY,TouchZones.BELLY_SHY,TouchZones.WING_HAPPY,TouchZones.TAIL_HAPPY,TouchZones.FEET_HAPPY};
  for(int code:codes){
   for(int affection:new int[]{0,35,70,95}){
    String previous="";
    for(int i=0;i<20;i++){
     String next=lines.touch(code,affection);
     require(!next.isEmpty()&&!next.equals(previous),"varied dialogue");
     require(!next.contains("+1")&&!next.contains("+2")&&!next.contains("+3"),"dialogue does not claim cooldown award");
     previous=next;
    }
   }
  }
  require(lines.touch(TouchZones.NONE,0).isEmpty(),"ignored taps silent");
  System.out.println("TrustTouchTest passed: tiered touch reactions, shared cooldowns, zone geometry, bounds, random local dialogue");
 }
}
