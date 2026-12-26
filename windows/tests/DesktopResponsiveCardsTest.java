package com.peachice.whitedragon;

import android.content.SharedPreferences;
import android.view.View;
import android.view.WindowManager;
import android.widget.ScrollView;
import java.awt.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Actual desktop menu routes, resized through the real root layout. */
public final class DesktopResponsiveCardsTest {
    static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    static void assertGrid(DesktopCardGrid grid,int width){
        check(grid.getWidth()>0,"grid is measured");
        int cols=grid.columnsFor(grid.getWidth());
        if(width>=900)check(cols>=3&&cols<=4,"wide columns "+width+" "+cols);
        if(width<=650)check(cols<=2,"narrow columns "+width+" "+cols);
        for(int i=0;i<grid.getChildCount();i++){
            View tile=grid.getChildAt(i);
            Rectangle b=tile.getBounds();
            check(b.width>0&&b.height>0&&b.width<=grid.max,"bounded card "+b);
            check(b.x>=grid.getPaddingLeft()&&b.x+b.width<=grid.getWidth()-grid.getPaddingRight()
                  &&b.y>=grid.getPaddingTop()&&b.y+b.height<=grid.getHeight()-grid.getPaddingBottom(),"safe shadow gutter "+b);
            for(int j=i+1;j<grid.getChildCount();j++)
                check(!b.intersects(grid.getChildAt(j).getBounds()),"overlap "+i+"/"+j);
        }
    }
    static void sizes(String name,int count,boolean art,boolean square)throws Exception{
        View root=WindowManager.lastView;
        for(int width:new int[]{1047,900,650,380}){
            int height=width==1047?792:width==900?550:width==650?620:740;
            root.setSize(width,height);root.doLayout();
            java.util.List<DesktopCardGrid> grids=DesktopArtCardTest.all(root,DesktopCardGrid.class);
            check(!grids.isEmpty(),"actual grid absent "+name);
            for(DesktopCardGrid grid:grids)assertGrid(grid,width);
            if(art)DesktopArtCardTest.validate(root,count,square);
            DesktopArtCardTest.render(root,name+"-"+width);
            ScrollView scroll=DesktopArtCardTest.scroll(root);
            scroll.scrollTo(0,Integer.MAX_VALUE);check(scroll.getScrollY()>=0,"valid scroll");
            if(width==650||width==380)DesktopArtCardTest.render(root,name+"-"+width+"-bottom");
            scroll.scrollTo(0,0);
        }
        root.setSize(1047,792);root.doLayout();
    }
    public static void main(String[] args)throws Exception{
        Throwable[] e={null};
        SwingUtilities.invokeAndWait(()->{PetService p=null;try{
            p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
            SharedPreferences prefs=p.getSharedPreferences(MainActivity.PREFS,0);prefs.edit().putInt("desktop_ui_scale",110).commit();
            CareModel care=(CareModel)DesktopInteractionTest.field(p,"care");care.tier=3;care.fullness=care.energy=100;care.coins=50000;
            DistrictSceneTest.enter(p,"showBank","products");sizes("bank",6,true,false);
            View root=WindowManager.lastView;DistrictArtCard first=DesktopArtCardTest.find(root,BankModel.PRODUCTS[BankModel.FIRST_PRODUCT].name);
            DesktopInteractionTest.click(first.picture);check(DesktopArtCardTest.all(root,android.widget.TextView.class).stream().anyMatch(t->"确认存入".equals(t.getText().toString())),"bank detail click");
            DesktopNavigationTest.click(DesktopNavigationTest.control(root,"返回上一页"));check(DesktopArtCardTest.all(root,DesktopCardGrid.class).size()==1,"bank detail back");
            for(String zone:new String[]{"free","go","plus","pro"}){
                DistrictSceneTest.enter(p,"showPlayground",zone);
                int n=TownCatalog.games(java.util.Arrays.asList("free","go","plus","pro").indexOf(zone)).size();
                sizes("play-"+zone,n,true,true);
            }
            DesktopNavigationTest.call(p,"showDaily");sizes("daily",6,true,true);
            DesktopPersistentHudTest.call(p,"showShopShelf",new Class[]{int.class,int.class},ShopSceneGeometry.FOOD,0);sizes("shop-food",0,false,false);
            Arrays.fill(care.foodBag,2);Arrays.fill(care.storeBag,1);DesktopNavigationTest.call(p,"showBag");sizes("bag",0,false,false);
            System.out.println("PASS: measured responsive card grids on real bank/play/daily/shop/bag routes at 1047,900,650,380px; bounds, safe gaps, no overlap, real bank click and return.");
        }catch(Throwable t){e[0]=t;t.printStackTrace();}finally{if(p!=null)p.onDestroy();}});
        System.exit(e[0]==null?0:1);
    }
}
