package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

/** Bundled immutable scene art, shared while any live view references it.
 * Weak values do not retain native pixel storage after all consumers disappear. */
final class CasinoSceneBitmapCache {
    private static final Map<String,WeakReference<Bitmap>> images=new HashMap<>();
    private CasinoSceneBitmapCache(){}
    static synchronized Bitmap load(Context context,String asset){
        WeakReference<Bitmap> ref=images.get(asset);
        Bitmap existing=ref==null?null:ref.get();
        if(existing!=null&&!existing.isRecycled())return existing;
        if(ref!=null)images.remove(asset);
        try(InputStream in=context.getAssets().open(asset)){
            BitmapFactory.Options options=new BitmapFactory.Options();options.inScaled=false;
            options.inMutable=ScenePalette.role(asset)!=ScenePalette.NONE;Bitmap decoded=ScenePalette.quiet(BitmapFactory.decodeStream(in,null,options),asset);
            if(decoded!=null&&!decoded.isRecycled())images.put(asset,new WeakReference<>(decoded));
            return decoded;
        }catch(Exception ignored){return null;}
    }
    static boolean isCasinoAsset(String asset){
        return asset.startsWith("poker_")||asset.startsWith("slots_")||asset.startsWith("dice_")
                ||asset.startsWith("blackjack_")||asset.startsWith("roulette_");
    }
}