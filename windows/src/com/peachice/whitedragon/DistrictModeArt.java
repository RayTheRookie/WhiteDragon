package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Bitmap;

/** On-demand mode illustration sheets, owned by the active district view. */
final class DistrictModeArt {
    private final TownAssets assets;
    private final Bitmap[] temple=new Bitmap[6], casino=new Bitmap[6];
    DistrictModeArt(Context c){assets=new TownAssets(c);}
    Bitmap temple(int index){return cell("temple_mode_icons.webp","town_temple.webp",temple,index);}
    Bitmap casino(int index){return cell("casino_mode_icons.webp","town_casino.webp",casino,index);}
    private Bitmap cell(String file,String fallback,Bitmap[] cache,int index){
        if(index<0||index>=cache.length)return null;
        if(cache[index]!=null)return cache[index];
        Bitmap atlas=assets.image(file);
        if(atlas!=null&&atlas.getWidth()%3==0&&atlas.getHeight()%2==0){
            int w=atlas.getWidth()/3,h=atlas.getHeight()/2;
            if(w>0&&h>0){cache[index]=Bitmap.createBitmap(atlas,(index%3)*w,(index/3)*h,w,h);}
        }
        // Older asset bundles still open the playable district; no blank, untappable mode controls.
        if(cache[index]==null)cache[index]=assets.image(fallback);
        return cache[index];
    }
}
