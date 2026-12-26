package com.peachice.whitedragon;

public final class CosmeticsTest {
    static void require(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        CareModel c=new CareModel();
        Cosmetics x=new Cosmetics();
        require(Cosmetics.SKIN_NAMES.length==6&&Cosmetics.SKIN_NAMES.length==Cosmetics.SKIN_PRICE.length,"skin catalog");
        require(Cosmetics.FONT_NAMES.length==6&&Cosmetics.FONT_NAMES.length==Cosmetics.FONT_PRICE.length,"font catalog");
        require(x.skin==0&&x.font==0&&x.owns(true,0)&&x.owns(false,0),"defaults");
        require(x.ownedSkins==1&&x.ownedFonts==1,"default ownership");
        c.coins=0;
        require(x.purchaseOrEquip(c,true,0)==2&&x.purchaseOrEquip(c,false,0)==2,"free equip");
        require(x.purchaseOrEquip(c,true,-1)==-1&&x.purchaseOrEquip(c,false,6)==-1&&x.purchaseOrEquip(c,true,6)==-1&&x.purchaseOrEquip(c,true,Integer.MAX_VALUE)==-1,"invalid id");
        require(!x.owns(true,32)&&!x.owns(false,-32),"no bit alias");
        require(x.purchaseOrEquip(c,true,1)==0&&!x.owns(true,1)&&x.skin==0&&c.coins==0,"no funds, no mutations");
        int[] masks=new int[2];
        for(boolean isSkin:new boolean[]{true,false}){
            int[] prices=isSkin?Cosmetics.SKIN_PRICE:Cosmetics.FONT_PRICE;
            for(int id=1;id<prices.length;id++){
                c.coins=prices[id]-1;
                int equipped=isSkin?x.skin:x.font;
                require(x.purchaseOrEquip(c,isSkin,id)==0&&!x.owns(isSkin,id)&&c.coins==prices[id]-1&&(isSkin?x.skin:x.font)==equipped,"insufficient");
                c.coins=prices[id];
                require(x.purchaseOrEquip(c,isSkin,id)==1&&x.owns(isSkin,id)&&c.coins==0&&(isSkin?x.skin:x.font)==id,"exact funds");
                require(x.purchaseOrEquip(c,isSkin,0)==2&&x.purchaseOrEquip(c,isSkin,id)==2&&c.coins==0,"re-equip without charge");
            }
            masks[isSkin?0:1]=(1<<prices.length)-1;
        }
        require(x.ownedSkins==masks[0]&&x.ownedFonts==masks[1],"all owned");
        require(x.skin==5&&x.font==5,"equipment independently tracked");
        Cosmetics y=new Cosmetics();
        y.load(x.ownedSkins,x.ownedFonts,x.skin,x.font);
        require(y.ownedSkins==x.ownedSkins&&y.ownedFonts==x.ownedFonts&&y.skin==x.skin&&y.font==x.font,"save roundtrip");
        y.load(63,31,5,4);
        require(y.skin==5&&y.font==4&&y.ownedFonts==31&&!y.owns(false,5),"previous save preserves all five fonts; appended font not granted");
        y.load(0,0,5,5);
        require(y.ownedSkins==1&&y.ownedFonts==1&&y.skin==0&&y.font==0,"missing ownership repair");
        y.load(-1,-1,1,1);
        require(y.ownedSkins==1&&y.ownedFonts==1&&y.skin==0&&y.font==0,"negative mask corruption");
        y.load((1<<4)|(1<<30),(1<<3)|(1<<29),4,3);
        require(y.ownedSkins==17&&y.ownedFonts==9&&y.skin==4&&y.font==3,"strip unknown bits, preserve known");
        y.load(17,9,32,Integer.MIN_VALUE);
        require(y.skin==0&&y.font==0&&y.ownedSkins==17&&y.ownedFonts==9,"invalid equipment reset");
        c.coins=-1;
        require(y.purchaseOrEquip(c,true,1)==0&&c.coins==-1&&!y.owns(true,1),"negative funds cannot purchase");
        System.out.println("CosmeticsTest passed: defaults, both catalogs, independent equipping, no double charge, insufficient/invalid IDs and corruption repair.");
    }
}
