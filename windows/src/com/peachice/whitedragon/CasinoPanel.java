package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.*;

/** Native layout shared by the Android and Swing-compatible Windows ports. */
final class CasinoPanel extends LinearLayout {
    static final int WHITE=0xffffffff, INK=0xff493c64, MUTED=0xff706580,
            LAV=0xfff0e8fa, ACC=0xff8968b5, ROSE=0xffb35871, GREEN=0xff366d5e;
    static final int HOME=0,ROULETTE=1,DICE=2,BJ=3,POKER=4,SLOTS=5;
    final Context ctx;final CareModel care;final CasinoModel model;final Runnable save;final Typeface font;final CasinoArt art;final DistrictModeArt modeArt;final ActivityResultSink activitySink;final float cardScale;
    boolean sceneMode;
    int page=HOME,bet=1000,rouletteType=0,rouletteIndex=0,diceType=0,diceIndex=0,raiseTo;
    String notice="";
    int[] lastRoulette,lastDice,lastSlots;boolean showMotion;
    CasinoPanel(Context ctx,CareModel care,CasinoModel model,Runnable save){this(ctx,care,model,save,result->{});}
    CasinoPanel(Context ctx,CareModel care,CasinoModel model,Runnable save,ActivityResultSink activitySink){this(ctx,care,model,save,activitySink,1f);}
    CasinoPanel(Context ctx,CareModel care,CasinoModel model,Runnable save,ActivityResultSink activitySink,float cardScale){
        super(ctx);this.cardScale=cardScale;this.ctx=ctx;this.care=care;this.model=model;this.save=save;this.activitySink=activitySink;
        art=new CasinoArt(ctx);modeArt=new DistrictModeArt(ctx);font=PetFonts.cute(ctx);setOrientation(VERTICAL);
        if(model.mode()==CasinoModel.BLACKJACK)page=BJ;else if(model.mode()==CasinoModel.POKER)page=POKER;
        render();
    }
    int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(radius));d.setColor(color);return d;}
    TextView text(String s,int sp,int color,boolean strong){
        TextView t=new TextView(ctx);t.setText(s);t.setTextSize(sp);t.setTextColor(color);
        t.setTypeface(font,strong?Typeface.BOLD:Typeface.NORMAL);t.setPadding(dp(8),dp(5),dp(8),dp(5));return t;
    }
    TextView button(String label,boolean strong,Runnable action){
        TextView b=text(label,13,strong?WHITE:INK,true);b.setGravity(Gravity.CENTER);b.setBackground(shape(strong?ACC:LAV,11));b.setPadding(dp(5),dp(5),dp(5),dp(5));
        b.setClickable(true);b.setOnClickListener(v->action.run());return b;
    }
    void add(View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(6);addView(v,p);}
    LinearLayout row(){
        LinearLayout r=new LinearLayout(ctx);r.setOrientation(HORIZONTAL);r.setGravity(Gravity.CENTER_VERTICAL);return r;
    }
    void addCell(LinearLayout r,View v,int height){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,height<0?height:dp(height),1);p.leftMargin=dp(2);p.rightMargin=dp(2);r.addView(v,p);}
    void rowButtons(String[] labels,Runnable[] actions){
        LinearLayout r=row();
        for(int i=0;i<labels.length;i++){TextView v=button(labels[i],false,actions[i]);addCell(r,v,38);}add(r);
    }
    void display(int kind,int[] result,int height){
        CasinoDisplay d=new CasinoDisplay(ctx,art,kind,result,showMotion);
        showMotion=false;
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(height));p.topMargin=dp(6);addView(d,p);
    }
    void body(String s){add(text(s,13,MUTED,false));}
    void header(String s){add(text(s,19,INK,true));}
    void cardLabel(String s){TextView t=text(s,14,INK,true);t.setBackground(shape(WHITE,12));add(t);}
    String tokens(long n){return String.format(Locale.US,"%,d Tokens",n);}
    void openSceneMode(int p){sceneMode=true;go(p);}
    void go(int p){
        if(model.mode()!=CasinoModel.NONE&&p!=BJ&&p!=POKER){notice="先结束当前牌局，或者收起窗口稍后继续。";render();return;}
        page=p;notice="";render();scrollModeTop();
    }
    void committed(boolean ok,String fail){
        if(ok){persistCasinoMutation();notice="";}
        else notice=fail;
        render();
    }
    private CasinoModel.Settlement persistCasinoMutation(){
        CasinoModel.Settlement settlement=model.consumeSettlement();
        try{
            if(settlement!=null&&activitySink!=null){
                ActivityResult result=ActivityResult.casino(settlement.game,settlement.outcome,settlement.spent,settlement.received,settlement.publicNumbers);
                if(result!=null)activitySink.record(result);
            }
        }finally{save.run();}
        return settlement;
    }
    void render(){
        removeAllViews();
        if(model.mode()==CasinoModel.BLACKJACK)page=BJ;else if(model.mode()==CasinoModel.POKER)page=POKER;
        if(page==ROULETTE){roulette();}else if(page==BJ){blackjack();}else if(page==DICE){dice();}else if(page==SLOTS){slots();}else if(page==POKER){poker();}else{
        LinearLayout walletRow=row();walletRow.setBackground(shape(0xfffcf2db,12));walletRow.setPadding(dp(8),dp(4),dp(8),dp(4));
        walletRow.addView(new CasinoChipView(ctx,art),new LinearLayout.LayoutParams(dp(42),dp(42)));
        TextView wallet=text("游戏筹码  "+tokens(care.coins),16,INK,true);wallet.setGravity(Gravity.CENTER);walletRow.addView(wallet,new LinearLayout.LayoutParams(0,-2,1));add(walletRow);
        if(model.pendingPayout()>0){
            cardLabel("暂存返还 "+tokens(model.pendingPayout())+"（钱包已满，腾出位置后领取）");
            add(button("领取暂存筹码",true,()->{long n=model.collect(care);committed(n>0,"钱包空间不足。");}));
        }
        body("这里仅为小白龙本地游戏：Tokens 不可充值、提现或兑换现实财物。");
        if(!notice.isEmpty()){TextView t=text(notice,13,ROSE,true);t.setBackground(shape(0xffffedf1,10));add(t);}
        if(page==HOME){
            header("星夜游艺馆");
            modeCards();
            if(!model.result().isEmpty()){header("上次结算");cardLabel(model.result());}
        }else{
            if(!sceneMode&&model.mode()==CasinoModel.NONE)add(button("‹ 返回游艺馆",false,()->go(HOME)));
            slots();
            if(!model.result().isEmpty()&&model.mode()==CasinoModel.NONE){header("结算记录");cardLabel(model.result());}
        }
        }
        requestLayout();invalidate();
        java.awt.Container parent=getParent();
        while(parent!=null){
            if(parent instanceof android.widget.ScrollView){((android.widget.ScrollView)parent).doLayout();parent.repaint();break;}
            parent=parent.getParent();
        }
    }
    private void modeCards(){
        String[] titles={"欧洲轮盘","三骰骰宝","二十一点","德州扑克","三轮老虎机"};
        String[] info={"单零盘 0–36","大小 · 围骰 · 点数","六副牌 · 软17要牌","单挑无限注","固定公开赔率"};
        DesktopCardGrid grid=new DesktopCardGrid(ctx,cardScale,170,228);
        for(int j=0;j<titles.length;j++){
            final int mode=j+1;
            DistrictArtCard card=new DistrictArtCard(ctx,modeArt.casino(j),titles[j],info[j],true,cardScale);
            card.setOnClickListener(v->go(mode));grid.append(card);
        }
        add(grid);
    }
    private void scrollModeTop(){
        java.awt.Container a=getParent();while(a!=null){if(a instanceof android.widget.ScrollView){((android.widget.ScrollView)a).scrollTo(0,0);break;}a=a.getParent();}
    }
    void betEditor(String title,int minimum){
        header(title);
        bet=CasinoModel.clampInitialBet(care,bet,100);cardLabel(tokens(bet));
        rowButtons(new String[]{"−1,000","−100","+100","+1,000"},new Runnable[]{()->adjust(-1000,minimum),()->adjust(-100,minimum),()->adjust(100,minimum),()->adjust(1000,minimum)});
        rowButtons(new String[]{"最小","最大"},new Runnable[]{()->{bet=minimum;render();},()->{bet=CasinoModel.clampInitialBet(care,Long.MAX_VALUE,100);render();}});
        body("单次筹码 "+minimum+"–"+CasinoModel.initialCapText(care)+"；每 100 Tokens 一个筹码单位。");
    }
    void adjust(int n,int minimum){bet=CasinoModel.clampInitialBet(care,(long)bet+n,100);render();}
    void typeRows(String[] labels,int active,java.util.function.IntConsumer select){
        for(int start=0;start<labels.length;start+=3){
            LinearLayout r=row();
            for(int k=0;k<3;k++){int i=start+k;
                if(i<labels.length){final int idx=i;TextView t=button(labels[i],i==active,()->select.accept(idx));addCell(r,t,40);}
                else addCell(r,new View(ctx),40);
            }
            add(r);
        }
    }
    void chooser(int i,int count,java.util.function.IntConsumer sel){
        if(count<=1)return;
        rowButtons(new String[]{"−5","‹", (i+1)+" / "+count,"›","+5"},
                new Runnable[]{()->sel.accept(Math.floorMod(i-5,count)),()->sel.accept(Math.floorMod(i-1,count)),()->{},()->sel.accept(Math.floorMod(i+1,count)),()->sel.accept(Math.floorMod(i+5,count))});
    }
    void roulette(){
        RouletteSceneView scene=new RouletteSceneView(ctx,care,model,bet,!sceneMode,new RouletteSceneView.Actions(){
            public int spin(int type,int index,int stake){
                int n=model.roulette(care,stake,type,index);
                if(n>=0){
                    bet=stake;rouletteType=type;rouletteIndex=index;lastRoulette=new int[]{n};
                    // Persist now, not at the end of a cancellable display animation.
                    persistCasinoMutation();notice="";
                }
                return n;
            }
            public long collect(){long n=model.collect(care);if(n>0)persistCasinoMutation();return n;}
            public void back(){go(HOME);}
        });
        add(scene);
    }
    void dice(){
        DiceSceneView scene=new DiceSceneView(ctx,care,model,bet,!sceneMode,new DiceSceneView.Actions(){
            public DiceRevealState.Round shake(int type,int index,int stake,String betName){
                int[] values=model.dice(care,stake,type,index);
                if(values==null)return null;
                bet=stake;diceType=type;diceIndex=index;lastDice=values.clone();
                // The randomized outcome and wallet mutation already happened; persist exactly once.
                CasinoModel.Settlement settlement=persistCasinoMutation();
                if(settlement==null)throw new IllegalStateException("dice settlement missing");
                notice="";
                return new DiceRevealState.Round(values,settlement.spent,settlement.received,betName);
            }
            public long collect(){long n=model.collect(care);if(n>0)persistCasinoMutation();return n;}
            public void back(){go(HOME);}
        });
        if(sceneMode)addView(scene,new LinearLayout.LayoutParams(-1,-2));else add(scene);
    }
    void slots(){
        SlotSceneView scene=new SlotSceneView(ctx,care,model,art,bet,!sceneMode,new SlotSceneView.Actions(){
            public SlotSceneView.Round pull(int stake){
                int[] value=model.slot(care,stake);
                if(value==null)return null;
                bet=stake;lastSlots=value.clone();
                CasinoModel.Settlement settlement=persistCasinoMutation();
                if(settlement==null)throw new IllegalStateException("slot settlement missing");
                notice="";
                return new SlotSceneView.Round(value,settlement.spent,settlement.received);
            }
            public long collect(){long n=model.collect(care);if(n>0)persistCasinoMutation();return n;}
            public void back(){go(HOME);}
        });
        if(sceneMode)addView(scene,new LinearLayout.LayoutParams(-1,-2));else add(scene);
    }
    void cardRow(List<Integer> cards,boolean hideSecond){
        for(int start=0;start<cards.size();start+=5){
            LinearLayout r=row();int count=Math.min(5,cards.size()-start);
            for(int i=0;i<count;i++){
                int index=start+i;
                // The view and accessibility text cannot access the dark card.
                CasinoCardView v=new CasinoCardView(ctx,art,hideSecond&&index>0?-1:cards.get(index));
                addCell(r,v,83);
            }
            add(r);
        }
    }
    void blackjack(){
        BlackjackSceneView scene=new BlackjackSceneView(ctx,care,model,bet,!sceneMode,new BlackjackSceneView.Actions(){
            public BlackjackSceneView.Mutation act(int id,int stake){
                boolean ok=false;
                switch(id){
                    case BlackjackSceneView.DEAL:ok=model.startBlackjack(care,stake);if(ok)bet=stake;break;
                    case BlackjackSceneView.HIT:ok=model.hit(care);break;
                    case BlackjackSceneView.STAND:ok=model.stand(care);break;
                    case BlackjackSceneView.DOUBLE:ok=model.doubleDown(care);break;
                    case BlackjackSceneView.SPLIT:ok=model.split(care);break;
                }
                return new BlackjackSceneView.Mutation(ok,ok?persistCasinoMutation():null);
            }
            public long collect(){long n=model.collect(care);if(n>0)persistCasinoMutation();return n;}
            public void back(){go(HOME);}
        });
        add(scene);
    }
    void poker(){
        PokerSceneView scene=new PokerSceneView(ctx,care,model,bet,!sceneMode,new PokerSceneView.Actions(){
            public PokerSceneView.Mutation act(int id,int amount,int seats,CasinoModel.Poker expected,int revision){
                boolean ok=false;
                switch(id){
                    case PokerSceneView.DEAL:ok=model.startPoker(care,amount,seats);if(ok)bet=amount;break;
                    case PokerSceneView.CALL:ok=model.pokerAction(care,expected,revision,CasinoModel.CALL,0);break;
                    case PokerSceneView.FOLD:ok=model.pokerAction(care,expected,revision,CasinoModel.FOLD,0);break;
                    case PokerSceneView.RAISE:ok=model.pokerAction(care,expected,revision,CasinoModel.RAISE,amount);break;
                }
                return new PokerSceneView.Mutation(ok,ok?persistCasinoMutation():null);
            }
            public long collect(){long n=model.collect(care);if(n>0)persistCasinoMutation();return n;}
            public void back(){go(HOME);}
        });
        if(sceneMode)addView(scene,new LinearLayout.LayoutParams(-1,-2));else add(scene);
    }
}
