package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import java.util.HashMap;
import java.io.InputStream;
/** Small local illustration cache. Product atlas positions match stable model IDs. */
final class TownAssets {
    private final Context context;
    private final HashMap<String,Bitmap> cache=new HashMap<>();
    TownAssets(Context c){context=c;}
    Bitmap image(String asset){
        if(cache.containsKey(asset))return cache.get(asset);
        Bitmap b=null;if(CasinoSceneBitmapCache.isCasinoAsset(asset)){b=CasinoSceneBitmapCache.load(context,asset);}else try(InputStream in=context.getAssets().open(asset)){BitmapFactory.Options options=new BitmapFactory.Options();options.inMutable=ScenePalette.role(asset)!=ScenePalette.NONE;b=ScenePalette.quiet(context,BitmapFactory.decodeStream(in,null,options),asset);}catch(Exception ignored){}
        cache.put(asset,b);return b;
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
        cache.put(key,icon);return icon;
    }
    Bitmap workshop(boolean tool,int index){
        int cell=tool?12+index:index;if(cell<0||cell>=16)return null;String key="work"+cell;if(cache.containsKey(key))return cache.get(key);
        Bitmap sheet=image("workshop_materials.webp"),icon=null;
        if(sheet!=null&&sheet.getWidth()%4==0&&sheet.getHeight()%4==0){int w=sheet.getWidth()/4,h=sheet.getHeight()/4;icon=Bitmap.createBitmap(sheet,cell%4*w,cell/4*h,w,h);}cache.put(key,icon);return icon;
    }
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
    Bitmap bankArt(){return image("town_bank.webp");}
    Bitmap portrait(){
        if(cache.containsKey("portrait"))return cache.get("portrait");
        Bitmap sheet=PetView.coreBitmap(),b=null;if(sheet!=null)b=Bitmap.createBitmap(sheet,0,0,sheet.getWidth()/8,sheet.getHeight()/3);
        cache.put("portrait",b);return b;
    }
}
