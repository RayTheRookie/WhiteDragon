package com.peachice.whitedragon;
import java.util.Arrays;
/** Exactly sixteen physical number keys, first six distinct red then blue 1–8. */
final class LotteryInput {
    private final int[] reds=new int[6];
    private int count,blue;
    int count(){return count;} int blue(){return blue;}
    int[] reds(){return Arrays.copyOf(reds,count);}
    boolean contains(int n){for(int i=0;i<count;i++)if(reds[i]==n)return true;return false;}
    boolean complete(){return count==6&&blue>0;}
    boolean blueMode(){return count==6;}
    boolean enabled(int n){return n>=1&&n<=16&&(!blueMode()||n<=8);}
    boolean key(int n){
        if(!enabled(n))return false;
        if(blueMode()){blue=n;return true;}
        if(contains(n))return false;
        reds[count++]=n;return true;
    }
    void erase(){if(blue>0)blue=0;else if(count>0)reds[--count]=0;}
    void clear(){Arrays.fill(reds,0);count=blue=0;}
    void auto(LotteryModel.BallDraw d){clear();for(int n:d.red)key(n);key(d.blue);}
}
