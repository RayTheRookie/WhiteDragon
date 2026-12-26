package com.peachice.whitedragon;

import java.awt.Color;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Insets;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.SystemTray;
import java.awt.Toolkit;
import java.awt.TrayIcon;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.InputStream;
import javax.swing.AbstractAction;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.CompoundBorder;

/**
 * Windows shell owns the tray icon, but the popup is rendered by Swing.
 * AWT's native PopupMenu may ignore Java fonts on Windows; a bundled CJK
 * font in lightweight Swing widgets makes the three Chinese labels reliable.
 */
final class DesktopTray implements AutoCloseable {
    static final String[] LABELS={"叫回小龙","设置","退出小白龙"};
    private static final Color TEXT=new Color(70,48,95);
    private static final Color BACKGROUND=new Color(252,248,255);
    private static final Color HOVER=new Color(234,219,252);
    private static final Color BORDER=new Color(216,198,237);
    private TrayIcon icon;
    private JDialog popup;
    private final Runnable recall,settings,exit;

    private DesktopTray(Runnable recall,Runnable settings,Runnable exit){
        this.recall=recall;this.settings=settings;this.exit=exit;
    }

    /** On the EDT. The tray is optional; failures must not destroy the already-started pet. */
    static DesktopTray install(Image image,Runnable recall,Runnable settings,Runnable exit)throws java.awt.AWTException{
        if(!SystemTray.isSupported())return null;
        DesktopTray tray=new DesktopTray(recall,settings,exit);
        TrayIcon icon=new TrayIcon(image,"GPT小白龙");
        icon.setImageAutoSize(true);
        icon.addMouseListener(new MouseAdapter(){
            @Override public void mouseReleased(MouseEvent e){
                if(e.isPopupTrigger()||SwingUtilities.isRightMouseButton(e)){
                    // TrayIcon MouseEvent coordinates are screen-relative. Pointer
                    // position also handles shell notification-area overflow UI.
                    Point point=new Point(e.getX(),e.getY());
                    try{var pointer=MouseInfo.getPointerInfo();if(pointer!=null)point=pointer.getLocation();}catch(Exception ignored){}
                    Point at=point;
                    SwingUtilities.invokeLater(()->tray.show(at));
                }
            }
        });
        // Standard primary activation/double-click recalls the companion.
        icon.addActionListener(e->SwingUtilities.invokeLater(()->{tray.hide();recall.run();}));
        tray.icon=icon;
        SystemTray.getSystemTray().add(icon);
        return tray;
    }

    static Font menuFont(){
        String all=String.join("",LABELS);
        // KuaiLe is already shipped under OFL with the pet, no OS font install.
        try(InputStream in=DesktopTray.class.getResourceAsStream("/assets/fonts/KuaiLe.ttf")){
            if(in!=null){
                Font f=Font.createFont(Font.TRUETYPE_FONT,in).deriveFont(Font.PLAIN,17f);
                if(f.canDisplayUpTo(all)==-1)return f;
            }
        }catch(Exception ignored){}
        for(String family:new String[]{"Microsoft YaHei UI","Microsoft YaHei","SimHei","Noto Sans CJK SC","Dialog"}){
            Font f=new Font(family,Font.PLAIN,16);
            if(f.canDisplayUpTo(all)==-1)return f;
        }
        return new Font("Dialog",Font.PLAIN,16);
    }

