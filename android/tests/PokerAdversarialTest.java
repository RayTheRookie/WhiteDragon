package com.peachice.whitedragon;

import java.io.*;
import java.util.*;

/** Entirely synthetic local-game test wallets and deck fixtures. */
public final class PokerAdversarialTest {
    static int assertions;
    static void check(boolean ok,String why){assertions++;if(!ok)throw new AssertionError(why);}
    static CareModel wallet(){CareModel c=new CareModel();c.coins=200000;c.tier=3;return c;}
    static int sum(int[] a){int s=0;for(int n:a)s+=n;return s;}
    static int[] seq(int n){int[] a=new int[n];for(int i=0;i<n;i++)a[i]=i;return a;}
    static int card(int rank,int suit){return suit*13+rank-2;}
    static List<Integer> cards(int...values){List<Integer> a=new ArrayList<>();for(int n:values)a.add(n);return a;}
    static void ints(DataOutputStream out,int...values)throws IOException{
        out.writeInt(values.length);for(int n:values)out.writeInt(n);
    }
    // Independent golden serializer matching the *old* v2/v3 field order rather
    // than asking the production writer to manufacture a new format fixture.
    static String legacy(int version,boolean flop,boolean duplicate)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        out.writeInt(version);out.writeInt(CasinoModel.POKER);out.writeInt(1);
        out.writeLong(0);out.writeUTF("legacy fixture");
        int[] deck=seq(52);if(duplicate)deck[51]=deck[0];ints(out,deck);
        if(flop){
            ints(out,1000,1,10,20,1,0,8,40,0,20);
            ints(out,980,980);ints(out,0,0);out.writeBoolean(false);out.writeBoolean(false);
            ints(out,0,2);ints(out,1,3);ints(out,5,6,7);
        }else{
            ints(out,1000,0,10,20,0,0,4,30,20,20);
            ints(out,990,980);ints(out,10,20);out.writeBoolean(false);out.writeBoolean(false);
            ints(out,1,3);ints(out,0,2);ints(out);
        }
        out.writeUTF("legacy synthetic log");if(version>=3)out.writeInt(CasinoModel.POKER_TIGHT);
        out.close();return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
    static void legacyCases()throws Exception{
        for(int version:new int[]{2,3})for(boolean flop:new boolean[]{false,true}){
            CareModel c=wallet();c.coins-=1000;
            CasinoModel m=new CasinoModel(new Random(71),new Random(72));
            m.restore(legacy(version,flop,false));check(m.mode()==CasinoModel.POKER,"legacy mode "+version+"/"+flop);
            CasinoModel.Poker p=m.poker();
            check(p.seats==2&&p.street==(flop?1:0)&&p.turn==0,"legacy seats/street/turn");
            check(p.pot==(flop?40:30)&&Arrays.equals(p.deck,seq(52)),"legacy escrow/shuffled deck");
            check(Arrays.equals(p.stack,flop?new int[]{980,980}:new int[]{990,980}),"legacy exact stacks");
            check(sum(p.totalCommit)==p.pot,"legacy lifetime commitment migration");
            check(c.coins==199000&&m.consumeSettlement()==null,"legacy resume no debit/no event");
            check(m.pokerAction(c,CasinoModel.FOLD,0)&&m.mode()==CasinoModel.NONE,"legacy fold once");
            check(c.coins==(flop?199980:199990),"legacy exact refund");
            CasinoModel.Settlement s=m.consumeSettlement();
            check(s!=null&&s.spent==1000&&s.received==(flop?980:990)&&s.publicNumbers.length==0,"legacy exact private fold receipt");
            check(m.consumeSettlement()==null&&!m.pokerAction(c,CasinoModel.CALL,0),"legacy stale call rejected");
            int after=c.coins;
            CasinoModel next=new CasinoModel(new Random(1),new Random(2));next.restore(m.save());
            check(next.mode()==CasinoModel.NONE&&next.consumeSettlement()==null&&c.coins==after,"finished legacy no replay");
        }
        CasinoModel m=new CasinoModel(new Random(71),new Random(72));m.restore(legacy(3,false,true));
        check(m.mode()==CasinoModel.NONE&&m.pendingPayout()==0&&m.consumeSettlement()==null,"legacy duplicate deck rejected");
    }
    // Settlement reference uses distinct commitment ceilings; order of eligible
    // tied seats is clockwise starting immediately after the dealer button.
    static final class Oracle {
        final long[] award,refund;
        Oracle(int[] contributions,boolean[] folded,long[] rank,int button){
            int n=contributions.length;award=new long[n];refund=new long[n];
            TreeSet<Integer> limits=new TreeSet<>();for(int x:contributions)if(x>0)limits.add(x);
            int last=0;
            for(int level:limits){
                ArrayList<Integer> eligible=new ArrayList<>();
                int contributed=0,only=-1;long best=Long.MIN_VALUE;
                for(int i=0;i<n;i++)if(contributions[i]>=level){
                    contributed++;only=i;
                    if(!folded[i]){
                        if(rank[i]>best){best=rank[i];eligible.clear();}
                        if(rank[i]==best)eligible.add(i);
                    }
                }
                long tranche=(long)(level-last)*contributed;last=level;
                if(contributed==1){refund[only]+=tranche;continue;}
                check(!eligible.isEmpty(),"oracle legal fixture: no dead-only side pot");
                long share=tranche/eligible.size(),left=tranche%eligible.size();
                for(int i:eligible)award[i]+=share;
                for(int step=1;step<=n&&left>0;step++){
                    int i=(button+step)%n;if(eligible.contains(i)){award[i]++;left--;}
                }
                check(left==0,"oracle remainder exhausted");
            }
        }
    }
    static void oracleExamples(){
        Oracle a=new Oracle(new int[]{100,300,500,500},new boolean[]{false,false,false,true},new long[]{30,20,10,100},0);
        check(Arrays.equals(a.award,new long[]{400,600,400,0}),"oracle three tranches, folded strongest ignored");
        a=new Oracle(new int[]{100,200,350},new boolean[3],new long[]{30,20,10},0);
        check(Arrays.equals(a.award,new long[]{300,200,0})&&Arrays.equals(a.refund,new long[]{0,0,150}),"oracle extra returned");
        a=new Oracle(new int[]{101,101,101,101,101},new boolean[]{false,false,true,true,true},new long[]{8,8,99,99,99},0);
        check(Arrays.equals(a.award,new long[]{252,253,0,0,0}),"oracle odd clockwise not first array index");
    }
    static void activeInvariant(CasinoModel.Poker p,int n,int buyin){
        check(p.seats==n&&p.turn==0&&p.button>=0&&p.button<n,"active table position/user turn");
        check(p.stack.length==n&&p.commit.length==n&&p.totalCommit.length==n&&p.folded.length==n,"per seat array lengths");
        check(sum(p.stack)+p.pot==sum(p.initialStack)&&sum(p.totalCommit)==p.pot&&p.initialStack[0]==buyin,"table/escrow chip conservation");
        check(p.street>=0&&p.street<=3&&p.board.size()==(p.street==0?0:p.street+2),"public board street count");
        check(p.pos==2*n+(p.street==0?0:p.board.size()+p.street),"deck position includes burns");
        check(!p.folded[0]&&p.stack[0]>0,"user turn active");
        for(int i=0;i<n;i++)check(p.stack[i]>=0&&p.commit[i]>=0&&p.totalCommit[i]>=p.commit[i]&&p.stack[i]+p.totalCommit[i]==p.initialStack[i],"nonnegative stack and lifetime contribution");
        check(p.player.size()==2&&new HashSet<>(p.player).size()==2,"two distinct user cards");
        for(int i=0;i<n;i++)check(i==0?p.holeCards(i).equals(p.player):p.holeCards(i).isEmpty(),"active view hides NPC hole cards");
        Set<Integer> visible=new HashSet<>(p.player);visible.addAll(p.board);
        check(visible.size()==2+p.board.size(),"no repeated user/board card");
        check(p.smallBlindSeat()!=p.bigBlindSeat(),"distinct blinds");
        check(p.smallBlindSeat()==(n==2?p.button:(p.button+1)%n),"SB position");
        check(p.bigBlindSeat()==(p.smallBlindSeat()+1)%n,"BB position");
    }
    static void sameState(CasinoModel.Poker a,CasinoModel.Poker b){
        check(a.seats==b.seats&&a.button==b.button&&a.turn==b.turn&&a.street==b.street&&a.pot==b.pot&&a.pos==b.pos&&a.current==b.current&&a.minRaise==b.minRaise,"restored table and betting price");
        check(Arrays.equals(a.deck,b.deck)&&Arrays.equals(a.stack,b.stack)&&Arrays.equals(a.commit,b.commit)&&Arrays.equals(a.totalCommit,b.totalCommit)&&Arrays.equals(a.initialStack,b.initialStack),"restored deck and escrow arrays");
        check(Arrays.equals(a.folded,b.folded)&&Arrays.equals(a.acted,b.acted)&&Arrays.equals(a.actedAt,b.actedAt)&&Arrays.equals(a.style,b.style),"restored fold/action/styles");
        check(a.board.equals(b.board)&&a.player.equals(b.player),"restored visible cards");
        for(int i=0;i<a.seats;i++)check(a.toCall(i)==b.toCall(i)&&a.canRaise(i)==b.canRaise(i)&&a.minTo(i)==b.minTo(i)&&a.maxTo(i)==b.maxTo(i),"restored legal rights "+i);
    }
    static void randomHands(){
        Random input=new Random(4614);int rounds=0,actions=0,terminal=0;
        for(int n=2;n<=9;n++)for(int seed=0;seed<100;seed++){
            CareModel c=wallet();CasinoModel m=new CasinoModel(new Random(seed*157L+n),new Random(seed*373L+n));
            int initial=c.coins,buyin=1000;
            check(!m.startPoker(c,buyin,1)&&!m.startPoker(c,buyin,10)&&c.coins==initial,"invalid seat counts rejected");
            check(!m.startPoker(c,99,n)&&!m.startPoker(c,buyin+1,n)&&c.coins==initial,"invalid buy-in rejected");
            check(m.startPoker(c,buyin,n),"valid table seats "+n);
            rounds++;
            for(int turn=0;m.mode()==CasinoModel.POKER;turn++){
                check(turn<90,"bounded hand "+n+"/"+seed);
                CasinoModel.Poker p=m.poker();activeInvariant(p,n,buyin);
                check(c.coins==initial-buyin,"one user escrow");
                String before=m.save();
                check(!m.startPoker(c,buyin,n)&&!m.pokerAction(c,-100,0)&&!m.pokerAction(c,CasinoModel.RAISE,-1)
                        &&!m.pokerAction(c,CasinoModel.RAISE,Integer.MAX_VALUE),"invalid action/new table rejected");
                check(before.equals(m.save())&&c.coins==initial-buyin,"rejected action preserves exact state");
                // Simulate arbitrary exit/reopen before each action, no timing or
                // persistence side effects, and do not consume wallet again.
                CasinoModel next=new CasinoModel(new Random(seed+turn+7),new Random(seed+turn+9));
                next.restore(before);check(next.mode()==CasinoModel.POKER&&next.consumeSettlement()==null,"resume active, no settlement replay");
                sameState(p,next.poker());m=next;p=m.poker();
                int roll=input.nextInt(12);
                if(p.canRaise(0)&&roll<=4){
                    int min=p.minTo(0),max=p.maxTo(0);
                    check(min<=max&&min>p.current,"valid raise interval");
                    int raise=min+input.nextInt(max-min+1);
                    check(m.pokerAction(c,CasinoModel.RAISE,raise),"legal raise accepted");
                }else if(roll==11)check(m.pokerAction(c,CasinoModel.FOLD,0),"legal fold accepted");
                else check(m.pokerAction(c,CasinoModel.CALL,0),"legal check/call accepted");
                actions++;
            }
            check(m.mode()==CasinoModel.NONE&&c.coins>=initial-buyin&&c.coins<=initial+(n-1)*buyin*3/2,"terminal net bounded");
            CasinoModel.Settlement result=m.consumeSettlement();
            check(result!=null&&"holdem".equals(result.game)&&result.spent==buyin&&result.received==c.coins-initial+buyin,"single public settlement exact gross");
            check(result.publicNumbers.length<=1,"no hidden cards in event");
            if(result.publicNumbers.length==1)check(result.publicNumbers[0]>=0&&result.publicNumbers[0]<=8,"only public hand rank category");
            CasinoModel.PokerResult receipt=m.lastPokerResult();
            check(receipt!=null&&receipt.seats==n&&receipt.playerGross==result.received,"exact table result gross");
            for(int i=1;i<n;i++)if(receipt.folded[i])check(receipt.holeCards(i).isEmpty(),"folded NPC stays hidden");
            matchOracle(receipt);
            int balance=c.coins;String done=m.save();
            check(m.consumeSettlement()==null&&!m.pokerAction(c,CasinoModel.CALL,0)&&!m.pokerAction(c,CasinoModel.RAISE,100),"stale action rejected after settlement");
            check(balance==c.coins&&done.equals(m.save()),"stale action no credit or mutation");
            terminal++;
        }
        check(rounds==800&&terminal==800&&actions>300,"full 2..9 seats fixture coverage");
        System.out.println("PASS "+rounds+" seeded 2..9-seat hands, "+actions+" valid user steps with repeat restore/invalid action/escrow audits.");
    }
    // Scripted fixture uses a full legal permutation, with two cards dealt
    // clockwise left of dealer, then the three burn slots and five board cards.
    static int[] deck(int button,int[][] holes){
        int n=holes.length;int[] out=new int[52];boolean[] used=new boolean[52];int at=0;
        for(int round=0;round<2;round++)for(int i=1;i<=n;i++){
            int v=holes[(button+i)%n][round];check(!used[v],"script duplicate card");used[v]=true;out[at++]=v;
        }
        int[] board={card(2,0),card(4,1),card(6,2),card(8,3),card(9,0)};
        for(int v:board){check(!used[v],"script board duplicate");used[v]=true;}
        int b=0;
        for(int street=0;street<3;street++){
            int junk=0;while(used[junk])junk++;
            used[junk]=true;out[at++]=junk;
            int count=street==0?3:1;
            while(count-->0)out[at++]=board[b++];
        }
        for(int v=0;v<52;v++)if(!used[v])out[at++]=v;
        Set<Integer> all=new HashSet<>();for(int v:out)all.add(v);
        check(at==52&&all.size()==52,"script full deck");
        return out;
    }
    static int[][] pairs(int n){
        int[][] holes=new int[n][2];
        // The first two high pairs and spare low pairs have unique suit/ranks,
        // avoiding board 2/4/6/8/9 except low unused pair ranks 3,5,7.
        int[] ranks={14,13,12,11,10,7,5,3,2};
        for(int i=0;i<n;i++){holes[i][0]=card(ranks[i],1);holes[i][1]=card(ranks[i],3);}
        return holes;
    }
    static CasinoModel.Poker open(int[] chips,int button,int small,int[][] holes){
        CasinoModel.Poker t=new CasinoModel.Poker(chips.length);
        int[] styles=new int[chips.length];Arrays.fill(styles,CasinoModel.POKER_BALANCED);
        t.open(chips.clone(),button,small,deck(button,holes),styles);
        check(t.street==0&&t.pos==2*chips.length,"initial deal/burn cursor");
        for(int p=0;p<chips.length;p++){
            check(t.privateHole(p).equals(cards(holes[p][0],holes[p][1])),"deal assignment "+p);
            check(p==0?t.holeCards(p).size()==2:t.holeCards(p).isEmpty(),"active hidden cards "+p);
        }
        return t;
    }
    static void step(CasinoModel.Poker t,int seat,int action,int amount){
        check(!t.finished&&t.turn==seat,"script actor expected "+seat+" actual "+t.turn);
        check(t.step(action,amount),"script action accepted seat "+seat+" price "+amount);
        check(t.pot==sum(t.totalCommit),"script chip pot equals lifetime contributions");
    }
    static void matchOracle(CasinoModel.PokerResult r){
        long[] ranks=new long[r.seats];
        int[] raw=r.contributions.clone();
        for(int i=0;i<r.seats;i++){
            raw[i]+=r.refunds[i];
            // The visible result only exposes the category; reconstruct complete
            // tie-break ordering from legally revealed cards, not hidden deck.
            ranks[i]=r.board.size()==5&&!r.folded[i]&&r.holeCards(i).size()==2?CasinoModel.best(r.holeCards(i),r.board):0;
        }
        Oracle expected=new Oracle(raw,r.folded,ranks,r.button);
        for(int i=0;i<r.seats;i++){
            check(r.awards[i]==expected.award[i],"award oracle seat "+i+" got "+r.awards[i]+" expected "+expected.award[i]);
            check(r.refunds[i]==expected.refund[i],"refund oracle seat "+i+" got "+r.refunds[i]+" expected "+expected.refund[i]);
        }
        check(sum(raw)==sum(r.awards)+sum(r.refunds)&&sum(r.contributions)==r.pot,"terminal pot conservation");
        check(r.playerGross==r.stack[0]+r.awards[0]+r.refunds[0],"gross exact before refund and award");
    }
    static void scriptedSidePots(){
        // Two big stacks contest 500 before the flop, then one folds to the
        // last 200. The four unequal all-in layers keep folded money in play.
        CasinoModel.Poker t=open(new int[]{100,300,500,700,700},0,5,pairs(5));
        check(t.smallBlindSeat()==1&&t.bigBlindSeat()==2&&t.turn==3,"five-seat initial UTG");
        step(t,3,CasinoModel.RAISE,500);step(t,4,CasinoModel.CALL,0);
        step(t,0,CasinoModel.CALL,0);step(t,1,CasinoModel.CALL,0);step(t,2,CasinoModel.CALL,0);
        check(t.street==1&&t.turn==3,"skip three all-ins postflop");
        step(t,3,CasinoModel.RAISE,200);step(t,4,CasinoModel.FOLD,0);
        check(t.finished&&t.showdown&&t.board.size()==5&&t.pos==18,"side-pot showdown full board once");
        CasinoModel.PokerResult r=new CasinoModel.PokerResult(t);
        check(r.awards[0]==500&&r.awards[1]==800&&r.awards[2]==600&&r.awards[3]==0&&r.awards[4]==0,"exact main and descending side awards");
        check(r.refunds[3]==200&&sum(r.refunds)==200,"unique uncalled river excess");
        check(r.holeCards(4).isEmpty()&&r.holeCards(0).size()==2,"folded NPC hidden at showdown");
        matchOracle(r);
        t=open(new int[]{100,200,350},2,5,pairs(3));
        step(t,2,CasinoModel.RAISE,350);step(t,0,CasinoModel.CALL,0);step(t,1,CasinoModel.CALL,0);
        check(t.finished&&t.showdown&&t.board.size()==5,"short stacks run out");
        r=new CasinoModel.PokerResult(t);
        check(Arrays.equals(r.awards,new int[]{300,200,0})&&Arrays.equals(r.refunds,new int[]{0,0,150}),"exact unmatched preflop return");
        matchOracle(r);
        int[][] tied=pairs(5);tied[1]=new int[]{card(14,0),card(14,2)};
        t=open(new int[]{101,101,101,101,101},0,1,tied);
        step(t,3,CasinoModel.RAISE,101);step(t,4,CasinoModel.CALL,0);
        step(t,0,CasinoModel.CALL,0);step(t,1,CasinoModel.CALL,0);step(t,2,CasinoModel.CALL,0);
        r=new CasinoModel.PokerResult(t);
        check(t.finished&&Arrays.equals(r.awards,new int[]{252,253,0,0,0}),"odd chip clockwise from dealer, not user");
        matchOracle(r);
    }
    static void reopenCases(){
        for(boolean cumulative:new boolean[]{false,true}){
            CasinoModel.Poker t=open(new int[]{1000,1000,1000,1000,170,220},5,10,pairs(6));
            step(t,2,CasinoModel.RAISE,120);check(t.minRaise==100,"initial full increment");
            step(t,3,CasinoModel.CALL,0);step(t,4,CasinoModel.RAISE,170);
            check(t.minRaise==100,"short all-in does not reduce full increment");
            if(cumulative)step(t,5,CasinoModel.RAISE,220);else step(t,5,CasinoModel.FOLD,0);
            step(t,0,CasinoModel.FOLD,0);step(t,1,CasinoModel.FOLD,0);
            check(t.turn==2&&t.toCall(2)==(cumulative?100:50),"previous caller owes amount");
            check(t.canRaise(2)==cumulative,"cumulative shorts reopen exactly full increment");
            if(cumulative){
                check(t.minTo(2)==320,"reopened full increment");
                step(t,2,CasinoModel.RAISE,320);check(t.turn==3&&t.canRaise(3),"full raise reopens second previous caller");
            }else{
                int pot=t.pot,price=t.current;
                check(!t.step(CasinoModel.RAISE,270)&&t.turn==2&&t.pot==pot&&t.current==price,"blocked raise no mutation");
                step(t,2,CasinoModel.CALL,0);check(t.turn==3&&!t.canRaise(3),"other previous caller not reopened");
                step(t,3,CasinoModel.CALL,0);check(t.street==1,"new betting round after short all-in");
            }
        }
    }
    static void positionCases(){
        for(int n:new int[]{2,6,9}){
            int[] chips=new int[n];Arrays.fill(chips,1000);
            int button=n-1;
            CasinoModel.Poker t=open(chips,button,10,pairs(n));
            int expected=n==2?button:(button+3)%n;
            check(t.turn==expected,"first preflop actor seats "+n);
            for(int i=0;i<n;i++)step(t,(expected+i)%n,CasinoModel.CALL,0);
            check(t.street==1&&t.turn==(button+1)%n,"first flop actor clockwise seats "+n);
            for(int street=1;street<=3;street++)for(int i=1;i<=n;i++)step(t,(button+i)%n,CasinoModel.CALL,0);
            check(t.finished&&t.showdown&&t.pos==n*2+8&&t.board.size()==5,"complete board and three burns seats "+n);
            matchOracle(new CasinoModel.PokerResult(t));
        }
    }
    static void shortBlindAndCaps(){
        // Heads-up BB cannot cover full blind. The remaining player owes the
        // actually committed 2 additional chips, never a nominal or phantom raise.
        CasinoModel.Poker t=open(new int[]{100,7},0,5,pairs(2));
        check(t.turn==0&&t.stack[1]==0&&t.toCall(0)==2&&!t.canRaise(0),"partial blind exact call, lone player no raise");
        int pot=t.pot;check(!t.step(CasinoModel.RAISE,50)&&t.pot==pot&&t.turn==0,"no raise against all-in opponent");
        step(t,0,CasinoModel.CALL,0);check(t.finished&&t.showdown&&t.board.size()==5,"partial blind runs complete board");
        matchOracle(new CasinoModel.PokerResult(t));
        // A real virtual-wallet-cap payout must not disappear or be repeated
        // when the table winner is paid and the outstanding claim is restored.
        boolean won=false;
        for(int seed=0;seed<100&&!won;seed++){
            CareModel c=wallet();c.coins=CareModel.MAX_TOKEN;
            CasinoModel m=new CasinoModel(new Random(seed*7+1),new Random(seed*13+2));
            check(m.startPoker(c,1000,9),"cap table opens");
            int guard=0;
            while(m.mode()==CasinoModel.POKER){check(++guard<90,"cap hand bounded");CasinoModel.Poker p=m.poker();
                if(p.canRaise(0))check(m.pokerAction(c,CasinoModel.RAISE,p.maxTo(0)),"cap all-in");
                else check(m.pokerAction(c,CasinoModel.CALL,0),"cap call");
            }
            CasinoModel.Settlement s=m.consumeSettlement();check(s!=null,"cap receipt");
            check((long)c.coins+m.pendingPayout()==(long)CareModel.MAX_TOKEN-1000+s.received,"capped wallet+claim exact");
            if(m.pendingPayout()>0){
                won=true;long pending=m.pendingPayout();check(c.coins==CareModel.MAX_TOKEN,"cap maintained");
                CasinoModel next=new CasinoModel(new Random(1),new Random(2));next.restore(m.save());
                check(next.pendingPayout()==pending&&next.consumeSettlement()==null,"pending claim restores without duplicate receipt");
                check(!next.startPoker(c,1000,9),"pending claim blocks new escrow");
                c.coins-=37;long amount=Math.min(37,pending);
                check(next.collect(c)==amount&&next.pendingPayout()==pending-amount&&c.coins==CareModel.MAX_TOKEN-37+amount,"partial collect exact once");
                check(next.collect(c)==0,"no duplicate claim with capped wallet or exhausted claim");
            }
        }
        check(won,"deterministic cap win exercised");
    }
    static void dealerRotation(){
        CareModel c=wallet();CasinoModel m=new CasinoModel(new Random(71),new Random(72));
        int button=0;
        for(int n:new int[]{9,9,6,2,9,6,6,2}){
            int expected=button%n;
            check(m.startPoker(c,1000,n),"new table after prior settled hand");
            int actual=m.mode()==CasinoModel.POKER?m.poker().button:m.lastPokerResult().button;
            check(actual==expected,"dealer rotates across seats "+n+" expected "+expected+" actual "+actual);
            button=(expected+1)%n;
            if(m.mode()==CasinoModel.POKER)check(m.pokerAction(c,CasinoModel.FOLD,0),"leave by explicit fold");
            check(m.mode()==CasinoModel.NONE,"fold finishes one's participation and settles CPU hand");
            CasinoModel next=new CasinoModel(new Random(71+n),new Random(72+n));next.restore(m.save());
            check(next.mode()==CasinoModel.NONE&&next.consumeSettlement()==null,"settled save no replay before next table");m=next;
        }
    }
    static void pureRandomTables(){
        Random random=new Random(4146);int hands=0,steps=0,sideHands=0;
        for(int n=2;n<=9;n++)for(int seed=0;seed<100;seed++){
            int[] chips=new int[n],styles=new int[n],deck=seq(52);
            for(int i=0;i<n;i++){chips[i]=1+random.nextInt(640);styles[i]=i==0?-1:random.nextInt(CasinoModel.POKER_STYLES);}
            for(int i=51;i>0;i--){int j=random.nextInt(i+1),v=deck[i];deck[i]=deck[j];deck[j]=v;}
            int total=sum(chips),button=random.nextInt(n);
            CasinoModel.Poker t=new CasinoModel.Poker(n);t.open(chips,button,10,deck,styles);
            for(int turn=0;!t.finished;turn++){
                check(turn<200,"pure random bounded; n="+n+" seed="+seed);
                int actor=t.turn;
                check(actor>=0&&actor<n&&!t.folded[actor]&&t.stack[actor]>0,"only eligible actor in pure table");
                check(sum(t.stack)+t.pot==total&&sum(t.totalCommit)==t.pot,"sampled pure pot conservation");
                int roll=random.nextInt(10);
                if(t.canRaise(actor)&&roll<5){
                    int min=t.minTo(actor),max=t.maxTo(actor);
                    check(min>t.current&&min<=max,"pure table raise range");
                    step(t,actor,CasinoModel.RAISE,roll==0?max:min+random.nextInt(max-min+1));
                }else if(roll==9)step(t,actor,CasinoModel.FOLD,0);
                else step(t,actor,CasinoModel.CALL,0);
                steps++;
            }
            CasinoModel.PokerResult r=new CasinoModel.PokerResult(t);
            matchOracle(r);
            check(sum(r.stack)+sum(r.awards)+sum(r.refunds)==total,"all finished bankrolls conserve chips");
            if(r.pots.size()>1)sideHands++;
            hands++;
        }
        check(hands==800&&sideHands>100&&steps>1000,"side pots not a vacuous fuzz pass");
        System.out.println("PASS "+hands+" unequal-stack pure table deals, "+steps+" actions, "+sideHands+" multi-pot outcomes versus independent tranche oracle.");
    }
    public static void main(String[]args)throws Exception{
        legacyCases();oracleExamples();scriptedSidePots();reopenCases();positionCases();shortBlindAndCaps();dealerRotation();pureRandomTables();randomHands();
        System.out.println("PASS Hold'em adversarial golden v2/v3, reference pot oracle and integration, "+assertions+" assertions.");
    }
}
