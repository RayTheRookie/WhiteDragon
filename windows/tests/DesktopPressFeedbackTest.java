package com.peachice.whitedragon;

import android.content.Context;
import android.view.View;
import android.widget.*;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;

/** Real mouse event tests: entire click owner scales, not image/caption;
 * action remains synchronous and exactly once, release/cancel restores. */
public final class DesktopPressFeedbackTest {
    static void check(boolean v,String why){if(!v)throw new AssertionError(why);}
    static MouseEvent event(View v,int type,int x,int y,int button,int mods){
        return new MouseEvent(v,type,System.currentTimeMillis(),mods,x,y,1,false,button);
    }
    static void press(View v,int button){MouseEvent e=event(v,MouseEvent.MOUSE_PRESSED,v.getWidth()/2,v.getHeight()/2,button,button==1?MouseEvent.BUTTON1_DOWN_MASK:MouseEvent.BUTTON3_DOWN_MASK);for(MouseListener l:v.getMouseListeners())l.mousePressed(e);}
    static void release(View v,int button,int x,int y){MouseEvent e=event(v,MouseEvent.MOUSE_RELEASED,x,y,button,0);for(MouseListener l:v.getMouseListeners())l.mouseReleased(e);}
    static void release(View v){release(v,1,v.getWidth()/2,v.getHeight()/2);}
    static void queuedNavigation()throws Exception{
        final View[] view={null};final JWindow[] nativeWindow={null};
        AtomicLong releaseAt=new AtomicLong(),callbackAt=new AtomicLong();
        AtomicInteger calls=new AtomicInteger();CountDownLatch released=new CountDownLatch(1),done=new CountDownLatch(1);
        final Throwable[] failure={null};
        try{
            SwingUtilities.invokeAndWait(()->{
                Context c=new Context();
                Button nav=GraphicsEnvironment.isHeadless()?new Button(c){@Override public boolean isShowing(){return true;}}:new Button(c);
                view[0]=nav;nav.setText("前往");nav.setPressNavigation(true);
                nav.setOnClickListener(v->{calls.incrementAndGet();callbackAt.set(System.nanoTime());done.countDown();});
                nav.addMouseListener(new MouseAdapter(){public void mouseReleased(MouseEvent e){
                    try{releaseAt.set(System.nanoTime());check(calls.get()==0&&nav.pressFeedbackScale()<.96f,"queued fast tap must hold pressed before navigation");}
                    catch(Throwable t){failure[0]=t;}finally{released.countDown();}
                }});
                nav.setSize(125,45);
                if(!GraphicsEnvironment.isHeadless()){
                    JWindow w=new JWindow();nativeWindow[0]=w;w.setContentPane(nav);w.setSize(125,45);w.setLocation(10,10);w.setVisible(true);
                }
            });
            View v=view[0];long now=System.currentTimeMillis();
            var q=Toolkit.getDefaultToolkit().getSystemEventQueue();
            q.postEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,now,MouseEvent.BUTTON1_DOWN_MASK,45,20,55,30,1,false,MouseEvent.BUTTON1));
            q.postEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,now+1,0,45,20,55,30,1,false,MouseEvent.BUTTON1));
            check(released.await(2,TimeUnit.SECONDS),"queued release not dispatched");
            if(failure[0]!=null)throw new AssertionError(failure[0]);
            check(done.await(2,TimeUnit.SECONDS)&&calls.get()==1,"deferred action incorrect");
            check(callbackAt.get()-releaseAt.get()>=40_000_000L,"navigation feedback visible hold shorter than 40ms");
        }finally{SwingUtilities.invokeAndWait(()->{if(nativeWindow[0]!=null)nativeWindow[0].dispose();});}
    }
    public static void main(String[] args)throws Exception{
        final Throwable[] error={null};final View[] kept={null};
        SwingUtilities.invokeAndWait(()->{try{
            Context c=new Context();AtomicInteger calls=new AtomicInteger();
            DistrictArtCard card=new DistrictArtCard(c,new DistrictModeArt(c).temple(0),"仪式","说明",true,1f);
            card.setSize(230,card.measureFor(230).height);card.doLayout();card.setOnClickListener(v->calls.incrementAndGet());
            press(card.picture,1);check(card.pressFeedbackScale()<.96f&&card.picture.pressFeedbackScale()==1f,"full ancestor art-card scales");
            check(calls.get()==0,"action before release");
            release(card.picture);check(calls.get()==1,"picture click exactly once");
            press(card.titleLabel,1);check(card.pressFeedbackScale()<.96f&&card.titleLabel.pressFeedbackScale()==1f,"caption forwards feedback");
            release(card.titleLabel);check(calls.get()==2,"caption click exactly once");
            press(card.picture,3);check(card.pressFeedbackScale()>=.94f,"right press does not lower scale");
            release(card.picture,3,20,20);check(calls.get()==2,"right click cannot activate");
            Button direct=new Button(c);direct.setSize(130,45);direct.setOnClickListener(v->calls.incrementAndGet());
            press(direct,1);check(direct.pressFeedbackScale()<.96f,"direct button scales");release(direct);check(calls.get()==3,"direct button action");
            direct.setEnabled(false);press(direct,1);check(direct.pressFeedbackScale()==1f,"disabled button not animated");release(direct);check(calls.get()==3,"disabled action prevented");
            direct.setEnabled(true);press(direct,1);MouseEvent outside=event(direct,MouseEvent.MOUSE_DRAGGED,200,90,0,MouseEvent.BUTTON1_DOWN_MASK);
            for(MouseMotionListener l:direct.getMouseMotionListeners())l.mouseDragged(outside);
            release(direct,1,200,90);check(calls.get()==3,"outside drag cannot activate");kept[0]=direct;
            Switch sw=new Switch(c);sw.setSize(160,42);sw.doLayout();press(sw,1);check(sw.pressFeedbackScale()<.96f,"switch feedback");release(sw);check(sw.isChecked(),"switch action preserved");
            View dragSurface=new View(c);dragSurface.setSize(100,100);dragSurface.setOnClickListener(v->calls.incrementAndGet());dragSurface.setPressFeedbackEnabled(false);press(dragSurface,1);check(dragSurface.pressFeedbackScale()==1f,"drag surface opt out preserved");release(dragSurface);
            check(calls.get()==4,"opt-out action unchanged");
            Context c2=new Context();DesktopShell shell=new DesktopShell(c2,18);shell.setSize(800,600);
            LinearLayout surface=new LinearLayout(c2);surface.setStableSurface(true);shell.addView(surface);surface.setSize(760,560);
            AtomicInteger navCalls=new AtomicInteger();
            for(int kind=0;kind<4;kind++){
                DesktopWindowControl control=new DesktopWindowControl(c2,kind,"window control",navCalls::incrementAndGet);
                surface.addView(control);control.setSize(38,38);
                press(control,1);check(control.pressFeedbackScale()==1f&&surface.pressFeedbackScale()==1f&&shell.pressFeedbackScale()==1f,"chrome and shell must never scale");
                release(control);
                check(navCalls.get()==kind+1,"immediate chrome action");
            }
        }catch(Throwable t){error[0]=t;t.printStackTrace();}});
        Thread.sleep(180);
        SwingUtilities.invokeAndWait(()->{try{check(kept[0]!=null&&kept[0].pressFeedbackScale()==1f,"cancelled/released animation fully restored");}catch(Throwable e){error[0]=e;e.printStackTrace();}});
        if(error[0]==null)try{queuedNavigation();}catch(Throwable e){error[0]=e;e.printStackTrace();}
        if(error[0]==null)System.out.println("PASS: queued 55ms visible navigation hold, nested illustration/caption, direct button, switch, disabled/right-click/drag cancellation, opt-out and monotonic release.");
        System.exit(error[0]==null?0:1);
    }
}
