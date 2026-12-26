package com.peachice.whitedragon;

/** Only throttle stable simulation poses. PetView independently renders at display cadence while awake; physics and hunger use real elapsed time. */
final class FramePolicy {
    static int delay(boolean hidden,boolean stablePose,boolean active,boolean sleeping){
        if(hidden)return 65;
        if(active||!stablePose)return 16;
        return sleeping?40:32;
    }
}
