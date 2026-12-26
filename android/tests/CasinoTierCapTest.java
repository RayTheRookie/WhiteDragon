package com.peachice.whitedragon;

import java.util.*;
/** Tier limits only new fictional local chip wagers. Existing escrow can always finish. */
public final class CasinoTierCapTest {
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 static CareModel wallet(int tier,int amount){CareModel c=new CareModel();c.tier=tier;c.coins=amount;return c;}
 static boolean start(CasinoModel m,CareModel c,int mode,int amount){
  switch(mode){
   case 0:return m.roulette(c,amount,0,0)>=0;
   case 1:return m.dice(c,amount,0,0)!=null;
   case 2:return m.slot(c,amount)!=null;
   case 3:return m.startBlackjack(c,amount);
   default:return m.startPoker(c,amount);
  }
 }
 public static void main(String[] x){
  int[] caps={10000,25000,50000,100000};
  for(int tier=0;tier<4;tier++){
   int cap=caps[tier];CareModel c=wallet(tier,200000);
   check(CasinoModel.initialBetCap(c)==cap,"tier cap");
   check(CasinoModel.clampInitialBet(c,Long.MAX_VALUE,100)==cap,"max button tier");
   check(CasinoModel.clampInitialBet(c,Long.MIN_VALUE,100)==100,"min safe");
   c.coins=3333;
   check(CasinoModel.clampInitialBet(c,Long.MAX_VALUE,100)==3300,"wallet/hundred");
   check(CasinoModel.clampInitialBet(c,Long.MAX_VALUE,2)==3332,"wallet/even");
   c.coins=99;check(CasinoModel.clampInitialBet(c,1000,100)==100&&!new CasinoModel().canBet(c,100),"under minimum displayed but disabled");
   for(int mode=0;mode<5;mode++){
    CareModel valid=wallet(tier,200000);CasinoModel a=new CasinoModel(new Random(73),new Random(94));
    check(start(a,valid,mode,cap),"valid maximum tier="+tier+" game="+mode);
    CareModel blocked=wallet(tier,200000);Random rng=new Random(73),control=new Random(73);
    CasinoModel b=new CasinoModel(rng,new Random(94));
    check(!start(b,blocked,mode,cap+100),"tier blocked "+tier+" game="+mode);
    check(blocked.coins==200000&&b.mode()==CasinoModel.NONE&&b.pendingPayout()==0,"no debit or commit rejected");
    check(rng.nextLong()==control.nextLong(),"rejection consumes no randomness");
    CareModel poor=wallet(tier,cap-1);check(!start(new CasinoModel(),poor,mode,cap)&&poor.coins==cap-1,"wallet blocks");
   }
  }
  // Prior absolute-size blackjack round restored at Free must remain doubleable
  // under the original settlement rules; only a new initial stake is capped.
  CareModel c=wallet(3,300000);
  CasinoModel m=new CasinoModel(new CasinoTest.DeckRandom(CasinoTest.c(5,0),CasinoTest.c(6,1),CasinoTest.c(6,2),CasinoTest.c(10,3),CasinoTest.c(10,0),CasinoTest.c(4,2)));
  check(m.startBlackjack(c,100000),"legacy 100k blackjack");
  check(c.coins==200000&&m.mode()==CasinoModel.BLACKJACK,"initial escrow");
  c.tier=0;CasinoModel restored=new CasinoModel();restored.restore(m.save());
  check(restored.blackjack().current().bet==100000&&restored.canDouble(c),"restored committed bet unchanged");
  check(restored.doubleDown(c)&&restored.mode()==CasinoModel.NONE&&c.coins==500000,"legacy double + exact payout");
  check(!restored.startBlackjack(c,100000),"new > cap rejected");
  CareModel splitCare=wallet(3,300000);
  CasinoModel split=new CasinoModel(new CasinoTest.DeckRandom(CasinoTest.c(8,0),CasinoTest.c(14,1),CasinoTest.c(8,2),CasinoTest.c(6,3),CasinoTest.c(10,0),CasinoTest.c(13,2),CasinoTest.c(10,1)));
  check(split.startBlackjack(splitCare,100000),"legacy split fixture");splitCare.tier=0;
  CasinoModel splitRestored=new CasinoModel();splitRestored.restore(split.save());
  check(splitRestored.canSplit(splitCare)&&splitRestored.split(splitCare),"old hand split allowed after lower tier");
  check(splitRestored.blackjack().hands.get(0).bet==100000&&splitRestored.blackjack().hands.get(1).bet==100000,"exact split escrow");
  CareModel poker=wallet(3,300000);
  CasinoModel table=new CasinoModel(new Random(19),new Random(42));
  check(table.startPoker(poker,100000)&&table.mode()==CasinoModel.POKER,"legacy poker fixture");
  poker.tier=0;CasinoModel copy=new CasinoModel();copy.restore(table.save());
  check(copy.poker().buyin==100000&&copy.poker().pot==table.poker().pot&&Arrays.equals(copy.poker().deck,table.poker().deck),"exact old poker escrow and deck");
  CareModel compare=wallet(0,poker.coins);check(copy.pokerAction(poker,CasinoModel.FOLD,0)&&table.pokerAction(compare,CasinoModel.FOLD,0),"legacy fold settlement");
  check(poker.coins==compare.coins&&copy.result().equals(table.result()),"same old settlement after restore");
  System.out.println("PASS 4 tiers x 5 games, wallet and stake unit, no rejected debit/RNG, legacy blackjack/double/split and poker escrow/settlement.");
 }
}
