package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.io.InputStream;

/** Native, explicitly entered 15x15 offline board; the host owns overlay life cycle. */
final class GomokuView extends View {
    private static final float W=360,H=640,BX=22,BY=166,CELL=316f/14f;
    private static final int INK=0xff49375d,PURPLE=0xff7652b3,SOFT=0xff9480ad;
    private static final String[] DIFFICULTY_NAMES={"轻松","普通","困难"};
    private final int mode;
    private final GameView.Listener listener;
    private final GomokuEngine game=new GomokuEngine(System.nanoTime());
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Rect src=new Rect();
    private final RectF dest=new RectF();
    private final Typeface font;
    private final Bitmap dragon,boardArt,blackArt,whiteArt,roomArt,headArt,headMip46,headMip56;
    private int previousMove=-1;
    private long stoneAt;
    private float scale=1,ox,oy;
    private boolean paused,suspended,closed,reported;
    private long lastFrame,activeMs,thinkMs;
    private int preview=-1;
    private String notice="";
    private long noticeEnd;
    GomokuView(Context context,int mode,GameView.Listener listener){
        super(context);this.mode=mode;this.listener=listener;font=PetFonts.cute(context);
        Bitmap found=PetView.coreBitmap();
        if(found==null)try(InputStream in=context.getAssets().open("core_dense.webp")){found=BitmapFactory.decodeStream(in);}catch(Exception ignored){}
        dragon=found;boardArt=GameArt.get(context,"gomoku_board_art.png");
        blackArt=GameArt.get(context,"gomoku_black_art.png");whiteArt=GameArt.get(context,"gomoku_white_art.png");roomArt=GameArt.get(context,"gomoku_room_art.png");Bitmap h=GameArt.get(context,"gomoku_head_art.png");headArt=h!=null?h:GameArt.get(context,"town_head.webp");
        headMip46=GameArt.get(context,"gomoku_head_mip46.png");headMip56=GameArt.get(context,"gomoku_head_mip56.png");
        setClickable(true);setFocusable(true);
        setContentDescription("五子棋。默认轻松。落子前可选轻松、普通或困难。你执黑先行，小龙执白。点按交叉点落子。右上角退出。");
    }
    void suspend(boolean value){suspended=value;lastFrame=0;preview=-1;invalidate();}
    void close(){if(closed)return;closed=true;report(game.finished());listener.onClose();}
    private void report(boolean finished){
        if(reported)return;reported=true;listener.onResult(mode,game.result==GomokuEngine.BLACK?1:0,game.humanMoves,activeMs,finished);
    }
    private void restart(){
        if(!listener.canRestart()){show("小龙有点累啦，先回窝歇会儿吧。");return;}
        game.reset();previousMove=-1;stoneAt=0;paused=false;reported=false;activeMs=thinkMs=lastFrame=0;preview=-1;notice="";invalidate();
    }
    @Override protected void onDetachedFromWindow(){closed=true;report(game.finished());super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        scale=Math.min(w/W,h/H);if(scale<=0)scale=1;ox=(w-scale*W)/2;oy=(h-scale*H)/2;
        super.onSizeChanged(w,h,oldw,oldh);
    }
    private void solid(int color){paint.setShader(null);paint.setColor(color);paint.setAlpha(Color.alpha(color));paint.setStyle(Paint.Style.FILL);paint.setStrokeWidth(1);}
    private void rect(Canvas c,float l,float t,float r,float b,float radius,int color){solid(color);c.drawRoundRect(l,t,r,b,radius,radius,paint);}
    private void gradient(Canvas c,float l,float t,float r,float b,float radius,int a,int z){
        solid(a);paint.setShader(new LinearGradient(l,t,r,b,a,z,Shader.TileMode.CLAMP));c.drawRoundRect(l,t,r,b,radius,radius,paint);paint.setShader(null);
    }
    private void text(Canvas c,String value,float x,float y,float size,int color,boolean center){
        solid(color);paint.setTypeface(font);paint.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);paint.setTextSize(size);c.drawText(value,x,y,paint);
    }
    private void line(Canvas c,float x,float y,float x2,float y2,float width,int color){
        solid(color);paint.setStrokeWidth(width);paint.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,paint);
    }
    private void circle(Canvas c,float x,float y,float r,int color){solid(color);c.drawCircle(x,y,r,paint);}
    private void ring(Canvas c,float x,float y,float r,float width,int color){solid(color);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);c.drawCircle(x,y,r,paint);paint.setStyle(Paint.Style.FILL);}
    private void panel(Canvas c,float l,float t,float r,float b,float radius){
        rect(c,l,t+3,r,b+3,radius,0x25564876);rect(c,l,t,r,b,radius,0xfffffbff);
    }
    private void button(Canvas c,float l,float t,float r,float b,String title,boolean strong){
        if(strong)gradient(c,l,t,r,b,12,0xff9a7ad4,PURPLE);
        else rect(c,l,t,r,b,12,0xfff8f2ff);
        text(c,title,(l+r)/2,(t+b)/2+5,14,strong?Color.WHITE:PURPLE,true);
    }
    private void show(String s){notice=s;noticeEnd=SystemClock.uptimeMillis()+1800;invalidate();}
    private void drawDragon(Canvas c,float x,float floor,float width){
        if(headArt!=null){
            int frame=game.result==GomokuEngine.BLACK?6:game.result==GomokuEngine.WHITE?2:game.result==GomokuEngine.DRAW?1:game.turn==GomokuEngine.WHITE?3:game.humanMoves==0?0:game.humanMoves%3==0?6:2;
            Bitmap renderHead=headArt;
            // Only the small HUD portrait uses mipmaps: choose closest native pixel size.
            if(width<70){float px=width*scale;if(px<=51&&headMip46!=null)renderHead=headMip46;else if(px<=72&&headMip56!=null)renderHead=headMip56;}
            int cw=renderHead.getWidth()/4,ch=renderHead.getHeight()/2;src.set(frame%4*cw,frame/4*ch,(frame%4+1)*cw,(frame/4+1)*ch);
            dest.set(x-width/2,floor-width,x+width/2,floor);solid(Color.WHITE);c.drawBitmap(renderHead,src,dest,paint);return;
        }
        if(dragon==null){circle(c,x,floor-24,18,0xffd7bcf0);text(c,"龙",x,floor-18,17,INK,true);return;}
        Bitmap source=listener.plumpAppearance()&&PetView.plumpCoreBitmap()!=null?PetView.plumpCoreBitmap():dragon;
        int cols=source.getWidth()/Math.max(1,source.getHeight()/3)>=7?8:4;
        int rows=cols==8?3:4,cellW=source.getWidth()/cols,cellH=source.getHeight()/rows;
        int frame=cols==8?(int)(activeMs/1300)%8:(int)(activeMs/1300)%4;
        src.set(frame*cellW,0,(frame+1)*cellW,cellH);
        float height=width*cellH/cellW;dest.set(x-width/2,floor-height,x+width/2,floor);
        solid(Color.WHITE);c.drawBitmap(source,src,dest,paint);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(closed)return;
        long now=SystemClock.uptimeMillis();
        if(!paused&&!suspended&&!game.finished()){
            if(lastFrame!=0){long d=Math.min(500,Math.max(0,now-lastFrame));activeMs+=d;
                if(game.turn==GomokuEngine.WHITE){thinkMs+=d;if(thinkMs>=430){thinkMs=0;game.aiMove();if(!game.finished())show(game.humanMoves%3==0?"嘿嘿，这一步怎么样？":game.humanMoves%3==1?"好啦，轮到爸爸了！":"唔，这盘可得认真一点。");}}
            }
            lastFrame=now;
        }else lastFrame=0;
        if(game.finished())report(true);
        if(game.last!=previousMove){previousMove=game.last;stoneAt=now;}
        c.drawColor(0xffece1f6);
        if(roomArt!=null&&ox>1){src.set(0,0,roomArt.getWidth(),roomArt.getHeight());dest.set(0,0,getWidth(),getHeight());solid(Color.WHITE);c.drawBitmap(roomArt,src,dest,paint);solid(0x70ece1f6);c.drawRect(0,0,getWidth(),getHeight(),paint);}
        if(ox>85){float w=Math.min(130,ox-20);drawDragon(c,ox*.52f,getHeight()*.48f,w);}
        c.save();c.translate(ox,oy);c.scale(scale,scale);
        gradient(c,0,0,W,H,0,0xfffbf3ff,0xffe5d7f8);
        text(c,"五子棋 · 小龙对弈",19,36,22,INK,false);
        text(c,"15 × 15  ·  "+DIFFICULTY_NAMES[game.difficulty]+"模式",20,58,12,SOFT,false);
        button(c,242,13,281,48,paused?"▶":"Ⅱ",false);button(c,290,13,345,48,"退出",false);

        panel(c,15,76,345,137,16);
        stone(c,35,107,10,GomokuEngine.BLACK,false);
        text(c,"你 · 黑棋",52,102,14,INK,false);text(c,game.turn==GomokuEngine.BLACK&&!game.finished()?"轮到你":"已落子",52,120,11,SOFT,false);
        line(c,170,86,170,126,1,0xffe0d4ef);
        drawDragon(c,203,134,53);
        stone(c,243,107,9,GomokuEngine.WHITE,false);
        text(c,"小龙 · 白棋",257,102,13,INK,false);text(c,game.turn==GomokuEngine.WHITE&&!game.finished()?"思考中…":"在等你",257,120,11,SOFT,false);

        panel(c,9,151,351,498,17);
        if(boardArt!=null){src.set(0,0,boardArt.getWidth(),boardArt.getHeight());dest.set(9,151,351,498);solid(Color.WHITE);c.drawBitmap(boardArt,src,dest,paint);}
        else gradient(c,12,154,348,495,14,0xfff9ebd1,0xffead9e7);
        for(int i=0;i<15;i++){float x=BX+i*CELL,y=BY+i*CELL;line(c,x,BY,x,BY+14*CELL,.65f,0xff9d8c9c);line(c,BX,y,BX+14*CELL,y,.65f,0xff9d8c9c);}
        for(int r:new int[]{3,7,11})for(int col:new int[]{3,7,11})circle(c,BX+col*CELL,BY+r*CELL,2.1f,0xff9c84a8);
        if(game.winStart>=0)line(c,BX+(game.winStart%15)*CELL,BY+(game.winStart/15)*CELL,BX+(game.winEnd%15)*CELL,BY+(game.winEnd/15)*CELL,8,0x88d29ce0);
        for(int r=0;r<15;r++)for(int col=0;col<15;col++){
            int v=game.at(r,col);if(v>0)stone(c,BX+col*CELL,BY+r*CELL,CELL*.411f,v,!game.finished()&&game.last==r*15+col);
        }
        if(preview>=0&&game.turn==GomokuEngine.BLACK&&!game.finished()&&game.at(preview/15,preview%15)==0){
            float x=BX+(preview%15)*CELL,y=BY+(preview/15)*CELL;circle(c,x,y,CELL*.39f,0x66503f62);
            ring(c,x,y,CELL*.48f,1.8f,0xff9b63d6);
        }
        if(game.last>=0&&now-stoneAt<430){
            float u=(now-stoneAt)/430f;
            ring(c,BX+(game.last%15)*CELL,BY+(game.last/15)*CELL,CELL*(.46f+.45f*u),1.5f,((int)(130*(1-u))<<24)|0x00a96ad1);
        }
        if(game.winStart>=0)for(int i=game.winStart;;){
            ring(c,BX+(i%15)*CELL,BY+(i/15)*CELL,CELL*.46f,2,0xffcf80d7);
            if(i==game.winEnd)break;
            int dr=Integer.signum(game.winEnd/15-game.winStart/15),dc=Integer.signum(game.winEnd%15-game.winStart%15);i+=dr*15+dc;
        }

        panel(c,15,514,345,625,17);
        String status=game.result==GomokuEngine.BLACK?"恭喜！你连成五子":game.result==GomokuEngine.WHITE?"小龙连成五子啦！":game.result==GomokuEngine.DRAW?"棋逢对手，平局！":
            game.turn==GomokuEngine.BLACK?"黑棋 · 请点击交叉点落子":"白棋 · 小龙正在思考…";
        text(c,status,180,540,17,INK,true);
        String resultSummary=listener.resultSummary();
        text(c,game.finished()&&!resultSummary.isEmpty()?resultSummary:"你的落子 "+game.humanMoves+"  ·  "+(activeMs/1000)+" 秒",180,561,game.finished()?10:12,SOFT,true);
        if(game.finished()){
            difficultySelector(c,566,590);
            button(c,63,596,297,621,"再来一局",true);
        }else if(game.moves==0){
            difficultySelector(c,569,599);
            if(now<noticeEnd)CasinoSpeechBubble.compact(getContext(),c,paint,font,notice,180,600,300,34,13,203,110);
            else text(c,"选好难度后直接点棋盘落子",180,616,11,SOFT,true);
        }else{
            if(now<noticeEnd)CasinoSpeechBubble.compact(getContext(),c,paint,font,notice,180,569,300,34,13,203,110);
            else text(c,"轻按预览，松手落子；横竖斜连满五子",180,590,12,PURPLE,true);
            text(c,"先手黑棋  ·  "+DIFFICULTY_NAMES[game.difficulty]+"模式",180,608,11,SOFT,true);
        }
        if(game.finished()&&now<noticeEnd)CasinoSpeechBubble.compact(getContext(),c,paint,font,notice,180,480,300,32,13,203,110);
        if(paused||suspended)drawPause(c);
        c.restore();
        if(!paused&&!suspended&&!game.finished())postInvalidateDelayed(game.turn==GomokuEngine.WHITE?33:150);
    }
    private void difficultySelector(Canvas c,float top,float bottom){
        for(int i=0;i<3;i++){
            float l=31+i*101,r=l+96;
            button(c,l,top,r,bottom,(i==game.difficulty?"✓ ":"")+DIFFICULTY_NAMES[i],i==game.difficulty);
        }
    }
    private int difficultyHit(float x,float y){
        float top=game.finished()?566:569,bottom=game.finished()?590:599;
        if(y<top||y>bottom)return -1;
        for(int i=0;i<3;i++){float l=31+i*101;if(x>=l&&x<=l+96)return i;}
        return -1;
    }
    private void stone(Canvas c,float x,float y,float radius,int color,boolean last){
        Bitmap art=color==GomokuEngine.BLACK?blackArt:whiteArt;
        if(art!=null){
            src.set(0,0,art.getWidth(),art.getHeight());dest.set(x-radius,y-radius,x+radius,y+radius);
            solid(Color.WHITE);c.drawBitmap(art,src,dest,paint);
            if(last)ring(c,x,y,radius*.54f,1.65f,color==GomokuEngine.BLACK?0xfff6d6ff:0xffa765c7);
            return;
        }
        circle(c,x,y+1.4f,radius,0x4d5c466f);
        solid(WHITE(color));paint.setShader(new RadialGradient(x-radius*.27f,y-radius*.34f,radius*1.5f,
            color==GomokuEngine.BLACK?0xff83768c:Color.WHITE,color==GomokuEngine.BLACK?0xff28212f:0xffd6cbdf,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,radius,paint);paint.setShader(null);
        if(color==GomokuEngine.WHITE)ring(c,x,y,radius-.3f,.7f,0xffc7b9d2);
        if(last)ring(c,x,y,radius*.54f,1.65f,color==GomokuEngine.BLACK?0xfff6d6ff:0xffa765c7);
    }
    private int WHITE(int color){return color==GomokuEngine.BLACK?0xff29212f:0xfff8f2ff;}
    private void drawPause(Canvas c){
        rect(c,0,0,W,H,0,0x77544377);panel(c,45,245,315,395,22);
        text(c,"对弈暂停",180,285,25,INK,true);text(c,"棋子会等你回来。",180,316,15,SOFT,true);
        button(c,79,340,281,379,suspended?"等待恢复":"继续下棋",true);button(c,290,13,345,48,"退出",false);
    }
    /** Nearest grid crossing; touch area extends half a cell to help small phones. */
    private int intersection(float x,float y){
        int col=Math.round((x-BX)/CELL),row=Math.round((y-BY)/CELL);
        if(!GomokuEngine.valid(row,col)||Math.abs(x-(BX+col*CELL))>CELL*.53f||Math.abs(y-(BY+row*CELL))>CELL*.53f)return -1;
        return row*15+col;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(closed)return false;
        int a=e.getActionMasked();float x=(e.getX()-ox)/scale,y=(e.getY()-oy)/scale;
        if(a==MotionEvent.ACTION_DOWN){
            if(x>=290&&x<=350&&y>=8&&y<=50){close();return true;}
            if(suspended)return true;
            if((paused&&x>=79&&x<=281&&y>=340&&y<=379)||(!game.finished()&&x>=238&&x<=285&&y>=8&&y<=50)){paused=!paused;lastFrame=0;invalidate();return true;}
            if(!paused&&(game.moves==0||game.finished())){
                int level=difficultyHit(x,y);
                if(level>=0&&game.setDifficulty(level)){
                    if(!game.finished())show(level==GomokuEngine.EASY?"那我们轻轻松松地下一盘。":level==GomokuEngine.NORMAL?"好呀，这次我会认真防守。":"哼哼，那我可要认真想了！");
                    invalidate();return true;
                }
            }
            if(!paused&&game.finished()&&x>=63&&x<=297&&y>=596&&y<=621){restart();return true;}
            if(!paused&&!game.finished()&&game.turn==GomokuEngine.BLACK)preview=intersection(x,y);
            invalidate();return true;
        }
        if(a==MotionEvent.ACTION_MOVE&&preview>=0){preview=intersection(x,y);invalidate();return true;}
        if(a==MotionEvent.ACTION_UP){
            if(preview>=0&&!paused&&!suspended&&!game.finished()&&game.turn==GomokuEngine.BLACK){
                int idx=intersection(x,y);
                if(idx>=0&&idx==preview&&!game.human(idx/15,idx%15))show("这个位置已经有棋子啦");
                else {thinkMs=0;if(idx>=0&&idx==preview&&!game.finished())show(game.humanMoves%2==0?"唔……让我看看这边。":"落在这儿呀？该我想想啦。");}
            }
            preview=-1;invalidate();performClick();return true;
        }
        if(a==MotionEvent.ACTION_CANCEL){preview=-1;invalidate();}
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
