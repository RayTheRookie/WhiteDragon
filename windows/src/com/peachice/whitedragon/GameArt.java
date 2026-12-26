package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
/** Two small game-only immutable atlases; decode once off the UI thread on normal startup. */
final class GameArt {
 private static final Map<String,Bitmap> cache=new HashMap<>();
 private static boolean preloading;
 static synchronized Bitmap get(Context c,String name){
  Bitmap b=cache.get(name);if(b!=null)return b;
  try(InputStream in=c.getAssets().open(name)){b=ScenePalette.quiet(BitmapFactory.decodeStream(in),name);if(b!=null)cache.put(name,b);return b;}catch(Exception ignored){return null;}
 }
 static synchronized void preload(Context c){
  if(preloading)return;preloading=true;
  Thread thread=new Thread(()->{get(c,"flight.webp");get(c,"ski.webp");},"dragon-game-art");
  thread.setDaemon(true);thread.setPriority(Thread.MIN_PRIORITY);thread.start();
 }
}
