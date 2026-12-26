package com.peachice.whitedragon;
public final class PetTapGateTest {
    static void ok(boolean b){if(!b)throw new AssertionError("tap gate");}
    public static void main(String[] args){
        PetTapGate g=new PetTapGate();
        ok(g.offer(0,100,100,300,45)==PetTapGate.FIRST);
        ok(g.offer(150,105,110,300,45)==PetTapGate.DOUBLE&&!g.take());
        ok(g.offer(900,100,100,300,45)==0&&g.take()&&!g.take());
        ok(g.offer(1000,100,100,300,45)==0);ok(g.offer(1100,220,100,300,45)==PetTapGate.REPLACE);ok(g.take());
        g.offer(2000,100,100,300,45);g.clear();ok(!g.take());
        for(int i=0;i<2000;i++){long now=5000L+i*1000;ok(g.offer(now,10,10,300,45)==0);ok(g.offer(now+120,11,11,300,45)==1);ok(!g.take());}
        System.out.println("PetTapGateTest: 2000 double-taps produce one chat intent and zero single-pat actions; single and canceled taps passed.");
    }
}
