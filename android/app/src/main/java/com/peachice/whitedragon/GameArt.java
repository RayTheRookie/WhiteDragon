package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import java.io.InputStream;

/** Bounded cache for artwork loaded at native mini-game entry, never in the drawing loop. */
final class GameArt {
    private static final int LIMIT_BYTES=32*1024*1024;
    private static final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(LIMIT_BYTES){
        @Override protected int sizeOf(String name,Bitmap image){return image.getAllocationByteCount();}
    };
    static synchronized Bitmap get(Context context,String name){
        Bitmap cached=cache.get(name);
        if(cached!=null&&!cached.isRecycled())return cached;
        try(InputStream in=context.getAssets().open(name)){
            BitmapFactory.Options options=new BitmapFactory.Options();options.inMutable=ScenePalette.role(name)!=ScenePalette.NONE;Bitmap image=ScenePalette.quiet(BitmapFactory.decodeStream(in,null,options),name);
            if(image!=null)cache.put(name,image);
            return image;
        }catch(Exception ignored){return null;}
    }
}
