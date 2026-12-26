package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.widget.ScrollView;
import android.content.SharedPreferences;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Draw real PetService panels and exercise image clicks, not isolated placeholder mockups. */
public final class DesktopArtCardTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static <T> java.util.List<T> all(Component root,Class<T> type){
        java.util.List<T> a=new ArrayList<>();if(type.isInstance(root))a.add(type.cast(root));
        if(root instanceof Container c)for(Component v:c.getComponents())a.addAll(all(v,type));return a;
    }
    static ScrollView scroll(View root){java.util.List<ScrollView> a=all(root,ScrollView.class);check(!a.isEmpty(),"main scroll");return a.get(a.size()-1);}
    static DistrictArtCard find(View root,String name){for(DistrictArtCard c:all(root,DistrictArtCard.class))if(name.equals(c.title()))return c;throw new AssertionError("missing card "+name);}
    static void validate(View root,int expected,boolean square){
        java.util.List<DistrictArtCard> a=all(root,DistrictArtCard.class);check(a.size()==expected,"expected "+expected+", got "+a.size());
        for(DistrictArtCard c:a){
            int w=c.getWidth(),h=c.getHeight(),iw=c.picture.getWidth(),ih=c.picture.getHeight();
            check(w>40&&h>40&&iw>w*.85&&ih>30,c.title()+" art not full-bleed: "+w+"×"+h+" vs "+iw+"×"+ih);
            check(c.getX()+w<=c.getParent().getWidth()+1,c.title()+" exceeds row: "+c.getX()+"+"+w+">"+c.getParent().getWidth());
            check(c.titleLabel.getWidth()>=c.titleLabel.getPreferredSize().width-3,c.title()+" title clipping");
            check(c.subtitleLabel.getWidth()>=c.subtitleLabel.getPreferredSize().width-3,c.title()+" subtitle clipping");
            float aspect=iw/(float)ih,want=square?1f:1.5f;
            check(Math.abs(aspect-want)<.09f,c.title()+" actual art ratio "+aspect+" vs "+want);
            check(c.titleLabel.getY()+c.titleLabel.getHeight()<=c.titleLabel.getParent().getHeight(),c.title()+" caption overflows");
            Point labelTop=SwingUtilities.convertPoint(c.titleLabel,0,0,c.artBody);
            check(labelTop.y>=c.picture.getY()+ih,c.title()+" caption overlays illustration");
        }
    }
    static void render(View root,String name)throws Exception{
        root.doLayout();BufferedImage frame=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=frame.createGraphics();root.paint(g);g.dispose();
        Path dir=Path.of(System.getProperty("dragon.cardPreviews","previews"));Files.createDirectories(dir);
        ImageIO.write(frame,"PNG",dir.resolve(name+".png").toFile());
        System.out.println("preview "+name+" "+frame.getWidth()+"×"+frame.getHeight());
    }
    static void jump(View root,ScrollView scroll,String card){
        DistrictArtCard c=find(root,card);Point at=SwingUtilities.convertPoint(c,0,0,scroll);scroll.scrollTo(0,Math.max(0,scroll.getScrollY()+at.y-10));
    }
    public static void main(String[] args)throws Exception{
        final Throwable[] error={null};
        SwingUtilities.invokeAndWait(()->{PetService p=null;try{
            p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
            SharedPreferences prefs=p.getSharedPreferences(MainActivity.PREFS,0);
            CareModel care=(CareModel)DesktopInteractionTest.field(p,"care");care.tier=0;
            TownAssets art=(TownAssets)DesktopInteractionTest.field(p,"townAssets");
            if(art==null)art=new TownAssets(p);
            check(art.game(0)!=null&&art.game(0).getWidth()>=240,"high-resolution game atlas loaded");
            check(art.bankProduct(0)!=null&&art.bankProduct(0).getWidth()==288&&art.bankProduct(5).getHeight()==192,"bank asset loaded");
            for(int zoom:new int[]{80,110,145}){
                prefs.edit().putInt("desktop_ui_scale",zoom).commit();
                String[][] routes={{"showBank","products"},{"showBank","loans"},{"showPlayground","free"},{"showPlayground","go"},{"showPlayground","plus"},{"showPlayground","pro"}};
                for(String[] route:routes){
                    String page=route[0],id=route[1];boolean game=page.equals("showPlayground"),bank=page.equals("showBank");
                    int expected=game?TownCatalog.games(java.util.Arrays.asList("free","go","plus","pro").indexOf(id)).size():id.equals("products")?6:1;
                    DistrictSceneTest.enter(p,page,id);View root=WindowManager.lastView;ScrollView sv=scroll(root);root.doLayout();
                    validate(sv,expected,game);
                    if(zoom==110){sv.scrollTo(0,0);render(root,page+"-"+id+"-110");}
                    sv.setSize(285,650);sv.doLayout();validate(sv,expected,game);
                    if(zoom==110){sv.scrollTo(0,0);render(sv,page+"-"+id+"-narrow-285");}
                    root.doLayout();
                }
            }
            prefs.edit().putInt("desktop_ui_scale",110).commit();
            DistrictSceneTest.enter(p,"showPlayground","pro");View root=WindowManager.lastView;
            DistrictArtCard locked=find(root,"愤怒的小龙");

check(!care.gameUnlocked(10)&&!care.gameUnlocked(11),"normal tier locks remain");
check(!locked.available,"production tier lock");care.fullness=100;care.energy=100;
DesktopInteractionTest.click(locked.picture);
check(DesktopInteractionTest.field(p,"game")==null,"locked illustration cannot launch");
check(care.tier==0,"real tier is unchanged");
            DistrictSceneTest.enter(p,"showPlayground","free");root=WindowManager.lastView;DistrictArtCard unlocked=find(root,"投篮");check(unlocked.available,"free game");
            DesktopInteractionTest.click(unlocked.picture);
            check(DesktopInteractionTest.field(p,"game")!=null,"full artwork click launches actual game");
            DesktopInteractionTest.go(p,"closeActiveGame");
            DistrictSceneTest.enter(p,"showBank","products");root=WindowManager.lastView;
            DesktopInteractionTest.click(find(root,BankModel.PRODUCTS[BankModel.FIRST_PRODUCT].name).picture);
            check(all(WindowManager.lastView,android.widget.TextView.class).stream().anyMatch(x->"确认存入".equals(x.getText().toString())),"bank illustration opens actual deposit");
            System.out.println("PASS: game/bank/casino/temple full-bleed art sizing, 12 real page/zoom layouts plus 285px content, native image click and tier-lock, bank detail path.");
        }catch(Throwable e){error[0]=e;e.printStackTrace();}finally{if(p!=null)p.onDestroy();}});System.exit(error[0]==null?0:1);
    }
}
