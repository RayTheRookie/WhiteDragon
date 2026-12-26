package com.peachice.whitedragon;
import java.util.*;
public final class LotteryInteractionTest {
    static void ok(boolean b,String s){if(!b)throw new AssertionError(s);}
    static boolean inside(LotteryStageGeometry.Box b,LotteryStageGeometry g){return b.x>=0&&b.y>=0&&b.right()<=g.lw+.001f&&b.bottom()<=g.lh+.001f;}
    static boolean overlap(LotteryStageGeometry.Box a,LotteryStageGeometry.Box b){return a.x<b.right()&&a.right()>b.x&&a.y<b.bottom()&&a.bottom()>b.y;}
    public static void main(String[] args){
        LotteryInput input=new LotteryInput();for(int x:new int[]{1,2,3,4,5,16})ok(input.key(x),"red");
        ok(!input.key(9)&&input.key(8)&&input.complete(),"blue range");input.erase();ok(!input.complete()&&input.blueMode(),"undo blue");input.erase();ok(!input.blueMode()&&input.count()==5&&!input.key(1),"duplicate red");input.clear();ok(input.count()==0,"clear");
        long now=1800000000000L,due=LotteryModel.nextDraw(now);LotteryModel model=new LotteryModel(42),probe=new LotteryModel(42);CareModel c=new CareModel();WorkshopEconomy w=new WorkshopEconomy();c.coins=2000;
        LotteryModel.BallDraw win=probe.townDraw(due,due),old=probe.draw(due,due);ok(LotteryModel.validTown(win.red,win.blue),"new draw");
        ok(model.townDraw(due,now)==null&&!model.buyTown(c,new int[]{1,2,3,4,5,17},1,now).accepted&&c.coins==2000,"no future exposure/invalid no charge");
        LotteryModel.Issue nt=model.buyTown(c,win.red,win.blue,now);ok(nt.accepted&&c.coins==1800&&nt.ticket.rule==LotteryModel.TOWN,"one ticket");
        LotteryModel.Issue ot=model.buy(c,old.red,old.blue,now);ok(ot.accepted&&ot.ticket.rule==LotteryModel.LEGACY,"legacy");
        LotteryModel reload=new LotteryModel(55);ok(reload.restore(model.save())&&reload.tickets().size()==2,"mixed save");
        ok(!reload.claim(c,w,nt.ticket.id,due-1).accepted,"new early");
        ok(reload.claim(c,w,nt.ticket.id,due).received==50000&&!reload.claim(c,w,nt.ticket.id,due).accepted,"new payout once");
        ok(reload.claim(c,w,ot.ticket.id,due).received==500000,"legacy payout unchanged");
        String v1="1|42|2|"+now+"|1,"+due+","+old.blue;for(int n:old.red)v1+=","+n;
        LotteryModel legacy=new LotteryModel();ok(legacy.restore(v1)&&legacy.ticket(1).rule==LotteryModel.LEGACY,"v1 migration");
        ok(legacy.claim(c,w,1,due).received==500000,"v1 paid claim");
        List<Long> hist=reload.history(due,12);ok(hist.size()==12&&hist.get(0)==due&&hist.get(1)==due-LotteryModel.DRAW_INTERVAL,"completed history only");
        int[] countTier=new int[7];for(int a=1;a<=11;a++)for(int b=a+1;b<=12;b++)for(int d=b+1;d<=13;d++)for(int e=d+1;e<=14;e++)for(int f=e+1;f<=15;f++)for(int h=f+1;h<=16;h++){int m=0;for(int k:new int[]{a,b,d,e,f,h})if(k<=6)m++;for(int blue=1;blue<=8;blue++)countTier[LotteryModel.tier(m,blue==1)]++;}ok(Arrays.equals(countTier,new int[]{50904,1,7,60,1095,7125,4872}),"exact published 64,064 outcomes");
        int[] rc=new int[17],bc=new int[9];Random r=new Random(534);
        for(int i=0;i<100000;i++){LotteryModel.BallDraw a=LotteryModel.randomTownBall(r);ok(LotteryModel.validTown(a.red,a.blue),"new uniform ranges");for(int n:a.red)rc[n]++;bc[a.blue]++;}
        for(int i=1;i<17;i++)ok(Math.abs(rc[i]-37500)<900,"red distribution");for(int i=1;i<9;i++)ok(Math.abs(bc[i]-12500)<600,"blue distribution");
        ScratchGrid scratch=new ScratchGrid();scratch.begin(0,.45f);scratch.move(1,.45f);scratch.end();ok(scratch.count>40&&scratch.count<100,"continuous fast sweep");
        for(int i=0;i<12;i++){scratch.begin(0,i/11f);scratch.move(1,i/11f);scratch.end();}ok(scratch.revealed(),"70% reveals");scratch.reset();ok(scratch.count==0,"reset");
        int cases=0;
        for(boolean wide:new boolean[]{false,true})for(boolean sc:new boolean[]{false,true})for(int width=240;width<=1280;width+=39)for(int height=300;height<=1800;height+=57){
            LotteryStageGeometry g=new LotteryStageGeometry(width,height,wide,sc);
            ok(inside(g.info,g)&&inside(g.buy,g)&&inside(g.wallet,g)&&!overlap(g.wallet,g.buy),"stage controls");
            if(sc)ok(inside(g.foil,g)&&!overlap(g.foil,g.buy),"scratch controls");
            else{ok(inside(g.history,g)&&inside(g.display,g)&&!overlap(g.history,g.info)&&!overlap(g.history,g.clerkHit)&&!overlap(g.wallet,g.history)&&!overlap(g.wallet,g.info)&&inside(g.clerkHit,g),"board/clerk/utility separation");for(int i=0;i<16;i++){ok(inside(g.numbers[i],g)&&!overlap(g.numbers[i],g.buy)&&!overlap(g.numbers[i],g.display),"key geometry");for(int j=i+1;j<16;j++)ok(!overlap(g.numbers[i],g.numbers[j]),"key collision");}}
            cases++;
        }
        System.out.println("PASS LotteryInteraction: 100,000 uniform 16/8 draws, mixed legacy/new save/payout/history, 16-key input, continuous scratch coverage, "+cases+" layouts");
    }
}
