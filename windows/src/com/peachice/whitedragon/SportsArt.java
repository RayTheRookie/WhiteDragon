package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import java.util.HashMap;
/** Dedicated sports asset cache; never decodes inside onDraw. */
final class SportsArt {
 private static final HashMap<String,Bitmap> CACHE=new HashMap<>();
 static synchronized Bitmap get(Context context,String name){
  if(CACHE.containsKey(name))return CACHE.get(name);
  Bitmap bitmap=null;
  try(InputStream in=context.getAssets().open(name)){bitmap=BitmapFactory.decodeStream(in);}catch(Exception ignored){}
  CACHE.put(name,bitmap);return bitmap;
 }
}
