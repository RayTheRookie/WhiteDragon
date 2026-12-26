package com.peachice.whitedragon;
import android.content.Context;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Actual pet paint path with real packaged sprite atlases, synthetic device
 * scales and a competing CPU thread; never opens or accesses another app. */
public final class DesktopPetRenderQualityTest {
    static void require(boolean b,String why){if(!b)throw new AssertionError(why);}
    static BufferedImage paint(PetView pet,double scale){
        BufferedImage dst=new BufferedImage((int)Math.ceil(pet.getWidth()*scale),(int)Math.ceil(pet.getHeight()*scale),BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=dst.createGraphics();g.scale(scale,scale);pet.paint(g);g.dispose();return dst;
    }
    static BufferedImage backing(PetView p)throws Exception{Field f=PetView.class.getDeclaredField("softwareFrame");f.setAccessible(true);return (BufferedImage)f.get(p);}
    static int[] pixels(BufferedImage im){
        int count=0,partial=0,minX=im.getWidth(),minY=im.getHeight(),maxX=-1,maxY=-1;
        java.util.HashSet<Integer> colors=new java.util.HashSet<>();
        for(int y=0;y<im.getHeight();y++)for(int x=0;x<im.getWidth();x++){
            int argb=im.getRGB(x,y),a=argb>>>24;if(a>0&&a<255)partial++;
            if(a<25)continue;
            count++;colors.add(argb);minX=Math.min(minX,x);minY=Math.min(minY,y);maxX=Math.max(maxX,x);maxY=Math.max(maxY,y);
        }
        return new int[]{count,partial,colors.size(),minX,minY,maxX,maxY};
    }
    public static void main(String[] args)throws Exception{
        Throwable[] error={null};AtomicBoolean run=new AtomicBoolean(true);
        Thread load=new Thread(()->{long n=0;while(run.get()){n=n*6364136223846793005L+1;if((n&0xffff)==0)Thread.yield();}},"synthetic-cpu-load");
        load.setDaemon(true);load.start();
        SwingUtilities.invokeAndWait(()->{
            try{
                PetView p=new PetView(new Context());p.setNominalSize(144,156);p.setSize(250,250);
                p.motion(DragonPhysics.IDLE,0,0,0,false,false,false,250,250,1,80,80,-1);
                int[] reference=null;
                for(double scale:new double[]{1,1.25,1.5,2,2.5,3,1.25,1}){
                    BufferedImage frame=paint(p,scale),buf=backing(p);
                    require(buf!=null&&buf.getWidth()==frame.getWidth()&&buf.getHeight()==frame.getHeight(),"native pixel resolution "+scale);
                    require(buf.getType()==BufferedImage.TYPE_INT_ARGB_PRE&&buf.getAccelerationPriority()==0,"stable premultiplied software surface");
                    int[] a=pixels(frame);require(a[0]>1500*scale*scale&&a[1]>100&&a[2]>500,"sprite alpha/detail preserved "+scale+" "+java.util.Arrays.toString(a));
                    if(reference==null)reference=a;
                    double normalized=a[0]/(scale*scale);
                    require(Math.abs(normalized-reference[0])<reference[0]*.30,"scaled image area not degraded "+scale);
                    require(Math.abs((a[5]-a[3])/scale-(reference[5]-reference[3]))<18,"logical width stable "+scale);
                    require(Math.abs((a[6]-a[4])/scale-(reference[6]-reference[4]))<18,"logical height stable "+scale);
                    paint(p,scale);require(backing(p)==buf,"reuse same CPU buffer under load "+scale);
                    if(args.length>0)ImageIO.write(frame,"png",Path.of(args[0],"pet-dpi-"+scale+".png").toFile());
                    System.out.println("DPI="+scale+" dimensions="+frame.getWidth()+"x"+frame.getHeight()+" visible="+a[0]+" partial="+a[1]+" colors="+a[2]);
                }
                                require(PetView.coreBitmap().image.getAccelerationPriority()==0,"CPU atlas");
                if(!GraphicsEnvironment.isHeadless()){
                    // Hidden, isolated test peer only: never show, activate, or
                    // capture another program/desktop.
                    javax.swing.JWindow peer=new javax.swing.JWindow();
                    try{
                        peer.setFocusableWindowState(false);peer.setAutoRequestFocus(false);
                        peer.setBackground(new Color(0,0,0,0));
                        peer.setContentPane(p);peer.setSize(250,250);peer.addNotify();peer.validate();p.setSize(250,250);
                        require(!peer.isVisible()&&peer.isDisplayable(),"hidden native peer");
                        double realScale=peer.getGraphicsConfiguration().getDefaultTransform().getScaleX();
                        BufferedImage nativeFrame=paint(p,realScale);
                        require(pixels(nativeFrame)[2]>500,"actual peer rendering");
                        System.out.println("PASS hidden isolated native JWindow peer at host DPI="+realScale);
                    }finally{peer.dispose();}
                }
                System.out.println("PASS pet physical-DPI bitmap paint, alpha and color detail, stable geometry/reusable CPU buffer under synthetic load");
            }catch(Throwable t){t.printStackTrace();error[0]=t;}
        });
        run.set(false);if(error[0]!=null)System.exit(1);System.exit(0);
    }
}
