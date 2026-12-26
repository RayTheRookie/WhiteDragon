package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.function.Supplier;

/** Same expressive map portrait and colour-coded attributes, in a dedicated edge strip on every town page. */
final class TownHudStatus extends View {
 static final int INK=0xff503d67,FILL=0xfff2eaf8;
 static final int[] COLORS={0xffe7b8d7,0xffb8ded1,0xfff0d6ae,0xffd2c5eb,0xffc3d9ef,0xffc4e0d2,0xfff0c9d4,0xffbde4e7};
 final Supplier<MapHudState> supplier;final TownAssets art;final boolean detailed;
 final Bitmap tokenRibbon,heartRibbon,head;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final Rect src=new Rect();final RectF dst=new RectF();final Typeface font;
 TownHudStatus(Context c,TownAssets a,Supplier<MapHudState> s,boolean detail){super(c);supplier=s;art=a;detailed=detail;font=PetFonts.cute(c);tokenRibbon=art.image("hud_tokens.png");heartRibbon=art.image("hud_affection.png");head=art.image(TownMapGeometry.headFile());setContentDescription(detail?"小龙完整属性":"查看所有小龙属性");}
 // Native Android retains the rendered display list. Poll only while shown,
 // and repaint only when a displayed field changes, never from inside onDraw.
 private MapHudState lastPainted;
 private boolean refreshVisible;
 private final Runnable refresh=new Runnable(){@Override public void run(){
   if(!refreshVisible||!isAttachedToWindow())return;
   MapHudState next=supplier.get();
   if(next==null?lastPainted!=null:!next.sameVisual(lastPainted,detailed))invalidate();
   postDelayed(this,500);
 }};
 private void scheduleRefresh(boolean shown){
   removeCallbacks(refresh);refreshVisible=shown;
   if(shown&&isAttachedToWindow()){invalidate();postDelayed(refresh,500);}
 }
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();scheduleRefresh(isShown()&&getWindowVisibility()==VISIBLE);}
 @Override protected void onDetachedFromWindow(){scheduleRefresh(false);lastPainted=null;super.onDetachedFromWindow();}
 @Override public void onVisibilityAggregated(boolean visible){super.onVisibilityAggregated(visible);scheduleRefresh(visible);}
 void fill(Canvas c,float l,float t,float r,float b,float rad,int color){p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRoundRect(l,t,r,b,rad,rad,p);}
 void label(Canvas c,String text,float x,float y,float size,int color){p.setColor(color);p.setTextSize(size);p.setTypeface(font);p.setTextAlign(Paint.Align.LEFT);c.drawText(text,x,y,p);}
 void progress(Canvas c,float l,float t,float r,float b,int value,int color,float radius){fill(c,l,t,r,b,radius,FILL);c.save();c.clipRect(l,t,l+(r-l)*Math.max(0,Math.min(100,value))/100f,b);fill(c,l,t,r,b,radius,color);c.restore();}
 void ribbon(Canvas c,Bitmap art,float x,float y,float w,float h,int fallback){
   if(art==null){fill(c,x,y,x+w,y+h,8,fallback);return;}
   p.setColor(0xffffffff);p.setStyle(Paint.Style.FILL);dst.set(x,y,x+w,y+h);c.drawBitmap(art,null,dst,p);
 }
 void fit(Canvas c,String text,float x,float y,float width,float size,int color){
   p.setTypeface(font);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);
   float measured=p.measureText(text);if(measured>width)p.setTextSize(size*width/measured);
   if(y>getHeight()*.9f){p.setColor(0xfffdf6ff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawText(text,x,y,p);p.setStyle(Paint.Style.FILL);}
   p.setColor(color);c.drawText(text,x,y,p);
 }
 @Override protected void onDraw(Canvas c){
   super.onDraw(c);if(getWidth()<1||getHeight()<1)return;
   MapHudState h=supplier.get();lastPainted=h;if(h==null)return;
   float w=getWidth(),height=getHeight();
   if(!detailed){
     // The same illustrated cutout and independent ribbons as the town map.
     float d=height*.92f,x=d*.66f,tw=w-x-3,th=height*.41f,top=height*.12f,by=top+th-height*.06f,bh=height*.36f;
     ribbon(c,tokenRibbon,x,top,tw,th,0xfffff3d8);
     fit(c,h.tokenText(),x+tw*.55f,top+th*.55f,tw*.74f,th*.54f,0xff604675);
     ribbon(c,heartRibbon,x,by,tw,bh,0xfffae1ec);
     progress(c,x+tw*.22f,by+bh*.72f,x+tw*.87f,by+bh*.91f,h.values[0],COLORS[0],bh*.10f);
     fit(c,"好感 "+h.values[0]+"/100",x+tw*.53f,by+bh*.59f,tw*.62f,bh*.48f,0xff91406e);
     fit(c,"⌄",x+tw*.89f,by+bh*.61f,tw*.10f,bh*.55f,0xff91406e);
     if(head!=null&&head.getWidth()%4==0&&head.getHeight()%2==0){
       int sw=head.getWidth()/4,sh=head.getHeight()/2,k=Math.max(0,Math.min(7,h.expression));
       src.set(k%4*sw,k/4*sh,(k%4+1)*sw,(k/4+1)*sh);dst.set(0,0,d,d);
       p.setColor(0xffffffff);c.drawBitmap(head,src,dst,p);
     }
     fit(c,h.status,x+tw*.55f,height*.96f,tw*.86f,height*.17f,0xff68457e);
   }else{
     fill(c,2,3,w-2,height-1,10,0x4466537e);fill(c,2,0,w-2,height-4,10,0xfafff9ff);int cols=w>height*5.6f?4:2;int rows=8/cols;float d=height/(cols==4?86f:144f),m=8*d,row=(height-28*d)/rows,gap=6*d,half=(w-2*m-gap*(cols-1))/cols;
     label(c,h.tier+" · "+h.status,m,19*d,Math.min(16*d,height*.11f),INK);
     for(int i=0;i<8;i++){float l=m+(i%cols)*(half+gap),t=25*d+(i/cols)*row;
       progress(c,l,t,l+half,t+row-4*d,h.values[i],COLORS[i],8*d);
       label(c,MapHudState.LABELS[i]+"  "+h.values[i]+"/100",l+7*d,t+(row-4*d)*.69f,Math.min(15*d,(row-4*d)*.52f),INK);}
   }

 }
}
