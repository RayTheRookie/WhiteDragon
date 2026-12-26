package com.peachice.whitedragon;

import java.awt.*;
import javax.swing.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class DesktopTrayTest {
    private static void ok(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        SwingUtilities.invokeAndWait(()->{
            AtomicInteger recall=new AtomicInteger(),settings=new AtomicInteger(),exit=new AtomicInteger();
            JPanel panel=DesktopTray.createPanel(recall::incrementAndGet,settings::incrementAndGet,exit::incrementAndGet);
            ok(panel.getComponentCount()==3,"three preserved actions");
            String[] expected={"叫回小龙","设置","退出小白龙"};
            for(int i=0;i<3;i++){
                JButton b=(JButton)panel.getComponent(i);
                ok(b.getText().equals(expected[i]),"Chinese label "+i);
                ok(b.getFont().canDisplayUpTo(b.getText())==-1,"bundled font contains all glyphs: "+expected[i]);
                b.doClick(0);
            }
            ok(recall.get()==1&&settings.get()==1&&exit.get()==1,"all three callbacks invoked exactly once");
            Dimension size=panel.getPreferredSize();
            ok(size.width>=170&&size.height>=117,"menu layout large enough for text");
            Rectangle monitor=new Rectangle(-1920,0,1920,1040);
            Rectangle b=DesktopTray.placement(new Point(-30,1065),size,monitor);
            ok(monitor.contains(b),"bottom-right tray remains inside secondary monitor work area");
            b=DesktopTray.placement(new Point(-1910,10),size,monitor);
            ok(monitor.contains(b)&&b.y>=10,"top-left taskbar popup chooses below anchor");
            System.out.println("PASS Windows tray: three Chinese labels using shipped "+DesktopTray.menuFont().getFontName()+"; callbacks and monitor work-area placement");
        });
    }
}
