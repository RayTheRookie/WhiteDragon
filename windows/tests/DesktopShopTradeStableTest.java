package com.peachice.whitedragon;

import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.ScrollView;
import java.lang.reflect.*;
import java.awt.Component;
import java.awt.Container;
import java.util.function.BooleanSupplier;
import javax.swing.SwingUtilities;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

/** Actual supermarket hotspot, buttons, and retained scene/banner/HUD; disposable offscreen peers. */
public final class DesktopShopTradeStableTest {
    static final class OffscreenWindows extends WindowManager {
        void off(LayoutParams p){p.x=-10000;p.y=-10000;p.flags|=LayoutParams.FLAG_NOT_FOCUSABLE;}
        @Override public void addView(View v,LayoutParams p){off(p);super.addView(v,p);}
        @Override public void addDismissibleView(View v,LayoutParams p,BooleanSupplier protect,Runnable dismiss){off(p);super.addDismissibleView(v,p,protect,dismiss);}
        @Override public void updateViewLayout(View v,LayoutParams p){off(p);super.updateViewLayout(v,p);}
        @Override public void relayoutView(View v,LayoutParams p){off(p);super.relayoutView(v,p);}
    }
    static Object get(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
    static void set(Object o,String n,Object v)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
    static TextView text(Component root,String label){
        return all(root,TextView.class).stream().filter(t->label.equals(t.getText().toString())).findFirst().orElseThrow(()->new AssertionError("missing "+label));
    }
    static TextView prefix(Component root,String label){
        return all(root,TextView.class).stream().filter(t->t.getText().toString().startsWith(label)).findFirst().orElseThrow(()->new AssertionError("missing "+label));
    }
    static Component row(Component root,String label){return text(root,label).getParent();}
    static void enter(PetService p,int zone)throws Exception{
        call(p,"showShop");ShopSceneTest.tap(all(WindowManager.lastView,ShopSceneView.class).get(0),zone);
    }
    static final class Stable {
        final PetService p;final Object page,chrome,card,compact;final View root;final DesktopBanner banner;
        Stable(PetService p)throws Exception{
            this.p=p;page=get(p,"currentTownPage");chrome=get(p,"townChrome");card=get(page,"card");compact=get(chrome,"compact");root=WindowManager.lastView;
            banner=all((Component)card,DesktopBanner.class).get(0);
        }
        void same()throws Exception{
            check(page==get(p,"currentTownPage")&&chrome==get(p,"townChrome"),"trade replaced page/chrome");
            check(card==get(page,"card")&&compact==get(chrome,"compact"),"trade replaced card/HUD");
            check(root==WindowManager.lastView&&all((Component)card,DesktopBanner.class).get(0)==banner,"trade replaced shell/banner");
        }
    }
    static void run()throws Exception{
        PetService p=new PetService();p.onCreate();set(p,"wm",new OffscreenWindows());p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        try{
            CareModel c=(CareModel)get(p,"care");WorkshopEconomy w=(WorkshopEconomy)get(p,"workshop");c.tier=3;c.coins=1000000;c.fullness=c.energy=c.health=100;
            w.rawBag[0]=2;
            enter(p,ShopSceneGeometry.SUPPLY);Stable stable=new Stable(p);
            ScrollView scroll=(ScrollView)get(stable.page,"scroll");scroll.scrollTo(0,60);int y=scroll.getScrollY();
            Component flour=row((Component)stable.card,"面粉  ×2");int wallet=c.coins;
            click(prefix(flour,"购 "));stable.same();check(w.rawBag[0]==3&&c.coins<wallet,"real raw purchase");
            check(scroll.getScrollY()==y,"scroll moved on direct purchase");
            check(text((Component)stable.card,"面粉  ×3").getParent()==flour,"quantity label rebuilt");
            check(text((Component)stable.card,"✦ "+CareModel.tokenLabel(c.coins)+" Tokens")!=null,"wallet updated");
            click(prefix(flour,"售 "));stable.same();check(w.rawBag[0]==2,"raw sale");
            ((Runnable)get(p,"marketRefresh")).run();stable.same();check(scroll.getScrollY()==y,"quote refresh moved list");
            click(text(flour,"批量购入"));check(stable.page!=get(p,"currentTownPage"),"bulk dialog did not open");
            click(text(WindowManager.lastView,"确认购入"));stable.same();check(w.rawBag[0]>2,"bulk purchase");
            // Quick bag excursion restores the original supply page, without reloading the banner.
            click((View)get(chrome(p),"bagIcon"));click((View)get(chrome(p),"bagIcon"));stable.same();
            enter(p,ShopSceneGeometry.CHECKOUT);Stable sold=new Stable(p);int prior=w.rawBag[0];
            Component flourSell=row((Component)sold.card,"面粉  ×"+prior);click(prefix(flourSell,"售 "));sold.same();check(w.rawBag[0]==prior-1,"checkout single sale");
            click(text(flourSell,"卖全部"));click(text(WindowManager.lastView,"确认出售"));sold.same();check(w.rawBag[0]==0,"checkout bulk sale");
            // All four list shelves retain the same static art and local quantities after buying/selling.
            for(int zone=0;zone<4;zone++){
                enter(p,zone);Stable shelf=new Stable(p);boolean food=zone<2;
                int item=(food?TownCatalog.food(zone==1):TownCatalog.goods(zone==2)).get(0);
                int kind=food?WorkshopEconomy.FOOD:WorkshopEconomy.GOODS;int count=w.count(c,kind,item);
                Component product=row((Component)shelf.card,WorkshopEconomy.name(kind,item));
                click(prefix(product,"购 "));shelf.same();check(w.count(c,kind,item)==count+1,"shelf buy "+zone);
                click(prefix(product,"售 "));shelf.same();check(w.count(c,kind,item)==count,"shelf sell "+zone);
                click(text(product,WorkshopEconomy.name(kind,item)));Object detail=get(p,"currentTownPage");check(detail!=shelf.page,"product details opened");
                click(prefix(WindowManager.lastView,"购买 · "));check(get(p,"currentTownPage")==detail&&w.count(c,kind,item)==count+1,"detail buy in-place");
                WindowManager.lastView.doLayout();click(prefix(WindowManager.lastView,"出售 1 件 · "));check(get(p,"currentTownPage")==detail&&w.count(c,kind,item)==count,"detail sell in-place");
                click(control(WindowManager.lastView,"返回上一页"));shelf.same();
            }
            enter(p,ShopSceneGeometry.STYLE);Stable styles=new Stable(p);
            java.util.List<ComicBubble> previews=all((Component)styles.card,ComicBubble.class);
            check(previews.size()==1+Cosmetics.SKIN_NAMES.length+Cosmetics.FONT_NAMES.length,"current and independent style previews");
            Cosmetics cosmetic=(Cosmetics)get(p,"cosmetics");int beforeStyle=c.coins;
            Component skinCard=text((Component)styles.card,Cosmetics.SKIN_NAMES[1]).getParent().getParent();
            click(prefix(skinCard,"解锁并装备"));styles.same();check(cosmetic.skin==1&&cosmetic.font==0&&c.coins==beforeStyle-Cosmetics.SKIN_PRICE[1],"independent skin purchase");
            Component fontCard=text((Component)styles.card,Cosmetics.FONT_NAMES[2]).getParent().getParent();
            click(prefix(fontCard,"解锁并装备"));styles.same();check(cosmetic.skin==1&&cosmetic.font==2&&c.coins==beforeStyle-Cosmetics.SKIN_PRICE[1]-Cosmetics.FONT_PRICE[2],"independent font purchase");
            check(ComicBubble.equippedSkin()==1&&ComicBubble.equippedFont()==2,"global spoken style follows equipment");
            check(all((Component)styles.card,ComicBubble.class).equals(previews),"all preview views updated in place");
            click(text(skinCard,"正在使用"));check(c.coins==beforeStyle-Cosmetics.SKIN_PRICE[1]-Cosmetics.FONT_PRICE[2],"equipped action cannot charge twice");
            Component pixelCard=text((Component)styles.card,Cosmetics.FONT_NAMES[5]).getParent().getParent();
            int beforePixel=c.coins;click(prefix(pixelCard,"解锁并装备"));styles.same();
            check(cosmetic.skin==1&&cosmetic.font==5&&cosmetic.owns(false,2)&&cosmetic.owns(false,5)&&c.coins==beforePixel-Cosmetics.FONT_PRICE[5],"pixel font independent purchase leaves skin and prior fonts");
            check(ComicBubble.equippedSkin()==1&&ComicBubble.equippedFont()==5&&all((Component)styles.card,ComicBubble.class).equals(previews),"pixel font equips global style, retains previews");
            click(text(pixelCard,"正在使用"));check(c.coins==beforePixel-Cosmetics.FONT_PRICE[5],"pixel equip does not double charge");
            click(text(fontCard,"装备"));check(cosmetic.font==2&&cosmetic.skin==1&&c.coins==beforePixel-Cosmetics.FONT_PRICE[5],"previous owned font re-equips without charge");
            check(p.getSharedPreferences(MainActivity.PREFS,0).getInt("cosmetic_font",-1)==2&&(p.getSharedPreferences(MainActivity.PREFS,0).getInt("cosmetic_owned_fonts",0)&(1<<5))!=0,"pixel ownership persisted independently");
            // Real bundled pixel face and all six-by-six actual speech render paths.
            android.graphics.Typeface pixel=ComicBubble.font(p,5);
            check(pixel.font.getPSName().equals("Z-Labs-RoundPix-12px-M-CN-Regular")&&pixel.font.canDisplay('龙')&&pixel.font.canDisplay('A'),"pixel asset is actual installed face, not generic fallback");
            for(int skinId=0;skinId<Cosmetics.SKIN_NAMES.length;skinId++)for(int fontId=0;fontId<Cosmetics.FONT_NAMES.length;fontId++){
                ComicBubble combo=new ComicBubble(p,"小龙开心啦 123 ABC 🌟","",skinId,fontId);int width=260;
                combo.prepareWidthForMeasure(width);int height=combo.finishMeasuredHeight(width,combo.measureFor(width).height+4);
                combo.setSize(width,height);combo.doLayout();check(skinId==0||combo.hasArt(),"skin asset for pair "+skinId+"/"+fontId);
                TextView face=(TextView)get(combo,"mainText");check(face.getWidth()>0&&face.getHeight()>=face.measureFor(face.getWidth()).height,"all pairs text fits "+skinId+"/"+fontId);
                java.lang.reflect.Method resolved=TextView.class.getDeclaredMethod("resolved");resolved.setAccessible(true);
                if(fontId==5)check(((java.awt.Font)resolved.invoke(face)).getPSName().equals(pixel.font.getPSName()),"mixed glyphs retain pixel face for CJK");
                java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(width,height,java.awt.image.BufferedImage.TYPE_INT_ARGB);java.awt.Graphics2D painter=image.createGraphics();combo.paint(painter);painter.dispose();
                java.awt.Rectangle field=SwingUtilities.convertRectangle(face,new java.awt.Rectangle(0,0,face.getWidth(),face.getHeight()),combo);
                int dark=0;for(int py=Math.max(0,field.y);py<Math.min(height,field.y+field.height);py++)for(int px=Math.max(0,field.x);px<Math.min(width,field.x+field.width);px++){int argb=image.getRGB(px,py);if((argb>>>24)>200&&((argb>>16)&255)<145&&((argb>>8)&255)<145&&(argb&255)<145)dark++;}
                check(dark>10,"all pairs actual visible glyphs "+skinId+"/"+fontId);
                // Native renderer's actual resolved font measurement; wrap two
                // lines at a 9-character budget without orphaning final punctuation.
                TextView speech=new SpeechTextView(p);speech.setTextSize(15);speech.setTypeface(ComicBubble.font(p,fontId));speech.setMixedGlyphFallback(fontId>0);
                String nine="嗨，今天也很开心呀！";speech.setText(nine);
                java.lang.reflect.Method lineMethod=TextView.class.getDeclaredMethod("lines",int.class);lineMethod.setAccessible(true);
                java.awt.Font activeFace=(java.awt.Font)resolved.invoke(speech);
                int nineWidth=speech.getFontMetrics(activeFace).stringWidth(nine.substring(0,9));
                java.util.List<String> actual=(java.util.List<String>)lineMethod.invoke(speech,nineWidth);
                check(String.join("",actual).equals(nine)&&actual.size()>=2&&!actual.get(actual.size()-1).startsWith("！"),"actual speech wrap retains all glyphs, no orphan punctuation "+skinId+"/"+fontId+" "+actual);
            }
            // Compact layout holds for the actual art, all fonts and the fixed shop preview.
            for(int skinId:new int[]{1,3,4,5}){
                android.graphics.Bitmap source;
                try(java.io.InputStream stream=p.getAssets().open("bubble_skin_"+skinId+".webp")){source=android.graphics.BitmapFactory.decodeStream(stream);}
                float rx=ComicBubble.compactInsetX(skinId),ry=ComicBubble.compactInsetY(skinId);
                for(int rowY=(int)(256*ry)-2;rowY<=256*(1-ry)+2;rowY++)for(int x=(int)(640*rx)-2;x<=640*(1-rx)+2;x++){
                    int ink=source.getPixel(x,rowY);double luminance=((ink>>16)&255)*.2126+((ink>>8)&255)*.7152+(ink&255)*.0722;
                    check((ink>>>24)>=250&&luminance>=205,"compact text rectangle excludes all dark/transparent ornament pixels "+skinId);
                }
                for(int fontId=0;fontId<Cosmetics.FONT_NAMES.length;fontId++){
                    int width=220;String copy="爸爸，今天也很开心呀！";
                    ComicBubble oldLayout=new ComicBubble(p,copy,"",skinId,fontId);
                    int oldPad=14+(int)Math.ceil((width-28)*.24f);
                    oldLayout.setPadding(oldPad,14,oldPad,14);
                    int oldHeight=28+(int)Math.ceil((Math.max(12,oldLayout.measureFor(width).height+4-28)+2)/.36f);
                    ComicBubble compact=new ComicBubble(p,copy,"",skinId,fontId);
                    compact.prepareWidthForMeasure(width);
                    int currentHeight=compact.finishMeasuredHeight(width,compact.measureFor(width).height+4);
                    compact.setSize(width,currentHeight);compact.doLayout();
                    TextView compactFace=(TextView)get(compact,"mainText");
                    check(currentHeight<=oldHeight*.80f,"compact speech reduces old tall body by >=20% "+skinId+"/"+fontId+": "+oldHeight+" -> "+currentHeight);
                    check(compactFace.getHeight()>=compactFace.measureFor(compactFace.getWidth()).height,"compact short copy fits "+skinId+"/"+fontId);
                    ComicBubble preview=new ComicBubble(p,copy,"",skinId,fontId);preview.setCompactPreview();preview.setSize(300,136);preview.doLayout();
                    TextView previewFace=(TextView)get(preview,"mainText");
                    check(previewFace.getHeight()>=previewFace.measureFor(previewFace.getWidth()).height,"compact fixed preview text fits "+skinId+"/"+fontId);
                    java.awt.image.BufferedImage previewImage=new java.awt.image.BufferedImage(300,136,java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    java.awt.Graphics2D previewGraphics=previewImage.createGraphics();preview.paint(previewGraphics);previewGraphics.dispose();
                    int first=136,last=-1;for(int rowY=0;rowY<136;rowY++)if((previewImage.getRGB(150,rowY)>>>24)>200){first=Math.min(first,rowY);last=rowY;}
                    check(last>=first&&last-first<100,"fixed shop preview actually paints compact body "+skinId+"/"+fontId);
                }
            }
            // Ordinary bag, exact retained cards when count changes but item remains.
            c.foodBag[0]=3;c.storeBag[0]=2;w.rawBag[0]=3;w.oddBag[0]=1;call(p,"showBag");Stable bag=new Stable(p);
            Component foodCard=row((Component)bag.card,CareModel.NAME[0]);TextView qty=text(foodCard,"×3");
            click(text(foodCard,CareModel.NAME[0]));Object foodDetail=get(p,"currentTownPage");
            click(prefix(WindowManager.lastView,"出售 1 件 · "));check(get(p,"currentTownPage")==foodDetail&&c.foodBag[0]==2,"bag food sale in place");
            click(control(WindowManager.lastView,"返回上一页"));bag.same();check(text(foodCard,"×2")==qty,"bag quantity updated in original card");
            // Canceling overfeeding preserves the exact details and bag objects.
            click(text(foodCard,CareModel.NAME[0]));foodDetail=get(p,"currentTownPage");c.fullness=100;
            click(text(WindowManager.lastView,"喂给小龙"));check(get(p,"currentTownPage")!=foodDetail&&c.foodBag[0]==2,"overfeed confirmation without use");
            click(text(WindowManager.lastView,"不喂了"));check(get(p,"currentTownPage")==foodDetail,"cancel restores exact food details");
            click(control(WindowManager.lastView,"返回上一页"));bag.same();
            Component rawCard=row((Component)bag.card,"面粉 ×3");click((View)rawCard);Object rawDetail=get(p,"currentTownPage");
            click(prefix(WindowManager.lastView,"售 "));check(get(p,"currentTownPage")==rawDetail&&w.rawBag[0]==2,"raw bag sale in place");
            click(text(WindowManager.lastView,"卖全部"));click(text(WindowManager.lastView,"确认出售"));check(get(p,"currentTownPage")==rawDetail&&w.rawBag[0]==0,"raw bulk sale retains detail");
            click(control(WindowManager.lastView,"返回上一页"));bag.same();check(all((Component)bag.card,TextView.class).stream().noneMatch(t->t.getText().toString().startsWith("面粉 ×")),"zero raw item removed locally");
            Component oddCard=row((Component)bag.card,WorkshopEconomy.name(WorkshopEconomy.TRASH,1)+" ×1");click((View)oddCard);
            click(text(WindowManager.lastView,"使用一次"));bag.same();check(w.oddBag[0]==0,"odd item use returns stable bag");
            // Backdated disposable game ticket: claiming from backpack keeps art and HUD mounted.
            LotteryModel lottery=(LotteryModel)get(p,"lottery"),fixture=new LotteryModel(42);
            long oldWall=System.currentTimeMillis()-24L*3600000L;CareModel virtualWallet=new CareModel();virtualWallet.coins=100000;
            check(fixture.buyTown(virtualWallet,new int[]{1,2,3,4,5,6},1,oldWall).accepted&&lottery.restore(fixture.save()),"virtual pending ticket fixture");
            call(p,"showBag");Stable paperBag=new Stable(p);
            LotteryTicketPouch pouch=all((Component)paperBag.card,LotteryTicketPouch.class).get(0);
            click(prefix(pouch,"揭晓并领取 #"));paperBag.same();check(lottery.ticketCount()==0&&all((Component)paperBag.card,LotteryTicketPouch.class).get(0)==pouch,"ticket claim preserves pouch and bag");
            check(prefix((Component)paperBag.card,"携带 ").getText().toString().equals("携带 "+((Integer)DesktopSleepFallTest.call(p,"bagCount",new Class[0]))+" 件物品"),"ticket claim updates bag total");
            // Quick feed and bath actually use stock and return to the same prior shelf and chrome.
            enter(p,ShopSceneGeometry.SUPPLY);Stable quick=new Stable(p);c.fullness=30;
            click((View)get(chrome(p),"bagIcon"));click(text(WindowManager.lastView,CareModel.NAME[0]));click(text(WindowManager.lastView,"喂给小龙"));
            quick.same();check(c.foodBag[0]==1,"quick feed consumes one and returns exact origin");
            click((View)get(chrome(p),"bagIcon"));click(text(WindowManager.lastView,CareModel.STORE_NAME[0]));click(text(WindowManager.lastView,"给小龙使用"));
            quick.same();check(c.storeBag[0]==1,"quick bath uses one and returns exact origin");
            // Non-quick meal still intentionally closes the menu for the pet animation.
            call(p,"showShop");call(p,"showBag");c.fullness=20;
            click(text(WindowManager.lastView,CareModel.NAME[0]));click(text(WindowManager.lastView,"喂给小龙"));
            check(c.foodBag[0]==0&&get(p,"panel") instanceof ComicBubble,"normal feed shows the pet bubble instead of remounting bag");
            // Standalone desktop opacity is a separate persisted choice, never a scene style.
            call(p,"showSettings");android.widget.SeekBar opacity=all(WindowManager.lastView,android.widget.SeekBar.class).stream().filter(v->"桌面气泡背景不透明度".equals(v.getToolTipText())).findFirst().orElseThrow();
            check(opacity.getProgress()==29,"desktop opacity default is 84%");
            int oy=opacity.getHeight()/2;
            for(int x:new int[]{1,Math.max(1,opacity.getWidth()-1)}){
                for(java.awt.event.MouseListener listener:opacity.getMouseListeners()){
                    listener.mousePressed(new java.awt.event.MouseEvent(opacity,java.awt.event.MouseEvent.MOUSE_PRESSED,100,0,x,oy,1,false,java.awt.event.MouseEvent.BUTTON1));
                    listener.mouseReleased(new java.awt.event.MouseEvent(opacity,java.awt.event.MouseEvent.MOUSE_RELEASED,120,0,x,oy,1,false,java.awt.event.MouseEvent.BUTTON1));
                }
                int expected=x==1?55:100;check(p.getSharedPreferences(MainActivity.PREFS,0).getInt("desktop_bubble_opacity",-1)==expected,"actual opacity slider persists "+expected);
            }
            call(p,"showSettings");opacity=all(WindowManager.lastView,android.widget.SeekBar.class).stream().filter(v->"桌面气泡背景不透明度".equals(v.getToolTipText())).findFirst().orElseThrow();
            check(opacity.getProgress()==45,"settings reopen reads opacity preference");
            check(cosmetic.skin==1&&cosmetic.font==2&&ComicBubble.equippedSkin()==1&&ComicBubble.equippedFont()==2,"opacity leaves independent equipment intact");
            ComicBubble desktop=new ComicBubble(p,"","",0,0);desktop.setSize(200,110);desktop.doLayout();
            for(int percent:new int[]{55,84,100}){
                desktop.setDesktopOpacity(percent);java.awt.image.BufferedImage png=new java.awt.image.BufferedImage(200,110,java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g=png.createGraphics();desktop.paint(g);g.dispose();
                int actual=png.getRGB(100,55)>>>24;check(Math.abs(actual-Math.round(percent*255/100f))<=2,"actual standalone vector alpha "+actual+" expected "+percent);
            }
            check((ComicBubble.fillColor(0)>>>24)==255&&(ComicBubble.topColor(0)>>>24)==255&&new ComicBubble(p,"","",1,2).desktopOpacity()==100,"scene preview and shared vector fills stay opaque");
            System.out.println("PASS all seven shelf routes, direct trade retains page/banner/HUD/scroll, hourly reprice, bulk buy/sell, quick bag restore, retained bag/detail sale, overfeed cancel, odd use and normal/quick feeding.");
        }finally{p.onDestroy();}
    }
    static Object chrome(PetService p)throws Exception{return get(p,"townChrome");}
    public static void main(String[] args)throws Exception{
        if(System.getenv("LOCALAPPDATA")==null||!System.getenv("LOCALAPPDATA").contains("isolated"))throw new IllegalStateException("isolated profile required");
        Throwable[] err={null};SwingUtilities.invokeAndWait(()->{try{run();}catch(Throwable t){t.printStackTrace();err[0]=t;}});
        System.exit(err[0]==null?0:1);
    }
}