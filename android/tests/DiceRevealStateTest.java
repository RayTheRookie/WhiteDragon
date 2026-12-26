package com.peachice.whitedragon;
import java.util.*;
/** Dice UI state never generates or settles outcomes; the model remains original. */
public final class DiceRevealStateTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    public static void main(String[] a){
        DiceRevealState s=new DiceRevealState();int[] calls={0};
        check(!s.stop()&&s.revealed()==null,"no result before commit");
        check(s.begin(()->{calls[0]++;check(!s.begin(()->null),"re-entrant bet blocked");return new DiceRevealState.Round(new int[]{1,4,6},100,200,"总和 11");}),"commit");
        check(calls[0]==1&&s.shaking()&&s.revealed()==null,"outcome concealed before stop");
        check(!s.begin(()->{calls[0]++;return null;}),"duplicate blocked");
        check(s.stop()&&s.showingResult()&&s.revealed().total()==11&&s.revealed().net()==100,"reveal");
        int[] f=s.revealed().faces();f[0]=6;check(s.revealed().faces()[0]==1,"immutable result");
        check(!s.stop()&&calls[0]==1,"stop never mutates");
        check(s.dismiss()&&s.ready()&&s.revealed()==null,"dismiss");
        check(!s.begin(()->null)&&s.ready(),"rejected bet returns idle");
        check(!s.begin(()->{throw new IllegalStateException("persistence");})&&s.stage()==DiceRevealState.FAILED,"failure blocks retry");
        int fixtures=0;
        for(int type=0;type<CasinoModel.DICE_TYPES.length;type++)
            for(CasinoModel.DiceBet b:CasinoModel.diceBets(type))
                for(int x=1;x<=6;x++)for(int y=1;y<=6;y++)for(int z=1;z<=6;z++){
                    int gross=b.grossMultiple(x,y,z);
                    DiceRevealState state=new DiceRevealState();final int[] values={x,y,z};
                    check(state.begin(()->new DiceRevealState.Round(values,100,100L*gross,b.name)),"all 216 cases accepted");
                    check(state.revealed()==null&&state.stop(),"not revealed until stop");
                    check(state.revealed().total()==x+y+z&&state.revealed().received==100L*gross,"unchanged model odds");
                    fixtures++;
                }
        System.out.println("PASS duplicate/reentrant guard, immutable settled reveal, failure lock, "+fixtures+" result fixtures across all betting choices");
    }
}
