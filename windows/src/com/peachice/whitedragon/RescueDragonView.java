package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Draw a physical ward before or during each wave of flying Claude invaders. */
final class RescueDragonView extends View {
    static final int MODE=RescueDragonEngine.MODE;
    static final int INK=0xff48355d,PURPLE=0xff8660be,LIGHT=0xffece4fa;
    final int mode;
    final GameView.Listener listener;
    final Typeface font;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final RectF dst=new RectF();
    final Path path=new Path();
    final Bitmap[] backgrounds=new Bitmap[3],heroes=new Bitmap[3],smallHeroes=new Bitmap[3],claudes=new Bitmap[2],smallClaudes=new Bitmap[2];
    final Bitmap wide,platform,pen,burst;
    RescueDragonEngine engine;
    long lastFrame,fxAt;
    int seenBlock;
    boolean paused,suspended,closed,reported;
    float scale=1,ox,oy;
    static final String[] EXCLAIM={"挡住啦！","小龙有救啦！","这个结界好厉害！","再坚持一下！"};
    RescueDragonView(Context ctx,int mode,GameView.Listener listener){
        super(ctx);this.mode=mode;this.listener=listener;font=PetFonts.cute(ctx);
        for(int i=0;i<3;i++)backgrounds[i]=GameArt.get(ctx,"rescue_bg_0"+(i+1)+".png");
        wide=GameArt.get(ctx,"rescue_wide.png");
        String[] poses={"idle","worry","cheer"};
        for(int i=0;i<3;i++){heroes[i]=GameArt.get(ctx,"rescue_hero_"+poses[i]+".png");smallHeroes[i]=GameArt.get(ctx,"small_rescue_hero_"+poses[i]+".png");}
        for(int i=0;i<2;i++){claudes[i]=GameArt.get(ctx,"rescue_claude_"+i+".png");smallClaudes[i]=GameArt.get(ctx,"small_rescue_claude_"+i+".png");}
        platform=GameArt.get(ctx,"rescue_platform.png");pen=GameArt.get(ctx,"rescue_ink_nib.png");burst=GameArt.get(ctx,"rescue_burst.png");
        newRound(System.nanoTime(),1);setClickable(true);setFocusable(true);
        setContentDescription("拯救小龙：手指或鼠标画线，抵挡克劳德并防止小龙落入虚空。开始后还可以补画，墨水有限。");
    }
    private void newRound(long seed,int stage){
        engine=new RescueDragonEngine(seed,stage);reported=paused=false;seenBlock=0;fxAt=lastFrame=0;invalidate();
    }
    private void report(){
        if(reported)return;reported=true;
        if(engine.state!=RescueDragonEngine.READY&&(engine.elapsed>=1||engine.finished()))
            listener.onResult(mode,engine.score,Math.max(engine.blocks,engine.state==RescueDragonEngine.WIN?1:0),(long)(engine.elapsed*1000),engine.finished(),engine.collisions);
    }
    void close(){if(closed)return;closed=true;engine.endStroke();report();listener.onClose();}
    void suspend(boolean value){suspended=value;engine.endStroke();lastFrame=0;invalidate();}
    @Override protected void onDetachedFromWindow(){closed=true;engine.endStroke();report();super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        scale=Math.max(.01f,Math.min(w/360f,h/640f));ox=(w-scale*360)/2;oy=(h-scale*640)/2;
    }
    private void color(int c){p.setColor(c);p.setShader(null);p.setStyle(Paint.Style.FILL);}
    private void rect(Canvas c,float l,float t,float r,float b,float rad,int co){color(co);c.drawRoundRect(l,t,r,b,rad,rad,p);}
    private void line(Canvas c,float x,float y,float x2,float y2,float width,int co){color(co);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);}
    private void circle(Canvas c,float x,float y,float r,int co){color(co);c.drawCircle(x,y,r,p);}
    private void text(Canvas c,String s,float x,float y,float sz,int co,boolean center){color(co);p.setTypeface(font);p.setTextSize(sz);p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);c.drawText(s,x,y,p);}
    private void image(Canvas c,Bitmap b,float l,float t,float r,float bottom){
        if(b==null)return;
        dst.set(l,t,r,bottom);color(Color.WHITE);c.drawBitmap(b,null,dst,p);
    }
    private void panel(Canvas c,float l,float t,float r,float b){rect(c,l,t+3,r,b+3,14,0x266a438f);rect(c,l,t,r,b,14,0xf7fffaff);}
    private void button(Canvas c,float l,float t,float r,float b,String label,boolean primary){
        rect(c,l,t,r,b,12,primary?PURPLE:LIGHT);text(c,label,(l+r)/2,(t+b)/2+5,14,primary?Color.WHITE:INK,true);
    }
    private void backdrop(Canvas c){
        c.drawColor(0xffe7daf8);
        Bitmap b=getWidth()>getHeight()?wide:backgrounds[engine.theme];
        if(b==null)b=backgrounds[engine.theme];if(b==null)return;
        float w=getWidth(),h=getHeight(),k=Math.max(w/b.getWidth(),h/b.getHeight());
        float bw=b.getWidth()*k,bh=b.getHeight()*k;
        image(c,b,(w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2);
    }
    private Bitmap pick(Bitmap[] large,Bitmap[] small,int i){return scale<=1.5f&&small[i]!=null?small[i]:large[i];}
    private void bar(Canvas c,float l,float t,float r,float b,float ratio,int co){
        rect(c,l,t,r,b,4,0xffe7d9f1);
        if(ratio>0)rect(c,l,t,l+(r-l)*Math.max(0,Math.min(1,ratio)),b,4,co);
    }
    private void header(Canvas c){
        panel(c,12,10,348,114);
        text(c,"拯救小龙",24,36,22,INK,false);text(c,"第 "+engine.stage+" 关",24,56,12,INK,false);
        button(c,245,18,282,49,paused?"▶":"Ⅱ",false);
        button(c,288,18,339,49,"退出",false);
        float remaining=Math.max(0,engine.duration-engine.elapsed);
        text(c,"守护 "+(int)Math.ceil(remaining)+" 秒",24,77,13,INK,false);
        text(c,"挡住 "+engine.blocks+"/"+engine.enemies.size(),291,77,13,INK,true);
        bar(c,24,81,330,87,remaining/engine.duration,0xffa185d2);
        text(c,"墨水 "+Math.round(engine.ink)+"/"+Math.round(engine.maxInk),24,105,12,INK,false);
        bar(c,157,96,331,103,engine.ink/engine.maxInk,0xff7e5bbc);
        image(c,pen,128,91,145,109);
    }
    private void body(Canvas c,Bitmap b,float x,float y,float d){
        image(c,b,x-d/2,y-d/2,x+d/2,y+d/2);
    }
    private void stage(Canvas c,long now){
        color(Color.WHITE);p.setShader(new LinearGradient(0,125,360,558,0x12fffaff,0x35f9f3ff,Shader.TileMode.CLAMP));
        c.drawRoundRect(12,125,348,558,12,12,p);p.setShader(null);
        c.save();c.clipRect(12,125,348,558);
        for(RescueDragonEngine.Platform f:engine.platforms)image(c,platform,f.x,f.y-1,f.x+f.w,f.y+21);
        // This boundary is an open void, not an invisible supporting floor.
        for(int x=14;x<348;x+=12)line(c,x,552,x+5,552,1.5f,0x90d17d9e);
        // Paint the whole capsule union first, then all highlights; strokes remain smooth at joins.
        for(RescueDragonEngine.Segment s:engine.segments)line(c,s.ax,s.ay,s.bx,s.by,6,0xff7653aa);
        for(RescueDragonEngine.Segment s:engine.segments)line(c,s.ax,s.ay,s.bx,s.by,2.5f,0xffd0b5f8);
        if(engine.drawing)circle(c,engine.penX,engine.penY,4,0xff7653aa);
        for(RescueDragonEngine.Enemy f:engine.enemies){
            RescueDragonEngine.Body b=f.body;
            int pose=engine.elapsed>=f.delay&&f.stun<=0?1:0;
            Bitmap art=pick(claudes,smallClaudes,pose);
            body(c,art,b.x,b.y,36);
            if(f.stun>0)circle(c,b.x,b.y-20,2.5f,0xffe5bd62);
        }
        int pose=engine.state==RescueDragonEngine.WIN?2:engine.state==RescueDragonEngine.LOSS||engine.state==RescueDragonEngine.PLAY?1:0;
        body(c,pick(heroes,smallHeroes,pose),engine.hero.x,engine.hero.y,40);
        if(engine.state==RescueDragonEngine.READY)text(c,"小龙",engine.hero.x,engine.hero.y-25,11,INK,true);
        if(fxAt!=0&&now-fxAt<620){
            float t=(now-fxAt)/620f,r=17+24*t;
            if(burst!=null){dst.set(engine.lastBlockX-r,engine.lastBlockY-r,engine.lastBlockX+r,engine.lastBlockY+r);
                color(Color.WHITE);p.setAlpha((int)(180*(1-t)));c.drawBitmap(burst,null,dst,p);p.setAlpha(255);}
            color(((int)(155*(1-t))<<24)|0xffda9b);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawCircle(engine.lastBlockX,engine.lastBlockY,r,p);p.setStyle(Paint.Style.FILL);
        }
        c.restore();
        text(c,"虚空 · 不可坠落",180,546,11,0xffad6484,true);
    }
    private void footer(Canvas c,long now){
        if(engine.state==RescueDragonEngine.READY){
            text(c,engine.levelKind==1?"脚下没地面啦，帮我画个托底吧！":"试试画条线，把小龙护在里面。",180,571,12,INK,true);
            button(c,20,577,154,625,"清空重画",false);button(c,203,577,340,625,"开始守护",true);
        }else {

            body(c,pick(heroes,smallHeroes,engine.state==RescueDragonEngine.WIN?2:0),39,599,40);
            String msg=fxAt!=0&&now-fxAt<2300?EXCLAIM[seenBlock%EXCLAIM.length]:engine.ink<2?"墨水快没啦，希望这堵墙撑得住。":"别担心，还可以补几笔保护我。";
            CasinoSpeechBubble.compact(getContext(),c,p,font,msg,205,576,280,35,13,39,592);text(c,"得分 "+engine.score,205,614,12,INK,true);
        }
    }
    private void result(Canvas c){
        rect(c,0,125,360,640,0,0x66574277);panel(c,29,202,331,453);
        Bitmap hero=heroes[engine.state==RescueDragonEngine.WIN?2:1];
        if(engine.state==RescueDragonEngine.WIN)body(c,burst,180,246,104);
        body(c,hero,180,248,68);
        String title=paused||suspended?"守护暂停":engine.state==RescueDragonEngine.WIN?"守护成功！":"哎呀，没守住";
        text(c,title,180,308,23,INK,true);
        String why=paused||suspended?"我在墙后面歇一小会儿。":engine.state==RescueDragonEngine.WIN?"呼，安全啦！谢谢爸爸。":engine.reason==RescueDragonEngine.VOID?"呜，掉下去了……下次给我画个托底吧。":"它钻进来啦！下次把小龙围紧一点。";
        CasinoSpeechBubble.compact(getContext(),c,p,font,why,180,313,284,33,12,180,264);
        if(engine.finished()){
            text(c,"得分 "+engine.score+"  ·  挡住 "+engine.blocks+" 只",180,352,13,INK,true);
            String s=listener.resultSummary();
            if(s!=null&&!s.isEmpty())text(c,s.substring(0,Math.min(26,s.length())),180,369,10,INK,true);
        }
        button(c,56,389,154,433,"退出",false);
        button(c,173,389,305,433,suspended?"等待恢复":paused?"继续":engine.state==RescueDragonEngine.WIN?"下一关":"重试本关",true);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(closed)return;
        long now=SystemClock.uptimeMillis();
        if(engine.state==RescueDragonEngine.PLAY&&!paused&&!suspended){
            if(lastFrame!=0)engine.advance(Math.min(.1f,Math.max(0,now-lastFrame)/1000f));lastFrame=now;
            if(engine.blockSerial!=seenBlock){seenBlock=engine.blockSerial;fxAt=now;}
        }else lastFrame=0;
        if(engine.finished())report();
        backdrop(c);c.save();c.translate(ox,oy);c.scale(scale,scale);
        header(c);stage(c,now);footer(c,now);
        if(engine.finished()||paused||suspended)result(c);
        c.restore();
        if(engine.state==RescueDragonEngine.PLAY&&!paused&&!suspended)postInvalidateOnAnimation();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(closed)return false;
        float x=(e.getX()-ox)/scale,y=(e.getY()-oy)/scale;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            if(y>=10&&y<=55&&x>=288&&x<=348){close();return true;}
            if(suspended)return true;
            if(engine.state==RescueDragonEngine.PLAY&&y>=10&&y<=55&&x>=245&&x<=282){paused=!paused;engine.endStroke();lastFrame=0;invalidate();return true;}
            if(engine.finished()||paused){
                if(y>=389&&y<=433&&x>=56&&x<=154){close();return true;}
                if(y>=389&&y<=433&&x>=173&&x<=305){
                    if(paused){paused=false;lastFrame=0;invalidate();}
                    else if(listener.canRestart()){
                        long nextSeed=engine.state==RescueDragonEngine.WIN?engine.seed*6364136223846793005L+1442695040888963407L:engine.seed;
                        int nextStage=engine.state==RescueDragonEngine.WIN?engine.stage+1:engine.stage;
                        report();newRound(nextSeed,nextStage);
                    }
                }
                return true;
            }
            if(engine.state==RescueDragonEngine.READY&&y>=577&&y<=625){
                if(x>=20&&x<=154)engine.clearPlan();
                else if(x>=203&&x<=340){engine.start();lastFrame=0;}
                invalidate();return true;
            }
            engine.beginStroke(x,y);invalidate();return true;
        }
        if(action==MotionEvent.ACTION_MOVE){if(!paused&&!suspended)engine.drawTo(x,y);invalidate();return true;}
        if(action==MotionEvent.ACTION_UP){if(!paused&&!suspended)engine.drawTo(x,y);engine.endStroke();invalidate();performClick();return true;}
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){engine.endStroke();invalidate();return true;}
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
