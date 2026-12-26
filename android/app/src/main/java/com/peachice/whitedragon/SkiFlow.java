package com.peachice.whitedragon;

/** Distance-locked visual phase, independent of frame pacing and wall clock. */
final class SkiFlow {
    static final float SNOW_TILE=280;
    static float wrap(float position,float distance,float period){
        float value=(position-distance)%period;
        return value<0?value+period:value;
    }
    static float rideBob(float distance){return (float)Math.sin(distance*2*Math.PI/46)*2.5f;}
    static float rideLean(float distance){return (float)Math.sin(distance*2*Math.PI/72)*3.3f;}
    static boolean rideAccent(float distance){return wrap(0,distance,140)>114;}
}
