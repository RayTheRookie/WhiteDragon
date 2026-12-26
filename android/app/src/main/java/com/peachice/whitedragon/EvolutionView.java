package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import android.view.MotionEvent;
/** Local, cancellable evolution cutscene. State is committed before animation. */
final class EvolutionView extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final long start=SystemClock.uptimeMillis();
    private final int oldTier,tier;
    private final Runnable finish;
    private final Rect src=new Rect();
    private final RectF dst=new RectF();
    private final Path path=new Path();
    private boolean done=false;
    EvolutionView(Context context,int oldTier,int tier,Runnable finish){
        super(context);this.oldTier=oldTier;this.tier=tier;this.finish=finish;
        setClickable(true);setContentDescription("小龙进化仪式，动画结束后点击完成");
    }
    private void color(int col){p.setShader(null);p.setColor(col);p.setStyle(Paint.Style.FILL);}
    private void text(Canvas c,String t,float x,float y,float size,int col){color(col);p.setTextSize(size);p.setTypeface(PetFonts.cute(getContext()));p.setTextAlign(Paint.Align.CENTER);c.drawText(t,x,y,p);}
    private void star(Canvas c,float x,float y,float r,float angle,int col){
        path.reset();for(int i=0;i<8;i++){float rr=i%2==0?r:r*.24f;double a=angle+i*Math.PI/4;float px=x+(float)Math.cos(a)*rr,py=y+(float)Math.sin(a)*rr;if(i==0)path.moveTo(px,py);else path.lineTo(px,py);}path.close();color(col);c.drawPath(path,p);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float t=Math.max(0,(SystemClock.uptimeMillis()-start)/1000f),q=Math.min(1,t/3.5f);
        c.save();c.scale(getWidth()/300f,getHeight()/360f);
        color(0xfffcf7ff);p.setShader(new LinearGradient(0,0,300,360,new int[]{0xfffaf3ff,0xffe9dafa,0xfffff2d7},null,Shader.TileMode.CLAMP));c.drawRoundRect(2,2,298,358,24,24,p);p.setShader(null);
        text(c,t<1.4f?"进化的力量正在汇聚…":"✦ 进化成功 ✦",150,46,20,0xff7850a6);
        float flash=(float)Math.exp(-Math.pow((t-1.65f)*3.1f,2));float pulse=.85f+.15f*(float)Math.sin(t*6);
        p.setShader(new RadialGradient(150,158,94*pulse,new int[]{0xfffffff4,0x99efc6ff,0x00e5c9ff},null,Shader.TileMode.CLAMP));c.drawCircle(150,158,105,p);p.setShader(null);
        for(int i=0;i<22;i++){double a=i*2*Math.PI/22+t*(.35+i%3*.16);float rad=(34+8*i%75)*(t<1.65f?1.2f-q*.7f:0.68f+q*.55f);
            star(c,150+(float)Math.cos(a)*rad,156+(float)Math.sin(a)*rad,3+i%4*2, t+i, i%2==0?0xfff4ca75:0xffc192ec);}
        Bitmap bitmap=PetView.coreBitmap();
        if(bitmap!=null){int cols=8,rows=3,cw=bitmap.getWidth()/cols,ch=bitmap.getHeight()/rows;int f=t<1.4f?0:((int)(t*5)%4);src.set(f*cw,0,(f+1)*cw,ch);float scale=(.94f+.06f*(float)Math.sin(t*5))*(1-flash*.18f);float w=134*scale,h=w*ch/cw;dst.set(150-w/2,163-h/2,150+w/2,163+h/2);color(Color.WHITE);c.drawBitmap(bitmap,src,dst,p);}
        else {color(0xfff8eeff);c.drawCircle(150,155,55,p);text(c,"龙",150,170,42,0xff7552aa);}
        if(flash>.04f){color(((int)(flash*210)<<24)|0x00ffffff);c.drawCircle(150,155,99,p);}
        text(c,t<1.6f?CareModel.TIER_NAMES[oldTier]:CareModel.TIER_NAMES[tier],150,254,27,tier==3?0xffad7c37:0xff8b56b4);
        text(c,t<1.6f?"积累知识与温暖":"新的成长旅程开始啦！",150,279,13,0xff8b729d);
        if(t>=3.5f){color(0xffa77ac8);c.drawRoundRect(68,306,232,344,12,12,p);text(c,"进入新等级",150,330,15,Color.WHITE);}
        else {color(0xffded0ec);c.drawRoundRect(60,318,240,325,4,4,p);color(0xff9c6bc0);c.drawRoundRect(60,318,60+180*q,325,4,4,p);postInvalidateOnAnimation();}
        c.restore();
    }
    @Override public boolean onTouchEvent(MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_UP&&SystemClock.uptimeMillis()-start>=3500&&!done){done=true;finish.run();}return true;}
}
