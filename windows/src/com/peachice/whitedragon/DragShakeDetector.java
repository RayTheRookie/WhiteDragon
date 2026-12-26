package com.peachice.whitedragon;

/**
 * Mouse dragging uses screen-coordinate motion, not synthetic gyro values.
 * Only distinct fast back-and-forth strokes earn a shake event; a long straight
 * drag, normal curved repositioning, clicks and slow reversals cannot trigger it.
 */
final class DragShakeDetector {
    private double lastX,lastY,legX,legY,legTravel,legFastTravel;
    private long lastAt,legAt,firstReversal,lastReversal,lastFire;
    private int reversals;
    private double reversalTravel;
    private boolean started;
    void begin(double x,double y,long at){
        started=true;lastX=x;lastY=y;lastAt=at;legAt=at;
        legX=legY=legTravel=legFastTravel=reversalTravel=0;
        reversals=0;firstReversal=lastReversal=-1;lastFire=Long.MIN_VALUE/2;
    }
    void clear(){started=false;reversals=0;reversalTravel=0;}
    /** Returns a normalized event strength, or zero if there is no new shake. */
    float sample(double x,double y,long at){
        if(!Double.isFinite(x)||!Double.isFinite(y))return 0;
        if(!started){begin(x,y,at);return 0;}
        long elapsed=at-lastAt;
        // Coalesced input can report a duplicate timestamp; retain earlier origin
        // and combine it into the next timed sample instead of inventing velocity.
        if(at<lastAt){begin(x,y,at);return 0;}
        if(elapsed<6)return 0;
        if(elapsed>300){begin(x,y,at);return 0;}
        double dx=x-lastX,dy=y-lastY,d=Math.hypot(dx,dy),speed=d*1000/elapsed;
        lastX=x;lastY=y;lastAt=at;
        if(at-legAt>420){legAt=at-elapsed;legX=legY=legTravel=legFastTravel=0;}
        if(lastReversal>=0&&at-lastReversal>390){reversals=0;reversalTravel=0;firstReversal=-1;}
        if(d<2)return 0;
        double legLen=Math.hypot(legX,legY);
        double cosine=legLen<3?1:(dx*legX+dy*legY)/(d*legLen);
        boolean strongReversal=cosine<-.50&&speed>=450&&d>=4;
        float event=0;
        if(strongReversal){
            long duration=Math.max(6,at-legAt-elapsed);
            boolean validLeg=legLen>=28&&legTravel>=32&&legFastTravel>=24&&legTravel*1000/duration>=450;
            if(validLeg){
                if(reversals==0||at-firstReversal>1050){firstReversal=at;reversals=0;reversalTravel=0;}
                reversals++;reversalTravel+=legTravel;lastReversal=at;
                if(reversals>=3&&reversalTravel>=116&&at-lastFire>=700){
                    event=(float)Math.min(1,.60+reversalTravel/600+speed/10000);
                    lastFire=at;reversals=0;reversalTravel=0;firstReversal=-1;
                }
            }
            legX=legY=legTravel=legFastTravel=0;legAt=at-elapsed;
        }else if((cosine<.35&&speed>=250&&legLen>=6)||(cosine<-.25&&speed<320)){
            // A turn around a corner (or a hesitant reversal) starts a fresh
            // leg. Do not accumulate a rectangle/circle into fake reversals.
            reversals=0;reversalTravel=0;firstReversal=lastReversal=-1;
            legX=legY=legTravel=legFastTravel=0;legAt=at-elapsed;
        }
        legX+=dx;legY+=dy;legTravel+=d;
        if(speed>=450)legFastTravel+=d;
        return event;
    }
}
