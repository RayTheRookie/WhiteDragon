package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Two portrait, full-screen, self-contained arcade games. */
final class ActionArcadeView extends View {
 static final float W=360,H=640;
 static final String[] BOLT_ART={"bolt","bolt_blue","bolt_pink","bolt_gold","bolt_mint"};
 static final int[] BOLT_COLORS={0x00b16afa,0x0053c6ff,0x00ff7ab8,0x00ffd35a,0x0064e3a7};
 static final int INK=0xff4b3b6e, PURPLE=0xff8b6fbe, PINK=0xffd88caa, WHITE=0xfffaf8ff;
 final int mode;
 final GameView.Listener listener;
 final Typeface font;
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 final Rect src=new Rect();
 final RectF dst=new RectF();
 final Path path=new Path();
 ActionArcadeEngine game;
 AngryDragonScene angry;
 final PlatformAdventureArt art;
 boolean[] collected;
 float effectX,effectY, lastLandTime=-99, lastCollectTime=-99;
 int lastLives=3, collectPoints=0, collectType=0;
 boolean wasGround;
 long jumpPulse, firePulse;
 String cheer="";
 float scale=1,ox,oy;
 boolean started,paused,suspended,closed,reported,dragging;
 long lastFrame;
 int movePointer=-1;
 ActionArcadeView(Context context,int mode,GameView.Listener listener){
  super(context);installKeyboard();this.mode=mode;this.listener=listener;font=PetFonts.cute(context);if(mode==6)angry=new AngryDragonScene(context,listener);art=mode==7?new PlatformAdventureArt(context):null;reset();
  setClickable(true);setFocusable(true);setContentDescription(mode==6?"愤怒的小龙，拉弹弓并松开，飞行时点击释放绝招。":"超级马里龙，方向按钮移动，跳跃键跳跃。");
 }
 void reset(){if(angry!=null){angry.reset();return;}game=new ActionArcadeEngine(mode,System.nanoTime());started=false;paused=false;reported=false;dragging=false;lastFrame=0;movePointer=-1;collected=new boolean[game.prizes.size()];lastLives=game.lives;wasGround=game.ground;lastCollectTime=-99;lastLandTime=-99;jumpPulse=firePulse=0;cheer="";}
 void suspend(boolean value){if(angry!=null){angry.pause(value);invalidate();return;}suspended=value;dragging=false;lastFrame=0;movePointer=-1;game.move(0);invalidate();}
 void close(){if(angry!=null){angry.close();return;}if(closed)return;closed=true;report();listener.onClose();}
 void report(){if(angry!=null){angry.report();return;}if(reported)return;reported=true;if(started&&game.actions>0)listener.onResult(mode,game.score,game.actions,game.activeMs(),game.finished,game.collisions);}
 @Override protected void onDetachedFromWindow(){if(angry!=null){angry.detach();super.onDetachedFromWindow();return;}closed=true;report();super.onDetachedFromWindow();}
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){if(angry!=null){angry.size(w,h);return;}scale=Math.max(.01f,Math.min(w/W,h/H));ox=(w-W*scale)/2;oy=(h-H*scale)/2;}
 void color(int col){p.setColor(col);p.setStyle(Paint.Style.FILL);p.setShader(null);}
 void rect(Canvas c,float l,float t,float r,float b,float radius,int col){color(col);c.drawRoundRect(l,t,r,b,radius,radius,p);}
 void circle(Canvas c,float x,float y,float r,int col){color(col);c.drawCircle(x,y,r,p);}
 void line(Canvas c,float x,float y,float xx,float yy,float width,int col){color(col);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,xx,yy,p);}
 void tri(Canvas c,float x,float y,float xx,float yy,float xxx,float yyy,int col){path.reset();path.moveTo(x,y);path.lineTo(xx,yy);path.lineTo(xxx,yyy);path.close();color(col);c.drawPath(path,p);}
 void text(Canvas c,String s,float x,float y,float size,int col,boolean center){color(col);p.setTypeface(font);p.setTextSize(size);p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);c.drawText(s,x,y,p);}
 void button(Canvas c,float l,float t,float r,float b,String s,boolean strong){
  rect(c,l,t+3,r,b+3,13,0x3364578b);rect(c,l,t,r,b,13,strong?PURPLE:0xffeee8f7);text(c,s,(l+r)/2,(t+b)/2+5,15,strong?Color.WHITE:INK,true);
 }
 void dragon(Canvas c,float x,float y,float width,int frame,boolean flip,int tint){
  Bitmap b=listener.plumpAppearance()?PetView.plumpCoreBitmap():null;boolean round=b!=null;
  if(b==null)b=PetView.coreBitmap();
  if(b!=null){
   int cols=round?4:8,rows=round?4:3;int cw=b.getWidth()/cols,ch=b.getHeight()/rows;
   frame=Math.max(0,Math.min(cols*rows-1,frame));
   src.set(frame%cols*cw,frame/cols*ch,(frame%cols+1)*cw,(frame/cols+1)*ch);
   float h=width*ch/cw;dst.set(x-width/2,y-h,x+width/2,y);
   c.save();if(flip)c.scale(-1,1,x,y);color(Color.WHITE);c.drawBitmap(b,src,dst,p);c.restore();
  }else{
   circle(c,x,y-width*.42f,width*.42f,0xffe9e9ff);
   tri(c,x-width*.3f,y-width*.75f,x-width*.15f,y-width,x,y-width*.72f,PURPLE);
   tri(c,x+width*.3f,y-width*.75f,x+width*.15f,y-width,x,y-width*.72f,PURPLE);
   circle(c,x-width*.13f,y-width*.42f,width*.045f,INK);circle(c,x+width*.13f,y-width*.42f,width*.045f,INK);
  }
  if(tint!=0){circle(c,x,y-width*.95f,5,tint);}
 }
 void scenery(Canvas c){
  // The illustrated landscape fills the viewport. Wrap gently with camera parallax.
  Bitmap bg=art.get("bg");float top=-oy/scale,bottom=H+oy/scale;
  float span=bg==null?W:(bottom-top)*bg.getWidth()/bg.getHeight();
  float left=-ox/scale,right=W+ox/scale;
  float x=-(game.camera*.17f)%span;
  while(x>left)x-=span;
  while(x+span<=left)x+=span;
  for(;x<right;x+=span)sprite(c,"bg",x,top,x+span,bottom,false,255);
  rect(c,left,top,right,bottom,0,0x20fffaff);
 }
 void sprite(Canvas c,String name,float l,float t,float r,float b,boolean flip,int alpha){
  Bitmap bitmap=art.getDraw(name,Math.max(r-l,b-t)*scale,src);if(bitmap==null)return;
  color(Color.WHITE);p.setAlpha(alpha);
  dst.set(l,t,r,b);
  c.save();if(flip)c.scale(-1,1,(l+r)*.5f,(t+b)*.5f);
  c.drawBitmap(bitmap,src,dst,p);c.restore();p.setAlpha(255);
 }
 void spriteFit(Canvas c,String name,float cx,float bottom,float w,float maxHeight,boolean flip,int alpha){
  Bitmap bitmap=art.get(name);if(bitmap==null)return;
  float h=w*bitmap.getHeight()/bitmap.getWidth();
  if(h>maxHeight){w*=maxHeight/h;h=maxHeight;}
  sprite(c,name,cx-w/2,bottom-h,cx+w/2,bottom,flip,alpha);
 }
 void watchFeedback(){
  if(game.ground&&!wasGround)lastLandTime=game.elapsed;
  wasGround=game.ground;
  for(int i=0;i<game.prizes.size();i++){
   ActionArcadeEngine.Prize q=game.prizes.get(i);
   if(q.used&&!collected[i]){
    collected[i]=true;effectX=q.x;effectY=q.y;lastCollectTime=game.elapsed;
    collectType=q.type;collectPoints=q.type==0?25:q.type==2?30:75;
    cheer=q.type==1?"哇，小龙长高啦！":q.type==3?"嘿，我会用魔法啦！":q.type==2?"那家伙被我们赶走啦！":(i%3==0?"金币到手！":i%3==1?"好耶，再来！":"亮晶晶的！");
   }
  }
  if(game.lives<lastLives){lastCollectTime=game.elapsed;effectX=game.x;effectY=game.y-24;collectPoints=0;collectType=3;cheer="再试一次！";}
  lastLives=game.lives;
 }
 void platform(Canvas c){
  float left=-ox/scale,right=W+ox/scale;
  c.save();c.clipRect(left,100,right,560);
  for(int i=0;i<game.platforms.size();i++){
   ActionArcadeEngine.Platform q=game.platforms.get(i);
   float x=q.x-game.camera;if(x+q.w<left||x>right)continue;
   c.save();c.clipRect(x,q.y,x+q.w,560);
   for(float j=x;j<x+q.w;j+=48){String block=i%3==0?"block_grass":i%3==1?"block_flowers":"block_stone";sprite(c,block,j,q.y,j+48,q.y+48,false,255);}
   c.restore();
  }
  for(ActionArcadeEngine.Prize q:game.prizes)if(!q.used){
   float px=game.enemyX(q)-game.camera,py=game.enemyY(q);
   if(px<left-30||px>right+30)continue;
   float bob=q.type==2?0:(float)Math.sin(game.elapsed*4+q.x*.02f)*2;
   if(q.type==0)spriteFit(c,"coin",px,py+12+bob,25,25,false,255);
   else if(q.type==1||q.type==3){
    String item=q.type==1?"plus_badge":"pro_badge";
    spriteFit(c,item,px,py+14+bob,38,38,false,255);
    rect(c,px-17,py+15+bob,px+17,py+27+bob,6,q.type==1?0xff4a9478:0xff68489a);
    text(c,q.type==1?"PLUS":"PRO",px,py+24+bob,9,Color.WHITE,true);
   }else if(q.enemyKind==ActionArcadeEngine.TRAP){
    boolean active=game.trapActive(q),warning=game.trapWarning(q);
    float height=active?30:warning?22:12;
    sprite(c,"trap",px-20,py+9-height,px+20,py+9,false,active?255:warning?220:165);
    if(warning||active){rect(c,px-11,py-43,px+11,py-28,6,active?0xffd65079:0xffffc15a);text(c,"!",px,py-32,11,Color.WHITE,true);}
   }else{
    String enemy=q.enemyKind==ActionArcadeEngine.GEMINI?"gemini_enemy":q.enemyKind==ActionArcadeEngine.DEEPSEEK?"deepseek_enemy":"claude_enemy";
    spriteFit(c,enemy,px,py+9,36,39,false,255);
   }
  }
  for(ActionArcadeEngine.Bolt b:game.bolts){
   float bx=b.x-game.camera;
   for(int t=3;t>=1;t--)circle(c,bx-b.dir*(10+t*5),b.y+(t%2==0?2:-2),3.8f-t*.60f,((140-t*26)<<24)|BOLT_COLORS[b.color]);
   spriteFit(c,BOLT_ART[b.color],bx,b.y+12,24,24,false,255);
  }
  float flag=game.goal-game.camera;
  spriteFit(c,"goal",flag+12,ActionArcadeEngine.FLOOR,112,136,false,255);
  float x=game.x-game.camera;
  float transformAge=game.elapsed-game.transformAt;
  if(game.powerTier>0){circle(c,x,game.y-10,35,game.powerTier==2?0x487d4dc9:0x408dceff);circle(c,x,game.y-10,27,0x28b6f4ff);}
  if(transformAge>=0&&transformAge<.7f){
   float u=transformAge/.7f;
   for(int k=0;k<12;k++){float angle=(float)(k*Math.PI/6+u);float rad=18+35*u;circle(c,x+(float)Math.cos(angle)*rad,game.y-17+(float)Math.sin(angle)*rad,3*(1-u),((int)(220*(1-u))<<24)|0xffe29e);}
  }
  if(game.elapsed-lastLandTime<.22f){
   float t=(game.elapsed-lastLandTime)/.22f;
   for(int j=0;j<5;j++)circle(c,x+(j-2)*(4+t*10),game.y+14-t*5,3*(1-t),((int)(110*(1-t))<<24)|0xffffff);
  }
  if(game.invincible<=0||(int)(game.elapsed*10)%2==0||game.boost){
   String frame=!game.ground?"jump":Math.abs(game.vx)>8?(((int)(game.elapsed*12)&1)==0?"run1":"run2"):"idle";
   // Preserve the feet anchor used by engine collision checks.
   float bob=game.powerTier==2&&game.ground&&Math.abs(game.vx)>8?(float)Math.sin(game.elapsed*12)*2:0;
   if(game.powerTier==2)frame="pro_pose";
   float factor=game.powerTier>0?1.28f:1f;
   if(transformAge>=0&&transformAge<.28f)factor*=1+.12f*(float)Math.sin(transformAge/.28f*Math.PI);
   spriteFit(c,frame,x,game.y+16+bob,60*factor,64*factor,game.facing<0,255);
  }
  float t=game.elapsed-lastCollectTime;
  if(t>=0&&t<.85f){
   float xx=effectX-game.camera,yy=effectY-32-28*t;
   for(int j=0;j<8;j++){
    float angle=(float)(j*Math.PI/4),r=8+32*t;
    float sx=xx+(float)Math.cos(angle)*r,sy=yy+(float)Math.sin(angle)*r;
    circle(c,sx,sy,2.7f*(1-t/.85f),((int)(230*(1-t/.85f))<<24)|(collectType==1?0xbad5ff:0xffda62));
   }
   if(collectPoints>0){text(c,"+"+collectPoints,xx+1,yy+1,16,0xff684485,true);text(c,"+"+collectPoints,xx,yy,16,0xfffff7a8,true);}
  }
  if(t>=0&&t<1.55f){
   spriteFit(c,"idle",27,147,38,42,false,255);
   CasinoSpeechBubble.compact(getContext(),c,p,font,cheer,119,113,157,35,13,36,125);
  }
  c.restore();
  gameControl(c,12,568,84,624,"←",game.move<0);
  gameControl(c,91,568,163,624,"→",game.move>0);
  gameControl(c,240,568,348,624,"跳跃",SystemClock.uptimeMillis()<jumpPulse);
  if(game.powerTier==2){
   gameControl(c,170,568,233,624,"魔法",SystemClock.uptimeMillis()<firePulse);
   spriteFit(c,"bolt",201,578,20,12,false,255);
  }
 }
 void gameControl(Canvas c,float l,float t,float r,float b,String label,boolean held){
  float n=held?3:0;
  sprite(c,"button",l+2+n,t+2+n,r-2-n,b-2-n,false,held?175:255);
  text(c,label,(l+r)/2+1,(t+b)/2+6+n,21,0xfff8e8ff,true);
  text(c,label,(l+r)/2,(t+b)/2+5+n,21,0xff432350,true);
 }
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);if(angry!=null){if(angry.draw(c))postInvalidateOnAnimation();return;}if(closed)return;
  long now=SystemClock.uptimeMillis();
  if(started&&!paused&&!suspended&&!game.finished){if(lastFrame!=0)game.advance((now-lastFrame)/1000f);lastFrame=now;}else lastFrame=0;
  watchFeedback();if(game.finished)report();
  c.drawColor(0xffe6e6f9);c.save();c.translate(ox,oy);c.scale(scale,scale);scenery(c);
  platform(c);
  rect(c,12,12,348,99,17,0xfffcfaff);
  text(c,"超级马里龙",24,39,21,INK,false);button(c,248,18,283,47,paused?"▶":"Ⅱ",false);button(c,289,18,338,47,"退出",false);
  text(c,"得分 "+game.score,24,71,15,INK,false);
  text(c,mode==6?"关卡 "+game.stage+"/3":"生命 "+game.lives+"  ·  进度 "+Math.min(100,(int)(game.x/game.goal*100))+"%",238,71,13,INK,true);
  if(game.powerTier>0){
   String badge=game.powerTier==1?"plus_badge":"pro_badge";
   spriteFit(c,badge,33,93,19,19,false,255);
   text(c,game.powerTier==1?"GPT Plus":"GPT Pro · X 发射",47,91,11,INK,false);
  }
  if(!started||paused||suspended||game.finished){
   rect(c,0,100,360,640,0,0x558d7eae);rect(c,30,235,330,405,22,WHITE);spriteFit(c,game.finished&&game.won?"jump":"idle",47,296,58,72,false,255);
   text(c,game.finished?(game.won?"大胜利！":"再接再厉！"):paused||suspended?"暂停中":"出发！",180,272,25,INK,true);
   text(c,game.finished?("得分 "+game.score):mode==6?"拖动弹弓，三类小龙有各自绝招":"收集金币和星星，跳过空隙与怪兽",180,300,13,INK,true);
   if(game.finished)text(c,listener.resultSummary(),180,324,10,INK,true);
   button(c,74,351,286,395,game.finished?"重新开局":paused?"继续":"开始",true);
  }
  c.restore();
  if(started&&!paused&&!suspended&&!game.finished)postInvalidateOnAnimation();
 }
 private boolean keyLeft,keyRight;
 private void installKeyboard(){
  setFocusable(true);addKeyListener(new java.awt.event.KeyAdapter(){
   public void keyPressed(java.awt.event.KeyEvent e){if(mode!=7||!started||paused||game.finished)return;int k=e.getKeyCode();if(k==37||k==65)keyLeft=true;if(k==39||k==68)keyRight=true;if(k==32||k==38||k==87){game.jump();jumpPulse=SystemClock.uptimeMillis()+180;}if(k==88||k==70){if(game.fire())firePulse=SystemClock.uptimeMillis()+180;}game.move(keyRight?1:keyLeft?-1:0);invalidate();}
   public void keyReleased(java.awt.event.KeyEvent e){int k=e.getKeyCode();if(k==37||k==65)keyLeft=false;if(k==39||k==68)keyRight=false;if(mode==7)game.move(keyRight?1:keyLeft?-1:0);}
  });
 }
