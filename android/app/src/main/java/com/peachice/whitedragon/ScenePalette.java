package com.peachice.whitedragon;

import android.graphics.Bitmap;
import android.content.Context;

/** Render-time art direction: quiet scenery, preserve foreground icons, characters,
 * interactive objects, text, and original source artwork. Applied only on decode,
 * never during a frame, and no extra bitmap retained in the cache. */
final class ScenePalette {
    private ScenePalette(){}
    static final int NONE=0, TERRAIN=1, DISTRICT=2, STAGE=3, DECOR=4;
    static int role(String name){
        if(name==null)return NONE;
        if(name.equals("town_map.webp"))return TERRAIN;
        if(name.equals("town_map_decor.webp"))return DECOR;
        if((name.startsWith("district_") && (name.endsWith("_wide.webp")||name.endsWith("_portrait.webp")))
                ||name.equals("shop_scene.png")||name.equals("shop_scene_wide.png")
                ||name.equals("temple_scene_portrait.png")||name.equals("temple_scene_wide.png"))return DISTRICT;
        if(name.startsWith("roulette_background")||((name.startsWith("blackjack_bg_")||name.startsWith("dice_bg_")||name.startsWith("poker_bg_")||name.startsWith("slots_bg_"))&&name.endsWith(".png"))
                ||name.startsWith("angry_bg_")||name.startsWith("rescue_bg_")
                ||name.equals("physics_jump_bg.png")||name.equals("physics_merge_bg.png")
                ||name.equals("platform_bg.png")||name.equals("puzzle_room.png")||name.equals("puzzle_room_wide.png")
                ||name.equals("ski_course_art.png"))return STAGE;
        return NONE;
    }
    // Tint toward a warm neutral rather than white. Reduce hue competition while
    // retaining the brushwork and tonal silhouettes; dark scenes stay dark.
    static int pixel(int argb,int role){
        if(role==NONE||(argb>>>24)==0)return argb;
        return pixel(argb,role,0);
    }
    private static int pixel(int argb,int role,int focus){
        if(role==NONE||(argb>>>24)==0)return argb;
        int r=argb>>>16&255,g=argb>>>8&255,b=argb&255;
        int y=(54*r+183*g+19*b+128)>>8;
        int sat=role==TERRAIN?63:role==DECOR?57:role==DISTRICT?68:81;
        int lift=role==TERRAIN?25:role==DECOR?22:role==DISTRICT?26:16;
        if(role==DISTRICT){sat+=focus*20/100;lift-=focus*14/100;}
        // Highlight hues remain visible, deep outlines soften; cream with slight violet balance.
        int rr=channel(r,y,sat,lift,243),gg=channel(g,y,sat,lift,239),bb=channel(b,y,sat,lift,244);
        return (argb&0xff000000)|(rr<<16)|(gg<<8)|bb;
    }
    private static int channel(int color,int luminance,int sat,int lift,int paper){
        int mild=(color*sat+luminance*(100-sat)+50)/100;
        return (mild*(100-lift)+paper*lift+50)/100;
    }
    static Bitmap quiet(Bitmap bitmap,String name){return quiet(null,bitmap,name);}
    // Focus zones use the very same normalized hit bounds as navigation, with
    // continuous feathering: no harsh masks, rectangular cards, or crop.
    static byte[] districtFocus(Context context,String name,int width,int height){
        if(context==null||role(name)!=DISTRICT)return null;
        float[][] boxes=null;
        if(name.startsWith("district_")){
            boolean wide=name.endsWith("_wide.webp");
            String district=name.substring("district_".length(),name.lastIndexOf('_'));
            try{
                DistrictSceneData data=DistrictSceneData.load(context,district,wide);
                boxes=new float[data.targets.length][];
                for(int i=0;i<boxes.length;i++)boxes[i]=data.targets[i].rect;
            }catch(IllegalStateException ignored){return null;}
        }else if(name.startsWith("shop_scene"))boxes=ShopSceneGeometry.zones(name.endsWith("_wide.png"));
        if(boxes==null)return null;
        byte[] out=new byte[width*height];int[] rowMask=new int[width];
        for(float[] box:boxes){
            int left=Math.max(0,Math.round(box[0]*width)),right=Math.min(width,Math.round(box[2]*width));
            int top=Math.max(0,Math.round(box[1]*height)),bottom=Math.min(height,Math.round(box[3]*height));
            float featherX=Math.max(1,(right-left)*.23f),featherY=Math.max(1,(bottom-top)*.23f);
            for(int x=left;x<right;x++)rowMask[x]=smooth(Math.min((x-left)/featherX,(right-1-x)/featherX));
            for(int y=top;y<bottom;y++){
                int v=smooth(Math.min((y-top)/featherY,(bottom-1-y)/featherY));
                for(int x=left;x<right;x++){
                    int at=y*width+x,value=v*rowMask[x]/100;
                    if(value>(out[at]&255))out[at]=(byte)value;
                }
            }
        }
        return out;
    }
    private static int smooth(float x){x=Math.max(0,Math.min(1,x));return Math.round(100*x*x*(3-2*x));}
    // Edge-aware texture suppression on the noninteractive map only. Nearby
    // colors shrink local fine-detail contrast; strong silhouette edges survive.
    // Three scanlines, no enlarged bitmap, no redraw-time allocation.
    static int texture(int center,int left,int right,int above,int below){
        int r=center>>>16&255,g=center>>>8&255,b=center&255;
        int sr=r*4,sg=g*4,sb=b*4,weight=4;
        int wr=near(center,left),rr=near(center,right),wa=near(center,above),wb=near(center,below);
        sr+=wr*(left>>>16&255)+rr*(right>>>16&255)+wa*(above>>>16&255)+wb*(below>>>16&255);
        sg+=wr*(left>>>8&255)+rr*(right>>>8&255)+wa*(above>>>8&255)+wb*(below>>>8&255);
        sb+=wr*(left&255)+rr*(right&255)+wa*(above&255)+wb*(below&255);
        weight+=wr+rr+wa+wb;
        return (center&0xff000000)|((sr/weight)<<16)|((sg/weight)<<8)|(sb/weight);
    }
    private static int near(int a,int b){
        int d=Math.max(Math.abs((a>>>16&255)-(b>>>16&255)),Math.max(Math.abs((a>>>8&255)-(b>>>8&255)),Math.abs((a&255)-(b&255))));
        return d<40?2:d<82?1:0;
    }
    static Bitmap quiet(Context context,Bitmap bitmap,String name){
        int role=role(name);
        if(bitmap==null||role==NONE)return bitmap;
        Bitmap out=bitmap.isMutable()?bitmap:bitmap.copy(Bitmap.Config.ARGB_8888,true);
        if(out==null)return bitmap;
        int w=out.getWidth(), h=out.getHeight();int[] row=new int[w];byte[] focus=districtFocus(context,name,w,h);
        if(role==TERRAIN){
            int[] prior=new int[w],next=new int[w],result=new int[w];
            out.getPixels(row,0,w,0,0,w,1);
            System.arraycopy(row,0,prior,0,w);
            for(int y=0;y<h;y++){
                out.getPixels(next,0,w,0,Math.min(h-1,y+1),w,1);
                for(int x=0;x<w;x++)result[x]=pixel(texture(row[x],row[Math.max(0,x-1)],row[Math.min(w-1,x+1)],prior[x],next[x]),role);
                out.setPixels(result,0,w,0,y,w,1);
                int[] swap=prior;prior=row;row=next;next=swap;
            }
        }else {
        for(int y=0;y<h;y++){
            out.getPixels(row,0,w,0,y,w,1);
            for(int x=0;x<w;x++)row[x]=pixel(row[x],role,focus==null?0:focus[y*w+x]&255);
            out.setPixels(row,0,w,0,y,w,1);
        }
        }
        return out;
    }
}
