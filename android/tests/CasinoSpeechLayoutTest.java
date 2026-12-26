package com.peachice.whitedragon;
import java.util.Arrays;

public final class CasinoSpeechLayoutTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static void test(String text,int max,int size,float cx,float top,float ax,float ay,float sceneW,float sceneH){
        CasinoSpeechLayout.Width width=s->s.codePointCount(0,s.length())*size;
        CasinoSpeechLayout l=new CasinoSpeechLayout(text,max,size,size*1.22f,width);
        check(String.join("",l.lines).equals(text.replace("\n","")),"wrapped content unchanged "+text+" "+Arrays.toString(l.lines));
        for(String row:l.lines)check(width.of(row)<=l.width-2*l.padX+.01f,"no clipped row "+row);
        float left=cx-l.width/2,right=cx+l.width/2,bottom=top+l.height;
        float corner=Math.min(l.width,l.height)*.47f;
        BubbleTail t=BubbleTail.compute(left,top,right,bottom,ax,ay,10*size/15f,6*size/15f,false,corner);
        check(Math.min(left,t.tipX)>=0&&Math.max(right,t.tipX)<=sceneW&&Math.min(top,t.tipY)>=0&&Math.max(bottom,t.tipY)<=sceneH,"unclipped shape "+text);
        float vx=t.tipX-cx,vy=t.tipY-(top+l.height/2),dx=ax-cx,dy=ay-(top+l.height/2);
        check(vx*dx+vy*dy>0,"tail points toward talker");
    }
    public static void main(String[] argv){
        test("按自己的节奏来。",198,15,218,80,450,90,900,540);
        test("按自己的节奏来。",128,15,76,112,230,130,460,560);
        test("公共牌与底牌已准备好。",185,15,107,68,280,110,900,530);
        test("公共牌与底牌已准备好。",102,15,59,90,214,130,460,892);
        test("正在摇骰 · 点停止开盅",116,14,70,71,201,110,780,530);
        test("选择押注后开始摇骰",100,14,62,70,180,130,360,740);
        test("我在旁边看着哦。",155,15,89,116,113,245,900,650);
        test("我在旁边看着哦。",126,15,70,225,88,381,460,920);
        test("龙娘🐉\n说话不丢字。",106,14,100,50,210,90,360,625);
        System.out.println("PASS default speech wrap, Unicode preservation, directed tail, and bounded portrait/wide bubble geometry.");
    }
}
