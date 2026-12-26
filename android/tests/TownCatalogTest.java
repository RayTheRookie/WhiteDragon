package com.peachice.whitedragon;
import java.util.*;
public final class TownCatalogTest {
    private static void require(boolean b){if(!b)throw new AssertionError("town catalog");}
    private static void partition(List<Integer> a,List<Integer> b,int n){
        Set<Integer> union=new HashSet<>();for(int i:a)require(i>=0&&i<n&&union.add(i));for(int i:b)require(i>=0&&i<n&&union.add(i));require(union.size()==n);
    }
    private static void sorted(List<Integer> items,int[] tiers){
        int lastTier=-1,lastId=-1;
        for(int id:items){require(tiers[id]>=lastTier&&(tiers[id]>lastTier||id>lastId));lastTier=tiers[id];lastId=id;}
    }
    public static void main(String[] args){
        partition(TownCatalog.food(true),TownCatalog.food(false),CareModel.NAME.length);
        partition(TownCatalog.goods(true),TownCatalog.goods(false),CareModel.STORE_NAME.length);
        sorted(TownCatalog.food(true),CareModel.FOOD_TIER); sorted(TownCatalog.food(false),CareModel.FOOD_TIER);
        sorted(TownCatalog.goods(true),CareModel.STORE_TIER); sorted(TownCatalog.goods(false),CareModel.STORE_TIER);
        require(CareModel.NAME.length==23&&CareModel.STORE_NAME.length==22);
        require(CareModel.NAME[0].equals("饼干")&&CareModel.NAME[14].equals("月光花茶"));
        require(CareModel.STORE_NAME[0].equals("香皂")&&CareModel.STORE_NAME[13].equals("星光音乐盒"));
        for(int i=0;i<CareModel.NAME.length;i++)require(CareModel.productDescription(true,i).length()>=12);
        for(int i=0;i<CareModel.STORE_NAME.length;i++)require(CareModel.productDescription(false,i).length()>=12);
        require(CareModel.productDescription(false,-1).isEmpty()&&CareModel.productDescription(true,23).isEmpty());
        for(int tier=0;tier<4;tier++){
            long now=10000000L;int count=0;
            for(int foodIndex=15;foodIndex<23;foodIndex++)if(CareModel.FOOD_TIER[foodIndex]==tier){
                count++;
                CareModel care=new CareModel();care.coins=CareModel.MAX_TOKEN;care.tier=Math.max(0,tier-1);
                if(tier>0)require(care.purchaseFood(foodIndex)==-1);
                care.tier=tier;care.fullness=0;care.health=0;
                int coins=care.coins;
                require(care.purchaseFood(foodIndex)==1&&care.foodBag[foodIndex]==1&&care.coins==coins-CareModel.PRICE[foodIndex]&&care.fullness==0);
                require(care.useFood(foodIndex,false,now)==1&&care.foodBag[foodIndex]==0&&care.fullness==CareModel.FOOD[foodIndex]&&care.health==CareModel.HEAL[foodIndex]);
            }
            for(int goodsIndex=14;goodsIndex<22;goodsIndex++)if(CareModel.STORE_TIER[goodsIndex]==tier){
                count++;
                CareModel care=new CareModel();care.coins=CareModel.MAX_TOKEN;care.tier=Math.max(0,tier-1);
                if(tier>0)require(care.purchaseStore(goodsIndex)==-1);
                care.tier=tier;care.cleanliness=care.affection=0;
                int coins=care.coins;
                require(care.purchaseStore(goodsIndex)==1&&care.storeBag[goodsIndex]==1&&care.coins==coins-CareModel.STORE_PRICE[goodsIndex]&&care.cleanliness==0&&care.affection==0);
                require(care.useStore(goodsIndex,now)==1&&care.storeBag[goodsIndex]==0);
                if(CareModel.STORE_KIND[goodsIndex]==0)require(care.cleanliness==CareModel.STORE_GAIN[goodsIndex]);else require(care.affection==CareModel.STORE_GAIN[goodsIndex]/(tier+1));
            }
            require(count==4);
        }
        Set<Integer> games=new HashSet<>();
        for(int tier=0;tier<4;tier++){List<Integer> list=TownCatalog.games(tier);require(list.size()==new int[]{6,2,3,2}[tier]);for(int m:list){require(CareModel.gameTier(m)==tier&&games.add(m));}}
        require(games.size()==13);
        System.out.println("TownCatalogTest: all 45 products and thirteen games routed exactly once; 4 additions per tier, descriptions, tier locks and consumption checked.");
    }
}
