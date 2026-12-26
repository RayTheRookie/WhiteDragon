package com.peachice.whitedragon;
final class ProgressionTest {
    static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        long t=1_000_000L;
        int[] tiers={0,0,0,0,0,0,3,3,1,2,2,2,1};
        for(int tier=0;tier<4;tier++){
            CareModel current=new CareModel();current.tier=tier;
            req(current.bestScores.length==13,"expanded stable score IDs");
            for(int mode=0;mode<13;mode++)req(CareModel.gameTier(mode)==tiers[mode]&&current.gameUnlocked(mode)==(tier>=tiers[mode]),"tier matrix "+tier+"/"+mode);
            req(!current.gameUnlocked(-1)&&!current.gameUnlocked(13),"invalid modes denied");
        }
        CareModel rescue=new CareModel();rescue.tier=1;rescue.coins=0;
        req(!rescue.settleGame(12,100,0,20000,false,0,1).any(),"idle/aborted rescue does not reward");
        req(rescue.settleGame(12,100,10,20000,true,0,1).token==5000&&rescue.bestScores[12]==100,"rescue bounded Go round and score");
        for(int n=0;n<20;n++)rescue.settleGame(12,100,10,20000,true,0,1);
        req(rescue.gameTokensToday==30000,"rescue Go daily cap");
        CareModel c=new CareModel();
        req(c.tierName().equals("Free")&&c.cleanliness==100,"legacy defaults");
        req(c.gameUnlocked(0)&&!c.gameUnlocked(6)&&!c.gameUnlocked(-1)&&!c.gameUnlocked(12),"Free gates");
        for(int i=0;i<3;i++){
            c.coins=CareModel.MAX_TOKEN;c.affection=99;c.knowledge=100;
            req(!c.upgrade(),"affection gate");
            c.affection=100;c.knowledge=99;req(!c.upgrade(),"knowledge gate");
            c.knowledge=100;c.coins=c.upgradeCost()-1;req(!c.upgrade(),"balance gate");
            c.coins=c.upgradeCost()+750;req(c.upgrade(),"upgrade succeeds");
            req(c.tier==i+1&&c.affection==0&&c.knowledge==0&&c.coins==750,"atomic charge and reset");
            req(c.affectionTier()==CareModel.VERY_HIGH&&c.effectiveAffection()==c.tier*100,"trust carried forward");
            req(!c.upgrade(),"repeat upgrade denied");
            for(int j=0;j<c.tier;j++){c.gainAffection(1);c.gainKnowledge(1);}
            req(c.affection==0&&c.knowledge==0,"higher level slower");
            c.gainAffection(1);c.gainKnowledge(1);req(c.affection==1&&c.knowledge==1,"fraction credits accrue");
            req(c.gameUnlocked(i==0?12:i==1?10:7),"new game unlocked");
        }
        req(c.tierName().equals("Pro")&&!c.canUpgrade()&&c.upgradeCost()==0,"max tier");
        c.coins=CareModel.MAX_TOKEN;c.cleanliness=20;c.lastClean=t;
        c.digest(t+3600000);req(c.cleanliness==18,"timed hygiene");
        req(c.buy(6,t+3600000)==1&&c.cleanliness==100,"bath cleans");
        c.affection=0;req(c.buy(7,t+3600000)==1&&c.affection==9,"gift scales");
        CareModel free=new CareModel();
        req(free.buy(7,t)==-1&&free.feed(8,false,t)==5,"locked goods");
        req(!free.settleGame(6,100,20,30000,true,0,1).any(),"locked game cannot generate rewards");
        c.coins=0;CareModel.GameResult r=c.settleGame(11,999999,60,30000,true,0,1);
        req(r.token==10000&&c.bestScores[11]==999999&&r.knowledge>0,"tier cap and new score");
        for(int n=0;n<20;n++)c.settleGame(11,999999,60,30000,true,0,1);
        req(c.gameTokensToday==60000,"tier daily cap");
        System.out.println("ProgressionTest passed: 3 atomic upgrades, scaled progression, 13 games, store and hygiene gates, daily Token caps.");
    }
}
