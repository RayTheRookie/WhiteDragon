package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.io.InputStream;
import java.util.*;

/** Pure presentation: the original model owns cards, AI, persistence and settlement. */
final class PokerSceneView extends View {
    static final int DEAL=1,CALL=2,FOLD=3,RAISE=4,COLLECT=5,CLOSE=6,BACK=7,RULES=8,HISTORY=9,PREV=10,NEXT=11,SEAT_MINUS=12,SEAT_PLUS=13,POTS=14,STAKE=20,ADJUST=40;
    static final class Mutation {
        final boolean ok;final CasinoModel.Settlement settlement;
        Mutation(boolean ok,CasinoModel.Settlement settlement){this.ok=ok;this.settlement=settlement;}
    }
    interface Actions {Mutation act(int id,int amount,int seats,CasinoModel.Poker expected,int revision);long collect();void back();}
    private static final int INK=0xff493355,PAPER=0xfffff5e6;
    private static final long CELEBRATE_NS=1800000000L;
    private static final String[] STREETS={"翻牌前","翻牌","转牌","河牌"},STAKES={"−1000","−100","最小","最大","+100","+1000"},ADJUSTS={"−100","−1","最小","半池","全下","+1","+100","+1000"};
    final CareModel care;final CasinoModel model;final Actions actions;final boolean allowBack;
    private final Typeface font;
    private final Paint image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG),paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Bitmap bgWide,bgPortrait,table,cards,back,button,primary,disabled,panel,confetti,chip,marker;
    private final Bitmap[] dealer=new Bitmap[4];
    private int seats=2,stake,raiseTo,pressed=-1,hover=-1,pressPhase=-1,boardBefore,animId;
    private boolean attached,resultOpen,rulesOpen,historyOpen,potsOpen,dragged,pointerActive;private int historyPage;
    private float downX,downY;private CasinoModel.Poker pressHand;private int pressRevision=-1;
    private long animationAt,animationDuration,celebrateAt;
    private CasinoModel.Settlement result;private CasinoModel.PokerResult settled;private PublicHand finalHand;
    private String hint="";private Layout layout;
    private static final class Layout {
        final boolean wide;final float w,h,tableX,tableY,tableW,tableH,dealerX,dealerY,dealerH,opponentY,boardY,playerY,cardW,controlX,controlY,controlW;
        Layout(boolean wide){this.wide=wide;w=wide?900:460;h=wide?530:892;
            if(wide){tableX=8;tableY=190;tableW=602;tableH=337;dealerX=177;dealerY=37;dealerH=221;opponentY=239;boardY=312;playerY=382;cardW=45;controlX=623;controlY=115;controlW=260;}
            else{tableX=5;tableY=244;tableW=450;tableH=295;dealerX=105;dealerY=57;dealerH=228;opponentY=282;boardY=350;playerY=417;cardW=43;controlX=15;controlY=548;controlW=430;}
        }
        float center(){return tableX+tableW/2;}
    }
    /** Only public data enter presentation state. Hidden opponent cards are represented by -1. */
    private static final class PublicHand {
        final int[] player,board,opponent;final int pot,button,street,small,big,stack0,stack1,commit0,commit1;
        final String actions,rank0,rank1;final int seats,turn,sb,bb;final int[][] holes;final int[] stacks,commits;final String[] statuses,names;
        PublicHand(CasinoModel.Poker p,boolean showdown){
            seats=p.seats;turn=p.turn;sb=p.smallBlindSeat();bb=p.bigBlindSeat();holes=new int[seats][];stacks=p.stack.clone();commits=p.totalCommit.clone();statuses=new String[seats];names=new String[seats];for(int i=0;i<seats;i++){holes[i]=CasinoModel.listArray(p.holeCards(i));if(holes[i].length==0)holes[i]=new int[]{-1,-1};statuses[i]=p.seatStatus(i);names[i]=p.seatLabel(i);}player=CasinoModel.listArray(p.player);board=CasinoModel.listArray(p.board);opponent=showdown&&p.seats==2?CasinoModel.listArray(p.opponent):holes[1];if(showdown&&p.seats==2)holes[1]=opponent;
            pot=p.pot;button=p.button;street=p.street;small=p.small;big=p.big;stack0=p.stack[0];stack1=p.stack[1];commit0=p.commit[0];commit1=p.commit[1];actions=p.actions;
            rank0=board.length>=3?CasinoModel.POKER_RANKS[CasinoModel.category(CasinoModel.best(p.player,p.board))]:"";
            rank1=showdown&&opponent.length==2&&opponent[0]>=0&&board.length>=3?CasinoModel.POKER_RANKS[CasinoModel.category(CasinoModel.best(p.opponent,p.board))]:"";
        }
        PublicHand(CasinoModel.PokerResult r,String history){
            seats=r.seats;turn=-1;button=r.button;sb=seats==2?button:(button+1)%seats;bb=(sb+1)%seats;
            small=big=0;street=3;pot=r.pot;board=CasinoModel.listArray(r.board);holes=new int[seats][];stacks=r.stack.clone();commits=r.contributions.clone();statuses=new String[seats];names=new String[seats];
            for(int i=0;i<seats;i++){holes[i]=CasinoModel.listArray(r.holeCards(i));if(holes[i].length==0)holes[i]=new int[]{-1,-1};statuses[i]=r.folded[i]?"folded":"";names[i]=r.seatLabel(i);}
            player=holes[0];opponent=holes[1];stack0=stacks[0];stack1=stacks[1];commit0=commits[0];commit1=commits[1];actions=history;
            rank0=r.ranks[0]>=0?CasinoModel.POKER_RANKS[r.ranks[0]]:"";rank1=r.ranks[1]>=0?CasinoModel.POKER_RANKS[r.ranks[1]]:"";
        }
    }

    PokerSceneView(Context c,CareModel care,CasinoModel model,int initialStake,boolean allowBack,Actions actions){
        super(c);this.care=care;this.model=model;this.actions=actions;this.allowBack=allowBack;
        stake=CasinoModel.clampInitialBet(care,initialStake,2);if(model.poker()!=null)seats=model.poker().seats;
        font=PetFonts.cute(c);bgWide=load(c,"poker_bg_wide.png");bgPortrait=load(c,"poker_bg_portrait.png");
        table=load(c,"poker_table.png");for(int i=0;i<4;i++)dealer[i]=load(c,"poker_dealer_"+i+".png");
        cards=load(c,"blackjack_cards.png");back=load(c,"blackjack_card_back.png");button=load(c,"blackjack_button_normal.png");primary=load(c,"blackjack_button_primary.png");
        disabled=load(c,"blackjack_button_disabled.png");panel=load(c,"blackjack_result_panel.png");confetti=load(c,"roulette_confetti.png");chip=load(c,"poker_chip.png");marker=load(c,"poker_dealer_marker.png");
        setFocusable(true);setContentDescription("德州扑克。游戏 Tokens 不可充值或兑换。");
        setStableSurface(true);setOpaque(true);setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        java.awt.event.MouseAdapter mouse=new java.awt.event.MouseAdapter(){
            @Override public void mouseMoved(java.awt.event.MouseEvent e){int n=hitActual(e.getX(),e.getY());if(n!=hover){hover=n;repaint();}}
            @Override public void mouseExited(java.awt.event.MouseEvent e){hover=-1;repaint();}
        };addMouseMotionListener(mouse);addMouseListener(mouse);
    }
    private static Bitmap load(Context c,String n){
        return CasinoSceneBitmapCache.load(c,n);
    }
    boolean assetsReady(){return bgWide!=null&&bgPortrait!=null&&table!=null&&dealer[0]!=null&&dealer[1]!=null&&dealer[2]!=null&&dealer[3]!=null&&cards!=null&&cards.getWidth()%13==0&&cards.getHeight()%4==0&&back!=null&&button!=null&&primary!=null&&disabled!=null&&panel!=null&&confetti!=null;}
    private boolean wideFor(int width){return width/getResources().getDisplayMetrics().density>=560f;}
    private Layout geometry(){boolean wide=wideFor(getWidth());if(layout==null||layout.wide!=wide)layout=new Layout(wide);return layout;}
    @Override public java.awt.Dimension measureFor(int width){Layout l=new Layout(wideFor(width));return new java.awt.Dimension(Math.max(1,width),Math.max(1,Math.round(width*l.h/l.w)));}
    private float scale(Layout l){return Math.max(.001f,Math.min(getWidth()/l.w,getHeight()/l.h));}
    private float ox(Layout l){return (getWidth()-l.w*scale(l))/2;}
    private float oy(Layout l){return (getHeight()-l.h*scale(l))/2;}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;invalidate();}
    @Override protected void onDetachedFromWindow(){attached=false;animationAt=celebrateAt=0;resultOpen=rulesOpen=historyOpen=potsOpen=false;pointerActive=false;pressed=-1;super.onDetachedFromWindow();}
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
        float ar=getWidth()/(float)Math.max(1,getHeight());int sw=b.getWidth(),sh=b.getHeight();
        if(sw/(float)sh>ar)sw=Math.round(sh*ar);else sh=Math.round(sw/ar);
        int x=(b.getWidth()-sw)/2,y=(b.getHeight()-sh)/2;
        image.setColor(0xffffffff);image.setAlpha(255);c.drawBitmap(b,new Rect(x,y,x+sw,y+sh),new RectF(0,0,getWidth(),getHeight()),image);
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
        if(art!=null)buttonArt(c,art,x,y,w,h);else{paint.setStyle(Paint.Style.FILL);paint.setColor(0xffeaddf6);c.drawRoundRect(x,y,x+w,y+h,10,10,paint);}
        label(c,name,x+w/2,y+h/2,strong?19:16,w-12,strong&&enabled?PAPER:INK);
        c.restore();
    }
    /** Preserve illustrated end caps; only the plain center is extended for long labels. */
    private void buttonArt(Canvas c,Bitmap b,float x,float y,float w,float h){
        if(w/h<=b.getWidth()/(float)b.getHeight()*1.12f){fit(c,b,x,y,w,h,1);return;}
        int sw=b.getWidth(),sh=b.getHeight(),cap=sw/3;float dw=Math.min(w*.46f,cap*h/sh);
        image.setColor(0xffffffff);image.setAlpha(255);
        c.drawBitmap(b,new Rect(0,0,cap,sh),new RectF(x,y,x+dw,y+h),image);
        c.drawBitmap(b,new Rect(cap,0,sw-cap,sh),new RectF(x+dw,y,x+w-dw,y+h),image);
        c.drawBitmap(b,new Rect(sw-cap,0,sw,sh),new RectF(x+w-dw,y,x+w,y+h),image);
    }
    private void card(Canvas c,int n,float x,float y,float w,float h){
        if(n<0){if(back!=null)bitmap(c,back,x,y,w,h,1);return;}
        if(cards==null)return;
        int col=n%13,row=n/13,cw=cards.getWidth()/13,ch=cards.getHeight()/4;
        image.setColor(0xffffffff);image.setAlpha(255);
        c.drawBitmap(cards,new Rect(col*cw,row*ch,(col+1)*cw,(row+1)*ch),new RectF(x,y,x+w,y+h),image);
    }
    private boolean playing(){return model.mode()==CasinoModel.POKER;}
    private boolean animating(){return animationAt!=0;}
    private PublicHand shownHand(){return playing()?new PublicHand(model.poker(),false):finalHand;}
    private void tag(Canvas c,String s,float x,float y,float w){paint.setStyle(Paint.Style.FILL);paint.setColor(0x7652326a);c.drawRoundRect(x-w/2,y-11,x+w/2,y+14,12,12,paint);paint.setColor(0xfff2dfc2);c.drawRoundRect(x-w/2,y-12,x+w/2,y+12,12,12,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1);paint.setColor(0xffcfaa67);c.drawRoundRect(x-w/2+1,y-11,x+w/2-1,y+11,11,11,paint);paint.setStyle(Paint.Style.FILL);label(c,s,x,y,14,w-12,INK);}
    private void surface(Canvas c,float x,float y,float w,float h,int color){paint.setStyle(Paint.Style.FILL);paint.setColor(0x35402c51);c.drawRoundRect(x,y+3,x+w,y+h+3,14,14,paint);paint.setColor(color);c.drawRoundRect(x,y,x+w,y+h,14,14,paint);}
    private float fraction(long now){return !animating()?1:Math.max(0,Math.min(1,(now-animationAt)/(float)animationDuration));}
    private void dealCard(Canvas c,int n,float x,float y,float w,float h,float t,Layout l){
        if(t<=0)return;if(t<1){float f=t*t*(3-2*t);x=l.center()-w/2+(x-l.center()+w/2)*f;y=l.dealerY+l.dealerH*.74f+(y-l.dealerY-l.dealerH*.74f)*f;}
        card(c,t<.66f?-1:n,x,y,w,h);
    }
    private void tableArt(Canvas c,Layout l){
        if(table==null)return;int sw=table.getWidth(),sh=table.getHeight(),a=Math.round(sh*.37f),b=Math.round(sh*.55f);
        float factor=l.tableW/sw,top=a*factor,bottom=(sh-b)*factor;
        image.setColor(0xffffffff);image.setAlpha(255);
        c.drawBitmap(table,new Rect(0,0,sw,a),new RectF(l.tableX,l.tableY,l.tableX+l.tableW,l.tableY+top),image);
        c.drawBitmap(table,new Rect(0,a,sw,b),new RectF(l.tableX,l.tableY+top,l.tableX+l.tableW,l.tableY+l.tableH-bottom),image);
        c.drawBitmap(table,new Rect(0,b,sw,sh),new RectF(l.tableX,l.tableY+l.tableH-bottom,l.tableX+l.tableW,l.tableY+l.tableH),image);
    }
    private void drawTable(Canvas c,Layout l,PublicHand p,long now){
        if((p==null?seats:p.seats)>2){drawMultiTable(c,l,p,now);return;}
        float cx=l.center(),cw=l.cardW,ch=cw*1.4f,holeW=l.wide?33:32,holeH=holeW*1.4f,progress=fraction(now);
        if(p==null){label(c,"等待发牌",cx,l.boardY+ch/2,23,l.tableW*.7f,PAPER);return;}
        tag(c,"龙娘 · "+money(p.stack1)+(p.button==1?"  D":""),cx-(l.wide?157:122),l.opponentY+holeH/2,l.wide?180:148);
        for(int k=0;k<2;k++){
            float t=animId==DEAL&&animating()?Math.min(1,(progress-k*.11f)*4):1;
            dealCard(c,animating()?-1:p.opponent[k],cx-(holeW+4)+k*(holeW+8),l.opponentY,holeW,holeH,t,l);
        }
        float boardStart=cx-(5*cw+4*7)/2;
        for(int k=0;k<5;k++){
            float x=boardStart+k*(cw+7);paint.setStyle(Paint.Style.FILL);paint.setColor(0x457aaf9a);c.drawRoundRect(x,l.boardY,x+cw,l.boardY+ch,7,7,paint);
            if(k<p.board.length){float t=animating()&&k>=boardBefore?Math.min(1,(progress-(k-boardBefore)*.11f)*3):1;dealCard(c,p.board[k],x,l.boardY,cw,ch,t,l);}
        }
        tag(c,STREETS[p.street]+" · 底池 "+money(p.pot),cx,l.boardY-14,Math.min(l.tableW*.70f,310));
        for(int k=0;k<2;k++){float t=animating()&&animId==DEAL?Math.min(1,(progress-.1f-k*.15f)*3):1;dealCard(c,p.player[k],cx-(holeW+4)+k*(holeW+8),l.playerY,holeW,holeH,t,l);}
        tag(c,"你 · "+money(p.stack0)+(p.button==0?"  D":""),cx+(l.wide?157:122),l.playerY+holeH*.35f,l.wide?180:148);if(!p.rank0.isEmpty())tag(c,p.rank0,cx+(l.wide?157:122),l.playerY+holeH*.82f,80);
        if(chip!=null&&p.pot>0)fit(c,chip,l.tableX+18,l.boardY+10,34,34,1);if(marker!=null)fit(c,marker,cx+(p.button==1?holeW+14:-holeW-48),p.button==1?l.opponentY+12:l.playerY+12,28,28,1);
    }
    private void drawMultiTable(Canvas c,Layout l,PublicHand p,long now){
        int count=p==null?seats:p.seats;
        float cx=l.center(),top=l.tableY+24,mid=l.tableY+111,bot=l.tableY+203,cell=l.wide?94:81;
        // 1–4 opponents across the far edge; others occupy the wings of the table.
        int topCount=Math.min(4,count-1);
        for(int i=1;i<count;i++){
            float x,y;if(i<=topCount){x=cx+(i-(topCount+1)/2f)*(cell+8);y=top;}
            else{int left=i-topCount-1;x=l.tableX+(left%2==0?cell/2+8:l.tableW-cell/2-8);y=mid+(left/2)*80;}
            seat(c,l,p,i,x,y,cell,now);
        }
        seat(c,l,p,0,cx,bot+18,l.wide?150:138,now);
        float cw=l.wide?46:42,ch=cw*1.4f,step=cw+5,start=cx-(5*cw+4*5)/2;
        float boardY=l.tableY+140;
        for(int k=0;k<5;k++){float x=start+k*step;paint.setStyle(Paint.Style.FILL);paint.setColor(0x457aaf9a);c.drawRoundRect(x,boardY,x+cw,boardY+ch,7,7,paint);
            if(p!=null&&k<p.board.length){float t=animating()&&k>=boardBefore?Math.min(1,(fraction(now)-(k-boardBefore)*.11f)*3):1;dealCard(c,p.board[k],x,boardY,cw,ch,t,l);}}
        tag(c,p==null?"等待发牌":STREETS[p.street]+" · 底池 "+money(p.pot),cx,boardY-15,Math.min(250,l.tableW*.60f));
    }
    private void seat(Canvas c,Layout l,PublicHand p,int i,float x,float y,float w,long now){
        String status=p==null?"":p.statuses[i];
        boolean folded="folded".equals(status),active="acting".equals(status);
        surface(c,x-w/2,y-3,w,i==0?87:72,folded?0xddccb6bd:active?0xfff9e3a6:0xeef8ead4);
        String name=i==0?"你":"AI "+i;
        if(p!=null){name=p.names[i]+(p.button==i?" · D":"")+(p.sb==i?" · SB":"")+(p.bb==i?" · BB":"");}
        label(c,name,x,y+7,l.wide?13:12,w-4,INK);
        if(p==null){label(c,"待入座",x,y+40,12,w-5,INK);return;}
        int[] hand=p.holes[i];float cw=i==0?34:21,ch=cw*1.4f;
        if(!folded)for(int k=0;k<2;k++){int n=k<hand.length?hand[k]:-1;float t=animating()&&animId==DEAL?Math.min(1,(fraction(now)-i*.025f-k*.07f)*4):1;dealCard(c,n,x-cw-2+k*(cw+4),y+15,cw,ch,t,l);}
        else label(c,"弃牌",x,y+30,13,w-4,INK);
        if(i==0&&!folded&&hand.length==2&&hand[0]>=0&&!animating()){for(int k=0;k<2;k++)label(c,CasinoModel.card(hand[k]),x+(k==0?-w*.37f:w*.37f),y+37,13,w*.23f,INK);}
        String stack=String.format(Locale.US,"%,d / %,d",p.stacks[i],p.commits[i]);
        label(c,stack,x,y+(i==0?72:57),12,w-4,INK);
        if("all_in".equals(status))label(c,"全下",x+w*.31f,y+35,11,w*.35f,INK);
    }
    private void lines(Canvas c,String[] lines,float x,float y,float dy,float max,float sz,int color){for(int k=0;k<lines.length;k++)label(c,lines[k],x,y+k*dy,sz,max,color);}
    private static final class Control{
        final int id;final String name;final float x,y,w,h;final boolean enabled,strong;
        Control(int id,String name,float x,float y,float w,float h,boolean enabled,boolean strong){this.id=id;this.name=name;this.x=x;this.y=y;this.w=w;this.h=h;this.enabled=enabled;this.strong=strong;}
        boolean contains(float px,float py){return px>=x&&px<x+w&&py>=y&&py<y+h;}
    }
    private void add(List<Control> cs,int id,String name,float x,float y,float w,float h,boolean e,boolean strong){cs.add(new Control(id,name,x,y,w,h,e,strong));}
    private float modalWidth(Layout l){return l.wide?600:438;}
    private float modalHeight(Layout l){return l.wide?390:414;}
    private float modalY(Layout l){return (l.h-modalHeight(l))/2;}
    private void normalizeRaise(CasinoModel.Poker p){if(p.canRaise(0)){if(raiseTo<p.minTo(0)||raiseTo>p.maxTo(0))raiseTo=p.minTo(0);}else raiseTo=0;}
    private List<Control> controls(Layout l){
        ArrayList<Control> cs=new ArrayList<>();
        if(resultOpen||rulesOpen||historyOpen){float y=modalY(l)+modalHeight(l)-48;add(cs,CLOSE,"关闭",l.w/2-85,y,170,38,true,true);if(resultOpen&&settled!=null&&settled.seats>2)add(cs,POTS,potsOpen?"返回结算":"分池明细",l.w/2+94,y,105,38,true,false);if(historyOpen){String[] history=history();add(cs,PREV,"上一页",l.w/2-185,y,90,38,historyPage>0,false);add(cs,NEXT,"下一页",l.w/2+95,y,90,38,(historyPage+1)*9<history.length,false);}return cs;}
        if(animating())return cs;
        add(cs,RULES,"ⓘ 规则",l.w-96,8,85,31,true,false);if(allowBack&&!playing())add(cs,BACK,"返回",12,8,80,31,true,false);else if(playing())add(cs,HISTORY,"行动记录",12,8,88,31,true,false);
        float x=l.controlX,y=l.controlY,w=l.controlW,half=(w-8)/2;
        if(playing()){
            CasinoModel.Poker p=model.poker();normalizeRaise(p);int due=p.toCall(0);
            add(cs,CALL,due==0?"过牌":"跟注 "+money(due),x+3,y+104,half-3,42,true,true);add(cs,FOLD,"弃牌",x+half+7,y+104,half-3,42,true,false);
            if(p.canRaise(0)){float cell=(w-15)/4;for(int k=0;k<8;k++)add(cs,ADJUST+k,ADJUSTS[k],x+3+(k%4)*cell,y+184+(k/4)*33,cell-3,30,true,false);
                add(cs,RAISE,"加注至 "+money(raiseTo),x+8,y+254,w-16,42,true,true);}
        }else{add(cs,SEAT_MINUS,"−",x+8,y+70,43,31,seats>2,false);add(cs,SEAT_PLUS,"+",x+w-51,y+70,43,31,seats<9,false);float cell=(w-12)/3;for(int k=0;k<6;k++)add(cs,STAKE+k,STAKES[k],x+3+(k%3)*cell,y+114+(k/3)*39,cell-4,35,true,false);
            boolean collect=model.pendingPayout()>0;add(cs,collect?COLLECT:DEAL,collect?"领取暂存":"坐下 · 发底牌",x+18,y+205,w-36,48,collect||model.canBet(care,stake),true);}
        return cs;
    }
    private void drawControls(Canvas c,Layout l){
        float x=l.controlX,y=l.controlY,w=l.controlW,cx=x+w/2;CasinoModel.Poker p=playing()?model.poker():null;
        surface(c,x,y,w,animating()?86:p==null?300:p.canRaise(0)?330:190,0xeefff5e6);
        if(animating()){label(c,"正在发牌…",cx,y+35,20,w-15,INK);return;}
        if(p==null){
            label(c,"桌上买入 · 上限 "+CasinoModel.initialCapText(care),cx,y+22,16,w-14,INK);label(c,money(stake),cx,y+48,24,w-14,INK);label(c,seats+" 人桌 · "+(seats-1)+" 位 NPC",cx,y+85,15,w-109,INK);
            if(model.pendingPayout()>0)label(c,"暂存返还 "+money(model.pendingPayout()),cx,y+266,14,w-15,INK);else label(c,model.canBet(care,stake)?"小盲 / 大盲 "+Math.max(1,stake/100)+" / "+Math.max(1,stake/100)*2:"钱包筹码不足",cx,y+266,14,w-14,INK);
        }else{
            normalizeRaise(p);String[] recent=p.actions.split(" · ");String turn=p.seats+" 人桌 · 轮到你行动";lines(c,new String[]{turn,"本轮投入：你 "+money(p.commit[0]),"对手合计 "+money(Math.max(0,p.pot-p.totalCommit[0])),"小盲 / 大盲 "+p.small+" / "+p.big+(p.seats>2?" · 筹码/投入":"")},cx,y+18,21,w-12,14,INK);
            if(p.canRaise(0))label(c,"最小 "+money(p.minTo(0))+" / 上限 "+money(p.maxTo(0)),cx,y+164,12,w-10,INK);else label(c,"当前无合法加注",cx,y+169,15,w-12,INK);
        }
        if(!hint.isEmpty())label(c,hint,cx,y+(p==null?288:p.canRaise(0)?318:183),14,w-10,INK);
    }
    private String[] history(){PublicHand p=shownHand();return p==null?new String[0]:p.actions.split(" · ");}
    private void modal(Canvas c,Layout l,long now){
        if(!resultOpen&&!rulesOpen&&!historyOpen)return;paint.setStyle(Paint.Style.FILL);paint.setColor(0x50000000);c.drawRect(-ox(l)/scale(l),-oy(l)/scale(l),(getWidth()-ox(l))/scale(l),(getHeight()-oy(l))/scale(l),paint);
        float w=modalWidth(l),h=modalHeight(l),x=(l.w-w)/2,y=modalY(l),cx=l.w/2;surface(c,x,y,w,h,0xfffdf1df);
        if(historyOpen){String[] a=history();label(c,"本手行动记录",cx,y+27,22,w-20,INK);int start=historyPage*9;for(int k=start;k<Math.min(a.length,start+9);k++)label(c,a[k],cx,y+59+(k-start)*28,16,w-24,INK);label(c,"第 "+(historyPage+1)+" / "+Math.max(1,(a.length+8)/9)+" 页",cx,y+h-65,13,w-20,INK);}else if(rulesOpen){
            label(c,"单挑德州扑克 · 规则",cx,y+27,22,w-24,INK);
            lines(c,new String[]{"NPC 有深浅筹码；按钮每手轮换。","翻前大盲后行动；双人桌小盲先行动。","翻牌三张、转牌一张、河牌一张，每街先烧牌。","过牌：无需跟注。跟注：补足本轮差额。","加注为本轮总下注额，受有效筹码限制。","最小加注遵循完整增量；允许不足最小额全下。","最佳五张比牌；全下产生边池，平局分池。","弃牌隐藏对手手牌；未投入底池的筹码返还。","收起窗口保留牌局，稍后可继续。","Tokens 仅限本地游戏，不可充值、提现或兑换。"},cx,y+65,27,w-20,15,INK);
        }else if(result!=null){
            long net=(long)result.received-result.spent;fit(c,dealer[net>0?2:3],x+10,y+12,Math.min(96,w*.20f),Math.min(96,w*.20f),1);label(c,net>0?"本手获胜":net<0?"本手结束":"本手持平",cx,y+26,24,w-24,INK);
            lines(c,new String[]{net>0?"净赢 +"+money(net):net<0?"净亏 −"+money(-net):"净收益 0 Tokens","买入 "+money(result.spent),"实际返还 "+money(result.received)},cx,y+55,22,w-20,17,INK);
            float cw=l.wide?45:42,ch=cw*1.4f;
            if(settled!=null&&settled.seats>2){if(potsOpen)potResult(c,settled,x,y,w);else multiResult(c,l,settled,x,y,w,h);}
            else if(finalHand!=null){PublicHand p=finalHand;label(c,"公共牌",cx,y+126,14,w-20,INK);
                float start=cx-(5*cw+4*5)/2;for(int k=0;k<p.board.length;k++)card(c,p.board[k],start+k*(cw+5),y+140,cw,ch);
                label(c,"你的底牌"+(p.rank0.isEmpty()?"":" · "+p.rank0),cx-w*.24f,y+224,14,w*.44f,INK);label(c,"对手"+(p.rank1.isEmpty()?" · 未摊牌":" · "+p.rank1),cx+w*.24f,y+224,14,w*.44f,INK);
                for(int k=0;k<2;k++){card(c,p.player[k],cx-w*.24f-cw-3+k*(cw+6),y+239,cw,ch);card(c,p.opponent[k],cx+w*.24f-cw-3+k*(cw+6),y+239,cw,ch);}
            }else label(c,"本手未摊牌 · 对手牌保持隐藏",cx,y+151,17,w-22,INK);
            if(celebrateAt!=0){float t=(now-celebrateAt)/(float)CELEBRATE_NS;if(t<1)bitmap(c,confetti,x+10,y+7,w-20,100,Math.max(0,Math.min(.55f,(1-t)*.8f)));}
        }
    }
    private void potResult(Canvas c,CasinoModel.PokerResult r,float x,float y,float w){
        label(c,"主池与边池 · 按有效投入分层",x+w/2,y+116,16,w-20,INK);
        for(int i=0;i<r.pots.size();i++){
            CasinoModel.PokerPot pot=r.pots.get(i);StringBuilder names=new StringBuilder();
            for(int who:pot.winners){if(names.length()>0)names.append("、");names.append(r.seatLabel(who));}
            float yy=y+140+i*20;label(c,(i==0?"主池":"边池 "+i)+" · "+money(pot.amount)+" → "+names,x+w/2,yy,14,w-18,INK);
        }
    }
    private void multiResult(Canvas c,Layout l,CasinoModel.PokerResult r,float x,float y,float w,float h){
        float cx=x+w/2,cw=27,ch=38,start=cx-(5*cw+4*5)/2;
        for(int k=0;k<r.board.size();k++)card(c,r.board.get(k),start+k*(cw+5),y+112,cw,ch);
        int cols=3;float cell=(w-16)/cols,dy=50;
        for(int i=0;i<r.seats;i++){
            float xx=x+8+(i%cols+.5f)*cell,yy=y+158+(i/cols)*dy;
            surface(c,xx-cell/2+2,yy,cell-4,47,0xffffe8c9);
            int[] hand=CasinoModel.listArray(r.holeCards(i));
            String rank=r.folded[i]?"弃牌":r.ranks[i]>=0?CasinoModel.POKER_RANKS[r.ranks[i]]:"未摊牌";
            label(c,r.seatLabel(i)+" · "+rank,xx,yy+8,11,cell-7,INK);
            if(hand.length>=2)for(int k=0;k<2;k++)card(c,hand[k],xx-cell/2+7+k*14,yy+17,12,17);
            label(c,(hand.length>=2?CasinoModel.card(hand[0])+" "+CasinoModel.card(hand[1])+" · ":"")+"赢 "+r.awards[i],xx+(hand.length>=2?10:0),yy+22,12,cell-(hand.length>=2?27:7),INK);
            label(c,"投入 "+r.contributions[i]+" · 退 "+r.refunds[i],xx,yy+38,10,cell-7,INK);
        }
        label(c,"底池（含边池） "+money(r.pot),cx,y+315,13,w-20,INK);
    }
    @Override protected void onDraw(Canvas c){
        Layout l=geometry();long now=System.nanoTime();advanceAnimation(now);
        if(!playing()&&!animating()&&!resultOpen)stake=CasinoModel.clampInitialBet(care,stake,2);
        cover(c,l.wide?bgWide:bgPortrait,l);c.save();c.translate(ox(l),oy(l));c.scale(scale(l),scale(l));
        PublicHand p=shownHand();tag(c,animating()&&result!=null?"结算完成 · 等待亮牌":"持有 "+money(care.coins),l.w/2,25,Math.min(280,l.w-205));
        float f=fraction(now);int pose=animating()?1:resultOpen&&result!=null&&result.received>result.spent?2:playing()?3:0;
        fit(c,dealer[pose],l.dealerX,l.dealerY+(animating()?(float)Math.sin(f*Math.PI)*-4:0),l.dealerH,l.dealerH,1);tableArt(c,l);
        drawTable(c,l,p,now);
        if(!resultOpen&&!rulesOpen&&!historyOpen){String[] remarks={"晚上好呀，爸爸。","桌上的小灯真好看呀。","不着急，先慢慢看看。"};String line=animating()?"稍等一下，小龙正在发牌呢。":playing()?"牌在这儿，慢慢想就好。":remarks[(int)((now/9000000000L)%remarks.length)];CasinoSpeechBubble.draw(getContext(),c,paint,font,line,l.wide?107:59,l.wide?68:90,l.wide?185:102,15,l.dealerX+l.dealerH*.48f,l.dealerY+l.dealerH*.32f);}
        if(l.wide&&p!=null&&!animating()){String[] recent=p.actions.split(" · ");if(recent.length>0)tag(c,recent[recent.length-1],l.controlX+l.controlW/2,l.controlY-18,l.controlW-4);}
        if(!resultOpen&&!rulesOpen&&!historyOpen)drawControls(c,l);
        label(c,"游戏 Tokens 不可充值或兑换",l.wide?l.controlX+l.controlW/2:l.w/2,l.wide?500:l.h-6,12,l.wide?l.controlW:l.w-15,PAPER);
        modal(c,l,now);for(Control b:controls(l))btn(c,b.id,b.name,b.x,b.y,b.w,b.h,b.enabled,b.strong);
        if(!assetsReady())label(c,"场景美术仍在加载",l.center(),l.tableY+20,14,l.tableW-10,PAPER);
        c.restore();if(attached&&(animating()||celebrateAt!=0))postInvalidateDelayed(33);
    }
    void advanceAnimation(long now){
        if(animationAt!=0&&now-animationAt>=animationDuration){animationAt=0;pressed=-1;pointerActive=false;if(result!=null){resultOpen=true;if(result.received>result.spent)celebrateAt=now;setContentDescription("本手结算，净收益 "+money((long)result.received-result.spent));}}
        if(celebrateAt!=0&&now-celebrateAt>=CELEBRATE_NS)celebrateAt=0;
    }
    private void doAction(int id,CasinoModel.Poker expected,int revision){
        hint="";
        if(id==POTS){potsOpen=!potsOpen;invalidate();return;}
        if(id==CLOSE){if(historyOpen)historyOpen=false;else if(rulesOpen)rulesOpen=false;else{resultOpen=false;potsOpen=false;celebrateAt=0;result=null;settled=null;finalHand=null;}invalidate();return;}
        if(id==HISTORY){historyPage=Math.max(0,(history().length-1)/9);historyOpen=true;invalidate();return;}if(id==PREV){historyPage--;invalidate();return;}if(id==NEXT){historyPage++;invalidate();return;}if(id==RULES){rulesOpen=true;invalidate();return;}if(id==BACK){actions.back();return;}
        if((id==SEAT_MINUS||id==SEAT_PLUS)&&!playing()){seats=Math.max(2,Math.min(9,seats+(id==SEAT_PLUS?1:-1)));invalidate();return;}
        if(id==COLLECT){if(actions.collect()<=0)hint="钱包空间不足";invalidate();return;}
        if(id>=STAKE&&id<STAKE+6){switch(id-STAKE){case 0:stake-=1000;break;case 1:stake-=100;break;case 2:stake=CasinoModel.MIN_BET;break;case 3:stake=care.coins/100*100;break;case 4:stake+=100;break;case 5:stake+=1000;break;}
            stake=CasinoModel.clampInitialBet(care,stake,2);invalidate();return;}
        CasinoModel.Poker previous=model.poker();
        if(id>=ADJUST&&id<ADJUST+8&&previous!=null&&previous.canRaise(0)){normalizeRaise(previous);int min=previous.minTo(0),max=previous.maxTo(0);
            switch(id-ADJUST){case 0:raiseTo-=100;break;case 1:raiseTo--;break;case 2:raiseTo=min;break;case 3:raiseTo=previous.current+previous.pot/2;break;case 4:raiseTo=max;break;case 5:raiseTo++;break;case 6:raiseTo+=100;break;case 7:raiseTo+=1000;break;}
            raiseTo=Math.max(min,Math.min(max,raiseTo));invalidate();return;}
        int priorBoard=previous==null?0:previous.board.size();Mutation m=actions.act(id,id==DEAL?stake:raiseTo,seats,expected,revision);
        if(m==null||!m.ok){hint="当前操作不可用";invalidate();return;}
        raiseTo=0;result=m.settlement;finalHand=null;settled=result==null?null:model.lastPokerResult();
        if(settled!=null)finalHand=new PublicHand(settled,previous==null?"":previous.actions);else if(result!=null&&previous!=null)finalHand=new PublicHand(previous,result.publicNumbers.length>0);
        int boardNow=playing()?model.poker().board.size():finalHand==null?0:finalHand.board.length;
        boardBefore=priorBoard;animId=id;animationAt=System.nanoTime();animationDuration=id==DEAL?720000000L:boardNow>priorBoard?680000000L:result!=null&&result.publicNumbers.length>0?500000000L:220000000L;
        invalidate();
    }
    private int hit(float x,float y,Layout l){for(Control b:controls(l))if(b.enabled&&b.contains(x,y))return b.id;return -1;}
    private int hitActual(float x,float y){Layout l=geometry();return hit((x-ox(l))/scale(l),(y-oy(l))/scale(l),l);}
    private int phase(){return historyOpen?5:rulesOpen?4:resultOpen?3:animating()?1:playing()?2:0;}
    @Override public boolean onTouchEvent(MotionEvent e){
        Layout l=geometry();float x=(e.getX()-ox(l))/scale(l),y=(e.getY()-oy(l))/scale(l);int a=e.getActionMasked();advanceAnimation(System.nanoTime());
        if(a==MotionEvent.ACTION_DOWN){downX=x;downY=y;dragged=false;pressPhase=phase();pressed=hit(x,y,l);pressHand=model.poker();pressRevision=pressHand==null?-1:pressHand.actionRevision;pointerActive=true;
            invalidate();return resultOpen||rulesOpen||historyOpen||animating()||pressed>=0;}
        if(a==MotionEvent.ACTION_POINTER_DOWN||a==MotionEvent.ACTION_POINTER_UP){dragged=true;pressed=-1;pointerActive=false;return true;}
        if(a==MotionEvent.ACTION_MOVE){if(Math.abs(x-downX)+Math.abs(y-downY)>8){dragged=true;pressed=-1;}invalidate();return true;}
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){int was=pressed;CasinoModel.Poker expected=pressHand;int revision=pressRevision;boolean accept=pointerActive&&pressPhase==phase()&&model.poker()==expected&&(expected==null||expected.actionRevision==revision);pointerActive=false;pressed=-1;pressHand=null;pressRevision=-1;
            if(a==MotionEvent.ACTION_UP&&accept&&!dragged&&was>=0&&was==hit(x,y,l))doAction(was,expected,revision);invalidate();return true;}return true;
    }
    float[] actionPoint(int id){Layout l=geometry();for(Control b:controls(l))if(b.id==id)return new float[]{ox(l)+scale(l)*(b.x+b.w/2),oy(l)+scale(l)*(b.y+b.h/2)};return new float[]{-100,-100};}
    boolean actionEnabled(int id){for(Control b:controls(geometry()))if(b.id==id)return b.enabled;return false;}
    boolean resultOpen(){return resultOpen;}boolean rulesOpen(){return rulesOpen;}boolean historyOpen(){return historyOpen;}boolean dealing(){return animating();}
    int[] visibleOpponent(){PublicHand p=shownHand();return p==null?new int[0]:animating()?new int[]{-1,-1}:p.opponent.clone();}
    int[][] visibleHoles(){PublicHand p=shownHand();if(p==null)return new int[0][];int[][] out=new int[p.seats][];for(int i=0;i<p.seats;i++)out[i]=animating()&&i>0?new int[]{-1,-1}:p.holes[i].clone();return out;}
    int[] visibleBoard(){PublicHand p=shownHand();return p==null?new int[0]:p.board.clone();}
    int raiseAmount(){return raiseTo;}int selectedSeats(){return seats;}
}