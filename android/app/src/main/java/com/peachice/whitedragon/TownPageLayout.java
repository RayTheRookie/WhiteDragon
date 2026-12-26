package com.peachice.whitedragon;

/** Shared arithmetic for Android's aspect-preserving full-bleed district illustrations. */
final class TownPageLayout {
    private TownPageLayout(){}
    /** Keep expanded attributes in their own strip while preserving room for artwork. */
    static int hudDetailDp(int widthDp,int heightDp){
        if(widthDp>=480)return 86;
        return Math.min(144,Math.max(100,heightDp/3));
    }
    static int bannerHeight(int width,int artW,int artH){
        if(width<=0)return 0;
        if(artW<=0||artH<=0){artW=3;artH=1;}
        return (int)Math.max(1,Math.min(Integer.MAX_VALUE,Math.round((double)width*artH/artW)));
    }
}
