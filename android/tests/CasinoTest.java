package com.peachice.whitedragon;

import java.util.*;

public final class CasinoTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    static int c(int rank,int suit){return suit*13+rank-2;}
    static List<Integer> cs(int... cards){ArrayList<Integer> a=new ArrayList<>();for(int x:cards)a.add(x);return a;}
    static final class DeckRandom extends Random{
        final int[] prefix;int[] choices;
        DeckRandom(int... prefix){this.prefix=prefix.clone();}
        private void prepare(int size){
            int[] wanted=new int[size],current=CasinoModel.seq(0,size,1);boolean[] used=new boolean[size];int p=0;
            for(int card:prefix){int i=card;while(i<size&&used[i])i+=52;if(i>=size)throw new IllegalArgumentException();wanted[p++]=i;used[i]=true;}
            for(int i=0;i<size;i++)if(!used[i])wanted[p++]=i;
            choices=new int[size];for(int i=size-1;i>=1;i--){int j=0;while(current[j]!=wanted[i])j++;choices[i]=j;int x=current[i];current[i]=current[j];current[j]=x;}
        }
        @Override public int nextInt(int bound){if(choices==null)prepare(bound);return choices[bound-1];}
        @Override public double nextDouble(){return .99;}
    }
    static CareModel wallet(){CareModel c=new CareModel();c.coins=200000;return c;}
    static void roulette(){
        int bets=0;
        for(int t=0;t<CasinoModel.ROULETTE_TYPES.length;t++)
            for(CasinoModel.Bet b:CasinoModel.rouletteBets(t)){
                bets++;int winners=0;
                for(int n=0;n<37;n++)if(b.wins(n))winners++;
                check(winners*(b.net+1)==36,"European expected return on every ordinary bet "+t+" "+b.name+" count "+winners);
                check(winners==b.numbers.length,"unique selections");
            }
        check(bets==157,"complete European selections "+bets);
        CareModel c=wallet();CasinoModel m=new CasinoModel(new Random(){public int nextInt(int b){return 0;}});
        check(m.roulette(c,1000,0,0)==0&&c.coins==235000,"straight zero");
        check(m.roulette(c,1000,7,0)==0&&c.coins==234000,"zero loses outside");
        check(m.roulette(c,1000,8,1)==0&&c.coins==233000,"zero isn't even");
        check(m.roulette(c,1000,1,999)==-1&&c.coins==233000,"invalid bet cannot debit");
    }
    static void diceAndSlots(){
        int total=0;
        for(int t=0;t<CasinoModel.DICE_TYPES.length;t++)
            for(CasinoModel.DiceBet b:CasinoModel.diceBets(t)){
                for(int x=1;x<=6;x++)for(int y=1;y<=6;y++)for(int z=1;z<=6;z++){
                    int pay=b.grossMultiple(x,y,z);check(pay>=0,"nonnegative");
                    if(t==0||t==1)if(x==y&&y==z)check(pay==0,"triple loses outside");
                    if(t==7){int n=(x==b.v?1:0)+(y==b.v?1:0)+(z==b.v?1:0);check(pay==(n>0?n+1:0),"single dice per occurrence");}
                    check(pay==b.grossMultiple(z,y,x),"dice unordered");
                    total++;
                }
            }
        check(total>10000,"all dice fixtures");
        int pay=0;
        for(int a:CasinoModel.REEL)for(int b:CasinoModel.REEL)for(int c:CasinoModel.REEL)pay+=CasinoModel.slotGross(a,b,c);
        check(pay==3852,"published slot return "+pay);
        CareModel c=wallet();CasinoModel m=new CasinoModel(new Random(){public int nextInt(int b){return 0;}});
        int[] values=m.dice(c,1000,3,0);check(Arrays.equals(values,new int[]{1,1,1})&&c.coins==350000,"triple pays 150:1");
        check(Arrays.equals(m.slot(c,1000),new int[]{0,0,0})&&c.coins==363000,"slot pays posted gross");
        c.coins=CareModel.MAX_TOKEN;c.tier=3;
        m.dice(c,100000,3,0);check(c.coins==CareModel.MAX_TOKEN&&m.pendingPayout()==15000000L,"wallet cap retains payout");
        c.tier=0;CasinoModel copy=new CasinoModel();copy.restore(m.save());check(copy.pendingPayout()==m.pendingPayout(),"claim survives save");
        c.coins-=50000;check(copy.collect(c)==50000&&copy.pendingPayout()==14950000L&&c.coins==CareModel.MAX_TOKEN,"partial claim");
        check(copy.dice(c,100,0,0)==null,"pending payout blocks further bets");
    }
    static void blackjack(){
        check(CasinoModel.bjValue(cs(c(14,0),c(14,1),c(9,2)))==21,"ace flexibility");
        CareModel c=wallet();CasinoModel m=new CasinoModel(new DeckRandom(c(14,0),c(9,1),c(10,2),c(8,3)));
        check(m.startBlackjack(c,1000)&&m.mode()==CasinoModel.NONE&&c.coins==201500,"natural pays 3:2");
        c=wallet();m=new CasinoModel(new DeckRandom(c(14,0),c(14,1),c(10,2),c(13,3)));
        check(m.startBlackjack(c,1000)&&m.mode()==0&&c.coins==200000,"naturals push");
        c=wallet();m=new CasinoModel(new DeckRandom(c(8,0),c(14,1),c(8,2),c(6,3),c(10,0),c(13,2),c(10,1)));
        check(m.startBlackjack(c,1000)&&m.mode()==1&&c.coins==199000,"deal");
        check(m.canSplit(c)&&m.split(c)&&c.coins==198000,"split debits second hand");
        CasinoModel restored=new CasinoModel();restored.restore(m.save());
        check(restored.mode()==1&&restored.blackjack().hands.size()==2&&restored.blackjack().pos==6,"split restore");
        check(restored.stand(c)&&restored.stand(c)&&restored.mode()==0&&c.coins==202000,"both hands beat dealer hard17 after H17 hit");
        c=wallet();m=new CasinoModel(new DeckRandom(c(14,0),c(8,1),c(11,2),c(9,3)));
        check(m.startBlackjack(c,1000)&&m.mode()==0,"natural J+A");
        c=wallet();m=new CasinoModel(new DeckRandom(c(11,0),c(9,1),c(13,2),c(8,3)));
        check(m.startBlackjack(c,1000)&&m.canSplit(c),"ten point cards split");
        c=wallet();m=new CasinoModel(new DeckRandom(c(5,0),c(6,1),c(6,2),c(10,3),c(10,0),c(4,2)));
        check(m.startBlackjack(c,1000)&&m.doubleDown(c)&&m.mode()==0&&c.coins==202000,"double wins at 21");
        c=wallet();m=new CasinoModel(new DeckRandom(c(14,0),c(9,1),c(14,2),c(8,3),c(10,0),c(7,2)));
        check(m.startBlackjack(c,1000)&&m.split(c)&&m.mode()==0&&c.coins==202000,"split A single card, no natural bonus");
    }
    static void pokerRank(){
        long royal=CasinoModel.scoreFive(new int[]{c(10,0),c(11,0),c(12,0),c(13,0),c(14,0)});
        long wheel=CasinoModel.scoreFive(new int[]{c(14,2),c(2,2),c(3,2),c(4,2),c(5,2)});
        long four=CasinoModel.scoreFive(new int[]{c(14,0),c(14,1),c(14,2),c(14,3),c(13,0)});
        check(CasinoModel.category(royal)==8&&royal>wheel&&wheel>four,"straight flush ordering");
        long full=CasinoModel.best(cs(c(14,0),c(13,0)),cs(c(14,1),c(14,2),c(13,1),c(13,2),c(2,3)));
        check(CasinoModel.category(full)==6,"best five from two trips");
        long fullLow=CasinoModel.scoreFive(new int[]{c(13,0),c(13,1),c(13,2),c(14,0),c(14,1)});
        check(full>fullLow,"full house trip rank first");
        long a=CasinoModel.best(cs(c(2,0),c(3,1)),cs(c(10,2),c(11,2),c(12,2),c(13,2),c(14,2)));
        long b=CasinoModel.best(cs(c(4,0),c(5,1)),cs(c(10,2),c(11,2),c(12,2),c(13,2),c(14,2)));
        check(a==b,"board plays");
    }
    static void pokerExactShowdown(){
        CareModel c=wallet();
        CasinoModel m=new CasinoModel(new DeckRandom(c(2,1),c(3,1),c(4,1),c(5,1),c(6,1),c(10,0),c(11,0),c(12,0),c(7,1),c(13,0),c(8,1),c(14,0)));
        check(m.startPoker(c,1000),"start exact showdown");
        int i=0;while(m.mode()==CasinoModel.POKER){check(++i<10,"checkdown");check(m.pokerAction(c,CasinoModel.CALL,0),"checkdown call");}
        check(c.coins==200000&&m.result().contains("平局分池")&&m.result().contains("同花顺"),"board royal flush split pot");
    }
    static void pokerFuzz(){
        Random random=new Random(21);int actions=0,raises=0,showdowns=0;
        for(int i=0;i<1000;i++){
            CareModel c=wallet();CasinoModel m=new CasinoModel(new Random(i*73L+13));int start=c.coins;
            check(m.startPoker(c,1000),"start");
            for(int j=0;m.mode()==CasinoModel.POKER;j++){
                check(j<30,"bounded hand");
                CasinoModel.Poker p=m.poker();check(p.turn==0,"user turn");check(p.stack[0]+p.stack[1]+p.pot==2000,"chip conservation");
                if(j%2==0){CasinoModel next=new CasinoModel(new Random(i+j));next.restore(m.save());check(next.mode()==m.mode()&&Arrays.equals(p.deck,next.poker().deck)&&next.poker().pot==p.pot,"poker escrow & deck exact restore");m=next;p=m.poker();}
                int roll=random.nextInt(10);
                if(p.canRaise(0)&&roll<4){int target=p.minTo(0)+random.nextInt(p.maxTo(0)-p.minTo(0)+1);check(m.pokerAction(c,CasinoModel.RAISE,target),"legal raise");raises++;}
                else if(roll==9)check(m.pokerAction(c,CasinoModel.FOLD,0),"fold");
                else check(m.pokerAction(c,CasinoModel.CALL,0),"call/check");
                actions++;
            }
            check(c.coins>=start-1000&&c.coins<=start+1000&&m.pendingPayout()==0,"poker net bounded by effective buyin");
            if(m.result().contains("牌型"))showdowns++;
            CasinoModel restored=new CasinoModel();restored.restore(m.save());check(restored.mode()==0&&restored.result().equals(m.result()),"finished hand exact result");
        }
        check(raises>100&&showdowns>150&&actions>1200,"substantive poker fuzz: "+raises+" "+showdowns+" "+actions);
        System.out.println("Hold'em: "+actions+" user actions, "+raises+" raises, "+showdowns+" showdowns, 1000 seeded hands with repeated saved-round restore");
    }
    static void settlementRecords(){
        CareModel c=wallet();CasinoModel m=new CasinoModel(new Random(){public int nextInt(int bound){return 0;}});
        check(m.roulette(c,1000,0,0)==0,"settlement wheel");
        CasinoModel.Settlement s=m.consumeSettlement();
        check(s!=null&&"roulette".equals(s.game)&&"win".equals(s.outcome)&&s.spent==1000&&s.received==36000&&Arrays.equals(s.publicNumbers,new int[]{0}),"exact roulette settlement");
        check(m.consumeSettlement()==null,"settlement emitted once");
        m=new CasinoModel(new Random(){public int nextInt(int bound){return 11%bound;}});
        check(m.slot(c,1000)!=null,"jackpot draw");s=m.consumeSettlement();
        check(s!=null&&"jackpot".equals(s.outcome)&&s.received==150000&&Arrays.equals(s.publicNumbers,new int[]{5,5,5}),"jackpot exact");
        m=new CasinoModel(new DeckRandom(c(8,0),c(14,1),c(8,2),c(6,3),c(10,0),c(13,2),c(10,1)));
        c=wallet();check(m.startBlackjack(c,1000)&&m.consumeSettlement()==null,"do not report active deal");
        check(m.split(c)&&m.consumeSettlement()==null,"do not report unfinished split");
        CasinoModel restored=new CasinoModel();restored.restore(m.save());check(restored.consumeSettlement()==null,"no replay upon restore");
        check(restored.stand(c)&&restored.consumeSettlement()==null&&restored.stand(c),"settle second split");
        s=restored.consumeSettlement();check(s!=null&&"blackjack".equals(s.game)&&s.spent==2000&&s.received==4000&&Arrays.equals(s.publicNumbers,new int[]{17,18,18}),"split receipt");
        c=wallet();m=new CasinoModel(new DeckRandom(c(2,1),c(3,1),c(4,1),c(5,1),c(6,1),c(10,0),c(11,0),c(12,0),c(7,1),c(13,0),c(8,1),c(14,0)));
        check(m.startPoker(c,1000)&&m.consumeSettlement()==null,"do not report active poker");
        check(m.pokerAction(c,CasinoModel.FOLD,0),"fold test");s=m.consumeSettlement();
        check(s!=null&&"holdem".equals(s.game)&&"fold".equals(s.outcome)&&s.spent==1000&&s.received==990&&s.publicNumbers.length==0,"fold does not disclose private cards");
        System.out.println("PASS public settlement records: exact chips, completed rounds only, masked fold, no replay.");
    }
    public static void main(String[] args){roulette();diceAndSlots();blackjack();pokerRank();pokerExactShowdown();pokerFuzz();settlementRecords();System.out.println("PASS Casino: all European wager outcomes, all dice combinations, slot return, blackjack rules and persistence, Hold'em rank and escrow.");}
}
