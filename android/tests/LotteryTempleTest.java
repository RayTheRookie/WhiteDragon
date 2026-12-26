package com.peachice.whitedragon;
import java.util.*;
public final class LotteryTempleTest{
    static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);}
    private static final class Fixed extends Random{final int n;Fixed(int n){this.n=n;}@Override public int nextInt(int bound){return Math.floorMod(n,bound);}}
    public static void main(String[] args){
        int[] counts=new int[8];for(int i=0;i<10000;i++)counts[LotteryModel.scratchIndex(i)]++;
        check(Arrays.equals(counts,new int[]{3000,2200,2500,1600,300,200,100,100}),"published scratch odds");
        // Exhaust the real payout path once per deterministic RNG bucket. Even ignoring all item value,
        // the coin-only expectation is positive; substitute paths independently stay positive.
        long coinGross=0,substituteGross=0;WorkshopEconomy evWorkshop=new WorkshopEconomy();
        for(int i=0;i<10000;i++){
            CareModel open=new CareModel();open.coins=100000;open.tier=3;
            LotteryModel.Outcome result=LotteryModel.scratch(open,evWorkshop,new Fixed(i));
            check(result.accepted&&result.paid==LotteryModel.SCRATCH_PRICE&&open.coins==100000-result.paid+result.received,"scratch actual payout accounting");
            coinGross+=result.received;
            CareModel blocked=new CareModel();blocked.coins=100000;blocked.tier=3;
            LotteryModel.Outcome sub=LotteryModel.scratch(blocked,evWorkshop,new Fixed(i),(kind,id)->false);
            check(sub.accepted&&blocked.coins==100000-sub.paid+sub.received,"scratch substitute accounting");substituteGross+=sub.received;
        }
        check(coinGross==10870000L&&substituteGross==11370000L,"exact scratch EV 1087 without item value, 1137 if substituted");
        System.out.println("PASS scratch expected token return: +87/1000 without valuing items, +137/1000 if substituted (pre-wallet-cap).");
        Random random=new Random(127);int[] reds=new int[34],blues=new int[17];
        for(int i=0;i<100000;i++){
            LotteryModel.BallDraw draw=LotteryModel.randomBall(random);
            check(LotteryModel.valid(draw.red,draw.blue),"valid uniform draw");
            for(int r:draw.red)reds[r]++;blues[draw.blue]++;
        }
        for(int i=1;i<=33;i++)check(Math.abs(reds[i]-600000.0/33)<800,"uniform reds "+i);
        for(int i=1;i<=16;i++)check(Math.abs(blues[i]-6250)<400,"uniform blues "+i);
        check(LotteryModel.tier(6,true)==1&&LotteryModel.tier(6,false)==2&&LotteryModel.tier(5,true)==3&&LotteryModel.tier(5,false)==4&&LotteryModel.tier(4,true)==4&&LotteryModel.tier(4,false)==5&&LotteryModel.tier(3,true)==5&&LotteryModel.tier(0,true)==6&&LotteryModel.tier(0,false)==0,"all six lottery tiers");
        CareModel c=new CareModel();WorkshopEconomy workshop=new WorkshopEconomy();
        long now=1_800_000_000_000L, due=LotteryModel.nextDraw(now);long seed=727;
        check((due+LotteryModel.BEIJING_OFFSET)%LotteryModel.DRAW_INTERVAL==0&&due>now&&due-now<=LotteryModel.DRAW_INTERVAL,"fixed three hour schedule");
        check(LotteryModel.nextDraw(due)==due+LotteryModel.DRAW_INTERVAL,"exact boundary assigned to next draw");
        LotteryModel lottery=new LotteryModel(seed),peek=new LotteryModel(seed);
        LotteryModel.BallDraw winning=peek.draw(due,due);
        check(lottery.draw(due,now)==null,"no future draw exposure");
        c.coins=0;check(!lottery.buy(c,winning.red,winning.blue,now).accepted&&c.coins==0,"insufficient no charge");
        c.coins=1000;check(!lottery.buy(c,new int[]{1,1,3,4,5,6},1,now).accepted&&c.coins==1000,"invalid ticket no charge");
        check(lottery.buy(c,winning.red,winning.blue,5,now).accepted,"exact funds atomic quantity");
        check(lottery.ticketCount()==5&&c.coins==0,"batch only purchase charge");
        long first=lottery.tickets().get(0).id,second=lottery.tickets().get(1).id;
        check(first!=second&&lottery.tickets().get(0).drawAt==due&&lottery.tickets().get(1).drawAt==due,"same draw unique paper tickets");
        check(!lottery.claim(c,workshop,first,due-1).accepted&&c.coins==0&&lottery.ticketCount()==5,"not due, no payout");
        String saved=lottery.save();LotteryModel restored=new LotteryModel(999);
        check(restored.restore(saved)&&restored.save().equals(saved)&&restored.tickets().get(0).selection.format().equals(winning.format()),"persistent selected paper ticket");
        check(!restored.restore("1|bad")&&restored.save().equals(saved),"invalid restore non-destructive");
        LotteryModel.Outcome win=restored.claim(c,workshop,first,due);
        check(win.accepted&&win.received==500000&&c.coins==500000&&restored.ticketCount()==4,"jackpot claim");
        check(!restored.claim(c,workshop,first,due).accepted&&c.coins==500000,"repeat claim denied");
        check(restored.draw(due,now).format().equals(winning.format()),"clock rollback can't reroll shared draw");
        c.coins=CareModel.MAX_TOKEN;
        check(!restored.claim(c,workshop,second,due).accepted&&restored.ticketCount()==4&&c.coins==CareModel.MAX_TOKEN,"wallet cap preserves full claim");
        c.coins=0;
        check(restored.claim(c,workshop,second,due).received==500000&&c.coins==500000,"same period same selection prize");
        LotteryModel postReload=new LotteryModel(123);check(postReload.restore(restored.save())&&!postReload.claim(c,workshop,second,due).accepted,"claim persists across reload");
        int[] consolationCounts=new int[5];for(int roll=0;roll<10000;roll++)consolationCounts[LotteryModel.consolationIndex(roll)]++;
        check(Arrays.equals(consolationCounts,new int[]{6000,2000,1200,400,400}),"exact conditional consolation odds");
        String[] codes=new String[5000];int noPrize=0,consolations=0,itemPrizes=0;
        for(int i=0;i<codes.length;i++){
            LotteryModel x=new LotteryModel(i);CareModel y=new CareModel();y.coins=500;WorkshopEconomy w=new WorkshopEconomy();
            LotteryModel.Issue one=x.buy(y,new int[]{1,2,3,4,5,6},1,2,now);check(one.accepted&&y.coins==100,"two paper tickets only");
            long id1=one.ticket.id,id2=id1+1;LotteryModel.Outcome a1=x.claim(y,w,id1,due),a2=x.claim(y,w,id2,due);
            check(a1.code.equals(a2.code)&&a1.received==a2.received&&a1.draw.format().equals(a2.draw.format()),"equal selection equal draw/outcome "+i);
            codes[i]=a1.code;if("lost".equals(a1.code))noPrize++;if("tokens".equals(a1.code)){check(a1.received>=100&&a1.received<=200,"bounded consolation");consolations++;}
            if("item".equals(a1.code)){check(y.foodBag[0]>=2,"cookie consolation delivered");itemPrizes++;}
        }
        check(noPrize>100&&noPrize<300&&consolations>3900&&itemPrizes>120,"predominant consolation and small no-win: "+noPrize+"/"+consolations+"/"+itemPrizes);
        LotteryModel capped=new LotteryModel(3);c.coins=100000;
        for(int i=0;i<16;i++)check(capped.buy(c,winning.red,winning.blue,5,now).accepted,"fill paper bag");
        int walletBefore=c.coins;check(!capped.buy(c,winning.red,winning.blue,1,now).accepted&&c.coins==walletBefore&&capped.ticketCount()==80,"ticket bag cap no charge");
        LotteryModel poor=new LotteryModel(9);c.coins=399;check(!poor.buy(c,winning.red,winning.blue,2,now).accepted&&c.coins==399&&poor.ticketCount()==0,"batch affordability atomic");
        c.coins=15000;LotteryModel.Outcome cookie=LotteryModel.scratch(c,workshop,new Fixed(9400));check(cookie.prizeKind==WorkshopEconomy.FOOD&&cookie.prizeId==0&&c.foodBag[0]==1&&c.coins==14000,"item payout");
        c.foodBag[0]=CareModel.MAX_STACK;LotteryModel.Outcome substitute=LotteryModel.scratch(c,workshop,new Fixed(9400));check(substitute.received==600&&c.foodBag[0]==CareModel.MAX_STACK&&c.coins==13600,"full bag fallback");
        LotteryModel.Outcome locked=LotteryModel.scratch(c,workshop,new Fixed(9850));check(locked.received==2000&&c.storeBag[3]==0&&c.coins==14600,"tier fallback");
        c.tier=1;LotteryModel.Outcome clip=LotteryModel.scratch(c,workshop,new Fixed(9850));check(clip.prizeKind==WorkshopEconomy.GOODS&&clip.prizeId==3&&c.storeBag[3]==1&&c.coins==13600,"unlocked item");
        LotteryModel.Outcome denied=LotteryModel.scratch(c,workshop,new Fixed(9850),(kind,id)->false);check(denied.received==2000&&c.storeBag[3]==1,"reserved capacity fallback");
        c.coins=0;check(!LotteryModel.scratch(c,workshop,new Fixed(9999)).accepted,"cannot purchase with no funds");
        TempleModel.Moment jan7=new TempleModel.Moment(2000,1,7,0,0);
        TempleModel.Pillars p=TempleModel.pillars(jan7);check(TempleModel.pillar(p.day).equals("甲子")&&TempleModel.pillar(p.hour).equals("甲子"),"known 甲子 day/hour anchor");
        check(TempleModel.pillar(p.year).equals("己卯"),"year before spring");
        TempleModel.Pillars spring=TempleModel.pillars(new TempleModel.Moment(2000,2,10,12,0));check(TempleModel.pillar(spring.year).equals("庚辰")&&spring.monthStem==4&&spring.monthBranch==2,"solar spring and 寅 month");
        check(TempleModel.sunSign(new TempleModel.Moment(2000,1,15,12,0))==9,"Capricorn");
        check(TempleModel.sunSign(new TempleModel.Moment(2000,4,10,12,0))==0,"Aries");
        check(new TempleModel.Moment(2000,2,31,0,0).day==29&&new TempleModel.Moment(1900,2,31,0,0).day==28,"Gregorian leap boundaries");
        Set<Integer> cardIds=new HashSet<>();for(int i=0;i<10000;i++){
            TempleModel.Card[] cards=TempleModel.tarot(random);
            check(cards.length==3&&cards[0].id!=cards[1].id&&cards[1].id!=cards[2].id&&cards[0].id!=cards[2].id,"unique tarot cards");
            for(TempleModel.Card card:cards){cardIds.add(card.id);check(!card.name().isEmpty()&&!card.meaning().isEmpty(),"named card");}
            TempleModel.Moment m=new TempleModel.Moment(1900+random.nextInt(200),1+random.nextInt(12),1+random.nextInt(31),random.nextInt(24),random.nextInt(60));
            TempleModel.Qimen q=TempleModel.qimen(m);check(q.ju>=1&&q.ju<=9&&q.term>=0&&q.term<24&&q.yuan>=0&&q.yuan<3&&q.chiefPalace>=1&&q.chiefPalace<=9&&q.doorPalace!=5,"legal qimen simple board");
            check(new HashSet<String>(Arrays.asList(q.earth).subList(1,10)).size()==9,"earth plate unique");
            TempleModel.Pillars z=TempleModel.pillars(m);check(z.day>=0&&z.day<60&&z.hour>=0&&z.hour<60&&z.year>=0&&z.year<60,"four pillars range");
        }
        check(cardIds.size()==78,"full 78 card deck");
        System.out.println("PASS lottery: 100,000 uniform draws, six payout tiers, exact 10,000 scratch odds, atomic coins/items/caps. Temple: 10,000 moments and Tarot draws, 78 cards, Gregorian and solar-term anchor, valid nine-palace earth plates.");
    }
}
