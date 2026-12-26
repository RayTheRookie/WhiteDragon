package com.peachice.whitedragon;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Arrays;
import java.util.Calendar;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** The map is a validated, data-driven registry; geographic IDs are stable across saves. */
final class TownMapGeometry {
    static final int HOME=0,SHOP=1,PLAY=2,BANK=3,LOTTERY=4,CASINO=5,TEMPLE=6,SETTINGS=7,INVENTORY=8;
    static volatile float ASPECT=1.5f;
    static final class Point {
        final float x,y;
        Point(float x,float y){this.x=x;this.y=y;}
    }
    static final class Site {
        final int id,sprite,doorNode;
        final String name,label,file;
        final float cx,cy,w,h;
        final Point landing;
        Site(int id,String name,String label,int sprite,String file,float cx,float cy,float w,float h,int doorNode,Point landing){
            this.id=id;this.name=name;this.label=label;this.sprite=sprite;this.file=file;this.cx=cx;this.cy=cy;this.w=w;this.h=h;this.doorNode=doorNode;this.landing=landing;
        }
    }
    static final class Decoration {
        final String file;final float cx,cy,w,h;
        Decoration(String f,float x,float y,float w,float h){file=f;cx=x;cy=y;this.w=w;this.h=h;}
    }
    private static final class Registry {
        final String map,atlas,head,settings,backpack;
        final int width,height,cols,rows;
        final Point[] nodes;final int[][] edges;final List<Site> sites;final List<Decoration> decor;final Map<Integer,Site> byId;
        Registry(String map,String atlas,String head,String settings,String backpack,int width,int height,int cols,int rows,Point[] nodes,int[][] edges,List<Site> sites,List<Decoration> decor){
            this.map=map;this.atlas=atlas;this.head=head;this.settings=settings;this.backpack=backpack;this.width=width;this.height=height;this.cols=cols;this.rows=rows;this.nodes=nodes;this.edges=edges;
            this.sites=Collections.unmodifiableList(new ArrayList<>(sites));this.decor=Collections.unmodifiableList(new ArrayList<>(decor));Map<Integer,Site> index=new HashMap<>();for(Site s:sites)index.put(s.id,s);byId=Collections.unmodifiableMap(index);
        }
    }
    private static final float[][] FALLBACK_SITES={
        {0.168000f,0.177000f,0.125000f,0.187500f},
        {0.176000f,0.425000f,0.155000f,0.232500f},
        {0.238000f,0.744000f,0.175000f,0.262500f},
        {0.466000f,0.496000f,0.155000f,0.232500f},
        {0.711000f,0.527000f,0.115000f,0.172500f},
        {0.855000f,0.285000f,0.135000f,0.202500f},
        {0.507000f,0.198000f,0.125000f,0.187500f},
        {0.635000f,0.770000f,0.185000f,0.277500f}
    };
    private static final float[][] FALLBACK_NODES={
        {0.287760f,0.574219f},{0.281901f,0.534180f},{0.285156f,0.495117f},{0.302083f,0.456055f},
        {0.328125f,0.423828f},{0.335938f,0.397461f},{0.315755f,0.368164f},{0.289714f,0.342773f},
        {0.262370f,0.319336f},{0.248698f,0.282227f},{0.258464f,0.247070f},{0.280599f,0.211914f},
        {0.374349f,0.378906f},{0.411458f,0.371094f},{0.448568f,0.377930f},{0.486979f,0.374023f},
        {0.517578f,0.342773f},{0.518880f,0.310547f},{0.544922f,0.365234f},{0.576823f,0.379883f},
        {0.606120f,0.396484f},{0.625000f,0.407227f},{0.651042f,0.382812f},{0.682292f,0.374023f},
        {0.703125f,0.360352f},{0.712240f,0.332031f},{0.725260f,0.293945f},{0.622396f,0.447266f},
        {0.610026f,0.477539f},{0.592448f,0.506836f},{0.585286f,0.536133f},{0.574219f,0.563477f},
        {0.547526f,0.588867f},{0.513672f,0.611328f},{0.473958f,0.629883f},{0.432943f,0.639648f},
        {0.393880f,0.637695f},{0.362630f,0.622070f},{0.329427f,0.602539f},{0.305339f,0.590820f},
        {0.600911f,0.580078f},{0.630859f,0.605469f},{0.665365f,0.625000f},{0.705729f,0.628906f},
        {0.410156f,0.669922f},{0.397135f,0.716797f},{0.395182f,0.764648f},{0.405599f,0.808594f},
        {0.398438f,0.844727f},{0.378255f,0.872070f},{0.348307f,0.893555f},{0.313802f,0.909180f},
        {0.274089f,0.917969f},{0.235026f,0.916992f},{0.199219f,0.903320f},{0.166667f,0.888672f},
        {0.135417f,0.868164f},{0.106771f,0.840820f},{0.080078f,0.808594f},{0.055990f,0.774414f},
        {0.050130f,0.742188f},{0.067708f,0.708008f},{0.094401f,0.673828f},{0.128906f,0.637695f},
        {0.164062f,0.611328f},{0.212891f,0.590820f},{0.251302f,0.583984f}
    };
    private static final int[] FALLBACK_DOORS={11,65,53,34,43,26,17,46};
    private static final int[][] FALLBACK_EDGES={
        {0,1},{0,39},{0,66},{1,2},{2,3},{3,4},{4,5},{5,6},
        {5,12},{6,7},{7,8},{8,9},{9,10},{10,11},{12,13},{13,14},
        {14,15},{15,16},{16,17},{16,18},{18,19},{19,20},{20,21},{21,22},
        {21,27},{22,23},{23,24},{24,25},{25,26},{27,28},{28,29},{29,30},
        {30,31},{30,40},{31,32},{32,33},{33,34},{34,35},{35,36},{35,44},
        {36,37},{37,38},{38,39},{40,41},{41,42},{42,43},{44,45},{45,46},
        {46,47},{47,48},{48,49},{49,50},{50,51},{51,52},{52,53},{53,54},
        {54,55},{55,56},{56,57},{57,58},{58,59},{59,60},{60,61},{61,62},
        {62,63},{63,64},{64,65},{65,66}
    };

