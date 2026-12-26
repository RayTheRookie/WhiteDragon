package com.peachice.whitedragon;
/** Pure JVM gate + production physics and actual duration care functions. */
public final class MenuMotionPolicyTest{
    static void ok(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        DragonPhysics physics=new DragonPhysics();physics.start(300,400);physics.state=DragonPhysics.IDLE;physics.stroll(1,48);
        float x=physics.x;float before=physics.autoTime;
        for(int i=0;i<8;i++)physics.step(.025f,600,400,0,0,false,MenuMotionPolicy.held(false,false,true));
        ok(physics.x>x&&physics.autoTime<before,"ordinary menu froze physics");
        x=physics.x;physics.step(.025f,600,400,0,0,false,MenuMotionPolicy.held(true,false,true));ok(physics.x==x,"real gesture must still hold");
        physics.step(.025f,600,400,0,0,false,MenuMotionPolicy.held(false,false,false));ok(physics.x>x,"close interrupted trajectory");
        CareModel care=new CareModel();care.fullness=100;care.energy=100;care.health=100;long wall=System.currentTimeMillis();long first=care.readMillis;
        if(!MenuMotionPolicy.pauseTask(false,true))care.activityTick(CareModel.READ,1000,wall);
        ok(care.readMillis>first&&!MenuMotionPolicy.routineSpeech(true),"task clock/ambient speech policy");
        ok(MenuMotionPolicy.pauseTask(true,true)&&MenuMotionPolicy.held(false,true,true)&&MenuMotionPolicy.routineSpeech(false),"gesture and closed-menu behavior");
        System.out.println("PASS Android menu-motion policy: production walk trajectory and task clock continue in menu, true gesture pause retained.");
    }
}
