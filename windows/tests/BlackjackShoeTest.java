package com.peachice.whitedragon;
import java.util.*;
import static com.peachice.whitedragon.CasinoTest.*;

/** Fictional local-game QA. Tests published 6D/H17 rules and legacy 1D/S17 migration. */
public final class BlackjackShoeTest {
 static void shoe(){
  int[] d=CasinoModel.shuffledBlackjack(new Random(415));check(d.length==312,"six decks");
  int[] cnt=new int[52];for(int a:d)cnt[a]++;for(int count:cnt)check(count==6,"six equal copies");
  check(CasinoModel.bjSoft(cs(c(14,0),c(6,1))),"soft17");
  check(!CasinoModel.bjSoft(cs(c(14,0),c(6,1),c(10,2))),"converted hard17");
  CareModel c=wallet();
  CasinoModel m=new CasinoModel(new DeckRandom(c(10,0),c(14,1),c(8,2),c(6,3),c(4,1)));
  check(m.startBlackjack(c,1000)&&m.blackjack().deck.length==312,"current new six deck shoe");
  check(m.stand(c)&&c.coins==199000&&m.result().contains("21"),"dealer draws on soft17 to 21");
  c=wallet();m=new CasinoModel(new DeckRandom(c(8,0),c(10,1),c(8,0),c(6,3),c(10,0),c(10,0),c(10,1)));
  check(m.startBlackjack(c,1000)&&m.canSplit(c)&&m.split(c),"six-deck repeated same suit/card allowed, split remains legal");
  String save=m.save();CasinoModel restored=new CasinoModel();restored.restore(save);
  check(restored.mode()==CasinoModel.BLACKJACK&&restored.blackjack().deck.length==312&&Arrays.equals(restored.blackjack().deck,m.blackjack().deck),"exact duplicate physical-card shoe persisted");
  check(restored.stand(c)&&restored.stand(c)&&c.coins==202000,"restored repeated-card hands settle");
 }
 static void legacy(){
  CareModel c=wallet();int[] scripted={c(10,0),c(14,1),c(8,2),c(6,3),c(4,1)};
  CasinoModel m=new CasinoModel(new DeckRandom(scripted));
  check(m.startBlackjack(c,1000),"old round fixture");
  // Construct the exact pre-upgrade 52-card persisted representation; first four deal cards are identical.
  m.blackjack().deck=CasinoModel.shuffled(new DeckRandom(scripted));
  CasinoModel old=new CasinoModel();old.restore(m.save());
  check(old.mode()==CasinoModel.BLACKJACK&&old.blackjack().deck.length==52,"legacy full-round saved deck restored");
  check(old.stand(c)&&c.coins==201000,"original S17 saved round honored without an extra card");
  check(old.startBlackjack(c,1000),"future round still allowed");
  if(old.mode()==CasinoModel.BLACKJACK)check(old.blackjack().deck.length==312,"next round transitions to current rule");
 }
 // Fixed conservative table behavior solely for return QA of the local minigame.
 // No external betting system, prediction service or real stakes.
 static int choose(CasinoModel m,CareModel c){
  CasinoModel.Blackjack b=m.blackjack();CasinoModel.Hand h=b.current();
  int up=CasinoModel.blackjackRank(b.dealer.get(0)),v=h.value();
  if(m.canSplit(c)){
    int rank=CasinoModel.blackjackRank(h.cards.get(0));
    if(rank==11||rank==8||rank==9&&(up<=6||up==8||up==9)||rank==7&&up<=7||rank==6&&up<=6||rank==4&&(up==5||up==6)||((rank==2||rank==3)&&up<=7))return 3;
  }
  boolean soft=CasinoModel.bjSoft(h.cards);
  if(soft){
    if(v>=19)return v==19&&up==6&&m.canDouble(c)?2:1;
    if(v==18){if(up>=2&&up<=6&&m.canDouble(c))return 2;return up<=8?1:0;}
    if(m.canDouble(c)&&(v==17&&up>=3&&up<=6||(v==15||v==16)&&up>=4&&up<=6||(v==13||v==14)&&up>=5&&up<=6))return 2;
    return 0;
  }
  if(m.canDouble(c)&&(v==11||v==10&&up<=9||v==9&&up>=3&&up<=6))return 2;
  if(v>=17||v>=13&&up<=6||v==12&&up>=4&&up<=6)return 1;
  return 0;
 }
 static void simulation(){
  final int n=250000;long spent=0,net=0;Random deck=new Random(0x4417ca51L);
  CasinoModel m=new CasinoModel(deck,new Random(3));
  CareModel c=wallet();
  for(int i=0;i<n;i++){
    c.coins=200000;check(m.startBlackjack(c,1000),"simulate start");
    int safety=0;
    while(m.mode()==CasinoModel.BLACKJACK){check(++safety<40,"finite BJ hand");int x=choose(m,c);
     if(x==3)check(m.split(c),"split legal");
     else if(x==2)check(m.doubleDown(c),"double legal");
     else if(x==1)check(m.stand(c),"stand legal");
     else check(m.hit(c),"hit legal");
    }
    CasinoModel.Settlement s=m.consumeSettlement();check(s!=null&&c.coins==200000+s.received-s.spent,"settlement accounting");
    spent+=s.spent;net+=s.received-s.spent;
  }
  // Sampling is an estimate; it should not falsely assert an exact published edge.
  double pct=100.0*net/(1000L*n);
  check(pct<0&&pct>-3.0,"current rule return sanity "+pct);
  System.out.printf(Locale.ROOT,"PASS %,d independent synthetic six-deck H17 rounds; estimated NPC/table edge %.3f%% of original stake, total actual game stake %,d. Sample estimate, not exact probability.%n",n,-pct,spent);
 }
 public static void main(String[] args){shoe();legacy();simulation();}
}