    /** Component factory also exercises actual labels, fonts and click callbacks in headless tests. */
    static JPanel createPanel(Runnable recall,Runnable settings,Runnable exit){
        JPanel panel=new JPanel();
        panel.setLayout(new BoxLayout(panel,BoxLayout.Y_AXIS));
        panel.setBackground(BACKGROUND);
        panel.setBorder(new CompoundBorder(new LineBorder(BORDER,1,true),new EmptyBorder(5,5,5,5)));
        Font font=menuFont();
        Runnable[] actions={recall,settings,exit};
        for(int i=0;i<LABELS.length;i++){
            final int row=i;
            JButton item=new JButton(LABELS[i]){
                @Override protected void paintComponent(Graphics g){
                    Graphics2D copy=(Graphics2D)g.create();
                    try{
                        copy.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                        if(getModel().isPressed()&&getModel().isArmed()){
                            copy.translate(getWidth()/2.0,getHeight()/2.0);copy.scale(.94,.94);copy.translate(-getWidth()/2.0,-getHeight()/2.0);
                        }
                        if(getModel().isArmed()||getModel().isRollover()||isFocusOwner()){
                            copy.setColor(HOVER);
                            copy.fillRoundRect(0,0,getWidth(),getHeight(),12,12);
                        }
                        super.paintComponent(copy);
                    }finally{copy.dispose();}
                }
            };
            item.setFont(font);item.setForeground(row==2?new Color(153,75,111):TEXT);
            item.setHorizontalAlignment(SwingConstants.LEFT);
            item.setBorder(new EmptyBorder(4,15,4,15));
            item.setOpaque(false);item.setContentAreaFilled(false);item.setBorderPainted(false);item.setFocusPainted(false);
            item.setRolloverEnabled(true);
            item.setAlignmentX(JComponent.LEFT_ALIGNMENT);
            item.setPreferredSize(new Dimension(174,39));
            item.setMinimumSize(new Dimension(150,39));
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE,39));
            item.getAccessibleContext().setAccessibleName(LABELS[i]);
            item.addActionListener(e->actions[row].run());
            panel.add(item);
        }
        return panel;
    }

    static Rectangle placement(Point anchor,Dimension size,Rectangle work){
        int w=Math.min(Math.max(1,size.width),Math.max(1,work.width));
        int h=Math.min(Math.max(1,size.height),Math.max(1,work.height));
        int x=Math.max(work.x,Math.min(anchor.x-w/2,work.x+work.width-w));
        int y=anchor.y-8-h;
        if(y<work.y)y=anchor.y+8;
        y=Math.max(work.y,Math.min(y,work.y+work.height-h));
        return new Rectangle(x,y,w,h);
    }

    private static Rectangle workAt(Point point){
        GraphicsConfiguration gc=GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        for(var device:GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()){
            var config=device.getDefaultConfiguration();
            if(config.getBounds().contains(point)){gc=config;break;}
        }
        Rectangle b=gc.getBounds();
        Insets i=Toolkit.getDefaultToolkit().getScreenInsets(gc);
        return new Rectangle(b.x+i.left,b.y+i.top,b.width-i.left-i.right,b.height-i.top-i.bottom);
    }

    private void show(Point anchor){
        if(icon==null)return;
        hide();
        JDialog d=new JDialog((Frame)null,false);
        popup=d;
        d.setUndecorated(true);
        d.setType(Window.Type.POPUP);
        d.setAlwaysOnTop(true);
        d.setModalityType(Dialog.ModalityType.MODELESS);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel panel=createPanel(()->{hide();recall.run();},()->{hide();settings.run();},()->{hide();exit.run();});
        d.setContentPane(panel);
        d.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"),"close");
        d.getRootPane().getActionMap().put("close",new AbstractAction(){
            public void actionPerformed(java.awt.event.ActionEvent e){hide();}
        });
        // Ordinary outside-click/focus-loss dismiss; no global input hooks.
        d.addWindowFocusListener(new WindowAdapter(){
            @Override public void windowLostFocus(WindowEvent e){
                if(popup==d){popup=null;d.dispose();}
            }
        });
        d.pack();
        d.setBounds(placement(anchor,d.getSize(),workAt(anchor)));
        d.setVisible(true);
        d.toFront();
        d.requestFocus();
        if(panel.getComponentCount()>0)panel.getComponent(0).requestFocusInWindow();
    }

    private void hide(){
        JDialog d=popup;popup=null;
        if(d!=null)d.dispose();
    }

    @Override public void close(){
        hide();
        if(icon!=null){SystemTray.getSystemTray().remove(icon);icon=null;}
    }
}
