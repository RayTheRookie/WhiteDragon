package com.peachice.whitedragon;
public final class InventoryGestureTest{
    private static void expect(boolean ok){if(!ok)throw new AssertionError("inventory gesture");}
    public static void main(String[] args){
        InventoryGesture g=new InventoryGesture();
        g.begin(5,100,100,8);expect(!g.move(5,104,103));expect(g.finish(5,105,102)==InventoryGesture.TAP);
        g.begin(5,100,100,8);expect(g.move(5,120,100));expect(g.dragging());expect(!g.move(5,150,300));expect(g.finish(5,300,400)==InventoryGesture.DROP);
        g.begin(5,100,100,8);g.move(5,120,100);g.cancel();expect(g.finish(5,200,300)==InventoryGesture.CANCEL);
        g.begin(5,100,100,8);expect(!g.move(2,200,300));expect(g.finish(2,200,300)==InventoryGesture.CANCEL);
        g.begin(5,100,100,8);expect(g.finish(5,200,300)==InventoryGesture.CANCEL);
        g.begin(5,100,100,8);g.move(5,120,100);expect(g.finish(5,Float.NaN,300)==InventoryGesture.CANCEL);
        java.util.Random random=new java.util.Random(38);
        for(int i=0;i<10000;i++){float x=random.nextInt(1000),y=random.nextInt(2000);g.begin(0,x,y,8);expect(g.move(0,x+9,y));expect(g.finish(0,x,y)==InventoryGesture.DROP);}
        System.out.println("InventoryGestureTest: tap opens details, drag/drop distinct, invalid pointer/cancel rejected; 10,000 gesture fixtures.");
    }
}
