package com.peachice.whitedragon;
/** Normalized hit regions for the neutral chibi sprite (including transparent margins). */
final class TouchZones{
 // 0..7 retain legacy meanings. 8 is the new belly input; 9..14 are reaction-only codes.
 static final int NONE=0,HEAD=1,HORN=2,WING=3,TAIL=4,FEET=5,BODY=6,ANNOYED=7,BELLY=8;
 static final int HORN_HAPPY=9,BELLY_HAPPY=10,BELLY_SHY=11,WING_HAPPY=12,TAIL_HAPPY=13,FEET_HAPPY=14;
 static boolean isInput(int zone){return zone>=HEAD&&zone<=BODY||zone==BELLY;}
 static int poseClassify(int row,int frame,float x,float y){
  if(!Float.isFinite(x)||!Float.isFinite(y))return NONE;
  if(row==2&&(frame==1||frame==2)){
   if(x<.06f||x>.96f||y<.42f||y>.94f)return NONE;
   if(x<.40f&&y<.60f)return HORN;
   if(x<.50f)return HEAD;
   if(x>.85f)return TAIL;
   if(y>.82f&&x>.61f)return FEET;
   if(y<.67f)return WING;
   return BELLY;
  }
  if(row==3&&(frame==1||frame==2)){
   if(x<.08f||x>.92f||y<.035f||y>.985f)return NONE;
   if(y<.2f)return HORN;
   if(y<.53f)return HEAD;
   if(y<.75f)return WING;
   if(x<.42f&&y>.70f)return TAIL;
   if(y>.84f)return FEET;
   return BODY;
  }
  return classify(x,y);
 }
 static int classify(float x,float y){
  if(!Float.isFinite(x)||!Float.isFinite(y)||x<.08f||x>.92f||y<.035f||y>.985f)return NONE;
  if(y<.21f&&(x<.42f||x>.58f))return HORN;
  if(y<.49f&&x>=.20f&&x<=.80f)return HEAD;
  if(y>=.42f&&y<=.74f&&(x<.34f||x>.68f))return WING;
  if(y>.70f&&x>.67f)return TAIL;
  if(y>.84f&&x>=.30f&&x<=.67f)return FEET;
  // Center of the dress; the wings, curled tail and shoes always win overlaps.
  if(y>=.55f&&y<=.79f&&x>=.34f&&x<=.68f)return BELLY;
  return BODY;
 }
}
