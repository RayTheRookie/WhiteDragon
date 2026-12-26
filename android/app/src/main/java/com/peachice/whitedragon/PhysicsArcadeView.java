package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Two original offline physics games. */
final class PhysicsArcadeView extends View {
    final int mode; final GameView.Listener listener; final Typeface font;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Path path=new Path(); final Rect src=new Rect(); final RectF dst=new RectF();
    PhysicsArcadeEngine.Jump jump; PhysicsArcadeEngine.Merge merge;
    float scale=1,ox,oy; long last;
    boolean started,paused,suspended,closed,reported,drag;
    static final int INK=0xff473760,PURPLE=0xff8468bd,LIGHT=0xffece4f7,SOFT=0xff9682aa;
    static final String[] LEVEL={"OpenAI","小软团","角芽龙","翼仔龙","睡睡龙","探头龙","幼龙娘","小龙娘","龙公主","大龙娘"};
    static final String[] MERGE_SAY={"咦，它又长大啦！","嘿嘿，变得更圆乎乎了！","这只好可爱呀！","两只小龙抱在一起啦！"};
    static final String[] JUMP_SAY={"呼，站稳啦！","刚刚那一下好漂亮！","嘿咻，跳过来啦！"};
    final Bitmap bg,platformA,platformB,cabinet,burst,feedbackHead,jumpHero,jumpFlight;
    final Bitmap[] levels=new Bitmap[10],smallLevels=new Bitmap[10],previewLevels=new Bitmap[4];
    int seenMerge,seenActions;
    long fxAt;
    float fxX,fxY;
    String feedback="";
    static final long FX_MS=750;
    PhysicsArcadeView(Context ctx,int mode,GameView.Listener listener){
        super(ctx);this.mode=mode;this.listener=listener;font=PetFonts.cute(ctx);
        bg=GameArt.get(ctx,mode==8?"physics_jump_bg.png":"physics_merge_bg.png");
        platformA=mode==8?GameArt.get(ctx,"physics_jump_pedestal_a.png"):null;
        platformB=mode==8?GameArt.get(ctx,"physics_jump_pedestal_b.png"):null;
        cabinet=mode==9?GameArt.get(ctx,"physics_merge_cabinet.png"):null;
        burst=GameArt.get(ctx,"physics_merge_burst.png");
        feedbackHead=GameArt.get(ctx,"physics_feedback_head.png");jumpHero=GameArt.get(ctx,"physics_jump_hero.png");jumpFlight=mode==8?GameArt.get(ctx,"physics_jump_flight.png"):null;
        if(mode==9){for(int i=0;i<levels.length;i++){levels[i]=GameArt.get(ctx,"physics_merge_lv"+i+".png");smallLevels[i]=GameArt.get(ctx,"physics_merge_small"+i+".png");}for(int i=0;i<4;i++)previewLevels[i]=GameArt.get(ctx,"physics_merge_preview"+i+".png");}
        newRound();setClickable(true);setFocusable(true);
        setContentDescription(mode==8?"龙龙跳一跳。长按蓄力，松手跳到下一台。":"合成大龙娘。拖动选择落点，松手落下，相同龙合成高级龙。");
    }
    private void newRound(){
        jump=mode==8?new PhysicsArcadeEngine.Jump(System.nanoTime()):null;
        merge=mode==9?new PhysicsArcadeEngine.Merge(System.nanoTime()):null;
        started=paused=reported=drag=false;last=0;seenMerge=seenActions=0;fxAt=0;feedback="";invalidate();
    }
    private boolean finished(){return jump!=null?jump.finished:merge.finished;}
    private int score(){return jump!=null?jump.score:merge.score;}
    private int actions(){return jump!=null?jump.actions:merge.actions;}
    private double elapsed(){return jump!=null?jump.elapsed:merge.elapsed;}
    private int collisions(){return jump!=null?jump.collisions:merge.collisions;}
    private void report(){
        if(reported)return;reported=true;
        if(started&&(actions()>0||collisions()>0))listener.onResult(mode,score(),actions(),(long)(elapsed()*1000),finished(),collisions());
    }
    void suspend(boolean value){suspended=value;drag=false;last=0;if(jump!=null)jump.cancel();invalidate();}
    void close(){if(closed)return;closed=true;report();listener.onClose();}
    @Override protected void onDetachedFromWindow(){closed=true;report();super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){scale=Math.max(.01f,Math.min(w/360f,h/640f));ox=(w-scale*360)/2;oy=(h-scale*640)/2;}
    private void color(int n){p.setColor(n);p.setShader(null);p.setStyle(Paint.Style.FILL);}
    private void rect(Canvas c,float l,float t,float r,float b,float rad,int n){color(n);c.drawRoundRect(l,t,r,b,rad,rad,p);}
    private void oval(Canvas c,float l,float t,float r,float b,int n){color(n);c.drawOval(l,t,r,b,p);}
    private void circle(Canvas c,float x,float y,float r,int n){color(n);c.drawCircle(x,y,r,p);}
    private void line(Canvas c,float x,float y,float x2,float y2,float width,int n){color(n);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(width);c.drawLine(x,y,x2,y2,p);}
    private void tri(Canvas c,float x,float y,float x2,float y2,float x3,float y3,int n){path.reset();path.moveTo(x,y);path.lineTo(x2,y2);path.lineTo(x3,y3);path.close();color(n);c.drawPath(path,p);}
    private void text(Canvas c,String s,float x,float y,float size,int n,boolean centered){color(n);p.setTypeface(font);p.setTextAlign(centered?Paint.Align.CENTER:Paint.Align.LEFT);p.setTextSize(size);c.drawText(s,x,y,p);}
    private void panel(Canvas c,float l,float t,float r,float b){rect(c,l,t+3,r,b+3,15,0x277753a2);rect(c,l,t,r,b,15,0xfffefaff);}
    private void button(Canvas c,float l,float t,float r,float b,String label,boolean strong){rect(c,l,t,r,b,11,strong?PURPLE:LIGHT);text(c,label,(l+r)/2,(t+b)/2+5,14,strong?Color.WHITE:INK,true);}
    private void image(Canvas c,Bitmap b,float l,float t,float r,float bottom){
        if(b==null)return;
        dst.set(l,t,r,bottom);color(Color.WHITE);c.drawBitmap(b,null,dst,p);
    }
    private void background(Canvas c,float w,float h){
        if(bg==null){rect(c,0,0,w,h,0,0xffe9ddfa);return;}
        float factor=Math.max(w/bg.getWidth(),h/bg.getHeight());
        float bw=bg.getWidth()*factor,bh=bg.getHeight()*factor;
        image(c,bg,(w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2);
    }
    private void sprite(Canvas c,float x,float y,float w,float h){
        Bitmap b=jumpFlight;
        if(b!=null&&jump.jumping){
            int cw=b.getWidth()/8,ch=b.getHeight(),frame=(int)(elapsed()*9)%8;
            src.set(cw*frame,0,cw*(frame+1),ch);dst.set(x-w/2,y-h,x+w/2,y);
            color(Color.WHITE);c.drawBitmap(b,src,dst,p);
        }else image(c,jumpHero,x-w/2,y-h,x+w/2,y);
    }
    private void platform(Canvas c,float x,float w,int n){
        float y=410;
        Bitmap art=n==0xffd5e8f7?platformA:platformB;
        if(art!=null)image(c,art,x-w/2,y-8,x+w/2,y+43);
    }
    private void feedback(long now){
        if(!started||paused||suspended)return;
        if(merge!=null&&seenMerge!=merge.mergeSerial){
            seenMerge=merge.mergeSerial;fxAt=now;fxX=merge.mergeX;fxY=merge.mergeY;
            feedback=merge.mergeLevel==PhysicsArcadeEngine.Merge.MAX?"大龙娘诞生啦！":MERGE_SAY[seenMerge%MERGE_SAY.length];
        }
        if(jump!=null&&seenActions!=jump.actions){
            seenActions=jump.actions;fxAt=now;fxX=80+jump.x-jump.camera;fxY=365;
            feedback=jump.perfect?(jump.streak>=3?"哇，一连好几次都跳正了！":"刚好落在中间！"):JUMP_SAY[seenActions%JUMP_SAY.length];
        }
    }
    private void effect(Canvas c,long now){
        if(fxAt==0||now-fxAt>=FX_MS)return;
        float t=(now-fxAt)/(float)FX_MS,r=40+48*t;
        if(burst!=null){dst.set(fxX-r,fxY-r,fxX+r,fxY+r);color(Color.WHITE);p.setAlpha((int)(105*(1-t)));c.drawBitmap(burst,null,dst,p);p.setAlpha(255);}
        color((int)(160*(1-t))<<24|0xffd777);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.5f);c.drawCircle(fxX,fxY,10+40*t,p);p.setStyle(Paint.Style.FILL);
    }
    private void bubble(Canvas c,long now,String idle){
        boolean active=fxAt!=0&&now-fxAt<2300;
        image(c,feedbackHead,6,567,61,622);
        CasinoSpeechBubble.compact(getContext(),c,p,font,active?feedback:idle,202,580,292,42,13,44,592);
    }
    private void jumpScene(Canvas c){
        c.save();c.clipRect(0,115,360,565);
        float cur=80+jump.current-jump.camera,target=80+jump.target-jump.camera;
        platform(c,cur,jump.currentWidth,0xffd5e8f7);platform(c,target,jump.width,0xfff1d3e8);
        if(jump.charging){
            float dest=80+jump.current+PhysicsArcadeEngine.Jump.distance(jump.hold)-jump.camera;
            line(c,cur,464,dest,464,3,PURPLE);circle(c,dest,464,5,PURPLE);
        }
        float px=80+jump.x-jump.camera;
        oval(c,px-19,400,px+19,410,0x2c493167);
        float h=jump.charging?82-20*jump.hold/PhysicsArcadeEngine.Jump.MAX_HOLD:82;
        sprite(c,px,410-jump.height,75,h);

        c.restore();
        rect(c,26,530,334,541,6,0xffdcd0eb);
        rect(c,26,530,26+308*jump.hold/PhysicsArcadeEngine.Jump.MAX_HOLD,541,6,PURPLE);
    }
    private void dragon(Canvas c,float x,float y,float r,int lv){
        // Same exact radius as physics; precomposed images fit inside the circle.
        image(c,scale<=1.3f?smallLevels[lv]:levels[lv],x-r,y-r,x+r,y+r);
    }
    private void mergeScene(Canvas c){
        PhysicsArcadeEngine.Merge m=merge;
        color(Color.WHITE);p.setShader(new LinearGradient(20,160,340,558,0x26fffaff,0x78f9f3ff,Shader.TileMode.CLAMP));
        c.drawRoundRect(18,156,342,568,13,13,p);p.setShader(null);
        // Illustrated machine on the same physical rectangle; wall/overflow guides remain visible.
        if(cabinet!=null)image(c,cabinet,8,551,352,581);
        rect(c,20,159,340,558,3,0x25fffaff);
        line(c,27,176,27,542,4,0x54ffffff);line(c,333,176,333,542,3,0x54ffffff);
        line(c,20,158,340,158,2,m.overflow>0?0xffdb648b:0xffb5a0d1);
        line(c,20,160,20,558,2,0x9f7958a6);line(c,340,160,340,558,2,0x9f7958a6);
        line(c,20,558,340,558,3,0xaf7958a6);
        float r=PhysicsArcadeEngine.Merge.RAD[m.next];
        if(m.cooldown<=0&&!finished()){
            line(c,m.dropX,132,m.dropX,548,1.2f,0x60846abd);
            dragon(c,m.dropX,144-r,r,m.next);
        }
        for(PhysicsArcadeEngine.Merge.Ball b:m.balls)dragon(c,b.x,b.y,b.r(),b.level);
        rect(c,280,93,346,143,13,0xdffefaff);image(c,previewLevels[m.nextAfter],297,105,329,137);text(c,"下一只",313,105,10,INK,true);
        rect(c,14,94,135,121,12,0xdffefaff);text(c,"最高："+LEVEL[m.largest],24,112,12,INK,false);
        if(m.overflow>0)text(c,"注意！已经堆到顶部",180,183,13,0xffc65579,true);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(closed)return;
        long now=SystemClock.uptimeMillis();
        if(started&&!paused&&!suspended&&!finished()){
            if(last!=0){float dt=Math.min(.1f,Math.max(0,now-last)/1000f);if(jump!=null)jump.advance(dt);else merge.advance(dt);}
            last=now;
        }else last=0;
        if(finished())report();
        feedback(now);
        background(c,getWidth(),getHeight());
        c.save();c.translate(ox,oy);c.scale(scale,scale);

        panel(c,12,10,348,90);
        text(c,mode==8?"龙龙跳一跳":"合成大龙娘",24,39,22,INK,false);
        button(c,248,18,282,49,paused?"▶":"Ⅱ",false);button(c,288,18,339,49,"退出",false);
        text(c,"本轮 "+score()+" 分  ·  "+(mode==8?"跳过":"落下")+" "+actions()+" 次",24,66,14,INK,false);
        if(jump!=null)jumpScene(c);else mergeScene(c);
        effect(c,now);
        bubble(c,now,mode==8?"按住我，松手就跳啦！":"挑个空一点的地方放下吧！");
        if(finished()||!started||paused||suspended){
            rect(c,0,90,360,640,0,0x66493661);panel(c,35,228,325,420);
            text(c,finished()?"本轮结束！":paused||suspended?"暂停中":mode==8?"跃上云端！":"小龙合成工坊",180,265,24,INK,true);
            text(c,finished()?"获得 "+score()+" 分":mode==8?"长按蓄力，松手跳到下一台":"移动小龙，相同龙合成更大的龙",180,294,13,SOFT,true);
            if(finished()){String s=listener.resultSummary();if(s!=null&&!s.isEmpty()){
                int mid=Math.min(23,s.length());text(c,s.substring(0,mid),180,318,11,PURPLE,true);
                if(mid<s.length())text(c,s.substring(mid),180,334,11,PURPLE,true);
            }}
            button(c,77,352,283,397,suspended?"等待恢复":finished()?"再来一局":paused?"继续":"开始",true);
        }
        c.restore();
        if(started&&!paused&&!suspended&&!finished())postInvalidateOnAnimation();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(closed)return false;
        float x=(e.getX()-ox)/scale,y=(e.getY()-oy)/scale;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(y<55&&x>=288){close();return true;}
                if(suspended)return true;
                if(y<55&&x>=248&&x<283&&started&&!finished()){paused=!paused;last=0;drag=false;if(jump!=null)jump.cancel();invalidate();return true;}
                if(!started||paused||finished()){
                    if(x>=77&&x<=283&&y>=352&&y<=397){
                        if(finished()){if(listener.canRestart())newRound();}
                        else{started=true;paused=false;last=0;}invalidate();
                    }
                    return true;
                }
                if(y>=95&&y<=585){drag=true;if(jump!=null)jump.begin();else merge.aim(x);invalidate();}
                return true;
            case MotionEvent.ACTION_MOVE:if(drag&&merge!=null&&!paused&&!finished()){merge.aim(x);invalidate();}return true;
            case MotionEvent.ACTION_UP:if(drag&&!paused&&!suspended&&!finished()){if(jump!=null)jump.release();else{merge.aim(x);merge.drop();}invalidate();}drag=false;performClick();return true;
            case MotionEvent.ACTION_CANCEL:drag=false;if(jump!=null)jump.cancel();return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
