package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Button;
import javax.swing.SwingUtilities;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.awt.event.MouseListener;
import java.util.concurrent.atomic.AtomicInteger;

/** Real Swing mouse events exercise shared hover state and click feedback. */
public final class DesktopPolishTest {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static View btn,banner;static DistrictArtCard card;static AtomicInteger calls=new AtomicInteger();
 static void enter(View v){MouseEvent e=new MouseEvent(v,MouseEvent.MOUSE_ENTERED,0,0,20,20,0,false);for(MouseListener m:v.getMouseListeners())m.mouseEntered(e);}
 static void leave(View v){MouseEvent e=new MouseEvent(v,MouseEvent.MOUSE_EXITED,0,0,-10,-10,0,false);for(MouseListener m:v.getMouseListeners())m.mouseExited(e);}
 static BufferedImage render(View v){BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB);Graphics2D g=b.createGraphics();v.paint(g);g.dispose();return b;}
 static void noClippedShadow(View v){BufferedImage b=render(v);int w=b.getWidth(),h=b.getHeight();
  for(int x=0;x<w;x++)check((b.getRGB(x,0)>>>24)==0&&(b.getRGB(x,h-1)>>>24)==0,"shadow hits a horizontal clipping edge");
  for(int y=0;y<h;y++)check((b.getRGB(0,y)>>>24)==0&&(b.getRGB(w-1,y)>>>24)==0,"shadow hits a vertical clipping edge");
 }
 static long pixels(View v){BufferedImage b=render(v);long sum=0;for(int y=0;y<b.getHeight();y++)for(int x=0;x<b.getWidth();x++)sum+=b.getRGB(x,y)>>>24;return sum;}
 public static void main(String[] args)throws Exception{
  long[] before={0,0};
  SwingUtilities.invokeAndWait(()->{
   Context c=new Context();LinearLayout parent=new LinearLayout(c);parent.setSize(400,200);
   btn=new Button(c);btn.setSize(200,60);GradientDrawable bg=new GradientDrawable();bg.setColor(0xffffffff);bg.setCornerRadius(16);btn.setBackground(bg);btn.setOnClickListener(v->calls.incrementAndGet());parent.addView(btn);btn.setSize(200,60);
   banner=new View(c);banner.setBackground(bg);banner.setRaisedSurface(true);parent.addView(banner);banner.setSize(200,60);
   before[0]=pixels(btn);before[1]=pixels(banner);enter(btn);
   TownAssets a=new TownAssets(c);check(a.image("hud_tokens.png")!=null&&a.image("hud_affection.png")!=null,"new ribbon artwork loads from runtime jar");
   card=new DistrictArtCard(c,a.game(1),"跳绳","锻炼",true,1f);parent.addView(card);card.setSize(380,card.naturalHeight(380));card.doLayout();card.setOnClickListener(v->calls.incrementAndGet());
   noClippedShadow(card);
   BufferedImage inner=render(card.frame);
   check((inner.getRGB(inner.getWidth()/2,0)>>>24)>220,"inner frame must paint flush, not add nested gutter");
  });
  Thread.sleep(220);
  SwingUtilities.invokeAndWait(()->{
   check(btn.hoverFeedbackProgress()>.99f,"button hover animation");check(pixels(btn)>before[0],"hover enlargement/shadow visible");
   leave(btn);enter(banner);
  });
  Thread.sleep(220);
  SwingUtilities.invokeAndWait(()->{
   check(btn.hoverFeedbackProgress()<.01f,"button returns after exit");check(banner.hoverFeedbackProgress()>.99f,"non-clickable banner hovers");check(pixels(banner)>before[1],"banner hover paint changed");
   leave(banner);check(calls.get()==0,"hover must not invoke navigation");
   enter(card.picture);
  });
  Thread.sleep(220);
  SwingUtilities.invokeAndWait(()->{check(banner.hoverFeedbackProgress()<.01f,"banner return");check(card.hoverFeedbackProgress()>.99f,"image hover routes to outer card");noClippedShadow(card);
   try{java.nio.file.Files.createDirectories(java.nio.file.Path.of("previews"));javax.imageio.ImageIO.write(render(card),"PNG",java.nio.file.Path.of("previews","card-shadow-hover.png").toFile());}catch(Exception e){throw new RuntimeException(e);}
   leave(card.picture);});
  System.out.println("PASS: native routed hover events, two-way easing, raised non-clickable banner, visible growth and no accidental activation, new ribbon assets.");
  System.exit(0);
 }
}
