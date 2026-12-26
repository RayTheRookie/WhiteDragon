package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import java.util.HashMap;
import java.util.Map;

/** Load once on entry; draw prefiltered mip atlases nearest the physical pixel size. */
final class PlatformAdventureArt {
 private final Map<String,Bitmap> images=new HashMap<>();
 static final String[] NAMES={"bg","idle","run1","run2","jump","coin","power","enemy","goal","block_grass","block_flowers","block_stone","button","plus_badge","pro_badge","gemini_enemy","deepseek_enemy","pro_pose","bolt","trap","claude_enemy","bolt_blue","bolt_pink","bolt_gold","bolt_mint"};
 static final String[] MIP_NAMES={"idle","run1","run2","jump","coin","power","enemy"};
 static final String[] POWER_MIP_NAMES={"plus_badge","pro_badge","gemini_enemy","deepseek_enemy","pro_pose","bolt","trap","claude_enemy","bolt_blue","bolt_pink","bolt_gold","bolt_mint"};
 static final int[] MIP_LEVELS={20,24,28,32,36,40,48,52,60,64,72,80,96,112};
 final Bitmap[] mipmaps=new Bitmap[MIP_LEVELS.length],powerMipmaps=new Bitmap[MIP_LEVELS.length];
 PlatformAdventureArt(Context c){
  for(String name:NAMES)images.put(name,GameArt.get(c,"platform_"+name+".png"));
  for(int i=0;i<MIP_LEVELS.length;i++){mipmaps[i]=GameArt.get(c,"platform_mip_"+MIP_LEVELS[i]+".png");powerMipmaps[i]=GameArt.get(c,"platform_power_mip_"+MIP_LEVELS[i]+".png");}
 }
 Bitmap get(String n){return images.get(n);}
 Bitmap getDraw(String n,float physicalSize,Rect area){
  Bitmap original=get(n);if(original==null)return null;
  int slot=-1;for(int i=0;i<MIP_NAMES.length;i++)if(MIP_NAMES[i].equals(n)){slot=i;break;}
  boolean power=false;
  if(slot<0)for(int i=0;i<POWER_MIP_NAMES.length;i++)if(POWER_MIP_NAMES[i].equals(n)){slot=i;power=true;break;}
  if(slot>=0&&physicalSize<=MIP_LEVELS[MIP_LEVELS.length-1]*1.1f){
   int m=0;
   for(int i=1;i<MIP_LEVELS.length;i++)if(Math.abs(MIP_LEVELS[i]-physicalSize)<Math.abs(MIP_LEVELS[m]-physicalSize))m=i;
   Bitmap atlas=power?powerMipmaps[m]:mipmaps[m];
   if(atlas!=null){
    int size=MIP_LEVELS[m],ow=original.getWidth(),oh=original.getHeight();
    int w=ow>=oh?size:Math.max(1,Math.round(size*(float)ow/oh));
    int h=oh>=ow?size:Math.max(1,Math.round(size*(float)oh/ow));
    area.set(slot*size,0,slot*size+w,h);return atlas;
   }
  }
  area.set(0,0,original.getWidth(),original.getHeight());return original;
 }
}
