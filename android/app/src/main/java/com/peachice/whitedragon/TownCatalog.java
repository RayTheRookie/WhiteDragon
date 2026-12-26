package com.peachice.whitedragon;
import java.util.*;
/** Routes stable inventory and game IDs into themed UI sections without duplicating model rules. */
final class TownCatalog {
    static List<Integer> food(boolean drinks){
        List<Integer> ids=new ArrayList<>();
        for(int tier=0;tier<4;tier++)for(int i=0;i<CareModel.FOOD_KIND.length;i++)if(CareModel.FOOD_TIER[i]==tier&&(CareModel.FOOD_KIND[i]==4)==drinks)ids.add(i);
        return ids;
    }
    static List<Integer> goods(boolean baths){
        List<Integer> ids=new ArrayList<>();
        for(int tier=0;tier<4;tier++)for(int i=0;i<CareModel.STORE_KIND.length;i++)if(CareModel.STORE_TIER[i]==tier&&(CareModel.STORE_KIND[i]==0)==baths)ids.add(i);
        return ids;
    }
    static List<Integer> games(int tier){
        List<Integer> ids=new ArrayList<>();
        for(int i=0;i<CareModel.GAME_COUNT;i++)if(CareModel.gameTier(i)==tier)ids.add(i);
        return ids;
    }
}
