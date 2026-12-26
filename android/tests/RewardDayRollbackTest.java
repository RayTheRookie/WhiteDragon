package com.peachice.whitedragon;
public final class RewardDayRollbackTest {
 public static void main(String[] args){
  CareModel c=new CareModel();
  for(int i=0;i<60;i++)c.award(60000,2026360);
  int before=c.coins;
  c.award(60000,2026359);c.award(60000,2026360);
  if(c.coins!=before||c.day!=2026360||c.earnedToday!=60000)throw new AssertionError("backdating must not reset usage reward");
  c.award(60000,2026361);
  if(c.coins!=before+1000||c.earnedToday!=1000)throw new AssertionError("new day resets usage reward");
  c.gameDay(2026360);c.gameTokensToday=c.dailyGameCap();
  c.gameDay(2026359);c.gameDay(2026360);
  if(c.gameTokensToday!=c.dailyGameCap()||c.gameTokenDay!=2026360)throw new AssertionError("backdating must not reset minigame reward");
  c.gameDay(2026361);if(c.gameTokensToday!=0)throw new AssertionError("new day resets minigame reward");
  c.gameDay(2027001);if(c.gameTokenDay!=2027001)throw new AssertionError("year boundary");
  System.out.println("RewardDayRollbackTest PASS");
 }
}
