package com.peachice.whitedragon;

import android.view.View;
import android.view.WindowManager;
import java.awt.Window;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Calendar;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.awt.event.MouseMotionListener;
import javax.swing.SwingUtilities;

/** All walk routes and real Swing click -> animated arrival -> native page change. */
public final class DesktopTownMapTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static DesktopTownMap map(){return DesktopNavigationTest.all(WindowManager.lastView,DesktopTownMap.class).stream().findFirst().orElseThrow();}
    static void click(DesktopTownMap map,int id){
        float[] pt=map.buildingPoint(id);
        int x=Math.round(pt[0]),y=Math.round(pt[1]);
        for(MouseListener l:map.getMouseListeners()){
            l.mousePressed(new MouseEvent(map,MouseEvent.MOUSE_PRESSED,100,0,x,y,x,y,1,false,MouseEvent.BUTTON1));
            l.mouseReleased(new MouseEvent(map,MouseEvent.MOUSE_RELEASED,120,0,x,y,x,y,1,false,MouseEvent.BUTTON1));
        }
    }
    static boolean near(float a,float b){return Math.abs(a-b)<.00001f;}
    static int node(float[] p){
        TownMapGeometry.Point[] nodes=TownMapGeometry.nodes();for(int i=0;i<nodes.length;i++)if(near(p[0],nodes[i].x)&&near(p[1],nodes[i].y))return i;
        return -1;
    }
    static boolean authoredEdge(int a,int b){for(int[] e:TownMapGeometry.edges())if(e[0]==a&&e[1]==b||e[0]==b&&e[1]==a)return true;return false;}
    static void routeTest(){
        for(TownMapGeometry.Site a:TownMapGeometry.sites())for(TownMapGeometry.Site b:TownMapGeometry.sites()){int i=a.id,j=b.id;
            float[][] r=DesktopTownMap.route(i,j);
            check(r.length>=(i==j?1:2)&&near(r[0][0],DesktopTownMap.footX(i))&&near(r[0][1],DesktopTownMap.footY(i)),"route start");
            float[] end=r[r.length-1];check(near(end[0],DesktopTownMap.footX(j))&&near(end[1],DesktopTownMap.footY(j)),"route end");
            TownMapGeometry.Route track=TownMapGeometry.route(i,j);
            for(int k=track.roadStart+1;k<=track.roadEnd;k++)check(authoredEdge(node(r[k-1]),node(r[k])),"travel left measured road graph");
            check(TownMapGeometry.route(i,j).duration()<=1050,"travel exceeds 1.05s");
        }
        check(TownMapGeometry.nightFraction(12,0,0)==0&&TownMapGeometry.nightFraction(0,0,0)==1,"noon/midnight");
        float dawn=TownMapGeometry.nightFraction(6,10,0),dusk=TownMapGeometry.nightFraction(18,30,0);
        check(dawn>0&&dawn<1&&dusk>0&&dusk<1&&TownMapGeometry.nightFraction(6,11,0)<dawn&&TownMapGeometry.nightFraction(18,31,0)>dusk,"smooth twilight");
    }
    static void at(DesktopTownMap m,float[] pt){
        int x=Math.round(pt[0]),y=Math.round(pt[1]);
        for(MouseListener l:m.getMouseListeners()){
            l.mousePressed(new MouseEvent(m,MouseEvent.MOUSE_PRESSED,100,0,x,y,x,y,1,false,MouseEvent.BUTTON1));
            l.mouseReleased(new MouseEvent(m,MouseEvent.MOUSE_RELEASED,120,0,x,y,x,y,1,false,MouseEvent.BUTTON1));
        }
    }
    static void zoomPanTest(DesktopTownMap m){
        float[] bag=m.buildingPoint(8);float[] home=m.buildingPoint(0);
        int x=Math.round(home[0]),y=Math.round(home[1]);
        for(MouseWheelListener l:m.getMouseWheelListeners())l.mouseWheelMoved(new MouseWheelEvent(m,MouseEvent.MOUSE_WHEEL,100,0,x,y,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,3,-2));
        check(m.cameraZoom()>1.1f,"wheel zoom didn't enlarge");
        float[] fixed=m.buildingPoint(8);check(near(bag[0],fixed[0])&&near(bag[1],fixed[1]),"bag moved with camera");
        float[] before=m.buildingPoint(0);x=Math.round(before[0]);y=Math.round(before[1]);
        for(MouseListener l:m.getMouseListeners())l.mousePressed(new MouseEvent(m,MouseEvent.MOUSE_PRESSED,100,0,x,y,x,y,1,false,MouseEvent.BUTTON1));
        for(MouseMotionListener l:m.getMouseMotionListeners())l.mouseDragged(new MouseEvent(m,MouseEvent.MOUSE_DRAGGED,110,MouseEvent.BUTTON1_DOWN_MASK,x-35,y-24,x-35,y-24,1,false,MouseEvent.NOBUTTON));
        for(MouseListener l:m.getMouseListeners())l.mouseReleased(new MouseEvent(m,MouseEvent.MOUSE_RELEASED,130,0,x-35,y-24,x-35,y-24,1,false,MouseEvent.BUTTON1));
        check(!m.traveling(),"map drag triggered building travel");
        at(m,m.controlPoint(2));check(near(m.cameraZoom(),1),"overview reset");
        for(TownMapGeometry.Site site:TownMapGeometry.sites()){float[] pt=m.buildingPoint(site.id);check(m.hitBuilding(pt[0],pt[1])==site.id,"overview hit "+site.id);}
        for(int i:new int[]{TownMapGeometry.SETTINGS,TownMapGeometry.INVENTORY}){float[] pt=m.buildingPoint(i);check(m.hitBuilding(pt[0],pt[1])==i,"corner hit "+i);}
    }
    static BufferedImage render(DesktopTownMap m){
        m.setSize(720,488);m.doLayout();
        BufferedImage im=new BufferedImage(720,488,BufferedImage.TYPE_INT_RGB);Graphics2D g=im.createGraphics();
        try{m.paint(g);}finally{g.dispose();}return im;
    }
    static double luminance(BufferedImage image){
        long sum=0;int count=0;
        for(int y=50;y<image.getHeight()-50;y+=12)for(int x=50;x<image.getWidth()-50;x+=12){
            int c=image.getRGB(x,y);sum+=(c>>16&255)+(c>>8&255)+(c&255);count+=3;
        }return sum/(double)count;
    }
    static void lightingTest(PetService p){
        Calendar c=Calendar.getInstance();c.set(Calendar.HOUR_OF_DAY,12);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);long midday=c.getTimeInMillis();
        c.set(Calendar.HOUR_OF_DAY,0);long midnight=c.getTimeInMillis();
        TownAssets assets=new TownAssets(p);
        DesktopTownMap day=new DesktopTownMap(p,assets,0,500,android.graphics.Typeface.DEFAULT,i->{},()->midday);
        DesktopTownMap dark=new DesktopTownMap(p,assets,0,500,android.graphics.Typeface.DEFAULT,i->{},()->midnight);
        check(day.hasSceneArt()&&dark.hasSceneArt(),"night/day fixture art");
        check(TownMapGeometry.buildingFile().equals("town_buildings_signed.webp")&&!TownMapGeometry.decorations().isEmpty(),"v2 signed map registry not loaded");
        check(day.currentNight()==0&&dark.currentNight()==1,"local light fraction");
        double dl=luminance(render(day)),nl=luminance(render(dark));
        check(dl>nl+20,"night scene is not significantly darker: "+dl+"/"+nl);
        for(int[] size:new int[][]{{348,280},{470,358},{720,488},{900,670}}){
            day.setSize(size[0],size[1]);day.doLayout();
            for(TownMapGeometry.Site site:TownMapGeometry.sites()){float[] q=day.buildingPoint(site.id);check(q[0]>0&&q[0]<size[0]&&q[1]>0&&q[1]<size[1]&&day.hitBuilding(q[0],q[1])==site.id,"scaled hit "+site.id+" "+size[0]);}
            for(int id:new int[]{TownMapGeometry.INVENTORY,TownMapGeometry.SETTINGS}){float[] q=day.buildingPoint(id);check(day.hitBuilding(q[0],q[1])==id,"scaled corner "+size[0]);}
            float[] q=day.hudPoint();check(day.hudHit(q[0],q[1]),"scaled HUD "+size[0]);
        }
        // Exercise the actual painter: every cell fills from its left edge across the
        // entire rounded box, with a distinct hue and no overflow at 0/50/100.
        try{
            java.lang.reflect.Method fill=DesktopTownMap.class.getDeclaredMethod("statBackground",android.graphics.Canvas.class,float.class,float.class,float.class,float.class,int.class,int.class);
            fill.setAccessible(true);java.util.Set<Integer> hues=new java.util.HashSet<>();
            for(int i=0;i<8;i++)for(int value:new int[]{0,50,100}){
                BufferedImage im=new BufferedImage(130,40,BufferedImage.TYPE_INT_RGB);
                Graphics2D g=im.createGraphics();g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,130,40);
                try{fill.invoke(day,new android.graphics.Canvas(g),10f,5f,100f,30f,value,i);}finally{g.dispose();}
                int back=0xfff2eaf9,left=im.getRGB(20,20),right=im.getRGB(100,20);
                check((value==0?left==back:left!=back)&&(value==100?right==left:right==back),"full-cell progress "+i+"/"+value);
                check(im.getRGB(5,20)==0xffffffff&&im.getRGB(115,20)==0xffffffff,"fill out of cell");
                if(value==100)hues.add(left);
            }
            check(hues.size()==8,"distinct semantic progress hues");
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
        day.cancelTravel();dark.cancelTravel();
    }
    static final PetService[] pet={null};
    static final View[] shell={null};static final Window[] nativePeer={null};
    static final Throwable[] error={null};
    interface Checked{void run()throws Exception;}
    static void ui(Checked op)throws Exception{
        SwingUtilities.invokeAndWait(()->{try{op.run();}catch(Throwable t){error[0]=t;}});
        if(error[0]!=null)throw new RuntimeException(error[0]);
    }
    static void sameShell()throws Exception{
        check(WindowManager.lastView==shell[0]&&DesktopNavigationTest.field(pet[0],"panel")==shell[0],"native shell replaced");
        if(nativePeer[0]!=null)check(nativePeer[0]==SwingUtilities.getWindowAncestor(shell[0])&&nativePeer[0].isVisible(),"native peer replaced/hidden");
    }
    public static void main(String[] args)throws Exception{
        try{
            routeTest();
            ui(()->{
                pet[0]=new PetService();pet[0].onCreate();pet[0].onStartCommand(new android.content.Intent(pet[0],PetService.class),0,0);lightingTest(pet[0]);
                DesktopNavigationTest.call(pet[0],"openTownMenu");shell[0]=WindowManager.lastView;nativePeer[0]=SwingUtilities.getWindowAncestor(shell[0]);
                DesktopTownMap place=map();check(place.currentPlace()==0&&place.getWidth()>140&&place.getHeight()>180,"initial map geometry");check(place.hasSceneArt(),"generated panorama/buildings/head/corner assets missing");
                CareModel c=(CareModel)DesktopNavigationTest.field(pet[0],"care");check(place.hudSnapshot().tokens==c.coins&&place.hudSnapshot().values[0]==c.affection,"actual care snapshot");
                at(place,place.hudPoint());check(!place.traveling(),"HUD must not navigate");
                for(TownMapGeometry.Site site:TownMapGeometry.sites()){float[] pt=place.buildingPoint(site.id);check(place.hitBuilding(pt[0],pt[1])==site.id,"registered building target "+site.id);}
                for(int i:new int[]{TownMapGeometry.SETTINGS,TownMapGeometry.INVENTORY}){float[] pt=place.buildingPoint(i);check(place.hitBuilding(pt[0],pt[1])==i,"direct corner target "+i);}
                sameShell();
            });
            Thread.sleep(450);
            ui(()->{DesktopTownMap place=map();check(place.hudProgress()>.99f,"HUD did not expand");at(place,place.hudPoint());});
            Thread.sleep(450);
            ui(()->{DesktopTownMap place=map();check(place.hudProgress()<.01f,"HUD did not collapse");zoomPanTest(place);click(place,0);check(place.traveling(),"same-place press animates");sameShell();});
            Thread.sleep(1450);
            ui(()->{
                sameShell();check(DesktopNavigationTest.all(shell[0],DesktopTownMap.class).isEmpty(),"home transition failed");
                DistrictSceneView homeScene=DistrictSceneTest.scene(shell[0]);
                check(java.util.Arrays.stream(homeScene.data.targets).anyMatch(t->t.id.equals("daily"))&&java.util.Arrays.stream(homeScene.data.targets).anyMatch(t->t.id.equals("workshop")),"home activities inaccessible");
                DistrictSceneTest.tap(homeScene,0);check(DesktopNavigationTest.all(shell[0],DistrictArtCard.class).size()==6,"daily scene route");
                DesktopNavigationTest.click(DesktopNavigationTest.control(shell[0],"返回上一页"));
                check(DesktopNavigationTest.all(shell[0],DistrictSceneView.class).size()==1,"daily back to home");
                DesktopNavigationTest.click(DesktopNavigationTest.control(shell[0],"返回上一页"));DesktopTownMap place=map();
                check(place.currentPlace()==0,"home location");click(place,3);click(place,1);check(place.traveling(),"map travel not started");
            });
            Thread.sleep(1450);
            ui(()->{
                sameShell();check(DesktopNavigationTest.all(shell[0],DistrictSceneView.class).size()==1,"bank transition");
                DistrictSceneView bankScene=DistrictSceneTest.scene(shell[0]);check(java.util.Arrays.stream(bankScene.data.targets).anyMatch(t->t.id.equals("loans")),"wrong destination / repeated tap");
                DesktopNavigationTest.click(DesktopNavigationTest.control(shell[0],"返回上一页"));DesktopTownMap place=map();
                check(place.currentPlace()==3,"arrival location retained");
                click(place,5);check(place.traveling(),"fixture needs in-progress walk");
                click(place,8);check(!place.traveling(),"inventory should open directly and cancel active walk");sameShell();
                check(DesktopNavigationTest.all(shell[0],DesktopTownMap.class).isEmpty(),"inventory did not open synchronously");
                DesktopNavigationTest.click(DesktopNavigationTest.control(shell[0],"返回上一页"));place=map();
                check(place.currentPlace()==3,"inventory must not change geographic location");
                click(place,5);click(place,TownMapGeometry.SETTINGS);
            });
            Thread.sleep(1450);
            ui(()->{
                sameShell();check(DesktopUiRegression.find(shell[0],"应用缩放")!=null,"stale map callback navigated after settings");
                DesktopNavigationTest.click(DesktopNavigationTest.control(shell[0],"返回上一页"));check(map().currentPlace()==3,"settings must not move geographic marker");
                DesktopNavigationTest.click(DesktopNavigationTest.control(shell[0],"关闭菜单"));
                DesktopNavigationTest.call(pet[0],"openTownMenu");check(map()!=null,"long press/open menu resets to map");
            });
            System.out.println("PASS: 49 measured irregular routes with landing approaches, rendered day/night + twilight, wheel zoom/pan/reset, seven buildings and two corner controls, animated home and bank arrival, repeated tap suppressed, direct bag without moving, sidebar cancels stale travel, same native shell, reopen map.");
        }catch(Throwable t){error[0]=t;t.printStackTrace();}
        finally{SwingUtilities.invokeAndWait(()->{if(pet[0]!=null)pet[0].onDestroy();});}
        System.exit(error[0]==null?0:1);
    }
}
