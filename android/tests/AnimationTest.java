package com.peachice.whitedragon;
import java.util.Random;
public final class AnimationTest{
 public static void main(String[] args){
  AnimationController a=new AnimationController(new Random(42));
  for(int k=0;k<50000;k++){
   int row=a.row(),fr=a.frame();
   if(row<0||row>=AnimationController.COUNTS.length||fr<0||fr>=AnimationController.COUNTS[row]||a.delay()<=0)throw new AssertionError("invalid frame");
   a.advance();
   if(a.row()!=row&&a.frame()!=0)throw new AssertionError("nonneutral transition");
  }
  for(int row:new int[]{3,4,6,7,8}){
    a.play(row,2);int count=AnimationController.COUNTS[row]*2;
    for(int i=0;i<count;i++){if(a.row()!=row||a.frame()!=i%AnimationController.COUNTS[row])throw new AssertionError("gesture/loop");a.advance();}
    if(a.row()!=0||a.frame()!=0)throw new AssertionError("gesture returns neutral");
  }
  a.walk(true);for(int i=0;i<40;i++){if(a.row()!=1||a.frame()!=i%8)throw new AssertionError("walk right");a.advance();}
  a.walk(false);for(int i=0;i<40;i++){if(a.row()!=2||a.frame()!=i%8)throw new AssertionError("walk left");a.advance();}
  a.wave();if(a.row()!=3||a.frame()!=0)throw new AssertionError("wave");
  a.pause();for(int i=0;i<100;i++)a.advance();if(a.row()!=0||a.frame()!=0)throw new AssertionError("pause");
  a.resume();a.advance();if(a.frame()!=1)throw new AssertionError("resume");
  if(AnimationController.clamp(-2,0,10)!=0||AnimationController.clamp(20,0,10)!=10||AnimationController.clamp(5,0,10)!=5||AnimationController.clamp(2,4,1)!=4)throw new AssertionError("clamp");
  a.play(4,1);a.advance();a.requestGesture(3,1);
  if(a.row()!=4||a.frame()!=1)throw new AssertionError("gesture interrupted mid-air");
  for(int i=1;i<AnimationController.COUNTS[4];i++)a.advance();
  if(a.row()!=3||a.frame()!=0)throw new AssertionError("queued gesture missed neutral endpoint");
  TiltModel tilt=new TiltModel();tilt.gravity(0,0,0);
  for(int i=0;i<100;i++)tilt.step(.033f);
  if(tilt.vx!=0||tilt.vy!=0)throw new AssertionError("flat phone drifts");
  tilt.gravity(-9,0,0);for(int i=0;i<100;i++)tilt.step(.033f);
  if(tilt.vx<0||Math.abs(tilt.vx)>125.1)throw new AssertionError("tilt cap");
  tilt.reset();tilt.gravity(0,9,1);for(int i=0;i<100;i++)tilt.step(.033f);
  if(tilt.vx<=0||Math.abs(tilt.vx)>125.1)throw new AssertionError("rotation mapping");
  tilt.reset();tilt.gravity(Float.NaN,Float.POSITIVE_INFINITY,0);tilt.step(.033f);
  if(tilt.vx!=0||tilt.vy!=0)throw new AssertionError("nonfinite sensor");
  Random r=new Random(123);
  for(int k=0;k<20000;k++){
   int l=r.nextInt(50),t=r.nextInt(90),w=240+r.nextInt(1100),h=210+r.nextInt(1800);
   int pref=80+r.nextInt(300),pw=k%3==0?0:190+r.nextInt(250),ph=k%3==0?0:44+r.nextInt(280);
   OverlayGeometry g=OverlayGeometry.compute(l,t,l+w,t+h,r.nextInt(w+300)-100,r.nextInt(h+300)-100,pref,pw,ph,5);
   if(g.x<l||g.y<t||g.x+g.w>l+w||g.y+g.h>t+h||g.petX<0||g.petY<0||g.petX+g.petW>g.w||g.petY+g.petH>g.h)throw new AssertionError("overlay outside screen");
   OverlayGeometry pet=OverlayGeometry.compute(l,t,l+w,t+h,g.x,g.y,pref,0,0,0);
   PanelGeometry panel=PanelGeometry.compute(l,t,l+w,t+h,pet.x,pet.y,pet.petW,pet.petH,Math.max(1,pw),Math.max(1,ph),5);
   if(panel.x<l||panel.y<t||panel.x+panel.w>l+w||panel.y+panel.h>t+h)throw new AssertionError("separate panel outside bounds");
   OverlayGeometry after=OverlayGeometry.compute(l,t,l+w,t+h,pet.x,pet.y,pref,0,0,0);
   if(after.x!=pet.x||after.y!=pet.y||after.w!=pet.w||after.h!=pet.h)throw new AssertionError("bubble moved pet");
   if(g.panelH>0&&g.panelW>0){
    if(g.panelX<0||g.panelY<0||g.panelX+g.panelW>g.w||g.panelY+g.panelH>g.h)throw new AssertionError("panel outside overlay");
    if(g.panelY<g.petY+g.petH&&g.petY<g.panelY+g.panelH)throw new AssertionError("overlap");
   }
  }
  System.out.println("PASS: 50,000 frames, gesture loops, gaits, pause, clamp, 20,000 randomized overlay layouts and independent panels; queued gestures and tilt sensor remapping.");
 }
}
