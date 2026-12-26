package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * Explicitly started, self-contained native Canvas mini-game. It requires no
 * screen/Accessibility capture; the host owns the overlay window. Closing it
 * relinquishes all input and reports the round at most once.
 */
final class GameView extends View {
    static final int BASKETBALL=GameEngine.BASKETBALL,ROPE=GameEngine.ROPE,PINGPONG=GameEngine.PINGPONG,FLAPPY=GameEngine.FLAPPY;
    interface Listener {
        void onResult(int mode,int score,int successfulActions,long activeMs,boolean finished);
        default void onResult(int mode,int score,int successfulActions,long activeMs,boolean finished,int collisions){
            onResult(mode,score,successfulActions,activeMs,finished);
        }
        void onClose();
        default boolean canRestart(){return true;}
        default String resultSummary(){return "";}
        default boolean plumpAppearance(){return false;}
    }
    private static final int INK=0xff413252, PURPLE=0xff7953b5, SOFT=0xffa28ab8, WHITE=0xfffdf9ff,
            PINK=0xffdc91b9;
    private final int mode;
    private final Listener listener;
    private GameEngine game;
    private int hockeyDifficulty=GameEngine.EASY;
    private final String[] difficultyNames={"简单","普通","困难"};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path path=new Path();
    private final Rect bmpSrc=new Rect();
    private final RectF rect=new RectF();
    private final Typeface font;
    private final Bitmap dragon,jumpAtlas,flightAtlas;
    private final Bitmap sportsBackground,sportsHead,sportsHeadSmall,sportsCharacter,sportsCharacterSmall,sportsCharacterTiny,ropeCharacter,ropeCharacterSmall;
    private Bitmap gutterBackground,fieldBackground;
    private final Bitmap[] sportsProps=new Bitmap[12];
    private int observedScore=0, observedAiScore=0, scoreBurst=0;
    private long burstAt=0;
    private static final String[] PROP_NAMES={"ball","hoop","handle","mallet_pink","mallet_blue","puck","column","cap","shield","slow","star","spark"};
    private static final String[] BACKGROUND_NAMES={"basket","rope","hockey","flight"};
    private boolean started=false,paused=false,suspended=false,reported=false,closed=false;
    private long lastFrame=0,tapAt=0;
    private float sx=1,ox=0,oy=0,tapX,tapY;
    private boolean tapGood;
    private final String[] names={"云朵投篮","小龙跳绳","空气曲棍球","Flappy Dragon"};
    private final String[] subtitles={"接力托球 · 双侧球筐","节拍挑战 · 连跳加分","桌面冰球 · 小龙双人对战","轻点振翅 · 云端穿越"};
    GameView(Context context,int mode,Listener listener){
        super(context);this.mode=mode;this.listener=listener;
        game=new GameEngine(mode,System.nanoTime());
        font=PetFonts.cute(context);
        Bitmap found=PetView.coreBitmap();
        if(found==null)found=GameArt.get(context,"core_dense.webp");
        dragon=found;jumpAtlas=PetView.jumpBitmap();
        Bitmap flight=null;
        if(mode==FLAPPY){Bitmap bmp=GameArt.get(context,"flight.webp");if(bmp!=null&&bmp.getWidth()%4==0&&bmp.getHeight()%2==0)flight=bmp;}
        flightAtlas=flight;
        sportsBackground=SportsArt.get(context,"sports_"+BACKGROUND_NAMES[mode]+".png");
        sportsHead=SportsArt.get(context,"sports_head.png");
        sportsHeadSmall=SportsArt.get(context,"sports_head_small.png");
        sportsCharacter=SportsArt.get(context,"sports_character.png");
        sportsCharacterSmall=SportsArt.get(context,"sports_character_small.png");
        sportsCharacterTiny=SportsArt.get(context,"sports_character_tiny.png");
        ropeCharacter=mode==ROPE?SportsArt.get(context,"sports_rope_character.png"):null;
        ropeCharacterSmall=mode==ROPE?SportsArt.get(context,"sports_rope_character_small.png"):null;
        int[] required=mode==BASKETBALL?new int[]{0,1,11}:mode==ROPE?new int[]{2,11}:mode==PINGPONG?new int[]{3,4,5,11}:new int[]{6,7,8,9,10,11};
        for(int i:required)sportsProps[i]=SportsArt.get(context,"sports_"+PROP_NAMES[i]+".png");
        setClickable(true);setFocusable(true);
        setContentDescription(names[mode]+"，点开始游戏。右上角暂停和退出。");
    }
    /** Host may stop the game when hiding its overlay or screen-locking. */
    void suspend(boolean value){suspended=value;lastFrame=0;invalidate();}
    /** Host or the exit control can close. Result and close callbacks occur once. */
    void close(){
        if(closed)return;closed=true;report(game.finished);listener.onClose();
    }
    private void report(boolean finished){
        if(reported)return;reported=true;
        listener.onResult(mode,game.score,game.actions,game.activeMs(),finished,
                mode==FLAPPY?game.collisions:mode==BASKETBALL?3-game.lives:0);
    }
    private void restartFlappy(){
        if(mode!=FLAPPY||!game.finished||closed)return;
        report(true);
        if(!listener.canRestart()){
            android.widget.Toast.makeText(getContext(),"先让小龙休息、吃点东西吧～",android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        game=new GameEngine(mode,System.nanoTime());
        reported=false;paused=false;started=true;lastFrame=0;tapAt=0;observedScore=0;observedAiScore=0;burstAt=0;
        // Restart uses the same responsive first flap as a normal play tap.
        game.tap(GameEngine.FLAP_X,game.flapY);invalidate();
    }
    @Override protected void onDetachedFromWindow(){closed=true;report(game.finished);super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        super.onSizeChanged(w,h,oldw,oldh);sx=Math.min(w/GameEngine.W,h/GameEngine.H);
        if(sx<=0)sx=1;ox=(w-sx*GameEngine.W)/2;oy=(h-sx*GameEngine.H)/2;
        // Scale once on geometry changes rather than bicubic resampling a full backdrop every frame.
        gutterBackground=null;fieldBackground=sportsBackground;
        if(sportsBackground!=null&&w>0&&h>0){
            float fw=mode==PINGPONG?GameEngine.RIGHT-GameEngine.LEFT:330f,fh=mode==PINGPONG?GameEngine.HOCKEY_BOTTOM-GameEngine.HOCKEY_TOP:420f;
            fieldBackground=Bitmap.createScaledBitmap(sportsBackground,Math.max(1,Math.min(1600,Math.round(fw*sx))),Math.max(1,Math.min(1600,Math.round(fh*sx))),true);
            if(ox>3||oy>3){
                int sw=sportsBackground.getWidth(),sh=sportsBackground.getHeight();float ratio=(float)w/h;
                int cw=Math.max(1,Math.min(sw,Math.round(sh*ratio))),ch=Math.max(1,Math.min(sh,Math.round(sw/ratio)));
                Bitmap crop=Bitmap.createBitmap(sportsBackground,(sw-cw)/2,(sh-ch)/2,cw,ch);
                gutterBackground=Bitmap.createScaledBitmap(crop,Math.min(w,1920),Math.min(h,1920),true);
            }
        }
    }
    private void solid(int color){p.setShader(null);p.setColor(color);p.setAlpha(Color.alpha(color));p.setStyle(Paint.Style.FILL);p.setStrokeWidth(1);}
    private void round(Canvas c,float a,float b,float d,float e,float r,int color){
        solid(color);c.drawRoundRect(a,b,d,e,r,r,p);
    }
    private void gradient(Canvas c,float a,float b,float d,float e,float r,int one,int two){
        solid(one);p.setShader(new LinearGradient(a,b,d,e,one,two,Shader.TileMode.CLAMP));c.drawRoundRect(a,b,d,e,r,r,p);p.setShader(null);
    }
    private void label(Canvas c,String s,float x,float y,float size,int color,boolean center){
        solid(color);p.setTypeface(font);p.setTextSize(size);p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);
        c.drawText(s,x,y,p);
    }
    private void number(Canvas c,String s,float x,float y,float size,int color,boolean center){
        solid(color);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);p.setTextSize(size);c.drawText(s,x,y,p);
    }
    private void line(Canvas c,float x0,float y0,float x1,float y1,float width,int color){
        solid(color);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x0,y0,x1,y1,p);
    }
    private void circle(Canvas c,float x,float y,float r,int color){solid(color);c.drawCircle(x,y,r,p);}
    private void panel(Canvas c,float l,float t,float r,float b,float radius){
        round(c,l,t+4,r,b+4,radius,0x243d295a);round(c,l,t,r,b,radius,WHITE);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(closed)return;
        long now=SystemClock.uptimeMillis();
        if(started&&!paused&&!suspended&&!game.finished){
            if(lastFrame!=0)game.advance(Math.min(.10,(now-lastFrame)/1000d));lastFrame=now;
        }else lastFrame=0;
        if(game.score>observedScore){scoreBurst=game.score-observedScore;burstAt=now;}
        if(game.aiScore>observedAiScore&&mode==PINGPONG){scoreBurst=0;burstAt=now;}
        observedScore=game.score;observedAiScore=game.aiScore;
        if(game.finished)report(true);
        c.drawColor(0xffeadff3);
        if(gutterBackground!=null){
            art(c,gutterBackground,0,0,getWidth(),getHeight());
            round(c,0,0,getWidth(),getHeight(),0,0x65f9efff);
        }
        c.save();c.translate(ox,oy);c.scale(sx,sx);
        gradient(c,0,0,360,640,0,0xfffaf1fb,0xffe4d4f6);
        // Decorative clouds/stars kept outside the actual play area.
        circle(c,20,92,20,0x55ffffff);circle(c,346,116,31,0x55ffffff);
        label(c,"✦",14,31,16,SOFT,false);
        label(c,names[mode],34,35,24,INK,false);
        label(c,subtitles[mode],22,56,12,SOFT,false);
        control(c,244,13,282,45,paused?"▶":"Ⅱ");
        control(c,294,13,345,45,"退出");
        panel(c,17,73,343,128,16);
        label(c,"得分",31,93,12,SOFT,false);number(c,""+game.score,31,117,24,INK,false);
        line(c,119,85,119,118,1,0xffe6d9ef);
        if(mode==BASKETBALL){
            label(c,"剩余机会",138,93,12,SOFT,false);
            label(c,hearts(game.lives),138,116,19,PINK,false);
            number(c,Math.max(0,45-(int)game.elapsed)+"s",324,112,19,PURPLE,true);
        } else if(mode==ROPE){
            label(c,"连续",137,93,12,SOFT,false);number(c,""+game.streak,137,116,22,PURPLE,false);
            label(c,"每5下奖励",219,106,13,SOFT,false);
        } else if(mode==FLAPPY){
            label(c,"穿越 "+game.actions,135,94,12,SOFT,false);
            label(c,"难度 "+(1+(int)(game.flapDifficulty()*4)),135,112,12,PURPLE,false);
            round(c,135,118,209,122,2,0xffede5f5);round(c,135,118,135+74*game.flapDifficulty(),122,2,0xffac7bd4);
            drawPickup(c,225,94,GameEngine.SHIELD,game.shield?8:6);label(c,game.shield?"护盾已就绪":"无护盾",238,99,11,game.shield?0xff347aa1:SOFT,false);
            drawPickup(c,225,114,GameEngine.SLOW,6);label(c,game.slowUntil>game.elapsed?String.format(java.util.Locale.ROOT,"慢速 %.1fs",game.slowUntil-game.elapsed):"时光未激活",238,119,11,0xff8f66bd,false);
        } else {
            label(c,"小龙 · "+difficultyNames[hockeyDifficulty],137,93,12,SOFT,false);number(c,""+game.aiScore,137,116,22,PURPLE,false);
            number(c,Math.max(0,GameEngine.HOCKEY_SECONDS-(int)game.elapsed)+"s",316,115,17,PURPLE,true);
        }
        panel(c,12,136,348,564,19);
        c.save();path.reset();path.addRoundRect(new RectF(15,139,345,559),17,17,Path.Direction.CW);c.clipPath(path);
        gradient(c,15,139,345,559,0,mode==BASKETBALL?0xfffff2e7:mode==PINGPONG?0xffe5ecf8:mode==FLAPPY?0xffdff5ff:0xfff2eafa,mode==BASKETBALL?0xffefd4ee:mode==FLAPPY?0xffeee0fa:0xffddd0f5);
        if(mode!=PINGPONG)art(c,fieldBackground,15,139,345,559);
        if(mode==BASKETBALL)drawBasket(c);
        else if(mode==ROPE)drawRope(c);
        else if(mode==FLAPPY)drawFlappy(c);
        else drawPing(c);
        if(tapAt!=0&&now-tapAt<350){
            float u=(now-tapAt)/350f;solid((tapGood?0x00ab70bd:0x009383a6)|((int)((1-u)*130)<<24));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.5f);c.drawCircle(tapX,tapY,8+u*25,p);p.setStyle(Paint.Style.FILL);
        }
        c.restore();
        drawScoreFeedback(c,now);

        String message=game.eventEnd>game.elapsed?game.event:
            mode==BASKETBALL?"托一下球底，它就能飞高啦。":
            mode==ROPE?"绳子到脚边前，拍拍我就好啦！":
            mode==FLAPPY?"点一下，我就扑腾一下翅膀！":
            "来，把球往我这边打吧！";
        if(!started)message="准备好，跟小龙一起运动！";
        boolean celebrating=burstAt!=0&&now-burstAt<1600&&scoreBurst>0;
        if(celebrating){
            String[] cheers=mode==BASKETBALL?new String[]{"漂亮的进球！","好准呀！","再来一个！"}:mode==ROPE?new String[]{"跳过去啦！","爸爸节奏超稳！","我们继续！"}:mode==PINGPONG?new String[]{"好球！","嘿呀，这球没接到！","这一球真漂亮！"}:new String[]{"飞过去啦！","翅膀扑棱扑棱！","漂亮的一次穿越！"};
            message=cheers[Math.floorMod(game.score,cheers.length)];
        }
        if(sportsHead!=null){
            Bitmap head=sportsHeadSmall!=null&&43*sx<=60?sportsHeadSmall:sportsHead;
            int cw=head.getWidth()/4,ch=head.getHeight(),frame=celebrating?1+Math.floorMod(game.score,2):mode==PINGPONG&&burstAt!=0&&now-burstAt<1600&&scoreBurst==0?3:0;
            bmpSrc.set(frame*cw,0,(frame+1)*cw,ch);
            rect.set(23,579,66,622);solid(Color.WHITE);c.drawBitmap(head,bmpSrc,rect,p);
        }
        CasinoSpeechBubble.compact(getContext(),c,p,font,message,sportsHead!=null?202:180,579,sportsHead!=null?271:320,34,message.length()>20?12:14,sportsHead!=null?45:180,596);
        label(c,"运动时长 "+game.activeMs()/1000+" 秒",180,616,10,SOFT,true);
        if(!started||paused||suspended||game.finished)drawModal(c);
        c.restore();
        if(started&&!paused&&!suspended&&!game.finished)postInvalidateOnAnimation();
        else if((tapAt!=0&&now-tapAt<350)||(burstAt!=0&&now-burstAt<900&&!paused&&!suspended))postInvalidateOnAnimation();
    }
    private String hearts(int n){StringBuilder s=new StringBuilder();for(int i=0;i<3;i++)s.append(i<n?"♥":"♡");return s.toString();}
    private void control(Canvas c,float l,float t,float r,float b,String s){
        round(c,l,t+2,r,b+2,10,0x22654b8a);round(c,l,t,r,b,10,0xfff7f1ff);label(c,s,(l+r)/2,(t+b)/2+5,13,PURPLE,true);
    }
    private void drawPet(Canvas c,float x,float floorY,float jump,float width,boolean waving){
        float height=width*208f/192f;
        float shadow=1-Math.min(.65f,jump/130f);
        solid(0x285d397c);c.drawOval(x-width*.26f*shadow,floorY-4,x+width*.26f*shadow,floorY+3,p);
        if(!listener.plumpAppearance()&&sportsCharacter!=null){
            int frame=jump>0?3:waving?2:(int)(game.elapsed*2)%8==7?1:0;
            drawSportsCharacter(c,frame,x-width/2,floorY-jump-height,x+width/2,floorY-jump);
            return;
        }
        if(dragon==null){circle(c,x,floorY-jump-height*.52f,width*.4f,0xffbaa5df);label(c,"小龙",x,floorY-jump-height*.48f,18,INK,true);return;}
        Bitmap source=dragon;int columns=8,rows=3,row=0;
        int frame=(int)(game.elapsed*2)%8;
        if((jump>0||waving)&&jumpAtlas!=null){source=jumpAtlas;columns=4;rows=3;row=2;frame=jump>45?1:0;}
        if(listener.plumpAppearance()&&PetView.plumpCoreBitmap()!=null){
            source=PetView.plumpCoreBitmap();columns=4;rows=4;row=0;frame=(int)(game.elapsed*2)%4;
            if((jump>0||waving)&&PetView.plumpActionBitmap()!=null){source=PetView.plumpActionBitmap();row=0;frame=jump>45?1:2;}
        }
        int cellW=source.getWidth()/columns,cellH=source.getHeight()/rows;
        bmpSrc.set(frame*cellW,row*cellH,(frame+1)*cellW,(row+1)*cellH);
        rect.set(x-width/2,floorY-jump-height,x+width/2,floorY-jump);
        solid(Color.WHITE);c.drawBitmap(source,bmpSrc,rect,p);
    }
    private boolean art(Canvas c,Bitmap b,float l,float t,float r,float bot){
        if(b==null||r<=l||bot<=t)return false;
        bmpSrc.set(0,0,b.getWidth(),b.getHeight());rect.set(l,t,r,bot);solid(Color.WHITE);c.drawBitmap(b,bmpSrc,rect,p);return true;
    }
    private boolean prop(Canvas c,int i,float l,float t,float r,float b){return art(c,sportsProps[i],l,t,r,b);}
    private void drawScoreFeedback(Canvas c,long now){
        if(burstAt==0||now-burstAt>=900||scoreBurst<=0)return;
        float u=(now-burstAt)/900f, y=110-18*u;
        // Celebrate alongside the score without obscuring the playing field.
        for(int i=0;i<4;i++){
            float angle=(float)(i*Math.PI/2+.6),cx=87+(float)Math.cos(angle)*(10+u*24),cy=y+(float)Math.sin(angle)*(8+u*18);
            float r=6*(1-u*.55f);prop(c,11,cx-r,cy-r,cx+r,cy+r);
        }
        number(c,"+"+scoreBurst,88,y,15,0xffbd7c22,true);
    }
    private void drawSportsCharacter(Canvas c,int frame,float l,float t,float r,float b){
        float pixels=(r-l)*sx;
        Bitmap source=sportsCharacterTiny!=null&&pixels<=64?sportsCharacterTiny:sportsCharacterSmall!=null&&pixels<=130?sportsCharacterSmall:sportsCharacter;
        int cols=4, rows=3;
        if(mode==ROPE&&ropeCharacter!=null&&frame<4){
            source=ropeCharacterSmall!=null&&pixels<=140?ropeCharacterSmall:ropeCharacter;
            cols=2;rows=2;
        }
        if(source==null)return;
        int cw=source.getWidth()/cols,ch=source.getHeight()/rows;
        bmpSrc.set(frame%cols*cw,frame/cols*ch,(frame%cols+1)*cw,(frame/cols+1)*ch);
        rect.set(l,t,r,b);solid(Color.WHITE);c.drawBitmap(source,bmpSrc,rect,p);
    }
    private void drawBasket(Canvas c){
        // Court boards and a soft dashed goal line.
        if(sportsBackground==null)for(int i=0;i<5;i++)line(c,20,205+i*67,341,205+i*67,.6f,0x30a580a8);
        line(c,22,GameEngine.FLOOR,338,GameEngine.FLOOR,3,0xffc99bbb);
        drawHoop(c,GameEngine.HOOP_X_LEFT,game.leftRimY,true);
        drawHoop(c,GameEngine.HOOP_X_RIGHT,game.rightRimY,false);
        drawPet(c,180,GameEngine.FLOOR,0,91,game.elapsed<game.petHitEnd);
        for(GameEngine.Ball b:game.balls){
            solid(0x38e49b64);c.drawCircle(b.x,b.y,16,p);
            if(prop(c,0,b.x-11,b.y-11,b.x+11,b.y+11))continue;
            gradient(c,b.x-11,b.y-11,b.x+11,b.y+11,11,0xffffc08b,0xffdf8157);
            solid(0xff985955);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);c.drawCircle(b.x,b.y,11,p);
            c.drawArc(b.x-5,b.y-11,b.x+5,b.y+11,90,180,false,p);
            c.drawArc(b.x-10,b.y-5,b.x+10,b.y+5,10,180,false,p);p.setStyle(Paint.Style.FILL);
        }
        label(c," TAP ",180,166,12,0xff9f7caa,true);
    }
    private void drawHoop(Canvas c,float x,float y,boolean left){
        float a=x-GameEngine.HOOP_HALF,b=x+GameEngine.HOOP_HALF;
        // Art extends downwards around the rim; the bright line remains the exact scoring plane.
        if(prop(c,1,a,y-38,b,y+28)){
            line(c,a,y,b,y,2.4f,0xffd780a8);
            return;
        }
        float board=left?a-7:b+7;
        line(c,board,y-45,board,y+2,5,0xffa37cb9);
        round(c,board-5,y-48,board+5,y-10,4,0xfffff6ff);
        solid(0x50ffffff);path.reset();path.moveTo(a,y);path.lineTo(b,y);path.lineTo(x+15,y+28);path.lineTo(x-15,y+28);path.close();c.drawPath(path,p);
        for(int i=0;i<5;i++){float f=i/4f;line(c,a+54*f,y+1,x-15+30*f,y+28,.9f,0xffdcbbe5);}
        line(c,x-15,y+28,x+15,y+28,1.1f,0xffcfa2d6);
        line(c,a,y,b,y,4,0xffd780a8);
        circle(c,a,y,3,0xff93567e);circle(c,b,y,3,0xff93567e);
    }
    private void drawRope(Canvas c){
        float floor=GameEngine.FLOOR;line(c,25,floor,335,floor,3,0xffba9bcf);
        float cos=(float)Math.cos(game.ropePhase*2*Math.PI);
        float midY=423+126*cos;
        boolean inFront=cos>.05f;
        if(!inFront)ropeCurve(c,midY);
        drawPet(c,180,floor,game.jumpHeight,133,game.jumpHeight>0);
        if(inFront)ropeCurve(c,midY);
        if(!prop(c,2,19,405,37,434)){circle(c,28,423,8,0xff7653af);circle(c,28,422,3,WHITE);}
        if(!prop(c,2,323,405,341,434)){circle(c,332,423,8,0xff7653af);circle(c,332,422,3,WHITE);}
        float danger=Math.min(game.ropePhase,1-game.ropePhase);
        // A visible timing rail matches the physical rope phase.
        round(c,24,165,336,205,9,0xbffdf9ff);
        round(c,30,171,330,181,5,0x66ffffff);
        round(c,30,171,30+300*game.ropePhase,181,5,danger<.13f?PINK:PURPLE);
        label(c,"绳子到脚下时要在空中！",180,199,12,SOFT,true);
    }
    private void ropeCurve(Canvas c,float midpoint){
        path.reset();path.moveTo(28,423);path.quadTo(180,2*midpoint-423,332,423);
        solid(0xff9672ce);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(4f);c.drawPath(path,p);
        solid(0xffe4c5f1);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
    }
    private void drawMallet(Canvas c,float x,float y,boolean player){
        int edge=player?0xffa367c8:0xff4f83c1,mid=player?0xffdfb1ee:0xffb9dcff;
        circle(c,x,y+3,GameEngine.MALLET_R+2,0x28533282);
        if(prop(c,player?3:4,x-GameEngine.MALLET_R,y-GameEngine.MALLET_R,x+GameEngine.MALLET_R,y+GameEngine.MALLET_R))return;
        circle(c,x,y,GameEngine.MALLET_R+1,edge);
        gradient(c,x-20,y-20,x+20,y+20,20,WHITE,mid);
        circle(c,x,y,13,edge);circle(c,x,y-2,10,mid);circle(c,x-4,y-5,3,0x90ffffff);
    }
    private void drawPing(Canvas c){
        float t=GameEngine.HOCKEY_TOP,b=GameEngine.HOCKEY_BOTTOM,l=GameEngine.LEFT,r=GameEngine.RIGHT,m=GameEngine.HOCKEY_MID;
        if(!art(c,fieldBackground,l,t,r,b))gradient(c,l,t,r,b,13,0xffe9f8ff,0xffd6e8ff);
        round(c,l+2,m,r-2,b-2,6,0x40f2d8f7);
        // Two goal mouths, not a net across the middle.
        float ga=180-GameEngine.GOAL_HALF,gb=180+GameEngine.GOAL_HALF;
        round(c,ga,t-5,gb,t+9,5,0xffa4c7eb);round(c,ga,b-9,gb,b+5,5,0xffc9a1e6);
        for(int i=0;i<7;i++){float q=ga+i*(gb-ga)/6;line(c,q,t-3,q,t+7,.8f,0x90ffffff);line(c,q,b-7,q,b+3,.8f,0x90ffffff);}
        line(c,l,t,l,b,4,0xff8099ce);line(c,r,t,r,b,4,0xff8099ce);
        line(c,l,t,ga,t,4,0xff8099ce);line(c,gb,t,r,t,4,0xff8099ce);
        line(c,l,b,ga,b,4,0xffaa87cb);line(c,gb,b,r,b,4,0xffaa87cb);
        line(c,l+4,m,r-4,m,2,0xff9ca9d6);
        solid(0xffa8b7e0);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);c.drawCircle(180,m,42,p);p.setStyle(Paint.Style.FILL);
        circle(c,180,m,3,0xff8da9d2);
        label(c,"小龙 · AI",180,t+27,13,0xff5583bb,true);
        label(c,"你的半场",180,b-10,12,0xff945bbb,true);
        // The AI has the dragon artwork. The human controls only the lower mallet.
        c.save();c.rotate(180,game.aiX,game.aiY);drawPet(c,game.aiX,game.aiY+4,0,54,false);c.restore();
        drawMallet(c,game.aiX,game.aiY,false);drawMallet(c,game.playerX,game.playerY,true);
        for(int i=4;i>=1;i--){float q=i*.015f;circle(c,game.puckX-game.puckVX*q,game.puckY-game.puckVY*q,GameEngine.PUCK_R-i,((80-i*15)<<24)|0x009175c4);}
        circle(c,game.puckX,game.puckY+2,GameEngine.PUCK_R+1,0x60574b88);
        if(!prop(c,5,game.puckX-GameEngine.PUCK_R,game.puckY-GameEngine.PUCK_R,game.puckX+GameEngine.PUCK_R,game.puckY+GameEngine.PUCK_R)){
            gradient(c,game.puckX-GameEngine.PUCK_R,game.puckY-GameEngine.PUCK_R,game.puckX+GameEngine.PUCK_R,game.puckY+GameEngine.PUCK_R,GameEngine.PUCK_R,0xff746eab,0xff34325f);circle(c,game.puckX-2,game.puckY-3,2.5f,0xffd5cff5);
        }
        if(game.elapsed<game.serveUntil)label(c,"发球准备…",180,m+62,15,PURPLE,true);
    }

    private void drawCloud(Canvas c,float x,float y,float scale,int color){
        circle(c,x,y,17*scale,color);circle(c,x+18*scale,y-7*scale,21*scale,color);
        circle(c,x+36*scale,y,17*scale,color);round(c,x-4*scale,y,x+42*scale,y+11*scale,5*scale,color);
    }
    private void drawPipe(Canvas c,float x,float top,float bottom,boolean upper){
        if(bottom<=top)return;
        float w=GameEngine.PIPE_W;
        if(prop(c,6,x,top,x+w,bottom)){
            float cap=Math.min(12,bottom-top);
            if(upper)prop(c,7,x,bottom-cap,x+w,bottom);else prop(c,7,x,top,x+w,top+cap);
            return;
        }
        // Tall soft-gradient cloud column and a distinct rim; visual edges equal
        // the collision rectangle (no surprise decorative hit boxes).
        gradient(c,x,top,x+w,bottom,2,0xffaeb4e7,0xff786abf);
        round(c,x+5,top+3,x+10,bottom-3,2,0x60ffffff);
        if(upper){
            gradient(c,x,bottom-12,x+w,bottom,2,0xffb8c9ed,0xff8d7ccc);
            line(c,x+1,bottom-1,x+w-1,bottom-1,1,0xff6e62ae);
        }else{
            gradient(c,x,top,x+w,top+12,2,0xffb8c9ed,0xff8d7ccc);
            line(c,x+1,top+1,x+w-1,top+1,1,0xff6e62ae);
        }
    }
    private void drawFlyingPet(Canvas c){
        float x=GameEngine.FLAP_X,y=game.flapY;
        float pitch=Math.max(-20,Math.min(24,game.flapVY*.06f));
        // Small, fading wingbeat puffs behind the actual collision position.
        if(game.elapsed<game.flapPoseEnd){
            float u=1-(game.flapPoseEnd-game.elapsed)/.22f;
            int alpha=(int)(145*(1-u));
            circle(c,x-24-u*17,y+3+u*7,3.4f-u*.9f,(alpha<<24)|0x00ffffff);
            circle(c,x-18-u*11,y-8-u*7,2.6f,(alpha<<24)|0x00ffffff);
        }
        c.save();c.rotate(pitch,x,y);
        Bitmap sports=listener.plumpAppearance()?PetView.plumpSportsBitmap():null;
        if(sports!=null){
            int cw=sports.getWidth()/4,ch=sports.getHeight()/2,phase=(int)(game.elapsed*10f)%6,fr=phase<=3?phase:6-phase;
            bmpSrc.set(fr*cw,0,(fr+1)*cw,ch);
            float width=50,height=width*ch/cw;rect.set(x-width/2,y-height/2,x+width/2,y+height/2);
            solid(Color.WHITE);c.drawBitmap(sports,bmpSrc,rect,p);
        }else if(!listener.plumpAppearance()&&sportsCharacter!=null){
            int frame=4+(int)(game.elapsed*12f)%8;
            drawSportsCharacter(c,frame,x-25,y-25,x+25,y+25);
        }else if(flightAtlas!=null){
            int cw=flightAtlas.getWidth()/4,ch=flightAtlas.getHeight()/2;
            // Full 8-frame wing cycle, including visible up- and downstrokes.
            int fr=(int)(game.elapsed*12f)%8;
            bmpSrc.set(fr%4*cw,fr/4*ch,(fr%4+1)*cw,(fr/4+1)*ch);
            float width=50,height=width*ch/cw;rect.set(x-width/2,y-height/2,x+width/2,y+height/2);
            solid(Color.WHITE);c.drawBitmap(flightAtlas,bmpSrc,rect,p);
        }else if(dragon==null&&jumpAtlas==null){
            circle(c,x,y,18,0xffb8a2e4);label(c,"龙",x,y+5,14,INK,true);
        }else{
            // The jump atlas's two airborne frames show spread wings and tucked
            // feet, rather than cycling a running gait in the sky.
            Bitmap source=jumpAtlas!=null?jumpAtlas:dragon;
            int cols=jumpAtlas!=null?4:8,row=2;
            int cw=source.getWidth()/cols,ch=source.getHeight()/3;
            int fr=jumpAtlas!=null?(game.elapsed<game.flapPoseEnd?0:1):(int)(game.elapsed*10)%8;
            bmpSrc.set(fr*cw,row*ch,(fr+1)*cw,(row+1)*ch);
            float width=46,height=width*ch/cw;rect.set(x-width/2,y-height/2,x+width/2,y+height/2);
            solid(Color.WHITE);c.drawBitmap(source,bmpSrc,rect,p);
        }
        c.restore();
    }
    private void drawPickup(Canvas c,float x,float y,int kind,float r){
        if(prop(c,kind==GameEngine.SHIELD?8:kind==GameEngine.SLOW?9:10,x-r,y-r,x+r,y+r))return;
        int color=kind==GameEngine.SHIELD?0xff50b1da:kind==GameEngine.SLOW?0xffa47ad4:0xffffc556;
        circle(c,x,y,r+1.3f,0xbaffffff);circle(c,x,y,r,color);
        path.reset();solid(WHITE);
        if(kind==GameEngine.SHIELD){
            path.moveTo(x,y-r*.62f);path.lineTo(x+r*.55f,y-r*.35f);
            path.lineTo(x+r*.43f,y+r*.26f);path.lineTo(x,y+r*.68f);path.lineTo(x-r*.43f,y+r*.26f);
            path.lineTo(x-r*.55f,y-r*.35f);path.close();c.drawPath(path,p);
        }else if(kind==GameEngine.SLOW){
            path.moveTo(x-r*.49f,y-r*.58f);path.lineTo(x+r*.49f,y-r*.58f);path.lineTo(x-r*.49f,y+r*.58f);path.lineTo(x+r*.49f,y+r*.58f);path.close();c.drawPath(path,p);
        }else{
            for(int j=0;j<10;j++){double a=j*Math.PI/5-Math.PI/2;float q=r*(j%2==0?.72f:.32f);
                float px=x+(float)Math.cos(a)*q,py=y+(float)Math.sin(a)*q;
                if(j==0)path.moveTo(px,py);else path.lineTo(px,py);
            }path.close();c.drawPath(path,p);
        }
    }
    private void drawFlappy(Canvas c){
        // Parallax clouds behind the collision/play plane.
        if(sportsBackground==null)for(int i=0;i<4;i++){float x=((i*115+390-game.elapsed*12)%460+460)%460-65;drawCloud(c,x,202+i%2*74,.72f+i%2*.23f,0x8affffff);}
        if(sportsBackground==null)for(int i=0;i<4;i++){float x=((i*110+300-game.elapsed*23)%440+440)%440-50;drawCloud(c,x,463+i%2*26,.50f,0x55ffffff);}
        for(GameEngine.Pipe pipe:game.pipes){
            if(pipe.shieldBypassed)c.saveLayerAlpha(pipe.x,GameEngine.FLAP_TOP,pipe.x+GameEngine.PIPE_W,GameEngine.FLAP_BOTTOM,100);
            drawPipe(c,pipe.x,GameEngine.FLAP_TOP,pipe.gapTop(),true);
            drawPipe(c,pipe.x,pipe.gapBottom(),GameEngine.FLAP_BOTTOM,false);
            if(pipe.shieldBypassed)c.restore();
            if(pipe.pickupKind!=0&&!pipe.pickupTaken){
                float px=pipe.x+GameEngine.PIPE_W/2;
                circle(c,px,pipe.pickupY,13+(float)Math.sin(game.elapsed*6)*1.6f,0x88ffffff);
                drawPickup(c,px,pipe.pickupY,pipe.pickupKind,GameEngine.PICKUP_R);
            }else if(!pipe.passed)circle(c,pipe.x+GameEngine.PIPE_W/2,pipe.gapCenter,2.8f,0x82ffffff);
        }
        // Boundary is an actual obstacle, so it is drawn conspicuously.
        round(c,15,139,345,GameEngine.FLAP_TOP,0,0xffb3a4d9);
        round(c,15,GameEngine.FLAP_BOTTOM,345,559,0,0xffb3a4d9);
        for(int i=-1;i<18;i++){float x=i*22-(game.elapsed*game.flapScrollSpeed()*.4f)%22;line(c,x,GameEngine.FLAP_BOTTOM+10,x+8,GameEngine.FLAP_BOTTOM+3,2,0xffd4caed);}
        if(game.slowUntil>game.elapsed)round(c,15,GameEngine.FLAP_TOP,345,GameEngine.FLAP_BOTTOM,0,0x157868d7);
        if(game.shield||game.flapShieldFlashUntil>game.elapsed){
            float r=game.shield?24:24+18*(1-(game.flapShieldFlashUntil-game.elapsed)/.65f);
            solid(game.shield?0xbb55c5ef:0x8055c5ef);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.3f);c.drawCircle(GameEngine.FLAP_X,game.flapY,r,p);p.setStyle(Paint.Style.FILL);
        }
        drawFlyingPet(c);
        if(game.elapsed<.7f&&!game.finished)label(c,"轻点振翅",180,175,13,INK,true);
    }

    private void drawModal(Canvas c){
        round(c,0,0,360,640,0,0x775b4676);
        panel(c,27,210,333,427,23);
        if(game.finished){
            label(c,"本轮结束",180,252,25,INK,true);
            number(c,mode==PINGPONG?game.score+" : "+game.aiScore:""+game.score+" 分",180,300,36,PURPLE,true);
            label(c,"有效动作 "+game.actions+"  ·  "+game.activeMs()/1000+" 秒",180,330,14,SOFT,true);
            String result=listener.resultSummary();
            if(result==null||result.isEmpty())result=game.actions>0&&game.activeMs()>=1500?"呼，今天运动得好开心！":"休息一下，再挑战更远的距离吧。";
            label(c,result,180,352,result.length()>25?9:11,SOFT,true);
            if(mode==FLAPPY){
                gradient(c,55,370,174,408,13,0xff9472cd,0xff7551b0);label(c,"再飞一次",114,394,15,WHITE,true);
                round(c,186,370,305,408,13,0xffece0f6);label(c,"返回列表",245,394,15,PURPLE,true);
            }else button(c,"返回列表");
        }else if(paused||suspended){
            label(c,"暂停一下～",180,258,27,INK,true);
            label(c,mode==FLAPPY?"云朵也停下来等你。":"球和绳子都等着你。",180,302,15,SOFT,true);
            button(c,suspended?"等待恢复":"继续挑战");
        }else{
            label(c,names[mode],180,254,26,INK,true);
            if(mode==BASKETBALL){label(c,"点击球，轻轻托高并改变方向",180,288,16,INK,true);label(c,"从上往下穿过任一球筐：+2 分",180,311,14,SOFT,true);label(c,"三次落地或 45 秒结束",180,334,13,SOFT,true);}
            else if(mode==ROPE){label(c,"点击小龙起跳，绳子要从脚下过去",180,288,15,INK,true);label(c,"每次过绳 +1，每5连跳有额外分",180,311,14,SOFT,true);label(c,"连续跳得越多，速度越快！",180,334,13,SOFT,true);}
            else if(mode==FLAPPY){label(c,"轻点屏幕，小龙就会振翅向上",180,288,15,INK,true);label(c,"越飞越快 · 云柱间隙越来越窄",180,311,14,SOFT,true);
                drawPickup(c,82,329,GameEngine.SHIELD,8);label(c,"护盾",100,334,12,SOFT,false);
                drawPickup(c,158,329,GameEngine.SLOW,8);label(c,"慢速",176,334,12,SOFT,false);
                drawPickup(c,234,329,GameEngine.STAR,8);label(c,"+3分",251,334,12,SOFT,false);}
            else{
                label(c,"\u79fb\u52a8\u9f20\u6807\u63a7\u5236\u7403\u62cd \u00b7 \u65e0\u9700\u6309\u952e \u00b7 \u5148\u5f975\u5206",180,281,13,INK,true);
                label(c,new String[]{"简单 · 慢反应，90 秒练习","普通 · 预测拦截，90 秒对战","困难 · 快速预判，90 秒挑战"}[hockeyDifficulty],180,304,12,SOFT,true);
                for(int i=0;i<3;i++){
                    float l=55+i*84;
                    if(i==hockeyDifficulty)gradient(c,l,319,l+82,354,10,0xffac8bdd,0xff825bbd);
                    else round(c,l,319,l+82,354,10,0xffeee5f6);
                    label(c,difficultyNames[i],l+41,341,14,i==hockeyDifficulty?WHITE:PURPLE,true);
                }
            }
            button(c,"开始挑战");
        }
        control(c,294,13,345,45,"退出");
    }
    private void button(Canvas c,String s){
        gradient(c,66,370,294,408,14,0xff9472cd,0xff7551b0);label(c,s,180,394,16,WHITE,true);
    }
    @Override protected void onMouseMove(MotionEvent e){
        if(mode==PINGPONG&&!closed&&started&&!paused&&!suspended&&!game.finished){
            float x=(e.getX()-ox)/sx,y=(e.getY()-oy)/sx;if(y>=GameEngine.HOCKEY_MID){game.drag(x,y);invalidate();}
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(closed)return false;
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){
            int index=e.getActionIndex();
            float x=(e.getX(index)-ox)/sx,y=(e.getY(index)-oy)/sx;
            if(x>=294&&x<=350&&y>=9&&y<=48){close();return true;}
            if(suspended)return true;
            if(game.finished&&mode==FLAPPY&&y>=365&&y<=414){
                if(x>=55&&x<=174){restartFlappy();return true;}
                if(x>=186&&x<=305){close();return true;}
            }
            if(!started&&mode==PINGPONG&&x>=55&&x<=305&&y>=319&&y<=354){
                int chosen=Math.min(2,(int)((x-55)/84));
                if(chosen!=hockeyDifficulty){hockeyDifficulty=chosen;game=new GameEngine(mode,System.nanoTime(),hockeyDifficulty);}
                invalidate();return true;
            }
            if((!started||paused||game.finished)&&x>=66&&x<=294&&y>=365&&y<=414){
                if(game.finished){if(mode!=FLAPPY)close();return true;}
                boolean first=!started;started=true;paused=false;lastFrame=0;
                if(first&&mode==FLAPPY)game.tap(GameEngine.FLAP_X,game.flapY);
                invalidate();return true;
            }
            if(started&&!game.finished&&x>=242&&x<=287&&y>=9&&y<=48){paused=!paused;lastFrame=0;invalidate();return true;}
            if(started&&!paused&&!game.finished&&x>=15&&x<=345&&y>=139&&y<=559){
                if(mode!=PINGPONG||y>=GameEngine.HOCKEY_MID){tapGood=game.tap(x,y);tapAt=SystemClock.uptimeMillis();tapX=x;tapY=y;invalidate();}
            }
            return true;
        }
        if(a==MotionEvent.ACTION_MOVE&&mode==PINGPONG&&started&&!paused&&!suspended&&!game.finished){
            float x=(e.getX()-ox)/sx,y=(e.getY()-oy)/sx;game.drag(x,y);invalidate();
        }
        return true;
    }
}
