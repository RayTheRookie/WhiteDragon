package com.peachice.whitedragon;
public class InventoryTest {
 static void require(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  long now=10000000L;
  CareModel c=new CareModel();c.coins=5000000;c.fullness=10;c.cleanliness=30;
  require(CareModel.NAME.length==CareModel.PRICE.length&&CareModel.NAME.length==CareModel.FOOD_TIER.length&&CareModel.NAME.length==CareModel.FOOD_KIND.length&&CareModel.NAME.length==CareModel.HEAL.length&&CareModel.NAME.length==CareModel.FOOD.length,"arrays");
  require(CareModel.STORE_NAME.length==CareModel.STORE_PRICE.length&&CareModel.STORE_NAME.length==CareModel.STORE_TIER.length&&CareModel.STORE_NAME.length==CareModel.STORE_ANIMATION.length&&CareModel.STORE_NAME.length==CareModel.STORE_GAIN.length&&CareModel.STORE_NAME.length==CareModel.STORE_KIND.length,"store arrays");
  int cash=c.coins,full=c.fullness,clean=c.cleanliness;
  require(c.purchaseFood(0)==1&&c.foodBag[0]==1&&c.coins==cash-CareModel.PRICE[0]&&c.fullness==full,"food purchase");
  require(c.purchaseFood(13)==-1&&c.purchaseStore(13)==-1&&c.purchaseFood(-1)==-1,"tier lock");
  cash=c.coins;require(c.purchaseStore(0)==1&&c.storeBag[0]==1&&c.cleanliness==clean&&c.coins==cash-CareModel.STORE_PRICE[0],"soap purchase");
  cash=c.coins;require(c.useStore(0,now)==1&&c.cleanliness>clean&&c.storeBag[0]==0&&c.coins==cash,"soap use");
  require(c.useStore(0,now)==0,"no duplicate soap");
  c.fullness=99;require(c.useFood(0,false,now)==2&&c.foodBag[0]==1,"confirm no consume");
  require(c.useFood(0,true,now)==3&&c.foodBag[0]==0&&c.coins==cash,"forced overfeed");
  require(c.useFood(0,true,now)==0,"no duplicate food");
  c.tier=3;int idx=CareModel.NAME.length-1;require(c.purchaseFood(idx)==1,"unlock drinks");require(c.useFood(idx,false,now)==4&&c.foodBag[idx]==1,"rest no consume");
  now+=100000;c.fullness=0;cash=c.coins;require(c.useFood(idx,false,now)==1&&c.foodBag[idx]==0&&c.coins==cash,"drink use");
  for(int i=0;i<CareModel.MAX_STACK;i++)require(c.purchaseFood(9)==1,"stack buys");
  cash=c.coins;require(c.purchaseFood(9)==-2&&c.coins==cash&&c.foodBag[9]==CareModel.MAX_STACK,"stack cap");
  c.coins=0;require(c.purchaseStore(0)==0&&c.storeBag[0]==0,"not enough");
  require(CareModel.stack(-1)==0&&CareModel.stack(1000)==99,"load clamp");
  System.out.println("InventoryTest passed: tier gates, all arrays, purchase vs use, stacking/trust levels, failed use and overfeed confirmation atomically preserve items.");
 }
}
