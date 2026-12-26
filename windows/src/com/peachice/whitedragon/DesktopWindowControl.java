package com.peachice.whitedragon;
import android.content.Context;
import android.view.View;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
/** Native-looking flat control glyph, independent of installed fonts. */
final class DesktopWindowControl extends View {
    static final int BACK=0,MINIMIZE=1,ROOMY=2,CLOSE=3;
    private final int kind;private boolean hover,down;
    DesktopWindowControl(Context c,int kind,String label,Runnable action){
        super(c);setStableSurface(true);this.kind=kind;setContentDescription(label);setFocusable(true);setOnClickListener(v->action.run());
        addMouseListener(new MouseAdapter(){
            public void mouseEntered(MouseEvent e){hover=true;repaint();}
            public void mouseExited(MouseEvent e){hover=down=false;repaint();}
            public void mousePressed(MouseEvent e){down=true;repaint();}
            public void mouseReleased(MouseEvent e){down=false;repaint();}
        });
    }
    @Override protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics);Graphics2D g=(Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        float w=getWidth(),h=getHeight(),s=Math.min(w,h),cx=w/2,cy=h/2;
        if(kind==BACK){
            g.translate(cx,cy);g.scale(s/50,s/50);
            g.setColor(new Color(78,42,95,65));g.fillOval(-22,-20,44,44);
            g.setColor(new Color(0x693B77));g.fillOval(-22,-23,44,44);
            g.setColor(new Color(0xF2C990));g.fillOval(-20,-21,40,40);
            g.setColor(new Color(down?0xD8B6EB:hover?0xF9E5FF:0xFFFAF2));g.fillOval(-18,-19,36,36);
            g.setColor(new Color(0x74418C));g.setStroke(new BasicStroke(3.9f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            Path2D arrow=new Path2D.Float();arrow.moveTo(-3,-10);arrow.lineTo(-10,-3);arrow.lineTo(-3,4);
            arrow.moveTo(-9,-3);arrow.lineTo(2,-3);arrow.quadTo(11,-3,10,7);g.draw(arrow);g.dispose();return;
        }
        if(hover||down){g.setColor(kind==CLOSE?(down?new Color(0xE8A4A8):new Color(0xFBE4E6)):(down?new Color(0xE1DAEC):new Color(0xEFEAF4)));g.fill(new RoundRectangle2D.Float(1,1,w-2,h-2,10,10));}
        g.setColor(kind==CLOSE&&hover?new Color(0xAD4856):new Color(0x655E70));
        float a=s*.17f;g.setStroke(new BasicStroke(Math.max(1.4f,s*.045f),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        if(kind==MINIMIZE)g.draw(new Line2D.Float(cx-a,cy+1,cx+a,cy+1));
        else if(kind==CLOSE){g.draw(new Line2D.Float(cx-a,cy-a,cx+a,cy+a));g.draw(new Line2D.Float(cx-a,cy+a,cx+a,cy-a));}
        else if(kind==ROOMY)g.draw(new RoundRectangle2D.Float(cx-a,cy-a,2*a,2*a,2,2));
        else {g.draw(new Line2D.Float(cx+a,cy,cx-a,cy));g.draw(new Line2D.Float(cx-a,cy,cx,cy-a));g.draw(new Line2D.Float(cx-a,cy,cx,cy+a));}
        g.dispose();
    }
}
