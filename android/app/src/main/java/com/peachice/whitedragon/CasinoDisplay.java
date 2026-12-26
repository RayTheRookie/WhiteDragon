package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Purely cosmetic, time-limited table animation. The model commits its outcome
 * and wallet before this view starts; drawing cannot reroll or alter any payout. */
final class CasinoDisplay extends View{
    static final int[] ORDER={0,32,15,19,4,21,2,25,17,34,6,27,13,36,11,30,8,23,10,5,24,16,33,1,20,14,31,9,22,18,29,7,28,12,35,3,26};
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final Path path=new Path();
    final int kind;final int[] result;final long start;final Typeface font;final CasinoArt art;
    final boolean animate;
    CasinoDisplay(Context c,int kind,int[] results,boolean animate){this(c,new CasinoArt(c),kind,results,animate);}
    CasinoDisplay(Context c,CasinoArt art,int kind,int[] results,boolean animate){
        super(c);this.art=art;this.kind=kind;this.result=results==null?null:results.clone();this.animate=animate&&results!=null;
        start=SystemClock.uptimeMillis();font=PetFonts.cute(c);art.watch(this);setContentDescription("已结算的游戏结果展示，动画不改变随机结果");
    }
    void color(int col){paint.setColor(col);paint.setStyle(Paint.Style.FILL);}
    void rr(Canvas c,float l,float t,float r,float b,float rad,int col){color(col);c.drawRoundRect(l,t,r,b,rad,rad,paint);}
    void circle(Canvas c,float x,float y,float r,int col){color(col);c.drawCircle(x,y,r,paint);}
    void line(Canvas c,float x,float y,float xx,float yy,int col,float width){color(col);paint.setStrokeWidth(width);paint.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,xx,yy,paint);}
    void txt(Canvas c,String s,float x,float y,float size,int col){color(col);paint.setTypeface(font);paint.setTextSize(size);paint.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,paint);}
    void polygon(Canvas c,int col,float... xy){
        path.reset();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);path.close();color(col);c.drawPath(path,paint);
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();if(w<1||h<1)return;
        float time=animate?Math.min(1,(SystemClock.uptimeMillis()-start)/850f):1,ease=1-(1-time)*(1-time)*(1-time);
        rr(c,0,0,w,h,Math.min(w,h)*.08f,0xfff2eafa);
        float scale=Math.min(w/300f,h/(kind==2?94f:174f)),cx=w/2,cy=h/2;
        c.save();c.translate(cx,cy);c.scale(scale,scale);
        if(kind==1)wheel(c,ease);else if(kind==2)dice(c,time);else slots(c,time);
        c.restore();
        if(time<1)postInvalidateOnAnimation();
    }
    private void ringSector(Canvas c,float inner,float outer,float start,float sweep,int color){
        // An annular path covers the decorative (non-authoritative) pocket art.
        // Actual pocket count, numbers and colors come ONLY from ORDER/RED.
        path.reset();
        for(int i=0;i<=4;i++){
            double a=Math.toRadians(start+sweep*i/4f);float x=outer*(float)Math.cos(a),y=outer*(float)Math.sin(a);
            if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
        }
        for(int i=4;i>=0;i--){
            double a=Math.toRadians(start+sweep*i/4f);path.lineTo(inner*(float)Math.cos(a),inner*(float)Math.sin(a));
        }
        path.close();color(color);c.drawPath(path,paint);
    }
    void wheel(Canvas c,float t){
        c.save();c.translate(-28,0);
        boolean ornament=art.draw(c,CasinoArt.WHEEL,-84,-84,84,84);
        if(!ornament){circle(c,0,0,83,0xffd4b57d);circle(c,0,0,80,0xffa67772);}
        float seg=360f/37;int target=0;
        if(result!=null)for(int i=0;i<ORDER.length;i++)if(ORDER[i]==result[0]){target=i;break;}
        float finalAngle=-90-(target+.5f)*seg;
        float rotation=result==null?0:finalAngle-360*3*(1-t);
        float inner=ornament?25f:34f,outer=ornament?67f:77f,numberRadius=ornament?56f:65f;
        for(int i=0;i<ORDER.length;i++){
            int num=ORDER[i];float angle=i*seg+rotation;
            int hue=num==0?0xff418f70:CasinoModel.red(num)?0xffa64460:0xff49344e;
            ringSector(c,inner,outer,angle,seg,hue);
            double startRadians=Math.toRadians(angle),theta=Math.toRadians(angle+seg/2);
            line(c,inner*(float)Math.cos(startRadians),inner*(float)Math.sin(startRadians),
                      outer*(float)Math.cos(startRadians),outer*(float)Math.sin(startRadians),0xffe6c48d,.5f);
            txt(c,""+num,numberRadius*(float)Math.cos(theta),numberRadius*(float)Math.sin(theta)+2.1f,6.2f,0xfffffaf0);
        }
        color(0xffe4bf88);paint.setStrokeWidth(1.2f);paint.setStyle(Paint.Style.STROKE);
        c.drawCircle(0,0,inner,paint);c.drawCircle(0,0,outer,paint);paint.setStyle(Paint.Style.FILL);
        if(!ornament){circle(c,0,0,32,0xffdfbd85);circle(c,0,0,29,0xffe7d6f1);circle(c,0,0,12,0xffbc96ce);circle(c,0,0,7,0xffffedd0);}
        // Ball stops at the actual selected pocket; no outcome calculation here.
        if(result!=null){circle(c,1.1f,-outer+2.5f,4.7f,0xff6b4c62);circle(c,0,-outer+3.5f,4,0xfffffff3);}
        polygon(c,0xfffef3d4,-7,-85,7,-85,0,-75);
        c.restore();
        rr(c,70,-34,135,34,12,0xfffff8e9);
        txt(c,"落点",102,-16,12,0xff8f6e94);
        String value=result==null?"—":""+result[0];
        int hue=result==null?0xff6e527f:result[0]==0?0xff418f70:CasinoModel.red(result[0])?0xffb35871:0xff49344e;
        txt(c,value,102,12,24,hue);
        if(result!=null)txt(c,result[0]==0?"绿":CasinoModel.red(result[0])?"红":"黑",102,26,10,hue);
    }
    void dice(Canvas c,float t){
        for(int i=0;i<3;i++){
            float x=(i-1)*91,y=0;
            int value=result==null?i+1:t>=1?result[i]:1+((int)(t*29)+i*2)%6;
            float roll=t>=1?0:(float)Math.sin(t*Math.PI*8+i)*16*(1-t);
            c.save();c.rotate(roll,x,y);
            if(!art.draw(c,CasinoArt.DIE,x-37,y-37,x+37,y+37)){
                rr(c,x-33,y-31,x+33,y+36,9,0xffcfbeda);rr(c,x-33,y-35,x+33,y+31,9,0xffffffff);
            }
            if(value%2==1)circle(c,x,y-2,4,0xff8762b3);
            if(value>=2){circle(c,x-17,y-19,4,0xff8762b3);circle(c,x+17,y+15,4,0xff8762b3);}
            if(value>=4){circle(c,x+17,y-19,4,0xff8762b3);circle(c,x-17,y+15,4,0xff8762b3);}
            if(value==6){circle(c,x-17,y-2,4,0xff8762b3);circle(c,x+17,y-2,4,0xff8762b3);}
            c.restore();
        }
    }
    void slots(Canvas c,float t){
        boolean generated=art.draw(c,CasinoArt.MACHINE,-112,-87,112,87);
        if(!generated){rr(c,-144,-43,144,43,15,0xffb48ec8);rr(c,-139,-39,139,39,12,0xffece2f4);}
        for(int i=0;i<3;i++){
            float x=generated?(i-1)*58:(i-1)*93;
            if(!generated)rr(c,x-42,-32,x+42,32,8,0xffffffff);
            float stop=.65f+.13f*i;
            int symbol=result==null?i:t>=stop?result[i]:((int)(t*45)+i)%6;
            drawSymbol(c,x,generated?3:-4,symbol);
            txt(c,CasinoModel.SYMBOLS[symbol],x,generated?28:26,9.5f,0xff6e557f);
        }
        if(!generated){line(c,-143,0,-134,0,0xffde7a9c,3);line(c,134,0,143,0,0xffde7a9c,3);}
    }
    void drawSymbol(Canvas c,float x,float y,int n){
        if(art.draw(c,CasinoArt.CHERRY+n,x-18,y-18,x+18,y+18))return;
        if(n==0){line(c,x-8,y-10,x-12,y+1,0xff648d67,2);line(c,x-8,y-10,x+9,y+1,0xff648d67,2);circle(c,x-12,y+4,8,0xffd36180);circle(c,x+9,y+4,8,0xffca4c71);circle(c,x-15,y+1,2,0xffffd4df);}
        else if(n==1){color(0xffedcd73);c.drawOval(x-18,y-9,x+18,y+9,paint);circle(c,x-17,y,3,0xffedcd73);circle(c,x+17,y,3,0xffedcd73);line(c,x-8,y-4,x+6,y-4,0xfffce8a3,2);}
        else if(n==2){color(0xffd5ae66);c.drawArc(x-13,y-13,x+13,y+16,180,180,true,paint);rr(c,x-14,y-1,x+14,y+8,4,0xffd5ae66);circle(c,x,y+9,3,0xffba8658);}
        else if(n==3){float[] points=new float[20];for(int i=0;i<10;i++){double a=i*Math.PI/5-Math.PI/2;float r=i%2==0?18:8;points[i*2]=x+r*(float)Math.cos(a);points[i*2+1]=y+r*(float)Math.sin(a);}polygon(c,0xffe6bb6f,points);}
        else if(n==4){polygon(c,0xff8fcbe0,x-17,y-5,x-9,y-13,x+9,y-13,x+17,y-5,x,y+15);line(c,x-17,y-5,x+17,y-5,0xffd5f4fc,2);line(c,x,y+15,x-6,y-5,0xffd5f4fc,2);line(c,x,y+15,x+6,y-5,0xffd5f4fc,2);}
        else txt(c,"7",x,y+13,38,0xffbd79c6);
    }
}
