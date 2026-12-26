package com.peachice.whitedragon;
public final class ChatEffectsTest{
    static void ok(boolean b){if(!b)throw new AssertionError("chat effects");}
    public static void main(String[] args){
        CareModel c=new CareModel();c.affection=50;c.health=80;c.fullness=50;c.energy=60;c.knowledge=50;c.fitness=50;c.mood=50;c.cleanliness=50;
        int coins=c.coins,tier=c.tier;
        String summary=ChatEffects.apply(c,new int[]{999,-999,2,2,2,2,2,2},0);
        ok(c.affection==52&&c.health==78&&c.fullness==52&&c.energy==60&&summary.contains("好感+2")&&c.coins==coins&&c.tier==tier);
        int a=c.affection,h=c.health,f=c.fullness,m=c.mood;
        ChatEffects.apply(c,new int[]{-10,-10,-10,-10,-10,-10,-10,-10},2);
        ok(c.affection==a&&c.health==h&&c.fullness==f&&c.mood==m);
        ChatEffects.apply(c,new int[]{99,99,99,99,99,99,99,99},2);ok(c.mood==m+1&&c.affection==a&&c.health==h&&c.fullness==f);
        ChatEffects.apply(c,new int[]{-2,-2,2,2,2,2,2,2},1);ok(c.affection==a&&c.health==h&&c.fullness==f+1);
        for(int i=0;i<1000;i++){ChatEffects.apply(c,new int[]{9,9,9,9,9,9,9,9},0);ChatEffects.apply(c,new int[]{-9,-9,-9,-9,-9,-9,-9,-9},0);ok(c.affection>=0&&c.affection<=100&&c.health>=0&&c.health<=100&&c.fullness>=0&&c.fullness<=100&&c.coins==coins&&c.tier==tier);}
        System.out.println("ChatEffectsTest: bounded stat deltas, no Token/tier mutation, idle no punishment, repeated clamping passed.");
    }
}
