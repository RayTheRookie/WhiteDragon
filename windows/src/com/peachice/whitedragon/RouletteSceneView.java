package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.io.InputStream;
import java.util.Locale;

/** Illustrated European roulette. Bitmap artwork carries every visual surface;
 * the live 37-pocket geometry, numeric lettering and selection outlines are data.
 * A round is settled by CasinoModel exactly once before the display animation. */
final class RouletteSceneView extends View {
    interface Actions {
        int spin(int type,int index,int stake);
        long collect();
        void back();
    }
    private static final int MODE=1,CANDIDATE=40,POCKET=100,STAKE=200,START=220,BACK=221,RESULT_CLOSE=222;
    private static final long SPIN_NS=3300000000L;
    private static final String[] STAKES={"−1000","−100","最小","最大","+100","+1000"};
    private static final int PAPER=0xfffdf3df,INK=0xff50365e,PALE=0xffeaddf6,GOLD=0xffffdc91;
    private final CareModel care;private final CasinoModel model;private final Actions actions;private final boolean allowBack;
    final RouletteSelection selection=new RouletteSelection();
    private final Paint imagePaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG),
        textPaint=new Paint(Paint.ANTI_ALIAS_FLAG),linePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface font,numberFont;
    private final Bitmap backdrop,portrait,clerk,stand,ring,hub,pointer,button,buttonOn,buttonOff,startButton,chip,minus,plus,red,black,green;
    private final Bitmap wheel,happyClerk,confetti,celebrationLight,resultPanel,resultWin,resultLoss;
    private final float clerkFoot,happyFoot;
    private boolean attached=false,resultOpen=false; private long roundNet,roundGross; private String roundChoice="";
    private int stake,pressed=-1,hover=-1,outcome=-1,shownWallet;
    private float downX,downY,lastY,modeScroll=0;
    private boolean modeDrag,dragged;
    private long spinAt=0,celebrationAt=0; private int celebrationLevel=0,pendingCelebration=0;
    private double angle=0,spinFrom,spinTo;
    private String hint="",result="";
    private Layout layout;
    private static final class Layout{
        final boolean wide;final float w,h,cx,cy,r,listX,listY,listW,listH,rowH,modeW,candX,candY,candW,candH,stakeX,stakeY,stakeW,startX,startY,startW,startH;
        final int cols;
        Layout(boolean wide){
            this.wide=wide;w=wide?900:460;h=wide?650:920;
            if(wide){
                cx=368;cy=343;r=235;
                listX=620;listY=137;listW=258;listH=208;rowH=46;cols=1;modeW=listW;
                candX=620;candY=381;candW=258;candH=37;
                stakeX=193;stakeY=54;stakeW=363;
                startX=269;startY=582;startW=213;startH=48;
            }else{
                cx=273;cy=430;r=180;
                listX=20;listY=697;listW=420;listH=109;rowH=42;cols=2;modeW=listW/2;
                candX=20;candY=833;candW=420;candH=28;
                stakeX=50;stakeY=174;stakeW=360;
                startX=147;startY=615;startW=166;startH=55;
            }
        }
        float maxScroll(){return Math.max(0,(float)Math.ceil(CasinoModel.ROULETTE_TYPES.length/(double)cols)*rowH-listH);}
    }
    RouletteSceneView(Context c,CareModel care,CasinoModel model,int initialStake,boolean allowBack,Actions actions){
        super(c);this.care=care;this.model=model;this.actions=actions;this.allowBack=allowBack;
        stake=CasinoModel.clampInitialBet(care,initialStake,100);
        font=PetFonts.cute(c);numberFont=Typeface.DEFAULT;
        backdrop=load(c,"roulette_background.png");portrait=load(c,"roulette_background_portrait.png");
        clerk=load(c,"roulette_dealer.png");stand=load(c,"roulette_stand.png");ring=load(c,"roulette_ring.png");hub=load(c,"roulette_hub.png");
        pointer=load(c,"roulette_pointer.png");button=load(c,"roulette_button.png");
        buttonOn=load(c,"roulette_button_selected.png");buttonOff=load(c,"roulette_button_disabled.png");
        startButton=load(c,"roulette_start.png");chip=load(c,"roulette_chip.png");
        minus=load(c,"roulette_minus.png");plus=load(c,"roulette_plus.png");
        red=load(c,"roulette_pocket_red.png");black=load(c,"roulette_pocket_black.png");green=load(c,"roulette_pocket_green.png");
        happyClerk=load(c,"roulette_dealer_happy.png"); confetti=load(c,"roulette_confetti.png"); celebrationLight=load(c,"roulette_light.png"); resultPanel=load(c,"roulette_result_panel.png"); resultWin=load(c,"roulette_result_win.png"); resultLoss=load(c,"roulette_result_loss.png"); clerkFoot=footRatio(clerk); happyFoot=footRatio(happyClerk); wheel=renderWheelCache();

        setFocusable(true);setContentDescription("欧洲轮盘；选择投注方式，再点击轮盘格。仅虚拟 Tokens，不可兑换现实财物。");
        setStableSurface(true);setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        java.awt.event.MouseAdapter mouse=new java.awt.event.MouseAdapter(){
            @Override public void mouseMoved(java.awt.event.MouseEvent e){int n=hitActual(e.getX(),e.getY());if(n!=hover){hover=n;invalidate();}}
            @Override public void mouseExited(java.awt.event.MouseEvent e){hover=-1;invalidate();}
            @Override public void mouseWheelMoved(java.awt.event.MouseWheelEvent e){
                Layout l=geometry();float x=(e.getX()-ox(l))/scale(l),y=(e.getY()-oy(l))/scale(l);
                if(inModes(x,y,l)){scrollModes((float)(e.getPreciseWheelRotation()*l.rowH));e.consume();}
            }
        };addMouseMotionListener(mouse);addMouseListener(mouse);addMouseWheelListener(mouse);
    }
    private static Bitmap load(Context c,String n){
        return CasinoSceneBitmapCache.load(c,n);
    }
    boolean assetsReady(){return backdrop!=null&&clerk!=null&&ring!=null&&hub!=null&&pointer!=null&&button!=null&&buttonOn!=null&&buttonOff!=null&&startButton!=null&&chip!=null&&minus!=null&&plus!=null&&red!=null&&black!=null&&green!=null&&happyClerk!=null&&confetti!=null&&celebrationLight!=null&&resultPanel!=null&&resultWin!=null&&resultLoss!=null;}
    private boolean wideFor(int width){return width/getResources().getDisplayMetrics().density>=540f;}
    private Layout geometry(){
        boolean wide=wideFor(getWidth());
        if(layout==null||layout.wide!=wide){layout=new Layout(wide);modeScroll=Math.min(modeScroll,layout.maxScroll());}
        return layout;
    }
    @Override public java.awt.Dimension measureFor(int width){Layout l=new Layout(wideFor(width));return new java.awt.Dimension(Math.max(1,width),Math.max(1,Math.round(width*l.h/l.w)));}
    private float scale(Layout l){return Math.max(.001f,Math.min(getWidth()/l.w,getHeight()/l.h));}
    private float ox(Layout l){return (getWidth()-l.w*scale(l))/2;}
    private float oy(Layout l){return (getHeight()-l.h*scale(l))/2;}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;invalidate();}
    @Override protected void onDetachedFromWindow(){attached=false;resultOpen=false;celebrationAt=0;celebrationLevel=0;pendingCelebration=0;super.onDetachedFromWindow();}
    private void bitmap(Canvas c,Bitmap b,float l,float t,float r,float d){
        if(b==null||r<=l||d<=t)return;
        imagePaint.setColor(0xffffffff);imagePaint.setAlpha(255);c.drawBitmap(b,null,new RectF(l,t,r,d),imagePaint);
    }
    private void fit(Canvas c,Bitmap b,float l,float t,float r,float d){
        if(b==null)return;
        float f=Math.min((r-l)/b.getWidth(),(d-t)/b.getHeight()),w=b.getWidth()*f,h=b.getHeight()*f;
        bitmap(c,b,(l+r-w)/2,(t+d-h)/2,(l+r+w)/2,(t+d+h)/2);
    }
    private void cover(Canvas c,Bitmap b,float w,float h){
        if(b==null)return;
        float a=w/h,source=b.getWidth()/(float)b.getHeight();int sw=b.getWidth(),sh=b.getHeight();
        if(source>a)sw=Math.max(1,Math.round(sh*a));else sh=Math.max(1,Math.round(sw/a));
        int x=(b.getWidth()-sw)/2,y=(b.getHeight()-sh)/2;
        imagePaint.setColor(0xffffffff);imagePaint.setAlpha(255);c.drawBitmap(b,new Rect(x,y,x+sw,y+sh),new RectF(0,0,w,h),imagePaint);
    }
    private void text(Canvas c,String s,float x,float y,float size,int color,Paint.Align align,float max,boolean numbers){
        if(s==null||s.isEmpty())return;
        textPaint.setStyle(Paint.Style.FILL);textPaint.setTypeface(numbers?numberFont:font);
        textPaint.setTextAlign(align);textPaint.setTextSize(size);
        if(max>0){float mw=textPaint.measureText(s);if(mw>max)textPaint.setTextSize(Math.max(8,size*max/mw));}
        textPaint.setColor(color);c.drawText(s,x,y,textPaint);
    }
    private void label(Canvas c,String s,float x,float y,float size,float max){text(c,s,x+1,y+1,size,0xff2c183f,Paint.Align.CENTER,max,false);text(c,s,x,y,size,PAPER,Paint.Align.CENTER,max,false);}
    private void darkLabel(Canvas c,String s,float x,float y,float size,float max){text(c,s,x+.8f,y+.8f,size,0xfffdf0dc,Paint.Align.CENTER,max,false);text(c,s,x,y,size,INK,Paint.Align.CENTER,max,false);}
    private void number(Canvas c,int n,float x,float y,float s){text(c,Integer.toString(n),x+.8f,y+.8f,s,0xff321e40,Paint.Align.CENTER,0,true);text(c,Integer.toString(n),x,y,s,0xfffff7e6,Paint.Align.CENTER,0,true);}
    private Path sector(float r,int slot,float inner,float outer){
        double a=(-90+slot*RouletteSelection.STEP-RouletteSelection.STEP*.5)*Math.PI/180;
        double span=RouletteSelection.STEP*Math.PI/180;
        Path p=new Path();
        for(int i=0;i<=8;i++){double t=a+span*i/8;float x=(float)Math.cos(t)*r*outer,y=(float)Math.sin(t)*r*outer;if(i==0)p.moveTo(x,y);else p.lineTo(x,y);}
        for(int i=8;i>=0;i--){double t=a+span*i/8;p.lineTo((float)Math.cos(t)*r*inner,(float)Math.sin(t)*r*inner);}
        p.close();return p;
    }
    private Bitmap renderWheelCache(){
        java.awt.image.BufferedImage img=new java.awt.image.BufferedImage(960,960,java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
        java.awt.Graphics2D g=img.createGraphics();Canvas c=new Canvas(g);c.translate(480,480);drawWheelBase(c,479);g.dispose();return new Bitmap(img);
    }
    private void drawWheelBase(Canvas c,float r){
        bitmap(c,ring,-r,-r,r,r);
        for(int i=0;i<RouletteSelection.ORDER.length;i++){
            int n=RouletteSelection.ORDER[i];
            double a=Math.toRadians(-90+i*RouletteSelection.STEP);
            Path p=sector(r,i,.27f,.78f);
            c.save();c.clipPath(p);
            // Actual generated velvet/enamel texture is clipped to the exact sector;
            // no generated image is trusted for pocket count, colour or number.
            Bitmap tex=n==0?green:CasinoModel.red(n)?red:black;
            float cx=(float)Math.cos(a)*r*.6f,cy=(float)Math.sin(a)*r*.6f;
            bitmap(c,tex,cx-r*.46f,cy-r*.46f,cx+r*.46f,cy+r*.46f);
            c.restore();
            linePaint.setStyle(Paint.Style.STROKE);linePaint.setStrokeWidth(r*.0035f);linePaint.setColor(0xffba975f);c.drawPath(p,linePaint);
        }
        fit(c,hub,-r*.29f,-r*.29f,r*.29f,r*.29f);
        for(int i=0;i<RouletteSelection.ORDER.length;i++){
            double a=Math.toRadians(-90+i*RouletteSelection.STEP);
            float x=(float)Math.cos(a)*r*.685f,y=(float)Math.sin(a)*r*.685f+r*.019f;
            number(c,RouletteSelection.ORDER[i],x,y,r*.060f);
        }
    }
    private void drawWheel(Canvas c,Layout l){
        c.save();c.translate(l.cx,l.cy);c.rotate((float)angle);
        bitmap(c,wheel,-l.r,-l.r,l.r,l.r);
        if(spinAt==0){
            for(int i=0;i<37;i++){
                int n=RouletteSelection.ORDER[i];
                if(selection.highlighted(n)){
                    Path path=sector(l.r,i,.30f,.779f);
                    linePaint.setStyle(Paint.Style.FILL);linePaint.setColor(0x32fff0a0);c.drawPath(path,linePaint);
                    linePaint.setStyle(Paint.Style.STROKE);linePaint.setStrokeWidth(2.5f);linePaint.setColor(GOLD);c.drawPath(path,linePaint);
                }
                if(outcome==n&&!result.isEmpty()){Path path=sector(l.r,i,.32f,.779f);linePaint.setStyle(Paint.Style.STROKE);linePaint.setStrokeWidth(3);linePaint.setColor(0xfffdf7df);c.drawPath(path,linePaint);}
            }
        }
        c.restore();
        fit(c,pointer,l.cx-l.r*.105f,l.cy-l.r*1.075f,l.cx+l.r*.105f,l.cy-l.r*.685f);
    }
    private void panel(Canvas c,Bitmap b,float x,float y,float w,float h){
        if(b==null)return;
        float original=b.getWidth()/(float)b.getHeight();
        if(w/h<original*1.22f){bitmap(c,b,x,y,x+w,y+h);return;}
        int edge=Math.max(1,b.getWidth()/4);float cap=Math.min(w*.4f,h*edge/b.getHeight());
        imagePaint.setColor(0xffffffff);imagePaint.setAlpha(255);
        c.drawBitmap(b,new Rect(0,0,edge,b.getHeight()),new RectF(x,y,x+cap,y+h),imagePaint);
        c.drawBitmap(b,new Rect(edge,0,b.getWidth()-edge,b.getHeight()),new RectF(x+cap,y,x+w-cap,y+h),imagePaint);
        c.drawBitmap(b,new Rect(b.getWidth()-edge,0,b.getWidth(),b.getHeight()),new RectF(x+w-cap,y,x+w,y+h),imagePaint);
    }
    private void centeredLabel(Canvas c,String s,float x,float y,float size,float max,boolean light){
        if(s==null||s.isEmpty())return;
        textPaint.setStyle(Paint.Style.FILL);textPaint.setTypeface(font);textPaint.setTextAlign(Paint.Align.LEFT);textPaint.setTextSize(size);
        float mw=textPaint.measureText(s);if(max>0&&mw>max)textPaint.setTextSize(Math.max(8,size*max/mw));
        java.awt.Font f=textPaint.font();
        if(f.canDisplayUpTo(s)>=0)f=new java.awt.Font("Dialog",f.getStyle(),f.getSize());
        java.awt.font.FontRenderContext frc=new java.awt.font.FontRenderContext(null,true,true);
        java.awt.geom.Rectangle2D b=f.layoutGlyphVector(frc,s.toCharArray(),0,s.length(),java.awt.Font.LAYOUT_LEFT_TO_RIGHT).getVisualBounds();
        float left=x-(float)b.getCenterX(),baseline=y-(float)b.getCenterY();
        textPaint.setColor(light?0xff2c183f:0xfffdf0dc);c.drawText(s,left+.7f,baseline+.7f,textPaint);
        textPaint.setColor(light?PAPER:INK);c.drawText(s,left,baseline,textPaint);
    }
    private void artButton(Canvas c,Bitmap b,String s,float x,float y,float w,float h,int id,boolean enabled,boolean bright){
        float f=pressed==id?.955f:hover==id?1.025f:1f;
        c.save();c.scale(f,f,x+w/2,y+h/2);
        panel(c,b,x,y,w,h);
        centeredLabel(c,s,x+w/2,y+h/2,bright?18:15,w-10,false);
        c.restore();
    }
    private void drawModes(Canvas c,Layout l){
        darkLabel(c,"投注方式 · "+(l.wide?"滚动选择":"滑动选择"),l.listX+l.listW/2,l.listY-9,18,l.listW-8);
        c.save();c.clipRect(l.listX,l.listY,l.listX+l.listW,l.listY+l.listH);
        for(int i=0;i<CasinoModel.ROULETTE_TYPES.length;i++){
            float x=l.listX+(i%l.cols)*l.modeW+3,y=l.listY+(i/l.cols)*l.rowH-modeScroll+2;
            if(y+l.rowH<l.listY||y>l.listY+l.listH)continue;
            boolean active=selection.type==i;
            artButton(c,active?buttonOn:button,CasinoModel.ROULETTE_TYPES[i],x,y,l.modeW-6,l.rowH-4,MODE+i,spinAt==0,active);
        }
        c.restore();
        int first=(int)(modeScroll/l.rowH)*l.cols+1,last=Math.min(12,(int)Math.ceil((modeScroll+l.listH)/l.rowH)*l.cols);
        // The index is plain live data, not another decorative control.
        darkLabel(c,first+"–"+last+" / 12",l.listX+l.listW/2,l.listY+l.listH+(l.wide?15:11),12,l.listW);
    }
    private void drawCandidates(Canvas c,Layout l){
        CasinoModel.Bet chosen=selection.bet();
        if(selection.type<0){darkLabel(c,"先选一种方式",l.candX+l.candW/2,l.candY+18,17,l.candW);return;}
        if(selection.number<0){darkLabel(c,"再点轮盘上的数字",l.candX+l.candW/2,l.candY+18,17,l.candW);return;}
        if(selection.candidates.isEmpty()){darkLabel(c,"这格不适用于当前方式",l.candX+l.candW/2,l.candY+18,14,l.candW);return;}
        if(selection.candidates.size()>1){
            darkLabel(c,"含 "+selection.number+" 的可选投注",l.candX+l.candW/2,l.candY-3,13,l.candW);
            for(int j=0;j<selection.candidates.size();j++){
                int idx=selection.candidates.get(j);String name=selection.choices.get(idx).name;
                float cw=l.candW/2,x=l.candX+(j%2)*cw+3,y=l.candY+3+(j/2)*l.candH;
                artButton(c,selection.index==idx?buttonOn:button,name,x,y,cw-6,l.candH-3,CANDIDATE+j,spinAt==0,selection.index==idx);
            }

        }
    }
    private void drawStake(Canvas c,Layout l){
        fit(c,chip,l.stakeX-32,l.stakeY-27,l.stakeX-5,l.stakeY);
        panel(c,button,l.stakeX+40,l.stakeY-35,l.stakeW-80,28);centeredLabel(c,spinAt!=0||resultOpen?"本局筹码  "+tokens(stake):"筹码 "+String.format(java.util.Locale.US,"%,d",stake)+" / 上限 "+CasinoModel.initialCapText(care),l.stakeX+l.stakeW/2,l.stakeY-21,14,l.stakeW-100,false);
        float sw=l.stakeW/STAKES.length;
        for(int j=0;j<STAKES.length;j++){float x=l.stakeX+j*sw+2;
            // Small plus/minus control artwork retains its native square geometry.
            if(j==1||j==4){
                artButton(c,button,"",x,l.stakeY,sw-4,30,STAKE+j,spinAt==0,false);
                fit(c,j==1?minus:plus,x+4,l.stakeY+5,x+22,l.stakeY+25);
                centeredLabel(c,"100",x+(sw-4)*.67f,l.stakeY+15,13,sw-24,false);
            }else artButton(c,button,STAKES[j],x,l.stakeY,sw-4,30,STAKE+j,spinAt==0,false);
        }
    }
    private static String tokens(int n){return String.format(Locale.US,"%,d Tokens",n);}
    private boolean startAvailable(){return !resultOpen&&spinAt==0&&selection.ready()&&model.canBet(care,stake);}
    private void drawStart(Canvas c,Layout l,long now){
        if(resultOpen)return;
        if(spinAt!=0){panel(c,buttonOff,l.startX,l.startY,l.startW,l.startH);centeredLabel(c,"轮盘转动中…",l.startX+l.startW/2,l.startY+l.startH/2,18,l.startW-10,false);return;}
        boolean collect=model.pendingPayout()>0;
        if(!selection.ready()&&!collect)return;
        boolean enabled=collect||(selection.ready()&&model.canBet(care,stake));
        float f=enabled&&!resultOpen&&!collect ?(float)(1+.035*Math.sin(now/1.0e9*Math.PI*2/1.65)):1;
        if(pressed==START)f*=.95f;
        c.save();c.scale(f,f,l.startX+l.startW/2,l.startY+l.startH/2);
        panel(c,enabled?startButton:buttonOff,l.startX,l.startY,l.startW,l.startH);
        if(enabled)centeredLabel(c,collect?"领取暂存筹码":"开始转动",l.startX+l.startW/2,l.startY+l.startH/2,20,l.startW-16,true);else centeredLabel(c,"筹码不足",l.startX+l.startW/2,l.startY+l.startH/2,20,l.startW-16,false);
        c.restore();
    }
    private void effect(Canvas c,Bitmap b,float x,float y,float w,float h,float alpha){
        if(b==null||alpha<=0)return;
        imagePaint.setColor(0xffffffff);imagePaint.setAlpha(Math.round(255*Math.min(1,alpha)));
        c.drawBitmap(b,null,new RectF(x,y,x+w,y+h),imagePaint);imagePaint.setAlpha(255);
    }
    private static float footRatio(Bitmap b){
        if(b==null)return 1;
        for(int y=b.getHeight()-1;y>=0;y-=2)
            for(int x=0;x<b.getWidth();x+=3)
                if((b.getPixel(x,y)>>>24)>96)return (y+1)/(float)b.getHeight();
        return 1;
    }
    private void drawDealer(Canvas c,Layout l,long now){
        float t=celebrationAt==0?-1:(now-celebrationAt)/2400000000f;
        boolean active=t>=0&&t<1&&celebrationLevel>0;
        float x=l.wide?-9:-2,width=l.wide?253:187,bottom=l.cy+l.r*.99f;
        Bitmap pose=active&&happyClerk!=null?happyClerk:clerk;
        if(pose==null)return;
        float height=width*pose.getHeight()/pose.getWidth();
        float top=bottom-height*(pose==happyClerk?happyFoot:clerkFoot);
        float envelope=active?Math.min(1,Math.min(t*8,(1-t)*5)):0;
        if(active&&celebrationLevel==2)
            effect(c,celebrationLight,x-10,top+height*.02f,width+18,height*.58f,envelope*.55f);
        float lift=active?(float)(-Math.sin(Math.PI*Math.min(1,t*4))*9):0;
        bitmap(c,pose,x,top+lift,x+width,top+height+lift);
        if(active){
            float drift=t*height*.30f;
            effect(c,confetti,x+width*.02f,top-height*.02f+drift,width*.96f,height*.48f,envelope*.88f);
            if(celebrationLevel==2)effect(c,confetti,x+width*.16f,top-height*.10f+drift*.73f,width*.79f,height*.43f,envelope*.7f);
        }
    }
    private float dialogW(Layout l){return l.wide?540:436;}
    private float dialogH(Layout l){return dialogW(l)/1.5f;}
    private float dialogX(Layout l){return (l.w-dialogW(l))*.5f;}
    private float dialogY(Layout l){return (l.h-dialogH(l))*.44f;}
    private float dialogCloseY(Layout l){return dialogY(l)+dialogH(l)-58;}
    private void drawResultDialog(Canvas c,Layout l){
        if(!resultOpen)return;
        linePaint.setStyle(Paint.Style.FILL);linePaint.setColor(0x8f291d3b);c.drawRect(0,0,l.w,l.h,linePaint);
        float w=dialogW(l),h=dialogH(l),x=dialogX(l),y=dialogY(l),cx=x+w/2;
        bitmap(c,resultPanel,x,y,x+w,y+h);
        centeredLabel(c,"本局结果",cx,y+h*.24f,24,w-100,false);
        fit(c,roundNet>0?resultWin:resultLoss,x+w*.055f,y+h*.24f,x+w*.42f,y+h*.83f);
        String color=outcome==0?"绿":CasinoModel.red(outcome)?"红":"黑";
        float data=x+w*.665f;centeredLabel(c,"开奖号码 "+outcome+" · "+color,data,y+h*.35f,20,w*.48f,false);
        centeredLabel(c,"本局选择  "+roundChoice,data,y+h*.46f,15,w*.48f,false);
        centeredLabel(c,(roundNet>0?"净赢 +":"净亏 -")+String.format(Locale.US,"%,d Tokens",Math.abs(roundNet)),data,y+h*.57f,20,w*.48f,false);
        centeredLabel(c,"实际返还 "+String.format(Locale.US,"%,d Tokens",roundGross),data,y+h*.68f,15,w*.48f,false);
        artButton(c,buttonOn,"关闭",cx-95,dialogCloseY(l),190,46,RESULT_CLOSE,true,true);
    }
    @Override protected void onDraw(Canvas c){
        Layout l=geometry();long now=System.nanoTime();advanceAnimation(now);
        if(spinAt==0&&!resultOpen)stake=CasinoModel.clampInitialBet(care,stake,100);
        float s=scale(l);c.save();c.translate(ox(l),oy(l));c.scale(s,s);
        cover(c,l.wide||portrait==null?backdrop:portrait,l.w,l.h);
        linePaint.setStyle(Paint.Style.FILL);linePaint.setColor(0x25563a59);
        c.drawOval(l.wide?35:25,l.cy+l.r*.99f-9,l.wide?193:156,l.cy+l.r*.99f+10,linePaint);
        c.drawOval(l.cx-l.r*.46f,l.cy+l.r*.99f-8,l.cx+l.r*.46f,l.cy+l.r*.99f+10,linePaint);
        drawDealer(c,l,now);
        if(!resultOpen&&spinAt==0)CasinoSpeechBubble.draw(getContext(),c,textPaint,font,"我在旁边看着哦。",l.wide?89:70,l.wide?116:225,l.wide?155:126,15,l.wide?113:88,l.wide?245:381);
        fit(c,stand,l.cx-l.r*.44f,l.cy+l.r*.43f,l.cx+l.r*.44f,l.cy+l.r*.99f);
        if(l.wide){
            float titleX=allowBack?152:12;panel(c,button,titleX,8,139,35);centeredLabel(c,"欧洲轮盘",titleX+69.5f,25,21,125,false);
            panel(c,button,645,9,243,35);centeredLabel(c,"持有 "+tokens(spinAt==0?care.coins:shownWallet),766,26,16,225,false);
            panel(c,button,620,49,258,54);centeredLabel(c,selection.ready()?"已选 "+selection.bet().name:"请选择投注方式",749,69,16,230,false);
            centeredLabel(c,selection.ready()?"净赢赔率 "+selection.bet().net+" : 1":"再点轮盘格",749,86,14,230,false);
        } else {
            panel(c,button,12,55,171,34);centeredLabel(c,"欧洲轮盘",97,72,19,153,false);
            panel(c,button,190,55,258,34);centeredLabel(c,"持有 "+tokens(spinAt==0?care.coins:shownWallet),319,72,15,236,false);
            panel(c,button,24,95,412,30);centeredLabel(c,selection.ready()?"已选 "+selection.bet().name+"  ·  净赢赔率 "+selection.bet().net+":1":"请选择投注方式，再点轮盘格",230,110,15,390,false);
        }
        if(allowBack)artButton(c,button,"‹ 返回",12,5,l.wide?130:106,32,BACK,true,false);
        if(!hint.isEmpty())centeredLabel(c,hint,l.wide?749:l.w*.5f,l.wide?553:666,13,l.wide?255:426,false);
        drawWheel(c,l);drawModes(c,l);drawCandidates(c,l);drawStake(c,l);drawStart(c,l,now);
        darkLabel(c,"限本地游戏 Tokens · 不可充值兑换 · 单零37格等概率",l.w/2,l.h-6,11,l.w-12);
        if(!assetsReady())label(c,"场景美术资源未完整加载",l.cx,l.cy,19,l.r*1.6f);
        drawResultDialog(c,l);c.restore();
        if(attached){if(spinAt!=0)postInvalidateOnAnimation();else if(celebrationAt!=0||startAvailable())postInvalidateDelayed(33);}
    }
    void advanceAnimation(long now){
        if(celebrationAt!=0&&now-celebrationAt>=2400000000L){celebrationAt=0;celebrationLevel=0;}
        if(spinAt==0)return;
        double f=(now-spinAt)/(double)SPIN_NS;
        angle=RouletteSelection.eased(spinFrom,spinTo,f);
        if(f>=1){angle=RouletteSelection.normalize(spinTo);long finished=spinAt+SPIN_NS;spinAt=0;hint="";result=model.result();resultOpen=true;setContentDescription(result);celebrationLevel=pendingCelebration;pendingCelebration=0;celebrationAt=celebrationLevel>0?Math.min(now,finished):0;}
    }
    private void start(){
        if(spinAt!=0)return;
        if(model.pendingPayout()>0){long n=actions.collect();hint=n>0?"已领取 "+n+" Tokens":"余额空间不足";invalidate();return;}
        if(!startAvailable())return;
        celebrationAt=0;celebrationLevel=0;pendingCelebration=0;shownWallet=care.coins;
        int n=actions.spin(selection.type,selection.index,stake);
        if(n<0){hint="筹码不足或尚有暂存筹码";invalidate();return;}
        CasinoModel.Bet settled=selection.bet();long net=settled!=null&&settled.wins(n)?(long)stake*settled.net:-stake;roundNet=net;roundGross=net+stake;roundChoice=settled==null?"":settled.name;pendingCelebration=net>0?(net>=10000?2:1):0;outcome=n;result="";hint="";spinFrom=angle;spinTo=RouletteSelection.spinEnd(spinFrom,n);spinAt=System.nanoTime();
        invalidate();
    }
    private void adjustStake(int k){
        long n=stake;
        switch(k){case 0:n-=1000;break;case 1:n-=100;break;case 2:n=CasinoModel.MIN_BET;break;case 3:n=CasinoModel.clampInitialBet(care,Long.MAX_VALUE,100);break;case 4:n+=100;break;case 5:n+=1000;break;}
        stake=CasinoModel.clampInitialBet(care,n,100);hint="";invalidate();
    }
    private boolean inside(float x,float y,float l,float t,float w,float h){return x>=l&&x<l+w&&y>=t&&y<t+h;}
    private boolean inModes(float x,float y,Layout l){return inside(x,y,l.listX,l.listY,l.listW,l.listH);}
    private int hit(float x,float y,Layout l){
        if(resultOpen)return inside(x,y,l.w/2-95,dialogCloseY(l),190,46)?RESULT_CLOSE:-1;
        if(allowBack&&inside(x,y,12,5,l.wide?130:106,32))return BACK;
        if(spinAt!=0)return -1;
        if(inModes(x,y,l)){
            int row=(int)((y-l.listY+modeScroll)/l.rowH),col=(int)((x-l.listX)/l.modeW),i=row*l.cols+col;
            if(i>=0&&i<12)return MODE+i;
        }
        for(int j=0;j<selection.candidates.size()&&selection.candidates.size()>1;j++){
            float cw=l.candW/2;
            if(inside(x,y,l.candX+(j%2)*cw,l.candY+3+(j/2)*l.candH,cw,l.candH))return CANDIDATE+j;
        }
        if(inside(x,y,l.stakeX,l.stakeY,l.stakeW,30))return STAKE+(int)((x-l.stakeX)/(l.stakeW/STAKES.length));
        if((selection.ready()||model.pendingPayout()>0)&&inside(x,y,l.startX,l.startY,l.startW,l.startH))return START;
        int n=RouletteSelection.pocketAt((x-l.cx)/l.r,(y-l.cy)/l.r,angle);
        return n<0?-1:POCKET+n;
    }
    private int hitActual(float x,float y){Layout l=geometry();return hit((x-ox(l))/scale(l),(y-oy(l))/scale(l),l);}
    private void act(int id){
        if(resultOpen){if(id==RESULT_CLOSE){resultOpen=false;result="";outcome=-1;selection.type=selection.index=selection.number=-1;selection.choices=java.util.Collections.emptyList();selection.candidates.clear();modeScroll=0;celebrationAt=0;celebrationLevel=0;invalidate();}return;}
        if(id==BACK){actions.back();return;}
        if(spinAt!=0)return;
        if(id>=MODE&&id<MODE+12){selection.setType(id-MODE);hint="";result="";outcome=-1;}
        else if(id>=CANDIDATE&&id<CANDIDATE+20){selection.chooseCandidate(id-CANDIDATE);hint="";result="";}
        else if(id>=POCKET&&id<POCKET+37){if(selection.type<0)hint="先选择投注方式";else{selection.pick(id-POCKET);hint=selection.candidates.isEmpty()?"这个数字不属于所选投注方式":selection.ready()?"":"请从候选中确认组合";result="";outcome=-1;}}
        else if(id>=STAKE&&id<STAKE+STAKES.length)adjustStake(id-STAKE);
        else if(id==START)start();
        invalidate();
    }
    void scrollModes(float delta){if(resultOpen)return;Layout l=geometry();modeScroll=Math.max(0,Math.min(l.maxScroll(),modeScroll+delta));invalidate();}
    @Override public boolean onTouchEvent(MotionEvent event){
        Layout l=geometry();float x=(event.getX()-ox(l))/scale(l),y=(event.getY()-oy(l))/scale(l);
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){advanceAnimation(System.nanoTime());downX=x;downY=lastY=y;dragged=false;modeDrag=!resultOpen&&inModes(x,y,l);pressed=hit(x,y,l);if(modeDrag){}invalidate();return resultOpen||pressed>=0||modeDrag;}
        if(action==MotionEvent.ACTION_MOVE){if(Math.abs(x-downX)+Math.abs(y-downY)>7)dragged=true;if(modeDrag&&dragged){scrollModes(lastY-y);pressed=-1;}lastY=y;invalidate();return true;}
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){int h=hit(x,y,l);int was=pressed;pressed=-1;
            if(action==MotionEvent.ACTION_UP&&!dragged&&was>=0&&was==h)act(was);modeDrag=false;invalidate();return true;}
        return true;
    }
    // Test fixture points use the same production geometry as all native events.
    float[] modePoint(int i){Layout l=geometry();float row=i/l.cols*l.rowH;modeScroll=Math.max(0,Math.min(l.maxScroll(),row));return point(l.listX+(i%l.cols+.5f)*l.modeW,l.listY+row-modeScroll+l.rowH/2);}
    float[] pocketPoint(int n){Layout l=geometry();double a=Math.toRadians(-90+RouletteSelection.slot(n)*RouletteSelection.STEP+angle);return point(l.cx+(float)Math.cos(a)*l.r*.83f,l.cy+(float)Math.sin(a)*l.r*.83f);}
    float[] candidatePoint(int i){Layout l=geometry();return point(l.candX+(i%2+.5f)*l.candW/2,l.candY+3+(i/2+.5f)*l.candH);}
    float[] startPoint(){Layout l=geometry();return point(l.startX+l.startW/2,l.startY+l.startH/2);}
    float[] backPoint(){Layout l=geometry();return point(12+(l.wide?65:53),21);}
    private float[] point(float x,float y){Layout l=geometry();return new float[]{ox(l)+scale(l)*x,oy(l)+scale(l)*y};}
    int chosenPocket(){return RouletteSelection.pocketAt(0,-.83,angle);}
    boolean spinning(){return spinAt!=0;}
    boolean resultOpen(){return resultOpen;}
    float[] resultClosePoint(){Layout l=geometry();return point(l.w/2,dialogCloseY(l)+23);}
}
