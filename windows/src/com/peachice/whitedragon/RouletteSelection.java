package com.peachice.whitedragon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Only presentation state: actual allowed bets always come from CasinoModel.
 * European pocket order is the physical wheel; split/corner coverage is the
 * real betting table, never mistaken for adjacent wheel pockets. */
final class RouletteSelection {
    static final int[] ORDER={0,32,15,19,4,21,2,25,17,34,6,27,13,36,11,30,8,23,10,5,24,16,33,1,20,14,31,9,22,18,29,7,28,12,35,3,26};
    static final double STEP=360.0/ORDER.length;
    int type=-1,index=-1,number=-1;
    List<CasinoModel.Bet> choices=Collections.emptyList();
    final ArrayList<Integer> candidates=new ArrayList<>();
    void setType(int t){
        if(t<0||t>=CasinoModel.ROULETTE_TYPES.length)return;
        type=t;index=-1;number=-1;choices=CasinoModel.rouletteBets(t);candidates.clear();
    }
    boolean pick(int n){
        if(type<0||n<0||n>36)return false;
        number=n;index=-1;candidates.clear();
        for(int i=0;i<choices.size();i++)if(choices.get(i).wins(n))candidates.add(i);
        if(candidates.size()==1)index=candidates.get(0);
        return !candidates.isEmpty();
    }
    boolean chooseCandidate(int candidate){
        if(candidate<0||candidate>=candidates.size())return false;
        index=candidates.get(candidate);return true;
    }
    boolean ready(){return type>=0&&index>=0&&index<choices.size();}
    CasinoModel.Bet bet(){return ready()?choices.get(index):null;}
    boolean highlighted(int n){return ready()?bet().wins(n):number==n;}
    static int slot(int number){for(int i=0;i<ORDER.length;i++)if(ORDER[i]==number)return i;return -1;}
    static double normalize(double a){a%=360;return a<0?a+360:a;}
    static int pocketAt(double x,double y,double rotation){
        if(x*x+y*y<.28*.28||x*x+y*y>.98*.98)return -1;
        double a=normalize(Math.toDegrees(Math.atan2(y,x))+90-rotation);
        int k=(int)Math.floor((a+STEP*.5)/STEP)%ORDER.length;
        return ORDER[k];
    }
    static double spinEnd(double from,int n){int i=slot(n);if(i<0)throw new IllegalArgumentException("pocket");
        return from+4*360+normalize(-i*STEP-normalize(from));}
    static double eased(double from,double end,double f){
        f=Math.max(0,Math.min(1,f));double k=1-Math.pow(1-f,4);
        return from+(end-from)*k;
    }
}
