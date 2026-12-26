package com.peachice.whitedragon;
import android.content.Context;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import org.json.*;

/** Data-driven scene routes: every district has independent artwork, character slot, and hit regions. */
final class DistrictSceneData {
    static final class Target {
        final String id,label;final float[] rect,anchor;
        Target(String id,String label,float[] r,float[] a){this.id=id;this.label=label;rect=r;anchor=a;}
    }
    final String file,clerkFile;final Target[] targets;final float[] clerk,greeting;
    DistrictSceneData(String file,String clerkFile,Target[] targets,float[] clerk,float[] greeting){this.file=file;this.clerkFile=clerkFile;this.targets=targets;this.clerk=clerk;this.greeting=greeting;}
    static DistrictSceneData load(Context context,String district,boolean wide){
        String path="district_"+district+"_";
        try(InputStream in=context.getAssets().open(path+"layout.json")){
            ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)b.write(buf,0,n);
            JSONObject obj=new JSONObject(b.toString("UTF-8")).getJSONObject(wide?"wide":"portrait");JSONArray arr=obj.getJSONArray("targets");
            ArrayList<Target> list=new ArrayList<>();java.util.HashSet<String> ids=new java.util.HashSet<>();
            for(int i=0;i<arr.length();i++){JSONObject t=arr.getJSONObject(i);String id=t.getString("id"),label=t.getString("label");float[] r=values(t.getJSONArray("rect"),4),a=values(t.getJSONArray("labelAnchor"),2);
                if(!ids.add(id)||r[0]>=r[2]||r[1]>=r[3])throw new JSONException("invalid target");list.add(new Target(id,label,r,a));}
            float[] c=values(obj.getJSONArray("clerk"),4);if(c[0]>=c[2]||c[1]>=c[3])throw new JSONException("clerk");
            float[] g=obj.has("greetingAnchor")?values(obj.getJSONArray("greetingAnchor"),2):new float[]{(c[0]+c[2])/2,Math.max(.06f,c[1]-.035f)};
            return new DistrictSceneData(path+(wide?"wide":"portrait")+".webp",path+"clerk.png",list.toArray(new Target[0]),c,g);
        }catch(Exception ex){throw new IllegalStateException("Missing district scene "+district,ex);}
    }
    static float[] values(JSONArray array,int n)throws JSONException{
        if(array.length()!=n)throw new JSONException("unexpected coordinates");float[] a=new float[n];
        for(int i=0;i<n;i++){a[i]=(float)array.getDouble(i);if(Float.isNaN(a[i])||a[i]<0||a[i]>1)throw new JSONException("out of range");}return a;
    }
    int hit(float x,float y){
        if(inside(clerk,x,y))return targets.length;
        for(int i=0;i<targets.length;i++)if(inside(targets[i].rect,x,y))return i;return -1;
    }
    static boolean inside(float[] r,float x,float y){return x>=r[0]&&x<=r[2]&&y>=r[1]&&y<=r[3];}
}
