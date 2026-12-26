package com.peachice.whitedragon;

/** Local game-only cosmetic ownership and equipment. No real purchases. */
final class Cosmetics {
    static final String[] SKIN_NAMES={"白紫雾璃","墨线漫画","皇家皇冠","薄荷花园","紫星幻语","草莓糖果"};
    static final int[] SKIN_PRICE={0,6000,9000,7000,10000,12000};
    static final String[] FONT_NAMES={"默认可爱体","俏皮方体","书卷小薇体","奶糖圆圆体","悠哉手绘体","像素圆圆体"};
    static final int[] FONT_PRICE={0,3000,5000,5000,6000,6000};
    int ownedSkins=1, ownedFonts=1, skin=0, font=0;

    private static boolean valid(boolean isSkin,int id){
        return id>=0 && id<(isSkin?SKIN_NAMES.length:FONT_NAMES.length);
    }
    boolean owns(boolean isSkin,int id){
        return valid(isSkin,id) && (id==0 || (((isSkin?ownedSkins:ownedFonts)&(1<<id))!=0));
    }
    private static int sanitizeMask(int mask,int count){
        return mask<0?1:(mask&((1<<count)-1))|1;
    }
    void load(int ownedSkins,int ownedFonts,int skin,int font){
        this.ownedSkins=ownedSkins;
        this.ownedFonts=ownedFonts;
        this.skin=skin;
        this.font=font;
        sanitize();
    }
    void sanitize(){
        ownedSkins=sanitizeMask(ownedSkins,SKIN_NAMES.length);
        ownedFonts=sanitizeMask(ownedFonts,FONT_NAMES.length);
        if(!owns(true,skin))skin=0;
        if(!owns(false,font))font=0;
    }
    /** Returns -1 invalid, 0 insufficient, 1 bought and equipped, or 2 equipped an owned item. */
    int purchaseOrEquip(CareModel care,boolean isSkin,int id){
        if(!valid(isSkin,id)||care==null)return -1;
        sanitize();
        boolean owned=owns(isSkin,id);
        if(!owned){
            int price=(isSkin?SKIN_PRICE:FONT_PRICE)[id];
            if(care.coins<price)return 0;
            care.coins-=price;
            if(isSkin)ownedSkins|=1<<id;
            else ownedFonts|=1<<id;
        }
        if(isSkin)skin=id;
        else font=id;
        return owned?2:1;
    }
}
