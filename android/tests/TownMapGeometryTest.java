package com.peachice.whitedragon;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

public final class TownMapGeometryTest {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static boolean close(float a,float b){return Math.abs(a-b)<.0002f;}
    private static float step(TownMapGeometry.Point a,TownMapGeometry.Point b){return (float)Math.hypot(a.x-b.x,(a.y-b.y)/TownMapGeometry.ASPECT);}
    private static int index(TownMapGeometry.Point p,TownMapGeometry.Point[] nodes){
        for(int i=0;i<nodes.length;i++)if(close(p.x,nodes[i].x)&&close(p.y,nodes[i].y))return i;return -1;
    }
    private static boolean edge(int a,int b,int[][] edges){
        for(int[] e:edges)if(e[0]==a&&e[1]==b||e[0]==b&&e[1]==a)return true;return false;
    }
    private static boolean load(JSONObject j)throws Exception{return TownMapGeometry.configure(new ByteArrayInputStream(j.toString().getBytes(StandardCharsets.UTF_8)));}
    private static void cameraBounds(TownMapGeometry.Camera c,int w,int h){
        TownMapGeometry.Box b=c.box();check(c.zoom()>=1&&c.zoom()<=4,"bad zoom");
        if(b.w>w+.001f)check(b.x<=.001f&&b.right()>=w-.002f,"blank horizontal strip");else check(Math.abs(b.x-(w-b.w)/2)<.002f,"bad horizontal centering");
        if(b.h>h+.001f)check(b.y<=.001f&&b.bottom()>=h-.002f,"blank vertical strip");else check(Math.abs(b.y-(h-b.h)/2)<.002f,"bad vertical centering");
    }
    private static int verifyRoutes(){
        TownMapGeometry.Point[] nodes=TownMapGeometry.nodes();int[][] edges=TownMapGeometry.edges();int n=nodes.length;
        float[][] best=new float[n][n];
        for(int i=0;i<n;i++)for(int j=0;j<n;j++)best[i][j]=i==j?0:Float.POSITIVE_INFINITY;
        for(int[] e:edges)best[e[0]][e[1]]=best[e[1]][e[0]]=step(nodes[e[0]],nodes[e[1]]);
        for(int k=0;k<n;k++)for(int i=0;i<n;i++)for(int j=0;j<n;j++)best[i][j]=Math.min(best[i][j],best[i][k]+best[k][j]);
        for(int i=0;i<n;i++)for(int j=0;j<n;j++)check(Float.isFinite(best[i][j]),"disconnected roads");
        int sampled=0;
        for(TownMapGeometry.Site a:TownMapGeometry.sites())for(TownMapGeometry.Site b:TownMapGeometry.sites()){
            TownMapGeometry.Route r=TownMapGeometry.route(a.id,b.id);TownMapGeometry.Point first=r.at(0),last=r.at(1);
            check(close(first.x,a.landing.x)&&close(first.y,a.landing.y),"not on departing building");
            check(close(last.x,b.landing.x)&&close(last.y,b.landing.y),"not on destination building");
            check((a.id==b.id)==(r.length==0),"same location distance");
            if(a.id!=b.id){
                check(index(r.points[r.roadStart],nodes)==a.doorNode&&index(r.points[r.roadEnd],nodes)==b.doorNode,"door connectors wrong");
                check(close(r.roadLength,best[a.doorNode][b.doorNode]),"core route not shortest");
                for(int i=r.roadStart+1;i<=r.roadEnd;i++){int x=index(r.points[i-1],nodes),y=index(r.points[i],nodes);check(x>=0&&y>=0&&edge(x,y,edges),"shortcut off authored roads");}
            }
            TownMapGeometry.Point prev=first;float traveled=0;
            for(int t=1;t<=500;t++){TownMapGeometry.Point next=r.at(t/500f);check(next.x>=0&&next.x<=1&&next.y>=0&&next.y<=1,"out of scene");float d=step(prev,next);check(d<=r.length/500f+.00015f,"nonuniform travel");traveled+=d;prev=next;sampled++;}
            check(Math.abs(r.length-traveled)<.025f,"lost route length");check(r.duration()>=130&&r.duration()<=1050,"animation bounds");
        }
        return sampled;
    }
    public static void main(String[] args)throws Exception{
        String json=new String(Files.readAllBytes(Paths.get("app/src/main/assets/town_map_layout.json")),StandardCharsets.UTF_8);
        JSONObject canonical=new JSONObject(json);check(load(canonical),"canonical map registry refused");
        check(TownMapGeometry.sites().size()==7,"settings/backpack still geographical");
        check("town_buildings_signed.webp".equals(TownMapGeometry.buildingFile()),"signed buildings not selected");
        check(TownMapGeometry.decorations().size()==1&&TownMapGeometry.nodes().length==67&&TownMapGeometry.edges().length==68,"layout graph/decor mismatch");
        check(!TownMapGeometry.known(TownMapGeometry.SETTINGS)&&!TownMapGeometry.known(TownMapGeometry.INVENTORY)&&TownMapGeometry.valid(777)==TownMapGeometry.HOME&&TownMapGeometry.valid(7)==TownMapGeometry.HOME,"legacy or unknown saved location");
        int sampled=verifyRoutes();
        // Add a non-contiguous site at the former scenic clearing, route to an
        // existing page, and provide the sprite in its own file. No Java edits.
        JSONObject extended=new JSONObject(json);JSONObject newSite=new JSONObject();
        newSite.put("id",42).put("name","home").put("label","新花园").put("sprite",0).put("file","town_map_decor.webp")
               .put("cx",.635).put("cy",.770).put("w",.170).put("h",.255).put("doorNode",46)
               .put("landing",new JSONArray().put(.635).put(.860));
        extended.getJSONArray("sites").put(newSite);extended.put("decorations",new JSONArray());
        check(load(extended)&&TownMapGeometry.sites().size()==8&&TownMapGeometry.valid(42)==42&&"home".equals(TownMapGeometry.routeKey(42)),"extension not data driven");
        check("town_map_decor.webp".equals(TownMapGeometry.site(42).file),"standalone sprite registration");
        sampled+=verifyRoutes();
        // Reject invalid data atomically; keep the previous known-good config.
        JSONObject duplicate=new JSONObject(extended.toString());duplicate.getJSONArray("sites").put(newSite);check(!load(duplicate)&&TownMapGeometry.known(42),"duplicate id published");
        JSONObject reserved=new JSONObject(extended.toString());reserved.getJSONArray("sites").getJSONObject(7).put("id",7);check(!load(reserved),"reserved control id accepted");
        JSONObject disconnected=new JSONObject(extended.toString());JSONArray noLinks=new JSONArray();noLinks.put(new JSONArray().put(0).put(1));disconnected.put("edges",noLinks);check(!load(disconnected),"disconnected graph accepted");
        JSONObject overlap=new JSONObject(extended.toString());overlap.getJSONArray("sites").getJSONObject(7).put("cx",.168).put("cy",.177).put("landing",new JSONArray().put(.168).put(.22));check(!load(overlap),"overlap accepted");
        JSONObject badDoor=new JSONObject(extended.toString());badDoor.getJSONArray("sites").getJSONObject(7).put("doorNode",999);check(!load(badDoor),"unknown road node accepted");
        JSONObject badAsset=new JSONObject(extended.toString());badAsset.getJSONArray("sites").getJSONObject(7).put("file","../outside.webp");check(!load(badAsset),"invalid asset accepted");
        JSONObject badLanding=new JSONObject(extended.toString());badLanding.getJSONArray("sites").getJSONObject(7).put("landing",new JSONArray().put(.05).put(.05));check(!load(badLanding),"landing outside building accepted");
        check(TownMapGeometry.known(42)&&load(canonical)&&TownMapGeometry.valid(42)==TownMapGeometry.HOME,"unknown save recovery after catalogue change");

        Random rng=new Random(450);
        for(int trial=0;trial<10000;trial++){
            int w=1+rng.nextInt(4000),h=1+rng.nextInt(4000);float density=.8f+rng.nextFloat()*3;
            TownMapGeometry.Box win=TownMapGeometry.mapWindow(w,h,density,TownMapGeometry.MAP_CHROME_DP,TownMapGeometry.MAP_PAD_DP);
            check(win.w>0&&win.h>0&&win.w<=w+.001&&win.h<=h+.001,"adaptive shell out of safe bounds");
            int usableW=Math.round(win.w)-TownMapGeometry.mapPadPixels(density),usableH=Math.round(win.h)-TownMapGeometry.mapChromePixels(density);if(usableW>0&&usableH>0){TownMapGeometry.Box exact=TownMapGeometry.fit(usableW,usableH);check(exact.x<=1.1f&&exact.y<=1.1f,"art letterbox caused by chrome miscount");}
            TownMapGeometry.Box map=TownMapGeometry.fit(w,h);
            check(map.x>=-.0001f&&map.y>=-.0001f&&map.right()<=w+.0005f&&map.bottom()<=h+.0005f,"map clipping");
            List<TownMapGeometry.Site> sites=TownMapGeometry.sites();TownMapGeometry.Box[] boxes=new TownMapGeometry.Box[sites.size()];
            for(int i=0;i<boxes.length;i++){TownMapGeometry.Box b=TownMapGeometry.building(map,sites.get(i).id);boxes[i]=b;check(b.x>=map.x-.0003f&&b.y>=map.y-.0003f&&b.right()<=map.right()+.0005f&&b.bottom()<=map.bottom()+.0005f,"building clipping");for(int k=0;k<i;k++){TownMapGeometry.Box old=boxes[k];check(b.right()<=old.x||old.right()<=b.x||b.bottom()<=old.y||old.bottom()<=b.y,"overlap");}}
            TownMapGeometry.Camera c=new TownMapGeometry.Camera();c.resize(w,h,new TownMapGeometry.Point(.2f,.8f));cameraBounds(c,w,h);check(close(c.zoom(),1),"default not overview");
            c.zoomAt(.2f+rng.nextFloat()*4,w*rng.nextFloat(),h*rng.nextFloat());cameraBounds(c,w,h);c.pan((rng.nextFloat()-.5f)*w*10,(rng.nextFloat()-.5f)*h*10);cameraBounds(c,w,h);
            c.follow(new TownMapGeometry.Point(rng.nextFloat(),rng.nextFloat()),.32f);cameraBounds(c,w,h);c.resize(h,w,new TownMapGeometry.Point(.2f,.8f));cameraBounds(c,h,w);c.overview();cameraBounds(c,h,w);
        }
        TownMapGeometry.Box phone=TownMapGeometry.mapWindow(360,760,1,TownMapGeometry.MAP_CHROME_DP,TownMapGeometry.MAP_PAD_DP);
        check(phone.h<400&&phone.h>300,"portrait shell fixed tall/too small");
        TownMapGeometry.Box landscape=TownMapGeometry.mapWindow(760,360,1,TownMapGeometry.MAP_CHROME_DP,TownMapGeometry.MAP_PAD_DP);check(landscape.h<=352&&landscape.w<760,"landscape cap");
        for(float d:new float[]{1,1.25f,2.625f,2.75f,3})for(int[] s:new int[][]{{931,2048},{2048,931},{360,760},{760,360}}){TownMapGeometry.Box shell=TownMapGeometry.mapWindow(s[0],s[1],d,TownMapGeometry.MAP_CHROME_DP,TownMapGeometry.MAP_PAD_DP);int aw=Math.round(shell.w)-TownMapGeometry.mapPadPixels(d),ah=Math.round(shell.h)-TownMapGeometry.mapChromePixels(d);if(aw>0&&ah>0){TownMapGeometry.Box art=TownMapGeometry.fit(aw,ah);check(art.x<=1.1f&&art.y<=1.1f,"real density aspect fit");for(TownMapGeometry.Site site:TownMapGeometry.sites()){TownMapGeometry.Box b=TownMapGeometry.building(art,site.id);check(b.y>=0&&b.bottom()<=ah+.01f,"building inside dedicated viewport");}}}
        TownMapGeometry.Camera anchor=new TownMapGeometry.Camera();anchor.resize(600,400,new TownMapGeometry.Point(.5f,.5f));anchor.zoomAt(2,300,200);
        TownMapGeometry.Box before=anchor.box();float ax=(260-before.x)/before.w,ay=(140-before.y)/before.h;anchor.zoomAt(1.2f,260,140);TownMapGeometry.Box after=anchor.box();
        check(close(ax,(260-after.x)/after.w)&&close(ay,(140-after.y)/after.h),"pinch anchor drift");
        float prev=1;for(int min=330;min<=420;min++){float v=TownMapGeometry.nightFraction(min/60,min%60,0);check(v<=prev+.000001f,"dawn not smooth");prev=v;}
        check(close(prev,0)&&close(TownMapGeometry.nightFraction(12,0,0),0),"day not bright");
        prev=0;for(int min=1050;min<=1170;min++){float v=TownMapGeometry.nightFraction(min/60,min%60,0);check(v>=prev-.000001f,"dusk not smooth");prev=v;}
        check(close(prev,1)&&close(TownMapGeometry.nightFraction(0,0,0),1),"night not dark");
        CareModel c=new CareModel();c.coins=123456;c.affection=67;c.health=74;c.fullness=70;c.energy=80;c.knowledge=11;c.fitness=22;c.mood=90;c.cleanliness=65;
        MapHudState hud=MapHudState.capture(c,false,false,false,false);int[] want={67,74,70,80,11,22,90,65};
        check(java.util.Arrays.equals(hud.values,want)&&hud.tokens==123456&&hud.expression==6&&hud.tokenText().equals("123,456 Tokens"),"HUD not actual care");
        check(MapHudState.capture(c,true,false,false,false).expression==7&&MapHudState.capture(c,false,true,false,false).expression==4&&MapHudState.capture(c,false,false,true,false).expression==5&&MapHudState.capture(c,false,false,false,true).expression==3,"wrong state face");
        for(int i=0;i<10000;i++){MapHudState unchanged=MapHudState.capture(c,false,false,false,false);check(unchanged.sameVisual(hud,false)&&unchanged.sameVisual(hud,true),"unstable HUD equality");}
        c.health--;MapHudState health=MapHudState.capture(c,false,false,false,false);check(health.sameVisual(hud,false)&&!health.sameVisual(hud,true),"compact ignores invisible health, expanded updates");c.health++;
        c.coins++;MapHudState wallet=MapHudState.capture(c,false,false,false,false);check(!wallet.sameVisual(hud,false)&&wallet.sameVisual(hud,true),"wallet only visible in compact");c.coins--;
        c.affection--;MapHudState affection=MapHudState.capture(c,false,false,false,false);check(!affection.sameVisual(hud,false)&&!affection.sameVisual(hud,true),"affection updates both");c.affection++;
        MapHudState sleep=MapHudState.capture(c,true,false,false,false);check(!sleep.sameVisual(hud,false)&&!sleep.sameVisual(hud,true)&&!hud.sameVisual(null,false),"state and first paint dirty");
        c.fullness=1;check(MapHudState.capture(c,false,false,false,false).expression==5&&hud.values[2]==70,"HUD snapshot/ hunger");
        System.out.println("TownMapGeometryTest: canonical v2 + new site ID42 without code edits, seven corrupt configs rejected atomically, 67 nodes/68 edges, "+sampled+" authored route samples, 10,000 adaptive shell/camera/rotation cases, correct actual HUD values/expressions, day/night and pinch anchor passed.");
    }
}
