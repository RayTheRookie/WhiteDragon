package com.peachice.whitedragon;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.InputStream;
import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Storybook town: one camera in screen coordinates, fixed native HUD, data-driven locations. */
final class TownMapView extends LinearLayout {
    private static final int INK=0xff503d67,SOFT=0xff947eaa;
    private static final int[] STAT_FILL={0xffe7b8d7,0xffb8ded1,0xfff0d6ae,0xffd2c5eb,0xffc3d9ef,0xffc4e0d2,0xfff0c9d4,0xffbde4e7};
    private static final int[] TRAVEL_EXPRESSIONS={3,2,3,4,3,6,2,3};
    private static final Executor LOADER=new ThreadPoolExecutor(0,1,10,TimeUnit.SECONDS,new LinkedBlockingQueue<Runnable>());
    private static volatile SoftReference<MapArt> warm=new SoftReference<>(null);
    private static volatile int cacheEpoch;
    static void trimCache(){cacheEpoch++;warm=new SoftReference<>(null);}
    private static final class MapArt {
        final Map<String,Bitmap> images;
        MapArt(Map<String,Bitmap> images){this.images=images;}
        Bitmap image(String name){return images.get(name);}
    }
    private static Bitmap image(Context c,String name){
        try(InputStream in=c.getAssets().open(name)){
            BitmapFactory.Options options=new BitmapFactory.Options();options.inScaled=false;return BitmapFactory.decodeStream(in,null,options);
        }catch(Exception ex){return null;}
    }
    private static synchronized MapArt load(Context c){
        MapArt cached=warm.get();if(cached!=null)return cached;
        int epoch=cacheEpoch;Map<String,Bitmap> images=new HashMap<>();
        List<String> paths=new ArrayList<>();
        paths.add(TownMapGeometry.mapFile());paths.add(TownMapGeometry.buildingFile());paths.add(TownMapGeometry.headFile());
        paths.add(TownMapGeometry.settingsFile());paths.add(TownMapGeometry.backpackFile());
        for(TownMapGeometry.Decoration d:TownMapGeometry.decorations())paths.add(d.file);
        for(TownMapGeometry.Site s:TownMapGeometry.sites())if(!s.file.isEmpty())paths.add(s.file);
        for(String path:paths)if(!images.containsKey(path)){Bitmap b=image(c,path);if(b!=null)images.put(path,b);}
        MapArt ready=new MapArt(images);if(epoch==cacheEpoch)warm=new SoftReference<>(ready);return ready;
    }
    /** Top status and bottom controls stay outside the map art: no overlapping transformed HUD. */
    static int chromeDp(){return TownMapGeometry.MAP_CHROME_DP;}
    private final int origin;
    private final IntConsumer arrive;
    private final Supplier<MapHudState> stateSource;
    private final MapViewport viewport;
    private final FrameLayout mapFrame;
    private final TextView note;
    private final TownHudStatus compact,expanded;
    private final IconButton settings,bag;
    private MapArt art;
    private MapHudState state;
    private ValueAnimator journey,nightTransition;
    private boolean detached,travelling,loaded,expandedOpen;
    private int destination=-1;
    private long journeyStarted;
    private final Runnable hudTick=new Runnable(){public void run(){if(detached||!isAttachedToWindow())return;refreshHud();postDelayed(this,500);}};
    private final Runnable timeTick=new Runnable(){public void run(){if(detached||!isAttachedToWindow())return;updateNight();postDelayed(this,15000);}};
    TownMapView(Context c,int previous,Supplier<MapHudState> supplier,IntConsumer arrive,Runnable close){
        super(c);origin=TownMapGeometry.valid(previous);this.arrive=arrive;stateSource=supplier;
        setOrientation(VERTICAL);setBackground(round(0xfffbf8ff,23));setClipToOutline(true);setPadding(0,dp(2),0,dp(5));setElevation(dp(7));
        LinearLayout header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(5),0,dp(3),0);
        TextView title=label("龙龙小镇",17,INK,true);title.setSingleLine(true);title.setEllipsize(TextUtils.TruncateAt.END);
        header.addView(title,new LayoutParams(0,-1,1f));
        TownAssets hudArt=new TownAssets(c);compact=new TownHudStatus(c,hudArt,stateSource,false);
        header.addView(compact,new LayoutParams(dp(148),dp(45)));PressFeedback.bind(compact,v->toggleHud());
        header.addOnLayoutChangeListener((v,l,t0,r,b,ol,ot,or,ob)->{LayoutParams p=(LayoutParams)compact.getLayoutParams();int w=Math.max(1,Math.min(dp(148),Math.round((r-l)*.52f))),h=Math.max(1,Math.min(dp(45),Math.round(w*.3073f)));if(p.width!=w||p.height!=h){p.width=w;p.height=h;compact.setLayoutParams(p);}});
        TextView closeButton=label("×",19,INK,true);closeButton.setGravity(Gravity.CENTER);
        closeButton.setBackground(round(0xffeee4f7,11));closeButton.setContentDescription("收起小镇地图");closeButton.setClickable(true);closeButton.setFocusable(true);PressFeedback.bindNavigation(closeButton,v->close.run());
        LayoutParams closeParams=new LayoutParams(dp(30),dp(34));closeParams.leftMargin=dp(4);header.addView(closeButton,closeParams);addView(header,new LayoutParams(-1,dp(47)));

