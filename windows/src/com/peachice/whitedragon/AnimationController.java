package com.peachice.whitedragon;
import java.util.Random;

/** Frame clock for verified V2 atlas; still-state gestures have identical neutral endpoints. */
final class AnimationController {
    static final int CELL_WIDTH=192,CELL_HEIGHT=208;
    static final int[] COUNTS={7,8,8,4,5,8,6,6,6};
    static final int[] RANDOM_ROWS={3,4,6,7,8};
    static final int[][] DELAYS={
        {1200,160,180,160,160,240,350},
        {110,110,110,110,110,110,110,110},{110,110,110,110,110,110,110,110},
        {160,230,230,350},{160,180,220,180,350},{150,150,150,150,150,150,150,350},
        {180,260,260,260,260,350},{180,190,190,190,190,350},{180,280,280,280,280,350}
    };
    private final Random rng;
    private int row=0, frame=0, remainingLoops=0,queuedRow=-1,queuedLoops;
    private boolean paused=false, gait=false;
    AnimationController(Random rng){this.rng=rng;}
    int row(){return row;} int frame(){return frame;} int delay(){return DELAYS[row][frame];}
    void reset(){row=0;frame=0;paused=false;remainingLoops=0;gait=false;queuedRow=-1;}
    void pause(){reset();paused=true;}
    void resume(){paused=false;}
    void wave(){play(3,1);}
    void play(int r,int loops){
        if(r<3||r>=COUNTS.length)throw new IllegalArgumentException("invalid gesture");
        row=r;frame=0;remainingLoops=Math.max(1,loops);paused=false;gait=false;queuedRow=-1;
    }
    /** Do not interrupt incompatible mid-gesture poses. The start/end frame is neutral. */
    void requestGesture(int r,int loops){
        if(r<3||r>=COUNTS.length)throw new IllegalArgumentException("invalid gesture");
        if(paused||gait||frame==0||frame==COUNTS[row]-1){play(r,loops);}
        else{queuedRow=r;queuedLoops=Math.max(1,loops);}
    }
    void walk(boolean right){
        int newRow=right?1:2;
        if(!gait||row!=newRow){row=newRow;frame=0;}
        gait=true;paused=false;remainingLoops=0;queuedRow=-1;
    }
    void advance(){
        if(paused)return;
        if(++frame>=COUNTS[row]){
            frame=0;
            if(gait)return;
            if(queuedRow>=0){int next=queuedRow,n=queuedLoops;play(next,n);return;}
            if(remainingLoops>0){
                if(--remainingLoops==0)row=0;
                return;
            }
            row=(row!=0||rng.nextInt(5)<2)?0:RANDOM_ROWS[rng.nextInt(RANDOM_ROWS.length)];
        }
    }
    static int clamp(int value,int min,int max){return Math.max(min,Math.min(value,Math.max(min,max)));}
}
