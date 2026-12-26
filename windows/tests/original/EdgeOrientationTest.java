package com.peachice.whitedragon;
import java.util.Random;
public final class EdgeOrientationTest {
  static void require(boolean b,String s){if(!b)throw new AssertionError(s);}
  public static void main(String[] args){
    require(EdgeOrientation.target(0,-9.8f,0,true)==-90,"right wall, feet right");
    require(EdgeOrientation.target(0,9.8f,0,true)==90,"left wall, feet left");
    require(EdgeOrientation.target(0,0,-9.8f,true)==180,"ceiling");
    require(EdgeOrientation.target(90,0,9.8f,true)==0,"floor");
    require(EdgeOrientation.target(-90,-9.8f,0,false)==0,"tilt disabled");
    require(EdgeOrientation.target(90,.01f,.01f,true)==0,"flat orientation");
    require(EdgeOrientation.target(-90,-5,5.3f,true)==-90,"diagonal hysteresis");
    require(EdgeOrientation.target(0,-5.3f,5,true)==0,"opposite hysteresis");
    require(EdgeOrientation.target(0,-7,4,true)==-90,"clear direction change");
    require(EdgeOrientation.tangent(0,-20,-90)==20,"right-edge face direction");
    for(int from:new int[]{0,90,-90,180})for(int to:new int[]{0,90,-90,180}){
      float a=from;for(int i=0;i<60;i++)a=EdgeOrientation.approach(a,to,1f/60);
      require(a==to,"settles at exact cardinal angle");
    }
    Random r=new Random(28);int a=0;
    for(int i=0;i<100000;i++){a=EdgeOrientation.target(a,r.nextFloat()*20-10,r.nextFloat()*20-10,true);require(a==0||a==90||a==-90||a==180,"cardinal only");}
    System.out.println("PASS: four cardinal support orientations, exact settling, corner hysteresis, wall tangent direction and 100k randomized vectors");
  }
}