        mapFrame=new FrameLayout(c);mapFrame.setClipChildren(true);
        viewport=new MapViewport(c);mapFrame.addView(viewport,new FrameLayout.LayoutParams(-1,-1));
        // Only an explicitly expanded status panel may overlay the map; the compact HUD lives in the header.
        expanded=new TownHudStatus(c,hudArt,stateSource,true);expanded.setClickable(true);
        FrameLayout.LayoutParams reveal=new FrameLayout.LayoutParams(dp(254),dp(156),Gravity.TOP|Gravity.RIGHT);
        reveal.topMargin=dp(4);reveal.rightMargin=dp(5);mapFrame.addView(expanded,reveal);expanded.setVisibility(GONE);
        mapFrame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            FrameLayout.LayoutParams ep=(FrameLayout.LayoutParams)expanded.getLayoutParams();
            int ew=Math.max(1,Math.min(dp(254),r-l-dp(12))),eh=Math.max(1,Math.min(dp(156),b-t-dp(8)));
            if(ep.width!=ew||ep.height!=eh){ep.width=ew;ep.height=eh;expanded.setLayoutParams(ep);}
        });
        addView(mapFrame,new LayoutParams(-1,0,1f));
        LinearLayout controls=new LinearLayout(c);controls.setGravity(Gravity.CENTER_VERTICAL);
        settings=new IconButton(c,TownMapGeometry.SETTINGS);bag=new IconButton(c,TownMapGeometry.INVENTORY);
        controls.addView(settings,new LayoutParams(dp(50),dp(47)));
        LinearLayout zoom=new LinearLayout(c);zoom.setGravity(Gravity.CENTER);
        addZoom(zoom,"−","缩小地图",()->viewport.zoom(1/1.35f),32);
        addZoom(zoom,"全镇","查看整个小镇",()->viewport.overview(),48);
        addZoom(zoom,"+","放大地图",()->viewport.zoom(1.35f),32);
        controls.addView(zoom,new LayoutParams(0,dp(43),1f));controls.addView(bag,new LayoutParams(dp(50),dp(47)));addView(controls,new LayoutParams(-1,dp(47)));
        note=label("正在准备小镇…",10,SOFT,false);note.setGravity(Gravity.CENTER);note.setSingleLine(true);note.setEllipsize(TextUtils.TruncateAt.END);note.setBackground(round(0xddfff8ef,8));
        note.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addView(note,new LayoutParams(-1,dp(20)));
        viewport.setNight(TownMapGeometry.nightFraction(System.currentTimeMillis()));refreshHud();
        MapArt ready=warm.get();if(ready!=null)install(ready);
        else{Context app=c.getApplicationContext();if(app==null)app=c;final Context context=app;LOADER.execute(()->{MapArt a=load(context);post(()->{if(!detached)install(a);});});}
    }
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private GradientDrawable round(int color,int corner){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(corner));return d;}
    private ClipDrawable progressBackground(TextView view,int fill,int radius){
        ClipDrawable part=new ClipDrawable(round(fill,radius),Gravity.LEFT,ClipDrawable.HORIZONTAL);
        view.setBackground(new LayerDrawable(new Drawable[]{round(0xfff2eaf9,radius),part}));part.setLevel(0);
        return part;
    }
    private TextView label(String text,float sp,int color,boolean bold){
        TextView t=new TextView(getContext());t.setText(text);t.setTextSize(sp);t.setTextColor(color);t.setTypeface(PetFonts.cute(getContext()),bold?Typeface.BOLD:Typeface.NORMAL);t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    private void addZoom(LinearLayout bar,String text,String description,Runnable click,int width){
        TextView b=label(text,14,INK,true);b.setGravity(Gravity.CENTER);b.setBackground(round(0xfff0e8f9,10));b.setClickable(true);b.setFocusable(true);b.setContentDescription(description);PressFeedback.bind(b,v->click.run());
        LayoutParams p=new LayoutParams(0,dp(32),width/32f);p.leftMargin=dp(2);p.rightMargin=dp(2);bar.addView(b,p);
    }
    private void refreshHud(){
        MapHudState next=stateSource.get();if(next==null||next.equals(state))return;state=next;
        compact.invalidate();expanded.invalidate();
    }
    private void toggleHud(){
        if(expandedOpen){closeHud();return;}
        refreshHud();expandedOpen=true;expanded.animate().cancel();expanded.setVisibility(VISIBLE);expanded.setAlpha(0);expanded.setTranslationY(-dp(6));
        expanded.animate().alpha(1).translationY(0).setDuration(145).start();
    }
    private void closeHud(){
        if(!expandedOpen)return;expandedOpen=false;expanded.animate().cancel();
        expanded.animate().alpha(0).translationY(-dp(6)).setDuration(105).withEndAction(()->{if(!expandedOpen)expanded.setVisibility(GONE);}).start();
    }
    private void install(MapArt a){
        art=a;loaded=true;for(Building b:viewport.buildings){b.setEnabled(!travelling);b.invalidate();}
        settings.setEnabled(true);bag.setEnabled(true);settings.invalidate();bag.invalidate();compact.invalidate();
        viewport.ground.invalidate();viewport.avatar.invalidate();note.setText(TownMapGeometry.label(origin)+" · 拖动 / 双指缩放");
    }
    private void updateNight(){
        float target=TownMapGeometry.nightFraction(System.currentTimeMillis()),old=viewport.night;if(Math.abs(old-target)<.0008f)return;
        if(nightTransition!=null)nightTransition.cancel();nightTransition=ValueAnimator.ofFloat(old,target);nightTransition.setDuration(850);
        nightTransition.addUpdateListener(a->viewport.setNight((float)a.getAnimatedValue()));nightTransition.start();
    }
    private void choose(int id){
        if(detached||!loaded||!isAttachedToWindow())return;
        if(id==TownMapGeometry.INVENTORY||id==TownMapGeometry.SETTINGS){chooseHud(id);return;}
        if(travelling||!TownMapGeometry.known(id))return;closeHud();destination=id;travelling=true;
        note.setText("小龙正在前往"+TownMapGeometry.label(id)+"…");
        Building tapped=viewport.byId.get(id);if(tapped!=null)tapped.pulse();for(Building b:viewport.buildings)b.setEnabled(false);
        TownMapGeometry.Route path=TownMapGeometry.route(origin,id);viewport.avatar.start(path);journeyStarted=SystemClock.uptimeMillis();
        journey=ValueAnimator.ofFloat(0,1);journey.setInterpolator(new LinearInterpolator());journey.setDuration(path.duration()+80);
        journey.addUpdateListener(a->{if(!detached){
            long elapsed=SystemClock.uptimeMillis()-journeyStarted;
            float progress=Math.max(0,Math.min(1,((float)a.getAnimatedValue()*(path.duration()+80)-80)/path.duration()));
            viewport.avatar.step(progress,elapsed);viewport.camera.follow(viewport.avatar.point,.35f);viewport.applyCamera();
        }});
        final int target=id;journey.addListener(new AnimatorListenerAdapter(){
            boolean cancelled;@Override public void onAnimationCancel(Animator a){cancelled=true;}
            @Override public void onAnimationEnd(Animator a){if(cancelled||detached||!travelling||destination!=target)return;viewport.avatar.finish(path.at(1),true);fadeTo(target,40);}
        });journey.start();
    }
    private void chooseHud(int id){
        if(travelling&&destination==id)return;
        if(journey!=null)journey.cancel();viewport.avatar.finish(TownMapGeometry.buildingPoint(origin),false);
        animate().cancel();setAlpha(1);closeHud();travelling=true;destination=id;
        for(Building b:viewport.buildings)b.setEnabled(false);(id==TownMapGeometry.SETTINGS?settings:bag).pulse();
        note.setText(id==TownMapGeometry.SETTINGS?"打开设置…":"打开小龙背包…");fadeTo(id,60);
    }
    private void fadeTo(final int id,long delay){
        animate().cancel();animate().alpha(0).setStartDelay(delay).setDuration(105).withEndAction(()->{
            if(!detached&&travelling&&destination==id&&isAttachedToWindow()){travelling=false;arrive.accept(id);}
        }).start();
    }
    void restoreOrigin(){
        if(detached)return;travelling=false;destination=-1;if(journey!=null)journey.cancel();
        animate().cancel();animate().setStartDelay(0);setAlpha(1);viewport.avatar.finish(TownMapGeometry.buildingPoint(origin),false);
        viewport.camera.focus(TownMapGeometry.buildingPoint(origin));viewport.applyCamera();for(Building b:viewport.buildings)b.setEnabled(loaded);
        settings.setEnabled(loaded);bag.setEnabled(loaded);note.setText("暂时不能出发 · 再试试吧");
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();detached=false;removeCallbacks(hudTick);removeCallbacks(timeTick);post(hudTick);post(timeTick);}
    @Override protected void onDetachedFromWindow(){
        detached=true;travelling=false;removeCallbacks(hudTick);removeCallbacks(timeTick);if(journey!=null)journey.cancel();if(nightTransition!=null)nightTransition.cancel();
        animate().cancel();expanded.animate().cancel();for(Building b:viewport.buildings)b.animate().cancel();settings.animate().cancel();bag.animate().cancel();super.onDetachedFromWindow();
    }

    /** All art and hitboxes are laid out from the same screen-space map box, without nested transforms. */
    private final class MapViewport extends ViewGroup {
        final TownMapGeometry.Camera camera=new TownMapGeometry.Camera();
        final List<Building> buildings=new ArrayList<>();final Map<Integer,Building> byId=new HashMap<>();
        final Ground ground;final Avatar avatar;TownMapGeometry.Box mapBox=new TownMapGeometry.Box(0,0,0,0);
        float night;ColorFilter groundFilter,buildingFilter;
        private float downX,downY,lastX,lastY,pinchDistance,pinchX,pinchY;
        private boolean dragging,pinching;
        private final int slop;
        MapViewport(Context c){
            super(c);setClipChildren(true);setClipToPadding(true);setBackgroundColor(0xffdeedf1);setClipToOutline(false);slop=ViewConfiguration.get(c).getScaledTouchSlop();
            ground=new Ground(c);addView(ground,new ViewGroup.LayoutParams(-1,-1));
            for(TownMapGeometry.Site s:TownMapGeometry.sites()){Building b=new Building(c,s);buildings.add(b);byId.put(s.id,b);addView(b,new ViewGroup.LayoutParams(-2,-2));}
            avatar=new Avatar(c);addView(avatar,new ViewGroup.LayoutParams(-1,-1));setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void setNight(float value){
            night=Math.max(0,Math.min(1,value));if(night<.001f){groundFilter=buildingFilter=null;}
            else{
                groundFilter=new LightingColorFilter(Color.rgb((int)(255-142*night),(int)(255-108*night),(int)(255-47*night)),Color.rgb((int)(7*night),(int)(13*night),(int)(36*night)));
                buildingFilter=new LightingColorFilter(Color.rgb((int)(255-78*night),(int)(255-73*night),(int)(255-27*night)),Color.rgb((int)(8*night),(int)(8*night),(int)(24*night)));
            }
            ground.invalidate();for(Building b:buildings)b.invalidate();
        }
        void zoom(float factor){if(travelling)return;camera.zoomAt(factor,getWidth()/2f,getHeight()/2f);applyCamera();}
        void overview(){if(!travelling){camera.overview();applyCamera();}}
        private void layoutBuilding(Building child){
            TownMapGeometry.Box box=TownMapGeometry.building(mapBox,child.site.id);
            int l=Math.round(box.x),t=Math.round(box.y),r=Math.round(box.right()),b=Math.round(box.bottom());
            int w=Math.max(1,r-l),h=Math.max(1,b-t);
            if(child.getMeasuredWidth()!=w||child.getMeasuredHeight()!=h)child.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
            if(child.getLeft()!=l||child.getTop()!=t||child.getRight()!=l+w||child.getBottom()!=t+h)child.layout(l,t,l+w,t+h);
        }
        void applyCamera(){mapBox=camera.box();for(Building b:buildings)layoutBuilding(b);ground.invalidate();avatar.invalidate();}
        @Override protected void onMeasure(int ws,int hs){
            int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
            camera.resize(w,h,TownMapGeometry.buildingPoint(origin));mapBox=camera.box();
            ground.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
            avatar.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
            for(Building child:buildings){TownMapGeometry.Box box=TownMapGeometry.building(mapBox,child.site.id);child.measure(MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(box.w)),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(box.h)),MeasureSpec.EXACTLY));}
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            int w=r-l,h=b-t;camera.resize(w,h,TownMapGeometry.buildingPoint(origin));ground.layout(0,0,w,h);avatar.layout(0,0,w,h);applyCamera();
        }
        private void resetTouch(MotionEvent e){downX=lastX=e.getX();downY=lastY=e.getY();dragging=pinching=false;pinchDistance=0;}
        private void beginPinch(MotionEvent e){
            if(e.getPointerCount()<2)return;pinchX=(e.getX(0)+e.getX(1))/2;pinchY=(e.getY(0)+e.getY(1))/2;pinchDistance=(float)Math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1));pinching=dragging=true;
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e){
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:resetTouch(e);return false;
                case MotionEvent.ACTION_POINTER_DOWN:if(travelling)return true;beginPinch(e);return true;
                case MotionEvent.ACTION_MOVE:
                    if(travelling)return true;if(e.getPointerCount()>1){if(!pinching)beginPinch(e);return true;}
                    if(dragging)return true;if(camera.canPan()&&Math.hypot(e.getX()-downX,e.getY()-downY)>slop){dragging=true;lastX=downX;lastY=downY;return true;}return false;
                default:return false;
            }
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(travelling)return true;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:resetTouch(e);return true;
                case MotionEvent.ACTION_POINTER_DOWN:beginPinch(e);return true;
                case MotionEvent.ACTION_MOVE:
                    if(e.getPointerCount()>1){
                        if(!pinching){beginPinch(e);return true;}
                        float cx=(e.getX(0)+e.getX(1))/2,cy=(e.getY(0)+e.getY(1))/2,d=(float)Math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1));
                        if(pinchDistance>1){camera.zoomAt(d/pinchDistance,pinchX,pinchY);camera.pan(cx-pinchX,cy-pinchY);applyCamera();}
                        pinchDistance=d;pinchX=cx;pinchY=cy;return true;
                    }
                    if(pinching){pinching=false;lastX=e.getX();lastY=e.getY();return true;}
                    if(dragging||Math.hypot(e.getX()-downX,e.getY()-downY)>slop){dragging=true;camera.pan(e.getX()-lastX,e.getY()-lastY);applyCamera();}
                    lastX=e.getX();lastY=e.getY();return true;
                case MotionEvent.ACTION_POINTER_UP:
                    if(e.getPointerCount()>1){int remaining=e.getActionIndex()==0?1:0;lastX=e.getX(remaining);lastY=e.getY(remaining);pinching=false;pinchDistance=0;}return true;
                case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:dragging=pinching=false;pinchDistance=0;return true;
                default:return true;
            }
        }
        private final class Ground extends View {
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final RectF rect=new RectF();
            Ground(Context c){super(c);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
            @Override protected void onDraw(Canvas c){
                rect.set(mapBox.x,mapBox.y,mapBox.right(),mapBox.bottom());paint.setColor(0xffe6f4e6);paint.setColorFilter(groundFilter);
                Bitmap map=art==null?null:art.image(TownMapGeometry.mapFile());
                if(map!=null)c.drawBitmap(map,null,rect,paint);
                else{c.drawRect(rect,paint);paint.setColorFilter(null);paint.setColor(0xfff0ddb9);paint.setStrokeWidth(Math.max(2,mapBox.w*.012f));paint.setStrokeCap(Paint.Cap.ROUND);TownMapGeometry.Point[] nodes=TownMapGeometry.nodes();for(int[] e:TownMapGeometry.edges()){TownMapGeometry.Point a=nodes[e[0]],b=nodes[e[1]];c.drawLine(mapBox.x+a.x*mapBox.w,mapBox.y+a.y*mapBox.h,mapBox.x+b.x*mapBox.w,mapBox.y+b.y*mapBox.h,paint);}}
                paint.setColorFilter(buildingFilter);
                for(TownMapGeometry.Decoration d:TownMapGeometry.decorations()){
                    Bitmap sprite=art==null?null:art.image(d.file);if(sprite==null)continue;
                    TownMapGeometry.Box box=TownMapGeometry.rectangle(mapBox,d.cx,d.cy,d.w,d.h);rect.set(box.x,box.y,box.right(),box.bottom());c.drawBitmap(sprite,null,rect,paint);
                }
                paint.setColorFilter(null);
                if(night>.04f){paint.setColor(Color.argb((int)(145*night),255,244,204));for(int i=0;i<22;i++){float x=((i*173+91)%1090+28)/1152f,y=((i*47+13)%85+9)/768f;c.drawCircle(mapBox.x+x*mapBox.w,mapBox.y+y*mapBox.h,(i%5==0?.0019f:.0011f)*mapBox.w,paint);}}
            }
        }
        private final class Avatar extends View {
            final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final Rect src=new Rect();final RectF dst=new RectF();
            TownMapGeometry.Point point=TownMapGeometry.buildingPoint(origin);TownMapGeometry.Route route;boolean moving,arrived;long elapsed;
            Avatar(Context c){super(c);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);setClickable(false);setFocusable(false);}
            void start(TownMapGeometry.Route path){route=path;moving=path.length>0;arrived=false;elapsed=0;point=path.at(0);invalidate();}
            void step(float progress,long millis){if(route==null)return;point=route.at(progress);elapsed=millis;invalidate();}
            void finish(TownMapGeometry.Point p,boolean done){point=p;moving=false;arrived=done;invalidate();}
            @Override protected void onDraw(Canvas c){
                float x=mapBox.x+point.x*mapBox.w,y=mapBox.y+point.y*mapBox.h,w=Math.max(dp(22),Math.min(dp(43),mapBox.w*.066f));
                float bob=moving?(float)Math.abs(Math.sin(elapsed/52f))*w*.09f:0;
                brush.setColor(0x58644b69);dst.set(x-w*.34f,y-w*.05f,x+w*.34f,y+w*.045f);c.drawOval(dst,brush);
                int frame=arrived?2:moving?TRAVEL_EXPRESSIONS[(int)((elapsed/118)%TRAVEL_EXPRESSIONS.length)]:0;
                dst.set(x-w/2,y-w-bob,x+w/2,y-bob);drawHead(c,frame,dst,brush,src);
            }
        }
    }
    private class Building extends View {
        final TownMapGeometry.Site site;final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final Rect src=new Rect();final RectF dst=new RectF();
        Building(Context c,TownMapGeometry.Site site){super(c);this.site=site;setContentDescription("前往"+site.label);setClickable(true);setFocusable(true);setEnabled(false);setOnClickListener(v->choose(site.id));}
        void pulse(){pulseView(this);}
        @Override protected void drawableStateChanged(){super.drawableStateChanged();if(!travelling){float scale=isPressed()?.94f:1f;animate().scaleX(scale).scaleY(scale).setDuration(65).start();}}
        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();Bitmap sheet=art==null?null:art.image(site.file.isEmpty()?TownMapGeometry.buildingFile():site.file);
            dst.set(0,0,w,h);brush.setColorFilter(viewport.buildingFilter);brush.setAlpha(255);
            if(sheet!=null&&!site.file.isEmpty())c.drawBitmap(sheet,null,dst,brush);
            else if(sheet!=null&&sheet.getWidth()%TownMapGeometry.atlasCols()==0&&sheet.getHeight()%TownMapGeometry.atlasRows()==0){
                int cols=TownMapGeometry.atlasCols(),sw=sheet.getWidth()/cols,sh=sheet.getHeight()/TownMapGeometry.atlasRows(),x=site.sprite%cols*sw,y=site.sprite/cols*sh;
                src.set(x,y,x+sw,y+sh);c.drawBitmap(sheet,src,dst,brush);
            }else{brush.setColorFilter(null);brush.setColor(0xfffcf8ee);c.drawRoundRect(dst,dp(9),dp(9),brush);brush.setColor(INK);brush.setTextAlign(Paint.Align.CENTER);brush.setTextSize(Math.max(9,Math.min(dp(12),w/(site.label.length()+1f))));c.drawText(site.label,w*.5f,h*.55f,brush);}
            brush.setColorFilter(null);
        }
    }
    private void pulseView(View v){v.animate().cancel();v.setScaleX(1);v.setScaleY(1);v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(75).withEndAction(()->v.animate().scaleX(1).scaleY(1).setDuration(100).start()).start();}
    /** Separate transparent sprite controls, no white card or geographical position. */
    private final class IconButton extends View {
        final int id;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final RectF dst=new RectF();
        IconButton(Context c,int id){super(c);this.id=id;setContentDescription(id==TownMapGeometry.SETTINGS?"打开设置":"打开背包");setClickable(true);setFocusable(true);setEnabled(false);setOnClickListener(v->choose(id));}
        void pulse(){pulseView(this);}
        @Override protected void drawableStateChanged(){super.drawableStateChanged();if(!travelling){float scale=isPressed()?.94f:1f;animate().scaleX(scale).scaleY(scale).setDuration(65).start();}}
        @Override protected void onDraw(Canvas c){
            Bitmap icon=art==null?null:art.image(id==TownMapGeometry.SETTINGS?TownMapGeometry.settingsFile():TownMapGeometry.backpackFile());
            float w=Math.min(getWidth(),getHeight())*.93f;dst.set((getWidth()-w)/2,(getHeight()-w)/2,(getWidth()+w)/2,(getHeight()+w)/2);paint.setAlpha(255);
            if(icon!=null)c.drawBitmap(icon,null,dst,paint);
            else{paint.setColor(0xff916db4);paint.setTextSize(dp(19));paint.setTextAlign(Paint.Align.CENTER);c.drawText(id==TownMapGeometry.SETTINGS?"⚙":"背包",getWidth()/2f,getHeight()*.63f,paint);}
        }
    }
    private final class HeadIcon extends View {
        final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final Rect source=new Rect();final RectF dst=new RectF();
        HeadIcon(Context c){super(c);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){dst.set(0,0,getWidth(),getHeight());drawHead(c,state==null?0:state.expression,dst,brush,source);}
    }
    private void drawHead(Canvas c,int frame,RectF dst,Paint paint,Rect src){
        Bitmap head=art==null?null:art.image(TownMapGeometry.headFile());
        if(head!=null&&head.getWidth()%4==0&&head.getHeight()%2==0){
            int sw=head.getWidth()/4,sh=head.getHeight()/2,x=(frame%4)*sw,y=(frame/4)*sh;
            src.set(x,y,x+sw,y+sh);paint.setColorFilter(null);paint.setAlpha(255);c.drawBitmap(head,src,dst,paint);return;
        }
        Bitmap core=PetView.coreBitmap();if(core!=null){int sw=core.getWidth()/8,sh=core.getHeight()/3;src.set(0,0,sw,(int)(sh*.59f));paint.setColorFilter(null);paint.setAlpha(255);c.drawBitmap(core,src,dst,paint);}
        else{paint.setColor(0xfff1dff9);c.drawOval(dst,paint);}
    }
}
