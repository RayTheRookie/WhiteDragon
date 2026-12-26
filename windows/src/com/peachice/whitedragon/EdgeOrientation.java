package com.peachice.whitedragon;

/** Four discrete support normals, in screen coordinates, not a continuously
 * tilted body. A small hysteresis band prevents corner jitter. */
final class EdgeOrientation {
    static int target(int previous,float gx,float gy,boolean tilt){
        if(!tilt||!Float.isFinite(gx)||!Float.isFinite(gy)||Math.hypot(gx,gy)<.9)return 0;
        float dx=-gx,dy=gy;
        int candidate;
        if(Math.abs(dx)>Math.abs(dy))candidate=dx>0?-90:90;
        else candidate=dy<0?180:0;
        float old=projection(previous,dx,dy), next=projection(candidate,dx,dy);
        return old>0&&next-old<Math.max(.42f,next*.15f)?previous:candidate;
    }
    private static float projection(int angle,float x,float y){
        switch(angle){case -90:return x;case 90:return -x;case 180:return -y;default:return y;}
    }
    static float shortest(float from,float to){return ((to-from+180)%360+360)%360-180;}
    /** Ease only across a change; stable targets snap exactly to a right angle. */
    static float approach(float from,int target,float dt){
        float delta=shortest(from,target);
        if(Math.abs(delta)<.55f)return target;
        float next=from+delta*(1f-(float)Math.exp(-Math.max(.001f,Math.min(.05f,dt))*21f));
        return Math.abs(next)>360?next%360:next;
    }
    static float tangent(float vx,float vy,int angle){
        switch(angle){case -90:return -vy;case 90:return vy;case 180:return -vx;default:return vx;}
    }
}
