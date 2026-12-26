package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Actual illustrated angry-dragon arena. Landscape overview, portrait overview while aiming
 * and a smooth following camera during flight. One input owner and one world on both platforms. */
final class AngryDragonScene {
 static final int INK=0xff40295f,SOFT=0xff735b8d,CREAM=0xfffff5e6,WHITE=0xfffdf9ff,PURPLE=0xff9d79cc,GOLD=0xffe7b965;
 static final String[] DRAGON={"普通龙","疾风龙","分身龙","重力龙"};
 static final String[] SKILLS={"滑翔提速","向前疾冲","分成三只","震荡冲击"};
 static final String[] TYPES={"normal","dash","split","heavy"},MATERIAL={"wood","stone","glass"},THEME={"meadow","sunset","snow"};
 static final String[] ENEMY={"","_small","_armored","_elite"};
 final Context context;
 final GameView.Listener listener;
 final Typeface font;
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 final Rect src=new Rect();
 final RectF dst=new RectF();
 final Map<String,Bitmap> art=new HashMap<>();
 AngryDragonEngine game;
 boolean started,paused,suspended,closed,reported,dragging,wide;
 int pointer=-1;
 long lastFrame;
 float W=460,H=820,viewScale=1,ox,oy;
 float arenaX,arenaY,arenaW,arenaH,worldScale,cameraX,cameraY;
 float dragX,dragY,dragFactor,cameraZoom=1,followX;
 final Map<String,Bitmap> mip=new HashMap<>();
 AngryDragonScene(Context c,GameView.Listener listener){
  context=c;this.listener=listener;font=PetFonts.cute(c);
  reset();
 }
 void reset(){
  game=new AngryDragonEngine(System.nanoTime());started=paused=reported=dragging=closed=false;pointer=-1;lastFrame=0;cameraZoom=wide?1.06f:2.05f;followX=wide?420:620;
 }
 Bitmap image(String n){
  if(art.containsKey(n))return art.get(n);
  Bitmap b=null;try(InputStream in=context.getAssets().open(n+".png")){BitmapFactory.Options options=new BitmapFactory.Options();options.inMutable=ScenePalette.role(n+".png")!=ScenePalette.NONE;b=ScenePalette.quiet(BitmapFactory.decodeStream(in,null,options),n+".png");}catch(Exception ignored){}
  art.put(n,b);return b;
 }
 void size(int width,int height){
  wide=width>height*1.15f;W=wide?1040:460;H=wide?640:820;
  viewScale=Math.max(.01f,Math.min(width/W,height/H));ox=(width-W*viewScale)*.5f;oy=(height-H*viewScale)*.5f;
  arenaX=12;arenaY=wide?58:102;arenaW=W-24;arenaH=wide?486:420;
  cameraZoom=wide?1.06f:2.05f;followX=wide?420:620;layout();
 }
 private void layout(){
  float base=arenaW/AngryDragonEngine.WIDTH;
  worldScale=base*cameraZoom;
  float worldVisible=arenaW/worldScale;
  cameraX=worldVisible>=AngryDragonEngine.WIDTH?(AngryDragonEngine.WIDTH-worldVisible)*.5f:AngryDragonEngine.clamp(followX-worldVisible*.49f,0,AngryDragonEngine.WIDTH-worldVisible);
  // Keep the floor fixed to the bottom of the viewport as the portrait camera zooms.
  cameraY=AngryDragonEngine.HEIGHT-arenaH/worldScale;
 }
 float worldX(float sx){return (sx-arenaX)/worldScale+cameraX;}
 float worldY(float sy){return (sy-arenaY)/worldScale+cameraY;}
 float screenX(float x){return arenaX+(x-cameraX)*worldScale;}
 float screenY(float y){return arenaY+(y-cameraY)*worldScale;}
 void pause(boolean value){suspended=value;dragging=false;pointer=-1;game.cancelAim();lastFrame=0;}
 void report(){if(reported)return;reported=true;if(started&&game.actions>0)listener.onResult(6,game.score,game.actions,game.activeMs(),game.finished,game.collisions);}
 void close(){if(closed)return;closed=true;report();listener.onClose();}
 void detach(){closed=true;report();}
 boolean draw(Canvas c){
  if(closed)return false;
  long now=SystemClock.uptimeMillis();
  float dt=lastFrame==0?0:Math.min(.125f,(now-lastFrame)/1000f);
  boolean active=started&&!paused&&!suspended&&!game.finished;
  if(active){game.advance(dt);lastFrame=now;}else{lastFrame=0;dt=0;}
  if(game.finished)report();
  float targetZoom=wide?1.06f:2.05f,targetX=wide?420:620;
  if(!wide&&game.flying&&game.primary!=null&&game.primary.alive&&game.primary.x<425&&game.primary.speed()>70){
   targetX=Math.max(205,game.primary.x+125);targetZoom=1.72f;
  }
  if(game.flying&&game.primary!=null&&game.primary.alive&&game.primary.y<155)
   targetZoom=Math.min(targetZoom,(arenaH/(AngryDragonEngine.HEIGHT-game.primary.y+26))/(arenaW/AngryDragonEngine.WIDTH));
  float ease=Math.min(1,Math.max(dt,.018f)*7);
  cameraZoom+=(targetZoom-cameraZoom)*ease;followX+=(targetX-followX)*ease;
  if(Math.abs(cameraZoom-targetZoom)<.012f)cameraZoom=targetZoom;
  if(Math.abs(followX-targetX)<.5f)followX=targetX;
  layout();
  c.drawColor(0xffcab6e1);
  c.save();c.translate(ox,oy);c.scale(viewScale,viewScale);
  color(0xffe9ddf4);c.drawRect(0,0,W,H,p);
  Bitmap backdrop=image("angry_bg_"+THEME[game.theme]);
  cover(c,backdrop,0,0,W,H);
  color(0x35f9eeff);c.drawRect(0,0,W,H,p);
  c.save();c.clipRect(arenaX,arenaY,arenaX+arenaW,arenaY+arenaH);
  cover(c,backdrop,arenaX,arenaY,arenaX+arenaW,arenaY+arenaH);
  c.translate(arenaX,arenaY);c.scale(worldScale,worldScale);c.translate(-cameraX,-cameraY);
  // Ground and smaller raised platforms use the actual generated terrain asset; no invented geometry art.
  Bitmap ground=game.theme==1?image("angry_ground_sunset"):game.theme==2?image("angry_ground_snow"):image("angry_ground");if(ground==null)ground=image("angry_ground");
  for(AngryDragonEngine.Body b:game.bodies)if(b.alive&&b.fixed){
   float l=b.x-b.w*.5f,t=b.y-b.h*.5f,r=b.x+b.w*.5f,h=b.y+b.h*.5f;
   // Ground asset uses a bounded repeat instead of stretching a decorative strip across arbitrary widths.
   float gh=Math.min(56,b.h/0.77f),tile=gh*4.8f;
   c.save();c.clipRect(l,t-gh*.23f,r,t+gh*.77f);
   for(float x=l-tile*.06f;x<r-.01f;x+=tile*.88f)drawImage(c,ground,x,t-gh*.23f,x+tile,t+gh*.77f);
   c.restore();
  }
  // Rear rubber band and generated slingshot body. Foreground band goes over character only while aiming.
  if(!game.flying){line(c,AngryDragonEngine.ANCHOR_X-23,AngryDragonEngine.ANCHOR_Y-14,game.aimX,game.aimY,3.5f,0xff754364);trajectory(c);}
  drawImage(c,image("angry_sling"),AngryDragonEngine.ANCHOR_X-34,AngryDragonEngine.ANCHOR_Y-30,AngryDragonEngine.ANCHOR_X+34,AngryDragonEngine.FLOOR);
  for(AngryDragonEngine.Body b:game.bodies)if(b.alive&&!b.fixed&&b.type==AngryDragonEngine.BLOCK)block(c,b);
  for(AngryDragonEngine.Body b:game.bodies)if(b.alive&&b.type==AngryDragonEngine.ENEMY)enemy(c,b);
  for(AngryDragonEngine.Body b:game.bodies)if(b.alive&&b.type==AngryDragonEngine.PROJECTILE)hero(c,b.kind,b.x,b.y,b.r,b.angle);
  if(!game.flying&&!game.finished){
   hero(c,game.kind,game.aimX,game.aimY,game.kind==AngryDragonEngine.HEAVY?23:19,0);
   line(c,AngryDragonEngine.ANCHOR_X+23,AngryDragonEngine.ANCHOR_Y-14,game.aimX,game.aimY,3.2f,0xffa06383);
  }
  effects(c);
  c.restore();
  stroke(c,arenaX,arenaY,arenaX+arenaW,arenaY+arenaH,15,2,0xa8f8e4b9);
  hud(c);controls(c);
  if(!started||paused||suspended||game.finished)dialog(c);
  c.restore();
  return active||(!wide&&Math.abs(cameraZoom-2.05f)>.012f);
 }
 private void color(int col){p.setColor(col);p.setStyle(Paint.Style.FILL);p.setShader(null);}
 private void rect(Canvas c,float l,float t,float r,float b,float rad,int col){color(col);c.drawRoundRect(l,t,r,b,rad,rad,p);}
 private void stroke(Canvas c,float l,float t,float r,float b,float rad,float w,int col){color(col);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);c.drawRoundRect(l,t,r,b,rad,rad,p);p.setStyle(Paint.Style.FILL);}
 private void circle(Canvas c,float x,float y,float r,int col){color(col);c.drawCircle(x,y,r,p);}
 private void line(Canvas c,float x,float y,float xx,float yy,float width,int col){color(col);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,xx,yy,p);}
 private void text(Canvas c,String value,float x,float y,float size,int color,boolean center){
  if(value==null)return;color(color);p.setTypeface(font);p.setTextSize(size);p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);c.drawText(value,x,y,p);
 }
 private void drawImage(Canvas c,Bitmap b,float l,float t,float r,float h){if(b==null)return;color(0xffffffff);dst.set(l,t,r,h);c.drawBitmap(b,null,dst,p);}
 private void cover(Canvas c,Bitmap b,float l,float t,float r,float h){
  if(b==null)return;float f=Math.max((r-l)/b.getWidth(),(h-t)/b.getHeight());
  float w=(r-l)/f,hh=(h-t)/f;int x=Math.round((b.getWidth()-w)*.5f),y=Math.round((b.getHeight()-hh)*.5f);
  src.set(x,y,Math.min(b.getWidth(),Math.round(x+w)),Math.min(b.getHeight(),Math.round(y+hh)));
  color(0xffffffff);dst.set(l,t,r,h);c.drawBitmap(b,src,dst,p);
 }
 private void trajectory(Canvas c){
  if(!dragging||Math.hypot(game.aimVX(),game.aimVY())<35)return;
  for(int i=1;i<=36;i++){
   AngryDragonEngine.Point pt=game.trajectory(i*.057f);
   if(pt.x>AngryDragonEngine.WIDTH||pt.y>AngryDragonEngine.FLOOR)break;
   circle(c,pt.x,pt.y,2.5f+(i%3==0?1:0),i%3==0?0xdffff6cb:0xbaffffff);
  }
 }
 private Bitmap atScale(String key,float pixels){
  Bitmap b=image(key);if(b==null)return null;
  int size=256;while(size>64&&size>pixels*2)size/=2;
  if(b.getWidth()<=size)return b;
  String cache=key+"@"+size;Bitmap hit=mip.get(cache);if(hit!=null)return hit;
  Bitmap reduced=b;
  while(reduced.getWidth()>size){
   int w=Math.max(size,reduced.getWidth()/2);
   reduced=Bitmap.createScaledBitmap(reduced,w,Math.max(1,Math.round(reduced.getHeight()*w/(float)reduced.getWidth())),true);
  }
  mip.put(cache,reduced);return reduced;
 }
 private void block(Canvas c,AngryDragonEngine.Body b){
  Bitmap tex=image("angry_block_"+MATERIAL[b.kind]+(b.damageFraction()<.56f?"_cracked":""));
  if(tex==null)tex=image("angry_block_"+MATERIAL[b.kind]);
  c.save();c.translate(b.x,b.y);c.rotate((float)Math.toDegrees(b.angle));
  if(b.h>b.w){c.rotate(90);drawImage(c,tex,-b.h*.5f,-b.w*.5f,b.h*.5f,b.w*.5f);}
  else drawImage(c,tex,-b.w*.5f,-b.h*.5f,b.w*.5f,b.h*.5f);
  c.restore();
 }
 private void enemy(Canvas c,AngryDragonEngine.Body b){
  Bitmap tex=atScale("angry_claude"+ENEMY[b.kind]+(b.damageFraction()<.65f?"_hurt":""),b.r*2.26f*worldScale*viewScale);
  if(tex==null)tex=image("angry_claude"+ENEMY[b.kind]);
  if(tex==null)tex=image("angry_claude");
  float d=b.r*1.13f;
  c.save();c.rotate((float)Math.toDegrees(b.angle),b.x,b.y);drawImage(c,tex,b.x-d,b.y-d,b.x+d,b.y+d);c.restore();
  if(b.kind>=2||b.damageFraction()<.99f){
   float y=b.y-b.r-10;
   rect(c,b.x-b.r,y,b.x+b.r,y+5,3,0xa03a294b);
   rect(c,b.x-b.r,y,b.x-b.r+2*b.r*b.damageFraction(),y+5,3,b.kind==2?0xffe5bd70:0xffe98da6);
  }
 }
 private void hero(Canvas c,int k,float x,float y,float r,float angle){
  Bitmap b=atScale("angry_dragon_"+TYPES[Math.max(0,Math.min(3,k))],r*2.16f*Math.max(1,worldScale)*viewScale);
  c.save();c.rotate((float)Math.toDegrees(angle),x,y);drawImage(c,b,x-r*1.08f,y-r*1.08f,x+r*1.08f,y+r*1.08f);c.restore();
 }
 private void effects(Canvas c){
  for(AngryDragonEngine.Impact i:game.impacts){
   float t=i.age/.52f;float radius=7+(18+12*i.strength)*t;
   for(int a=0;a<6;a++){
    float angle=(float)(a*Math.PI/3+i.x*.013);
    float x=i.x+(float)Math.cos(angle)*radius,y=i.y+(float)Math.sin(angle)*radius;
    int alpha=(int)(Math.max(0,1-t)*255);
    line(c,x,y,x+(float)Math.cos(angle)*4,y+(float)Math.sin(angle)*4,2,(alpha<<24)|0xffdda2);
   }
  }
  if(game.pulseTime>0){
   float t=1-game.pulseTime/.48f,rad=15+t*(game.kind==AngryDragonEngine.HEAVY?100:55);
   color(((int)(game.pulseTime/.48f*190)<<24)|0xf7e6ac);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
   c.drawCircle(game.pulseX,game.pulseY,rad,p);p.setStyle(Paint.Style.FILL);
  }
 }
 private void button(Canvas c,float l,float t,float r,float b,String label,boolean enabled,boolean selected){
  rect(c,l,t+3,r,b+3,13,0x60533b73);
  rect(c,l,t,r,b,13,enabled?(selected?0xff9777c4:0xfffff3d9):0xffc9bed4);
  stroke(c,l,t,r,b,13,1.2f,selected?0xffffd681:0xffa585bd);
  text(c,label,(l+r)*.5f,(t+b)*.5f+5,wide?17:15,selected?WHITE:enabled?INK:SOFT,true);
 }
 private void hud(Canvas c){
  float titleSize=wide?22:23;
  rect(c,10,6,W-10,wide?51:91,16,0xeafff4e7);
  text(c,"愤怒的小龙",24,wide?35:35,titleSize,INK,false);
  if(wide){
   text(c,"关卡 "+game.stage+"/"+AngryDragonEngine.LAST_STAGE,210,34,18,INK,false);
   text(c,"得分 "+game.score+"    剩余 "+game.enemyLeft()+" 个目标    "+game.shots+" 发",330,34,17,INK,false);
  }else{
   text(c,"关卡 "+game.stage+"/"+AngryDragonEngine.LAST_STAGE+"   得分 "+game.score,24,61,15,INK,false);
   text(c,"目标 "+game.enemyLeft()+"   剩余 "+game.shots+" 发",24,81,13,SOFT,false);
  }
  button(c,W-(wide?138:136),wide?12:17,W-80,wide?44:49,paused?"继续":"暂停",started&&!game.finished,false);
  button(c,W-74,wide?12:17,W-17,wide?44:49,"返回",true,false);
 }
 private void controls(Canvas c){
  float y=wide?553:531,bottom=H-9;
  rect(c,10,y,W-10,bottom,17,0xf3fff5e8);
  if(wide){
   float slotW=130,slotY=y+7;
   for(int k=0;k<4;k++){float x=19+k*slotW;slot(c,k,x,slotY,x+slotW-6,bottom-9);}
   float l=550,r=W-20;
   button(c,l,y+8,r,y+44,game.flying?(game.powerUsed?"技能已释放":"释放："+SKILLS[game.kind]):"拖动弹弓，松手发射",game.flying&&!game.powerUsed,game.flying&&!game.powerUsed);
   text(c,game.flying?"飞行中点一下可用技能，每只一次":"选龙 → 拉弓，目标要领：打断支撑柱",l+8,bottom-11,13,SOFT,false);
  }else{
   text(c,"选择下一只小龙",24,y+25,18,INK,false);
   float slotY=y+36;for(int k=0;k<4;k++){float x=18+k*107;slot(c,k,x,slotY,x+100,slotY+85);}
   rect(c,20,661,440,800,15,0xffeae1f1);stroke(c,20,661,440,800,15,1.5f,0xffbca1d8);
   if(game.flying){
    text(c,"当前："+DRAGON[game.kind]+" · "+SKILLS[game.kind],230,687,17,INK,true);
    button(c,42,705,418,773,game.powerUsed?"技能已释放，等候落地":"点击释放技能",!game.powerUsed,!game.powerUsed);
   }else{
    c.save();c.clipRect(21,662,205,799);
    cover(c,image("angry_bg_"+THEME[game.theme]),21,662,205,799);
    c.translate(148,716);c.scale(1.02f,1.02f);c.translate(-AngryDragonEngine.ANCHOR_X,-AngryDragonEngine.ANCHOR_Y);
    Bitmap ground=image("angry_ground");drawImage(c,ground,-35,AngryDragonEngine.FLOOR-12,234,AngryDragonEngine.FLOOR+44);
    line(c,AngryDragonEngine.ANCHOR_X-23,AngryDragonEngine.ANCHOR_Y-14,game.aimX,game.aimY,3.5f,0xff754364);
    drawImage(c,image("angry_sling"),AngryDragonEngine.ANCHOR_X-34,AngryDragonEngine.ANCHOR_Y-30,AngryDragonEngine.ANCHOR_X+34,AngryDragonEngine.FLOOR);
    hero(c,game.kind,game.aimX,game.aimY,game.kind==AngryDragonEngine.HEAVY?23:19,0);
    line(c,AngryDragonEngine.ANCHOR_X+23,AngryDragonEngine.ANCHOR_Y-14,game.aimX,game.aimY,3.2f,0xffa06383);
    c.restore();text(c,"拉动弹弓！",322,690,19,INK,true);
    text(c,"按住向左下拖动",322,719,15,INK,true);
    text(c,"上方展示目标与轨迹",322,746,12,SOFT,true);
    text(c,"松开手指发射",322,775,14,SOFT,true);
   }
  }
 }
 private void slot(Canvas c,int kind,float l,float t,float r,float b){
  boolean active=game.stock[kind]>0&&!game.flying,selected=kind==game.kind;
  rect(c,l,t,r,b,12,selected?0xffd8c5f0:0xfffffbf1);stroke(c,l,t,r,b,12,selected?2:1,selected?0xff9970bf:0xffddd0e5);
  float d=wide?44:47, x=wide?l+28:(l+r)*.5f,y=wide?(t+b)*.5f:t+25;
  hero(c,kind,x,y,d*.5f,0);
  if(wide){text(c,DRAGON[kind],l+53,t+24,13,INK,false);text(c,"×"+game.stock[kind],l+53,b-9,14,SOFT,false);}
  else{text(c,DRAGON[kind],(l+r)*.5f,t+62,13,INK,true);text(c,"×"+game.stock[kind],(l+r)*.5f,b-4,12,SOFT,true);}
  if(!active&&!selected)rect(c,l,t,r,b,12,0x43c1afd3);
 }
 float dialogL(){return W*.5f-(wide?205:199);}
 float dialogR(){return W-dialogL();}
 float dialogT(){return H*.5f-(wide?132:148);}
 float startTop(){return dialogT()+160;}
 float startBottom(){return startTop()+55;}
 private void dialog(Canvas c){
  color(0x78514068);c.drawRect(0,0,W,H,p);
  float l=dialogL(),r=dialogR(),t=dialogT(),b=t+250;
  rect(c,l,t+5,r,b+5,24,0x99745c91);rect(c,l,t,r,b,24,0xfffff5e9);stroke(c,l,t,r,b,24,2,0xffc9a7e8);
  text(c,game.finished?(game.won?"三关全胜！":"再试一次吧！"):paused||suspended?"暂停休息":"愤怒的小龙",W*.5f,t+41,25,INK,true);
  if(game.finished){
   text(c,"得分 "+game.score+" · 击倒 "+game.enemyKills+" 个目标",W*.5f,t+75,17,INK,true);
   text(c,"倒塌 "+game.blocksBroken+" 个积木 · 发射 "+game.actions+" 次",W*.5f,t+99,14,SOFT,true);
   String result=listener.resultSummary();if(result!=null&&!result.isEmpty())text(c,result,W*.5f,t+125,12,INK,true);
  }else{
   text(c,"拖住弹弓向后拉，松手发射",W*.5f,t+77,16,INK,true);
   text(c,"准确瞄准积木支柱，利用倒塌击倒克劳德",W*.5f,t+103,14,SOFT,true);
   text(c,"四种龙拥有独特技能，飞行中点按一次",W*.5f,t+129,14,SOFT,true);
  }
  button(c,l+18,startTop(),r-18,startBottom(),game.finished?"重新挑战":paused?"继续挑战":"开始挑战",true,true);
  button(c,l+18,startBottom()+7,r-18,b-8,"返回游乐场",true,false);
 }
 private boolean in(float x,float y,float l,float t,float r,float b){return x>=l&&x<=r&&y>=t&&y<=b;}
 boolean touch(MotionEvent e){
  if(closed)return false;
  int a=e.getActionMasked(),i=e.getActionIndex(),id=e.getPointerId(i);
  float x=(e.getX(i)-ox)/viewScale,y=(e.getY(i)-oy)/viewScale;
  if(a==MotionEvent.ACTION_DOWN){
   if(in(x,y,W-74,wide?12:17,W-17,wide?44:49)){close();return true;}
   if(suspended)return true;
   if(in(x,y,W-(wide?138:136),wide?12:17,W-80,wide?44:49)&&started&&!game.finished){paused=!paused;lastFrame=0;dragging=false;pointer=-1;game.cancelAim();return true;}
   if(!started||paused||game.finished){
    if(in(x,y,dialogL()+18,startTop(),dialogR()-18,startBottom())){
     if(game.finished){if(listener.canRestart()){reset();started=true;}}
     else{started=true;paused=false;lastFrame=0;}
    }else if(in(x,y,dialogL()+18,startBottom()+7,dialogR()-18,dialogT()+242))close();
    return true;
   }
   if(wide&&in(x,y,19,560,539,H-18)){
    int kind=(int)((x-19)/130);game.select(kind);return true;
   }
   if(!wide&&in(x,y,18,567,442,652)){
    int kind=(int)((x-18)/107);game.select(kind);return true;
   }
   if(game.flying){
    if(in(x,y,arenaX,arenaY,arenaX+arenaW,arenaY+arenaH)||(wide?in(x,y,550,561,W-20,597):in(x,y,42,705,418,773)))game.power();
    return true;
   }
   boolean pad=!wide&&in(x,y,20,661,440,800);
   boolean near=in(x,y,arenaX,arenaY,arenaX+arenaW,arenaY+arenaH)&&Math.hypot(worldX(x)-AngryDragonEngine.ANCHOR_X,worldY(y)-AngryDragonEngine.ANCHOR_Y)<85;
   if(pad||near){
    pointer=id;dragging=true;dragX=x;dragY=y;dragFactor=pad?.84f:1/worldScale;game.cancelAim();
   }
   return true;
  }
  if(a==MotionEvent.ACTION_MOVE&&dragging&&!paused&&!suspended){
   int pi=e.findPointerIndex(pointer);if(pi>=0){
    float xx=(e.getX(pi)-ox)/viewScale,yy=(e.getY(pi)-oy)/viewScale;
    game.aim(AngryDragonEngine.ANCHOR_X+(xx-dragX)*dragFactor,AngryDragonEngine.ANCHOR_Y+(yy-dragY)*dragFactor);
   }return true;
  }
  if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP||a==MotionEvent.ACTION_CANCEL){
   if(dragging&&(id==pointer||a==MotionEvent.ACTION_CANCEL)){
    if(a!=MotionEvent.ACTION_CANCEL&&!paused&&!suspended){
     game.aim(AngryDragonEngine.ANCHOR_X+(x-dragX)*dragFactor,AngryDragonEngine.ANCHOR_Y+(y-dragY)*dragFactor);
     if(!game.launch())game.cancelAim();
    }else game.cancelAim();
    dragging=false;pointer=-1;
   }return true;
  }
  return true;
 }
}
