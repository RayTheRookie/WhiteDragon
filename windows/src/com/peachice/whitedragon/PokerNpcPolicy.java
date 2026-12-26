package com.peachice.whitedragon;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Opponent policy for the offline, nonredeemable Token minigame.
 * Input consists exclusively of NPC hole cards, public cards and public betting bounds.
 * Sampling never sees the actual hidden opponent cards, actual remaining deck or deck RNG. */
final class PokerNpcPolicy {
    private static final int SAMPLES=224;
    private static final long CATEGORY_SCALE=759375L; // 15^5, same score encoding as settlement evaluator
    static final class Choice {
        final int action,raiseTo;final double equity,price;
        Choice(int action,int raiseTo,double equity,double price){this.action=action;this.raiseTo=raiseTo;this.equity=equity;this.price=price;}
    }
    private static double clamp(double x){return Math.max(0,Math.min(1,x));}
    private static long mix(long x){x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;x=(x^(x>>>27))*0x94d049bb133111ebL;return x^(x>>>31);}
    private static int rank(int card){return 2+card%13;}
    private static int suit(int card){return card/13;}
    private static long pack(int category,int a,int b,int c,int d,int e){return (((((long)category*15+a)*15+b)*15+c)*15+d)*15+e;}
    private static int high(int mask){return mask==0?0:31-Integer.numberOfLeadingZeros(mask);}
    private static int straight(int mask){for(int top=14;top>=6;top--)if((mask&(31<<(top-4)))==(31<<(top-4)))return top;return (mask&((1<<14)|60))==((1<<14)|60)?5:0;}
    private static long topFive(int category,int mask){
        int a=high(mask);mask&=~(1<<a);int b=high(mask);mask&=~(1<<b);int c=high(mask);mask&=~(1<<c);int d=high(mask);mask&=~(1<<d);return pack(category,a,b,c,d,high(mask));
    }
    /** Fast exact 5–7 card rank, only for the simulated NPC evaluation. Settlement retains original evaluator. */
    static final class Ranker {
        private final int[] counts=new int[15],suitCounts=new int[4],suitMasks=new int[4];
        long score(int a,int b,int[] board,int n){
            Arrays.fill(counts,0);Arrays.fill(suitCounts,0);Arrays.fill(suitMasks,0);
            int mask=0;
            if(a>=0){add(a);mask|=1<<rank(a);}if(b>=0){add(b);mask|=1<<rank(b);}
            for(int i=0;i<n;i++){add(board[i]);mask|=1<<rank(board[i]);}
            int flushSuit=-1;for(int s=0;s<4;s++)if(suitCounts[s]>=5){flushSuit=s;int sf=straight(suitMasks[s]);if(sf>0)return pack(8,sf,0,0,0,0);}
            int four=0,three=0,pair=0,pair2=0;
            for(int r=14;r>=2;r--){
                if(counts[r]==4&&four==0)four=r;
                if(counts[r]>=3&&three==0)three=r;
            }
            if(four>0)return pack(7,four,high(mask&~(1<<four)),0,0,0);
            if(three>0){for(int r=14;r>=2;r--)if(r!=three&&counts[r]>=2)return pack(6,three,r,0,0,0);}
            if(flushSuit>=0)return topFive(5,suitMasks[flushSuit]);
            int st=straight(mask);if(st>0)return pack(4,st,0,0,0,0);
            if(three>0){int m=mask&~(1<<three),x=high(m);return pack(3,three,x,high(m&~(1<<x)),0,0);}
            for(int r=14;r>=2;r--)if(counts[r]>=2){if(pair==0)pair=r;else if(pair2==0)pair2=r;}
            if(pair2>0)return pack(2,pair,pair2,high(mask&~(1<<pair)&~(1<<pair2)),0,0);
            if(pair>0){int m=mask&~(1<<pair),x=high(m);m&=~(1<<x);int y=high(m);return pack(1,pair,x,y,high(m&~(1<<y)),0);}
            return topFive(0,mask);
        }
        private void add(int card){counts[rank(card)]++;int s=suit(card);suitCounts[s]++;suitMasks[s]|=1<<rank(card);}
    }
    private static double preflopQuality(int a,int b){
        int hi=Math.max(rank(a),rank(b)),lo=Math.min(rank(a),rank(b));
        if(hi==lo)return .42+.56*(hi-2)/12.0;
        return clamp(.06+.43*(hi-2)/12.0+.24*(lo-2)/12.0+(suit(a)==suit(b)?.07:0)+(hi-lo<=2?.05:0));
    }
    /** Generic range prior based on current visible street only; never a read of player identity or actual cards. */
    private static double currentQuality(Ranker ranker,int a,int b,int[] board,int n,long score){
        if(n==0)return preflopQuality(a,b);
        int cat=(int)(score/CATEGORY_SCALE),top=(int)(score/(CATEGORY_SCALE/15)%15);
        int hi=Math.max(rank(a),rank(b)),lo=Math.min(rank(a),rank(b));
        double[] base={.16,.43,.61,.73,.81,.87,.93,.98,1.0};
        double q=base[cat]+(top-8)*.009;
        if(cat==0)q+=hi>=13?.07:0;
        if(cat==1){
            boolean ownPair=hi==lo||hi==top||lo==top;
            if(!ownPair)q-=.19;
            else{int boardHigh=0;for(int i=0;i<n;i++)boardHigh=Math.max(boardHigh,rank(board[i]));if(top>=boardHigh)q+=.10;else q-=.05;}
        }
        if(n==5&&ranker.score(-1,-1,board,5)==score)q=Math.min(q,.33);
        return clamp(q);
    }
    private static double weight(double q,double pressure){return 1-pressure+pressure*(.24+2.7*q*q*q);}
    static double price(int due,int pot){return due<=0?0:due/(double)Math.max(1L,(long)pot+due);}
    /** Weighted hypothetical opponent range, with incomplete streets simulated and river enumerated exactly. */
    static double equity(List<Integer> hole,List<Integer> shared,double pressure){
        int a=hole.get(0),b=hole.get(1),n=shared.size();int[] board=new int[5];
        boolean[] known=new boolean[52];known[a]=known[b]=true;
        long seed=mix(0x837a4d2eL^((long)Math.min(a,b)<<8)^Math.max(a,b));
        for(int i=0;i<n;i++){board[i]=shared.get(i);known[board[i]]=true;seed=mix(seed^board[i]);}
        int[] pool=new int[52-2-n];int idx=0;for(int i=0;i<52;i++)if(!known[i])pool[idx++]=i;
        Ranker ranker=new Ranker();double points=0,weights=0;
        if(n==5){
            long own=ranker.score(a,b,board,n);
            for(int i=0;i<pool.length-1;i++)for(int j=i+1;j<pool.length;j++){
                int x=pool[i],y=pool[j];long vs=ranker.score(x,y,board,n);
                double w=weight(currentQuality(ranker,x,y,board,n,vs),pressure);
                points+=w*(own>vs?1:own==vs?.5:0);weights+=w;
            }
        }else{
            Random samples=new Random(seed);int missing=5-n,need=2+missing;
            for(int sample=0;sample<SAMPLES;sample++){
                for(int i=0;i<need;i++){int k=i+samples.nextInt(pool.length-i),tmp=pool[i];pool[i]=pool[k];pool[k]=tmp;}
                int x=pool[0],y=pool[1];
                long present=n==0?0:ranker.score(x,y,board,n);
                double w=weight(currentQuality(ranker,x,y,board,n,present),pressure);
                for(int i=0;i<missing;i++)board[n+i]=pool[2+i];
                long own=ranker.score(a,b,board,5),vs=ranker.score(x,y,board,5);
                points+=w*(own>vs?1:own==vs?.5:0);weights+=w;
            }
        }
        return weights>0?points/weights:.5;
    }
    static Choice choose(List<Integer> hole,List<Integer> board,int due,int pot,int stack,boolean canRaise,
                         int current,int minRaise,int minTo,int maxTo,int style,Random rng){
        double price=price(due,pot);
        double pressure=due==0?0:clamp((price-.10)/.39);
        double eq=equity(hole,board,pressure);
        double bias=.012,raiseAt=.62,raiseChance=.36,fraction=.52,bluffChance=0;
        switch(style){
            case CasinoModel.POKER_TIGHT:bias=.045;raiseAt=.70;raiseChance=.26;fraction=.42;break;
            case CasinoModel.POKER_AGGRESSIVE:bias=-.012;raiseAt=.57;raiseChance=.52;fraction=.74;break;
            case CasinoModel.POKER_BLUFFY:bias=-.020;raiseAt=.64;raiseChance=.34;fraction=.56;bluffChance=.09;break;
            default:break;
        }
        if(due>0){
            double requirement=clamp(price+bias+(stack>due?.018:0));
            double edge=eq-requirement;
            // Never make unconditional 'curiosity calls' to large overpriced wagers.
            // Marginal equity may mix by style; clear shortfalls always fold.
            if(edge<-.05||(price>=.35&&eq<price-.025)||edge<0&&rng.nextDouble()>clamp(1+edge/.05))
                return new Choice(CasinoModel.FOLD,0,eq,price);
        }
        double roll=rng.nextDouble();
        if(canRaise&&(eq>=raiseAt&&roll<raiseChance||due==0&&eq<.48&&roll<bluffChance&&maxTo>=current+minRaise)){
            int target=Math.min(maxTo,Math.max(minTo,current+Math.max(minRaise,(int)Math.round(pot*fraction))));
            if(target>current)return new Choice(CasinoModel.RAISE,target,eq,price);
        }
        return new Choice(CasinoModel.CALL,0,eq,price);
    }
    /**
     * Multiway equity samples complete public boards and disjoint hypothetical opponent hands.
     * Neither actual opponents' cards nor actual deck or RNG is passed in. Tied pots contribute
     * the actual fractional share, not a pairwise win probability.
     */
    static double multiEquity(List<Integer> hole,List<Integer> shared,int opponents,double pressure){
        if(opponents==1)return equity(hole,shared,pressure);
        int a=hole.get(0),b=hole.get(1),n=shared.size();int[] board=new int[5];
        boolean[] known=new boolean[52];known[a]=known[b]=true;
        long seed=mix(0x514c829eaL^((long)Math.min(a,b)<<8)^Math.max(a,b)^((long)opponents<<24));
        for(int i=0;i<n;i++){board[i]=shared.get(i);known[board[i]]=true;seed=mix(seed^board[i]);}
        int[] pool=new int[52-2-n];int index=0;for(int i=0;i<52;i++)if(!known[i])pool[index++]=i;
        Random sampleRng=new Random(seed);Ranker ranker=new Ranker();
        int missing=5-n,need=2*opponents+missing;double total=0,weights=0;
        for(int s=0;s<SAMPLES;s++){
            for(int i=0;i<need;i++){int k=i+sampleRng.nextInt(pool.length-i),swap=pool[i];pool[i]=pool[k];pool[k]=swap;}
            double range=0;
            for(int i=0;i<opponents;i++){
                int x=pool[2*i],y=pool[2*i+1];long present=n==0?0:ranker.score(x,y,board,n);
                range+=Math.log(weight(currentQuality(ranker,x,y,board,n,present),pressure));
            }
            double w=Math.exp(range/opponents);
            for(int i=0;i<missing;i++)board[n+i]=pool[opponents*2+i];
            long own=ranker.score(a,b,board,5);int ties=1;boolean beaten=false;
            for(int i=0;i<opponents;i++){long v=ranker.score(pool[2*i],pool[2*i+1],board,5);if(v>own){beaten=true;break;}if(v==own)ties++;}
            total+=w*(beaten?0:1.0/ties);weights+=w;
        }
        return weights>0?total/weights:1.0/(opponents+1);
    }
    static Choice chooseMulti(List<Integer> hole,List<Integer> board,int opponents,int due,int pot,int stack,boolean canRaise,
                              int current,int minRaise,int minTo,int maxTo,int style,Random rng){
        if(opponents==1)return choose(hole,board,due,pot,stack,canRaise,current,minRaise,minTo,maxTo,style,rng);
        double price=price(due,pot),pressure=due==0?0:clamp((price-.10)/.39);
        double eq=multiEquity(hole,board,opponents,pressure);
        double bias=.015,raiseChance=.28,fraction=.50,bluff=.01;
        switch(style){
            case CasinoModel.POKER_TIGHT:bias=.04;raiseChance=.19;fraction=.45;bluff=0;break;
            case CasinoModel.POKER_AGGRESSIVE:bias=-.01;raiseChance=.45;fraction=.68;bluff=.02;break;
            case CasinoModel.POKER_BLUFFY:bias=-.02;raiseChance=.30;fraction=.56;bluff=.04;break;
            default:break;
        }
        if(due>0){
            double edge=eq-clamp(price+bias+(stack>due?.015:0));
            if(edge<-.045||(price>=.35&&eq<price-.025)||edge<0&&rng.nextDouble()>clamp(1+edge/.045))
                return new Choice(CasinoModel.FOLD,0,eq,price);
        }
        double threshold=Math.max(.30,.66/Math.sqrt(opponents));
        double roll=rng.nextDouble();
        if(canRaise&&(eq>=threshold&&roll<raiseChance||due==0&&eq<threshold*.75&&roll<bluff&&maxTo>=current+minRaise)){
            int target=Math.min(maxTo,Math.max(minTo,current+Math.max(minRaise,(int)Math.round(pot*fraction))));
            if(target>current)return new Choice(CasinoModel.RAISE,target,eq,price);
        }
        return new Choice(CasinoModel.CALL,0,eq,price);
    }
}
