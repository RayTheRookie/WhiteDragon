package com.peachice.whitedragon;
import java.util.*;

/** Only synthetic local tournament fixtures; no real stakes. */
public final class PokerNpcPolicyTest {
 static void check(boolean v,String label){if(!v)throw new AssertionError(label);}
 static int c(int rank,int suit){return suit*13+rank-2;}
 static List<Integer> cards(int... a){ArrayList<Integer> out=new ArrayList<>();for(int i:a)out.add(i);return out;}
 static void exactRank(){
  PokerNpcPolicy.Ranker ranker=new PokerNpcPolicy.Ranker();Random r=new Random(7817);int[] d=CasinoModel.seq(0,52,1);
  for(int i=0;i<18000;i++){
   for(int j=0;j<7;j++){int k=j+r.nextInt(52-j),v=d[j];d[j]=d[k];d[k]=v;}
   int n=3+i%3;List<Integer> hole=cards(d[0],d[1]);int[] board=Arrays.copyOfRange(d,2,2+n);
   long actual=ranker.score(d[0],d[1],board,n),expected=CasinoModel.best(hole,cards(board));
   check(actual==expected,"exact 5/6/7 score "+hole+" "+cards(board)+" actual="+actual+" expected="+expected);
  }
 }
 static PokerNpcPolicy.Choice decide(List<Integer> hole,List<Integer> board,int due,int pot,int style,long seed){
  return PokerNpcPolicy.choose(hole,board,due,pot,due,false,due,20,due,due,style,new Random(seed));
 }
 static void cases(){
  List<Integer> blank=Collections.emptyList(),weak=cards(c(2,0),c(7,1)),strong=cards(c(14,0),c(14,1));
  double weakEq=PokerNpcPolicy.equity(weak,blank,.99),strongEq=PokerNpcPolicy.equity(strong,blank,.99);
  check(strongEq>.65&&weakEq<.44,"preflop weighted equity");
  for(int style=0;style<CasinoModel.POKER_STYLES;style++)for(int i=0;i<64;i++){
   check(decide(weak,blank,980,1020,style,i).action==CasinoModel.FOLD,"garbage all-in call style "+style);
   check(decide(strong,blank,980,1020,style,i).action==CasinoModel.CALL,"strong all-in response style "+style);
  }
  List<Integer> river=cards(c(14,0),c(11,1),c(9,2),c(6,3),c(3,0));
  List<Integer> bottom=cards(c(3,1),c(2,2)),top=cards(c(14,1),c(13,2));
  check(PokerNpcPolicy.equity(bottom,river,1)<PokerNpcPolicy.equity(top,river,1),"same category differentiated by rank/kicker/board");
  int cheap=0,high=0;
  for(int i=0;i<64;i++){
   if(decide(bottom,river,5,1000,CasinoModel.POKER_BALANCED,i).action==CasinoModel.CALL)cheap++;
   if(decide(bottom,river,600,700,CasinoModel.POKER_BALANCED,i).action==CasinoModel.CALL)high++;
  }
  check(cheap>high&&high==0,"price aware cheap vs huge: "+cheap+"/"+high);
  List<Integer> royal=cards(c(10,2),c(11,2),c(12,2),c(13,2),c(14,2));
  check(Math.abs(PokerNpcPolicy.equity(weak,royal,1)-.5)<1e-12,"board-only royal exact tie");
  check(PokerNpcPolicy.equity(weak,blank,.6)==PokerNpcPolicy.equity(weak,blank,.6),"deterministic visible-only equity");
  check(Math.abs(PokerNpcPolicy.price(25,75)-.25)<1e-12,"pot odds due/(pot+due)");
  // Compare with old branch's explicit unconditional curiosity-call behavior on a severe postflop shortfall.
  int oldCalls=0,newCalls=0; Random oldSeed=new Random(64);
  List<Integer> flop=cards(c(14,0),c(13,1),c(11,2));
  for(int i=0;i<240;i++){
   int style=i%4;double price=980/2000.0;double oldStrength=(.6)/4.8;
   double threshold=style==0?price*.88+.19:style==2?price*.62+.08:style==3?price*.73+.12:price*.75+.12;
   double foldChance=style==0?.88:style==2?.65:.75;
   if(!(oldStrength<threshold&&oldSeed.nextDouble()<foldChance))oldCalls++;
   if(decide(weak,flop,980,1020,style,i).action==CasinoModel.CALL)newCalls++;
  }
  check(oldCalls>25&&newCalls==0,"severe shortfall fallback removed: old="+oldCalls+" new="+newCalls);
  System.out.println("PASS strong/weak high-price decisions, board-only ties, rank-aware quality, pot odds; old unconditional weak calls "+oldCalls+"/240, new "+newCalls+"/240.");
 }
 static void longHands(){
  int jams=0,weakJams=0,weakCalled=0,shows=0;
  for(int i=0;i<1200;i++){
   CareModel c=new CareModel();c.coins=200000;
   CasinoModel m=new CasinoModel(new Random(31L*i+7),new Random(991L*i+3));
   check(m.startPoker(c,1000),"new hand");boolean jammed=false;int turns=0;
   while(m.mode()==CasinoModel.POKER){
    CasinoModel.Poker p=m.poker();check(++turns<30&&p.turn==0,"legal turn");
    check(p.stack[0]+p.stack[1]+p.pot==2000,"chip balance");
    if(!jammed&&p.street>=1&&p.canRaise(0)){
     int target=p.maxTo(0),amount=target-p.commit[0],due=Math.min(p.stack[1],target-p.commit[1]);
     double price=PokerNpcPolicy.price(due,p.pot+amount),pressure=Math.max(0,Math.min(1,(price-.10)/.39));
     double eq=PokerNpcPolicy.equity(p.opponent,p.board,pressure);boolean weak=eq<price-.06&&price>=.35;
     check(m.pokerAction(c,CasinoModel.RAISE,target),"all-in legal");jammed=true;jams++;
     if(weak){weakJams++;if(m.result().contains("牌型"))weakCalled++;}
    }else check(m.pokerAction(c,CasinoModel.CALL,0),"check/call legal");
   }
   CasinoModel.Settlement result=m.consumeSettlement();check(result!=null&&result.spent==1000&&result.received>=0&&result.received<=2000&&c.coins==199000+result.received,"settlement exact");
   if(result.publicNumbers.length>0)shows++;
  }
  check(jams>500&&weakJams>80&&weakCalled==0&&shows>100,"longitudinal pot odds: "+jams+"/"+weakJams+"/"+weakCalled+"/"+shows);
  System.out.println("PASS 1200 actual completed local Hold'em hands, "+jams+" legal high wagers, "+weakJams+" clearly overpriced NPC hands and "+weakCalled+" unconditional weak calls; "+shows+" showdowns; escrow exact.");
 }
 public static void main(String[] args){exactRank();cases();longHands();}
}
