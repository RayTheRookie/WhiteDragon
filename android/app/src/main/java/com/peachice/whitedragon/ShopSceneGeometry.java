package com.peachice.whitedragon;

/** The seven independent targets in the original supermarket painting.
 * Coordinates are normalized to the uncropped scene, never to the screen. */
final class ShopSceneGeometry {
    static final int FOOD=0,DRINK=1,BATH=2,GIFT=3,SUPPLY=4,STYLE=5,CHECKOUT=6,CLERK=7;
    static final String[] LABEL={"美味货架","饮品冰柜","沐浴洗护","礼品专区","原料工具","气泡字体","回收收银","小龙收银员"};
    // left, top, right, bottom, label center X, label baseline Y.
    static final float[][] ZONES={
        {0f,.235f,.326f,.457f,.175f,.268f},
        {0f,.457f,.366f,.708f,.195f,.489f},
        {.658f,.235f,1f,.457f,.824f,.268f},
        {.612f,.457f,1f,.708f,.797f,.49f},
        {.008f,.708f,.400f,.956f,.201f,.721f},
        {.58f,.708f,.992f,.956f,.786f,.723f},
        {.306f,.246f,.695f,.354f,.507f,.329f},
        {.342f,.106f,.668f,.246f,.50f,.19f}
    };
    static final float[][] WIDE_ZONES={
        {.025f,.10f,.322f,.49f,.173f,.157f},
        {.015f,.49f,.254f,.947f,.142f,.548f},
        {.678f,.10f,.980f,.49f,.826f,.157f},
        {.735f,.49f,.980f,.947f,.856f,.548f},
        {.266f,.50f,.477f,.925f,.368f,.553f},
        {.508f,.50f,.728f,.94f,.609f,.553f},
        {.337f,.349f,.662f,.483f,.50f,.441f},
        {.352f,.163f,.658f,.349f,.50f,.26f}
    };
    static float[][] zones(boolean wide){return wide?WIDE_ZONES:ZONES;}
    static int hit(float x,float y){return hit(x,y,false);}
    static int hit(float x,float y,boolean wide){
        float[][] zones=zones(wide);
        for(int i=zones.length-1;i>=0;i--){float[] z=zones[i];if(x>=z[0]&&x<=z[2]&&y>=z[1]&&y<=z[3])return i;}
        return -1;
    }
    static int productShelf(boolean food,int item){
        return food?(CareModel.FOOD_KIND[item]==4?DRINK:FOOD):(CareModel.STORE_KIND[item]==0?BATH:GIFT);
    }
    static float fitWidth(float w,float h,float aspect){return Math.max(1,Math.min(w,h*aspect));}
}
