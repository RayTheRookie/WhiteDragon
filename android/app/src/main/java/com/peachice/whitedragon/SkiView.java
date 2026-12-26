package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Full-screen native ski course. Drag left/right or tap a lane. */
final class SkiView extends View {
    private static final float W=360,H=640;
    private static final int INK=0xff38556e,BLUE=0xff597fa6,SOFT=0xff8ba5ba;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path path=new Path();
    private final Rect src=new Rect();
    private final RectF dest=new RectF();
    private final GameView.Listener listener;
    private final Typeface font;
    private final int mode;
    private final Bitmap ski,core,course;
    private final Bitmap[] markers=new Bitmap[4];
    private int lastStars,lastGates,lastHits;
    private float feedbackAt=-100;
    private SkiEngine game=new SkiEngine(System.nanoTime());
    private float scale=1,ox,oy;
    private boolean started,paused,suspended,closed,reported,dragging;
    private long lastFrame;
    SkiView(Context context,int mode,GameView.Listener listener){
        super(context);this.mode=mode;this.listener=listener;font=PetFonts.cute(context);
        Bitmap b=null;
        b=GameArt.get(context,"ski_character_art.png");
        if(b==null)b=GameArt.get(context,"ski.webp");
        ski=b;core=PetView.coreBitmap();
        course=GameArt.get(context,"ski_course_art.png");
        String[] names={"ski_tree_art.png","ski_rock_art.png","ski_star_art.png","ski_gate_art.png"};
        for(int i=0;i<names.length;i++)markers[i]=GameArt.get(context,names[i]);
        setClickable(true);setFocusable(true);setContentDescription("滑雪大冒险。左右滑动避开树木与石头，收集星星，穿过旗门，三颗心。");
    }
    void suspend(boolean value){suspended=value;dragging=false;lastFrame=0;invalidate();}
    void close(){if(closed)return;closed=true;report(game.finished);listener.onClose();}
    private void report(boolean finished){
        if(reported)return;reported=true;
        if(started&&game.actions>0)listener.onResult(mode,game.totalScore(),game.actions,game.activeMs(),finished,game.collisions);
    }
    private void restart(){
        if(!listener.canRestart())return;
        game=new SkiEngine(System.nanoTime());lastStars=lastGates=lastHits=0;feedbackAt=-100;started=false;paused=false;reported=false;lastFrame=0;invalidate();
    }
    @Override protected void onDetachedFromWindow(){closed=true;report(game.finished);super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        scale=Math.min(w/W,h/H);if(scale<=0)scale=1;ox=(w-W*scale)/2;oy=(h-H*scale)/2;
        super.onSizeChanged(w,h,ow,oh);
    }
    private void color(int value){p.setShader(null);p.setColor(value);p.setAlpha(Color.alpha(value));p.setStyle(Paint.Style.FILL);p.setStrokeWidth(1);}
    private void rect(Canvas c,float l,float t,float r,float b,float rad,int col){color(col);c.drawRoundRect(l,t,r,b,rad,rad,p);}
    private void circle(Canvas c,float x,float y,float r,int col){color(col);c.drawCircle(x,y,r,p);}
    private void oval(Canvas c,float l,float t,float r,float b,int col){color(col);c.drawOval(l,t,r,b,p);}
    private void text(Canvas c,String s,float x,float y,float size,int col,boolean center){color(col);p.setTypeface(font);p.setTextSize(size);p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);c.drawText(s,x,y,p);}
    private void line(Canvas c,float x,float y,float x2,float y2,float width,int col){color(col);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);}
    private void tri(Canvas c,float x,float y,float x2,float y2,float x3,float y3,int col){path.reset();path.moveTo(x,y);path.lineTo(x2,y2);path.lineTo(x3,y3);path.close();color(col);c.drawPath(path,p);}
    private void panel(Canvas c,float l,float t,float r,float b,float rad){rect(c,l,t+3,r,b+3,rad,0x24466d91);rect(c,l,t,r,b,rad,0xfffcfeff);}
    private void button(Canvas c,float l,float t,float r,float b,String s,boolean strong){rect(c,l,t,r,b,11,strong?BLUE:0xffe7f2fa);text(c,s,(l+r)/2,(t+b)/2+5,14,strong?Color.WHITE:BLUE,true);}
    private void backdrop(Canvas c){
        color(Color.WHITE);p.setShader(new LinearGradient(0,0,0,H,0xffe5f2ff,0xfff9fdff,Shader.TileMode.CLAMP));c.drawRect(0,0,W,H,p);p.setShader(null);
        c.save();c.clipRect(8,110,352,565);
        color(Color.WHITE);p.setShader(new LinearGradient(0,110,0,565,0xffd9ecf8,0xfff9fdff,Shader.TileMode.CLAMP));c.drawRect(8,110,352,565,p);p.setShader(null);
        // Fixed original panorama, moving center snow only.
        // All center details use the same camera projection as obstacles.
        if(course!=null){
            color(Color.WHITE);src.set(0,0,course.getWidth(),course.getHeight());
            dest.set(8,110,352,565);c.drawBitmap(course,src,dest,p);
            snowSurface(c);
        }
        snowDetails(c);
        skiTracks(c);
        for(SkiEngine.Marker m:game.markers){float y=game.screenY(m);if(m.used||y<100||y>610)continue;marker(c,m,y);}
        if(game.stars!=lastStars||game.gates!=lastGates||game.collisions!=lastHits){
            lastStars=game.stars;lastGates=game.gates;lastHits=game.collisions;feedbackAt=game.elapsed;
        }
        skier(c);
        float progress=(game.elapsed-feedbackAt)/.65f;
        if(progress>=0&&progress<1){
            int alpha=(int)(255*(1-progress));
            int tint=game.flash>0?0x00dd7b93:0x00ffc95a;
            for(int k=0;k<8;k++){double a=k*Math.PI/4;float r=20+progress*32;circle(c,game.x+(float)Math.cos(a)*r,game.playerY()-17+(float)Math.sin(a)*r,2.5f,(alpha<<24)|tint);}
        }
        for(int i=0;i<20;i++){float x=(i*83+31)%202+79,y=SkiFlow.wrap(i*137,game.cameraDistance()*.54f,455)+110;circle(c,x,y,(i%3+1)*.66f,0x99ffffff);}
        c.restore();
    }
    private void snowSurface(Canvas c){
        // Crop only the painted snow from the panorama. Alternate vertical mirror
        // tiles meet at identical pixels, feathering edges into the far backdrop.
        final float tileH=SkiFlow.SNOW_TILE;
        final float l=68,r=292,fade=30;
        float camera=game.cameraDistance();
        int first=(int)Math.floor(camera/tileH)-1;
        for(int k=first;k<=first+3;k++){
            float top=110+k*tileH-camera;
            if(top+tileH<110||top>565)continue;
            c.save();
            if((k&1)!=0)c.scale(1,-1,180,top+tileH/2);
            for(int b=0;b<13;b++){
                float left,right;int alpha;
                if(b<6){left=l+b*fade/6;right=left+fade/6;alpha=(int)(207*(b+.5f)/6);}
                else if(b==6){left=l+fade;right=r-fade;alpha=207;}
                else{left=r-fade+(b-7)*fade/6;right=left+fade/6;alpha=(int)(207*(12.5f-b)/6);}
                int a=Math.round(course.getWidth()*(.36f+.28f*(left-l)/(r-l)));
                int z=Math.round(course.getWidth()*(.36f+.28f*(right-l)/(r-l)));
                src.set(a,course.getHeight()/5,z,course.getHeight()*4/5);dest.set(left,top-.65f,right,top+tileH+.65f);
                color(Color.WHITE);p.setAlpha(alpha);c.drawBitmap(course,src,dest,p);
            }
            c.restore();
        }
    }
    private void snowDetails(Canvas c){
        // Broad soft snow grooves and scattered tiny powder glints: staggered
        // in world space, with no jumping row index when the camera scrolls.
        float camera=game.cameraDistance();
        int first=(int)Math.floor(camera/96)-1;
        for(int k=first;k<=first+7;k++){
            float y=110+k*96-camera;
            int hash=Math.floorMod(k*49+17,97);
            float x=97+hash*1.7f;
            line(c,x-21,y+14,x+19,y,5.4f,0x2282a0c9);
            line(c,x-20,y+11,x+20,y-3,2.4f,0x88ffffff);
            line(c,87,y+50,118,y+40,3.2f,0x4495b4d4);
            line(c,244,y+60,275,y+50,3.1f,0x4495b4d4);
            for(int j=0;j<5;j++){
                float px=78+Math.floorMod(k*61+j*73,204),py=y+33+j*8;
                circle(c,px,py,1.4f+(j%2)*.5f,0x55a2c3df);
            }
        }
    }
    private void skiTracks(Canvas c){
        if(game.trail.isEmpty()||game.distance<=0)return;
        float y=game.playerY()+5;
        // Four continuous paths, two actual grooves and their soft snow
        // highlights. A screen-space alpha gradient fades only old marks.
        // This avoids dotted joins and places the last point at the ski feet.
        for(int k=-1;k<=1;k+=2){
            for(int highlight=0;highlight<2;highlight++){
                float off=k*10+(highlight==1?1.5f:0);
                path.reset();boolean first=true;
                for(SkiEngine.TrackPoint q:game.trail){
                    float px=q.x+off,py=game.worldScreenY(q.at)+5;
                    if(first){path.moveTo(px,py);first=false;}
                    else path.lineTo(px,py);
                }
                path.lineTo(game.x+off,y);
                color(Color.WHITE);
                p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeWidth(highlight==1?1.4f:3.2f);
                int tint=highlight==1?0x00ffffff:0x007898c3;
                int end=highlight==1?0xb9ffffff:0x877898c3;
                p.setShader(new LinearGradient(0,y-SkiEngine.TRAIL_LENGTH,0,y,tint,end,Shader.TileMode.CLAMP));
                c.drawPath(path,p);p.setShader(null);p.setStyle(Paint.Style.FILL);
            }
        }
    }
    private void tree(Canvas c,float x,float y,float s){
        oval(c,x-15*s,y-3*s,x+19*s,y+8*s,0x27546e85);
        rect(c,x-3*s,y-15*s,x+3*s,y+3*s,1,0xff937c79);
        tri(c,x,y-43*s,x-17*s,y-12*s,x+17*s,y-12*s,0xff62909a);
        tri(c,x,y-34*s,x-20*s,y-5*s,x+20*s,y-5*s,0xff719ca6);
        tri(c,x,y-43*s,x-12*s,y-23*s,x+11*s,y-23*s,0xfff5fbff);
        tri(c,x,y-34*s,x-14*s,y-15*s,x+14*s,y-15*s,0xffeef9ff);
    }
    private void marker(Canvas c,SkiEngine.Marker m,float y){
        float x=m.x;
        Bitmap art=markers[m.kind];
        if(art!=null){
            float w=m.kind==SkiEngine.GATE?60:m.kind==SkiEngine.STAR?34:m.kind==SkiEngine.TREE?48:44;
            float h=w*art.getHeight()/art.getWidth();src.set(0,0,art.getWidth(),art.getHeight());
            dest.set(x-w/2,y-(m.kind==SkiEngine.STAR?h/2:h*.75f),x+w/2,y+(m.kind==SkiEngine.STAR?h/2:h*.25f));
            color(Color.WHITE);c.drawBitmap(art,src,dest,p);return;
        }
        if(m.kind==SkiEngine.TREE){tree(c,x,y,1f);}
        else if(m.kind==SkiEngine.ROCK){
            oval(c,x-19,y-8,x+22,y+10,0x355b85a0);rect(c,x-17,y-16,x+19,y+4,8,0xff849ab0);
            rect(c,x-15,y-19,x+15,y-5,8,0xffeef8ff);line(c,x-11,y+1,x+8,y+2,2,0xff6f879e);
        }else if(m.kind==SkiEngine.GATE){
            for(int k:new int[]{-1,1}){float fx=x+k*24;line(c,fx,y+10,fx,y-30,3,0xff7995b4);tri(c,fx,y-30,fx+k*18,y-23,fx,y-14,0xff9b79d0);}
            line(c,x-24,y,x+24,y,2,0x999b79d0);
        }else{
            circle(c,x,y,17,0x33f9c865);path.reset();
            for(int i=0;i<10;i++){double theta=-Math.PI/2+i*Math.PI/5;float r=i%2==0?13:6;float sx=x+(float)Math.cos(theta)*r,sy=y+(float)Math.sin(theta)*r;if(i==0)path.moveTo(sx,sy);else path.lineTo(sx,sy);}
            path.close();color(0xffffc956);c.drawPath(path,p);color(0xffdca948);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
        }
    }
    private void skier(Canvas c){
        float x=game.x,y=game.playerY();
        oval(c,x-23,y-1,x+23,y+10,0x31577b9a);
        float lean=game.vx/345f*16+SkiFlow.rideLean(game.distance);
        float bob=SkiFlow.rideBob(game.distance);
        if(game.shield>0&&((int)(game.elapsed*8)%2)==0)circle(c,x,y-24,35,0x45a7ddff);
        c.save();c.translate(0,bob);c.rotate(lean,x,y);
        Bitmap sports=listener.plumpAppearance()?PetView.plumpSportsBitmap():null;
        Bitmap b=ski!=null?ski:core;
        if(sports!=null){
            int cw=sports.getWidth()/4,ch=sports.getHeight()/2;
            int frame=game.vx<-35?1:game.vx>35?2:(SkiFlow.rideAccent(game.distance)?3:0);
            src.set(frame*cw,ch,(frame+1)*cw,2*ch);
            float width=78,height=width*ch/cw;dest.set(x-width/2,y+8-height,x+width/2,y+8);
            color(Color.WHITE);c.drawBitmap(sports,src,dest,p);
        }else if(b!=null){
            int cols,rows;
            if(ski!=null){cols=b.getWidth()>3*b.getHeight()?8:4;rows=cols==8?1:2;}
            else{cols=8;rows=3;}
            int cw=b.getWidth()/cols,ch=b.getHeight()/rows;
            int frame=0;
            if(ski!=null){float v=game.vx;frame=game.flash>0?7:game.elapsed-feedbackAt<.65f?6:v<-210?2:v<-35?1:v>210?5:v>35?4:(SkiFlow.rideAccent(game.distance)?3:0);}
            src.set((frame%cols)*cw,(frame/cols)*ch,(frame%cols+1)*cw,(frame/cols+1)*ch);
            float width=ski!=null?100:78,height=width*ch/cw;dest.set(x-width/2,y+8-height,x+width/2,y+8);
            color(Color.WHITE);c.drawBitmap(b,src,dest,p);
        }else{circle(c,x,y-20,22,0xfff8f9ff);text(c,"龙",x,y-15,18,BLUE,true);}
        if(ski==null&&sports==null){line(c,x-20,y+11,x+20,y+11,4,0xff8a75c3);line(c,x-16,y+2,x+24,y+2,3,0xff8a75c3);}
        c.restore();
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(closed)return;long now=SystemClock.uptimeMillis();
        if(started&&!paused&&!suspended&&!game.finished){
            if(lastFrame!=0)game.advance(Math.min(150,Math.max(0,now-lastFrame))/1000d);lastFrame=now;
        }else lastFrame=0;
        if(game.finished)report(true);
        c.drawColor(0xffd8eafa);
        if(course!=null&&ox>1){src.set(0,0,course.getWidth(),course.getHeight());dest.set(0,0,getWidth(),getHeight());color(Color.WHITE);c.drawBitmap(course,src,dest,p);color(0x66d8eafa);c.drawRect(0,0,getWidth(),getHeight(),p);}
        c.save();c.translate(ox,oy);c.scale(scale,scale);backdrop(c);
        panel(c,12,10,348,104,17);
        text(c,"滑雪大冒险",24,35,22,INK,false);
        button(c,247,18,283,49,paused?"▶":"Ⅱ",false);button(c,288,18,338,49,"退出",false);
        text(c,"分数 "+game.totalScore()+"   ★ "+game.stars,24,63,14,INK,false);
        for(int i=0;i<3;i++)text(c,i<game.lives?"♥":"♡",260+i*24,66,20,i<game.lives?0xffd87093:SOFT,true);
        rect(c,24,79,336,88,5,0xffe2eff7);rect(c,24,79,24+312*game.distance/SkiEngine.COURSE_LENGTH,88,5,0xff89bbd5);
        panel(c,12,575,348,628,15);
        String status=game.elapsed<game.noticeUntil||game.finished?game.notice:"拖动小龙躲避障碍，穿过旗门";
        if(game.elapsed<game.noticeUntil||game.finished)CasinoSpeechBubble.compact(getContext(),c,p,font,status,180,577,320,33,13,game.x,game.playerY()-22);
        else text(c,status,180,597,13,INK,true);
        text(c,"山脚 "+(int)(100*game.distance/SkiEngine.COURSE_LENGTH)+"%  ·  速度 "+(int)(game.speed/SkiEngine.START_SPEED*100)+"%",180,616,11,SOFT,true);
        if(!started&&!game.finished)modal(c,"雪山出发！","左右拖动或点击落点移动","开始滑雪");
        else if(game.finished)endModal(c);
        else if(paused||suspended)modal(c,"滑雪暂停","小龙等你回来",suspended?"等待恢复":"继续滑雪");
        c.restore();
        if(started&&!paused&&!suspended&&!game.finished)postInvalidateOnAnimation();
    }
    private void endModal(Canvas c){
        String reward=listener.resultSummary();
        rect(c,0,105,W,570,0,0x55728daa);panel(c,35,236,325,409,20);
        text(c,game.lives>0?"到达山脚！":"雪地摔倒啦",180,270,24,INK,true);
        text(c,"本轮 "+game.totalScore()+" 分 · 星星 "+game.stars+" · 碰撞 "+game.collisions,180,294,13,SOFT,true);
        if(game.actions==0)reward="没有操控，不计成长奖励";
        if(reward!=null&&!reward.isEmpty()){
            int mid=reward.length()>24?reward.length()/2:reward.length();
            text(c,reward.substring(0,mid),180,316,11,BLUE,true);
            if(mid<reward.length())text(c,reward.substring(mid),180,331,11,BLUE,true);
        }
        button(c,77,352,283,394,"再来一局",true);
    }
    private void modal(Canvas c,String title,String summary,String action){
        rect(c,0,105,W,570,0,0x55728daa);panel(c,42,270,318,409,20);
        text(c,title,180,305,24,INK,true);text(c,summary,180,333,13,SOFT,true);
        button(c,77,352,283,394,action,true);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(closed)return false;
        float x=(e.getX()-ox)/scale,y=(e.getY()-oy)/scale;
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            if(y<55&&x>288){close();return true;}
            if(suspended)return true;
            if(x>247&&x<283&&y<55&&started&&!game.finished){paused=!paused;dragging=false;lastFrame=0;invalidate();return true;}
            if((game.finished||paused||!started)&&x>=77&&x<=283&&y>=352&&y<=394){
                if(game.finished)restart();
                else if(paused){paused=false;lastFrame=0;}
                else if(!started){started=true;lastFrame=0;}
                invalidate();return true;
            }
            if(started&&!paused&&!game.finished&&y>=110&&y<=565){dragging=true;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);game.steer(x);invalidate();}
            return true;
        }
        if(a==MotionEvent.ACTION_MOVE&&dragging&&!paused&&!suspended){game.steer(x);invalidate();return true;}
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){dragging=false;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);performClick();return true;}
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
