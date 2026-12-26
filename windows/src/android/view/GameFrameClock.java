package android.view;
import java.util.concurrent.*;
import javax.swing.SwingUtilities;
/** Fixed-rate desktop animation pacing independent of render duration.
 * At most one queued EDT request; idle clocks stop without polling the desktop. */
final class GameFrameClock {
 private static final ScheduledThreadPoolExecutor CLOCK=new ScheduledThreadPoolExecutor(1,r->{
  Thread t=new Thread(r,"dragon-game-frame-clock");t.setDaemon(true);return t;
 });
 static { CLOCK.setRemoveOnCancelPolicy(true); }
 private final Runnable repaint;
 private ScheduledFuture<?> ticker;
 private boolean demanded,queued;
 private int epoch,idleTicks;
 GameFrameClock(Runnable repaint){this.repaint=repaint;}
 synchronized void request(){
  demanded=true;idleTicks=0;
  if(ticker==null) ticker=CLOCK.scheduleAtFixedRate(this::tick,0,16_666_667L,TimeUnit.NANOSECONDS);
 }
 private synchronized void tick(){
  if(!demanded){
   if(!queued&&++idleTicks>=3)stop();
   return;
  }
  if(queued)return;
  queued=true;int generation=epoch;
  SwingUtilities.invokeLater(()->{
   synchronized(GameFrameClock.this){
    if(epoch!=generation)return;
    queued=false;if(!demanded)return;
    demanded=false;
   }
   repaint.run();
  });
 }
 synchronized void stop(){
  epoch++;demanded=queued=false;idleTicks=0;
  if(ticker!=null){ticker.cancel(false);ticker=null;}
 }
}
