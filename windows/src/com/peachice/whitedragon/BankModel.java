package com.peachice.whitedragon;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;

/** Offline, game-only Token bank. No real purchases, borrowing or network operations. */
final class BankModel {
    static final int MIN_DEPOSIT=500, LEGACY_MIN_DEPOSIT=100, MIN_LOAN=100,MAX_DEPOSIT=1_000_000,MAX_TOTAL_DEPOSIT=2_000_000,MAX_POSITIONS=12;
    static final long MINUTE=60_000L, HOUR=60*MINUTE;
    static final int FLEX_HOUR_CAP=24;
    static final int FIRST_PRODUCT=10, V1_PRODUCT_LIMIT=4, V2_PRODUCT_LIMIT=10;
    static final int BENCHMARK_8H_BPS=800, LEGACY_LOAN_FEE_BPS=800;
    static final int MAX_LOANS=6, MAX_COLLATERAL_STACKS=12, MAX_LOAN=500_000, MAX_TOTAL_LOANS=1_000_000;
    static final int LOAN_LTV_BPS=6000, LOAN_FEE_BPS=3600;
    static final long LOAN_TERM_MS=24*HOUR;
    static final class Product {
        final String name,detail;
        final int tier,termMinutes,rateBps,earlyFeeBps,maxLossBps;
        final boolean risky;
        Product(String name,String detail,int termMinutes,int rateBps,int earlyFeeBps,int maxLossBps,boolean risky){
            this.name=name;this.detail=detail;this.tier=0;this.termMinutes=termMinutes;
            this.rateBps=rateBps;this.earlyFeeBps=earlyFeeBps;this.maxLossBps=maxLossBps;this.risky=risky;
        }
    }
    /** Rates are basis points, flat simple interest; each product is available to Free players. */
    static final Product[] PRODUCTS={
        new Product("零钱存储罐","每满1小时收益0.15%，最多计24小时（3.6%）；随时无手续费取出。",0,15,0,0,false),
        new Product("晨星定期","存满1小时收益1.8%；提前取出无收益，扣本金1%手续费。",60,180,100,0,false),
        new Product("月光长存","存满6小时收益6.5%；提前取出无收益，扣本金3%手续费。",360,650,300,0,false),
        new Product("星海成长基金","3小时到期：30%概率收益12%，25%概率收益6%，25%概率亏损3%，20%概率亏损8%；提前取出扣本金4%手续费。",180,1200,400,800,true),
        new Product("微光储蓄","存满1小时固定收益5%；提前取出无收益，扣本金1%手续费。",60,500,100,0,false),
        new Product("晨曦定期","存满2小时固定收益8%；提前取出无收益，扣本金2%手续费。",120,800,200,0,false),
        new Product("月光成长","存满4小时固定收益10%；提前取出无收益，扣本金3%手续费。",240,1000,300,0,false),
        new Product("龙宫金库","存满8小时固定收益20%；提前取出无收益，扣本金5%手续费。",480,2000,500,0,false),
        new Product("流星基金","6小时到期，最高收益50%；浮动收益，小概率亏损，极小概率血本无归。提前取出扣本金8%。",360,5000,800,10000,true),
        new Product("星海探险","12小时到期，最高收益100%；大概率亏损，也可能血本无归。提前取出扣本金12%。",720,10000,1200,10000,true),
        new Product("微光储蓄","每满1小时收益0.7%，最多计24小时（16.8%）；随时无手续费取出。",0,70,0,0,false),
        new Product("晨曦定期","4小时固定收益3.5%；提前取出无收益，扣本金1%。",240,350,100,0,false),
        new Product("月光成长","8小时固定收益8%；提前取出无收益，扣本金2%。",480,800,200,0,false),
        new Product("龙宫金库","24小时固定收益32%；提前取出无收益，扣本金5%。",1440,3200,500,0,false),
        new Product("流星基金","6小时到期：期望收益9.7%，最高25%，可能亏损最多50%；提前取出无收益，扣本金4%。",360,2500,400,5000,true),
        new Product("星海探险","12小时到期：期望收益24.7%，最高80%，可能亏光本金；提前取出无收益，扣本金8%。",720,8000,800,10000,true)
    };
    static final class Position {
        final long id,openedAt;
        final int product,principal;
        // The actual rate is fixed at deposit and never exposed in the unfinished quote.
        private final int committedRate;
        Position(long id,int product,int principal,long openedAt,int committedRate){
            this.id=id;this.product=product;this.principal=principal;this.openedAt=openedAt;
            this.committedRate=committedRate;
        }
    }
    static final class Quote {
        final long id,remainingMs;
        final int principal,payout,fee,profit;
        final boolean mature;
        Quote(long id,int principal,int payout,int fee,boolean mature,long remainingMs){
            this.id=id;this.principal=principal;this.payout=payout;this.fee=fee;
            this.profit=payout-principal;this.mature=mature;this.remainingMs=remainingMs;
        }
    }
    private final ArrayList<Position> positions=new ArrayList<>();
    /** Collateral is removed from the usable inventory immediately; after repayment,
     * it remains safely claimable if a stack filled during the loan period. */
    static final class Pledge {
        final int kind,item,quantity;
        Pledge(int kind,int item,int quantity){this.kind=kind;this.item=item;this.quantity=quantity;}
    }
    static final class Loan {
        final long id,openedAt;
        final int principal,value,feeBps;
        final List<Pledge> collateral;
        final boolean repaid;
        Loan(long id,long openedAt,int principal,int value,List<Pledge> collateral,boolean repaid,int feeBps){
            this.id=id;this.openedAt=openedAt;this.principal=principal;this.value=value;
            this.collateral=Collections.unmodifiableList(new ArrayList<>(collateral));this.repaid=repaid;this.feeBps=feeBps;
        }
        int due(){return principal+ceilLoss(principal,feeBps);}
        long remaining(long wall){return repaid?0:Math.max(0,LOAN_TERM_MS-Math.max(0,wall-openedAt));}
    }
    private final ArrayList<Loan> loans=new ArrayList<>();
    private int defaultCount;
    List<Loan> loans(){return Collections.unmodifiableList(new ArrayList<>(loans));}
    int defaults(){return defaultCount;}
    int debtTotal(){int sum=0;for(Loan l:loans)if(!l.repaid)sum+=l.principal;return sum;}
    private Loan findLoan(long id){for(Loan l:loans)if(l.id==id)return l;return null;}
    private long seed,nextId=1,observedWall=0;
    BankModel(){this(new SecureRandom().nextLong());}
    // Testable local seed; all games remain strictly local.
    BankModel(long seed){this.seed=seed;}
    List<Position> positions(){return Collections.unmodifiableList(new ArrayList<>(positions));}
    int principalTotal(){int total=0;for(Position p:positions)total+=p.principal;return total;}
    long observe(long wall){
        if(wall>0&&wall>observedWall)observedWall=wall;
        // Non-recourse debt: overdue collateral is forfeited, never a negative wallet.
        for(int i=loans.size()-1;i>=0;i--){
            Loan l=loans.get(i);
            if(!l.repaid&&l.remaining(observedWall)==0){loans.remove(i);if(defaultCount<Integer.MAX_VALUE)defaultCount++;}
        }
        return observedWall;
    }
    static boolean validProduct(int product){return product>=0&&product<PRODUCTS.length;}
    static boolean offeredProduct(int product){return product>=FIRST_PRODUCT&&validProduct(product);}
    static String positionName(int product){return PRODUCTS[product].name+(offeredProduct(product)?"":"（旧合约）");}
    static String percent(int bps){return java.math.BigDecimal.valueOf(bps,2).stripTrailingZeros().toPlainString()+"%";}
    static int expectedBps(int product){
        if(!PRODUCTS[product].risky)return PRODUCTS[product].rateBps;
        if(product==14)return 970;
        if(product==15)return 2470;
        return -1;
    }
    private static long mix(long z){
        z=(z^(z>>>30))*0xbf58476d1ce4e5b9L;
        z=(z^(z>>>27))*0x94d049bb133111ebL;
        return z^(z>>>31);
    }
    private static int committedRate(long seed,long id,int product){
        Product p=PRODUCTS[product];
        if(!p.risky)return p.rateBps;
        int bucket=(int)Math.floorMod(mix(seed+id*0x9e3779b97f4a7c15L),100L);
        if(product==14){
            if(bucket<40)return 2500;if(bucket<75)return 800;if(bucket<95)return -800;if(bucket<99)return -2500;return -5000;
        }
        if(product==15){
            if(bucket<35)return 8000;if(bucket<65)return 2200;if(bucket<85)return -1500;if(bucket<95)return -3500;if(bucket<99)return -6000;return -10000;
        }
        if(product==8){
            if(bucket<50)return 5000;if(bucket<75)return 1500;if(bucket<90)return -1500;if(bucket<98)return -4000;return -10000;
        }
        if(product==9){
            if(bucket<25)return 10000;if(bucket<40)return 3000;if(bucket<65)return -2500;if(bucket<85)return -6000;return -10000;
        }
        if(bucket<30)return 1200;
        if(bucket<55)return 600;
        if(bucket<80)return -300;
        return -800;
    }
    private static int ceilLoss(int principal,int absRateBps){
        return (int)(((long)principal*absRateBps+9999L)/10_000L);
    }
    private Position find(long id){for(Position p:positions)if(p.id==id)return p;return null;}
    Quote quote(long id,long wall){return quoteAt(id,observe(wall));}
    long snapshotClock(long wall){return Math.max(observedWall,Math.max(0,wall));}
    Quote snapshotQuote(long id,long wall){return quoteAt(id,snapshotClock(wall));}
    private Quote quoteAt(long id,long current){
        Position pos=find(id);
        if(pos==null)return null;
        Product product=PRODUCTS[pos.product];
        long elapsed=current>pos.openedAt?current-pos.openedAt:0;
        if(product.termMinutes==0){
            int hours=(int)Math.min(FLEX_HOUR_CAP,elapsed/HOUR);
            int gain=(int)(((long)pos.principal*product.rateBps*hours)/10_000L);
            return new Quote(id,pos.principal,pos.principal+gain,0,true,0);
        }
        long term=(long)product.termMinutes*MINUTE;
        if(elapsed<term){
            int fee=ceilLoss(pos.principal,product.earlyFeeBps);
            return new Quote(id,pos.principal,pos.principal-fee,fee,false,term-elapsed);
        }
        int rate=pos.committedRate;
        int net=rate<0?-ceilLoss(pos.principal,-rate):(int)(((long)pos.principal*rate)/10_000L);
        return new Quote(id,pos.principal,pos.principal+net,0,true,0);
    }
    /** Return 1=success, 0=insufficient funds, -1=invalid/locked, -2=position/deposit cap. */
    int deposit(CareModel c,int product,int amount,long wall){
        if(c==null||!offeredProduct(product)||c.tier<PRODUCTS[product].tier||
           amount<MIN_DEPOSIT||amount>MAX_DEPOSIT||wall<=0)return -1;
        if(positions.size()>=MAX_POSITIONS||amount>MAX_TOTAL_DEPOSIT-principalTotal()||
           nextId<=0||nextId==Long.MAX_VALUE)return -2;
        if(c.coins<amount)return 0;
        long now=observe(wall),id=nextId;
        Position pos=new Position(id,product,amount,now,committedRate(seed,id,product));
        positions.add(pos);nextId++;c.coins-=amount;
        return 1;
    }
    /** Return 1=success, -1=no such position, -2=wallet would overflow (principal stays banked),
     * -3=the visible payout changed (reconfirm current quote). Only a complete withdrawal removes a position. */
    int withdraw(CareModel c,long id,long wall,int expectedPayout){
        if(c==null||wall<=0)return -1;
        Position pos=find(id);
        if(pos==null)return -1;
        Quote q=quote(id,wall);
        if(q.payout!=expectedPayout)return -3;
        if(c.coins<0||c.coins>CareModel.MAX_TOKEN||q.payout>CareModel.MAX_TOKEN-c.coins)return -2;
        positions.remove(pos);
        c.coins+=q.payout;
        return 1;
    }
    /** Resale quote for the chosen stacks. Zero means invalid/unavailable. */
    int collateralValue(CareModel c,WorkshopEconomy w,List<Pledge> items,long wall){
        if(c==null||w==null||items==null||items.isEmpty()||items.size()>MAX_COLLATERAL_STACKS||wall<=0)return 0;
        HashSet<Integer> seen=new HashSet<>();long total=0;
        for(Pledge p:items){
            if(!validPledge(p)||!seen.add(p.kind*1000+p.item)||!w.canPledge(c,p.kind,p.item,p.quantity))return 0;
            if((long)w.count(c,p.kind,p.item)-p.quantity+w.reserved(p.kind,p.item)>w.maxCount(p.kind))return 0;
            int quote=w.sellPrice(p.kind,p.item,wall);if(quote<=0)return 0;
            total+=(long)quote*p.quantity;if(total>Integer.MAX_VALUE)return 0;
        }
        return (int)total;
    }
    private static boolean validPledge(Pledge p){
        return p!=null&&p.kind>=WorkshopEconomy.FOOD&&p.kind<=WorkshopEconomy.TRASH
            &&p.item>=0&&p.item<1000&&WorkshopEconomy.basePrice(p.kind,p.item)>0
            &&p.quantity>0&&p.quantity<=CareModel.MAX_STACK
            &&(p.kind!=WorkshopEconomy.TOOL||p.quantity==1);
    }
    static int loanPrincipal(int marketValue){return marketValue<=0?0:(int)((long)marketValue*LOAN_LTV_BPS/10000);}
    static int loanDue(int principal){return principal<=0?0:principal+ceilLoss(principal,LOAN_FEE_BPS);}
    /** 1 success; 0 insufficient inventory; -1 invalid; -2 cap; -3 stale quote. */
    int borrow(CareModel c,WorkshopEconomy w,List<Pledge> items,long wall,int expectedValue){
        if(wall<=0||c==null)return -1;
        long now=observe(wall);
        int value=collateralValue(c,w,items,now);if(value<=0)return 0;
        if(value!=expectedValue)return -3;
        int principal=loanPrincipal(value);
        if(principal<MIN_LOAN)return -1;
        if(principal>MAX_LOAN||principal>MAX_TOTAL_LOANS-debtTotal()||
            loans.size()>=MAX_LOANS||nextId<=0||nextId==Long.MAX_VALUE||
            c.coins<0||principal>CareModel.MAX_TOKEN-c.coins)return -2;
        Loan l=new Loan(nextId,now,principal,value,items,false,LOAN_FEE_BPS);
        for(Pledge p:items)w.changePledge(c,p.kind,p.item,-p.quantity);
        loans.add(l);nextId++;c.coins+=principal;return 1;
    }
    /** 1 repaid & returned; 2 repaid but inventory full, available to claim; 0 wallet insufficient;
     * -1 no active loan (possibly defaulted). */
    int repay(CareModel c,WorkshopEconomy w,long id,long wall){
        if(c==null||w==null||wall<=0)return -1;
        observe(wall);Loan l=findLoan(id);if(l==null||l.repaid)return -1;
        if(c.coins<l.due())return 0;
        c.coins-=l.due();
        Loan repaid=new Loan(l.id,l.openedAt,l.principal,l.value,l.collateral,true,l.feeBps);
        loans.set(loans.indexOf(l),repaid);
        return claim(c,w,id)==1?1:2;
    }
    /** Return all paid collateral together; remain claimable with no expiry if no space. */
    int claim(CareModel c,WorkshopEconomy w,long id){
        Loan l=findLoan(id);if(c==null||w==null||l==null||!l.repaid)return -1;
        for(Pledge p:l.collateral)
            if((long)w.count(c,p.kind,p.item)+w.reserved(p.kind,p.item)+p.quantity>w.maxCount(p.kind))return 0;
        for(Pledge p:l.collateral)w.changePledge(c,p.kind,p.item,p.quantity);
        loans.remove(l);return 1;
    }
    String save(){
        StringBuilder out=new StringBuilder("3|").append(seed).append('|').append(nextId).append('|').append(observedWall).append('|').append(defaultCount);
        for(Position p:positions)out.append('|').append('P').append(',').append(p.id).append(',').append(p.product).append(',').append(p.principal).append(',').append(p.openedAt).append(',').append(p.committedRate);
        for(Loan l:loans){
            out.append('|').append("L,").append(l.id).append(',').append(l.openedAt).append(',').append(l.principal)
                .append(',').append(l.value).append(',').append(l.repaid?1:0).append(',').append(l.feeBps);
            for(Pledge p:l.collateral)out.append(',').append(p.kind).append(',').append(p.item).append(',').append(p.quantity);
        }
        return out.toString();
    }
    /** Atomic parse: invalid data leaves the prior valid state untouched. */
    boolean restore(String encoded){
        if(encoded==null||encoded.isEmpty())return true;
        if(encoded.length()>32768)return false;
        try{
            String[] fields=encoded.split("\\|",-1);
            boolean legacy=fields.length>=4&&"1".equals(fields[0]);
            boolean v3=fields.length>=5&&"3".equals(fields[0]);
            if(!legacy&&!v3&&(fields.length<5||!"2".equals(fields[0])))return false;
            int from=legacy?4:5;
            if(fields.length>from+MAX_POSITIONS+MAX_LOANS)return false;
            long s=Long.parseLong(fields[1]),next=Long.parseLong(fields[2]),wall=Long.parseLong(fields[3]);
            int defaults=legacy?0:Integer.parseInt(fields[4]);
            if(next<=0||wall<0||defaults<0)return false;
            ArrayList<Position> loaded=new ArrayList<>();
            ArrayList<Loan> loadedLoans=new ArrayList<>();
            HashSet<Long> ids=new HashSet<>();
            int total=0,debt=0;
            for(int i=from;i<fields.length;i++){
                String[] p=fields[i].split(",",-1);
                if(!legacy&&p.length>=(v3?10:9)&&"L".equals(p[0])){
                    int pledgeStart=v3?7:6;
                    if((p.length-pledgeStart)%3!=0||(p.length-pledgeStart)/3>MAX_COLLATERAL_STACKS||loadedLoans.size()>=MAX_LOANS)return false;
                    long id=Long.parseLong(p[1]),opened=Long.parseLong(p[2]);
                    int principal=Integer.parseInt(p[3]),value=Integer.parseInt(p[4]),paid=Integer.parseInt(p[5]);
                    int fee=v3?Integer.parseInt(p[6]):LEGACY_LOAN_FEE_BPS;
                    if((fee!=LEGACY_LOAN_FEE_BPS&&fee!=LOAN_FEE_BPS)||id<=0||id>=next||!ids.add(id)||opened<=0||opened>wall||principal<MIN_LOAN||principal>MAX_LOAN||
                        principal!=loanPrincipal(value)||(paid!=0&&paid!=1))return false;
                    ArrayList<Pledge> collateral=new ArrayList<>();HashSet<Integer> seen=new HashSet<>();
                    for(int j=pledgeStart;j<p.length;j+=3){
                        Pledge item=new Pledge(Integer.parseInt(p[j]),Integer.parseInt(p[j+1]),Integer.parseInt(p[j+2]));
                        if(!validPledge(item)||!seen.add(item.kind*1000+item.item))return false;
                        collateral.add(item);
                    }
                    if(paid==0){if(principal>MAX_TOTAL_LOANS-debt)return false;debt+=principal;}
                    loadedLoans.add(new Loan(id,opened,principal,value,collateral,paid==1,fee));continue;
                }
                int k=legacy?0:1;
                if(p.length!=5+k||(!legacy&&!"P".equals(p[0]))||loaded.size()>=MAX_POSITIONS)return false;
                long id=Long.parseLong(p[k]),opened=Long.parseLong(p[k+3]);
                int product=Integer.parseInt(p[k+1]),principal=Integer.parseInt(p[k+2]),rate=Integer.parseInt(p[k+4]);
                if(id<=0||id>=next||!ids.add(id)||!validProduct(product)||(legacy&&product>=V1_PRODUCT_LIMIT)||(!legacy&&!v3&&product>=V2_PRODUCT_LIMIT)||
                   principal<(offeredProduct(product)?MIN_DEPOSIT:LEGACY_MIN_DEPOSIT)||principal>MAX_DEPOSIT||
                   opened<=0||opened>wall||rate!=committedRate(s,id,product)||principal>MAX_TOTAL_DEPOSIT-total)return false;
                total+=principal;
                loaded.add(new Position(id,product,principal,opened,rate));
            }
            seed=s;nextId=next;observedWall=wall;defaultCount=defaults;positions.clear();positions.addAll(loaded);
            loans.clear();loans.addAll(loadedLoans);observe(wall);
            return true;
        }catch(RuntimeException ignored){return false;}
    }
}
