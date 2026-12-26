package com.peachice.whitedragon;
public final class FixedSpriteGeometryTest {
 static void require(boolean b,String s){if(!b)throw new AssertionError(s);}
 public static void main(String[] args){
  for(int size=80;size<=160;size++){
   FixedSpriteGeometry g=FixedSpriteGeometry.compute(size,1080,2400);
   require(g.spriteW==size,"preferred sprite size retained");
   for(int angle=-720;angle<=720;angle++){
    require(FixedSpriteGeometry.rotatedWidth(g.spriteW,g.spriteH,angle)*1.15f<=g.window+.01f,"rotation-safe width");
    require(FixedSpriteGeometry.rotatedHeight(g.spriteW,g.spriteH,angle)*1.15f<=g.window+.01f,"rotation-safe height");
   }
   FixedSpriteGeometry small=FixedSpriteGeometry.compute(size,180,220);
   require(small.window<=180&&small.spriteW<=size,"compact bounds");
  }
  require(FixedSpriteGeometry.sensitivity(0)==.5f&&FixedSpriteGeometry.sensitivity(100)==1&&FixedSpriteGeometry.sensitivity(999)==1.5f,"sensitivity endpoints");
  System.out.println("PASS V2.6 fixed nominal sprite, 116721 orientation fits, compact screen, sensitivity clamp");
 }
}
