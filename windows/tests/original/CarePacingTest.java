package com.peachice.whitedragon;
final class CarePacingTest{
    static void ok(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        long t=1000000000L;CareModel c=new CareModel();c.fullness=100;c.cleanliness=100;c.mood=95;c.digest(t);
        c.digest(t+3600000);ok(c.fullness==96&&c.cleanliness==98&&c.mood==91,"one quiet hour");
        c.digest(t+3600000+86400000);ok(c.fullness==84&&c.cleanliness==86&&c.mood==79,"bounded offline catch-up");
        CareModel tap=new CareModel();tap.mood=50;
        for(int i=0;i<600;i++)tap.touch(TouchZones.HEAD,t+i*1000);
        ok(tap.affection>=20&&tap.affection<=36&&tap.mood<100,"ten minutes tapping grows without maxing");
        CareModel high=new CareModel();high.affection=80;
        high.gainAffection(1);ok(high.affection==80,"late progression not instant");high.gainAffection(1);ok(high.affection==81,"fraction persists");
        CareModel learn=new CareModel();learn.fullness=100;
        for(int i=0;i<600;i++)learn.activityTick(CareModel.READ,1000,t+i*1000);
        ok(learn.knowledge==20&&learn.fullness>80,"study earns gradually, not instant mastery");
        CareModel a=new CareModel();a.fullness=100;a.mood=60;
        for(int i=0;i<10;i++)a.settleGame(0,20,10,20000,true,0,1);
        ok(a.affection<25&&a.mood<100&&a.coins>CareModel.START_TOKEN,"game stat pace without altering earnings");
        System.out.println("CarePacingTest passed: slow rest, offline caps, touch growth, mastery, study, game rewards.");
    }
}
