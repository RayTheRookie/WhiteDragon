package com.peachice.whitedragon;
/** Distinguishes a double click from a delayed single click without awarding two pats. */
final class PetTapGate {
    static final int FIRST=0,DOUBLE=1,REPLACE=2;
    boolean pending;long at;float x,y;
    int offer(long now,float nx,float ny,long timeout,float radius){
        if(pending&&now>=at&&now-at<=timeout&&Math.hypot(nx-x,ny-y)<=radius){pending=false;return DOUBLE;}
        boolean replace=pending;pending=true;at=now;x=nx;y=ny;return replace?REPLACE:FIRST;
    }
    boolean take(){boolean b=pending;pending=false;return b;}
    void clear(){pending=false;}
}
