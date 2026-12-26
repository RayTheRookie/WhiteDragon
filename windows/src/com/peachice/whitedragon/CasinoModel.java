package com.peachice.whitedragon;

import java.io.*;
import java.security.SecureRandom;
import java.util.*;

/** Local fictional table games. Game Tokens cannot be purchased with money or cashed out.
 * Randomness is independent of balance, play history and pet stats. A saved game stores
 * the shuffled deck and escrow alongside the CareModel wallet; no redealing on reopen. */
final class CasinoModel {
    static final int NONE=0,BLACKJACK=1,POKER=2,MIN_BET=100,MAX_BET=100000;
    private final Random rng;
    /** Independent opponent stream: choosing a personality or action never consumes deck randomness. */
    private final Random opponentRng;
    private int mode=NONE, nextButton=0,nextTableButton=0;
    private boolean multiUsed;
    private PokerResult lastPokerResult;
    PokerResult lastPokerResult(){return lastPokerResult;}
    private long pendingPayout;
    private String result="";
    /** Transient public settlement, emitted once by the UI after a completed
     * outcome. It is not a saved game event and never contains the hidden deck. */
    static final class Settlement {
        final String game,outcome;final int spent,received;final int[] publicNumbers;
        Settlement(String g,String o,int s,int r,int[] n){game=g;outcome=o;spent=s;received=r;publicNumbers=n.clone();}
    }
    private Settlement settlement;
    Settlement consumeSettlement(){Settlement s=settlement;settlement=null;return s;}
    private void settled(String game,long spent,long received,String special,int... numbers){
        String outcome=special!=null?special:received>spent?"win":received<spent?"loss":"push";
        settlement=new Settlement(game,outcome,(int)spent,(int)received,numbers);
    }
    private Blackjack bj;
    private Poker poker;
    CasinoModel(){this(new SecureRandom(),new SecureRandom());}
    CasinoModel(Random r){this(r,new SecureRandom());}
    CasinoModel(Random deckRng,Random opponentRng){rng=Objects.requireNonNull(deckRng);this.opponentRng=Objects.requireNonNull(opponentRng);if(rng==opponentRng)throw new IllegalArgumentException("independent opponent RNG");}
    int mode(){return mode;}
    String result(){return result;}
    long pendingPayout(){return pendingPayout;}
    Blackjack blackjack(){return bj;}
    Poker poker(){return poker;}
    // Tier applies only when committing a NEW initial stake / poker buy-in.
    // MAX_BET remains the absolute historical format/settlement bound.
    private static final int[] TIER_INITIAL_CAPS={10000,25000,50000,MAX_BET};
    static int initialBetCap(CareModel c){return TIER_INITIAL_CAPS[Math.max(0,Math.min(3,c.tier))];}
    static String initialCapText(CareModel c){return String.format(Locale.US,"%,d",initialBetCap(c));}
    static int clampInitialBet(CareModel c,long desired,int unit){
        if(unit!=2&&unit!=100)throw new IllegalArgumentException("stake unit");
        int affordable=Math.max(0,Math.min(initialBetCap(c),c.coins));
        long value=Math.max(MIN_BET,Math.min(affordable,desired));
        // Under minimum wallet, show the minimum but canBet disables start.
        return (int)value/unit*unit;
    }
    boolean canBet(CareModel c,int bet){return mode==NONE&&pendingPayout==0&&bet>=MIN_BET&&bet<=initialBetCap(c)&&bet<=c.coins;}
    private boolean debit(CareModel c,int bet){
        if(bet<=0||bet>c.coins)return false;
        c.coins-=bet;return true;
    }
    private void credit(CareModel c,long gross){
        if(gross<0)throw new IllegalArgumentException();
        int room=Math.max(0,CareModel.MAX_TOKEN-c.coins);
        int amount=(int)Math.min(room,gross);
        c.coins+=amount;
        pendingPayout+=gross-amount;
    }
    long collect(CareModel c){
        long amount=Math.min(pendingPayout,Math.max(0,CareModel.MAX_TOKEN-c.coins));
        c.coins+=(int)amount;pendingPayout-=amount;return amount;
    }
    private static String money(long n){return String.format(Locale.US,"%,d Tokens",n);}
    static final class Bet {
        final String name;final int[] numbers;final int net;
        Bet(String name,int net,int...numbers){this.name=name;this.net=net;this.numbers=numbers;}
        boolean wins(int n){for(int x:numbers)if(n==x)return true;return false;}
    }
    static final String[] ROULETTE_TYPES={"单号","分注（相邻两数）","街注（三数）","角注（四数）","六线注","零区三数","头四数","红 / 黑","单 / 双","低 / 高","十二数","列注"};
    static final int[] RED={1,3,5,7,9,12,14,16,18,19,21,23,25,27,30,32,34,36};
    static boolean red(int n){for(int x:RED)if(x==n)return true;return false;}
    static int[] seq(int from,int count,int step){int[] a=new int[count];for(int i=0;i<count;i++)a[i]=from+i*step;return a;}
    static List<Bet> rouletteBets(int type){
        List<Bet> b=new ArrayList<>();
        switch(type){
            case 0:for(int i=0;i<37;i++)b.add(new Bet(""+i,35,i));break;
            case 1:
                for(int i=1;i<=3;i++)b.add(new Bet("0 / "+i,17,0,i));
                for(int i=1;i<=36;i++){
                    if(i%3!=0)b.add(new Bet(i+" / "+(i+1),17,i,i+1));
                    if(i<=33)b.add(new Bet(i+" / "+(i+3),17,i,i+3));
                }break;
            case 2:for(int i=1;i<=34;i+=3)b.add(new Bet(i+"–"+(i+2),11,seq(i,3,1)));break;
            case 3:for(int i=1;i<=32;i++)if(i%3!=0)b.add(new Bet(i+"/"+(i+1)+"/"+(i+3)+"/"+(i+4),8,i,i+1,i+3,i+4));break;
            case 4:for(int i=1;i<=31;i+=3)b.add(new Bet(i+"–"+(i+5),5,seq(i,6,1)));break;
            case 5:b.add(new Bet("0 / 1 / 2",11,0,1,2));b.add(new Bet("0 / 2 / 3",11,0,2,3));break;
            case 6:b.add(new Bet("0 / 1 / 2 / 3",8,0,1,2,3));break;
            case 7:int[] black=new int[18];int k=0;for(int i=1;i<=36;i++)if(!red(i))black[k++]=i;b.add(new Bet("红",1,RED.clone()));b.add(new Bet("黑",1,black));break;
            case 8:b.add(new Bet("单",1,seq(1,18,2)));b.add(new Bet("双",1,seq(2,18,2)));break;
            case 9:b.add(new Bet("1–18",1,seq(1,18,1)));b.add(new Bet("19–36",1,seq(19,18,1)));break;
            case 10:for(int i=1;i<=25;i+=12)b.add(new Bet(i+"–"+(i+11),2,seq(i,12,1)));break;
            case 11:for(int i=1;i<=3;i++)b.add(new Bet("第 "+i+" 列",2,seq(i,12,3)));break;
            default:break;
        }
        return b;
    }
    int roulette(CareModel c,int bet,int type,int index){
        List<Bet> list=rouletteBets(type);
        if(!canBet(c,bet)||index<0||index>=list.size())return -1;
        Bet choice=list.get(index);settlement=null;debit(c,bet);
        int n=rng.nextInt(37);long gross=choice.wins(n)?(long)bet*(choice.net+1):0;credit(c,gross);settled("roulette",bet,gross,null,n);
        result="轮盘停在 "+n+(n==0?" · 绿":red(n)?" · 红":" · 黑")+"。"+choice.name+" · "+net(gross-bet)+"（返还 "+money(gross)+"）";
        return n;
    }
    static final String[] DICE_TYPES={"大 / 小","单 / 双","任意围骰","指定围骰","指定对子","总点数","指定两数","单颗点数"};
    static final class DiceBet{
        final String name;final int type,v,w,net;
        DiceBet(String name,int type,int v,int w,int net){this.name=name;this.type=type;this.v=v;this.w=w;this.net=net;}
        int grossMultiple(int a,int b,int c){
            int[] counts=new int[7];counts[a]++;counts[b]++;counts[c]++;
            int sum=a+b+c;boolean triple=a==b&&b==c;boolean win=false;
            switch(type){
                case 0:win=!triple&&(v==0?sum>=11&&sum<=17:sum>=4&&sum<=10);break;
                case 1:win=!triple&&sum%2==v;break;
                case 2:win=triple;break;
                case 3:win=counts[v]==3;break;
                case 4:win=counts[v]>=2;break;
                case 5:win=sum==v;break;
                case 6:win=counts[v]>0&&counts[w]>0;break;
                case 7:return counts[v]==0?0:counts[v]+1;
                default:return 0;
            }
            return win?net+1:0;
        }
    }
    static List<DiceBet> diceBets(int type){
        List<DiceBet> b=new ArrayList<>();
        switch(type){
            case 0:b.add(new DiceBet("大（11–17）",0,0,0,1));b.add(new DiceBet("小（4–10）",0,1,0,1));break;
            case 1:b.add(new DiceBet("单",1,1,0,1));b.add(new DiceBet("双",1,0,0,1));break;
            case 2:b.add(new DiceBet("任意三同号",2,0,0,24));break;
            case 3:for(int i=1;i<=6;i++)b.add(new DiceBet("三个 "+i,3,i,0,150));break;
            case 4:for(int i=1;i<=6;i++)b.add(new DiceBet("至少两个 "+i,4,i,0,8));break;
            case 5:int[] pay={50,18,14,12,8,6,6,6,6,8,12,14,18,50};
                for(int i=4;i<=17;i++)b.add(new DiceBet("总和 "+i,5,i,0,pay[i-4]));break;
            case 6:for(int i=1;i<6;i++)for(int j=i+1;j<=6;j++)b.add(new DiceBet(i+" 与 "+j,6,i,j,5));break;
            case 7:for(int i=1;i<=6;i++)b.add(new DiceBet("出现 "+i,7,i,0,1));break;
            default:break;
        }
        return b;
    }
    int[] dice(CareModel c,int bet,int type,int index){
        List<DiceBet> list=diceBets(type);
        if(!canBet(c,bet)||index<0||index>=list.size())return null;
        settlement=null;debit(c,bet);int a=1+rng.nextInt(6),b=1+rng.nextInt(6),d=1+rng.nextInt(6);
        DiceBet choice=list.get(index);long gross=(long)bet*choice.grossMultiple(a,b,d);credit(c,gross);settled("sicbo",bet,gross,null,a,b,d);
        result="骰面 "+a+" · "+b+" · "+d+"（总和 "+(a+b+d)+"）。"+choice.name+" · "+net(gross-bet)+"（返还 "+money(gross)+"）";
        return new int[]{a,b,d};
    }
    static final String[] SYMBOLS={"樱桃","柠檬","铃铛","星星","钻石","数字七"};
    // All 16 stops per reel have equal weight. Symbols repeat as on a mechanical strip.
    static final int[] REEL={0,1,2,0,3,1,4,2,1,3,0,5,1,2,0,1};
    static final int[] SLOT_GROSS={14,8,30,40,100,150};
    static int slotGross(int a,int b,int c){
        if(a==b&&b==c)return SLOT_GROSS[a];
        if((a==0?1:0)+(b==0?1:0)+(c==0?1:0)==2)return 1;
        return 0;
    }
    int[] slot(CareModel c,int bet){
        if(!canBet(c,bet))return null;settlement=null;debit(c,bet);
        int a=REEL[rng.nextInt(REEL.length)],b=REEL[rng.nextInt(REEL.length)],d=REEL[rng.nextInt(REEL.length)];
        long gross=(long)bet*slotGross(a,b,d);credit(c,gross);settled("slots",bet,gross,a==5&&b==5&&d==5?"jackpot":null,a,b,d);
        result="【 "+SYMBOLS[a]+" | "+SYMBOLS[b]+" | "+SYMBOLS[d]+" 】"+net(gross-bet)+"（返还 "+money(gross)+"）";
        return new int[]{a,b,d};
    }
    private static String net(long n){return n>0?"赢 "+money(n):n<0?"输 "+money(-n):"持平";}
    static int rank(int card){return 2+card%13;}
    static int suit(int card){return card/13;}
    static String card(int card){String[] ranks={"2","3","4","5","6","7","8","9","10","J","Q","K","A"};return new String[]{"♠","♥","♣","♦"}[suit(card)]+ranks[rank(card)-2];}
    static String cards(List<Integer> cards){StringBuilder s=new StringBuilder();for(int c:cards){if(s.length()>0)s.append("    ");s.append(card(c));}return s.toString();}
    static int[] shuffled(Random r){
        int[] d=seq(0,52,1);for(int i=d.length-1;i>0;i--){int j=r.nextInt(i+1),v=d[i];d[i]=d[j];d[j]=v;}return d;
    }
    static final int BLACKJACK_DECKS=6;
    /** Standard six-deck shoe: every physical card independently shuffled once, no replacement within a round. */
    static int[] shuffledBlackjack(Random r){
        int[] d=new int[BLACKJACK_DECKS*52];for(int i=0;i<d.length;i++)d[i]=i%52;
        for(int i=d.length-1;i>0;i--){int j=r.nextInt(i+1),v=d[i];d[i]=d[j];d[j]=v;}return d;
    }
    static boolean bjSoft(List<Integer> hand){
        int total=0,aces=0;for(int c:hand){if(rank(c)==14){total++;aces++;}else total+=Math.min(10,rank(c));}
        return aces>0&&total+10<=21;
    }
    static final class Hand {
        final List<Integer> cards=new ArrayList<>();int bet;boolean stood,splitAce,fromSplit;
        Hand(int bet){this.bet=bet;}
        int value(){return bjValue(cards);}
        boolean natural(){return !fromSplit&&cards.size()==2&&value()==21;}
    }
    static int blackjackRank(int c){return rank(c)==14?11:Math.min(10,rank(c));}
    static int bjValue(List<Integer> hand){
        int total=0,aces=0;for(int c:hand){int r=rank(c);if(r==14){total+=11;aces++;}else total+=Math.min(10,r);}
        while(total>21&&aces-->0)total-=10;return total;
    }
    static final class Blackjack {
        int[] deck;int pos,active=0;final List<Integer> dealer=new ArrayList<>();final List<Hand> hands=new ArrayList<>();
        int draw(){if(pos>=deck.length)throw new IllegalStateException("牌靴用尽");return deck[pos++];}
        Hand current(){return hands.get(active);}
    }
    boolean startBlackjack(CareModel c,int bet){
        if(!canBet(c,bet)||bet%2!=0)return false;settlement=null;debit(c,bet);
        bj=new Blackjack();mode=BLACKJACK;bj.deck=shuffledBlackjack(rng);Hand h=new Hand(bet);bj.hands.add(h);
        h.cards.add(bj.draw());bj.dealer.add(bj.draw());h.cards.add(bj.draw());bj.dealer.add(bj.draw());
        result="已发牌。";
        if(h.natural()||bjValue(bj.dealer)==21)finishBlackjack(c);
        return true;
    }
    boolean canSplit(CareModel c){
        if(mode!=BLACKJACK||bj.hands.size()!=1)return false;Hand h=bj.current();
        return h.cards.size()==2&&blackjackRank(h.cards.get(0))==blackjackRank(h.cards.get(1))&&h.bet<=c.coins;
    }
    boolean canDouble(CareModel c){
        if(mode!=BLACKJACK)return false;Hand h=bj.current();return h.cards.size()==2&&!h.splitAce&&h.bet<=c.coins;
    }
    boolean hit(CareModel c){
        if(mode!=BLACKJACK)return false;Hand h=bj.current();h.cards.add(bj.draw());
        if(h.value()>=21){h.stood=true;advanceBlackjack(c);}return true;
    }
    boolean stand(CareModel c){
        if(mode!=BLACKJACK)return false;bj.current().stood=true;advanceBlackjack(c);return true;
    }
    boolean doubleDown(CareModel c){
        if(!canDouble(c))return false;Hand h=bj.current();debit(c,h.bet);h.bet*=2;h.cards.add(bj.draw());h.stood=true;advanceBlackjack(c);return true;
    }
    boolean split(CareModel c){
        if(!canSplit(c))return false;Hand first=bj.current(),second=new Hand(first.bet);debit(c,first.bet);
        int moved=first.cards.remove(1);second.cards.add(moved);first.fromSplit=second.fromSplit=true;
        // The table splits matching ranks; separate hands receive one new card each.
        first.splitAce=second.splitAce=rank(moved)==14;
        first.cards.add(bj.draw());second.cards.add(bj.draw());bj.hands.add(second);
        first.stood=first.splitAce||first.value()==21;second.stood=second.splitAce||second.value()==21;
        advanceBlackjack(c);return true;
    }
    private void advanceBlackjack(CareModel c){
        while(bj.active<bj.hands.size()&&bj.current().stood)bj.active++;
        if(bj.active>=bj.hands.size())finishBlackjack(c);
    }
    private void finishBlackjack(CareModel c){
        // Current six-deck game uses H17; an active saved legacy single-deck round keeps its original S17 rule.
        int dealer=bjValue(bj.dealer);boolean dealerNatural=bj.dealer.size()==2&&dealer==21;
        boolean need=false;for(Hand h:bj.hands)if(h.value()<=21&&!h.natural())need=true;
        if(need&&!dealerNatural)while(dealer<17||dealer==17&&bj.deck.length>52&&bjSoft(bj.dealer)){bj.dealer.add(bj.draw());dealer=bjValue(bj.dealer);}
        StringBuilder s=new StringBuilder("庄家 "+cards(bj.dealer)+"（"+dealer+(dealer>21?" 爆牌":"")+"）");
        long gross=0,invested=0;int i=1;
        for(Hand h:bj.hands){
            int v=h.value();long pay=v>21?0:dealerNatural?(h.natural()?h.bet:0):h.natural()?(long)h.bet*5/2:dealer>21||v>dealer?(long)h.bet*2:v==dealer?h.bet:0;
            invested+=h.bet;gross+=pay;
            s.append("\n手牌 ").append(i++).append("：").append(cards(h.cards)).append("（").append(v).append("）· ").append(net(pay-h.bet));
        }
        int[] totals=new int[bj.hands.size()+1];totals[0]=dealer;for(int k=0;k<bj.hands.size();k++)totals[k+1]=bj.hands.get(k).value();
        credit(c,gross);settled("blackjack",invested,gross,null,totals);result=s+"\n合计 "+net(gross-invested)+"（返还 "+money(gross)+"）";mode=NONE;bj=null;
    }
    // Hold'em evaluator: exact best of any five of the seven cards, tiebreakers included.
    static long scoreFive(int[] five){
        if(five.length!=5)throw new IllegalArgumentException();int[] rankCount=new int[15];boolean flush=true;int firstSuit=suit(five[0]);
        for(int card:five){rankCount[rank(card)]++;if(suit(card)!=firstSuit)flush=false;}
        int straight=0;for(int top=14;top>=6;top--){boolean yes=true;for(int i=0;i<5;i++)if(rankCount[top-i]==0){yes=false;break;}if(yes){straight=top;break;}}
        if(straight==0&&rankCount[14]>0&&rankCount[2]>0&&rankCount[3]>0&&rankCount[4]>0&&rankCount[5]>0)straight=5;
        int four=0,three=0;List<Integer> pair=new ArrayList<>(),singles=new ArrayList<>(),all=new ArrayList<>();
        for(int i=14;i>=2;i--){if(rankCount[i]==4)four=i;else if(rankCount[i]==3)three=i;else if(rankCount[i]==2)pair.add(i);else if(rankCount[i]==1)singles.add(i);for(int j=0;j<rankCount[i];j++)all.add(i);}
        if(flush&&straight>0)return encode(8,straight);
        if(four>0)return encode(7,four,singles.get(0));
        if(three>0&&!pair.isEmpty())return encode(6,three,pair.get(0));
        if(flush)return encode(5,listArray(all));
        if(straight>0)return encode(4,straight);
        if(three>0)return encode(3,three,singles.get(0),singles.get(1));
        if(pair.size()==2)return encode(2,pair.get(0),pair.get(1),singles.get(0));
        if(pair.size()==1)return encode(1,pair.get(0),singles.get(0),singles.get(1),singles.get(2));
        return encode(0,listArray(all));
    }
    private static long encode(int category,int... vals){long code=category;for(int i=0;i<5;i++)code=code*15+(i<vals.length?vals[i]:0);return code;}
    static int category(long score){for(int i=0;i<5;i++)score/=15;return (int)score;}
    static final String[] POKER_RANKS={"高牌","一对","两对","三条","顺子","同花","葫芦","四条","同花顺"};
    static int[] listArray(List<Integer> values){int[] v=new int[values.size()];for(int i=0;i<v.length;i++)v[i]=values.get(i);return v;}
    static long best(List<Integer> hole,List<Integer> board){
        int[] a=new int[hole.size()+board.size()];int p=0;for(int i:hole)a[p++]=i;for(int i:board)a[p++]=i;
        if(a.length<5||a.length>7)throw new IllegalArgumentException();
        long best=-1;
        for(int i=0;i<a.length-4;i++)for(int j=i+1;j<a.length-3;j++)for(int k=j+1;k<a.length-2;k++)for(int l=k+1;l<a.length-1;l++)for(int m=l+1;m<a.length;m++)
            best=Math.max(best,scoreFive(new int[]{a[i],a[j],a[k],a[l],a[m]}));
        return best;
    }
    static final int POKER_TIGHT=0,POKER_BALANCED=1,POKER_AGGRESSIVE=2,POKER_BLUFFY=3,POKER_STYLES=4;
    static final class Poker {
        int buyin,button,small,big,street,turn,pos,pot,current,minRaise,actionRevision;
        final int seats;
        final boolean multi;
        int opponentStyle=POKER_BALANCED;
        final int[] stack,commit,totalCommit,initialStack,style,actedAt;
        final boolean[] acted,folded;
        final List<Integer> player,opponent,board=new ArrayList<>();
        private final List<List<Integer>> holes=new ArrayList<>();
        int[] deck;String actions="";
        boolean finished,showdown;
        Poker(){this(2,false);}
        Poker(int seats){this(seats,true);}
        private Poker(int seats,boolean multi){
            if(seats<2||seats>9)throw new IllegalArgumentException("seat count");
            this.seats=seats;this.multi=multi;
            stack=new int[seats];commit=new int[seats];totalCommit=new int[seats];initialStack=new int[seats];style=new int[seats];actedAt=new int[seats];acted=new boolean[seats];folded=new boolean[seats];
            Arrays.fill(style,POKER_BALANCED);style[0]=-1;
            for(int i=0;i<seats;i++)holes.add(new ArrayList<>());
            player=holes.get(0);opponent=holes.get(1);
        }
        int draw(){return deck[pos++];}
        int toCall(int p){return Math.min(stack[p],Math.max(0,current-commit[p]));}
        int maxTo(int p){return multi?commit[p]+stack[p]:Math.min(commit[p]+stack[p],commit[1-p]+stack[1-p]);}
        int minTo(int p){return Math.min(maxTo(p),current+minRaise);}
        boolean canRaise(int p){
            if(!multi)return maxTo(p)>current&&stack[1-p]>0;
            if(finished||folded[p]||stack[p]==0||maxTo(p)<=current||acted[p]&&current-actedAt[p]<minRaise)return false;
            for(int i=0;i<seats;i++)if(i!=p&&!folded[i]&&stack[i]>0)return true;
            return false;
        }
        int next(int p){return (p+1)%seats;}
        int smallBlindSeat(){return seats==2?button:next(button);}
        int bigBlindSeat(){return next(smallBlindSeat());}
        String seatLabel(int p){return p==0?"你":"AI "+p;}
        String seatStatus(int p){return folded[p]?"folded":stack[p]==0?"all_in":p==turn?"acting":"waiting";}
        List<Integer> holeCards(int p){return p==0?Collections.unmodifiableList(player):Collections.emptyList();}
        List<Integer> privateHole(int p){return holes.get(p);}
        void log(String s){actions=actions.isEmpty()?s:actions+" · "+s;if(actions.length()>600)actions=actions.substring(actions.length()-550);}
        private void contribute(int p,int amount){
            if(amount<0||amount>stack[p])throw new IllegalArgumentException("contribution");
            stack[p]-=amount;commit[p]+=amount;totalCommit[p]+=amount;pot+=amount;
        }
        int live(){int n=0;for(boolean f:folded)if(!f)n++;return n;}
        /** Only live opponents' possible matching contributions count toward pot odds. */
        int contestablePot(int p){
            int cap=totalCommit[p]+toCall(p),n=0;
            for(int i=0;i<seats;i++)n+=Math.min(cap,totalCommit[i]);
            return n;
        }
        private int actionable(){int n=0;for(int i=0;i<seats;i++)if(!folded[i]&&stack[i]>0)n++;return n;}
        private boolean needsAction(int p){
            if(folded[p]||stack[p]==0)return false;
            if(actionable()==1)return commit[p]<current;
            return !acted[p]||commit[p]<current;
        }
        /** Pure deterministic table setup; production supplies independently shuffled deck and NPC styles. */
        void open(int[] chips,int dealer,int sb,int[] cards,int[] personalities){
            if(!multi||chips.length!=seats||personalities.length!=seats||dealer<0||dealer>=seats||sb<1||cards.length!=52)throw new IllegalArgumentException("table");
            for(int i=0;i<seats;i++)if(chips[i]<1||chips[i]>MAX_BET*2)throw new IllegalArgumentException("stack");
            buyin=chips[0];button=dealer;small=sb;big=sb*2;minRaise=big;deck=cards.clone();
            System.arraycopy(chips,0,stack,0,seats);System.arraycopy(chips,0,initialStack,0,seats);System.arraycopy(personalities,0,style,0,seats);opponentStyle=style[1];
            for(int round=0;round<2;round++)for(int offset=1;offset<=seats;offset++)holes.get((button+offset)%seats).add(draw());
            int s=smallBlindSeat(),b=bigBlindSeat();
            contribute(s,Math.min(stack[s],small));contribute(b,Math.min(stack[b],big));
            current=big;
            log(seatLabel(s)+" 小盲 "+small+" / "+seatLabel(b)+" 大盲 "+big);
            advance(b);
        }
        boolean step(int action,int raiseTo){
            if(!multi||finished||turn<0)return false;
            int p=turn;String who=seatLabel(p);
            if(action==FOLD){folded[p]=true;acted[p]=true;log(who+" 弃牌");}
            else if(action==CALL){int due=toCall(p);contribute(p,due);acted[p]=true;actedAt[p]=current;log(who+(due==0?" 过牌":" 跟注 "+due));}
            else if(action==RAISE){
                if(!canRaise(p)||raiseTo<minTo(p)||raiseTo>maxTo(p))return false;
                int increase=raiseTo-current;
                contribute(p,raiseTo-commit[p]);current=raiseTo;
                if(increase>=minRaise)minRaise=increase;
                acted[p]=true;actedAt[p]=current;log(who+" 加注至 "+raiseTo);
            }else return false;
            actionRevision++;advance(p);return true;
        }
        private void advance(int after){
            while(true){
                if(live()==1){finished=true;turn=-1;return;}
                if(actionable()==1){
                    int highest=0;
                    for(int i=0;i<seats;i++)if(!folded[i]&&stack[i]==0)highest=Math.max(highest,commit[i]);
                    current=highest;
                }
                for(int k=1;k<=seats;k++){int p=(after+k)%seats;if(needsAction(p)){turn=p;return;}}
                if(street==3){showdown=true;finished=true;turn=-1;return;}
                dealStreet(this);Arrays.fill(commit,0);Arrays.fill(acted,false);Arrays.fill(actedAt,0);current=0;minRaise=big;
                after=button;
            }
        }
    }
    static final class PokerPot {
        final int amount,cap;final int[] winners;
        PokerPot(int amount,int cap,int[] winners){this.amount=amount;this.cap=cap;this.winners=winners.clone();}
    }
    static final class PokerResult {
        final int seats,button,buyin,pot,playerGross;
        final int[] stack,contributions,awards,refunds,ranks;
        final boolean[] folded;
        final List<Integer> board;
        final List<PokerPot> pots;
        private final List<List<Integer>> holes=new ArrayList<>();
        PokerResult(Poker t){
            seats=t.seats;button=t.button;buyin=t.buyin;stack=t.stack.clone();contributions=t.totalCommit.clone();awards=new int[seats];refunds=new int[seats];ranks=new int[seats];folded=t.folded.clone();
            Arrays.fill(ranks,-1);board=Collections.unmodifiableList(new ArrayList<>(t.board));
            int highest=-1,second=-1,top=-1;
            for(int i=0;i<seats;i++){int q=contributions[i];if(q>highest){second=highest;highest=q;top=i;}else if(q>second)second=q;}
            if(highest>second&&second>=0){refunds[top]=highest-second;contributions[top]-=refunds[top];}
            int total=0;for(int n:contributions)total+=n;pot=total;
            long[] scores=new long[seats];Arrays.fill(scores,-1);
            for(int i=0;i<seats;i++){
                boolean reveal=t.showdown&&!folded[i];
                holes.add(i==0||reveal?Collections.unmodifiableList(new ArrayList<>(t.privateHole(i))):Collections.emptyList());
                if(reveal){scores[i]=best(t.privateHole(i),t.board);ranks[i]=category(scores[i]);}
            }
            int previous=0;List<PokerPot> layers=new ArrayList<>();
            while(true){
                int threshold=Integer.MAX_VALUE,count=0;
                for(int n:contributions)if(n>previous){threshold=Math.min(threshold,n);count++;}
                if(count==0)break;
                int amount=(threshold-previous)*count;previous=threshold;
                long high=-2;int winners=0;
                boolean[] won=new boolean[seats];
                for(int i=0;i<seats;i++)if(!folded[i]&&contributions[i]>=threshold){
                    if(scores[i]>high){high=scores[i];Arrays.fill(won,false);winners=0;}
                    if(scores[i]==high){won[i]=true;winners++;}
                }
                if(winners==0)throw new IllegalStateException("pot without eligible live player");
                int each=amount/winners,odd=amount%winners;int[] ws=new int[winners];int idx=0;
                for(int offset=1;offset<=seats;offset++){int i=(button+offset)%seats;if(won[i]){awards[i]+=each+(odd-->0?1:0);ws[idx++]=i;}}
                layers.add(new PokerPot(amount,threshold,ws));
            }
            pots=Collections.unmodifiableList(layers);playerGross=stack[0]+awards[0]+refunds[0];
        }
        String seatLabel(int p){return p==0?"你":"AI "+p;}
        List<Integer> holeCards(int p){return holes.get(p);}
    }
    boolean startPoker(CareModel c,int buyin){
        if(!canBet(c,buyin)||buyin<100||buyin%2!=0)return false;settlement=null;lastPokerResult=null;debit(c,buyin);
        Poker t=new Poker();poker=t;mode=POKER;t.buyin=buyin;t.button=nextButton;nextButton^=1;t.small=Math.max(1,buyin/100);t.big=t.small*2;
        t.deck=shuffled(rng);t.stack[0]=t.stack[1]=buyin;t.initialStack[0]=t.initialStack[1]=buyin;t.opponentStyle=opponentRng.nextInt(POKER_STYLES);t.style[1]=t.opponentStyle;
        // Dealer receives second card first round in heads-up; deal in round order.
        for(int i=0;i<2;i++){
            (t.button==0?t.opponent:t.player).add(t.draw());
            (t.button==0?t.player:t.opponent).add(t.draw());
        }
        pay(t,t.button,t.small);pay(t,1-t.button,t.big);t.current=t.big;t.minRaise=t.big;t.turn=t.button;
        t.log("小盲 "+t.small+" / 大盲 "+t.big);
        result="已发底牌。";cpuLoop(c);return true;
    }
    boolean startPoker(CareModel c,int buyin,int seats){
        if(seats<2||seats>9||!canBet(c,buyin)||buyin%2!=0)return false;
        settlement=null;lastPokerResult=null;debit(c,buyin);
        Poker t=new Poker(seats);poker=t;mode=POKER;multiUsed=true;
        int dealer=nextTableButton%seats;nextTableButton=(dealer+1)%seats;
        int[] chips=new int[seats],styles=new int[seats];chips[0]=buyin;styles[0]=-1;
        for(int i=1;i<seats;i++){
            // Independent local fictional NPC buy-ins: some short and deep stacks.
            chips[i]=buyin*(50+opponentRng.nextInt(101))/100;
            styles[i]=opponentRng.nextInt(POKER_STYLES);
        }
        t.open(chips,dealer,Math.max(1,buyin/100),shuffled(rng),styles);
        result="已发底牌。";multiLoop(c);return true;
    }
    private void multiLoop(CareModel c){
        int steps=0;
        while(mode==POKER){
            Poker t=poker;
            if(t.finished){finishMulti(c);return;}
            if(t.turn==0)return;
            if(++steps>10000)throw new IllegalStateException("multi table loop");
            int p=t.turn;
            PokerNpcPolicy.Choice choice=PokerNpcPolicy.chooseMulti(t.privateHole(p),t.board,t.live()-1,t.toCall(p),t.contestablePot(p),
                    t.stack[p],t.canRaise(p),t.current,t.minRaise,t.minTo(p),t.maxTo(p),t.style[p],opponentRng);
            if(!t.step(choice.action,choice.raiseTo)&&!t.step(CALL,0))throw new IllegalStateException("invalid NPC action");
        }
    }
    private void finishMulti(CareModel c){
        Poker t=poker;PokerResult summary=new PokerResult(t);lastPokerResult=summary;
        int gross=summary.playerGross;credit(c,gross);
        boolean userFolded=t.folded[0];
        if(t.showdown&&!userFolded)settled("holdem",t.buyin,gross,null,summary.ranks[0]);
        else settled("holdem",t.buyin,gross,userFolded?"fold":null);
        StringBuilder s=new StringBuilder(t.actions).append("\n公共牌：").append(cards(t.board));
        for(int p=0;p<t.seats;p++){
            s.append("\n").append(t.seatLabel(p)).append(t.folded[p]?" · 弃牌":"");
            if(summary.ranks[p]>=0)s.append(" ").append(cards(summary.holeCards(p))).append("（").append(POKER_RANKS[summary.ranks[p]]).append("）");
            s.append(" · 投入 ").append(summary.contributions[p]).append(" · 底池分得 ").append(summary.awards[p]);
            if(summary.refunds[p]>0)s.append(" · 未跟注退回 ").append(summary.refunds[p]);
        }
        result=s+"\n合计 "+net(gross-t.buyin)+"（返还 "+money(gross)+"）";mode=NONE;poker=null;
    }
    private static void pay(Poker t,int p,int amount){
        if(amount<0||amount>t.stack[p])throw new IllegalArgumentException();
        t.stack[p]-=amount;t.commit[p]+=amount;t.totalCommit[p]+=amount;t.pot+=amount;
    }
    static final int CALL=0,FOLD=1,RAISE=2;
    boolean pokerAction(CareModel c,Poker expected,int expectedRevision,int action,int raiseTo){
        if(expected==null||poker!=expected||expected.actionRevision!=expectedRevision)return false;
        return pokerAction(c,action,raiseTo);
    }
    boolean pokerAction(CareModel c,int action,int raiseTo){
        if(mode!=POKER||poker.turn!=0)return false;
        if(poker.multi){if(!poker.step(action,raiseTo))return false;multiLoop(c);return true;}
        Poker old=poker;if(!action(c,0,action,raiseTo))return false;old.actionRevision++;
        cpuLoop(c);return true;
    }
    private boolean action(CareModel c,int p,int action,int raiseTo){
        Poker t=poker;if(t==null||t.turn!=p)return false;
        String who=p==0?"你":"AI";
        if(action==FOLD){t.log(who+" 弃牌");finishPoker(c,1-p,false);return true;}
        if(action==CALL){int due=t.toCall(p);pay(t,p,due);t.acted[p]=true;t.log(who+(due==0?" 过牌":" 跟注 "+due));}
        else if(action==RAISE){
            if(!t.canRaise(p)||raiseTo<t.minTo(p)||raiseTo>t.maxTo(p)||raiseTo<=t.current)return false;
            int increase=raiseTo-t.current;pay(t,p,raiseTo-t.commit[p]);if(increase>=t.minRaise)t.minRaise=increase;t.current=raiseTo;
            t.acted[p]=true;t.acted[1-p]=false;t.log(who+" 加注至 "+raiseTo);
        }else return false;
        if(t.commit[0]==t.commit[1]&&(t.acted[0]&&t.acted[1]||t.stack[0]==0||t.stack[1]==0)){
            if(t.stack[0]==0||t.stack[1]==0){while(t.board.size()<5)dealStreet(t);finishPoker(c,-1,true);}
            else if(t.street==3)finishPoker(c,-1,true);
            else{dealStreet(t);t.current=0;t.minRaise=t.big;t.commit[0]=t.commit[1]=0;t.acted[0]=t.acted[1]=false;t.turn=1-t.button;}
        }else t.turn=1-p;
        return true;
    }
    private static void dealStreet(Poker t){
        t.draw();int count=t.board.isEmpty()?3:1;for(int i=0;i<count;i++)t.board.add(t.draw());t.street++;t.log(new String[]{"","翻牌","转牌","河牌"}[t.street]);
    }
    private void cpuLoop(CareModel c){
        int steps=0;
        while(mode==POKER&&poker.turn==1){
            if(++steps>20)throw new IllegalStateException("AI turn loop");
            Poker t=poker;int due=t.toCall(1);
            // Only its own hand, visible board and legal public betting state cross the policy boundary.
            PokerNpcPolicy.Choice choice=PokerNpcPolicy.choose(t.opponent,t.board,due,t.pot,t.stack[1],t.canRaise(1),
                    t.current,t.minRaise,t.minTo(1),t.maxTo(1),t.opponentStyle,opponentRng);
            if(choice.action==FOLD){action(c,1,FOLD,0);return;}
            if(choice.action==RAISE&&action(c,1,RAISE,choice.raiseTo))continue;
            action(c,1,CALL,0);
        }
    }
    private void finishPoker(CareModel c,int winner,boolean showdown){
        Poker t=poker;String ranks="";
        // No side pots: the effective-stack cap prevents unmatched raises; if a
        // blind/action leaves excess, return it to its owner before awarding pot.
        if(t.commit[0]!=t.commit[1]&&showdown){
            int p=t.commit[0]>t.commit[1]?0:1,extra=Math.abs(t.commit[0]-t.commit[1]);t.stack[p]+=extra;t.pot-=extra;
        }
        if(showdown){
            long a=best(t.player,t.board),b=best(t.opponent,t.board);
            winner=a>b?0:b>a?1:-1;
            ranks="\n你的牌型："+POKER_RANKS[category(a)]+" · AI "+cards(t.opponent)+"（"+POKER_RANKS[category(b)]+"）";
        }
        int share=winner==0?t.pot:winner==1?0:t.pot/2+(t.pot%2!=0&&t.button==1?1:0);
        long gross=(long)t.stack[0]+share;credit(c,gross);
        // Only public showdown category is included; no hidden cards or deck.
        if(showdown)settled("holdem",t.buyin,gross,null,category(best(t.player,t.board)));
        else settled("holdem",t.buyin,gross,winner==1?"fold":null);
        result=t.actions+"\n公共牌："+cards(t.board)+ranks+"\n"+(winner==-1?"平局分池":winner==0?"你获得底池":"AI 获得底池")+" · "+net(gross-t.buyin)+"（返还 "+money(gross)+"）";
        mode=NONE;poker=null;
    }
    private static void writeMulti(DataOutputStream out,Poker t)throws IOException{
        ints(out,t.deck);
        ints(out,new int[]{t.seats,t.buyin,t.button,t.small,t.big,t.street,t.turn,t.pos,t.pot,t.current,t.minRaise,t.actionRevision});
        ints(out,t.stack);ints(out,t.commit);ints(out,t.totalCommit);ints(out,t.initialStack);ints(out,t.style);ints(out,t.actedAt);
        for(int p=0;p<t.seats;p++){out.writeBoolean(t.acted[p]);out.writeBoolean(t.folded[p]);ints(out,listArray(t.privateHole(p)));}
        ints(out,listArray(t.board));out.writeUTF(t.actions);
    }
    private static void readArray(DataInputStream in,int[] dst)throws IOException{
        int[] v=ints(in,dst.length);if(v.length!=dst.length)throw new IOException("table array");System.arraycopy(v,0,dst,0,dst.length);
    }
    private static Poker readMulti(DataInputStream in)throws IOException{
        int[] deck=readDeck(in),v=ints(in,12);
        if(v.length!=12||v[0]<2||v[0]>9)throw new IOException("table size");
        Poker t=new Poker(v[0]);t.deck=deck;t.buyin=v[1];t.button=v[2];t.small=v[3];t.big=v[4];t.street=v[5];t.turn=v[6];t.pos=v[7];t.pot=v[8];t.current=v[9];t.minRaise=v[10];t.actionRevision=v[11];
        readArray(in,t.stack);readArray(in,t.commit);readArray(in,t.totalCommit);readArray(in,t.initialStack);readArray(in,t.style);readArray(in,t.actedAt);
        for(int p=0;p<t.seats;p++){t.acted[p]=in.readBoolean();t.folded[p]=in.readBoolean();readCards(in,t.privateHole(p),2);}
        readCards(in,t.board,5);t.actions=in.readUTF();
        if(t.buyin<MIN_BET||t.buyin>MAX_BET||t.buyin%2!=0||t.button<0||t.button>=t.seats||t.small!=Math.max(1,t.buyin/100)||t.big!=2*t.small||
                t.street<0||t.street>3||t.turn!=0||t.pos!=2*t.seats+(t.street==0?0:t.street+2+t.street)||
                t.actionRevision<0||t.actionRevision>10000||t.current<0||t.current>MAX_BET*2||t.minRaise<t.big||t.minRaise>MAX_BET*2||t.board.size()!=(t.street==0?0:t.street+2)||t.actions.length()>600||
                t.initialStack[0]!=t.buyin||t.style[0]!=-1||t.folded[0]||t.live()<2||!t.needsAction(0))throw new IOException("table state");
        int sum=0,largest=0;
        for(int p=0;p<t.seats;p++){
            if(t.initialStack[p]<1||t.initialStack[p]>MAX_BET*2||t.stack[p]<0||t.totalCommit[p]<0||t.stack[p]+t.totalCommit[p]!=t.initialStack[p]||
                    t.commit[p]<0||t.commit[p]>t.totalCommit[p]||t.actedAt[p]<0||t.actedAt[p]>MAX_BET*2||
                    p>0&&(t.style[p]<0||t.style[p]>=POKER_STYLES)||t.privateHole(p).size()!=2)throw new IOException("table seat");
            sum+=t.totalCommit[p];largest=Math.max(largest,t.commit[p]);
        }
        if(sum!=t.pot||t.current>Math.max(t.big,largest))throw new IOException("table pot");
        // Cards must agree with actual deal order and burns; a malicious deck prefix cannot
        // introduce duplicate exposed cards or move an unexposed card into a hand.
        int k=0;
        for(int round=0;round<2;round++)for(int offset=1;offset<=t.seats;offset++)if(t.privateHole((t.button+offset)%t.seats).get(round)!=deck[k++])throw new IOException("table hole");
        int boardIndex=0;
        for(int street=1;street<=t.street;street++){
            k++;int count=street==1?3:1;
            for(int i=0;i<count;i++)if(t.board.get(boardIndex++)!=deck[k++])throw new IOException("table board");
        }
        if(k!=t.pos)throw new IOException("table deck cursor");
        t.opponentStyle=t.style[1];return t;
    }
    String save(){
        try {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
            int version=multiUsed?4:3;out.writeInt(version);out.writeInt(mode);out.writeInt(nextButton);out.writeLong(pendingPayout);out.writeUTF(result);if(version==4)out.writeInt(nextTableButton);
            if(mode==BLACKJACK){
                ints(out,bj.deck);out.writeInt(bj.pos);out.writeInt(bj.active);ints(out,listArray(bj.dealer));out.writeInt(bj.hands.size());
                for(Hand h:bj.hands){out.writeInt(h.bet);out.writeBoolean(h.stood);out.writeBoolean(h.splitAce);out.writeBoolean(h.fromSplit);ints(out,listArray(h.cards));}
            }else if(mode==POKER){
                Poker t=poker;if(version==4)out.writeBoolean(t.multi);if(t.multi)writeMulti(out,t);else{ints(out,t.deck);ints(out,new int[]{t.buyin,t.button,t.small,t.big,t.street,t.turn,t.pos,t.pot,t.current,t.minRaise});ints(out,t.stack);ints(out,t.commit);out.writeBoolean(t.acted[0]);out.writeBoolean(t.acted[1]);ints(out,listArray(t.player));ints(out,listArray(t.opponent));ints(out,listArray(t.board));out.writeUTF(t.actions);out.writeInt(t.opponentStyle);}
            }
            out.close();return java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    private static void ints(DataOutputStream out,int[] a)throws IOException{out.writeInt(a.length);for(int i:a)out.writeInt(i);}
    private static int[] ints(DataInputStream in,int max)throws IOException{int len=in.readInt();if(len<0||len>max)throw new IOException("length");int[] a=new int[len];for(int i=0;i<len;i++)a[i]=in.readInt();return a;}
    private static void readCards(DataInputStream in,List<Integer> dst,int max)throws IOException{for(int i:ints(in,max)){if(i<0||i>=52)throw new IOException("card");dst.add(i);}}
    private static int[] readDeck(DataInputStream in)throws IOException{
        int[] deck=ints(in,52);if(deck.length!=52)throw new IOException("deck");boolean[] seen=new boolean[52];
        for(int card:deck){if(card<0||card>=52||seen[card])throw new IOException("card");seen[card]=true;}return deck;
    }
    private static int[] readBlackjackDeck(DataInputStream in)throws IOException{
        int[] deck=ints(in,BLACKJACK_DECKS*52);
        if(deck.length!=52&&deck.length!=BLACKJACK_DECKS*52)throw new IOException("bj shoe");
        int[] counts=new int[52];int copies=deck.length/52;
        for(int card:deck)if(card<0||card>=52||++counts[card]>copies)throw new IOException("bj card");
        return deck;
    }
    void restore(String data){
        settlement=null;lastPokerResult=null;mode=NONE;bj=null;poker=null;nextButton=0;nextTableButton=0;multiUsed=false;pendingPayout=0;result="";
        if(data==null||data.isEmpty()||data.length()>12000)return;
        try{
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(java.util.Base64.getDecoder().decode(data)));
            int version=in.readInt();if(version!=2&&version!=3&&version!=4)throw new IOException("version");
            int m=in.readInt(),button=in.readInt();long pending=in.readLong();String text=in.readUTF();int tableButton=version==4?in.readInt():0;
            if(tableButton<0||tableButton>8||m<0||m>2||button<0||button>1||pending<0||pending>20000000||text.length()>2500)throw new IOException("state");
            Blackjack b=null;Poker t=null;
            if(m==BLACKJACK){
                b=new Blackjack();b.deck=readBlackjackDeck(in);b.pos=in.readInt();b.active=in.readInt();readCards(in,b.dealer,24);int n=in.readInt();
                if(n<1||n>2||b.active<0||b.active>=n||b.pos<4||b.pos>b.deck.length||b.dealer.size()!=2)throw new IOException("bj");
                int sum=b.dealer.size();int[] dealt=new int[52];for(int card:b.dealer)dealt[card]++;
                for(int i=0;i<n;i++){
                    int bet=in.readInt();if(bet<MIN_BET||bet>MAX_BET*2)throw new IOException("stake");
                    Hand h=new Hand(bet);h.stood=in.readBoolean();h.splitAce=in.readBoolean();h.fromSplit=in.readBoolean();readCards(in,h.cards,24);
                    if(h.cards.size()<2)throw new IOException("hand");sum+=h.cards.size();for(int card:h.cards)dealt[card]++;b.hands.add(h);
                }
                if(sum!=b.pos||b.current().stood)throw new IOException("bj dealt");
                for(int i=0;i<b.pos;i++)dealt[b.deck[i]]--;
                for(int count:dealt)if(count!=0)throw new IOException("bj deal");
            }else if(m==POKER){
                if(version==4&&in.readBoolean())t=readMulti(in);else{
                t=new Poker();t.deck=readDeck(in);int[] vals=ints(in,10);if(vals.length!=10)throw new IOException("poker");
                t.buyin=vals[0];t.button=vals[1];t.small=vals[2];t.big=vals[3];t.street=vals[4];t.turn=vals[5];t.pos=vals[6];t.pot=vals[7];t.current=vals[8];t.minRaise=vals[9];
                int[] stacks=ints(in,2),commits=ints(in,2);if(stacks.length!=2||commits.length!=2)throw new IOException("stacks");
                System.arraycopy(stacks,0,t.stack,0,2);System.arraycopy(commits,0,t.commit,0,2);
                t.acted[0]=in.readBoolean();t.acted[1]=in.readBoolean();readCards(in,t.player,2);readCards(in,t.opponent,2);readCards(in,t.board,5);t.actions=in.readUTF();
                t.opponentStyle=version>=3?in.readInt():POKER_BALANCED;if(t.opponentStyle<0||t.opponentStyle>=POKER_STYLES)throw new IOException("poker style");
                if(t.buyin<MIN_BET||t.buyin>MAX_BET||t.button<0||t.button>1||t.small<1||t.big!=t.small*2||t.street<0||t.street>3||t.turn!=0||t.pos<4||t.pos>12||t.pot<0||t.current<0||t.minRaise<t.big||t.stack[0]<0||t.stack[1]<0||t.commit[0]<0||t.commit[1]<0||t.commit[0]+t.commit[1]>t.pot||t.stack[0]+t.stack[1]+t.pot!=2*t.buyin||t.player.size()!=2||t.opponent.size()!=2||t.board.size()!=(t.street==0?0:t.street+2)||t.actions.length()>600)throw new IOException("poker state");
                Set<Integer> dealt=new HashSet<>(t.player);dealt.addAll(t.opponent);dealt.addAll(t.board);
                if(dealt.size()!=4+t.board.size())throw new IOException("duplicate");
                for(int card:dealt){boolean ok=false;for(int i=0;i<t.pos;i++)if(t.deck[i]==card)ok=true;if(!ok)throw new IOException("poker deal");}
                for(int p=0;p<2;p++){t.initialStack[p]=t.buyin;t.totalCommit[p]=t.buyin-t.stack[p];}t.style[1]=t.opponentStyle;
                }
            }
            if(in.available()!=0)throw new IOException("end");
            mode=m;nextButton=button;nextTableButton=tableButton;multiUsed=version==4;pendingPayout=pending;result=text;bj=b;poker=t;
        }catch(Exception ignored){mode=NONE;bj=null;poker=null;nextButton=0;nextTableButton=0;multiUsed=false;pendingPayout=0;result="上一局存档不完整，已停止恢复。";}
    }
}