@Override public boolean onTouchEvent(MotionEvent e){
  if(angry!=null){boolean result=angry.touch(e);invalidate();return result;}
  if(closed)return false;
  int a=e.getActionMasked(),idx=e.getActionIndex();
  float x=(e.getX(idx)-ox)/scale,y=(e.getY(idx)-oy)/scale;
  int id=e.getPointerId(idx);
  if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){
   if(a==MotionEvent.ACTION_DOWN&&y<55&&x>286){close();return true;}
   if(suspended)return true;
   if(a==MotionEvent.ACTION_DOWN&&y<55&&x>245&&started&&!game.finished){paused=!paused;lastFrame=0;game.move(0);movePointer=-1;invalidate();return true;}
   if(!started||paused||game.finished){
    if(x>74&&x<286&&y>350&&y<397){
     if(game.finished){if(listener.canRestart()){reset();started=true;}}
     else{started=true;paused=false;lastFrame=0;}
     invalidate();
    }
    return true;
   }
   if(y>560){
    if(x<170){movePointer=id;game.move(x<88?-1:1);}else if(x>=170&&x<=238&&game.powerTier==2){if(game.fire())firePulse=SystemClock.uptimeMillis()+180;}else if(x>220){game.jump();jumpPulse=SystemClock.uptimeMillis()+180;}
   }else if(y>105){game.jump();jumpPulse=SystemClock.uptimeMillis()+180;}
   return true;
  }
  if(a==MotionEvent.ACTION_MOVE&&!paused&&!suspended){
   if(mode==7&&movePointer>=0){int i=e.findPointerIndex(movePointer);if(i>=0){float xx=(e.getX(i)-ox)/scale;game.move(xx<88?-1:1);}}
   invalidate();
  }
  else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP||a==MotionEvent.ACTION_CANCEL){
   if(mode==7&&(id==movePointer||a==MotionEvent.ACTION_CANCEL)){game.move(0);movePointer=-1;}
   performClick();invalidate();
  }
  return true;
 }
 @Override public boolean performClick(){super.performClick();return true;}
}
