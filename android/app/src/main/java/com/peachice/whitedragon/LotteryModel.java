package com.peachice.whitedragon;

import java.util.Arrays;
import java.util.Random;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Offline game points only. Fixed, published draws; never depend on wallet, tier or past wins. */
final class LotteryModel {
    static final int DOUBLE_PRICE=200, SCRATCH_PRICE=1000;
    static final int MAX_RED=33, MAX_BLUE=16, RED_COUNT=6;
    static final int TOWN_RED=16,TOWN_BLUE=8,LEGACY=1,TOWN=2;
    static final long DRAW_INTERVAL=3*60*60*1000L, BEIJING_OFFSET=8*60*60*1000L;
    static final int MAX_TICKETS=80;
    static final String DOUBLE_RULES="每注 200 Tokens；彩票放入背包。北京时间每日 00、03、06、09、12、15、18、21 点统一开奖，届时自行查看并领取。33 个红球任选 6 个，16 个蓝球任选 1 个；号码均匀随机，不重复红球。同一期的开奖号码一致。\n"+
            "一等奖 红6+蓝（约1/17,721,088）：500,000；二等奖 红6：80,000；三等奖 红5+蓝：12,000；四等奖 红5或红4+蓝：2,000；五等奖 红4或红3+蓝：600；六等奖 其余蓝中：200 Tokens。\n"+
            "未中号码奖时，安慰奖条件概率：150 Tokens 60%、100 Tokens 20%、200 Tokens 12%、饼干×1 4%、未中奖 4%。饼干没有领取空间时，替换为150 Tokens。同一期同一号码的结果一致。钱包额度不足时保留原票，腾出空间后再领取。仅限不可充值、兑换、提现的虚拟游戏积分。";
    static final String SCRATCH_RULES="每张 1,000 Tokens。固定奖表：未中30%，600 Tokens 22%，1,500 Tokens 25%，3,000 Tokens 16%，饼干×1 3%，香皂×1 2%，星星发夹×1 1%，10,000 Tokens 1%。"+
            "\n物品奖直接放背包；如果档位未解锁或背包没有剩余空间（含工坊预留），发给固定替代奖：饼干600、香皂600、发夹2,000 Tokens。钱包有系统上限，超出部分不计。"+
            "\n出票时结果已抽定并一次性结算，刮开仅用于揭晓。";
    static final class BallDraw {
        final int[] red;
        final int blue;
        BallDraw(int[] r,int b){red=r.clone();Arrays.sort(red);blue=b;}
        String format(){StringBuilder s=new StringBuilder();for(int r:red){if(s.length()>0)s.append("  ");if(r<10)s.append('0');s.append(r);}return s.append("  |  蓝 ").append(blue<10?"0":"").append(blue).toString();}
    }
    static final class Outcome {
        final boolean accepted;
        final String title,detail,code;
        final int paid,received,prizeKind,prizeId;
        final BallDraw draw;
        Outcome(boolean accepted,String title,String detail,int paid,int received,int prizeKind,int prizeId,BallDraw draw,String code){
            this.accepted=accepted;this.title=title;this.detail=detail;this.paid=paid;this.received=received;this.prizeKind=prizeKind;this.prizeId=prizeId;this.draw=draw;this.code=code;
        }
        static Outcome rejected(String why){return new Outcome(false,"无法出票",why,0,0,-1,-1,null,"rejected");}
    }
    static boolean valid(int[] red,int blue){if(red==null||red.length!=6||blue<1||blue>16)return false;boolean[] seen=new boolean[34];for(int r:red){if(r<1||r>33||seen[r])return false;seen[r]=true;}return true;}
    static boolean validTown(int[] r,int b){return valid(r,b)&&b<=TOWN_BLUE&&Arrays.stream(r).allMatch(n->n<=TOWN_RED);}
    static BallDraw randomBall(Random rng){return randomBall(rng,MAX_RED,MAX_BLUE);}
    static BallDraw randomTownBall(Random rng){return randomBall(rng,TOWN_RED,TOWN_BLUE);}
    private static BallDraw randomBall(Random rng,int reds,int blues){
        int[] pool=new int[reds];for(int i=0;i<pool.length;i++)pool[i]=i+1;
        for(int i=0;i<6;i++){int j=i+rng.nextInt(reds-i),t=pool[i];pool[i]=pool[j];pool[j]=t;}
        return new BallDraw(Arrays.copyOf(pool,6),1+rng.nextInt(blues));
    }
    static int tier(int match,boolean blue){if(match==6)return blue?1:2;if(match==5&&blue)return 3;if(match==5||match==4&&blue)return 4;if(match==4||match==3&&blue)return 5;return blue?6:0;}
    static final int[] TOWN_PAYOUT={0,50000,10000,2000,800,300,200};
    static final String TOWN_RULES="每张 200 Tokens。红球从1–16任选6个不同号码；蓝球从1–8任选1个。北京时间每3小时统一开奖，所有同一时段的新票对应同一组号码。\n"+"六个红球＋蓝球：50,000；六红：10,000；五红＋蓝：2,000；五红或四红＋蓝：800；四红或三红＋蓝：300；其余命中蓝球：200 Tokens。六档概率分别为1、7、60、1095、7125、4872 / 64,064。\n"+"未达号码奖时，安慰奖固定为150 Tokens 60%、100 Tokens 20%、200 Tokens 12%、曲奇×1 4%、无奖4%。不能领取曲奇则替换为150 Tokens。旧纸票依出票时的33红/16蓝规则兑奖。仅游戏积分，不可充值或兑换。";
    static final int[] DOUBLE_PAYOUT={0,500000,80000,12000,2000,600,200};
    static final String[] DOUBLE_TIER={"未中奖","一等奖","二等奖","三等奖","四等奖","五等奖","六等奖"};
    static int credit(CareModel c,int prize){int available=Math.max(0,CareModel.MAX_TOKEN-c.coins);int got=Math.min(Math.max(0,prize),available);c.coins+=got;return got;}
    /** Persistent ticket ledger. Draw seeds commit on first save; draw only revealed once due. */
    private final ArrayList<Ticket> outstanding=new ArrayList<>();
    private long seed,nextId=1,lastWall=0;
    LotteryModel(){this(new SecureRandom().nextLong());}
    LotteryModel(long fixedSeed){seed=fixedSeed;}
    static final class Ticket {
        final long id,drawAt;
        final int rule;
        final BallDraw selection;
        Ticket(long id,long drawAt,int[] reds,int blue){this(id,drawAt,reds,blue,LEGACY);}
        Ticket(long id,long drawAt,int[] reds,int blue,int rule){this.id=id;this.drawAt=drawAt;this.rule=rule;selection=new BallDraw(reds,blue);}
        Ticket copy(){return new Ticket(id,drawAt,selection.red,selection.blue,rule);}
        String number(){return String.format(Locale.ROOT,"%06d",id);}
    }
    static final class Issue {
        final boolean accepted; final String detail; final Ticket ticket; final int count;
        Issue(String detail,Ticket ticket){this(detail,ticket,ticket==null?0:1);}
        Issue(String detail,Ticket ticket,int count){this.detail=detail;this.ticket=ticket;this.count=count;accepted=ticket!=null;}
    }
    private static long mix(long x){
        x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;x=(x^(x>>>27))*0x94d049bb133111ebL;return x^(x>>>31);
    }
    private static boolean validWall(long wall){return wall>0&&wall<Long.MAX_VALUE-DRAW_INTERVAL-BEIJING_OFFSET;}
    long snapshotClock(long wall){return validWall(wall)?Math.max(lastWall,wall):lastWall;}
    long observe(long wall){if(validWall(wall)&&wall>lastWall)lastWall=wall;return lastWall;}
    static long nextDraw(long wall){
        if(!validWall(wall))return 0;
        return ((wall+BEIJING_OFFSET)/DRAW_INTERVAL+1)*DRAW_INTERVAL-BEIJING_OFFSET;
    }
    private static boolean boundary(long wall){return validWall(wall)&&(wall+BEIJING_OFFSET)%DRAW_INTERVAL==0;}
    static String formatDraw(long wall){
        SimpleDateFormat f=new SimpleDateFormat("MM-dd HH:mm",Locale.ROOT);f.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));return f.format(new Date(wall))+" 北京时间";
    }
    long nextDrawAt(long wall){return nextDraw(observe(wall));}
    int ticketCount(){return outstanding.size();}
    List<Ticket> tickets(){ArrayList<Ticket> list=new ArrayList<>();for(Ticket t:outstanding)list.add(t.copy());return Collections.unmodifiableList(list);}
    private Ticket find(long id){for(Ticket t:outstanding)if(t.id==id)return t;return null;}
    Ticket ticket(long id){Ticket t=find(id);return t==null?null:t.copy();}
    boolean ready(Ticket t,long wall){return t!=null&&observe(wall)>=t.drawAt;}
    Issue buy(CareModel c,int[] reds,int blue,long wall){return buy(c,reds,blue,1,wall);}
    Issue buy(CareModel c,int[] reds,int blue,int count,long wall){
        return buyRules(c,reds,blue,count,wall,LEGACY);
    }
    Issue buyTown(CareModel c,int[] reds,int blue,long wall){return buyRules(c,reds,blue,1,wall,TOWN);}
    private Issue buyRules(CareModel c,int[] reds,int blue,int count,long wall,int rule){
        if(!(rule==TOWN?validTown(reds,blue):valid(reds,blue)))return new Issue("请选满六个不同红球及一个蓝球。",null);
        if(count<1||count>5)return new Issue("每次只能购买1至5张。",null);
        int price=DOUBLE_PRICE*count;
        if(c==null||c.coins<price)return new Issue("余额不足 "+price+" Tokens。",null);
        if(outstanding.size()+count>MAX_TICKETS)return new Issue("彩票夹已满（"+MAX_TICKETS+"张），请先领取已开奖的彩票。",null);
        if(!validWall(wall)||nextId<=0||nextId>Long.MAX_VALUE-count)return new Issue("暂时不能出票。",null);
        long at=nextDrawAt(wall);if(at==0)return new Issue("设备时间无效。",null);
        Ticket first=new Ticket(nextId++,at,reds,blue,rule);outstanding.add(first);
        for(int i=1;i<count;i++)outstanding.add(new Ticket(nextId++,at,reds,blue,rule));
        c.coins-=price;
        return new Issue("已出票 "+count+" 张，放入背包。",first.copy(),count);
    }
    BallDraw draw(long drawAt,long wall){
        if(!boundary(drawAt)||observe(wall)<drawAt)return null;
        return randomBall(new Random(mix(seed^drawAt^0x7352eaa72cbd5c31L)));
    }
    BallDraw townDraw(long at,long wall){
        if(!boundary(at)||observe(wall)<at)return null;
        return randomTownBall(new Random(mix(seed^at^0x1a029ba178dc432fL)));
    }
    /** Latest completed periods, immutable deterministic history without retaining huge logs. */
    List<Long> history(long wall,int count){
        ArrayList<Long> out=new ArrayList<>();long at=nextDrawAt(wall)-DRAW_INTERVAL;
        for(int i=0;i<Math.max(0,Math.min(30,count))&&boundary(at);i++,at-=DRAW_INTERVAL)out.add(at);
        return Collections.unmodifiableList(out);
    }
    // Conditional consolation odds, only after the ordinary six number-match tiers failed.
    static int consolationIndex(int roll){
        if(roll<0||roll>=10000)throw new IllegalArgumentException();
        if(roll<6000)return 0;if(roll<8000)return 1;if(roll<9200)return 2;if(roll<9600)return 3;return 4;
    }
    private int consolation(Ticket t){
        long n=t.selection.blue;
        for(int r:t.selection.red)n=n*37+r;
        return consolationIndex(new Random(mix(seed^t.drawAt^mix(n)^0x388ad0dc5c974e05L)).nextInt(10000));
    }
    Outcome claim(CareModel c,WorkshopEconomy workshop,long id,long wall){
        Ticket t=find(id);if(t==null)return Outcome.rejected("这张彩票不存在或已领取。");
        BallDraw draw=t.rule==TOWN?townDraw(t.drawAt,wall):draw(t.drawAt,wall);if(draw==null)return Outcome.rejected("尚未开奖："+formatDraw(t.drawAt));
        int match=0;for(int r:t.selection.red)for(int d:draw.red)if(r==d)match++;
        boolean matchedBlue=t.selection.blue==draw.blue;int tier=tier(match,matchedBlue);
        int tokens=(t.rule==TOWN?TOWN_PAYOUT:DOUBLE_PAYOUT)[tier],kind=-1,item=-1;
        String title=DOUBLE_TIER[tier],code=tier==0?"lost":"tier_"+tier,extra="";
        if(tier==0){
            switch(consolation(t)){
                case 0:tokens=150;break;
                case 1:tokens=100;break;
                case 2:tokens=200;break;
                case 3:
                    if(workshop.unlocked(c,WorkshopEconomy.FOOD,0)&&workshop.count(c,WorkshopEconomy.FOOD,0)+workshop.reserved(WorkshopEconomy.FOOD,0)<CareModel.MAX_STACK){
                        kind=WorkshopEconomy.FOOD;item=0;
                    }else{tokens=150;extra="饼干暂不可领取，按奖表发放替代奖。\n";}
                    break;
                default:break;
            }
            if(kind>=0){title="安慰奖 · "+WorkshopEconomy.name(kind,item);code="item";}
            else if(tokens>0){title="安慰奖 · "+tokens+" Tokens";code=extra.isEmpty()?"tokens":"item_substitute";}
        }
        if(tokens>Math.max(0,CareModel.MAX_TOKEN-c.coins))return Outcome.rejected("钱包空间不足；请先腾出 "+tokens+" Tokens 的领取空间，原票仍保留。");
        String detail="开奖号码："+draw.format()+"\n你的号码："+t.selection.format()+"\n命中 "+match+" 个红球，蓝球"+(matchedBlue?"命中":"未中")+"。\n"+extra;
        if(kind>=0){c.foodBag[item]++;detail+="已放入背包："+WorkshopEconomy.name(kind,item)+" ×1";}
        else{c.coins+=tokens;detail+="到账 "+tokens+" Tokens。";}
        outstanding.remove(t); // already paid at issuance; the entire care save includes this removal and reward.
        return new Outcome(true,title,detail,0,tokens,kind,item,draw,code);
    }
    String save(){
        StringBuilder out=new StringBuilder("2|").append(seed).append('|').append(nextId).append('|').append(lastWall);
        for(Ticket t:outstanding){out.append('|').append(t.id).append(',').append(t.drawAt).append(',').append(t.selection.blue);for(int r:t.selection.red)out.append(',').append(r);out.append(',').append(t.rule);}
        return out.toString();
    }
    boolean restore(String value){
        if(value==null||value.isEmpty())return true;
        if(value.length()>16000)return false;
        try{
            String[] a=value.split("\\|",-1);if(a.length<4||a.length>4+MAX_TICKETS||(!"1".equals(a[0])&&!"2".equals(a[0])))return false;
            boolean legacySave="1".equals(a[0]);
            long s=Long.parseLong(a[1]),next=Long.parseLong(a[2]),wall=Long.parseLong(a[3]);
            if(next<=0||wall<0||(wall!=0&&!validWall(wall)))return false;
            ArrayList<Ticket> loaded=new ArrayList<>();HashSet<Long> ids=new HashSet<>();
            for(int i=4;i<a.length;i++){
                String[] p=a[i].split(",",-1);if(p.length!=(legacySave?9:10))return false;
                long id=Long.parseLong(p[0]),at=Long.parseLong(p[1]);int b=Integer.parseInt(p[2]);int[] red=new int[6];int rule=legacySave?LEGACY:Integer.parseInt(p[9]);
                if(rule!=LEGACY&&rule!=TOWN)return false;
                for(int r=0;r<6;r++)red[r]=Integer.parseInt(p[3+r]);
                if(id<=0||id>=next||!ids.add(id)||!boundary(at)||wall==0||at>nextDraw(wall)||!(rule==TOWN?validTown(red,b):valid(red,b)))return false;
                loaded.add(new Ticket(id,at,red,b,rule));
            }
            seed=s;nextId=next;lastWall=wall;outstanding.clear();outstanding.addAll(loaded);return true;
        }catch(RuntimeException ex){return false;}
    }
    // index thresholds: 55/20/12/6/3/2/1/1 percent. Exposed to deterministic rules tests.
    static int scratchIndex(int roll){if(roll<0||roll>=10000)throw new IllegalArgumentException();if(roll<3000)return 0;if(roll<5200)return 1;if(roll<7700)return 2;if(roll<9300)return 3;if(roll<9600)return 4;if(roll<9800)return 5;if(roll<9900)return 6;return 7;}
    interface ItemCapacity { boolean available(int kind,int id); }
    static Outcome scratch(CareModel c,WorkshopEconomy workshop,Random rng){return scratch(c,workshop,rng,(kind,id)->true);}
    static Outcome scratch(CareModel c,WorkshopEconomy workshop,Random rng,ItemCapacity cap){
        if(c.coins<SCRATCH_PRICE)return Outcome.rejected("余额不足 "+SCRATCH_PRICE+" Tokens。");
        int idx=scratchIndex(rng.nextInt(10000)),tokens=0,kind=-1,id=-1;
        switch(idx){
            case 1:tokens=600;break;
            case 2:tokens=1500;break;
            case 3:tokens=3000;break;
            case 4:kind=WorkshopEconomy.FOOD;id=0;break;
            case 5:kind=WorkshopEconomy.GOODS;id=0;break;
            case 6:kind=WorkshopEconomy.GOODS;id=3;break;
            case 7:tokens=10000;break;
            default:break;
        }
        c.coins-=SCRATCH_PRICE;
        String replacement="";
        if(kind>=0){
            boolean unlocked=workshop.unlocked(c,kind,id);
            if(unlocked&&workshop.count(c,kind,id)+workshop.reserved(kind,id)<CareModel.MAX_STACK&&cap.available(kind,id)){
                if(kind==WorkshopEconomy.FOOD)c.foodBag[id]++;else c.storeBag[id]++;
                String item=WorkshopEconomy.name(kind,id);
                return new Outcome(true,"物品中奖 · "+item,"已放入背包："+item+" ×1",SCRATCH_PRICE,0,kind,id,null,"item");
            }
            replacement=WorkshopEconomy.name(kind,id)+" 暂不可领取，按奖表发放替代奖。\n";
            tokens=idx==6?2000:600;kind=-1;id=-1;
        }
        int got=credit(c,tokens);
        String title=idx==0?"未中奖":(idx==7?"大奖！":"中奖 · "+tokens+" Tokens");
        return new Outcome(true,title,replacement+"到账 "+got+" Tokens"+(got<tokens?"（已达到钱包上限）":"")+"。",SCRATCH_PRICE,got,-1,-1,null,idx==0?"lost":replacement.isEmpty()?"tokens":"item_substitute");
    }
}
