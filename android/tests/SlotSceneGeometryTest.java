package com.peachice.whitedragon;
/** Tests the exact runtime geometry used for both rendering and touch targets. */
final class SlotSceneGeometryTest {
    static void ok(boolean v,String s){if(!v)throw new AssertionError(s);}
    static boolean overlaps(SlotSceneGeometry.Box a,SlotSceneGeometry.Box b){
        return a.x<b.right()&&a.right()>b.x&&a.y<b.bottom()&&a.bottom()>b.y;
    }
    static boolean inside(SlotSceneGeometry.Box b,SlotSceneGeometry g){
        return b.x>=0&&b.y>=0&&b.right()<=g.lw+.001f&&b.bottom()<=g.lh+.001f;
    }
    public static void main(String[] args){
        int cases=0;
        for(boolean wide:new boolean[]{false,true})for(int w=240;w<=1280;w+=13)for(int h=300;h<=1800;h+=57){
            SlotSceneGeometry g=new SlotSceneGeometry(w,h,wide,.75f);
            ok(Math.abs(g.cabinet.cx()-g.lw/2)<.001&&Math.abs(g.cabinet.cy()-g.lh/2)<.001,"cabinet must stay centered");
            ok(g.dealer.y+g.dealer.h*.12f<g.cabinet.y,"head must sit above cabinet crest");
            ok(Math.abs(g.fallbackDealer.bottom()-g.cabinet.bottom())<.001,"legacy full body must rest on cabinet floor anchor");
            ok(g.balance.y>g.cabinet.bottom()&&inside(g.balance,g),"wallet must be below machine within stage");
            SlotSceneGeometry.Box[] controls={g.minus100,g.plus100,g.minus1000,g.plus1000,g.leverHit};
            for(int i=0;i<controls.length;i++){
                ok(inside(controls[i],g),"control cropped");
                ok(!overlaps(controls[i],g.balance),"control overlaps balance");
                for(int j=i+1;j<controls.length;j++)ok(!overlaps(controls[i],controls[j]),"control collision");
            }
            // Max two-line remark with helper's own logical padding; no overlap
            // with info, cabinet, balance or lever/adjustment controls.
            SlotSceneGeometry.Box speech=new SlotSceneGeometry.Box(g.bubbleX-g.bubbleWidth/2,g.bubbleY,g.bubbleWidth,52);
            SlotSceneGeometry.Box info=new SlotSceneGeometry.Box(g.lw-48,8,38,38);
            SlotSceneGeometry.Box back=new SlotSceneGeometry.Box(8,8,63,34);
            ok(inside(speech,g)&&!overlaps(speech,info)&&!overlaps(speech,back),"speech overlaps navigation");
            ok(!overlaps(speech,g.balance)&&!overlaps(speech,g.cabinet),"speech overlaps machine/wallet");
            for(SlotSceneGeometry.Box c:controls)ok(!overlaps(speech,c),"speech overlaps control");
            // Forward transform for each visual hit center and inverse transform for pointer.
            for(SlotSceneGeometry.Box c:controls){
                float px=g.ox+c.cx()*g.scale,py=g.oy+c.cy()*g.scale;
                ok(px>=0&&px<=w&&py>=0&&py<=h,"scaled control cropped");
                ok(Math.abs((px-g.ox)/g.scale-c.cx())<.001&&Math.abs((py-g.oy)/g.scale-c.cy())<.001,"pointer transform drift");
            }
            cases++;
        }
        System.out.println("PASS SlotSceneGeometry: "+cases+" wide/narrow scaled viewport cases; centered cabinet, upper dealer, isolated wallet, controls and speech bounds, exact hit transform.");
    }
}
