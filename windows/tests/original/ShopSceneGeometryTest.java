package com.peachice.whitedragon;
public final class ShopSceneGeometryTest {
    static void check(boolean c,String msg){if(!c)throw new AssertionError(msg);}
    public static void main(String[] args){
        for(boolean wide:new boolean[]{false,true}){
            float[][] zones=ShopSceneGeometry.zones(wide);
            for(int i=0;i<zones.length;i++){float[] z=zones[i];
                check(z[0]>=0&&z[1]>=0&&z[2]<=1&&z[3]<=1,"bounds");check(ShopSceneGeometry.hit((z[0]+z[2])/2,(z[1]+z[3])/2,wide)==i,"region "+i);}
            check(ShopSceneGeometry.hit(-.1f,.5f,wide)==-1,"outside");
        }
        for(int i=0;i<CareModel.FOOD_KIND.length;i++)check(TownCatalog.food(CareModel.FOOD_KIND[i]==4).contains(i),"food catalog");
        for(int i=0;i<CareModel.STORE_KIND.length;i++)check(TownCatalog.goods(CareModel.STORE_KIND[i]==0).contains(i),"goods catalog");
        check(ShopSceneGeometry.productShelf(true,0)==ShopSceneGeometry.FOOD,"cookie");
        check(ShopSceneGeometry.fitWidth(500,500,.8f)==400,"aspect fitting");
        System.out.println("PASS all 8 portrait/wide targets, category completeness and uncropped scene fitting");
    }
}
