package com.peachice.whitedragon;
public final class InventoryDropTest {
    private static void expect(boolean b){if(!b)throw new AssertionError("drop geometry");}
    public static void main(String[] args){
        expect(InventoryDrop.accepts(true,false,200,725,100,650,140,120,8));
        expect(InventoryDrop.accepts(true,false,98,650,100,650,140,120,8));
        expect(!InventoryDrop.accepts(true,false,88,650,100,650,140,120,8));
        expect(!InventoryDrop.accepts(true,true,200,725,100,650,140,120,8));
        expect(!InventoryDrop.accepts(false,false,200,725,100,650,140,120,8));
        expect(!InventoryDrop.accepts(true,false,100,650,100,650,1,1,8));
        expect(!InventoryDrop.accepts(true,false,Float.NaN,650,100,650,140,120,8));
        expect(TouchZones.poseClassify(2,2,.22f,.72f)==TouchZones.HEAD);
        expect(TouchZones.poseClassify(2,2,.62f,.75f)==TouchZones.BELLY);
        expect(TouchZones.poseClassify(2,2,.75f,.60f)==TouchZones.WING);
        expect(TouchZones.poseClassify(2,2,.22f,.24f)==TouchZones.NONE);
        expect(TouchZones.poseClassify(3,1,.35f,.63f)==TouchZones.WING);
        java.util.Random r=new java.util.Random(33);
        for(int i=0;i<10000;i++){
            int x=r.nextInt(1000),y=r.nextInt(2600),w=2+r.nextInt(400),h=2+r.nextInt(400);
            expect(InventoryDrop.accepts(true,false,x+w*.5f,y+h*.5f,x,y,w,h,8));
            expect(!InventoryDrop.accepts(true,false,x-20,y+h*.5f,x,y,w,h,8));
        }
        System.out.println("InventoryDropTest: 10,000 randomized screen drop targets, invisible/resting and invalid pointer rejected.");
    }
}
