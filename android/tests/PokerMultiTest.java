package com.peachice.whitedragon;

import java.util.*;

public final class PokerMultiTest {
    static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
    static int sum(int[] a){int n=0;for(int v:a)n+=v;return n;}
    public static void main(String[] args){
        long elapsed=System.nanoTime();int actions=0,showdowns=0,raises=0,folds=0,restores=0;
        Random decisions=new Random(6372981);
        for(int n=2;n<=9;n++){
            for(int sample=0;sample<90;sample++){
                CareModel c=new CareModel();c.tier=3;c.coins=250000;int wallet=c.coins,buyin=1000;
                CasinoModel game=new CasinoModel(new Random(sample+1001L*n),new Random(sample+297137L*n));
                check(game.startPoker(c,buyin,n),"new table");
                int initial=game.mode()==CasinoModel.POKER?sum(game.poker().initialStack):0;
                int turns=0;
                while(game.mode()==CasinoModel.POKER){
                    CasinoModel.Poker t=game.poker();check(++turns<200,"bounded actions");
                    check(t.seats==n&&t.turn==0&&!t.folded[0]&&t.stack[0]>0,"valid active player turn");
                    check(sum(t.stack)+t.pot==initial&&sum(t.totalCommit)==t.pot,"active conservation");
                    check(c.coins==wallet-buyin,"wallet escrow exact");
                    check(t.smallBlindSeat()!=(t.bigBlindSeat())&&t.holeCards(0).size()==2,"positions and actual hole");
                    for(int j=1;j<n;j++)check(t.holeCards(j).isEmpty(),"concealed cards");
                    String save=game.save();
                    check(!game.pokerAction(c,t,t.actionRevision-1,CasinoModel.CALL,0)&&game.save().equals(save),"stale turn atomic");
                    check(!game.pokerAction(c,CasinoModel.RAISE,t.current)&&game.save().equals(save),"invalid raise is atomic");
                    check(!game.pokerAction(c,999,0)&&game.save().equals(save),"invalid action atomic");
                    if(turns%2==1){
                        CasinoModel copy=new CasinoModel(new Random(2),new Random(sample+turns));
                        copy.restore(save);
                        check(copy.mode()==CasinoModel.POKER&&copy.save().equals(save),"exact active saved table "+n+"/"+sample+"/"+turns);
                        game=copy;t=game.poker();restores++;
                    }
                    int roll=decisions.nextInt(12);
                    if(roll==0){check(game.pokerAction(c,CasinoModel.FOLD,0),"fold");folds++;}
                    else if(roll<5&&t.canRaise(0)){
                        int min=t.minTo(0),max=t.maxTo(0);
                        int amt=roll==1?max:roll==2?min:min+decisions.nextInt(max-min+1);
                        check(game.pokerAction(c,CasinoModel.RAISE,amt),"raise");raises++;
                    }else check(game.pokerAction(c,CasinoModel.CALL,0),"call");
                    actions++;
                }
                CasinoModel.PokerResult r=game.lastPokerResult();check(r!=null&&r.seats==n,"result");
                check(sum(r.contributions)==r.pot&&sum(r.awards)==r.pot,"pot totals");
                int total=sum(r.stack)+sum(r.awards)+sum(r.refunds);if(initial>0)check(total==initial,"terminal conservation");
                check(r.playerGross==r.stack[0]+r.awards[0]+r.refunds[0]&&c.coins==wallet-buyin+r.playerGross,"wallet payout");
                int side=0;for(CasinoModel.PokerPot layer:r.pots){side+=layer.amount;check(layer.winners.length>0,"winners");}
                check(side==r.pot,"layers exact");
                for(int p=1;p<n;p++)if(r.folded[p])check(r.holeCards(p).isEmpty(),"folded NPC not exposed");
                if(r.board.size()==5)showdowns++;
                CasinoModel.Settlement settlement=game.consumeSettlement();check(settlement!=null&&settlement.spent==buyin&&settlement.received==r.playerGross&&game.consumeSettlement()==null,"one settlement");
                CasinoModel reopened=new CasinoModel();reopened.restore(game.save());
                check(reopened.mode()==CasinoModel.NONE&&reopened.result().equals(game.result())&&reopened.pendingPayout()==0,"terminal persisted");
            }
        }
        check(actions>1000&&showdowns>100&&raises>100&&folds>50&&restores>400,"substantive seeded actions");
        // Repeated hands and re-opening a closed v4 state retain clockwise button progression.
        for(int n=2;n<=9;n++){
            CareModel c=new CareModel();c.tier=3;c.coins=200000;
            CasinoModel m=new CasinoModel(new Random(23),new Random(17));
            for(int num=0;num<n*2+1;num++){
                check(m.startPoker(c,1000,n),"rotating start");
                int dealer=m.mode()==CasinoModel.POKER?m.poker().button:m.lastPokerResult().button;
                check(dealer==num%n,"clockwise dealer persistent");
                while(m.mode()==CasinoModel.POKER)check(m.pokerAction(c,CasinoModel.FOLD,0),"rotating fold settles");
                check(m.consumeSettlement()!=null,"fold settlement");
                CasinoModel copy=new CasinoModel(new Random(25+num),new Random(17+num));copy.restore(m.save());m=copy;
            }
        }
        // A royal flush is a board tie regardless of all hidden opponent hands.
        List<Integer> royal=Arrays.asList(8,9,10,11,12),hole=Arrays.asList(13,28);
        check(Math.abs(PokerNpcPolicy.multiEquity(hole,royal,8,1)-1/9.0)<1e-12,"multiway exact tied royal equity");
        System.out.println("PASS multiway 720 seeded hands, "+actions+" actions, "+raises+" raises, "+folds+" folds, "+showdowns+" showdowns, "+restores+" exact restores in "+((System.nanoTime()-elapsed)/1000000)+"ms");
    }
}
