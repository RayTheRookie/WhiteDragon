package android.view;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.*;

/** Real isolated windows with synthetic focus notifications; never moves/clicks the user's mouse. */
public final class DesktopOutsideDismissTest {
    static void check(boolean b,String text){if(!b)throw new AssertionError(text);}
    static void edt(Runnable r)throws Exception{SwingUtilities.invokeAndWait(r);}
    static WindowManager wm=new WindowManager();
    static AtomicBoolean drag=new AtomicBoolean();
    static AtomicInteger closed=new AtomicInteger(),targetClicks=new AtomicInteger();
    static View v;
    static java.awt.Window peer,external,child;
    static WindowFocusListener listener;
    static WindowManager.LayoutParams params(){
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(180,150,1,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,0);
        // Offscreen, no activation of any test peer.
        p.x=-4000;p.y=-4000;return p;
    }
    static View create(){
        return new View(new android.content.Context()){
            @Override public Shape windowShape(int w,int h){return new RoundRectangle2D.Float(5,5,w-10,h-10,25,25);}
        };
    }
    static void open(){
        v=create();View current=v;
        wm.addDismissibleView(current,params(),drag::get,()->{closed.incrementAndGet();wm.removeView(current);});
        peer=SwingUtilities.getWindowAncestor(v);
        check(peer instanceof JDialog&&peer.isShowing()&&!(peer instanceof JWindow),"native modeless menu dialog");
        check(peer.getBounds().width==180&&peer.getBounds().height==150,"native menu geometry preserved");
        if(peer.getGraphicsConfiguration().getDevice().isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT))
            check(peer.getShape()!=null,"native rounded menu shape preserved");
        listener=null;for(WindowFocusListener l:peer.getWindowFocusListeners())if(l instanceof WindowManager.DismissOnOutside)listener=l;
        check(listener!=null,"dismiss listener installed by actual addView entry");
    }
    static void gained(){listener.windowGainedFocus(new WindowEvent(peer,WindowEvent.WINDOW_GAINED_FOCUS));}
    static void lost(java.awt.Window opposite){listener.windowLostFocus(new WindowEvent(peer,WindowEvent.WINDOW_LOST_FOCUS,opposite));}
    static void flush()throws Exception{edt(()->{});}
    public static void main(String[] args)throws Exception{
        check(!GraphicsEnvironment.isHeadless(),"requires real native peers");
        try{
            edt(()->{
                JFrame f=new JFrame();f.setUndecorated(true);f.setFocusableWindowState(false);f.setAutoRequestFocus(false);f.setBounds(-4300,-4000,180,150);
                JButton b=new JButton("independent target");b.addActionListener(e->targetClicks.incrementAndGet());f.add(b);f.setVisible(true);external=f;
                open();lost(external); // Before actual menu focus, opener/deactivation cannot dismiss.
            });flush();check(closed.get()==0,"unarmed opening focus loss ignored");
            edt(()->{gained();lost(peer);});flush();check(closed.get()==0,"inside focus preserved");
            edt(()->{
                JWindow w=new JWindow(peer);w.setFocusableWindowState(false);w.setAutoRequestFocus(false);w.setBounds(-4000,-4200,80,60);w.setVisible(true);child=w;lost(w);
            });flush();check(closed.get()==0,"owned dropdown preserved");
            edt(()->{child.dispose();JDialog d=new JDialog((Frame)null,false);d.setUndecorated(true);d.setFocusableWindowState(false);d.setAutoRequestFocus(false);d.setBounds(-4000,-4200,80,60);d.setVisible(true);child=d;lost(d);});
            flush();check(closed.get()==0,"local confirmation/dialog focus preserved");
            edt(()->{child.dispose();drag.set(true);lost(external);});flush();check(closed.get()==0,"inventory drag not closed");
            edt(()->{drag.set(false);peer.setEnabled(false);lost(external);});flush();check(closed.get()==0,"disabled peer ignored");
            edt(()->{peer.setEnabled(true);lost(external);lost(external);((JButton)((JFrame)external).getContentPane().getComponent(0)).doClick(0);});
            flush();check(closed.get()==1&&targetClicks.get()==1&&!peer.isShowing(),"outside target unaffected; one dismiss");
            edt(()->{open();gained();lost(external);wm.removeView(v);open();});flush();
            check(closed.get()==1&&peer.isShowing(),"stale callback cannot dismiss replacement menu");
            edt(()->{gained();lost(null);});flush();check(closed.get()==2&&!peer.isShowing(),"outside another process focus transfer");
            edt(()->{
                View game=create();wm.addView(game,params());java.awt.Window w=SwingUtilities.getWindowAncestor(game);
                check(w instanceof JWindow&&w.isShowing(),"non-menu peer unchanged");
                for(WindowFocusListener l:w.getWindowFocusListeners())check(!(l instanceof WindowManager.DismissOnOutside),"no dismiss on pet/game peer");
                wm.removeView(game);
            });
            System.out.println("DesktopOutsideDismissTest: native menu shape, focus, children, drag, disabled, target pass-through, stale/duplicate and non-menu peers passed.");
        }finally{edt(()->{if(v!=null)wm.removeView(v);if(child!=null)child.dispose();if(external!=null)external.dispose();});}
        System.exit(0);
    }
}
