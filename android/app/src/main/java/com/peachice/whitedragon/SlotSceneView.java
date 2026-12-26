
package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import java.io.InputStream;
import java.util.*;

/** Illustrated cabinet. Reel motion is presentation only: the immutable round is already saved. */
final class SlotSceneView extends View {
    interface Actions { Round pull(int stake); long collect(); void back(); }
    static final class Round {
        final int[] symbols; final long spent,received;
        Round(int[] s,long spent,long received){
            if(s==null||s.length!=3)throw new IllegalArgumentException("slots symbols");
            symbols=s.clone();for(int x:symbols)if(x<0||x>=CasinoModel.SYMBOLS.length)throw new IllegalArgumentException("slots symbol");
            this.spent=spent;this.received=received;
        }
    }
    static final int MINUS1000=1,MINUS100=2,PLUS100=3,PLUS1000=4,LEVER=5,INFO=6,CLOSE=7,BACK=8,COLLECT=9;
    static final int INK=0xff4d3562,CREAM=0xfffff5e2,WHITE=0xffffffff,MUTED=0xff796482;
    static final long[] STOPS={850,1450,2050};
    static final long RESULT_AT=2460;
    final CareModel care;final CasinoModel model;final Actions actions;final CasinoArt art;final boolean showBack;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Typeface font;
    final Bitmap wideRoom,narrowRoom,machine,dealer,dealerAlt,lever,leverPulled,button,info,panel,win,loss;
    final Bitmap[] leaning=new Bitmap[4];
    final Bitmap[] reelArt=new Bitmap[6];
    final ArrayList<Control> controls=new ArrayList<>();
    Round round;int stake,pressed=-1,pressPhase=-1;boolean pointer,information,result;
    long started=-1,leverAt=-1,opened=SystemClock.uptimeMillis();String notice="";
    float scale=1,ox,oy,lw=360,lh=625,mx,my,mw,mh;
    SlotSceneGeometry geometry;
    static final class Control {final int id;final RectF r;final boolean enabled;
        Control(int i,float x,float y,float w,float h,boolean e){id=i;r=new RectF(x,y,x+w,y+h);enabled=e;}}
    SlotSceneView(Context c,CareModel care,CasinoModel model,CasinoArt art,int stake,boolean showBack,Actions a){
        super(c);this.care=care;this.model=model;this.art=art;this.actions=a;this.showBack=showBack;this.stake=clamp(stake);font=PetFonts.cute(c);
        wideRoom=load(c,"slots_bg_wide.png");narrowRoom=load(c,"slots_bg_portrait.png");machine=load(c,"slots_machine.png");
        dealer=load(c,"slots_dealer.png");dealerAlt=load(c,"slots_dealer_alt.png");
        for(int i=0;i<leaning.length;i++)leaning[i]=load(c,"slots_dealer_lean_"+i+".png");
        lever=load(c,"slots_lever.png");leverPulled=load(c,"slots_lever_pulled.png");
        for(int i=0;i<reelArt.length;i++)reelArt[i]=load(c,"slots_symbol_"+i+".png");
        button=load(c,"slots_button.png");info=load(c,"slots_info.png");
        panel=load(c,"blackjack_result_panel.png");win=load(c,"slots_dealer_happy.png");loss=load(c,"slots_dealer_sad.png");
        art.watch(this);setClickable(true);setFocusable(true);setContentDescription("机械老虎机。仅虚拟游戏 Tokens。调整本局筹码、拉杆开始，右上角规则。");
    }
    Bitmap load(Context c,String name){return CasinoSceneBitmapCache.load(c,name);}
    boolean wide(int width){return width/getResources().getDisplayMetrics().density>=580;}
    private void layoutFor(int w,int h){
        geometry=new SlotSceneGeometry(w,h,wide(w),machine==null?.75f:machine.getWidth()/(float)machine.getHeight());
        lw=geometry.lw;lh=geometry.lh;scale=geometry.scale;ox=geometry.ox;oy=geometry.oy;
        SlotSceneGeometry.Box box=geometry.cabinet;mx=box.x;my=box.y;mw=box.w;mh=box.h;
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){int width=MeasureSpec.getSize(widthSpec);if(width<=0)width=Math.round(350*getResources().getDisplayMetrics().density);setMeasuredDimension(resolveSize(width,widthSpec),resolveSize(Math.round(width*(wide(width)?600f/900:625f/360)),heightSpec));}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){layoutFor(w,h);pressed=-1;pointer=false;controls.clear();super.onSizeChanged(w,h,oldw,oldh);}
    void fill(int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);}
    void text(Canvas c,String s,float x,float y,float size,int color,float max){fill(color);p.setTypeface(font);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);float m=p.measureText(s);if(m>max)p.setTextSize(Math.max(6,size*max/m));Paint.FontMetrics f=p.getFontMetrics();c.drawText(s,x,y-(f.ascent+f.descent)/2,p);}
    void image(Canvas c,Bitmap b,float x,float y,float w,float h){if(b==null)return;fill(WHITE);c.drawBitmap(b,null,new RectF(x,y,x+w,y+h),p);}
    void contain(Canvas c,Bitmap b,float x,float y,float w,float h){if(b==null)return;float s=Math.min(w/b.getWidth(),h/b.getHeight()),bw=b.getWidth()*s,bh=b.getHeight()*s;image(c,b,x+(w-bw)/2,y+(h-bh)/2,bw,bh);}
    void cover(Canvas c,Bitmap b,float w,float h){if(b==null)return;float s=Math.max(w/b.getWidth(),h/b.getHeight()),bw=b.getWidth()*s,bh=b.getHeight()*s;image(c,b,(w-bw)/2,(h-bh)/2,bw,bh);}
    void rect(Canvas c,float x,float y,float w,float h,int color){fill(color);c.drawRect(x,y,x+w,y+h,p);}
    void addHit(int id,float x,float y,float w,float h,boolean enabled){controls.add(new Control(id,x,y,w,h,enabled));}
    void key(Canvas c,int id,String s,float x,float y,float w,float h,boolean enabled){
        addHit(id,x,y,w,h,enabled);Bitmap b=button;
        c.save();if(pressed==id)c.scale(.94f,.94f,x+w/2,y+h/2);
        if(b!=null){fill(WHITE);if(!enabled)p.setAlpha(145);c.drawBitmap(b,null,new RectF(x,y,x+w,y+h),p);p.setAlpha(255);}else{rect(c,x,y,w,h,0xffefddf5);}
        text(c,s,x+w/2,y+h/2,14,enabled?INK:MUTED,w-7);c.restore();
    }
    String n(long x){return String.format(Locale.US,"%,d",x);}
    int clamp(int x){return CasinoModel.clampInitialBet(care,x,100);}
    boolean spinning(){return started>=0&&!result;}
    boolean allowed(){return !spinning()&&!result&&!information&&model.canBet(care,stake);}
    int phase(){return information?3:result?2:spinning()?1:0;}
    void advance(long now){if(spinning()&&now-started>=RESULT_AT){result=true;pressed=-1;pointer=false;}}
    int stopped(long now){if(round==null)return 0;if(started<0||result)return 3;int n=0;for(long x:STOPS)if(now-started>=x)n++;return n;}
    int visibleSymbol(int i,long now){if(round==null)return -1;if(i<stopped(now))return round.symbols[i];return -1;}
    void symbol(Canvas c,int value,float x,float y,float w,float h){if(value<0)return;if(reelArt[value]!=null){contain(c,reelArt[value],x,y,w,h);return;}if(!art.draw(c,CasinoArt.CHERRY+value,x,y,x+w,y+h))text(c,CasinoModel.SYMBOLS[value],x+w/2,y+h/2,16,INK,w);}
    void reel(Canvas c,int i,float x,float y,float w,float h,long now){
        c.save();c.clipRect(x,y,x+w,y+h);rect(c,x,y,w,h,0xfffcf2de);
        int value=visibleSymbol(i,now);
        if(spinning()&&value<0){long t=Math.max(0,now-started);float offset=t%110/110f*h;int k=(int)(t/110+i*7);
            for(int j=-1;j<=1;j++)symbol(c,CasinoModel.REEL[Math.floorMod(k+j,CasinoModel.REEL.length)],x,y+j*h+offset,w,h);
        } else if(value>=0)symbol(c,value,x+3,y+3,w-6,h-6);
        else text(c,"—",x+w/2,y+h/2,26,MUTED,w);
        c.restore();
    }
    /** Stretch only the center of the authored button art; preserve the gold edge ornaments. */
    void balancePlaque(Canvas c,SlotSceneGeometry.Box r){
        if(button==null)return;
        int edge=Math.max(1,button.getWidth()/4),h=button.getHeight();
        float cap=Math.min(r.w*.25f,r.h*edge/h);
        fill(WHITE);
        c.drawBitmap(button,new Rect(0,0,edge,h),new RectF(r.x,r.y,r.x+cap,r.bottom()),p);
        c.drawBitmap(button,new Rect(edge,0,button.getWidth()-edge,h),new RectF(r.x+cap-.6f,r.y,r.right()-cap+.6f,r.bottom()),p);
        c.drawBitmap(button,new Rect(button.getWidth()-edge,0,button.getWidth(),h),new RectF(r.right()-cap,r.y,r.right(),r.bottom()),p);
    }
    Bitmap leaningPose(int i,Bitmap fallback){Bitmap b=leaning[i];return b==null?fallback:b;}
    void cabinet(Canvas c,long now){
        boolean wide=geometry.wide;
        boolean looking=spinning()||((now-opened)/3200)%3==1;
        int poseIndex=looking?1:0;
        SlotSceneGeometry.Box d=leaning[poseIndex]==null?geometry.fallbackDealer:geometry.dealer;
        Bitmap pose=leaningPose(poseIndex,looking?dealerAlt:dealer);
        // First draw the full-height casino dealer behind the machine. The cabinet
        // itself supplies the natural occlusion rather than shrinking her to fit.
        contain(c,pose,d.x,d.y,d.w,d.h);
        image(c,machine,mx,my,mw,mh);
        float[] starts={.195f,.403f,.615f},ends={.382f,.595f,.805f};
        for(int i=0;i<3;i++)reel(c,i,mx+mw*starts[i],my+mh*.332f,mw*(ends[i]-starts[i]),mh*.156f,now);
        // Single stake label on the cabinet plaque; the wallet is a separate,
        // readable balance below the machine, not another tiny line on the stake.
        text(c,"本局 "+n(stake)+" Tokens",mx+mw*.5f,my+mh*.606f,wide?17:16,INK,mw*.64f);
        SlotSceneGeometry.Box wallet=geometry.balance;
        balancePlaque(c,wallet);
        text(c,"持有 "+n(care.coins)+" Tokens",wallet.cx(),wallet.cy(),wide?16:15,INK,wallet.w-34);
        int[] small={MINUS100,PLUS100};String[] smallText={"−100","+100"};
        SlotSceneGeometry.Box[] buttons={geometry.minus100,geometry.plus100};
        for(int i=0;i<2;i++){
            SlotSceneGeometry.Box b=buttons[i];addHit(small[i],b.x,b.y,b.w,b.h,phase()==0);
            text(c,smallText[i],b.cx(),b.cy()+(pressed==small[i]?2:0),14,phase()==0?INK:MUTED,mw*.135f);
        }
        SlotSceneGeometry.Box b=geometry.minus1000;
        key(c,MINUS1000,"−1000",b.x,b.y,b.w,b.h,phase()==0);
        b=geometry.plus1000;key(c,PLUS1000,"+1000",b.x,b.y,b.w,b.h,phase()==0);
        SlotSceneGeometry.Box leverBox=geometry.lever,hit=geometry.leverHit;
        float lx=leverBox.x,ly=leverBox.y,ww=leverBox.w,hh=leverBox.h;
        addHit(LEVER,hit.x,hit.y,hit.w,hit.h,allowed());
        c.save();float t=leverAt<0?1:Math.min(1,(now-leverAt)/350f);
        float pull=(pressed==LEVER?.2f:(float)Math.sin(t*Math.PI))*.38f;
        if(leverPulled!=null&&(pressed==LEVER||t<.65f))contain(c,leverPulled,lx,ly,ww,hh);else {c.scale(1,1-pull,lx+ww/2,ly+hh);contain(c,lever,lx,ly,ww,hh);}c.restore();
        // The authored lever is self-explanatory. Do not print a redundant caption.
        long elapsed=Math.max(0,now-opened), speechTick=elapsed%12500;
        String remark=notice;
        if(remark.isEmpty()&&!spinning()&&speechTick>8500&&speechTick<11500)
            remark=new String[]{"小龙在这儿陪你看。","这台机器的星星真亮呀。","不着急，歇一会儿也好。"}[(int)(elapsed/12500%3)];
        if(!remark.isEmpty()&&!information&&!result)
            CasinoSpeechBubble.draw(getContext(),c,p,font,remark,geometry.bubbleX,geometry.bubbleY,geometry.bubbleWidth,wide?15:14,d.x+d.w*.45f,d.y+d.h*.28f);
    }
    void modal(Canvas c,long now){
        controls.clear();rect(c,0,0,lw,lh,0xb52b203b);float w=Math.min(lw-20,460),h=information?420:330,x=(lw-w)/2,y=(lh-h)/2;
        image(c,panel,x,y,w,h);
        if(information){
            text(c,"玩法与赔率",lw/2,y+132,22,INK,w-50);
            text(c,"每轴 16 个等概率停位 · 三轴独立",lw/2,y+153,14,INK,w-55);
            for(int i=0;i<6;i++){float yy=y+172+i*21;symbol(c,i,x+45,yy-11,22,22);text(c,CasinoModel.SYMBOLS[i]+" ×3 ("+new int[]{4,5,3,2,1,1}[i]+"/16)",x+w*.39f,yy,13,INK,w*.36f);text(c,"总返还 "+CasinoModel.SLOT_GROSS[i]+"倍",x+w*.72f,yy,14,INK,w*.34f);}
            text(c,"恰好两颗樱桃：返还本金；其他：0",lw/2,y+296,12,INK,w-50);
            text(c,"理论返还率 94.04% · Tokens 不可兑换",lw/2,y+313,12,INK,w-42);
            text(c,"投入 "+n(CasinoModel.MIN_BET)+"–"+CasinoModel.initialCapText(care)+"，每次调整 100 或 1000",lw/2,y+329,11,INK,w-42);
        }else if(round!=null){
            long net=round.received-round.spent;contain(c,net>=0?leaningPose(2,win):leaningPose(3,loss),x+w*.08f,y+86,w*.32f,100);
            text(c,net>0?"本局获胜":net==0?"本局持平":"本局未获胜",x+w*.66f,y+105,22,INK,w*.5f);
            for(int i=0;i<3;i++)symbol(c,round.symbols[i],x+w*.44f+i*w*.14f,y+126,w*.12f,39);
            text(c,"投入 "+n(round.spent)+" Tokens",lw/2,y+192,15,INK,w-35);
            text(c,"返还 "+n(round.received)+" Tokens",lw/2,y+216,15,INK,w-35);
            text(c,"净结果 "+(net>0?"+":"")+n(net)+" Tokens",lw/2,y+240,17,INK,w-35);
        }
        key(c,CLOSE,"关闭",lw/2-65,y+h-58,130,40,true);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);long now=SystemClock.uptimeMillis();advance(now);if(!spinning()&&!result)stake=clamp(stake);layoutFor(getWidth(),getHeight());controls.clear();
        c.drawColor(0xff715678);c.save();cover(c,wide(getWidth())?wideRoom:narrowRoom,getWidth(),getHeight());c.translate(ox,oy);c.scale(scale,scale);
        cabinet(c,now);
        if(showBack)key(c,BACK,"返回",8,8,63,34,!spinning());
        if(info!=null)contain(c,info,lw-48,8,38,38);else text(c,"i",lw-29,27,22,CREAM,36);
        addHit(INFO,lw-48,8,38,38,!spinning()&&!result);
        if(model.pendingPayout()>0&&!spinning()&&!result)key(c,COLLECT,"领取暂存 "+n(model.pendingPayout()),lw/2-95,48,190,34,true);
        if(information||result)modal(c,now);c.restore();
        if(spinning()||(pressed==LEVER)||(leverAt>=0&&now-leverAt<350))postInvalidateOnAnimation();
        else if(!information&&!result)postInvalidateDelayed(900);
    }
    Control hit(float x,float y){x=(x-ox)/scale;y=(y-oy)/scale;for(int i=controls.size()-1;i>=0;i--){Control b=controls.get(i);if(b.enabled&&b.r.contains(x,y))return b;}return null;}
    RectF controlBounds(int id){for(Control b:controls)if(b.id==id)return new RectF(ox+b.r.left*scale,oy+b.r.top*scale,ox+b.r.right*scale,oy+b.r.bottom*scale);return null;}
    boolean assetsReady(){for(Bitmap b:reelArt)if(b==null)return false;for(Bitmap b:leaning)if(b==null)return false;return leverPulled!=null&&machine!=null&&wideRoom!=null&&narrowRoom!=null&&dealer!=null&&dealerAlt!=null&&win!=null&&loss!=null&&lever!=null&&button!=null&&info!=null&&panel!=null;}
    private void select(int id){
        if(id==CLOSE){if(information)information=false;else if(result){result=false;started=-1;round=null;}notice="";return;}
        if(id==BACK&&!spinning()){actions.back();return;}
        if(id==INFO&&phase()==0){information=true;return;}
        if(phase()!=0)return;
        if(id==COLLECT){actions.collect();return;}
        if(id==MINUS1000)stake=clamp(stake-1000);else if(id==MINUS100)stake=clamp(stake-100);
        else if(id==PLUS100)stake=clamp(stake+100);else if(id==PLUS1000)stake=clamp(stake+1000);
        else if(id==LEVER&&allowed()){
            Round r=actions.pull(stake);
            if(r==null){notice=model.pendingPayout()>0?"还有一笔暂存筹码没领呢。":"这次的筹码不太够呀，先停一下吧。";return;}
            round=r;started=SystemClock.uptimeMillis();leverAt=started;
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int a=e.getActionMasked();int ph=phase();
        if(a==MotionEvent.ACTION_DOWN){Control b=hit(e.getX(),e.getY());pointer=true;pressed=b==null?-1:b.id;pressPhase=ph;intercept(true);invalidate();return true;}
        if(a==MotionEvent.ACTION_POINTER_DOWN||a==MotionEvent.ACTION_CANCEL){pointer=false;pressed=-1;intercept(false);invalidate();return true;}
        if(a==MotionEvent.ACTION_MOVE){if(pressed!=LEVER){Control b=hit(e.getX(),e.getY());if(b==null||b.id!=pressed)pressed=-1;}invalidate();return true;}
        if(a==MotionEvent.ACTION_UP){Control b=hit(e.getX(),e.getY());int id=pressed;boolean valid=pointer&&pressPhase==ph&&id>=0&&(b!=null&&b.id==id||id==LEVER&&allowed()&&controlBounds(LEVER)!=null&&e.getY()>=controlBounds(LEVER).top&&e.getY()<=controlBounds(LEVER).bottom+40*scale&&Math.abs(e.getX()-controlBounds(LEVER).centerX())<45*scale);
            pointer=false;pressed=-1;intercept(false);if(valid){select(id);performClick();}invalidate();return true;}
        return true;
    }
    private void intercept(boolean disallow){if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(disallow);}
    @Override public boolean performClick(){super.performClick();return true;}
}
