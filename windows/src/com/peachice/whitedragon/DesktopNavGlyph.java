package com.peachice.whitedragon;
import android.content.Context;import android.graphics.*;import android.view.View;
final class DesktopNavGlyph extends View {
 private final int kind;private int hue;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final Path path=new Path();
 DesktopNavGlyph(Context c,int kind,int hue){super(c);this.kind=kind;this.hue=hue;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
 void setHue(int hue){this.hue=hue;repaint();}
 private void line(Canvas c,float a,float b,float d,float e){c.drawLine(a,b,d,e,p);}
 private void rect(Canvas c,float a,float b,float d,float e,float r){c.drawRoundRect(a,b,d,e,r,r,p);}
 private void poly(Canvas c,float... xy){path.reset();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);c.drawPath(path,p);}
 @Override protected void onDraw(Canvas c){float side=Math.min(getWidth(),getHeight());c.save();c.translate((getWidth()-side)/2,(getHeight()-side)/2);c.scale(side/24,side/24);p.setColor(hue);p.setStrokeWidth(1.65f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
 switch(kind){
 case 0:poly(c,3,5,9,3,15,6,21,4,21,19,15,21,9,18,3,20,3,5);line(c,9,3,9,18);line(c,15,6,15,21);break;
 case 11:poly(c,3,11,12,3,21,11);poly(c,6,10,6,20,10,20,10,14,14,14,14,20,18,20,18,10);break;
 case 1:rect(c,4,7,20,21,3);c.drawArc(8,2,16,11,180,180,false,p);break;
 case 2:rect(c,5,6,19,21,4);c.drawArc(8,2,16,8,180,180,false,p);rect(c,8,13,16,18,2);break;
 case 3:rect(c,3,7,21,18,5);line(c,8,10,8,15);line(c,5.5f,12.5f,10.5f,12.5f);c.drawCircle(16,11,1,p);c.drawCircle(18,14,1,p);break;
 case 4:path.reset();path.moveTo(12,20);path.cubicTo(1,12,2,4,8,4);path.quadTo(11,4,12,8);path.quadTo(14,3,18,4);path.cubicTo(24,7,21,14,12,20);path.close();c.drawPath(path,p);break;
 case 5:poly(c,5,19,14,10,14,5,19,3,17,8,21,10,17,14,12,14,7,21,5,19);break;
 case 6:poly(c,3,8,12,3,21,8,3,8);for(int x=6;x<=18;x+=6)line(c,x,10,x,18);line(c,3,20,21,20);break;
 case 8:rect(c,3,5,21,19,3);line(c,8,5,8,19);c.drawCircle(15,12,3,p);break;
 case 9:rect(c,4,4,20,20,4);c.drawCircle(8,8,1,p);c.drawCircle(12,12,1,p);c.drawCircle(16,16,1,p);break;
 case 10:poly(c,3,8,12,3,21,8,3,8);line(c,5,10,19,10);line(c,8,11,8,20);line(c,16,11,16,20);line(c,3,20,21,20);break;
 default:c.drawCircle(12,12,6,p);c.drawCircle(12,12,2.3f,p);for(int i=0;i<8;i++){double a=i*Math.PI/4;line(c,12+(float)Math.cos(a)*7,12+(float)Math.sin(a)*7,12+(float)Math.cos(a)*9.5f,12+(float)Math.sin(a)*9.5f);}break;
 }c.restore();}
}
