package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.io.InputStream;
import java.util.*;

/** Original illustrated dice parlor. Presentation never samples dice or settles a round. */
final class DiceSceneView extends View {
    interface Actions {
        DiceRevealState.Round shake(int type,int index,int stake,String betName);
        long collect();
        void back();
    }
    static final int TYPE=100,PREV=1,NEXT=2,PREV5=3,NEXT5=4,MINUS100=5,PLUS100=6,MINUS1000=7,PLUS1000=8,
        MINIMUM=9,MAXIMUM=10,SHAKE=11,STOP=12,COLLECT=13,BACK=14,DISMISS=15;
    static final int INK=0xff4d3562,SOFT=0xff785d86,CREAM=0xfffff9ed,GOLD=0xffc3984b,PLUM=0xff77559b,
        WHITE=0xfffffefe,PINK=0xfff0dbe9,DISABLED=0xffe1dbe8,WIN=0xff47765b,LOSS=0xff9b5365;
    private final Context ctx;
    final CareModel care;
    final CasinoModel model;
    final Actions actions;
    final boolean showBack;
    final DiceRevealState reveal=new DiceRevealState();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Typeface font;
    private final Bitmap wideRoom,narrowRoom,table,cup,tray,face,modal,buttonNormal,buttonPrimary,buttonDisabled;
    private final Bitmap[] dealer=new Bitmap[4];
    private final List<Control> controls=new ArrayList<>();
    private float scale=1,ox,oy;
    private Layout layout=new Layout(false);
    private int type,index,stake,pressed=-1;
    private long shakeAt,resultAt;
    private String notice="";
    static final class Layout {
        final float w,h;
        final boolean wide;
        Layout(boolean wide){this.wide=wide;w=wide?780:360;h=wide?530:740;}
    }
    static final class Control {
        final int id;final RectF rect;final boolean enabled;
        Control(int id,float x,float y,float w,float h,boolean enabled){this.id=id;rect=new RectF(x,y,x+w,y+h);this.enabled=enabled;}
    }
    DiceSceneView(Context ctx,CareModel care,CasinoModel model,int stake,boolean showBack,Actions actions){
        super(ctx);
        this.ctx=ctx;this.care=care;this.model=model;this.actions=actions;this.showBack=showBack;
        this.stake=CasinoModel.clampInitialBet(care,stake,100);
        font=PetFonts.cute(ctx);
        wideRoom=load("dice_bg_wide.png");narrowRoom=load("dice_bg_portrait.png");
        table=load("dice_table.png");cup=load("dice_cup.png");tray=load("dice_tray.png");face=load("dice_face.png");
        for(int i=0;i<4;i++)dealer[i]=load("dice_dealer_"+i+".png");
        modal=load("blackjack_result_panel.png");buttonNormal=load("blackjack_button_normal.png");
        buttonPrimary=load("blackjack_button_primary.png");buttonDisabled=load("blackjack_button_disabled.png");
        setClickable(true);setFocusable(true);setContentDescription("三骰骰宝。本地不可兑换 Tokens；选择类别和项目，按摇骰开始，点停止开盅揭晓结果。");
    }
    private Bitmap load(String name){return CasinoSceneBitmapCache.load(ctx,name);}
    private boolean wideFor(int width){return width/getResources().getDisplayMetrics().density>=580;}
    private void layoutFor(int w,int h){
        layout=new Layout(wideFor(w));scale=Math.max(.01f,Math.min(w/layout.w,h/layout.h));
        ox=(w-layout.w*scale)/2;oy=(h-layout.h*scale)/2;
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){layoutFor(w,h);controls.clear();super.onSizeChanged(w,h,oldw,oldh);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){int width=MeasureSpec.getSize(widthSpec);if(width<=0)width=Math.round(350*getResources().getDisplayMetrics().density);Layout l=new Layout(wideFor(width));setMeasuredDimension(resolveSize(width,widthSpec),resolveSize(Math.round(width*l.h/l.w),heightSpec));}
    private void fill(int color){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.FILL);}
    private void rect(Canvas c,float x,float y,float w,float h,float radius,int color){fill(color);c.drawRoundRect(x,y,x+w,y+h,radius,radius,p);}
    private void circle(Canvas c,float x,float y,float r,int color){fill(color);c.drawCircle(x,y,r,p);}
    private void line(Canvas c,float x,float y,float xx,float yy,int color,float width){fill(color);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,xx,yy,p);}
    private void text(Canvas c,String s,float x,float y,float size,int color,boolean center,float max){
        fill(color);p.setTypeface(font);p.setTextSize(size);p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);
        if(max>0){float measured=p.measureText(s);if(measured>max)p.setTextSize(Math.max(8,size*max/measured));}c.drawText(s,x,y,p);
    }
    private void image(Canvas c,Bitmap b,float x,float y,float w,float h){
        if(b==null)return;fill(WHITE);c.drawBitmap(b,null,new RectF(x,y,x+w,y+h),p);
    }
    private void contain(Canvas c,Bitmap b,float x,float y,float w,float h){
        if(b==null)return;float s=Math.min(w/b.getWidth(),h/b.getHeight());float bw=b.getWidth()*s,bh=b.getHeight()*s;
        image(c,b,x+(w-bw)/2,y+(h-bh)/2,bw,bh);
    }
    private void panel(Canvas c,float x,float y,float w,float h){
        rect(c,x,y+3,w,h,15,0x34533c68);rect(c,x,y,w,h,15,GOLD);rect(c,x+1.4f,y+1.4f,w-2.8f,h-2.8f,14,0xfffcf6ef);
    }
    private void button(Canvas c,int id,String label,float x,float y,float w,float h,boolean enabled,boolean strong){
        controls.add(new Control(id,x,y,w,h,enabled));
        int base=enabled?(strong?PLUM:0xfff0e5f3):DISABLED;
        rect(c,x,y+2,w,h,9,0x33624468);rect(c,x,y,w,h,9,base);
        Bitmap art=enabled?(strong?buttonPrimary:buttonNormal):buttonDisabled;
        if(art!=null)image(c,art,x,y,w,h);
        if(pressed==id&&enabled)rect(c,x+1,y+1,w-2,h-2,8,0x2263478a);
        text(c,label,x+w/2,y+h/2+4,13,enabled&&strong?WHITE:enabled?INK:SOFT,true,w-8);
    }
    private List<CasinoModel.DiceBet> bets(){return CasinoModel.diceBets(type);}
    private CasinoModel.DiceBet bet(){List<CasinoModel.DiceBet> b=bets();index=Math.max(0,Math.min(index,b.size()-1));return b.get(index);}
    private String n(long value){return String.format(Locale.US,"%,d",value);}
    private boolean allowed(){return reveal.ready()&&model.canBet(care,stake);}
    private void die(Canvas c,int value,float x,float y,float size){
        if(face!=null)image(c,face,x,y,size,size);else{rect(c,x,y,size,size,7,GOLD);rect(c,x+2,y+2,size-4,size-4,6,CREAM);}
        // Exact deterministic standard pip geometry on a generated blank ivory face.
        float a=x+size*.30f,b=x+size*.70f,m=x+size*.50f,top=y+size*.30f,mid=y+size*.48f,bot=y+size*.66f,r=size*.066f;
        if(value==1||value==3||value==5)circle(c,m,mid,r,PLUM);
        if(value>=2){circle(c,a,top,r,PLUM);circle(c,b,bot,r,PLUM);}
        if(value>=4){circle(c,b,top,r,PLUM);circle(c,a,bot,r,PLUM);}
        if(value==6){circle(c,a,mid,r,PLUM);circle(c,b,mid,r,PLUM);}
    }
    private void stage(Canvas c,float x,float y,float w,float h,long now){
        float cx=x+w/2;
        rect(c,x,y,w,h,17,0x15fff7ff);
        boolean moving=reveal.shaking();DiceRevealState.Round round=reveal.revealed();
        int pose=poseFor(now);
        float t=moving?(now-shakeAt)/1000f:0;
        float dw=Math.min(w*.68f,h*.70f),dy=y+16+(moving?(float)Math.sin(t*12)*2.5f:0);
        c.save();
        if(moving)c.rotate((float)Math.sin(t*10)*2.8f,cx,dy+dw*.55f);
        contain(c,dealer[pose],cx-dw/2,dy,dw,dw);
        c.restore();
        float tableY=y+h*.57f,tableH=h*.28f;
        if(table!=null)image(c,table,x+3,tableY,w-6,tableH);else rect(c,x+3,tableY,w-6,tableH,30,0xffb78bbf);
        float trayW=Math.min(w*.52f,180),trayH=tableH*.66f;
        contain(c,tray,cx-trayW/2,tableY+3,trayW,trayH);
        if(round!=null){
            int[] f=round.faces();float size=Math.min(32,trayW/4);
            for(int i=0;i<3;i++)die(c,f[i],cx-1.5f*size+i*size,tableY+trayH*.19f,size);
        } else if(dealer[pose]==null)contain(c,cup,cx-tableH*.33f,tableY-tableH*.28f+(moving?(float)Math.sin(t*16)*2:0),tableH*.66f,tableH*.88f);
        String status=moving?"听，骰子在盅里叮当响呢。":round!=null?"喏，三颗骰子都在这里了。":reveal.stage()==DiceRevealState.FAILED?"结算异常，请关闭页面后查看记录":"骰盅放好啦，爸爸慢慢看。";
        if(reveal.stage()==DiceRevealState.FAILED){rect(c,x+15,y+h-34,w-30,28,13,0xfffcf2df);text(c,status,cx,y+h-16,13,INK,true,w-42);}
        else if(round==null)CasinoSpeechBubble.draw(getContext(),c,p,font,status,x+(layout.wide?62:54),y+14,layout.wide?116:100,14,cx,dy+dw*.32f);
    }
    private void controls(Canvas c,float x,float y,float w,float h){
        panel(c,x,y,w,h);
        boolean ready=reveal.ready();float inner=w-24,l=x+12,cy=y+12;
        text(c,"选择押注",l,cy+14,16,INK,false,inner);cy+=22;
        float cw=(inner-9)/4;
        for(int i=0;i<CasinoModel.DICE_TYPES.length;i++){
            button(c,TYPE+i,CasinoModel.DICE_TYPES[i],l+(i%4)*(cw+3),cy+(i/4)*34,cw,30,ready,i==type);
        }
        cy+=((CasinoModel.DICE_TYPES.length+3)/4)*34+6;
        CasinoModel.DiceBet b=bet();int count=bets().size();
        rect(c,l,cy,inner,48,10,0xffefe1f4);
        text(c,b.name,l+inner/2,cy+18,15,INK,true,inner-10);
        String odds=type==7?"命中 1 / 2 / 3 颗：净赢 1 / 2 / 3 倍":"净赢 "+b.net+" : 1（未含本金）";
        if(type==0||type==1)odds+=" · 三同号通输";text(c,odds,l+inner/2,cy+37,12,SOFT,true,inner-10);cy+=53;
        float nw=(inner-9)/4;
        button(c,PREV5,"−5",l,cy,nw,28,ready&&count>1,false);button(c,PREV,"‹",l+nw+3,cy,nw,28,ready&&count>1,false);
        button(c,NEXT,"›",l+(nw+3)*2,cy,nw,28,ready&&count>1,false);button(c,NEXT5,"+5",l+(nw+3)*3,cy,nw,28,ready&&count>1,false);
        text(c,(index+1)+" / "+count,l+inner/2,cy+42,11,SOFT,true,inner);cy+=49;
        text(c,"筹码 "+n(stake)+" / 上限 "+CasinoModel.initialCapText(care),l+inner/2,cy+17,13,INK,true,inner);cy+=23;
        button(c,MINUS1000,"−1,000",l,cy,nw,30,ready,false);button(c,MINUS100,"−100",l+nw+3,cy,nw,30,ready,false);
        button(c,PLUS100,"+100",l+(nw+3)*2,cy,nw,30,ready,false);button(c,PLUS1000,"+1,000",l+(nw+3)*3,cy,nw,30,ready,false);cy+=34;
        button(c,MINIMUM,"最小",l,cy,(inner-4)/2,28,ready,false);button(c,MAXIMUM,"最大",l+(inner+4)/2,cy,(inner-4)/2,28,ready,false);cy+=36;
        float actionW=Math.min(inner,180),actionX=l+(inner-actionW)/2;
        if(reveal.shaking())button(c,STOP,"停止开盅",actionX,cy,actionW,38,true,true);
        else button(c,SHAKE,"摇三颗骰子",actionX,cy,actionW,38,allowed(),true);
        cy+=42;
        if(model.pendingPayout()>0&&!reveal.shaking()&&ready){
            button(c,COLLECT,"领取暂存 "+n(model.pendingPayout())+" Tokens",l,cy,inner,26,true,false);cy+=29;
        }
        if(!notice.isEmpty())text(c,notice,l+inner/2,cy+12,11,LOSS,true,inner);
        else text(c,"216 种等可能骰面组合 · 开盅时机不影响结果",l+inner/2,cy+12,10,SOFT,true,inner);
    }
    private void popup(Canvas c,long now){
        DiceRevealState.Round r=reveal.revealed();if(r==null)return;
        controls.clear();
        rect(c,0,0,layout.w,layout.h,0,0xb333263f);
        float w=Math.min(layout.w-24,420),h=310,x=(layout.w-w)/2,y=(layout.h-h)/2;
        panel(c,x,y,w,h);
        if(modal!=null)image(c,modal,x+8,y+38,w-16,h-47);
        String status=r.net()>0?"本轮获胜":r.net()==0?"本轮持平":"本轮未命中";
        text(c,status,x+w/2,y+29,24,r.net()>0?WIN:r.net()<0?LOSS:INK,true,w-24);
        int[] f=r.faces();float size=52;
        for(int i=0;i<3;i++)die(c,f[i],x+w/2-1.5f*size-8+i*(size+8),y+65,size);
        text(c,"骰面 "+f[0]+" · "+f[1]+" · "+f[2]+"    合计 "+r.total(),x+w/2,y+133,15,INK,true,w-30);
        text(c,"押注 "+r.betName,x+w/2,y+152,13,INK,true,w-30);
        text(c,"本轮筹码 "+n(r.spent)+" Tokens",x+w/2,y+173,13,SOFT,true,w-24);
        text(c,"总返还 "+n(r.received)+" Tokens",x+w/2,y+193,14,INK,true,w-24);
        String net=(r.net()>0?"+":"")+n(r.net());
        text(c,"净结果 "+net+" Tokens",x+w/2,y+219,20,r.net()>0?WIN:r.net()<0?LOSS:INK,true,w-24);
        text(c,"已在摇骰开始时结算 · 开盅只显示结果",x+w/2,y+239,10,SOFT,true,w-24);
        button(c,DISMISS,"知道了",x+(w-155)/2,y+260,155,34,true,true);
        if(r.net()>0&&now-resultAt<660){
            float t=(now-resultAt)/660f;
            // One short, neutral and decorative confetti reveal, not a repeating wager cue.
            for(int i=0;i<12;i++){float q=(i/11f);float xx=x+8+q*(w-16),yy=y+4+(float)Math.sin(i*2.2)*5+t*(35+i%3*9);circle(c,xx,yy,2.5f,(i%2==0?0x66d2ac5c:0x66c69ade));}
        }
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);long now=SystemClock.uptimeMillis();
        if(reveal.ready())stake=CasinoModel.clampInitialBet(care,stake,100);
        layoutFor(getWidth(),getHeight());controls.clear();
        c.drawColor(0xffd7c7df);c.save();c.translate(ox,oy);c.scale(scale,scale);
        image(c,layout.wide?wideRoom:narrowRoom,0,0,layout.w,layout.h);
        rect(c,8,8,layout.w-16,44,13,0xedfff4e4);
        if(showBack)text(c,"三骰骰宝",18,27,20,INK,false,130);
        String money=reveal.shaking()?"结算已锁定 · 等待开盅":"筹码 "+n(care.coins)+" Tokens";
        text(c,money,showBack?layout.w-130:layout.w/2,showBack?36:35,showBack?13:17,INK,true,showBack?140:layout.w-26);
        if(showBack)button(c,BACK,"返回",layout.w-58,12,43,28,reveal.ready()||reveal.stage()==DiceRevealState.FAILED,false);
        float cardH=(model.pendingPayout()>0&&reveal.ready())?398:370;
        if(layout.wide){stage(c,8,57,386,layout.h-84,now);controls(c,402,57+(layout.h-84-cardH)/2,370,cardH);}
        else{stage(c,8,56,344,254,now);controls(c,8,313,344,cardH);}
        text(c,"本地娱乐 · Tokens 不可充值、提现或兑换现实财物",layout.w/2,layout.h-5,10,WHITE,true,layout.w-15);
        if(reveal.showingResult())popup(c,now);
        c.restore();
        if(reveal.shaking()||(reveal.showingResult()&&now-resultAt<660))postInvalidateOnAnimation();
    }
    private Control hit(float px,float py){
        float x=(px-ox)/scale,y=(py-oy)/scale;
        for(int i=controls.size()-1;i>=0;i--){Control b=controls.get(i);if(b.enabled&&x>=b.rect.left&&x<=b.rect.right&&y>=b.rect.top&&y<=b.rect.bottom)return b;}
        return null;
    }
    RectF controlBounds(int id){for(Control b:controls)if(b.id==id)return new RectF(ox+b.rect.left*scale,oy+b.rect.top*scale,ox+b.rect.right*scale,oy+b.rect.bottom*scale);return null;}
    boolean assetsReady(){if(wideRoom==null||narrowRoom==null||table==null||cup==null||tray==null||face==null)return false;for(Bitmap b:dealer)if(b==null)return false;return true;}
    int poseFor(long now){if(reveal.showingResult())return 3;if(!reveal.shaking())return 0;int frame=(int)(Math.max(0,now-shakeAt)/120)%4;return frame==0?1:frame==2?2:0;}
    long shakeStart(){return shakeAt;}
    boolean shaking(){return reveal.shaking();}
    boolean resultVisible(){return reveal.showingResult();}
    int[] revealedFaces(){DiceRevealState.Round r=reveal.revealed();return r==null?null:r.faces();}
    private int clampStake(int value){return CasinoModel.clampInitialBet(care,value,100);}
    private void select(int id) {
        if(id==STOP){if(reveal.stop()){resultAt=SystemClock.uptimeMillis();notice="";}return;}
        if(id==DISMISS){reveal.dismiss();notice="";return;}
        if(id==BACK){if(reveal.ready()||reveal.stage()==DiceRevealState.FAILED)actions.back();return;}
        if(!reveal.ready())return;
        notice="";
        if(id>=TYPE&&id<TYPE+CasinoModel.DICE_TYPES.length){type=id-TYPE;index=0;return;}
        int count=bets().size();
        switch(id){
            case PREV:index=Math.floorMod(index-1,count);break;
            case NEXT:index=Math.floorMod(index+1,count);break;
            case PREV5:index=Math.floorMod(index-5,count);break;
            case NEXT5:index=Math.floorMod(index+5,count);break;
            case MINUS100:stake=clampStake(stake-100);break;
            case PLUS100:stake=clampStake(stake+100);break;
            case MINUS1000:stake=clampStake(stake-1000);break;
            case PLUS1000:stake=clampStake(stake+1000);break;
            case MINIMUM:stake=CasinoModel.MIN_BET;break;
            case MAXIMUM:stake=clampStake(care.coins/100*100);break;
            case COLLECT:if(actions.collect()==0)notice="钱包空间不足";break;
            case SHAKE:
                if(!allowed()){notice="筹码不足或有暂存返还";break;}
                CasinoModel.DiceBet chosen=bet();
                if(reveal.begin(()->actions.shake(type,index,stake,chosen.name)))shakeAt=SystemClock.uptimeMillis();
                else notice=reveal.stage()==DiceRevealState.FAILED?"本轮结算异常，请退出查看记录":"筹码不足或有暂存返还";
                break;
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            Control b=hit(e.getX(),e.getY());pressed=b==null?-1:b.id;
            if(pressed>=0)intercept(true);invalidate();return pressed>=0||reveal.showingResult();
        }
        if(a==MotionEvent.ACTION_MOVE){Control b=hit(e.getX(),e.getY());if(b==null||b.id!=pressed){pressed=-1;invalidate();}return true;}
        if(a==MotionEvent.ACTION_UP){Control b=hit(e.getX(),e.getY());int chosen=pressed;pressed=-1;intercept(false);
            if(b!=null&&b.id==chosen){select(chosen);invalidate();performClick();}return true;}
        if(a==MotionEvent.ACTION_CANCEL){pressed=-1;intercept(false);invalidate();return true;}
        return true;
    }
    private void intercept(boolean disallow){if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(disallow);}
    @Override public boolean performClick(){super.performClick();return true;}
}
