package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.io.InputStream;
import java.util.*;
import java.util.regex.*;

/** Illustrated blackjack scene. The view holds only public presentation state.
 * CasinoModel remains authoritative for every draw, legal action and settlement. */
final class BlackjackSceneView extends View {
    static final int DEAL=1,HIT=2,STAND=3,DOUBLE=4,SPLIT=5,COLLECT=6,CLOSE=7,BACK=8,STAKE=20;
    static final class Mutation {
        final boolean ok; final CasinoModel.Settlement settlement;
        Mutation(boolean ok,CasinoModel.Settlement settlement){this.ok=ok;this.settlement=settlement;}
    }
    interface Actions {Mutation act(int id,int stake);long collect();void back();}
    private static final int INK=0xff493355,PAPER=0xfffff5e6;
    private static final long CELEBRATE_NS=2400000000L,CHEER_NS=1100000000L;
    final CareModel care;final CasinoModel model;final Actions actions;final boolean allowBack;
    private final Typeface font;
    private final Paint image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG),paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Bitmap bgWide,bgPortrait,table,dealer,cheer,win,loss,cards,back,button,primary,disabled,panel,confetti,lights;
    private int stake,pressed=-1,hover=-1;private boolean attached,resultOpen,dragged;
    private float downX,downY;
    private long cheerAt,celebrateAt,dealAt;private int pressPhase=-1;private boolean pointerActive;
    private CasinoModel.Settlement result,pendingDealResult;
    private final List<Integer> finalDealer=new ArrayList<>();
    private final List<List<Integer>> finalHands=new ArrayList<>();
    private String hint="";
    private Layout layout;
    private static final class Layout {
        final boolean wide; final float w,h,tableX,tableY,tableW,tableH,dealerX,dealerY,dealerH,dealerCardsY,playerCardsY,cardW,controlY,stakeY;
        Layout(boolean wide){
            this.wide=wide;w=wide?900:460;h=wide?540:560;
            if(wide){tableX=83;tableY=162;tableW=734;tableH=334;dealerX=357;dealerY=23;dealerH=186;dealerCardsY=208;playerCardsY=314;cardW=61;controlY=66;stakeY=68;}
            else{tableX=5;tableY=242;tableW=450;tableH=211;dealerX=141;dealerY=64;dealerH=178;dealerCardsY=264;playerCardsY=333;cardW=43;controlY=68;stakeY=68;}
        }
        float center(){return tableX+tableW/2;}
    }
    BlackjackSceneView(Context c,CareModel care,CasinoModel model,int initialStake,boolean allowBack,Actions actions){
        super(c);this.care=care;this.model=model;this.actions=actions;this.allowBack=allowBack;
        stake=CasinoModel.clampInitialBet(care,initialStake,2);
        font=PetFonts.cute(c);bgWide=load(c,"blackjack_bg_wide.png");bgPortrait=load(c,"blackjack_bg_portrait.png");
        table=load(c,"blackjack_table.png");dealer=load(c,"blackjack_dealer.png");cheer=load(c,"blackjack_dealer_cheer.png");
        win=load(c,"blackjack_result_win.png");loss=load(c,"blackjack_result_loss.png");
        cards=load(c,"blackjack_cards.png");back=load(c,"blackjack_card_back.png");
        button=load(c,"blackjack_button_normal.png");primary=load(c,"blackjack_button_primary.png");
        disabled=load(c,"blackjack_button_disabled.png");panel=load(c,"blackjack_result_panel.png");
        confetti=load(c,"roulette_confetti.png");lights=load(c,"roulette_light.png");
        setFocusable(true);setContentDescription("二十一点。游戏 Tokens 不可充值兑换。");
        setStableSurface(true);setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        java.awt.event.MouseAdapter mouse=new java.awt.event.MouseAdapter(){
            @Override public void mouseMoved(java.awt.event.MouseEvent e){int n=hitActual(e.getX(),e.getY());if(n!=hover){hover=n;repaint();}}
            @Override public void mouseExited(java.awt.event.MouseEvent e){hover=-1;repaint();}
        };addMouseMotionListener(mouse);addMouseListener(mouse);
    }
    private static Bitmap load(Context c,String n){
        return CasinoSceneBitmapCache.load(c,n);
    }
    boolean assetsReady(){return bgWide!=null&&bgPortrait!=null&&table!=null&&dealer!=null&&cheer!=null&&win!=null&&loss!=null&&cards!=null&&cards.getWidth()%13==0&&cards.getHeight()%4==0&&back!=null&&button!=null&&primary!=null&&disabled!=null&&panel!=null&&confetti!=null&&lights!=null;}
    private boolean wideFor(int width){return width/getResources().getDisplayMetrics().density>=560f;}
    private Layout geometry(){boolean wide=wideFor(getWidth());if(layout==null||layout.wide!=wide)layout=new Layout(wide);return layout;}
    @Override public java.awt.Dimension measureFor(int width){Layout l=new Layout(wideFor(width));return new java.awt.Dimension(Math.max(1,width),Math.max(1,Math.round(width*l.h/l.w)));}
    private float scale(Layout l){return Math.max(.001f,Math.min(getWidth()/l.w,getHeight()/l.h));}
    private float ox(Layout l){return (getWidth()-l.w*scale(l))/2;}
    private float oy(Layout l){return (getHeight()-l.h*scale(l))/2;}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;invalidate();}
    @Override protected void onDetachedFromWindow(){attached=false;cheerAt=celebrateAt=dealAt=0;resultOpen=false;pendingDealResult=null;pointerActive=false;pressed=-1;super.onDetachedFromWindow();}
    private void bitmap(Canvas c,Bitmap b,float x,float y,float w,float h,float alpha){
        if(b==null||w<=0||h<=0||alpha<=0)return;
        image.setColor(0xffffffff);image.setAlpha(Math.round(255*Math.min(1,alpha)));
        c.drawBitmap(b,null,new RectF(x,y,x+w,y+h),image);image.setAlpha(255);
    }
    private void fit(Canvas c,Bitmap b,float x,float y,float w,float h,float alpha){
        if(b==null)return;float f=Math.min(w/b.getWidth(),h/b.getHeight());float bw=b.getWidth()*f,bh=b.getHeight()*f;
        bitmap(c,b,x+(w-bw)/2,y+(h-bh)/2,bw,bh,alpha);
    }
    private void cover(Canvas c,Bitmap b,Layout l){
        if(b==null)return;
        float ar=l.w/l.h;int sw=b.getWidth(),sh=b.getHeight();
        if(sw/(float)sh>ar)sw=Math.round(sh*ar);else sh=Math.round(sw/ar);
        int x=(b.getWidth()-sw)/2,y=(b.getHeight()-sh)/2;
        image.setColor(0xffffffff);image.setAlpha(255);c.drawBitmap(b,new Rect(x,y,x+sw,y+sh),new RectF(0,0,l.w,l.h),image);
    }
    /** Actual glyph ink center, avoiding stretched font or baseline guess. */
    private void label(Canvas c,String s,float x,float y,float sz,float max,int color){
        if(s==null||s.isEmpty())return;
        paint.setStyle(Paint.Style.FILL);paint.setTypeface(font);paint.setTextAlign(Paint.Align.LEFT);paint.setTextSize(sz);
        float mw=paint.measureText(s);if(mw>max)paint.setTextSize(Math.max(8,sz*max/mw));
        java.awt.Font f=paint.font();if(f.canDisplayUpTo(s)>=0)f=new java.awt.Font("Dialog",f.getStyle(),f.getSize());
        java.awt.geom.Rectangle2D b=f.layoutGlyphVector(new java.awt.font.FontRenderContext(null,true,true),s.toCharArray(),0,s.length(),java.awt.Font.LAYOUT_LEFT_TO_RIGHT).getVisualBounds();
        float left=x-(float)b.getCenterX(),baseline=y-(float)b.getCenterY();
        paint.setColor(color==PAPER?0xff362741:0xfffff1e1);c.drawText(s,left+.7f,baseline+.7f,paint);
        paint.setColor(color);c.drawText(s,left,baseline,paint);
    }
    private static String money(long n){return String.format(Locale.US,"%,d Tokens",n);}
    private void btn(Canvas c,int id,String name,float x,float y,float w,float h,boolean enabled,boolean strong){
        float f=enabled&&pressed==id?.956f:enabled&&hover==id?1.035f:1f;
        c.save();c.scale(f,f,x+w/2,y+h/2);
        Bitmap art=enabled?(strong?primary:button):disabled;
        if(art!=null)bitmap(c,art,x,y,w,h,1);else{paint.setStyle(Paint.Style.FILL);paint.setColor(0xffeaddf6);c.drawRoundRect(x,y,x+w,y+h,10,10,paint);}
        label(c,name,x+w/2,y+h/2,strong?19:16,w-12,strong&&enabled?PAPER:INK);
        c.restore();
    }
    private void card(Canvas c,int n,float x,float y,float w,float h){
        if(n<0){if(back!=null)bitmap(c,back,x,y,w,h,1);return;}
        if(cards==null)return;
        int col=n%13,row=n/13,cw=cards.getWidth()/13,ch=cards.getHeight()/4;
        image.setColor(0xffffffff);image.setAlpha(255);
        c.drawBitmap(cards,new Rect(col*cw,row*ch,(col+1)*cw,(row+1)*ch),new RectF(x,y,x+w,y+h),image);
    }
    private void cardRow(Canvas c,List<Integer> hand,boolean hide,float x,float y,float region,float base){
        int n=hand.size();if(n==0)return;
        float w=Math.min(base,region/Math.min(n,4));float h=w*1.4f;
        float spacing=n==1?0:Math.max(w*.21f,Math.min(w*1.06f,(region-w)/(n-1)));
        float start=x+(region-w-spacing*(n-1))/2;
        for(int i=0;i<n;i++)card(c,hide&&i>0?-1:hand.get(i),start+i*spacing,y,w,h);
    }
    private void tag(Canvas c,String s,float center,float y,float w){
        bitmap(c,button,center-w/2,y-13,w,26,1);label(c,s,center,y,15,w-9,INK);
    }
    private void drawHands(Canvas c,Layout l,long now){
        CasinoModel.Blackjack b=model.blackjack();
        if(b==null&&result==null){
            label(c,"等待发牌",l.center(),l.dealerCardsY+36,21,l.tableW*.67f,PAPER);
            label(c,"本桌玩家",l.center(),l.playerCardsY+24,19,l.tableW*.67f,PAPER);return;
        }
        boolean settled=!playing()&&result!=null;
        boolean revealing=dealAt!=0;
        int shown=revealing?Math.max(0,Math.min(4,1+(int)((now-dealAt)/140000000L))):4;
        List<Integer> dc=settled?finalDealer:b.dealer;
        String dealerText=revealing?"庄家 · 发牌中":settled?"庄家 · "+result.publicNumbers[0]+" 点":"庄家明牌 · "+CasinoModel.blackjackRank(dc.get(0))+" 点";
        tag(c,dealerText,l.center(),l.dealerCardsY-14,l.wide?255:230);
        List<Integer> visible=revealing?dc.subList(0,Math.min(dc.size(),shown/2)):dc;
        cardRow(c,visible,!settled||revealing,l.tableX+l.tableW*.15f,l.dealerCardsY,l.tableW*.70f,l.cardW);
        int groups=settled?finalHands.size():b.hands.size();
        for(int i=0;i<groups;i++){
            List<Integer> hand=settled?finalHands.get(i):b.hands.get(i).cards;
            int score=settled?result.publicNumbers[i+1]:b.hands.get(i).value();
            float region=l.tableW*.82f/groups,x=l.tableX+l.tableW*.09f+i*region;
            boolean active=!settled&&b.active==i;
            String name=revealing?"玩家 · 发牌中":(active?"当前 ":"")+"手牌 "+(i+1)+" · "+score+" 点"+(score>21?" 爆牌":"");
            tag(c,name,x+region/2,l.playerCardsY-14,Math.min(region-7,l.wide?255:185));
            List<Integer> shownHand=revealing?hand.subList(0,Math.min(hand.size(),(shown+1)/2)):hand;
            cardRow(c,shownHand,false,x+5,l.playerCardsY,region-10,l.cardW);
        }
    }
    private float modalW(Layout l){return l.wide?570:440;}
    private float modalH(Layout l){return modalW(l)*.51f;}
    private float modalY(Layout l){return (l.h-modalH(l))*.46f;}
    private float closeY(Layout l){return modalY(l)+modalH(l)-40;}
    private void drawResult(Canvas c,Layout l){
        if(!resultOpen||result==null)return;
        paint.setStyle(Paint.Style.FILL);paint.setColor(0x98261936);c.drawRect(0,0,l.w,l.h,paint);
        float w=modalW(l),h=modalH(l),x=(l.w-w)/2,y=modalY(l);long net=(long)result.received-result.spent;
        bitmap(c,panel,x,y,w,h,1);
        label(c,net>0?"本局获胜":net<0?"本局结束":"本局和局",l.w/2,y+h*.31f,23,w*.7f,INK);
        fit(c,net>0?win:net<0?loss:dealer,x+w*.05f,y+h*.30f,w*.37f,h*.53f,1);
        float cx=x+w*.65f;
        String totals="庄家 "+result.publicNumbers[0]+" 点";
        for(int i=1;i<result.publicNumbers.length;i++)totals+=" · 手牌"+i+" "+result.publicNumbers[i]+"点";
        label(c,totals,cx,y+h*.42f,16,w*.51f,INK);
        String netText=net>0?"净赢 +"+money((long)net):net<0?"净亏 −"+money((long)-net):"净收益 0 Tokens";
        label(c,netText,cx,y+h*.54f,20,w*.5f,INK);
        label(c,"本金 "+money(result.spent),cx,y+h*.65f,14,w*.5f,INK);
        label(c,"实际返还 "+money(result.received),cx,y+h*.76f,14,w*.5f,INK);
        btn(c,CLOSE,"关闭",l.w/2-85,closeY(l),170,42,true,true);
    }
    private boolean playing(){return model.mode()==CasinoModel.BLACKJACK;}
    private boolean allowed(int id){
        if(resultOpen)return id==CLOSE;
        if(dealAt!=0)return false;
        switch(id){
            case BACK:return allowBack&&!playing();
            case DEAL:return !playing()&&model.canBet(care,stake)&&stake%2==0;
            case COLLECT:return !playing()&&model.pendingPayout()>0;
            case HIT:case STAND:return playing();
            case DOUBLE:return model.canDouble(care);
            case SPLIT:return model.canSplit(care);
            default:return id>=STAKE&&id<STAKE+6&&!playing();
        }
    }
    private static final String[] STAKES={"−1000","−100","最小","最大","+100","+1000"};
    private float actionX(Layout l,int k){return l.wide?625+(k%2)*132:321+(k%2)*67;}
    private float actionY(Layout l,int k){return l.controlY+(k/2)*46;}
    private float actionW(Layout l){return l.wide?120:65;}
    private float stakeX(Layout l,int k){return l.wide?625+(k%3)*88:321+(k%2)*67;}
    private float stakeY(Layout l,int k){return l.stakeY+(k/(l.wide?3:2))*35;}
    private float stakeW(Layout l){return l.wide?78:65;}
    private float dealX(Layout l){return l.w/2-dealW(l)/2;}
    private float dealY(Layout l){return l.wide?415:399;}
    private float dealW(Layout l){return l.wide?280:250;}
    private float dealH(Layout l){return l.wide?62:54;}
    private void drawControls(Canvas c,Layout l){
        if(resultOpen)return;
        if(dealAt!=0){
            btn(c,-1,"正在发牌…",dealX(l),dealY(l),dealW(l),dealH(l),false,true);
            return;
        }
        if(playing()){
            int[] ids={HIT,STAND,DOUBLE,SPLIT};String[] names={"要牌","停牌","加倍","分牌"};
            for(int k=0;k<ids.length;k++)btn(c,ids[k],names[k],actionX(l,k),actionY(l,k),actionW(l),38,allowed(ids[k]),k<2);
            label(c,"加倍只再发一张牌",l.wide?755:389,l.wide?156:162,13,l.wide?240:135,PAPER);
        }else{
            for(int k=0;k<6;k++)btn(c,STAKE+k,STAKES[k],stakeX(l,k),stakeY(l,k),stakeW(l),31,true,false);
            int a=model.pendingPayout()>0?COLLECT:DEAL;
            btn(c,a,a==COLLECT?"领取暂存筹码":"发牌",dealX(l),dealY(l),dealW(l),dealH(l),allowed(a),true);
        }
        if(!hint.isEmpty())label(c,hint,l.w/2,l.wide?510:517,14,l.w*.94f,PAPER);
    }
    @Override protected void onDraw(Canvas c){
        Layout l=geometry();long now=System.nanoTime();advanceAnimation(now);
        if(!playing()&&!resultOpen&&dealAt==0)stake=CasinoModel.clampInitialBet(care,stake,2);
        c.save();c.translate(ox(l),oy(l));c.scale(scale(l),scale(l));cover(c,l.wide?bgWide:bgPortrait,l);
        float boxX=l.wide?624:233,boxW=l.wide?263:222;bitmap(c,button,boxX,5,boxW,51,1);
        long shownStake=stake;if(playing()){shownStake=0;for(CasinoModel.Hand h:model.blackjack().hands)shownStake+=h.bet;}
        label(c,"持有 "+money(care.coins),boxX+boxW/2,20,14,boxW-20,INK);
        label(c,playing()?"本局 "+money(shownStake):"首注 "+String.format(java.util.Locale.US,"%,d",shownStake)+" / 上限 "+CasinoModel.initialCapText(care),boxX+boxW/2,41,playing()?14:13,boxW-20,INK);
        if(allowBack&&!playing())btn(c,BACK,"返回",12,l.wide?62:49,86,30,true,false);
        float t=celebrateAt==0?-1:(now-celebrateAt)/(float)CELEBRATE_NS;
        boolean celebration=t>=0&&t<1;
        boolean smiling=celebration||(cheerAt!=0&&now-cheerAt<CHEER_NS);
        float left=l.dealerX;
        fit(c,smiling?cheer:dealer,left,l.dealerY,l.dealerH,l.dealerH,1);
        if(celebration){float env=Math.min(1,Math.min(t*8,(1-t)*5));bitmap(c,lights,left-24,l.dealerY+15,l.dealerH+48,l.dealerH*.60f,env*.5f);bitmap(c,confetti,left-40,l.dealerY+t*65,l.dealerH+80,l.dealerH*.62f,env*.75f);}
        fit(c,table,l.tableX,l.tableY,l.tableW,l.tableH,1);
        drawHands(c,l,now);
        if(playing()&&!resultOpen&&dealAt==0)CasinoSpeechBubble.draw(getContext(),c,paint,font,"牌都在这儿，慢慢想呀。",l.wide?218:76,l.wide?80:112,l.wide?198:128,15,l.dealerX+l.dealerH*.5f,l.dealerY+l.dealerH*.36f);
        drawControls(c,l);
        if(l.wide){label(c,"游戏 Tokens 不可充值或兑换",155,513,12,270,PAPER);label(c,model.mode()==CasinoModel.BLACKJACK&&model.blackjack().deck.length==52?"旧局：停软17 · 自然21点净赢3:2":"六副牌 · 庄家软17要牌 · 自然21点3:2",155,526,12,270,PAPER);}else{label(c,"游戏 Tokens 不可充值或兑换",l.w/2,537,12,l.w-15,PAPER);label(c,model.mode()==CasinoModel.BLACKJACK&&model.blackjack().deck.length==52?"旧局：停软17 · 自然21点净赢3:2":"六副牌 · 庄家软17要牌 · 自然21点3:2",l.w/2,551,12,l.w-15,PAPER);}
        if(!assetsReady())label(c,"场景美术资源未完整加载",l.w/2,l.h*.72f,18,l.w-25,PAPER);
        drawResult(c,l);c.restore();
        if(attached&&(celebrateAt!=0||cheerAt!=0||dealAt!=0))postInvalidateDelayed(33);
    }
    void advanceAnimation(long now){
        if(dealAt!=0&&now-dealAt>=(pendingDealResult==null?620000000L:900000000L)){
            dealAt=0;pointerActive=false;pressed=-1;
            if(pendingDealResult!=null){CasinoModel.Settlement done=pendingDealResult;pendingDealResult=null;showResult(done);}
        }
        if(cheerAt!=0&&now-cheerAt>=CHEER_NS)cheerAt=0;if(celebrateAt!=0&&now-celebrateAt>=CELEBRATE_NS)celebrateAt=0;
    }
    // The model formats only public cards into the completed result after deleting its active state.
    private List<Integer> publicCards(String line){
        ArrayList<Integer> out=new ArrayList<>();Matcher m=Pattern.compile("[♣♦♥♠](?:10|[2-9JQKA])").matcher(line);
        while(m.find()){String s=m.group();for(int n=0;n<52;n++)if(CasinoModel.card(n).equals(s)){out.add(n);break;}}
        return out;
    }
    private void prepareResult(CasinoModel.Settlement done){
        result=done;finalDealer.clear();finalHands.clear();
        String[] lines=model.result().split("\\n");
        if(lines.length>0)finalDealer.addAll(publicCards(lines[0]));
        for(int i=1;i<done.publicNumbers.length;i++)finalHands.add(i<lines.length?publicCards(lines[i]):Collections.emptyList());
    }
    private void showResult(CasinoModel.Settlement done){
        prepareResult(done);resultOpen=true;
        setContentDescription("本局已结算。净收益 "+money(done.received-done.spent));
        if(done.received>done.spent)celebrateAt=System.nanoTime();else celebrateAt=0;
    }
    private void doAction(int id){
        if(!allowed(id))return;
        hint="";
        if(id==CLOSE){resultOpen=false;celebrateAt=0;result=null;finalDealer.clear();finalHands.clear();setContentDescription("二十一点，等待发牌");}
        else if(id==BACK)actions.back();
        else if(id==COLLECT){if(actions.collect()<=0)hint="钱包空间不足";}
        else if(id>=STAKE&&id<STAKE+6){
            switch(id-STAKE){case 0:stake-=1000;break;case 1:stake-=100;break;case 2:stake=CasinoModel.MIN_BET;break;case 3:stake=care.coins/100*100;break;case 4:stake+=100;break;case 5:stake+=1000;break;}
            stake=CasinoModel.clampInitialBet(care,stake,2);
        }else{
            Mutation m=actions.act(id,stake);
            if(m!=null&&m.ok){
                if(id==DEAL){
                    dealAt=System.nanoTime();result=null;finalDealer.clear();finalHands.clear();pendingDealResult=m.settlement;
                    if(m.settlement!=null)prepareResult(m.settlement);
                    setContentDescription("正在发牌，请稍候");
                }else if(m.settlement!=null)showResult(m.settlement);else cheerAt=System.nanoTime();
            }
            else hint="当前操作不可用";
        }
        invalidate();
    }
    private boolean inside(float x,float y,float l,float t,float w,float h){return x>=l&&x<l+w&&y>=t&&y<t+h;}
    private int hit(float x,float y,Layout l){
        if(resultOpen)return inside(x,y,l.w/2-85,closeY(l),170,42)?CLOSE:-1;
        if(dealAt!=0)return -1;
        if(allowed(BACK)&&inside(x,y,12,l.wide?62:49,86,30))return BACK;
        if(playing()){int[] ids={HIT,STAND,DOUBLE,SPLIT};for(int k=0;k<4;k++)if(allowed(ids[k])&&inside(x,y,actionX(l,k),actionY(l,k),actionW(l),38))return ids[k];}
        else{
            for(int k=0;k<6;k++)if(inside(x,y,stakeX(l,k),stakeY(l,k),stakeW(l),31))return STAKE+k;
            int a=model.pendingPayout()>0?COLLECT:DEAL;if(allowed(a)&&inside(x,y,dealX(l),dealY(l),dealW(l),dealH(l)))return a;
        }
        return -1;
    }
    private int hitActual(float x,float y){Layout l=geometry();return hit((x-ox(l))/scale(l),(y-oy(l))/scale(l),l);}
    private int phase(){return resultOpen?3:dealAt!=0?1:playing()?2:0;}
    @Override public boolean onTouchEvent(MotionEvent e){
        Layout l=geometry();float x=(e.getX()-ox(l))/scale(l),y=(e.getY()-oy(l))/scale(l);
        int a=e.getActionMasked();advanceAnimation(System.nanoTime());
        if(a==MotionEvent.ACTION_DOWN){
            downX=x;downY=y;dragged=false;pressPhase=phase();pressed=hit(x,y,l);pointerActive=true;

            invalidate();return resultOpen||dealAt!=0||pressed>=0;
        }
        if(a==MotionEvent.ACTION_POINTER_DOWN||a==MotionEvent.ACTION_POINTER_UP){dragged=true;pressed=-1;pointerActive=false;return true;}
        if(a==MotionEvent.ACTION_MOVE){if(Math.abs(x-downX)+Math.abs(y-downY)>8){dragged=true;pressed=-1;}invalidate();return true;}
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
            int was=pressed;boolean accept=pointerActive&&pressPhase==phase();pointerActive=false;pressed=-1;

            if(a==MotionEvent.ACTION_UP&&accept&&!dragged&&was>=0&&was==hit(x,y,l))doAction(was);invalidate();return true;
        }
        return true;
    }
    float[] actionPoint(int id){Layout l=geometry();float x,y;if(id==CLOSE){x=l.w/2;y=closeY(l)+21;}else if(id==BACK){x=55;y=(l.wide?62:49)+15;}else if(id==DEAL||id==COLLECT){x=dealX(l)+dealW(l)/2;y=dealY(l)+dealH(l)/2;}else if(id>=STAKE&&id<STAKE+6){x=stakeX(l,id-STAKE)+stakeW(l)/2;y=stakeY(l,id-STAKE)+15.5f;}else{x=actionX(l,id-HIT)+actionW(l)/2;y=actionY(l,id-HIT)+19;}return new float[]{ox(l)+scale(l)*x,oy(l)+scale(l)*y};}
    boolean resultOpen(){return resultOpen;}
    boolean dealing(){return dealAt!=0;}
    boolean actionEnabled(int id){return allowed(id);}
    int visibleDealerCount(){return playing()?1:result!=null?finalDealer.size():0;}
    int visibleFinalHandCount(){return finalHands.size();}
}
