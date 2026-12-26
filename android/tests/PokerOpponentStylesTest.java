package com.peachice.whitedragon;
import java.util.*;
/** Opponent character/behavior QA only: deck/settlement rules and user action bounds unchanged. */
public final class PokerOpponentStylesTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static CareModel wallet(){CareModel c=new CareModel();c.coins=200000;return c;}
 static final class DeckStream extends Random {
  int ints,doubles;DeckStream(long seed){super(seed);}
  @Override public int nextInt(int bound){ints++;return super.nextInt(bound);}
  @Override public double nextDouble(){doubles++;return super.nextDouble();}
 }
 static final class StyleStream extends Random{
  final int style;StyleStream(int s,long seed){super(seed);style=s;}
  @Override public int nextInt(int bound){check(bound==CasinoModel.POKER_STYLES,"style selection stream");return style;}
 }
 static CasinoModel newHand(long deckSeed,int style,long actionSeed,CareModel c){
  CasinoModel m=new CasinoModel(new DeckStream(deckSeed),new StyleStream(style,actionSeed));check(m.startPoker(c,1000),"valid new hand");return m;
 }
 static void isolationAndSave(){
  Set<Integer> selected=new HashSet<>();Random seeds=new Random(44);
  for(int i=0;i<128;i++){
   long seed=seeds.nextLong();CareModel c=wallet();
   DeckStream stream=new DeckStream(seed);CasinoModel m=new CasinoModel(stream,new Random(seeds.nextLong()));
   check(m.startPoker(c,1000),"start");CasinoModel.Poker p=m.poker();selected.add(p.opponentStyle);
   CasinoModel q=newHand(seed,(p.opponentStyle+1)%CasinoModel.POKER_STYLES,seed,wallet());
   check(Arrays.equals(p.deck,q.poker().deck)&&p.player.equals(q.poker().player)&&p.opponent.equals(q.poker().opponent),"deck and hole cards independent of personality");
   String saved=m.save();CasinoModel restored=new CasinoModel(new Random(9),new StyleStream((p.opponentStyle+1)%CasinoModel.POKER_STYLES,3));restored.restore(saved);
   check(restored.mode()==CasinoModel.POKER&&restored.poker().opponentStyle==p.opponentStyle&&Arrays.equals(restored.poker().deck,p.deck),"saved active personality and deck restored unchanged");
   byte[] bytes=Base64.getDecoder().decode(saved);byte[] legacy=Arrays.copyOf(bytes,bytes.length-4);legacy[3]=2;
   CasinoModel old=new CasinoModel(new Random(3),new Random(4));old.restore(Base64.getEncoder().encodeToString(legacy));
   check(old.mode()==CasinoModel.POKER&&old.poker().opponentStyle==CasinoModel.POKER_BALANCED&&Arrays.equals(old.poker().deck,p.deck),"legacy v2 hand migrates balanced without redeal");
   check(m.pokerAction(c,CasinoModel.CALL,0),"legal call");if(m.mode()==CasinoModel.POKER)check(m.poker().opponentStyle==p.opponentStyle,"constant within hand");
   check(stream.ints==51&&stream.doubles==0,"only deck shuffle consumed deck RNG");
  }
  check(selected.size()==CasinoModel.POKER_STYLES,"all personalities randomly selected");
 }
 static void behavior(){
  int[][] counts=new int[CasinoModel.POKER_STYLES][3];int hands=180;
  for(int style=0;style<counts.length;style++)for(int i=0;i<hands;i++){
   CareModel c=wallet();int before=c.coins;DeckStream deck=new DeckStream(0x89abcdfL+i*18391L);
   CasinoModel m=new CasinoModel(deck,new StyleStream(style,81717L+i*32771L));check(m.startPoker(c,1000),"start style hand");
   int turns=0,lastBoard=0;String lastActions="";
   while(m.mode()==CasinoModel.POKER){
    CasinoModel.Poker p=m.poker();check(++turns<40&&p.opponentStyle==style&&p.turn==0,"stable style/legal turn");
    check(p.stack[0]>=0&&p.stack[1]>=0&&p.stack[0]+p.stack[1]+p.pot==2000,"chip conservation");
    if(p.street!=lastBoard)lastBoard=p.street;
    lastActions=p.actions;
    if(turns==2&&p.canRaise(0))check(m.pokerAction(c,CasinoModel.RAISE,p.minTo(0)),"legal bounded raise");
    else check(m.pokerAction(c,CasinoModel.CALL,0),"legal call");
   }
   CasinoModel.Settlement receipt=m.consumeSettlement();check(receipt!=null&&receipt.spent==1000&&receipt.received>=0&&receipt.received<=2000&&c.coins-before==receipt.received-receipt.spent,"exact unchanged settlement ledger");
   String result=m.result();counts[style][0]+=receipt.publicNumbers.length==0?1:0;counts[style][1]+=receipt.publicNumbers.length>0?1:0;
   int pos=0;while((pos=result.indexOf("AI 加注",pos))>=0){counts[style][2]++;pos+=4;}
   check(deck.ints==51&&deck.doubles==0,"action never consumes deck stream");
  }
  Set<String> profiles=new HashSet<>();
  for(int style=0;style<counts.length;style++){System.out.println("Style "+style+" folds/showdowns/raises "+Arrays.toString(counts[style]));profiles.add(Arrays.toString(counts[style]));}
  check(profiles.size()>=3,"styles produce substantially distinct observed behavior");
  check(counts[CasinoModel.POKER_AGGRESSIVE][2]>counts[CasinoModel.POKER_TIGHT][2],"distinct raise propensity");
 }
 public static void main(String[] args){isolationAndSave();behavior();System.out.println("PASS 128 independent seeded decks, four randomly selected persistent personalities, 720 legal hands and exact wallet accounting; legacy saves compatible.");}
}