    private static final String[] FALLBACK_KEYS={"home","shop","playground","bank","lottery","casino","temple"};
    private static final String[] FALLBACK_LABELS={"小龙之家","百货超市","游乐场","小龙银行","幸运彩票屋","星夜赌场","祈愿寺"};
    private static Registry fallback(){
        Point[] nodes=new Point[FALLBACK_NODES.length];
        for(int i=0;i<nodes.length;i++)nodes[i]=new Point(FALLBACK_NODES[i][0],FALLBACK_NODES[i][1]);
        List<Site> sites=new ArrayList<>();List<Decoration> decor=new ArrayList<>();
        for(int i=0;i<FALLBACK_KEYS.length;i++){float[] b=FALLBACK_SITES[i];sites.add(new Site(i,FALLBACK_KEYS[i],FALLBACK_LABELS[i],i,"",b[0],b[1],b[2],b[3],FALLBACK_DOORS[i],new Point(b[0],b[1]+b[3]*.36f)));}
        decor.add(new Decoration("town_map_decor.webp",.635f,.770f,.185f,.2775f));
        return new Registry("town_map.webp","town_buildings.webp","town_head.webp","map_settings.webp","map_backpack.webp",1152,768,3,3,nodes,FALLBACK_EDGES,sites,decor);
    }
    private static volatile Registry registry=fallback();
    static List<Site> sites(){return registry.sites;}
    static List<Decoration> decorations(){return registry.decor;}
    static boolean known(int id){return registry.byId.containsKey(id);}
    static int valid(int id){return known(id)?id:HOME;}
    static Site site(int id){Registry r=registry;Site s=r.byId.get(id);return s==null?r.byId.get(HOME):s;}
    static String routeKey(int id){return site(id).name;}
    static String label(int id){return id==INVENTORY?"背包":id==SETTINGS?"设置":site(id).label;}
    static float x(int id){return site(id).cx;}
    static float y(int id){return site(id).cy;}
    static float doorX(int id){return registry.nodes[site(id).doorNode].x;}
    static float doorY(int id){return registry.nodes[site(id).doorNode].y;}
    static float roadY(int id){return doorY(id);}
    static Point buildingPoint(int id){return site(id).landing;}
    static Point[] nodes(){return registry.nodes.clone();}
    static int[][] edges(){int[][] e=registry.edges;int[][] copy=new int[e.length][];for(int i=0;i<e.length;i++)copy[i]=e[i].clone();return copy;}
    static String mapFile(){return registry.map;}
    static String buildingFile(){return registry.atlas;}
    static String headFile(){return registry.head;}
    static String settingsFile(){return registry.settings;}
    static String backpackFile(){return registry.backpack;}
    static int atlasCols(){return registry.cols;}
    static int atlasRows(){return registry.rows;}
    static int baseWidth(){return registry.width;}
    static int baseHeight(){return registry.height;}
    /** Parse, validate completely, and publish atomically. Failed config leaves the known working registry. */
    static synchronized boolean configure(InputStream input){
        if(input==null)return false;
        try{
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] chunk=new byte[4096];int n;
            while((n=input.read(chunk))!=-1){if(n==0)continue;if(out.size()+n>262144)return false;out.write(chunk,0,n);}
            Registry next=parse(new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)));
            registry=next;ASPECT=next.width/(float)next.height;return true;
        }catch(Exception ex){return false;}
    }
    private static int integer(Object o,int lo,int hi)throws Exception{
        if(!(o instanceof Number))throw new Exception("integer");double d=((Number)o).doubleValue();
        if(!Double.isFinite(d)||d!=Math.rint(d)||d<lo||d>hi)throw new Exception("integer range");return (int)d;
    }
    private static float unit(Object o)throws Exception{
        if(!(o instanceof Number))throw new Exception("number");double d=((Number)o).doubleValue();
        if(!Double.isFinite(d)||d<0||d>1)throw new Exception("map coordinate");return (float)d;
    }
    private static String string(Object o,int limit)throws Exception{
        if(!(o instanceof String))throw new Exception("string");String s=(String)o;
        if(s.isEmpty()||s.length()>limit||s.trim().isEmpty())throw new Exception("string length");return s;
    }
    private static String asset(Object o)throws Exception{
        String f=string(o,80);if(!f.matches("[a-zA-Z0-9_-]+[.]webp"))throw new Exception("asset basename");return f;
    }
    private static Point point(JSONArray a)throws Exception{if(a.length()!=2)throw new Exception("point");return new Point(unit(a.get(0)),unit(a.get(1)));}
    private static void bounds(float x,float y,float w,float h)throws Exception{
        if(w<.025f||h<.025f||x-w*.5f<-.00001f||x+w*.5f>1.00001f||y-h*.5f<-.00001f||y+h*.5f>1.00001f)throw new Exception("site bounds");
    }
    private static String optionalControl(JSONObject root,String key,String fallback)throws Exception{
        JSONObject controls=root.optJSONObject("controls"),entry=controls==null?null:controls.optJSONObject(key);
        if(entry==null)entry=root.optJSONObject(key);
        if(entry==null&&"backpack".equals(key))entry=root.optJSONObject("inventory");
        return entry==null?fallback:asset(entry.get("file"));
    }
    private static Registry parse(JSONObject root)throws Exception{
        int version=integer(root.get("version"),1,2);
        JSONObject map=root.getJSONObject("map"),atlas=root.getJSONObject("buildings"),avatar=root.getJSONObject("avatar");
        String mapFile=asset(map.get("file")),atlasFile=asset(atlas.get("file")),headFile=asset(avatar.get("file"));
        String settings=optionalControl(root,"settings","map_settings.webp"),bag=optionalControl(root,"backpack","map_backpack.webp");
        int width=integer(map.get("width"),128,4096),height=integer(map.get("height"),128,4096),cols=integer(atlas.get("cols"),1,16),rows=integer(atlas.get("rows"),1,16);
        if(width/(float)height<.4f||width/(float)height>4f)throw new Exception("map aspect");
        if(integer(avatar.get("cols"),1,16)!=4||integer(avatar.get("rows"),1,16)!=2)throw new Exception("head atlas");
        JSONArray rawNodes=root.getJSONArray("nodes");if(rawNodes.length()<2||rawNodes.length()>512)throw new Exception("nodes");
        Point[] nodes=new Point[rawNodes.length()];for(int i=0;i<nodes.length;i++)nodes[i]=point(rawNodes.getJSONArray(i));
        JSONArray rawEdges=root.getJSONArray("edges");if(rawEdges.length()<1||rawEdges.length()>4096)throw new Exception("edges");
        int[][] edges=new int[rawEdges.length()][2];HashSet<Integer> pairs=new HashSet<>();
        for(int i=0;i<edges.length;i++){
            JSONArray e=rawEdges.getJSONArray(i);if(e.length()!=2)throw new Exception("edge");
            int a=integer(e.get(0),0,nodes.length-1),b=integer(e.get(1),0,nodes.length-1);
            int key=Math.min(a,b)*nodes.length+Math.max(a,b);
            if(a==b||!pairs.add(key)||nodes[a].x==nodes[b].x&&nodes[a].y==nodes[b].y)throw new Exception("bad edge");
            edges[i][0]=a;edges[i][1]=b;
        }
        boolean[] seen=new boolean[nodes.length];int[] queue=new int[nodes.length];int head=0,end=1;seen[0]=true;
        while(head<end){int a=queue[head++];for(int[] e:edges){int b=e[0]==a?e[1]:e[1]==a?e[0]:-1;if(b>=0&&!seen[b]){seen[b]=true;queue[end++]=b;}}}
        if(end!=nodes.length)throw new Exception("roads disconnected");
        JSONArray rawSites=root.getJSONArray("sites"),oldDoors=root.optJSONArray("siteNode");
        if(rawSites.length()<1||rawSites.length()>64)throw new Exception("site count");
        List<Site> sites=new ArrayList<>();HashSet<Integer> ids=new HashSet<>();
        for(int i=0;i<rawSites.length();i++){
            JSONObject s=rawSites.getJSONObject(i);int id=integer(s.get("id"),0,9999);
            if(version==1&&(id==SETTINGS||id==INVENTORY))continue;
            if(id==SETTINGS||id==INVENTORY||!ids.add(id))throw new Exception("reserved or repeated id");
            String key=string(s.get("name"),50);if(!key.matches("[a-zA-Z0-9_-]+"))throw new Exception("route key");
            String label=version==1&&id<FALLBACK_LABELS.length?FALLBACK_LABELS[id]:string(s.get("label"),40);
            String file=s.has("file")?asset(s.get("file")):"";
            int sprite=integer(s.has("sprite")?s.get("sprite"):id,0,file.isEmpty()?cols*rows-1:255);
            float x=unit(s.get("cx")),y=unit(s.get("cy")),w=unit(s.get("w")),h=s.has("h")?unit(s.get("h")):w*width/height;bounds(x,y,w,h);
            int door=integer(s.has("doorNode")?s.get("doorNode"):oldDoors.get(i),0,nodes.length-1);
            Point landing=s.has("landing")?point(s.getJSONArray("landing")):new Point(x,y+h*.36f);
            if(Math.abs(landing.x-x)>w*.5f+.015f||Math.abs(landing.y-y)>h*.5f+.015f)throw new Exception("landing outside site");
            for(Site old:sites)if(Math.abs(old.cx-x)<(old.w+w)*.5f-.0001f&&Math.abs(old.cy-y)<(old.h+h)*.5f-.0001f)throw new Exception("overlapping sites");
            sites.add(new Site(id,key,label,sprite,file,x,y,w,h,door,landing));
        }
        if(!ids.contains(HOME))throw new Exception("missing home");
        List<Decoration> decor=new ArrayList<>();JSONArray rawDecor=root.optJSONArray("decorations");
        if(rawDecor!=null){
            if(rawDecor.length()>64)throw new Exception("decorations");
            for(int i=0;i<rawDecor.length();i++){JSONObject d=rawDecor.getJSONObject(i);float x=unit(d.get("cx")),y=unit(d.get("cy")),w=unit(d.get("w")),h=d.has("h")?unit(d.get("h")):w*width/height;bounds(x,y,w,h);decor.add(new Decoration(asset(d.get("file")),x,y,w,h));}
        }else if(version==1){decor.add(new Decoration("town_map_decor.webp",.635f,.770f,.185f,.2775f));}
        return new Registry(mapFile,atlasFile,headFile,settings,bag,width,height,cols,rows,nodes,edges,sites,decor);
    }
    static final class Box {
        final float x,y,w,h;
        Box(float x,float y,float w,float h){this.x=x;this.y=y;this.w=w;this.h=h;}
        float right(){return x+w;}float bottom(){return y+h;}
        boolean contains(float px,float py){return px>=x&&px<=right()&&py>=y&&py<=bottom();}
    }
    static Box fit(int width,int height){
        float w=Math.min(Math.max(0,width),Math.max(0,height)*ASPECT);
        float h=Math.min(Math.max(0,height),w/ASPECT);
        return new Box((Math.max(0,width)-w)/2,(Math.max(0,height)-h)/2,w,h);
    }
    // Exact layout accounting: outer shadow insets (9dp each), inner padding
    // (2dp top, 5dp bottom, no side margins), then header/control/note rows.
    static final int MAP_CHROME_DP=139,MAP_PAD_DP=18;
    static int mapChromePixels(float d){return 2*Math.round(9*d)+Math.round(2*d)+Math.round(5*d)+2*Math.round(47*d)+Math.round(20*d);}
    static int mapPadPixels(float d){return 2*Math.round(9*d);}
    /** The collapsed map is a native-ratio panorama with no controls over buildings. */
    static Box mapWindow(int screenWidth,int screenHeight,float density,int chromeDp,int horizontalPadDp){
        float d=Float.isFinite(density)&&density>0?density:1;
        int gap=Math.max(1,Math.round(8*d)),maxW=Math.max(1,screenWidth-gap),maxH=Math.max(1,screenHeight-gap);
        int chrome=chromeDp==MAP_CHROME_DP?mapChromePixels(d):Math.max(0,Math.round(chromeDp*d));
        int pad=horizontalPadDp==MAP_PAD_DP?mapPadPixels(d):Math.max(0,Math.round(horizontalPadDp*d));
        int availableW=Math.max(1,Math.min(maxW,Math.round(800*d))-pad),availableH=Math.max(1,maxH-chrome);
        int artW=Math.max(1,Math.min(availableW,(int)Math.floor(availableH*ASPECT)));
        int artH=Math.max(1,Math.min(availableH,Math.round(artW/ASPECT)));
        return new Box(0,0,Math.max(1,Math.min(maxW,artW+pad)),Math.max(1,Math.min(maxH,artH+chrome)));
    }
    static Box building(Box map,int id){Site s=site(id);return rectangle(map,s.cx,s.cy,s.w,s.h);}
    static Box rectangle(Box map,float cx,float cy,float w,float h){return new Box(map.x+map.w*(cx-w*.5f),map.y+map.h*(cy-h*.5f),map.w*w,map.h*h);}
    static Box inventoryCorner(Box viewport){float side=Math.min(viewport.h*.18f,viewport.w*.18f);return new Box(viewport.right()-side*1.12f,viewport.bottom()-side*1.14f,side,side);}
    private static float distance(Point a,Point b){return (float)Math.hypot(b.x-a.x,(b.y-a.y)/ASPECT);}
    private static void append(List<Point> points,Point p){if(points.isEmpty()||distance(points.get(points.size()-1),p)>.000001f)points.add(p);}
    /** Actual authored road portion is preserved; two short connectors lead from/to the building itself. */
    static Route route(int from,int to){
        Registry data=registry;Site a=site(from),b=site(to);
        if(a.id==b.id)return new Route(new Point[]{a.landing},0,0);
        int start=a.doorNode,end=b.doorNode,n=data.nodes.length;
        float[] best=new float[n];int[] prev=new int[n];boolean[] used=new boolean[n];
        Arrays.fill(best,Float.POSITIVE_INFINITY);Arrays.fill(prev,-1);best[start]=0;
        for(int iter=0;iter<n;iter++){
            int cur=-1;for(int i=0;i<n;i++)if(!used[i]&&(cur<0||best[i]<best[cur]))cur=i;
            if(cur<0||!Float.isFinite(best[cur])||cur==end)break;used[cur]=true;
            for(int[] e:data.edges){int next=e[0]==cur?e[1]:e[1]==cur?e[0]:-1;if(next<0||used[next])continue;float candidate=best[cur]+distance(data.nodes[cur],data.nodes[next]);if(candidate+1e-6f<best[next]){best[next]=candidate;prev[next]=cur;}}
        }
        if(start!=end&&prev[end]<0)return new Route(new Point[]{a.landing},0,0);
        List<Point> reverse=new ArrayList<>(),path=new ArrayList<>();for(int i=end;i>=0;i=prev[i]){reverse.add(data.nodes[i]);if(i==start)break;}
        append(path,a.landing);int roadStart=path.size();append(path,data.nodes[start]);if(path.size()==roadStart)roadStart--;
        for(int i=reverse.size()-2;i>=0;i--)append(path,reverse.get(i));
        int roadEnd=path.size()-1;append(path,b.landing);
        return new Route(path.toArray(new Point[0]),roadStart,roadEnd);
    }
    static final class Route {
        final Point[] points;final float[] distances;final float length,roadLength;final int roadStart,roadEnd;
        Route(Point[] p,int roadStart,int roadEnd){
            points=p;distances=new float[p.length];this.roadStart=roadStart;this.roadEnd=roadEnd;float total=0;
            for(int i=1;i<p.length;i++){total+=distance(p[i-1],p[i]);distances[i]=total;}length=total;roadLength=distances[roadEnd]-distances[roadStart];
        }
        Point at(float progress){
            if(points.length==1||progress<=0)return points[0];if(progress>=1)return points[points.length-1];
            float d=Math.max(0,progress)*length;int i=1;while(i<points.length-1&&distances[i]<d)i++;
            Point a=points[i-1],b=points[i];float f=(d-distances[i-1])/Math.max(.0001f,distances[i]-distances[i-1]);return new Point(a.x+(b.x-a.x)*f,a.y+(b.y-a.y)*f);
        }
        long duration(){return points.length==1?130:Math.round(Math.max(280,Math.min(1050,180+length*700)));}
    }
    private static float clamp(float x,float lo,float hi){return Math.max(lo,Math.min(hi,x));}
    private static float smooth(float x){x=clamp(x,0,1);return x*x*(3-2*x);}
    static float nightFraction(int hour,int minute,int second){
        float t=((hour%24+24)%24)+clamp(minute,0,59)/60f+clamp(second,0,59)/3600f;
        if(t<5.5f||t>=19.5f)return 1;
        if(t<7f)return 1-smooth((t-5.5f)/1.5f);
        if(t<17.5f)return 0;
        return smooth((t-17.5f)/2f);
    }
    static float nightFraction(long wallMillis){
        Calendar time=Calendar.getInstance();time.setTimeInMillis(wallMillis);
        return nightFraction(time.get(Calendar.HOUR_OF_DAY),time.get(Calendar.MINUTE),time.get(Calendar.SECOND));
    }
    /**
     * Map camera in normalized geographic coordinates. The viewport can show
     * the entire panorama or an enlarged, horizontally/vertically panned view.
     */
    static final class Camera {
        private int width,height;
        private float zoom=1,centerX=.5f,centerY=.5f;
        private boolean started,customZoom;
        void resize(int w,int h,Point focus){
            boolean rotated=started&&((width>height)!=(w>h)||(width==height)!=(w==h));
            width=Math.max(1,w);height=Math.max(1,h);
            if(!started||rotated&&!customZoom){
                zoom=1;
                if(!started){centerX=focus==null?.5f:focus.x;centerY=focus==null?.5f:focus.y;}
            }
            started=true;
        }
        float zoom(){return zoom;}
        Box box(){
            Box f=fit(width,height);float w=f.w*zoom,h=f.h*zoom;
            float x=w<=width?(width-w)/2:clamp(width/2f-centerX*w,width-w,0);
            float y=h<=height?(height-h)/2:clamp(height/2f-centerY*h,height-h,0);
            return new Box(x,y,w,h);
        }
        boolean canPan(){Box b=box();return b.w>width+.5f||b.h>height+.5f;}
        private void recenterFromOffsets(float x,float y){
            Box b=box();
            if(b.w>width)centerX=(width/2f-clamp(x,width-b.w,0))/b.w;
            else centerX=.5f;
            if(b.h>height)centerY=(height/2f-clamp(y,height-b.h,0))/b.h;
            else centerY=.5f;
        }
        void pan(float dx,float dy){
            Box b=box();recenterFromOffsets(b.x+dx,b.y+dy);
        }
        void zoomAt(float factor,float px,float py){
            if(!Float.isFinite(factor)||factor<=0)return;
            Box before=box();float ax=(px-before.x)/Math.max(1e-5f,before.w),ay=(py-before.y)/Math.max(1e-5f,before.h);
            zoom=clamp(zoom*factor,1,4);customZoom=true;
            Box after=box();recenterFromOffsets(px-ax*after.w,py-ay*after.h);
        }
        void overview(){zoom=1;centerX=centerY=.5f;customZoom=true;}
        void focus(Point p){centerX=clamp(p.x,0,1);centerY=clamp(p.y,0,1);}
        void follow(Point p){follow(p,1);}
        void follow(Point p,float ease){
            Box b=box();float px=b.x+b.w*p.x,py=b.y+b.h*p.y;
            float marginX=width*.25f,marginY=height*.22f;
            float dx=px<marginX?marginX-px:px>width-marginX?width-marginX-px:0;
            float dy=py<marginY?marginY-py:py>height-marginY?height-marginY-py:0;
            pan(dx*clamp(ease,0,1),dy*clamp(ease,0,1));
        }
    }
}
