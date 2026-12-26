package android.widget;
import android.content.Context;
import android.view.*;
import android.graphics.*;
import java.awt.Dimension;
public class Switch extends View{
 private final TextView label;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private boolean checked;private OnCheckedChangeListener listener;private String text="";
 public interface OnCheckedChangeListener{void onCheckedChanged(Switch v,boolean b);}
 public Switch(Context c){super(c);label=new TextView(c);label.setTextSize(14);label.setTextColor(0xff52465d);String fam=System.getProperty("os.name","").startsWith("Windows")?"Microsoft YaHei UI":"Noto Sans CJK SC";label.setTypeface(Typeface.create(fam,Typeface.NORMAL));add(label);setOnClickListener(v->{setChecked(!checked);if(listener!=null)listener.onCheckedChanged(this,checked);});setFocusable(true);}
 public void setText(String s){text=s==null?"":s;label.setText(text);revalidate();repaint();}
 public void setTextColor(int c){label.setTextColor(c);}
 public void setChecked(boolean b){checked=b;repaint();}
 public boolean isChecked(){return checked;}
 public void setOnCheckedChangeListener(OnCheckedChangeListener l){listener=l;}
 public Dimension getPreferredSize(){return new Dimension(text.isEmpty()?54:label.getPreferredSize().width+64,35);}
 public Dimension measureFor(int w){return new Dimension(w,Math.max(35,text.isEmpty()?35:label.measureFor(Math.max(1,w-62)).height+8));}
 public void doLayout(){label.setBounds(2,0,Math.max(0,getWidth()-62),getHeight());label.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);}
 @Override protected void onDraw(Canvas c){float h=23,w=43,r=getWidth()-5,y=getHeight()/2f,l=r-w; p.setColor(checked?0xff9b7cc7:0xffcfcad7);c.drawRoundRect(l,y-h/2,r,y+h/2,12,12,p);p.setColor(0x26625371);c.drawCircle(checked?r-11:l+11,y+1,9.5f,p);p.setColor(0xffffffff);c.drawCircle(checked?r-11:l+11,y,9,p);}
}
