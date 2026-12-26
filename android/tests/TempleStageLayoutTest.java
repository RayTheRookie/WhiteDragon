package com.peachice.whitedragon;
public final class TempleStageLayoutTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        int samples=0;
        for(int w=240;w<=960;w++)for(int control:new int[]{72,124,136})for(boolean picking:new boolean[]{false,true}){
            TempleStageLayout g=new TempleStageLayout(w,picking,control);samples++;
            check(g.controlX>=0&&g.controlX+g.controlWidth<=w,"control horizontal");
            check(g.controlY>=0&&g.controlY+control<=g.height,"control vertical");
            check(g.cardX>=0&&g.cardX+g.cardWidth<=w&&g.cardColumns==3,"card columns");
            if(picking){
                int cardHeight=g.cardRow+8;
                check(g.cardY+cardHeight<=g.height,"card rows fit");
                check(g.cardWidth/3-4>=44&&g.cardRow>=110,"large interactive cards");
                if(g.wide){check(g.cardY+cardHeight+6<=g.controlY&&g.cardY>=164,"right cards above centered tabletop buttons");}
                else check(g.cardY>=g.controlY+control&&g.controlY>=g.artHeight,"portrait art above native controls/cards");
            }
            if(!g.wide)check(g.controlY>=g.artHeight,"portrait artwork and buttons separated");
            check(TempleStageLayout.DRAGON_LEFT>=.05f&&TempleStageLayout.PROP_RIGHT<=.95f&&Math.abs((TempleStageLayout.DRAGON_LEFT+TempleStageLayout.DRAGON_RIGHT+TempleStageLayout.PROP_LEFT+TempleStageLayout.PROP_RIGHT)/4-.5f)<.001f,"paired stage centered");
            check(Math.abs(2*g.controlX+g.controlWidth-w)<=1,"tabletop controls centered");if(g.wide)check(g.controlX>0&&g.cardX+g.cardWidth<=w*.95f,"inset grouped artwork and controls");
        }
        System.out.println("PASS TempleStageLayout "+samples+" dp layouts: 240–960, three large selectable cards, no control/prop zone overlap");
    }
}