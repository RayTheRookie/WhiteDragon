package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Tiny original vector illustrations for the town directory. All coordinates are in a 64-unit tile. */
final class TownGlyph extends View {
    private final int id;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final RectF box=new RectF();
    private static final int WHITE=0xfffffff9,INK=0xff615277,GOLD=0xffe7b978,LAV=0xffa89ad9,
            BLUE=0xff8cbacb,PINK=0xffe7a8c0,GREEN=0xff97c4ae;
    private static final int[] BG={0xffffefdd,0xffffe8ee,0xffe0f1f7,0xffeae4fa,0xfff5e9d8,0xffe2f4f8,
            0xffffe9df,0xffe3f2dd,0xfff6e6d8,0xffeee4fa,0xffe5f3e9,0xffffe8eb,
            0xffffebf1,0xffe9e6fb,0xffe0f1e9,0xffe5eef8,0xffe8e8fa,0xfff3e9fb,0xffe7ebf4};
    TownGlyph(Context c,int id){super(c);this.id=Math.max(0,Math.min(BG.length-1,id));setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    private void fill(int color){p.setStyle(Paint.Style.FILL);p.setColor(color);}
    private void stroke(int color,float width){p.setStyle(Paint.Style.STROKE);p.setColor(color);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
    private void circle(Canvas c,float x,float y,float r,int color){fill(color);c.drawCircle(x,y,r,p);}
    private void outline(Canvas c,float x,float y,float r,int color,float w){stroke(color,w);c.drawCircle(x,y,r,p);}
    private void round(Canvas c,float l,float t,float r,float b,float rad,int col){fill(col);box.set(l,t,r,b);c.drawRoundRect(box,rad,rad,p);}
    private void rr(Canvas c,float l,float t,float r,float b,float rad,int col){round(c,l,t,r,b,rad,col);stroke(INK,1.2f);c.drawRoundRect(box,rad,rad,p);}
    private void line(Canvas c,float x,float y,float x2,float y2,int col,float w){stroke(col,w);c.drawLine(x,y,x2,y2,p);}
    private void oval(Canvas c,float l,float t,float r,float b,int col){fill(col);c.drawOval(l,t,r,b,p);}
    private void arc(Canvas c,float l,float t,float r,float b,float a,float sweep,int col,float w){stroke(col,w);c.drawArc(l,t,r,b,a,sweep,false,p);}
    private void polygon(Canvas c,int color,float... xy){path.reset();path.moveTo(xy[0],xy[1]);for(int j=2;j<xy.length;j+=2)path.lineTo(xy[j],xy[j+1]);path.close();fill(color);c.drawPath(path,p);}
    private void spark(Canvas c,float x,float y,float r,int col){polygon(c,col,x,y-r,x+r*.24f,y-r*.24f,x+r,y,x+r*.24f,y+r*.24f,x,y+r,x-r*.24f,y+r*.24f,x-r,y,x-r*.24f,y-r*.24f);}
    private void heart(Canvas c,float x,float y,float r,int col){path.reset();path.moveTo(x,y+r);path.cubicTo(x-r*2,y-r*.5f,x-r,y-r*1.6f,x,y-r*.6f);path.cubicTo(x+r,y-r*1.6f,x+r*2,y-r*.5f,x,y+r);path.close();fill(col);c.drawPath(path,p);}
    private void face(Canvas c,float x,float y,float r,int col){
        polygon(c,LAV,x-r*.8f,y-r*.6f,x-r*1.12f,y-r*1.4f,x-r*.25f,y-r*.87f);
        polygon(c,LAV,x+r*.8f,y-r*.6f,x+r*1.12f,y-r*1.4f,x+r*.25f,y-r*.87f);
        circle(c,x,y,r,col);outline(c,x,y,r,INK,1);
        circle(c,x-r*.35f,y-r*.05f,r*.11f,INK);circle(c,x+r*.35f,y-r*.05f,r*.11f,INK);
        oval(c,x-r*.7f,y+r*.14f,x-r*.35f,y+r*.27f,PINK);oval(c,x+r*.35f,y+r*.14f,x+r*.7f,y+r*.27f,PINK);
        arc(c,x-r*.17f,y+r*.08f,x+r*.17f,y+r*.33f,4,172,INK,1);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float s=Math.min(getWidth(),getHeight())/64f;if(s<=0)return;
        c.save();c.translate((getWidth()-64*s)/2,(getHeight()-64*s)/2);c.scale(s,s);
        round(c,1,2,63,63,19,0x14615277);round(c,1,1,63,61,19,BG[id]);
        oval(c,9,48,55,55,0x14615277);spark(c,52,12,3.5f,WHITE);circle(c,11,15,1.4f,WHITE);
        switch(id){
        case 0: // basketball
            circle(c,31,32,19,0xffefa66e);outline(c,31,32,19,INK,1.4f);
            line(c,17,18,45,46,INK,1.6f);line(c,17,45,44,18,INK,1.6f);
            arc(c,10,16,31,49,-65,130,INK,1.4f);arc(c,31,16,52,49,115,130,INK,1.4f);
            arc(c,17,17,43,43,201,50,0xffffd7a9,2.5f);break;
        case 1: // jumping rope
            path.reset();path.moveTo(14,38);path.cubicTo(10,8,53,8,49,38);stroke(0xffc88da9,3);c.drawPath(path,p);
            c.save();c.rotate(18,14,42);rr(c,10,34,18,51,4,LAV);c.restore();
            c.save();c.rotate(-18,49,42);rr(c,45,34,53,51,4,LAV);c.restore();
            face(c,32,33,11,WHITE);break;
        case 2: // table puck
            rr(c,10,17,54,49,10,WHITE);line(c,32,19,32,47,BLUE,1.4f);outline(c,32,33,8,BLUE,1.2f);
            circle(c,22,35,8,LAV);circle(c,22,33,4,WHITE);circle(c,43,27,8,PINK);circle(c,43,25,4,WHITE);circle(c,33,40,3,INK);break;
        case 3: // flying dragon
            polygon(c,LAV,31,34,9,15,11,36,25,45);polygon(c,LAV,33,34,55,15,53,36,39,45);
            line(c,10,16,23,35,INK,1);line(c,55,16,41,35,INK,1);face(c,32,32,14,WHITE);
            spark(c,12,48,4,GOLD);spark(c,53,46,4,GOLD);break;
        case 4: // gomoku
            rr(c,13,14,51,51,5,0xffe4c59d);for(int j=0;j<5;j++){line(c,18+j*7,19,18+j*7,46,0xffb58c68,.9f);line(c,18,19+j*7,46,19+j*7,0xffb58c68,.9f);}
            circle(c,25,26,5.5f,INK);circle(c,32,33,5.5f,WHITE);outline(c,32,33,5.5f,INK,.8f);circle(c,39,40,5.5f,INK);circle(c,39,26,5.5f,WHITE);outline(c,39,26,5.5f,INK,.8f);break;
        case 5: // ski
            polygon(c,WHITE,7,47,27,17,37,30,49,15,57,47);polygon(c,BLUE,7,47,27,17,24,36,36,47);
            c.save();c.rotate(-25,32,34);rr(c,25,19,31,51,3,PINK);rr(c,35,19,41,51,3,LAV);c.restore();spark(c,15,19,3,WHITE);break;
        case 6: // slingshot
            line(c,32,49,32,30,INK,6);line(c,32,32,18,17,INK,6);line(c,32,32,46,17,INK,6);
            line(c,18,17,31,27,GOLD,2.4f);line(c,31,27,46,17,GOLD,2.4f);face(c,31,26,8,WHITE);break;
        case 7: // platform
            rr(c,10,43,54,50,3,GREEN);rr(c,36,29,53,36,3,GOLD);rr(c,11,20,25,27,3,GOLD);circle(c,45,18,5,GOLD);outline(c,45,18,5,INK,1);
            face(c,30,34,9,WHITE);break;
        case 8: // jump
            rr(c,10,45,29,51,4,BLUE);rr(c,38,35,55,41,4,GREEN);path.reset();path.moveTo(20,41);path.quadTo(31,1,47,30);stroke(0xffc795bd,1.5f);c.drawPath(path,p);face(c,31,23,10,WHITE);break;
        case 9: // merging dragons
            face(c,32,36,17,WHITE);face(c,15,21,7,0xfff9d1df);face(c,49,20,7,0xffc9e5d6);spark(c,49,40,4,GOLD);break;
        case 10: // match three
            for(int y=0;y<3;y++)for(int x=0;x<3;x++){int j=(x+y*2)%3;float cx=19+x*13,cy=19+y*13;
                round(c,cx-6,cy-6,cx+6,cy+6,3,WHITE);if(j==0)heart(c,cx,cy,4,PINK);else if(j==1)spark(c,cx,cy,5f,GOLD);else circle(c,cx,cy,4,LAV);}
            break;
        case 11: // stacked tiles
            rr(c,14,14,36,36,4,WHITE);rr(c,28,20,50,42,4,0xfffff3cf);round(c,13,40,52,50,4,LAV);face(c,39,31,7,WHITE);circle(c,20,45,3,PINK);circle(c,28,45,3,GOLD);circle(c,36,45,3,GREEN);break;
        case 12: // head pat
            face(c,32,38,14,WHITE);oval(c,23,8,42,24,0xffffdcbf);circle(c,23,19,5,0xffffdcbf);heart(c,44,17,5,PINK);break;
        case 13: // study
            rr(c,10,19,54,48,4,WHITE);line(c,32,22,32,46,LAV,1.8f);line(c,16,27,26,27,BLUE,1.5f);line(c,16,33,26,33,BLUE,1.5f);
            line(c,38,27,48,27,BLUE,1.5f);line(c,38,33,48,33,BLUE,1.5f);spark(c,38,13,5,GOLD);break;
        case 14: // walking
            c.save();c.rotate(-20,24,28);oval(c,17,14,30,39,GREEN);circle(c,19,15,3,GREEN);circle(c,27,13,3,GREEN);c.restore();
            c.save();c.rotate(20,42,39);oval(c,35,26,49,51,BLUE);circle(c,37,27,3,BLUE);circle(c,45,25,3,BLUE);c.restore();break;
        case 15: // gym
            c.save();c.rotate(-24,32,32);rr(c,12,23,21,41,4,LAV);rr(c,20,27,28,37,3,BLUE);rr(c,28,29,37,35,2,INK);rr(c,37,27,45,37,3,BLUE);rr(c,44,23,53,41,4,LAV);c.restore();break;
        case 16: // sleep
            circle(c,32,32,18,0xffe5c58e);circle(c,40,25,16,BG[id]);spark(c,45,19,5,GOLD);spark(c,48,38,4,WHITE);spark(c,23,15,3,WHITE);break;
        case 17: // hidden peek
            face(c,34,30,16,WHITE);rr(c,10,37,54,51,4,LAV);oval(c,18,32,28,42,WHITE);oval(c,39,32,49,42,WHITE);break;
        default: // settings
            for(int y=0;y<3;y++){float yy=21+y*12;line(c,15,yy,49,yy,INK,2.7f);circle(c,new float[]{25,40,30}[y],yy,5.5f,y==0?LAV:y==1?BLUE:PINK);outline(c,new float[]{25,40,30}[y],yy,5.5f,INK,1);}
            break;
        }
        c.restore();
    }
}
