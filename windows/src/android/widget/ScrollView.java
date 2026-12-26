package android.widget;
import android.content.Context;
import android.view.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
public class ScrollView extends ViewGroup {
    public static class LayoutParams extends ViewGroup.LayoutParams {public LayoutParams(int w,int h){super(w,h);}}
    final JScrollPane pane=new JScrollPane();
    View child; private boolean hidden=true;
    private double fraction,previousDelta;
    public ScrollView(Context c){
        super(c);pane.setOpaque(false);pane.getViewport().setOpaque(false);pane.setBorder(null);
        pane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
        pane.setWheelScrollingEnabled(false);
        pane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        add(pane);
        pane.addMouseWheelListener(e->{scrollWheel(e.getPreciseWheelRotation());e.consume();});
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN,0),"pageDown");
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP,0),"pageUp");
        getActionMap().put("pageDown",new AbstractAction(){public void actionPerformed(ActionEvent e){scrollWheel(Math.max(1,getHeight()/56.0));}});
        getActionMap().put("pageUp",new AbstractAction(){public void actionPerformed(ActionEvent e){scrollWheel(-Math.max(1,getHeight()/56.0));}});
    }
    private int maxY(){return Math.max(0,pane.getViewport().getViewSize().height-pane.getViewport().getExtentSize().height);}
    private void setY(int y){pane.getViewport().setViewPosition(new Point(0,Math.max(0,Math.min(maxY(),y))));}
    /** Keep themed opaque backgrounds consistent even on native repaint.
     * Window blitting is unsafe with our custom painted/animated scene children:
     * it can expose stale pixels while an animated frame or new page is dirty. */
    public void setMenuSurface(int argb){
        if(child==null)throw new IllegalStateException("missing menu content");
        Color fill=new Color(argb,true);
        child.setBackgroundColor(argb);child.setBackground(fill);child.setOpaque(true);
        setBackground(fill);pane.setBackground(fill);
        pane.getViewport().setBackground(fill);pane.getViewport().setOpaque(true);
        pane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
    }
    public void scrollWheel(double delta){
        // High resolution touchpads supply fractional notches. Never queue easing
        // behind the pointer or let an old timer undo a direction reversal.
        if(!Double.isFinite(delta)||delta==0)return;
        if(delta*previousDelta<0)fraction=0;
        previousDelta=delta;
        double raw=delta*78.0+fraction;
        int y=getScrollY(),limit=maxY();
        int next=(int)Math.max(0,Math.min(limit,y+Math.rint(raw)));
        fraction=raw-Math.rint(raw);
        if((next==0&&raw<0)||(next==limit&&raw>0))fraction=0;
        if(next!=y)setY(next);
    }
    public void setFillViewport(boolean b){}
    public void setVerticalScrollBarEnabled(boolean b){hidden=!b;pane.setVerticalScrollBarPolicy(b?ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED:ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);}
    @Override public void addView(View v,ViewGroup.LayoutParams p){child=v;v.setLayoutParams(p);pane.setViewportView(v);}
    @Override public void addView(View v){addView(v,new LayoutParams(-1,-2));}
    @Override public void doLayout(){
        int before=getScrollY();pane.setBounds(0,0,getWidth(),getHeight());pane.doLayout();
        if(child!=null){int w=Math.max(1,pane.getViewport().getExtentSize().width);var d=child.measureFor(w);int h=Math.max(getHeight(),d.height);if(!child.isPreferredSizeSet()||child.getWidth()!=w||child.getHeight()!=h)child.setPreferredSize(new Dimension(w,h));child.setSize(w,h);child.doLayout();pane.getViewport().setViewSize(new Dimension(w,h));setY(before);}
    }
    public int getScrollY(){return pane.getViewport().getViewPosition().y;}
    public void scrollTo(int x,int y){fraction=0;setY(y);}
    public void fullScroll(int g){doLayout();scrollTo(0,maxY());}
    public void smoothScrollTo(int x,int y){scrollTo(x,y);}
    public Dimension measureFor(int w){return new Dimension(w,child==null?40:Math.min(500,child.measureFor(w).height));}
    public void setSmoothScrollingEnabled(boolean z){}
}
