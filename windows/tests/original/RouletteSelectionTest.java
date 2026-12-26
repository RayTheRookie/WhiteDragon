package com.peachice.whitedragon;
import java.util.HashSet;
import java.util.Set;
public final class RouletteSelectionTest{
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    public static void main(String[] args){
        Set<Integer> numbers=new HashSet<>();for(int n:RouletteSelection.ORDER)numbers.add(n);
        check(numbers.size()==37&&numbers.contains(0)&&numbers.contains(36),"37 unique physical wheel slots");
        int checked=0;
        for(int t=0;t<CasinoModel.ROULETTE_TYPES.length;t++){
            RouletteSelection state=new RouletteSelection();state.setType(t);Set<Integer> found=new HashSet<>();
            for(int i=0;i<37;i++){
                state.pick(i);
                for(int c=0;c<state.candidates.size();c++){
                    int idx=state.candidates.get(c);check(state.chooseCandidate(c)&&state.ready(),"candidate route");
                    check(CasinoModel.rouletteBets(t).get(idx).wins(i),"candidate unrelated to selected pocket");
                    for(int n=0;n<37;n++)check(state.highlighted(n)==CasinoModel.rouletteBets(t).get(idx).wins(n),"highlight matches real bet");
                    found.add(idx);checked++;
                }
            }
            check(found.size()==CasinoModel.rouletteBets(t).size(),"all legal bets reachable "+t);
        }
        for(int n=0;n<37;n++)for(int i=0;i<16;i++){
            double initial=i*22.5, end=RouletteSelection.spinEnd(initial,n);
            check(end-initial>=4*360&&end-initial<=5*360,"full rotations");
            check(RouletteSelection.pocketAt(0,-.85,end)==n,"pointer matches result "+n);
            double t=Math.toRadians(-90+RouletteSelection.slot(n)*RouletteSelection.STEP+initial);
            check(RouletteSelection.pocketAt(Math.cos(t)*.85,Math.sin(t)*.85,initial)==n,"pocket hit matches physical order");
        }
        check(RouletteSelection.pocketAt(.1,.1,0)==-1&&RouletteSelection.pocketAt(1,1,0)==-1,"non-pocket rejected");
        System.out.println("PASS: "+checked+" exact candidate routes across 12 wager families; 592 physical hit / result landing checks.");
    }
}
