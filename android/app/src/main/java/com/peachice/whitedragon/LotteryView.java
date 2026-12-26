package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import android.view.MotionEvent;
import java.security.SecureRandom;
import java.util.*;
import java.util.function.LongSupplier;

/** Physical ticket counter and a scratchable surface, sharing the durable lottery ledger. */
final class LotteryView extends View {
    static final int INFO=20,HISTORY=21,CLERK=22,ERASE=23,CLEAR=24,BUY=25,CLOSE=26,REVEAL=27;
    static final int SCENE_BASE=0xfffff2e8,SCENE_TINT=0x24fff7e8,MODAL_SCRIM=0x38000000;
    static final int INK=0xff603b55,RED=0xffa6425d,BLUE=0xff375b9a,MUTED=0xff836875,WHITE=0xffffffff;
    private final CareModel care;private final WorkshopEconomy workshop;private final Runnable save;
    private final ActivityResultSink sink;private final LotteryModel lottery;private final LongSupplier clock;
    private final Random rng=new SecureRandom();private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    // Bitmaps must never inherit text, selection, modal or foil paint state.
    private final Paint bitmapPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Typeface font;private final LotteryInput input=new LotteryInput();private final ScratchGrid grid=new ScratchGrid();
    private final Bitmap[] dealerFace=new Bitmap[4],scratchFace=new Bitmap[4];
    private final Bitmap[] dealer=new Bitmap[4],scratchDealer=new Bitmap[4],reward=new Bitmap[4];
    private final Bitmap backgroundWide,backgroundPortrait,machine,keyRed,keyBlue,keyBuy,panel,info,scratchTicket,foil,board,paper,button;
    private final ArrayList<Control> controls=new ArrayList<>();
    private LotteryStageGeometry g;private boolean scratch,scratching,information,historical,claimResult;
    private int pressed=-1;private String notice="";private long noticeAt,opened=SystemClock.uptimeMillis(),printedAt;
    private long historyChecked=-1;private List<Long> history=Collections.emptyList();private LotteryModel.BallDraw[] historicalDraws={};
    private LotteryModel.Ticket printed;private LotteryModel.Outcome outcome,claimed;
    static final class Control {final int id;final LotteryStageGeometry.Box b;final boolean enabled;Control(int id,LotteryStageGeometry.Box b,boolean enabled){this.id=id;this.b=b;this.enabled=enabled;}}
    LotteryView(Context c,CareModel care,WorkshopEconomy workshop,Runnable save){this(c,care,workshop,new LotteryModel(),save,r->{},System::currentTimeMillis);}
    LotteryView(Context c,CareModel care,WorkshopEconomy workshop,Runnable save,ActivityResultSink sink){this(c,care,workshop,new LotteryModel(),save,sink,System::currentTimeMillis);}
    LotteryView(Context c,CareModel care,WorkshopEconomy workshop,LotteryModel model,Runnable save,ActivityResultSink sink){this(c,care,workshop,model,save,sink,System::currentTimeMillis);}
    LotteryView(Context c,CareModel care,WorkshopEconomy workshop,LotteryModel model,Runnable save,ActivityResultSink sink,LongSupplier clock){
        super(c);this.care=care;this.workshop=workshop;this.lottery=model;this.save=save;this.sink=sink;this.clock=clock;font=PetFonts.cute(c);
        backgroundWide=loadOr(c,"lottery_counter_wide.png","district_lottery_wide.webp");backgroundPortrait=loadOr(c,"lottery_counter_portrait.png","district_lottery_portrait.webp");
        machine=load(c,"lottery_typewriter.png");keyRed=load(c,"lottery_key_red.png");keyBlue=load(c,"lottery_key_blue.png");keyBuy=loadOr(c,"lottery_key_buy.png","slots_button.png");
        panel=load(c,"blackjack_result_panel.png");info=load(c,"slots_info.png");button=load(c,"slots_button.png");
        board=loadOr(c,"lottery_history_board.png","slots_button.png");paper=loadOr(c,"lottery_paper.png","lottery_scratch_ticket.png");
        scratchTicket=load(c,"lottery_scratch_ticket.png");foil=load(c,"lottery_scratch_foil.png");
        String[] names={"lost","tokens","item","jackpot"};for(int i=0;i<4;i++){dealer[i]=load(c,"lottery_dealer_"+i+".png");scratchDealer[i]=load(c,"lottery_scratch_dealer_"+i+".png");reward[i]=load(c,"lottery_reward_"+names[i]+".png");if(i>0){dealerFace[i]=faceOverlay(dealer[i],false);scratchFace[i]=faceOverlay(scratchDealer[i],true);}}
        // An opaque viewport ensures partial hardware repaints cannot reveal an old stage.
        setBackgroundColor(SCENE_BASE);setClickable(true);setFocusable(true);setContentDescription("虚拟彩票柜台；十六个实体数字键，右上角规则；点小龙可领取已开奖纸票。");
    }
    private Bitmap load(Context c,String n){return CasinoSceneBitmapCache.load(c,n);}
    private Bitmap loadOr(Context c,String a,String b){Bitmap v=load(c,a);return v==null?load(c,b):v;}
    void openSceneMode(boolean scratching){scratch=scratching;information=historical=claimResult=false;pressed=-1;requestLayout();invalidate();}
    boolean wide(int width){return width/getResources().getDisplayMetrics().density>=580;}
    @Override protected void onMeasure(int ws,int hs){int w=MeasureSpec.getSize(ws);if(w<=0)w=Math.round(350*getResources().getDisplayMetrics().density);setMeasuredDimension(resolveSize(w,ws),resolveSize(Math.round(w*(wide(w)?390f/900:535f/360)),hs));}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);layout(w,h);pressed=-1;scratching=false;grid.end();}
    private void layout(int w,int h){g=new LotteryStageGeometry(w,h,wide(w),scratch);}
    private void fill(int col){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(col);}
    private void text(Canvas c,String t,float x,float y,float size,int col,float max){fill(col);p.setTypeface(font);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);float tw=p.measureText(t);if(tw>max)p.setTextSize(Math.max(6,size*max/tw));Paint.FontMetrics fm=p.getFontMetrics();c.drawText(t,x,y-(fm.ascent+fm.descent)/2,p);}
    private void bitmap(Canvas c,Bitmap b,Rect src,RectF dst,int alpha){
        if(b==null)return;bitmapPaint.setShader(null);bitmapPaint.setStyle(Paint.Style.FILL);bitmapPaint.setColor(WHITE);bitmapPaint.setAlpha(alpha);
        c.drawBitmap(b,src,dst,bitmapPaint);
    }
    private void image(Canvas c,Bitmap b,LotteryStageGeometry.Box r){bitmap(c,b,null,new RectF(r.x,r.y,r.right(),r.bottom()),255);}
    private void contain(Canvas c,Bitmap b,LotteryStageGeometry.Box r){if(b==null)return;float s=Math.min(r.w/b.getWidth(),r.h/b.getHeight()),w=b.getWidth()*s,h=b.getHeight()*s;image(c,b,new LotteryStageGeometry.Box(r.cx()-w/2,r.cy()-h/2,w,h));}
    // The generated poses differ in color across the entire machine and costume.
    // Keep the canonical neutral sprite; composite only the actual facial expression with a feathered edge.
    private static float[] faceBounds(boolean scratch){return scratch?new float[]{.365f,.270f,.285f,.173f}:new float[]{.475f,.350f,.265f,.177f};}
    private static int facePixel(int argb,int x,int y,int w,int h){
        float edge=Math.min(Math.min(x/(w*.10f),(w-1-x)/(w*.10f)),Math.min(y/(h*.14f),(h-1-y)/(h*.14f)));
        edge=Math.max(0,Math.min(1,edge));edge=edge*edge*(3-2*edge);
        return (argb&0xffffff)|(Math.round((argb>>>24)*edge)<<24);
    }
    private Bitmap faceOverlay(Bitmap src,boolean scratch){
        if(src==null)return null;float[] b=faceBounds(scratch);
        int left=Math.round(b[0]*src.getWidth()),top=Math.round(b[1]*src.getHeight()),w=Math.round(b[2]*src.getWidth()),h=Math.round(b[3]*src.getHeight());
        int[] out=new int[w*h];src.getPixels(out,0,w,left,top,w,h);for(int y=0;y<h;y++)for(int x=0;x<w;x++)out[y*w+x]=facePixel(out[y*w+x],x,y,w,h);return Bitmap.createBitmap(out,w,h,Bitmap.Config.ARGB_8888);
    }
    private void drawDealer(Canvas c,int pose,boolean scratch,LotteryStageGeometry.Box r){
        Bitmap base=(scratch?scratchDealer:dealer)[0];if(base==null)return;
        float s=Math.min(r.w/base.getWidth(),r.h/base.getHeight()),w=base.getWidth()*s,h=base.getHeight()*s;
        LotteryStageGeometry.Box fitted=new LotteryStageGeometry.Box(r.cx()-w/2,r.cy()-h/2,w,h);image(c,base,fitted);
        Bitmap overlay=(scratch?scratchFace:dealerFace)[pose];if(overlay!=null){float[] b=faceBounds(scratch);image(c,overlay,new LotteryStageGeometry.Box(fitted.x+Math.round(b[0]*base.getWidth())*s,fitted.y+Math.round(b[1]*base.getHeight())*s,overlay.getWidth()*s,overlay.getHeight()*s));}
    }
    private void cover(Canvas c,Bitmap b,float w,float h){if(b==null)return;float s=Math.max(w/b.getWidth(),h/b.getHeight()),bw=s*b.getWidth(),bh=s*b.getHeight();image(c,b,new LotteryStageGeometry.Box((w-bw)/2,(h-bh)/2,bw,bh));}
    private void rect(Canvas c,LotteryStageGeometry.Box b,int color){fill(color);c.drawRect(b.x,b.y,b.right(),b.bottom(),p);}
    private void hit(int id,LotteryStageGeometry.Box b,boolean e){controls.add(new Control(id,b,e));}
    private void key(Canvas c,int id,String title,LotteryStageGeometry.Box b,Bitmap art,int color,boolean enabled,boolean selected){
        hit(id,b,enabled);c.save();if(pressed==id)c.scale(.94f,.94f,b.cx(),b.cy());if(art==null)art=button;
        if(art!=null)bitmap(c,art,null,new RectF(b.x,b.y,b.right(),b.bottom()),enabled?255:205);
        text(c,title,b.cx(),b.cy(),g.wide?19:14,enabled?color:MUTED,b.w-5);
        if(selected){fill(0xffe8b65d);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawRoundRect(b.x+2,b.y+2,b.right()-2,b.bottom()-2,6,6,p);p.setStyle(Paint.Style.FILL);}
        c.restore();
    }
    private static String n(int i){return String.format(Locale.ROOT,"%02d",i);}
    private static String money(long v){return String.format(Locale.US,"%,d",v);}
    private void say(String s){notice=s;noticeAt=SystemClock.uptimeMillis();}
    static String ticketFailureSpeech(String detail){
        if(detail==null)detail="";
        if(detail.contains("余额不足"))return "钱包里的 Tokens 不够啦，先不买了吧。";
        if(detail.contains("彩票夹已满"))return "小票夹满啦，先收一收已经开奖的票吧。";
        if(detail.contains("设备时间"))return "咦，时钟好像不太对，暂时印不了票。";
        if(detail.contains("选满"))return "号码还没挑齐呢，再看看红球和蓝球呀。";
        if(detail.contains("1至5张"))return "这次只能印一到五张小票哦。";
        return "印票机暂时不听话，待会儿再看看吧。";
    }
    private void record(LotteryModel.Outcome o,String game){int[] ns=new int[0];if(o.draw!=null){ns=Arrays.copyOf(o.draw.red,7);ns[6]=o.draw.blue;}sink.record(ActivityResult.lottery(game,o.code,o.paid,o.received,o.prizeKind,o.prizeId,o.prizeKind>=0?1:0,ns));}
    private boolean anyReady(long wall){for(LotteryModel.Ticket t:lottery.tickets())if(lottery.ready(t,wall))return true;return false;}
    private void refreshHistory(long wall){
        long b=lottery.nextDrawAt(wall);if(b==historyChecked)return;historyChecked=b;history=lottery.history(wall,10);historicalDraws=new LotteryModel.BallDraw[history.size()];
        for(int i=0;i<historicalDraws.length;i++)historicalDraws[i]=lottery.townDraw(history.get(i),wall);
    }
    private void displayNumbers(Canvas c,LotteryStageGeometry.Box b,int[] reds,int blue){
        float step=b.w/7f,r=Math.min(step*.39f,b.h*.42f);
        for(int i=0;i<7;i++){float x=b.x+(i+.5f)*step;int val=i<6?(i<reds.length?reds[i]:0):blue;fill(val==0?0xffedd9d9:i==6?BLUE:RED);c.drawCircle(x,b.cy(),r,p);text(c,val==0?"—":n(val),x,b.cy(),r*1.03f,val==0?MUTED:WHITE,2*r-3);}
    }
    private void drawHistory(Canvas c,long wall){
        LotteryStageGeometry.Box b=g.history;image(c,board,b);hit(HISTORY,b,true);
        float next=lottery.nextDrawAt(wall)-lottery.observe(wall);long min=Math.max(0,(long)(next+59999)/60000);
        text(c,"最近开奖",b.cx(),b.y+b.h*.31f,g.wide?16:13,INK,b.w*.72f);
        if(historicalDraws.length>0&&historicalDraws[0]!=null){displayNumbers(c,b.child(.12f,.41f,.76f,.19f),historicalDraws[0].red,historicalDraws[0].blue);
            text(c,LotteryModel.formatDraw(history.get(0)),b.cx(),b.y+b.h*.66f,10,INK,b.w*.74f);text(c,"下期 "+min/60+"时"+min%60+"分",b.cx(),b.y+b.h*.76f,11,INK,b.w*.74f);}
    }
    private void speech(Canvas c,long now){
        String msg=now-noticeAt<3500?notice:"";long tick=(now-opened)%14500;
        if(msg.isEmpty()&&tick>=10500&&tick<13500)msg=scratch?"咦，纸下面是什么呢？刮开看看吧。":anyReady(clock.getAsLong())?"爸爸，有票开奖啦，来我这儿看看。":"印好的小纸票我会替你收好。";
        if(msg.isEmpty())return;
        LotteryStageGeometry.Box d=g.clerk;float x=g.wide?(scratch?710:390):(scratch?257:214),y=g.wide?(scratch?60:14):(scratch?34:43),w=g.wide?190:160;
        CasinoSpeechBubble.draw(getContext(),c,p,font,msg,x,y,w,g.wide?15:13,d.x+d.w*(scratch?.5f:.65f),d.y+d.h*.28f);
    }
    private void drawDouble(Canvas c,long now,long wall){
        refreshHistory(wall);drawHistory(c,wall);int pose=(now-opened)/4000%3==1?1:0;
        if(printed!=null&&now-printedAt<2000)pose=2;
        drawDealer(c,pose,false,g.clerk);
        hit(CLERK,g.clerkHit,true);
        image(c,machine,g.machine);LotteryStageGeometry.Box d=g.display;
        text(c,input.blueMode()?(input.complete()?"号码已选好":"请选择蓝球 1–8"):"依次输入六个不同红球",d.cx(),d.y+d.h*.2f,g.wide?17:13,INK,d.w-7);
        displayNumbers(c,d.child(.02f,.36f,.96f,.52f),input.reds(),input.blue());
        for(int i=1;i<=16;i++){
            boolean active=input.enabled(i),selected=input.blueMode()?i==input.blue():input.contains(i);
            key(c,i,n(i),g.numbers[i-1],i<=8?keyBlue:keyRed,i<=8?INK:RED,active,selected);
        }
        key(c,ERASE,"退格",g.erase,keyBuy,INK,input.count()>0,false);key(c,CLEAR,"清空",g.clear,keyBuy,INK,input.count()>0,false);
        key(c,BUY,"出票 · 200",g.buy,keyBuy,INK,input.complete()&&care.coins>=LotteryModel.DOUBLE_PRICE,false);
        image(c,button,g.wallet);text(c,money(care.coins)+" Tokens · 纸票 "+lottery.ticketCount(),g.wallet.cx(),g.wallet.cy(),g.wide?15:12,INK,g.wallet.w-24);
        if(anyReady(wall)){text(c,"点击小龙领取已开奖纸票",g.wide?730:217,g.wide?54:53,13,INK,g.wide?265:160);}
        if(printed!=null&&now-printedAt<1050){
            float t=Math.min(1,(now-printedAt)/750f);LotteryStageGeometry.Box b=g.receipt;LotteryStageGeometry.Box receipt=new LotteryStageGeometry.Box(b.x,b.y-b.h*.35f*t,b.w,b.h);
            image(c,paper,receipt);displayNumbers(c,receipt.child(.04f,.14f,.92f,.56f),printed.selection.red,printed.selection.blue);
            text(c,"#"+printed.number()+" · 已入背包",receipt.cx(),receipt.y+receipt.h*.83f,12,INK,receipt.w*.9f);
        }
    }
    private int rewardIndex(LotteryModel.Outcome o){if(o==null)return 0;if(o.prizeKind>=0)return 2;if(o.received>=10000)return 3;return o.received>0?1:0;}
    private void drawScratch(Canvas c,long now){
        int pose=outcome!=null&&grid.revealed()?(outcome.received>0||outcome.prizeKind>=0?2:3):outcome==null?0:1;
        drawDealer(c,pose,true,g.clerk);
        image(c,scratchTicket,g.ticket);
        LotteryStageGeometry.Box b=g.foil;
        if(outcome!=null){contain(c,reward[rewardIndex(outcome)],b.child(.27f,.02f,.46f,.51f));text(c,outcome.title,b.cx(),b.y+b.h*.67f,18,INK,b.w-10);text(c,outcome.prizeKind>=0?"奖品已入背包":money(outcome.received)+" Tokens",b.cx(),b.y+b.h*.81f,13,INK,b.w-10);}
        else{text(c,"尚未出票",b.cx(),b.cy(),22,INK,b.w-10);}
        if(outcome==null||!grid.revealed()){
            if(foil!=null){int fw=foil.getWidth(),fh=foil.getHeight();
                for(int i=0;i<ScratchGrid.TOTAL;i++)if(outcome==null||!grid.open(i)){int x=i%ScratchGrid.COLS,y=i/ScratchGrid.COLS;bitmap(c,foil,new Rect(x*fw/ScratchGrid.COLS,y*fh/ScratchGrid.ROWS,(x+1)*fw/ScratchGrid.COLS,(y+1)*fh/ScratchGrid.ROWS),new RectF(b.x+x*b.w/ScratchGrid.COLS,b.y+y*b.h/ScratchGrid.ROWS,b.x+(x+1)*b.w/ScratchGrid.COLS+.15f,b.y+(y+1)*b.h/ScratchGrid.ROWS+.15f),255);}
            }else rect(c,b,0xffbbb3c6);
            if(outcome==null||grid.count==0)text(c,outcome==null?"购买一张纸片":"拖动刮开",b.cx(),b.cy(),20,INK,b.w-10);
        }
        key(c,BUY,"购买 · 1,000 Tokens",g.buy,keyBuy,INK,(outcome==null||grid.revealed())&&care.coins>=LotteryModel.SCRATCH_PRICE,false);
        if(outcome!=null&&!grid.revealed()){LotteryStageGeometry.Box r=g.wide?new LotteryStageGeometry.Box(602,521,145,50):new LotteryStageGeometry.Box(120,477,120,36);key(c,REVEAL,"直接揭晓",r,keyBuy,INK,true,false);}
        image(c,button,g.wallet);text(c,money(care.coins)+" Tokens",g.wallet.cx(),g.wallet.cy(),15,INK,g.wallet.w-20);
    }
    private ArrayList<String> wrap(String t,float max,int size){ArrayList<String>a=new ArrayList<>();p.setTypeface(font);p.setTextSize(size);StringBuilder line=new StringBuilder();for(int i=0;i<t.length();i++){char ch=t.charAt(i);if(ch=='\n'||p.measureText(line.toString()+ch)>max){a.add(line.toString());line.setLength(0);if(ch=='\n')continue;}line.append(ch);}if(line.length()>0)a.add(line.toString());return a;}
    /** The authored wooden board has a tall plain center; stretch only this center
     * rather than squashing the crown and flower/wooden frame. */
    private void modalBoard(Canvas c,LotteryStageGeometry.Box b){
        if(board==null){image(c,panel,b);return;}
        int sw=board.getWidth(),sh=board.getHeight(),top=(int)(sh*.26f),bottom=(int)(sh*.82f);
        float t=b.w*top/sw,d=b.w*(sh-bottom)/sw;
        bitmap(c,board,new Rect(0,0,sw,top),new RectF(b.x,b.y,b.right(),b.y+t),255);
        bitmap(c,board,new Rect(0,top,sw,bottom),new RectF(b.x,b.y+t-.5f,b.right(),b.bottom()-d+.5f),255);
        bitmap(c,board,new Rect(0,bottom,sw,sh),new RectF(b.x,b.bottom()-d,b.right(),b.bottom()),255);
    }
    private void modal(Canvas c){
        controls.clear();rect(c,new LotteryStageGeometry.Box(-g.ox/g.scale,-g.oy/g.scale,getWidth()/g.scale,getHeight()/g.scale),MODAL_SCRIM);
        float w=Math.min(g.lw-16,g.wide&&!scratch?480:430),h=g.lh-16,x=(g.lw-w)/2,y=8;
        LotteryStageGeometry.Box b=new LotteryStageGeometry.Box(x,y,w,h);modalBoard(c,b);
        String title=information?"玩法及概率":historical?"往期开奖":claimed==null?"纸票领取":claimed.title;
        float top=y+w*.26f+25,inner=w*.68f;
        text(c,title,g.lw/2,top,22,INK,inner);
        if(information){String s=scratch?LotteryModel.SCRATCH_RULES:LotteryModel.TOWN_RULES;ArrayList<String> lines=wrap(s,inner,13);float yy=top+27,step=Math.min(19,(y+h-w*.18f-48-yy)/Math.max(1,lines.size()));for(String line:lines){text(c,line,g.lw/2,yy,Math.min(13,step*.77f),INK,inner);yy+=step;}}
        else if(historical){for(int i=0;i<Math.min(g.wide?4:5,history.size());i++){float yy=top+29+i*57;text(c,LotteryModel.formatDraw(history.get(i)),g.lw/2,yy,13,INK,inner);displayNumbers(c,new LotteryStageGeometry.Box((g.lw-inner)/2,yy+8,inner,33),historicalDraws[i].red,historicalDraws[i].blue);} }
        else if(claimed!=null){drawDealer(c,claimed.received>0||claimed.prizeKind>=0?2:3,false,new LotteryStageGeometry.Box(g.lw/2-49,top+22,98,105));ArrayList<String> lines=wrap(claimed.detail,inner,15);float yy=top+139;for(String line:lines){text(c,line,g.lw/2,yy,15,INK,inner);yy+=23;}}
        key(c,CLOSE,"关闭",new LotteryStageGeometry.Box(g.lw/2-66,y+h-w*.18f-43,132,40),keyBuy,INK,true,false);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);layout(getWidth(),getHeight());long now=SystemClock.uptimeMillis(),wall=clock.getAsLong();
        controls.clear();rect(c,new LotteryStageGeometry.Box(0,0,getWidth(),getHeight()),SCENE_BASE);c.save();cover(c,g.wide?backgroundWide:backgroundPortrait,getWidth(),getHeight());rect(c,new LotteryStageGeometry.Box(0,0,getWidth(),getHeight()),SCENE_TINT);c.translate(g.ox,g.oy);c.scale(g.scale,g.scale);
        if(scratch)drawScratch(c,now);else drawDouble(c,now,wall);
        contain(c,info,g.info);hit(INFO,g.info,true);
        if(information||historical||claimResult)modal(c);else speech(c,now);
        c.restore();if(printed!=null&&now-printedAt<1050||scratching)postInvalidateOnAnimation();else postInvalidateDelayed(1000);
    }
    private Control find(float x,float y){for(int i=controls.size()-1;i>=0;i--){Control b=controls.get(i);if(b.enabled&&b.b.contains(x,y))return b;}return null;}
    RectF controlBounds(int id){if(g==null)return null;for(Control c:controls)if(c.id==id){LotteryStageGeometry.Box b=c.b;return new RectF(g.ox+b.x*g.scale,g.oy+b.y*g.scale,g.ox+b.right()*g.scale,g.oy+b.bottom()*g.scale);}return null;}
    RectF walletBounds(){if(g==null)return null;LotteryStageGeometry.Box b=g.wallet;return new RectF(g.ox+b.x*g.scale,g.oy+b.y*g.scale,g.ox+b.right()*g.scale,g.oy+b.bottom()*g.scale);}
    RectF scratchBounds(){if(g==null||!scratch)return null;LotteryStageGeometry.Box b=g.foil;return new RectF(g.ox+b.x*g.scale,g.oy+b.y*g.scale,g.ox+b.right()*g.scale,g.oy+b.bottom()*g.scale);}
    boolean revealed(){return outcome!=null&&grid.revealed();}
    int scratchCoverage(){return grid.count;}
    LotteryInput selection(){return input;}
    boolean assetsReady(){if(machine==null||keyBlue==null||keyRed==null||scratchTicket==null||foil==null||board==null||paper==null||keyBuy==null||panel==null||info==null||backgroundWide==null||backgroundPortrait==null)return false;for(int i=0;i<4;i++)if(dealer[i]==null||scratchDealer[i]==null||reward[i]==null)return false;return true;}
    private void claim(){long now=clock.getAsLong();for(LotteryModel.Ticket t:lottery.tickets()){if(!lottery.ready(t,now))continue;claimed=lottery.claim(care,workshop,t.id,now);if(claimed.accepted){save.run();record(claimed,"ssq");}claimResult=true;return;}say("还没有可以兑奖的纸票呀。");}
    private void select(int id){
        if(id==CLOSE){information=historical=claimResult=false;return;}
        if(id==INFO){information=true;return;}
        if(id==HISTORY&&!scratch){historical=true;return;}
        if(id==CLERK&&!scratch){claim();return;}
        if(id==REVEAL&&scratch&&outcome!=null){grid.all();return;}
        if(id==ERASE){input.erase();return;}if(id==CLEAR){input.clear();return;}
        if(id>=1&&id<=16&&!scratch){if(!input.key(id))say(input.blueMode()?"蓝球只能从前八个号码里选哦。":"这个红球刚刚选过啦，换一个吧。");return;}
        if(id!=BUY)return;
        if(scratch){if(outcome!=null&&!grid.revealed())return;LotteryModel.Outcome o=LotteryModel.scratch(care,workshop,rng);if(o.accepted){outcome=o;grid.reset();save.run();record(o,"scratch");say("喏，给你！纸片要慢慢刮开哦。");}else say(ticketFailureSpeech(o.detail));}
        else{if(!input.complete())return;LotteryModel.Issue issue=lottery.buyTown(care,input.reds(),input.blue(),clock.getAsLong());if(issue.accepted){printed=issue.ticket;printedAt=SystemClock.uptimeMillis();input.clear();save.run();int[] ns=Arrays.copyOf(printed.selection.red,7);ns[6]=printed.selection.blue;sink.record(ActivityResult.lottery("ssq","issued",LotteryModel.DOUBLE_PRICE,0,-1,-1,0,ns));say("小纸票印好啦，我帮你放进背包了。");}else say(ticketFailureSpeech(issue.detail));}
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(g==null)return true;float x=(e.getX()-g.ox)/g.scale,y=(e.getY()-g.oy)/g.scale;int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){if(scratch&&!information&&!historical&&!claimResult&&outcome!=null&&!grid.revealed()&&g.foil.contains(x,y)){scratching=true;grid.begin((x-g.foil.x)/g.foil.w,(y-g.foil.y)/g.foil.h);pressed=-1;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);}else{Control b=find(x,y);pressed=b==null?-1:b.id;if(pressed>=0)if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);}invalidate();return true;}
        if(a==MotionEvent.ACTION_MOVE){if(scratching){grid.move(Math.max(0,Math.min(1,(x-g.foil.x)/g.foil.w)),Math.max(0,Math.min(1,(y-g.foil.y)/g.foil.h)));invalidate();}return true;}
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){if(scratching){grid.end();scratching=false;}else if(a==MotionEvent.ACTION_UP){Control b=find(x,y);if(b!=null&&b.id==pressed){select(pressed);performClick();}}pressed=-1;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);invalidate();return true;}
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
