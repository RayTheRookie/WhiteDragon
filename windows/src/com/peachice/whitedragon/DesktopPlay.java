package com.peachice.whitedragon;

import com.peachice.whitedragon.desktop.WindowsDesktop.Snapshot;
import com.peachice.whitedragon.desktop.WindowsDesktop.Rect;

/** Local-only proximity sensing. No click, drag or window mutation calls. */
final class DesktopPlay {
    record Push(int direction,boolean icon,double distance){}
    static Push nearby(Snapshot s,double cx,double top,double bottom,double reach,boolean windows,boolean icons){
        if(s==null||!s.available()||bottom<=top||!Double.isFinite(cx))return null;
        Push best=null;
        if(windows)for(int i=0;i<s.windows().size();i++){
            Push p=candidate(s,s.windows().get(i).bounds(),i,cx,top,bottom,reach,false);
            if(p!=null&&(best==null||p.distance()<best.distance()))best=p;
        }
        if(icons)for(var icon:s.icons()){
            Push p=candidate(s,icon.bounds(),s.windows().size(),cx,top,bottom,reach,true);
            if(p!=null&&(best==null||p.distance()<best.distance()))best=p;
        }
        return best;
    }
    private static Push candidate(Snapshot s,Rect r,int blockers,double cx,double top,double bottom,double reach,boolean icon){
        if(r.width()<2||r.height()<2||r.bottom()<=top||r.y()>=bottom)return null;
        int direction=cx<r.x()?1:cx>=r.right()?-1:0;
        if(direction==0)return null; // never "push" a window containing the sprite's center
        double gap=(direction>0?r.x()-cx:cx-r.right())-reach;
        if(gap< -reach*.25||gap>Math.max(12,reach*.55))return null;
        int edgeX=direction>0?r.x():r.right()-1;
        int lo=(int)Math.ceil(Math.max(r.y(),top)),hi=(int)Math.floor(Math.min(r.bottom()-1,bottom-1));
        if(lo>hi)return null;
        for(int k=0;k<5;k++){
            int y=lo+(hi-lo)*k/4;boolean covered=false;
            for(int j=0;j<blockers;j++)if(s.windows().get(j).bounds().has(edgeX,y)){covered=true;break;}
            if(!covered)return new Push(direction,icon,Math.abs(gap)+Math.abs(y-(top+bottom)*.5)*.09);
        }
        return null;
    }
}
