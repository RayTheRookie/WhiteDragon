package android.widget;
import android.content.Context;
import android.view.*;
import android.graphics.*;
import java.awt.Dimension;
public class SeekBar extends View{
 private int max=100,progress=0;private boolean dragging;private OnSeekBarChangeListener listener;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 public interface OnSeekBarChangeListener{void onProgressChanged(SeekBar b,int n,boolean u);void onStartTrackingTouch(SeekBar b);void onStopTrackingTouch(SeekBar b);}
 public SeekBar(Context c){super(c);setFocusable(true);addKeyListener(new java.awt.event.KeyAdapter(){public void keyPressed(java.awt.event.KeyEvent e){if(e.getKeyCode()==37)change(progress-1,true);else if(e.getKeyCode()==39)change(progress+1,true);}});}
 public void setMax(int n){max=Math.max(0,n);progress=Math.min(progress,max);repaint();}
 public void setProgress(int n){change(n,false);}public int getProgress(){return progress;}
 private void change(int n,boolean u){int v=Math.min(max,Math.max(0,n));if(v!=progress){progress=v;repaint();if(listener!=null)listener.onProgressChanged(this,v,u);}}
 public void setProgressTintList(Object o){}public void setThumbTintList(Object o){}
 public void setOnSeekBarChangeListener(OnSeekBarChangeListener l){listener=l;}
 public Dimension measureFor(int w){return new Dimension(w,36);}
 public Dimension getPreferredSize(){return new Dimension(180,36);}
 private void adjust(float x){float left=13,right=Math.max(left+1,getWidth()-13);change(Math.round(max*Math.max(0,Math.min(1,(x-left)/(right-left)))),true);}
 @Override public boolean onTouchEvent(MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:requestFocusInWindow();dragging=true;if(listener!=null)listener.onStartTrackingTouch(this);adjust(e.getX());return true;case MotionEvent.ACTION_MOVE:if(dragging)adjust(e.getX());return true;case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:if(dragging){adjust(e.getX());dragging=false;if(listener!=null)listener.onStopTrackingTouch(this);}return true;default:return true;}}
 @Override protected void onDraw(Canvas c){float y=getHeight()/2f,l=13,r=Math.max(l+1,getWidth()-13),x=l+(max<=0?0:progress/(float)max)*(r-l);
  p.setColor(0xffded8e8);c.drawRoundRect(l,y-3,r,y+3,3,3,p);p.setColor(0xffa687d2);c.drawRoundRect(l,y-3,x,y+3,3,3,p);
  p.setColor(0x22735392);c.drawCircle(x,y+2,10,p);p.setColor(0xffd4c5e7);c.drawCircle(x,y,9,p);p.setColor(0xffffffff);c.drawCircle(x,y,7.6f,p);
 }
}
