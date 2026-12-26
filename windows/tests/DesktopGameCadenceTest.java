package com.peachice.whitedragon;
import android.view.View;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.event.MouseEvent;
import java.util.*;
import javax.swing.*;
/** Real GameView rendering and Swing timer scheduling with an offscreen repaint manager.
 * Run headless with a separate LOCALAPPDATA path, never against a real save.
 */
public final class DesktopGameCadenceTest {
 static final class Probe extends RepaintManager{
  View target;BufferedImage frame;boolean queued;long last,pendingInput;
  final ArrayList<Long> intervals=new ArrayList<>(),latencies=new ArrayList<>();
  void attach(View v){target=v;frame=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);}
  @Override public void addDirtyRegion(JComponent c,int x,int y,int w,int h){
   if(c!=target){super.addDirtyRegion(c,x,y,w,h);return;}
   if(queued)return;queued=true;SwingUtilities.invokeLater(()->{
    queued=false;if(target==null)return;
    long now=System.nanoTime();if(last!=0)intervals.add(now-last);last=now;
    if(pendingInput!=0){latencies.add(now-pendingInput);pendingInput=0;}
    Graphics2D g=frame.createGraphics();try{target.paint(g);}finally{g.dispose();}
   });
  }
 }
 static void run()throws Exception{
  PetService svc=new PetService();svc.onCreate();svc.onStartCommand(new android.content.Intent(svc,PetService.class),0,0);
  CareModel care=(CareModel)DesktopGameLatencyTest.field(svc,"care");care.tier=3;care.fullness=100;care.energy=100;
  DesktopGameLatencyTest.call(svc,"startGame",new Class[]{int.class},2);
  View v=(View)DesktopGameLatencyTest.field(svc,"game");
  DesktopGameLatencyTest.call(v,"onSizeChanged",new Class[]{int.class,int.class,int.class,int.class},v.getWidth(),v.getHeight(),0,0);
  Probe probe=new Probe();probe.attach(v);RepaintManager.setCurrentManager(probe);
  DesktopGameLatencyTest.click(v,180,386);
  new javax.swing.Timer(160,e->{
   probe.pendingInput=System.nanoTime();
   int x=(int)(v.getWidth()*(.2+(System.nanoTime()%7)*.1)),y=(int)(v.getHeight()*.73);
   v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_DRAGGED,System.currentTimeMillis(),MouseEvent.BUTTON1_DOWN_MASK,x,y,1,false,MouseEvent.NOBUTTON));
  }).start();
  javax.swing.Timer end=new javax.swing.Timer(2700,e->{
   long[] periods=probe.intervals.stream().skip(5).mapToLong(Long::longValue).toArray();
   long[] inputs=probe.latencies.stream().mapToLong(Long::longValue).toArray();
   if(periods.length<30||inputs.length<5){System.err.println("insufficient observations");System.exit(1);}System.out.printf(Locale.ROOT,"actual-game scheduled frames=%d median interval=%.2fms p95=%.2fms; event-to-paint p95=%.2fms (n=%d)%n",periods.length,DesktopGameLatencyTest.percentile(periods,.5),DesktopGameLatencyTest.percentile(periods,.95),DesktopGameLatencyTest.percentile(inputs,.95),inputs.length);
   probe.target=null;svc.onDestroy();System.exit(0);
  });end.setRepeats(false);end.start();
 }
 public static void main(String[] a)throws Exception{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception ex){ex.printStackTrace();System.exit(1);}});}
}
