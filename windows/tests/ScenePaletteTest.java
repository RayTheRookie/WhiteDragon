package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;

public final class ScenePaletteTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static int spread(int p){int r=p>>>16&255,g=p>>>8&255,b=p&255;return Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));}
    static Bitmap raw(Context c,String name)throws Exception{try(InputStream in=c.getAssets().open(name)){return BitmapFactory.decodeStream(in);}}
    static void scan(Context c,String name,int role)throws Exception{
        Bitmap source=raw(c,name); check(source!=null,name+" source");
        Bitmap processed=new TownAssets(c).image(name);check(processed!=null,name+" processed");
        int w=source.getWidth(),h=source.getHeight();
        check(processed.getWidth()==w&&processed.getHeight()==h,name+" unchanged coordinates");
        long baseSpread=0,newSpread=0;int n=0,changed=0;
        for(int y=0;y<h;y+=11)for(int x=0;x<w;x+=11){
            int orig=source.getPixel(x,y),now=processed.getPixel(x,y);
            check((orig>>>24)==(now>>>24),name+" alpha");if((orig>>>24)<250)continue;
            baseSpread+=spread(orig);newSpread+=spread(now);n++;if(now!=orig)changed++;
        }
        check(n>(role==ScenePalette.NONE?10:100),name+" nonempty");
        if(role==ScenePalette.NONE)check(changed==0,name+" protected foreground");
        else check(newSpread<baseSpread*.95&&changed>n*.80,name+" quieter art");
    }
    public static void main(String[] args)throws Exception{
        Context c=new Context();
        for(String district:new String[]{"bank","casino","home","lottery","playground","temple"})for(String form:new String[]{"portrait","wide"}){
            String name="district_"+district+"_"+form+".webp";
            byte[] focus=ScenePalette.districtFocus(c,name,240,160);
            check(focus!=null&&focus.length==38400,name+" focus map");
            DistrictSceneData data=DistrictSceneData.load(c,district,form.equals("wide"));
            for(DistrictSceneData.Target t:data.targets){
                int x=Math.round(239*(t.rect[0]+t.rect[2])*.5f),y=Math.round(159*(t.rect[1]+t.rect[3])*.5f);
                check((focus[y*240+x]&255)>90,name+" focal center "+t.id);
            }
            scan(c,name,ScenePalette.DISTRICT);
        }
        scan(c,"town_map.webp",ScenePalette.TERRAIN);scan(c,"town_map_decor.webp",ScenePalette.DECOR);
        scan(c,"shop_scene.png",ScenePalette.DISTRICT);scan(c,"shop_scene_wide.png",ScenePalette.DISTRICT);
        scan(c,"district_home_clerk.png",ScenePalette.NONE);scan(c,"town_buildings_signed.webp",ScenePalette.NONE);
        scan(c,"map_backpack.webp",ScenePalette.NONE);scan(c,"roulette_background.png",ScenePalette.STAGE);
        scan(c,"roulette_dealer.png",ScenePalette.NONE);
        int a=0xff506070,b=0xff586878, edge=0xff010203;
        check(ScenePalette.texture(a,b,b,b,b)!=a,"fine texture softened");
        check(ScenePalette.texture(a,edge,edge,edge,edge)==a,"strong silhouette edge preserved");
        System.out.println("PASS 12 district scene focus masks, 21 real decoded asset scans, alpha/source bounds, protected foreground, edge-aware texture.");
    }
}
