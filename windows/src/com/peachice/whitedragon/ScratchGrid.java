package com.peachice.whitedragon;
import java.util.Arrays;
/** Coverage is presentation only. Reward already committed; interpolation avoids skipped cells. */
final class ScratchGrid {
    static final int COLS=24,ROWS=12,TOTAL=COLS*ROWS;
    private final boolean[] cleared=new boolean[TOTAL];
    int count; private float x,y; private boolean active;
    void reset(){Arrays.fill(cleared,false);count=0;active=false;}
    boolean open(int i){return cleared[i];}
    boolean revealed(){return count==TOTAL;}
    void all(){Arrays.fill(cleared,true);count=TOTAL;active=false;}
    private void brush(float u,float v){
        float xx=u*COLS,yy=v*ROWS;for(int r=Math.max(0,(int)(yy-1.5f));r<Math.min(ROWS,yy+1.5f);r++)for(int c=Math.max(0,(int)(xx-1.5f));c<Math.min(COLS,xx+1.5f);c++){
            if(Math.hypot(c+.5f-xx,r+.5f-yy)<=1.45&&!cleared[r*COLS+c]){cleared[r*COLS+c]=true;count++;}
        }
        if(count>=TOTAL*.70f)all();
    }
    void begin(float u,float v){active=true;x=u;y=v;brush(u,v);}
    void move(float u,float v){
        if(!active){begin(u,v);return;}
        int steps=Math.max(1,(int)Math.ceil(Math.max(Math.abs(u-x)*COLS,Math.abs(v-y)*ROWS)*2));
        for(int i=1;i<=steps&&!revealed();i++){float t=i/(float)steps;brush(x+(u-x)*t,y+(v-y)*t);}
        x=u;y=v;
    }
    void end(){active=false;}
}
