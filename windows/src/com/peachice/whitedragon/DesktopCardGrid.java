package com.peachice.whitedragon;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import java.awt.Dimension;

/** Desktop-only measured grid. Child views and listeners survive every reflow. */
final class DesktopCardGrid extends ViewGroup {
    final int gap,min,max;
    DesktopCardGrid(Context c,float scale,int minDp,int maxDp){
        super(c);
        float units=Math.max(.65f,scale)*getResources().getDisplayMetrics().density;
        gap=Math.max(8,Math.round(14*units));
        min=Math.max(100,Math.round(minDp*units));
        max=Math.max(min,Math.round(maxDp*units));
        setClipChildren(false);setClipToPadding(false);
        // Insets reserve room for the existing shadow and hover enlargement.
        int gutter=Math.max(5,Math.round(7*units));
        setPadding(gutter,gutter,gutter,gutter);
    }
    void append(View tile){addView(tile,new LayoutParams(-2,-2));}
    int columnsFor(int width){
        int inner=Math.max(1,width-getPaddingLeft()-getPaddingRight());
        return Math.max(1,Math.min(4,(inner+gap)/(min+gap)));
    }
    private int cardWidth(int width,int columns){
        int inner=Math.max(1,width-getPaddingLeft()-getPaddingRight());
        return Math.min(max,Math.max(1,(inner-gap*(columns-1))/columns));
    }
    private int arrange(int width,boolean layout){
        int columns=columnsFor(width),cw=cardWidth(width,columns),inner=Math.max(1,width-getPaddingLeft()-getPaddingRight());
        int y=getPaddingTop();
        for(int start=0;start<getChildCount();start+=columns){
            int count=Math.min(columns,getChildCount()-start),height=0;
            // Independent short lists (e.g. Go and Plus) are centered; incomplete final rows stay aligned to the full lattice.
            int lattice=getChildCount()<=columns?count:columns;
            int x=getPaddingLeft()+Math.max(0,(inner-lattice*cw-(lattice-1)*gap)/2);
            for(int j=0;j<count;j++){
                View tile=getChildAt(start+j);
                int h=Math.max(1,tile.measureFor(cw).height);
                height=Math.max(height,h);
                if(layout){tile.setBounds(x+j*(cw+gap),y,cw,h);tile.doLayout();}
            }
            y+=height+gap;
        }
        return y-(getChildCount()>0?gap:0)+getPaddingBottom();
    }
    @Override public Dimension measureFor(int width){return new Dimension(Math.max(0,width),arrange(width,false));}
    @Override public Dimension getPreferredSize(){return measureFor(max*2+gap+getPaddingLeft()+getPaddingRight());}
    @Override public void doLayout(){arrange(getWidth(),true);}
}
