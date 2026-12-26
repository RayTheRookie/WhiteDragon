package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import java.util.concurrent.ConcurrentHashMap;
import java.io.InputStream;
/** Small local illustration cache. Product atlas positions match stable model IDs. */
final class TownAssets {
    private final Context context;
    private final ConcurrentHashMap<String,Bitmap> cache=new ConcurrentHashMap<>();
    TownAssets(Context c){context=c;try(InputStream in=context.getAssets().open("town_map_layout.json")){TownMapGeometry.configure(in);}catch(Exception ignored){}}
    Bitmap image(String asset){
        if(cache.containsKey(asset))return cache.get(asset);
        Bitmap b=null;if(CasinoSceneBitmapCache.isCasinoAsset(asset)){b=CasinoSceneBitmapCache.load(context,asset);}else try(InputStream in=context.getAssets().open(asset)){b=ScenePalette.quiet(context,BitmapFactory.decodeStream(in),asset);}catch(Exception ignored){}
        if(b!=null)cache.putIfAbsent(asset,b);return b;
    }
    Bitmap product(boolean food,int index){
        if(index<0||index>=(food?CareModel.NAME.length:CareModel.STORE_NAME.length))return null;
        String key=(food?"f":"g")+index;if(cache.containsKey(key))return cache.get(key);
        boolean extra=index>=(food?15:14);
        Bitmap sheet=image(extra?"product_expansion.webp":food?"product_food.webp":"product_goods.webp");
        Bitmap icon=null;
        int cols=extra?4:5,rows=extra?4:3;
        // Expansion atlas: each tier occupies one row; food/drink, wash/gift in columns.
        int cell=extra?((index-(food?15:14))/2*4+(index-(food?15:14))%2+(food?0:2)):index;
        if(sheet!=null&&sheet.getWidth()%cols==0&&sheet.getHeight()%rows==0){int w=sheet.getWidth()/cols,h=sheet.getHeight()/rows;icon=Bitmap.createBitmap(sheet,cell%cols*w,cell/cols*h,w,h);}
        if(icon!=null)cache.putIfAbsent(key,icon);return icon;
    }
    Bitmap workshop(boolean tool,int index){
        int cell=tool?12+index:index;if(cell<0||cell>=16)return null;String key="work"+cell;if(cache.containsKey(key))return cache.get(key);
        Bitmap sheet=image("workshop_materials.webp"),icon=null;
        if(sheet!=null&&sheet.getWidth()%4==0&&sheet.getHeight()%4==0){int w=sheet.getWidth()/4,h=sheet.getHeight()/4;icon=Bitmap.createBitmap(sheet,cell%4*w,cell/4*h,w,h);}if(icon!=null)cache.putIfAbsent(key,icon);return icon;
    }
    // Bank uses the existing shop/cashier illustration without cropping.
    Bitmap bankArt(){return image("town_bank.webp");}
    void prewarm(){
        appIcon();
        for(String name:new String[]{"town_shop.webp","town_bag.webp","town_play.webp","town_daily.webp","town_settings.webp","town_bank.webp","town_workshop.webp","town_lottery.webp","town_casino.webp","town_temple.webp","town_map.webp","town_buildings.webp","town_head.webp","map_backpack.webp"})image(name);
        image(TownMapGeometry.mapFile());image(TownMapGeometry.buildingFile());image(TownMapGeometry.headFile());image(TownMapGeometry.settingsFile());image(TownMapGeometry.backpackFile());
        for(TownMapGeometry.Site site:TownMapGeometry.sites())if(site.file!=null&&!site.file.isEmpty())image(site.file);
        for(TownMapGeometry.Decoration decor:TownMapGeometry.decorations())image(decor.file);
        bankArt();
        for(int i=0;i<CareModel.GAME_COUNT;i++)game(i);
        for(int i=0;i<7;i++)junk(i);
        for(int i=0;i<CareModel.NAME.length;i++)product(true,i);
        for(int i=0;i<CareModel.STORE_NAME.length;i++)product(false,i);
        for(int i=0;i<12;i++)workshop(false,i);
        for(int i=0;i<4;i++)workshop(true,i);
    }
    Bitmap appIcon(){return image("pet_icon.png");}
    Bitmap game(int id){if(id==CareModel.RESCUE_GAME)return image("rescue_card.png");return cell("game_icons.webp","game",id,4,3);}
    Bitmap daily(int id){return cell("daily_icons.png","daily",id,3,2);}
    Bitmap bankProduct(int index){Bitmap b=cell("bank_product_icons.webp","bankProduct",index,4,2);return b==null?bankArt():b;}
    Bitmap junk(int id){return cell("junk_icons.webp","junk",id,4,2);}
    private Bitmap cell(String file,String prefix,int id,int cols,int rows){
        if(id<0||id>=cols*rows)return null;
        String key=prefix+id;
        if(cache.containsKey(key))return cache.get(key);
        Bitmap sheet=image(file);
        if(sheet==null||sheet.getWidth()%cols!=0||sheet.getHeight()%rows!=0)return null;
        int w=sheet.getWidth()/cols,h=sheet.getHeight()/rows;
        Bitmap b=Bitmap.createBitmap(sheet,id%cols*w,id/cols*h,w,h);
        if(b!=null)cache.put(key,b);
        return b;
    }
    Bitmap portrait(){
        if(cache.containsKey("portrait"))return cache.get("portrait");
        Bitmap sheet=PetView.coreBitmap(),b=null;if(sheet!=null)b=Bitmap.createBitmap(sheet,0,0,sheet.getWidth()/8,sheet.getHeight()/3);
        if(b!=null)cache.putIfAbsent("portrait",b);return b;
    }
}
