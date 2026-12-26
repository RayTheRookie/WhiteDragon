package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Pocket puzzle room: four hand-drawn AI mascots, two replayable puzzle modes. */
final class PuzzleArcadeView extends View {
    private static final int INK=0xff483858,PURPLE=0xff8965bd,SOFT=0xffa38eb5,PALE=0xfff2e9fa;
    private final int mode;
    private final GameView.Listener listener;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path path=new Path();
    private final Bitmap tileArt,tileSmall,tileTiny,roomArt,wideArt,peekArt,peekSmall;
    private final Rect source=new Rect();
    private final RectF target=new RectF();
    private long fxAt;
    private int ax,ay,bx,by,flyKind=-1;
    private float flyX,flyY;
    private boolean accepted;
    private static final String[] cheers={"空出一块地方啦。","这一手真漂亮！","噗啾，连起来啦！","嘿嘿，小龙来鼓掌！","感觉顺起来了！"};
    private static final int SWAP_MS=120,CLEAR_MS=200,FLY_MS=170;
    private final Typeface font;
    private PuzzleArcadeEngine engine;
    private float scale=1,ox,oy,downX,downY;
    private boolean started,paused,suspended,closed,reported;
    private long activeMs,lastFrame,noticeUntil;
    private int selX=-1,selY=-1;
    private String notice="";
    PuzzleArcadeView(Context ctx,int mode,GameView.Listener listener){
        super(ctx);this.mode=mode;this.listener=listener;font=PetFonts.cute(ctx);
        tileArt=GameArt.get(ctx,"puzzle_tiles.png");
        tileSmall=GameArt.get(ctx,"puzzle_tiles_small.png");
        tileTiny=GameArt.get(ctx,"puzzle_tiles_tiny.png");
        roomArt=GameArt.get(ctx,"puzzle_room.png");
        wideArt=GameArt.get(ctx,"puzzle_room_wide.png");
        peekArt=GameArt.get(ctx,"town_head.webp");
        peekSmall=GameArt.get(ctx,"puzzle_peek_small.png");
        engine=new PuzzleArcadeEngine(mode,System.nanoTime());
        setFocusable(true);setClickable(true);
        setContentDescription(mode==10?"消消龙：拖动或点击交换相邻棋子，凑齐三个":"龙了个龙：点击未被遮挡的棋子进入五格收集栏，相同三枚自动消除");
    }
    private String title(){return mode==10?"消消龙":"龙了个龙";}
    void suspend(boolean val){suspended=val;lastFrame=0;invalidate();}
    void close(){if(closed)return;closed=true;report();listener.onClose();}
    private void report(){if(reported)return;reported=true;if(started&&engine.actions>0)listener.onResult(mode,engine.score,engine.actions,activeMs,engine.finished);}
    private void restart(){if(!listener.canRestart())return;engine=new PuzzleArcadeEngine(mode,System.nanoTime());activeMs=0;lastFrame=0;selX=selY=-1;notice="";noticeUntil=fxAt=0;flyKind=-1;started=paused=reported=false;invalidate();}
    @Override protected void onDetachedFromWindow(){closed=true;report();super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){scale=Math.min(w/360f,h/640f);if(scale<.01f)scale=1;ox=(w-360*scale)/2;oy=(h-640*scale)/2;}
    private void color(int col){p.setColor(col);p.setStyle(Paint.Style.FILL);p.setShader(null);}
    private void rect(Canvas c,float l,float t,float r,float b,float rad,int col){color(col);c.drawRoundRect(l,t,r,b,rad,rad,p);}
    private void circle(Canvas c,float x,float y,float r,int col){color(col);c.drawCircle(x,y,r,p);}
    private void oval(Canvas c,float l,float t,float r,float b,int col){color(col);c.drawOval(l,t,r,b,p);}
    private void line(Canvas c,float x,float y,float u,float v,float sw,int col){color(col);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(sw);c.drawLine(x,y,u,v,p);}
    private void tri(Canvas c,float a,float b,float d,float e,float f,float g,int col){path.reset();path.moveTo(a,b);path.lineTo(d,e);path.lineTo(f,g);path.close();color(col);c.drawPath(path,p);}
    private void text(Canvas c,String s,float x,float y,float size,int col,boolean centered){color(col);p.setTypeface(font);p.setTextSize(size);p.setTextAlign(centered?Paint.Align.CENTER:Paint.Align.LEFT);c.drawText(s,x,y,p);}
    private void panel(Canvas c,float l,float t,float r,float b){rect(c,l,t+4,r,b+4,16,0x224c3766);rect(c,l,t,r,b,16,0xfffdfaff);}
    private void button(Canvas c,float l,float t,float r,float b,String s,boolean strong){rect(c,l,t,r,b,11,strong?PURPLE:PALE);text(c,s,(l+r)/2,(t+b)/2+5,14,strong?Color.WHITE:PURPLE,true);}
    private void bitmap(Canvas c,Bitmap bmp,int left,int top,int right,int bottom,float x,float y,float w,float h){
        if(bmp==null)return;
        color(Color.WHITE);source.set(left,top,right,bottom);target.set(x,y,x+w,y+h);c.drawBitmap(bmp,source,target,p);
    }
    private void mascot(Canvas c,int kind,float x,float y,float size){
        Bitmap art=tileTiny!=null&&size*scale<=43?tileTiny:tileSmall!=null&&size*scale<=84?tileSmall:tileArt;
        if(art!=null){int w=art.getWidth()/2,h=art.getHeight()/2;
            int a=(kind%2)*w,b=(kind/2)*h;bitmap(c,art,a,b,a+w,b+h,x,y,size,size);
        }else{rect(c,x+1,y+1,x+size-1,y+size-1,8,new int[]{0xffe4daf8,0xffe7c6f7,0xffffdedb,0xffd9f0ff}[kind]);text(c,new String[]{"龙","猫","星","鲸"}[kind],x+size/2,y+size*.68f,17,INK,true);}
    }
    private long fxLength(){
        if(fxAt==0)return 0;
        if(mode==10)return SWAP_MS+(accepted?engine.clearFrames.size()*CLEAR_MS+140:110);
        return FLY_MS+(engine.lastCount>0?240:0);
    }
    private boolean animating(long now){return fxAt!=0&&now-fxAt<fxLength();}
    private void burst(Canvas c,float x,float y,float u){
        u=Math.max(0,Math.min(1,u));int alpha=(int)(255*(1-u));
        for(int i=0;i<7;i++){double angle=(i*2*Math.PI/7)+.24;float dx=(float)Math.cos(angle),dy=(float)Math.sin(angle),radius=8+u*22;
            float q=x+dx*radius,r=y+dy*radius;int col=(alpha<<24)|(i%3==0?0xffc950:i%3==1?0xeaa1ef:0xffffff);
            line(c,q-3*dx,r-3*dy,q+3*dx,r+3*dy,2,col);}
        color((alpha<<24)|0xc891ee);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawCircle(x,y,5+u*22,p);p.setStyle(Paint.Style.FILL);
    }
    private void peek(Canvas c,long now){
        boolean excited=now<noticeUntil;
        float slide=excited?Math.min(1,Math.max(0,(now-fxAt)/120f)):0;
        int frame=excited?(accepted?2:4):0;
        Bitmap head=peekSmall!=null&&68*scale<=80?peekSmall:peekArt;
        if(head!=null){int w=head.getWidth()/4,h=head.getHeight()/2,a=(frame%4)*w,b=(frame/4)*h;
            bitmap(c,head,a,b,a+w,b+h,14,560+(1-Math.max(0,slide))*8,68,68);}
        String dialogue=excited?notice+"\n"+(accepted?(mode==11&&engine.lastCount==0?"看看还有没有它的伙伴。":cheers[Math.floorMod(engine.actions,cheers.length)]):"没关系，换一块看看。"):(mode==10?"把一样的小伙伴凑到一起呀。":"先挑露在外面的那块吧。")+"\n"+(mode==10?"我帮爸爸瞅着呢！":"下面可别塞得太满哦。");
        CasinoSpeechBubble.compact(getContext(),c,p,font,dialogue,217,558,259,63,13,62,589);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(closed)return;
        long now=SystemClock.uptimeMillis();
        if(started&&!paused&&!suspended&&!engine.finished){if(lastFrame>0)activeMs+=Math.min(250,Math.max(0,now-lastFrame));lastFrame=now;}else lastFrame=0;
        if(engine.finished)report();
        c.drawColor(0xffede4f8);
        boolean wide=wideArt!=null&&getWidth()>getHeight()*.82f;
        if(wide){float w=getWidth(),h=getHeight(),ratio=Math.max(w/wideArt.getWidth(),h/wideArt.getHeight());
            float bw=wideArt.getWidth()*ratio,bh=wideArt.getHeight()*ratio;
            bitmap(c,wideArt,0,0,wideArt.getWidth(),wideArt.getHeight(),(w-bw)/2,(h-bh)/2,bw,bh);}
        c.save();c.translate(ox,oy);c.scale(scale,scale);
        if(!wide){
            color(Color.WHITE);p.setShader(new LinearGradient(0,0,0,640,0xffe9ddf6,0xfffdf9ff,Shader.TileMode.CLAMP));c.drawRect(0,0,360,640,p);p.setShader(null);
            if(roomArt!=null)bitmap(c,roomArt,0,0,roomArt.getWidth(),roomArt.getHeight(),0,0,360,640);
        }
        panel(c,12,10,348,106);
        text(c,title(),24,37,23,INK,false);
        button(c,248,18,282,49,paused?"▶":"Ⅱ",false);button(c,286,18,337,49,"退出",false);
        text(c,"分数 "+engine.score+"   "+(mode==10?"剩余步数 "+engine.moves:"剩余 "+engine.remaining()+" 枚"),25,67,15,INK,false);
        text(c,"白龙 · 哈基米 · 克劳德 · 鲸鱼",25,89,12,SOFT,false);
        if(mode==10)drawMatch(c,now);else drawStack(c,now);
        peek(c,now);
        if(!started)modal(c,title(),mode==10?"交换相邻头像，横竖三个消除":"留心下方五格，不要让收集栏溢出","开始");
        else if(engine.finished&&!animating(now))modal(c,mode==10?"挑战结束！":engine.won?"全部消除！":"收集栏满啦", "分数 "+engine.score+" · "+listener.resultSummary(),"再玩一局");
        else if(paused||suspended)modal(c,"休息一下","进度已暂停",suspended?"等待恢复":"继续");
        c.restore();
        if(animating(now)||now<noticeUntil)postInvalidateOnAnimation();else if(started&&!paused&&!suspended&&!engine.finished)postInvalidateDelayed(120);
    }
    private void drawMatch(Canvas c,long now){
        panel(c,15,134,345,466);
        long age=now-fxAt;boolean isFx=animating(now);
        boolean swap=isFx&&age<SWAP_MS+(accepted?0:110);
        int frame=(int)((age-SWAP_MS)/CLEAR_MS);
        PuzzleArcadeEngine.ClearFrame clear=isFx&&accepted&&!swap&&frame>=0&&frame<engine.clearFrames.size()?engine.clearFrames.get(frame):null;
        float clearU=clear==null?0:(age-SWAP_MS-frame*CLEAR_MS)/(float)CLEAR_MS;
        int[][] board=swap?engine.beforeSwap:clear!=null?clear.tiles:engine.board;
        for(int y=0;y<7;y++)for(int x=0;x<7;x++){
            float l=22+x*45,t=141+y*45;
            rect(c,l,t,l+43,t+43,10,x==selX&&y==selY?0xffbb8fe8:0x11a38eb5);
            if(swap&&((x==ax&&y==ay)||(x==bx&&y==by)))continue;
            if(clear!=null&&clearU>=.56f)continue;
            if(clear!=null&&clear.marked[y][x]){
                float q=clearU/.56f;float k=1-q*.9f;mascot(c,board[y][x],l+21.5f-19.5f*k,t+21.5f-19.5f*k,39*k);burst(c,l+21.5f,t+21.5f,q);
            }else mascot(c,board[y][x],l+2,t+2,39);
            if(x==selX&&y==selY){color(PURPLE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.5f);c.drawRoundRect(l,t,l+43,t+43,10,10,p);p.setStyle(Paint.Style.FILL);}
        }
        if(clear!=null&&clearU>=.56f){
            int[][] next=frame+1<engine.clearFrames.size()?engine.clearFrames.get(frame+1).tiles:engine.board;
            float u=(clearU-.56f)/.44f;
            c.save();c.clipRect(22,141,337,456);
            for(int x=0;x<7;x++){
                int bottom=6;
                for(int y=6;y>=0;y--)if(!clear.marked[y][x]){
                    mascot(c,next[bottom][x],24+45*x,143+45*(y+(bottom-y)*u),39);bottom--;
                }
                int top=bottom;
                while(bottom>=0){mascot(c,next[bottom][x],24+45*x,143+45*(bottom-(top+1)*(1-u)),39);bottom--;}
            }
            c.restore();
        }
        if(swap&&bx>=0&&by>=0&&bx<7&&by<7){
            float u=age/(float)SWAP_MS;if(!accepted&&u>1)u=Math.max(0,1-(age-SWAP_MS)/110f);u=Math.max(0,Math.min(1,u));
            mascot(c,board[ay][ax],24+45*(ax+(bx-ax)*u),143+45*(ay+(by-ay)*u),39);
            mascot(c,board[by][bx],24+45*(bx+(ax-bx)*u),143+45*(by+(ay-by)*u),39);
        }
        text(c,"连消 × "+engine.combos+"   上次消除 "+engine.lastCount+" 枚",180,496,13,SOFT,true);
    }
    private void drawStack(Canvas c,long now){
        panel(c,19,132,341,444);
        for(PuzzleArcadeEngine.Tile t:engine.tiles)if(!t.removed){
            rect(c,t.x,t.y+4,t.x+42,t.y+46,8,0x44493760);
            mascot(c,t.kind,t.x,t.y,42);
            if(!engine.open(t))rect(c,t.x+1,t.y+1,t.x+41,t.y+41,9,0x88483c59);
        }
        panel(c,32,462,328,536);
        boolean fx=animating(now)&&flyKind>=0;long age=now-fxAt;
        for(int i=0;i<5;i++){
            float x=45+i*54;rect(c,x,476,x+47,523,10,0xffe9def4);
            if(fx&&age<FLY_MS){if(i<engine.trayBeforeClear.length-1)mascot(c,engine.trayBeforeClear[i],x+2,478,43);}
            else if(fx&&engine.lastCount>0){
                if(i<engine.trayBeforeClear.length){int k=engine.trayBeforeClear[i];float u=(age-FLY_MS)/240f;
                    if(k==flyKind){float m=1-u*.8f;mascot(c,k,x+23.5f-21.5f*m,499.5f-21.5f*m,43*m);burst(c,x+23.5f,500,u);}
                    else mascot(c,k,x+2,478,43);}
            }else if(i<engine.tray.size())mascot(c,engine.tray.get(i),x+2,478,43);
        }
        if(fx&&age<FLY_MS){float u=age/(float)FLY_MS;float dest=47+54*(engine.trayBeforeClear.length-1);mascot(c,flyKind,flyX+(dest-flyX)*u,flyY+(478-flyY)*u-34*4*u*(1-u),42);}
    }
    private void modal(Canvas c,String head,String sub,String action){
        rect(c,0,0,360,640,0,0x804f3e64);
        panel(c,24,234,336,407);
        text(c,head,180,272,22,INK,true);
        text(c,sub.length()>25?sub.substring(0,25):sub,180,306,12,INK,true);
        if(sub.length()>25)text(c,sub.substring(25,Math.min(45,sub.length())),180,325,11,SOFT,true);
        button(c,74,348,286,389,action,true);
    }
    private void tell(String s){notice=s;noticeUntil=SystemClock.uptimeMillis()+Math.max(1400,fxLength()+400);}
    private boolean cell(float x,float y){return x>=22&&x<337&&y>=141&&y<456;}
    private void trySwap(int x,int y,int u,int v){
        if(u<0||v<0||u>=7||v>=7)return;ax=x;ay=y;bx=u;by=v;fxAt=SystemClock.uptimeMillis();accepted=engine.swap(x,y,u,v);
        if(accepted)tell(engine.combos>1?"哇，它们接二连三掉下去了！":"嘿嘿，刚好凑成一排啦！");
        else tell("这俩换过去好像不太合适。");
        selX=selY=-1;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        float x=(e.getX()-ox)/scale,y=(e.getY()-oy)/scale;
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){downX=x;downY=y;return true;}
        if(e.getActionMasked()!=MotionEvent.ACTION_UP)return true;
        if(y<53&&x>=286&&x<=339){close();return true;}
        if(y<53&&x>=248&&x<286&&started&&!engine.finished&&!suspended){paused=!paused;lastFrame=0;invalidate();return true;}
        if(animating(SystemClock.uptimeMillis()))return true;
        if(!started||paused||suspended||engine.finished){
            if(!suspended&&x>=74&&x<=286&&y>=348&&y<=389){
                if(engine.finished){restart();}else{started=true;paused=false;lastFrame=SystemClock.uptimeMillis();}
            }
            invalidate();return true;
        }
        if(mode==10&&cell(downX,downY)){
            int a=(int)((downX-22)/45),b=(int)((downY-141)/45);
            float dx=x-downX,dy=y-downY;
            if(Math.max(Math.abs(dx),Math.abs(dy))>17){
                int u=a,v=b;if(Math.abs(dx)>Math.abs(dy))u+=dx>0?1:-1;else v+=dy>0?1:-1;
                trySwap(a,b,u,v);
            }else if(selX>=0&&Math.abs(a-selX)+Math.abs(b-selY)==1)trySwap(selX,selY,a,b);
            else if(selX==a&&selY==b)selX=selY=-1;
            else {selX=a;selY=b;}
        }else if(mode==11){
            PuzzleArcadeEngine.Tile tile=engine.hit(x,y);
            if(tile!=null){if(engine.take(tile)){flyKind=tile.kind;flyX=tile.x;flyY=tile.y;fxAt=SystemClock.uptimeMillis();accepted=true;if(engine.lastCount>0)tell("找到三个一样的小家伙啦！");else tell("先把这只小家伙放进来。");}else {accepted=false;tell("唔，它上面还压着别的棋子。");}}
        }
        invalidate();return true;
    }
}
