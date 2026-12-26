package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import java.awt.Cursor;
import java.awt.Dimension;
import java.util.Calendar;
import java.util.Locale;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import javax.swing.Timer;

/** Panoramic storybook village. The measured scene graph is shared with Android;
 * all buildings remain independent pressable cutouts; only active movement redraws at 60Hz. */
final class DesktopTownMap extends View {
    interface Arrival { void arrived(int building); }
    private final Bitmap land,buildings,head,portrait,backpack,settings,tokenRibbon,heartRibbon;
    private final TownAssets assets;
    private final Supplier<MapHudState> hudSource;
    private MapHudState hud;
    private float hudExpand,hudFrom;
    private long hudStartedNanos;
    private static final long HUD_TWEEN_NS=240_000_000L;
    private boolean hudOpen,pressedHud;private int hoverId=-1,oldHover=-1;private boolean hoverHud;private long hoverAt,wobbleAt;
    private long hudPoll;
    private final Timer hudClock;
    private static final String[] ATTR=MapHudState.LABELS;
    static final int[] STAT_FILL={0xffe7b8d7,0xffb8ded1,0xfff0d6ae,0xffd2c5eb,0xffc3d9ef,0xffc4e0d2,0xfff0c9d4,0xffbde4e7};
    private static final int[] HUES={0xffc778a9,0xff74a98d,0xffd6a46e,0xff9581c7,0xff7d9ec7,0xff90b4a0,0xffd39b99,0xff7ab1c0};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Rect source=new Rect();
    private final RectF dest=new RectF();
    private final Typeface font;
    private final int maxHeight;
    private final Arrival arrival;
    private final LongSupplier wallClock;
    private final Timer clock,ambient;
    private final TownMapGeometry.Camera camera=new TownMapGeometry.Camera();
    private int cameraW=-1,cameraH=-1,pressedControl=-1;
    private boolean dragPan;private float downX,downY,lastX,lastY;
    private int location,pressed=-1,target=-1,ambientFrame=0;
    private float avatarX,avatarY;
    private long started,idleSince,lastLightCheck;
    private int travelMs;
    private float night;
    private String localTime;
    private TownMapGeometry.Route track;
    private boolean closed;
    DesktopTownMap(Context c,TownAssets assets,int location,int maxHeight,Typeface font,Arrival arrival){
        this(c,assets,location,maxHeight,font,arrival,System::currentTimeMillis,()->MapHudState.capture(new CareModel(),false,false,false,false));
    }
    DesktopTownMap(Context c,TownAssets assets,int location,int maxHeight,Typeface font,Arrival arrival,LongSupplier wallClock){
        this(c,assets,location,maxHeight,font,arrival,wallClock,()->MapHudState.capture(new CareModel(),false,false,false,false));
    }
    DesktopTownMap(Context c,TownAssets assets,int location,int maxHeight,Typeface font,Arrival arrival,LongSupplier wallClock,Supplier<MapHudState> hudSource){
        super(c);this.assets=assets;this.hudSource=hudSource;this.hud=hudSource.get();this.location=TownMapGeometry.valid(location);this.maxHeight=Math.max(180,maxHeight);this.font=PetFonts.cute(c);this.arrival=arrival;this.wallClock=wallClock;
        land=assets.image(TownMapGeometry.mapFile());buildings=assets.image(TownMapGeometry.buildingFile());backpack=assets.image(TownMapGeometry.backpackFile());settings=assets.image(TownMapGeometry.settingsFile());
        head=assets.image(TownMapGeometry.headFile());portrait=assets.appIcon();tokenRibbon=assets.image("hud_tokens.png");heartRibbon=assets.image("hud_affection.png");
        avatarX=footX(this.location);avatarY=footY(this.location);idleSince=System.nanoTime();
        long initialWall=wallClock.getAsLong();night=TownMapGeometry.nightFraction(initialWall);localTime=timeLabel(initialWall,night);ambientFrame=hud.expression;lastLightCheck=initialWall;
        setContentDescription("小龙地图 · 点击建筑前往");setFocusable(true);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clock=new Timer(16,e->advance());clock.setCoalesce(true);
        addMouseWheelListener(e->{if(closed)return;updateCamera();camera.zoomAt((float)Math.pow(1.15,-e.getPreciseWheelRotation()),e.getX()-4,e.getY()-header()-4);repaint();e.consume();});
        // Entire static scene is not repainted every tick. A low-frequency idle
        // timer repaints only when expression, minute badge, or light has changed.
        ambient=new Timer(150,e->updateAmbient());ambient.setCoalesce(true);
        hudClock=new Timer(16,e->{advanceHud();repaint();if(hudStartedNanos==0 && System.nanoTime()-wobbleAt>420_000_000L&&System.nanoTime()-hoverAt>180_000_000L)((Timer)e.getSource()).stop();});hudClock.setCoalesce(true);
        java.awt.event.MouseAdapter hoverListener=new java.awt.event.MouseAdapter(){
            public void mouseMoved(java.awt.event.MouseEvent e){int next=hitBuilding(e.getX(),e.getY());boolean hh=hudHit(e.getX(),e.getY());if(next!=hoverId||hh!=hoverHud){oldHover=hoverId;hoverId=next;hoverHud=hh;hoverAt=System.nanoTime();hudClock.restart();}}
            public void mouseExited(java.awt.event.MouseEvent e){oldHover=hoverId;hoverId=-1;hoverHud=false;hoverAt=System.nanoTime();hudClock.restart();}
        };addMouseMotionListener(hoverListener);addMouseListener(hoverListener);
    }
    /** Absolute monotonic tween survives Swing coalescing or a slow native paint. */
    private void advanceHud(){
        if(hudStartedNanos==0)return;
        float t=Math.max(0f,Math.min(1f,(System.nanoTime()-hudStartedNanos)/(float)HUD_TWEEN_NS));
        float ease=t*t*(3f-2f*t),goal=hudOpen?1f:0f;
        hudExpand=hudFrom+(goal-hudFrom)*ease;
        if(t>=1f){hudExpand=goal;hudStartedNanos=0;}
    }
    private void toggleHud(){
        advanceHud();hudFrom=hudExpand;hudOpen=!hudOpen;
        hudStartedNanos=System.nanoTime();wobbleAt=hudStartedNanos;hudClock.restart();repaint();
    }
    static float footX(int i){return TownMapGeometry.buildingPoint(i).x;}
    static float footY(int i){return TownMapGeometry.buildingPoint(i).y;}
    static float[][] route(int from,int to){
        TownMapGeometry.Route r=TownMapGeometry.route(from,to);float[][] out=new float[r.points.length][2];
        for(int i=0;i<out.length;i++){out[i][0]=r.points[i].x;out[i][1]=r.points[i].y;}return out;
    }
    private int header(){return 0;}
    private TownMapGeometry.Box viewport(){return new TownMapGeometry.Box(4,header()+4,Math.max(1,getWidth()-8),Math.max(1,getHeight()-header()-8));}
    private void updateCamera(){
        int w=Math.max(1,getWidth()-8),h=Math.max(1,getHeight()-header()-8);
        if(w!=cameraW||h!=cameraH){
            boolean first=cameraW<0;camera.resize(w,h,new TownMapGeometry.Point(avatarX,avatarY));cameraW=w;cameraH=h;
            if(first)camera.overview();
        }
    }
    private TownMapGeometry.Box area(){updateCamera();TownMapGeometry.Box b=camera.box();return new TownMapGeometry.Box(b.x+4,b.y+header()+4,b.w,b.h);}
    float cameraZoom(){updateCamera();return camera.zoom();}
    private TownMapGeometry.Box controlBox(int id){
        TownMapGeometry.Box v=viewport();float size=Math.max(21,Math.min(30,v.h*.075f));
        return new TownMapGeometry.Box(v.x+Math.max(52,Math.min(v.h*.18f,v.w*.18f)*1.35f)+5+id*(size+5),v.bottom()-size-7,size,size);
    }
    float[] controlPoint(int id){TownMapGeometry.Box b=controlBox(id);return new float[]{b.x+b.w*.5f,b.y+b.h*.5f};}
    private int hitControl(float x,float y){for(int i=0;i<3;i++)if(controlBox(i).contains(x,y))return i;return -1;}
    private void control(int id){
        updateCamera();TownMapGeometry.Box v=viewport();
        if(id==2)camera.overview();else camera.zoomAt(id==0?1.25f:.8f,v.w*.5f,v.h*.5f);
        repaint();
    }
    @Override public Dimension measureFor(int w){
        return new Dimension(Math.max(1,w),Math.max(180,Math.min(maxHeight,Math.round((w-8)/TownMapGeometry.ASPECT)+8)));
    }
    @Override public Dimension getPreferredSize(){
        if(isPreferredSizeSet())return super.getPreferredSize();return measureFor(Math.min(700,Math.max(180,(int)(maxHeight*TownMapGeometry.ASPECT))));
    }
    private TownMapGeometry.Box buildingBox(TownMapGeometry.Box a,int id){
        if(id==TownMapGeometry.INVENTORY)return TownMapGeometry.inventoryCorner(viewport());
        if(id==TownMapGeometry.SETTINGS){TownMapGeometry.Box v=viewport();float side=Math.min(v.h*.18f,v.w*.18f);return new TownMapGeometry.Box(v.x+side*.12f,v.bottom()-side*1.14f,side,side);}
        return TownMapGeometry.building(a,id);
    }
    float[] buildingPoint(int i){TownMapGeometry.Box b=buildingBox(area(),i);return new float[]{b.x+b.w*.5f,b.y+b.h*.5f};}
    int currentPlace(){return location;}
    boolean traveling(){return target>=0;}
    float currentNight(){return night;}
    boolean hasSceneArt(){return land!=null&&Math.abs(land.getWidth()/(float)land.getHeight()-TownMapGeometry.ASPECT)<.02f&&buildings!=null&&head!=null&&head.getWidth()%4==0&&head.getHeight()%2==0&&backpack!=null&&settings!=null;}
    int hitBuilding(float px,float py){
        TownMapGeometry.Box a=area(),v=viewport();if(!v.contains(px,py))return -1;
        if(buildingBox(a,TownMapGeometry.INVENTORY).contains(px,py))return TownMapGeometry.INVENTORY;
        if(buildingBox(a,TownMapGeometry.SETTINGS).contains(px,py))return TownMapGeometry.SETTINGS;
        if(hudHit(px,py))return -1;
        if(!a.contains(px,py))return -1;
        int best=-1;float dmin=Float.MAX_VALUE;
        for(TownMapGeometry.Site site:TownMapGeometry.sites()){
            int i=site.id;TownMapGeometry.Box b=TownMapGeometry.building(a,i);
            float cx=b.x+b.w*.5f,cy=b.y+b.h*.5f;
            // Small tolerance covers the accessible name chip and the press scale.
            if(px<b.x-4||px>b.right()+4||py<b.y-4||py>b.bottom()+3)continue;
            float dx=(px-cx)/Math.max(1,b.w),dy=(py-cy)/Math.max(1,b.h);
            float d=dx*dx+dy*dy;if(d<dmin){best=i;dmin=d;}
        }return best;
    }
    @Override public String getToolTipText(java.awt.event.MouseEvent e){int control=hitControl(e.getX(),e.getY());if(control>=0)return new String[]{"放大地图","缩小地图","全图总览"}[control];int id=hitBuilding(e.getX(),e.getY());if(hudHit(e.getX(),e.getY()))return "小龙状态 · 点击展开或收起";return id==TownMapGeometry.SETTINGS?"设置":id==TownMapGeometry.INVENTORY?"背包":id>=0?TownMapGeometry.site(id).label:"小龙地图 · 滚轮缩放，拖拽平移";}
    @Override public boolean onTouchEvent(MotionEvent e){
        if(closed)return true;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            downX=lastX=e.getX();downY=lastY=e.getY();dragPan=false;pressedHud=hudHit(downX,downY);pressedControl=pressedHud?-1:hitControl(downX,downY);
            int hit=hitBuilding(downX,downY);pressed=!pressedHud&&pressedControl<0&&(target<0||hit==TownMapGeometry.INVENTORY||hit==TownMapGeometry.SETTINGS)?hit:-1;repaint();return true;
        }
        if(action==MotionEvent.ACTION_MOVE){
            float x=e.getX(),y=e.getY();
            if(!pressedHud&&target<0&&(dragPan||Math.hypot(x-downX,y-downY)>7)){
                dragPan=true;pressed=pressedControl=-1;updateCamera();camera.pan(x-lastX,y-lastY);repaint();
            }else if(pressed>=0&&pressed!=hitBuilding(x,y)){pressed=-1;repaint();}
            lastX=x;lastY=y;return true;
        }
        if(action==MotionEvent.ACTION_UP){
            int selected=pressed,ctrl=pressedControl;boolean hudPressed=pressedHud;pressedHud=false;pressed=pressedControl=-1;
            if(!dragPan){
                if(hudPressed){if(hudHit(e.getX(),e.getY())&&Math.hypot(e.getX()-downX,e.getY()-downY)<9){toggleHud();}}
                else if(ctrl>=0&&ctrl==hitControl(e.getX(),e.getY()))control(ctrl);
                else if(selected>=0&&selected==hitBuilding(e.getX(),e.getY())){
                    if(selected==TownMapGeometry.INVENTORY||selected==TownMapGeometry.SETTINGS){cancelTravel();arrival.arrived(selected);}
                    else if(target<0)travel(selected);
                }
            }
            dragPan=false;repaint();return true;
        }
        if(action==MotionEvent.ACTION_CANCEL){pressedHud=false;pressed=pressedControl=-1;dragPan=false;repaint();return true;}
        return true;
    }
    private static String timeLabel(long wall,float darkness){
        Calendar cal=Calendar.getInstance();cal.setTimeInMillis(wall);
        String phase=darkness>.85f?"夜晚":darkness>.08f?(cal.get(Calendar.HOUR_OF_DAY)<12?"晨曦":"黄昏"):"白天";
        return String.format(Locale.ROOT,"%s · %02d:%02d",phase,cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE));
    }
    private void updateAmbient(){
        if(closed){ambient.stop();return;}
        long now=wallClock.getAsLong();boolean changed=false;
        if(Math.abs(now-lastLightCheck)>=1000L){
            lastLightCheck=now;float nextNight=TownMapGeometry.nightFraction(now);
            String nextTime=timeLabel(now,nextNight);
            changed=Math.abs(nextNight-night)>.003f||!nextTime.equals(localTime);
            if(changed){night=nextNight;localTime=nextTime;}
        }
        long ms=(System.nanoTime()-idleSince)/1_000_000L;
        if(ms-hudPoll>=500){hudPoll=ms;MapHudState next=hudSource.get();if(next!=null&&!next.equals(hud)){hud=next;changed=true;}}
        int frame=hud.expression;long cycle=ms%6800L;
        if((frame==0||frame==2||frame==6)&&cycle>3250&&cycle<3500)frame=1;
        if(frame!=ambientFrame){ambientFrame=frame;changed=true;}
        if(changed&&target<0)repaint();
    }
    private void travel(int i){
        target=i;track=TownMapGeometry.route(location,i);
        travelMs=(int)track.duration();started=System.nanoTime();clock.start();repaint();
    }
    private void advance(){
        if(closed||target<0){clock.stop();return;}
        long elapsed=(System.nanoTime()-started)/1_000_000L;
        float t=Math.min(1f,elapsed/(float)Math.max(1,travelMs));
        TownMapGeometry.Point at=track.at(t);avatarX=at.x;avatarY=at.y;updateCamera();if(camera.zoom()>1.01f)camera.follow(at);
        if(t>=1){
            avatarX=footX(target);avatarY=footY(target);
            int chosen=target;location=chosen;target=-1;clock.stop();arrival.arrived(chosen);return;
        }
        repaint();
    }
    void cancelTravel(){closed=true;clock.stop();ambient.stop();hudClock.stop();target=pressed=-1;}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();if(!closed&&ambient!=null)ambient.start();}
    @Override protected void onDetachedFromWindow(){cancelTravel();super.onDetachedFromWindow();}
    private void tint(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
    private void bitmap(Canvas c,Bitmap b,int sx,int sy,int sw,int sh,float x,float y,float w,float h){
        if(b==null||sw<=0||sh<=0)return;
        source.set(sx,sy,sx+sw,sy+sh);dest.set(x,y,x+w,y+h);tint(0xffffffff);c.drawBitmap(b,source,dest,p);
    }
    private void fallbackLand(Canvas c,TownMapGeometry.Box a){
        tint(0xffcce8fa);c.drawRoundRect(a.x,a.y,a.right(),a.bottom(),10,10,p);
        tint(0xffeff6dc);c.drawRoundRect(a.x,a.y+a.h*.15f,a.right(),a.bottom(),12,12,p);
        tint(0xfff2dec1);p.setStrokeWidth(Math.max(2,a.w*.015f));p.setStrokeCap(Paint.Cap.ROUND);
        for(TownMapGeometry.Site site:TownMapGeometry.sites()){
            TownMapGeometry.Point[] pts=TownMapGeometry.route(0,site.id).points;
            for(int j=1;j<pts.length;j++)c.drawLine(a.x+pts[j-1].x*a.w,a.y+pts[j-1].y*a.h,a.x+pts[j].x*a.w,a.y+pts[j].y*a.h,p);
        }
    }
    private void drawBuilding(Canvas c,TownMapGeometry.Box a,int i){
        TownMapGeometry.Box b=TownMapGeometry.building(a,i);
        float scale=pressed==i?.89f:target==i?1.035f:1f+.05f*hoverLevel(i);
        float width=b.w*scale,height=b.h*scale,size=Math.min(width,height);
        float left=b.x+(b.w-width)*.5f,top=b.y+(b.h-height)*.5f;
        // A restrained ground-contact shadow reinforces lift without a rectangular card.
        float lift=hoverLevel(i);
        tint(0x23736489);c.drawOval(left+width*.16f,top+height*.83f,left+width*.84f,top+height*.98f+lift*2,p);
        TownMapGeometry.Site site=TownMapGeometry.site(i);Bitmap individual=site.file==null||site.file.isEmpty()?null:assets.image(site.file);
        int cols=TownMapGeometry.atlasCols(),rows=TownMapGeometry.atlasRows();
        if(individual!=null){bitmap(c,individual,0,0,individual.getWidth(),individual.getHeight(),left,top,width,height);}
        else if(buildings!=null&&site.sprite>=0&&site.sprite<cols*rows&&buildings.getWidth()%cols==0&&buildings.getHeight()%rows==0){
            int w=buildings.getWidth()/cols,h=buildings.getHeight()/rows;
            bitmap(c,buildings,(site.sprite%cols)*w,(site.sprite/cols)*h,w,h,left,top,width,height);
        }else{
            int[] hue={0xffc1a4db,0xffa8d4b0,0xfff5baae,0xffb5b2ef,0xfff5c88d,0xffcba7e4,0xffa3c9bb,0xffbed3e3};
            tint(hue[Math.floorMod(i,hue.length)]);c.drawRoundRect(left+size*.12f,top+size*.24f,left+size*.88f,top+size*.91f,9,9,p);
            tint(0xfffdf7e8);c.drawRoundRect(left+size*.38f,top+size*.5f,left+size*.62f,top+size*.91f,5,5,p);
        }
    }
    private void drawDecoration(Canvas c,TownMapGeometry.Box a,TownMapGeometry.Decoration d){
        Bitmap b=assets.image(d.file);if(b==null)return;
        float w=a.w*d.w,h=a.h*d.h;
        bitmap(c,b,0,0,b.getWidth(),b.getHeight(),a.x+a.w*d.cx-w/2,a.y+a.h*d.cy-h/2,w,h);
    }
    /** Standalone transparent corner sprites, not cards. */
    private void drawCorner(Canvas c,int id,Bitmap image){
        TownMapGeometry.Box b=buildingBox(area(),id);
        float x=b.x+b.w*.5f,y=b.y+b.h*.5f,s=Math.min(b.w,b.h)*.80f*(pressed==id?.89f:1f+.10f*hoverLevel(id));
        if(image!=null)bitmap(c,image,0,0,image.getWidth(),image.getHeight(),x-s*.5f,y-s*.5f,s,s);
        else{tint(0xffa78bc4);c.drawCircle(x,y,s*.36f,p);tint(0xfffff9ed);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(font);p.setTextSize(s*.48f);c.drawText(id==TownMapGeometry.SETTINGS?"⚙":"袋",x,y+s*.17f,p);}
    }
    private float hoverLevel(int id){
        float t=Math.min(1,Math.max(0,(System.nanoTime()-hoverAt)/145000000f));float k=1-(1-t)*(1-t)*(1-t);
        return id==hoverId?k:id==oldHover?1-k:0;
    }
    private TownMapGeometry.Box hudBox(){
        float h=Math.max(47,Math.min(78,getWidth()*.091f)),w=Math.min(getWidth()-22,Math.max(170,Math.min(292,getWidth()*.37f)));
        return new TownMapGeometry.Box(getWidth()-w-12,12,w,h);
    }
    private TownMapGeometry.Box detailBox(){
        TownMapGeometry.Box b=hudBox();float w=Math.min(getWidth()-24,Math.max(b.w,Math.min(320,b.w+28))),h=Math.max(0,Math.min(208,getHeight()-b.bottom()-8));
        return new TownMapGeometry.Box(b.right()-w,b.bottom()+4,w,h*hudExpand);
    }
    boolean hudHit(float x,float y){return hudBox().contains(x,y)||hudExpand>.03f&&detailBox().contains(x,y);}
    float[] hudPoint(){TownMapGeometry.Box b=hudBox();return new float[]{b.x+b.w*.5f,b.y+b.h*.5f};}
    float hudProgress(){advanceHud();return hudExpand;}
    MapHudState hudSnapshot(){return hud;}
    private void drawHead(Canvas c,int frame,float x,float y,float size){
        if(head!=null){int cw=head.getWidth()/4,ch=head.getHeight()/2;frame=Math.max(0,Math.min(7,frame));bitmap(c,head,(frame%4)*cw,(frame/4)*ch,cw,ch,x,y,size,size);}
        else if(portrait!=null)bitmap(c,portrait,0,0,portrait.getWidth(),portrait.getHeight(),x,y,size,size);
    }
    private void fitText(Canvas c,String t,float x,float baseline,float width,float fs,int color,Paint.Align align){
        p.setTypeface(font);p.setTextAlign(align);p.setTextSize(fs);
        float measured=p.measureText(t);if(measured>width)p.setTextSize(Math.max(8,fs*width/measured));
        tint(color);c.drawText(t,x,baseline,p);
    }
    private void softShadow(Canvas c,float x,float y,float w,float h,float r,float gain){
        for(int i=5;i>=1;i--){float d=i*.75f;tint((Math.round((9-i)*gain)<<24)|0x66537e);c.drawRoundRect(x-d,y+2-d,x+w+d,y+h+2+d,r+d,r+d,p);}
    }
    private void ribbon(Canvas c,Bitmap b,float x,float y,float w,float h,int fallback){
        if(b!=null)bitmap(c,b,0,0,b.getWidth(),b.getHeight(),x,y,w,h);
        else{softShadow(c,x+4,y+2,w-8,h-4,12,1);tint(fallback);c.drawRoundRect(x,y,x+w,y+h,12,12,p);}
    }
    private void drawHud(Canvas c){
        advanceHud();TownMapGeometry.Box b=hudBox();
        float hs=b.h*1.10f,tx=b.x+hs*.66f,tw=b.right()-tx,top=b.y+b.h*.12f,th=b.h*.43f,by=top+th-b.h*.06f,bh=b.h*.35f;
        float shakeT=Math.max(0,Math.min(1,(System.nanoTime()-wobbleAt)/420000000f));
        float shake=(float)(Math.sin(shakeT*Math.PI*7)*(1-shakeT)*8);
        // The expanded panel is behind the independent floating ribbons and cutout.
        if(hudExpand>.001f){
            TownMapGeometry.Box d=detailBox();float full=Math.max(1,Math.min(208,getHeight()-b.bottom()-8));
            c.save();c.clipRect(d.x-6,d.y-3,d.right()+6,d.bottom()+6);
            softShadow(c,d.x,d.y,d.w,full,14,1.4f);tint(0xfafff9ff);c.drawRoundRect(d.x,d.y,d.right(),d.y+full,14,14,p);
            float column=(d.w-24)/2,row=(full-30)/4;
            fitText(c,"小龙状态  ·  "+hud.tier,d.x+12,d.y+18,d.w-24,13,0xff725f94,Paint.Align.LEFT);
            for(int i=0;i<ATTR.length;i++){
                float x=d.x+9+(i%2)*(column+6),y=d.y+25+(i/2)*row;
                float fs=Math.min(14,Math.max(9,row*.32f)),h=Math.max(1,row-6);
                statBackground(c,x,y,column,h,hud.values[i],i);
                fitText(c,ATTR[i],x+6,y+h*.60f+fs*.15f,column*.55f,fs,0xff503d67,Paint.Align.LEFT);
                fitText(c,hud.values[i]+"/100",x+column-6,y+h*.60f+fs*.15f,column*.38f,fs,0xff503d67,Paint.Align.RIGHT);
            }c.restore();
        }
        c.save();float smooth=Math.min(1,(System.nanoTime()-hoverAt)/145000000f);float scale=pressedHud?.94f:hoverHud?1f+.025f*smooth:1f;c.scale(scale,scale,b.x+b.w*.5f,b.y+b.h*.5f);
        ribbon(c,tokenRibbon,tx,top,tw,th,0xfffff3d8);
        fitText(c,hud.tokenText(),tx+tw*.55f,top+th*.70f,tw*.73f,Math.min(18,th*.58f),0xff604675,Paint.Align.CENTER);
        ribbon(c,heartRibbon,tx,by,tw,bh,0xfffae1ec);
        float barX=tx+tw*.22f,barW=tw*.65f,barH=Math.max(3,bh*.19f),barY=by+bh*.72f;
        statBackground(c,barX,barY,barW,barH,hud.values[0],0);
        fitText(c,"好感 "+hud.values[0]+"/100",tx+tw*.52f,by+bh*.60f,tw*.57f,Math.min(15,bh*.53f),0xff91406e,Paint.Align.CENTER);
        fitText(c,hudOpen?"⌃":"⌄",tx+tw*.87f,by+bh*.64f,tw*.10f,Math.min(16,bh*.64f),0xff975582,Paint.Align.CENTER);
        float ty=by+bh+Math.max(10,b.h*.17f),fs=Math.min(15,b.h*.22f),cx=tx+tw*.56f;
        for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)fitText(c,hud.status,cx+dx,ty+dy,tw*.88f,fs,0xfffdf6ff,Paint.Align.CENTER);
        fitText(c,hud.status,cx,ty,tw*.88f,fs,0xff68457e,Paint.Align.CENTER);
        // Face sits above both banners, no card or circular enclosure. Expression blinks independently.
        float hx=b.x+1+shake,hy=b.y-2+(float)Math.abs(shake)*.13f;
        tint(0x3677648d);c.drawOval(hx+hs*.16f,hy+hs*.81f,hx+hs*.84f,hy+hs*.98f,p);
        drawHead(c,ambientFrame,hx,hy,hs);
        c.restore();
    }
    private void statBackground(Canvas c,float x,float y,float w,float h,int value,int i){
        if(w<=0||h<=0)return;float rad=Math.min(8,h/2);
        tint(0xfff2eaf9);c.drawRoundRect(x,y,x+w,y+h,rad,rad,p);
        if(value>0){c.save();c.clipRect(x,y,x+w*Math.min(100,value)/100f,y+h);
            tint(STAT_FILL[i]);c.drawRoundRect(x,y,x+w,y+h,rad,rad,p);c.restore();}
    }
    private void drawAvatar(Canvas c,TownMapGeometry.Box a){
        float x=a.x+a.w*avatarX,y=a.y+a.h*avatarY;
        float size=Math.max(24,Math.min(Math.min(a.w*.076f,a.h*.15f),viewport().h*.16f));
        long elapsed=target<0?0:(System.nanoTime()-started)/1_000_000L;
        boolean moving=target>=0&&elapsed<travelMs;
        float bob=moving?(float)Math.abs(Math.sin(elapsed*.028))*size*.085f:0;
        tint(0x65746b84);c.drawOval(x-size*.21f,y-size*.065f,x+size*.21f,y+size*.07f,p);
        int frame=target<0?ambientFrame:moving?(elapsed%320<230?3:2):6;
        if(head!=null){int cw=head.getWidth()/4,ch=head.getHeight()/2;bitmap(c,head,(frame%4)*cw,(frame/4)*ch,cw,ch,x-size*.5f,y-size-bob,size,size);}
        else if(portrait!=null)bitmap(c,portrait,0,0,portrait.getWidth(),portrait.getHeight(),x-size*.5f,y-size-bob,size,size);
        else{tint(0xfffcf8ff);c.drawOval(x-size*.35f,y-size,x+size*.35f,y,p);}
    }
    /** Night palette subtly deepens, preserving the independent building art and routes. */
    private void drawNight(Canvas c,TownMapGeometry.Box a){
        if(night<=.005f)return;
        tint(((int)(night*142)<<24)|0x152452);c.drawRect(a.x,a.y,a.right(),a.bottom(),p);
        // Richer night sky, with a continuous warm dawn/dusk band fading toward the landscape.
        tint(0xffffffff);
        p.setShader(new LinearGradient(a.x,a.y,a.x,a.y+a.h*.27f,((int)(night*105)<<24)|0x101b44,0x00101b44,Shader.TileMode.CLAMP));
        c.drawRect(a.x,a.y,a.right(),a.y+a.h*.27f,p);p.setShader(null);
        float twilight=4*night*(1-night);
        if(twilight>.025f){
            p.setShader(new LinearGradient(a.x,a.y,a.x,a.y+a.h*.29f,new int[]{0x00ffb175,((int)(twilight*85)<<24)|0xffb175,0x00ffb175},new float[]{0,.46f,1},Shader.TileMode.CLAMP));
            c.drawRect(a.x,a.y,a.right(),a.y+a.h*.29f,p);p.setShader(null);
        }
        // Sparse celestial accents only above the open sky; lamps fade softly into the door art.
        if(night>.4f){
            int alpha=(int)(Math.min(1f,(night-.4f)/.6f)*190);
            float[][] stars={{.28f,.018f},{.36f,.027f},{.47f,.016f},{.60f,.028f},{.68f,.016f},{.78f,.030f},{.93f,.024f}};
            for(int i=0;i<stars.length;i++){float x=a.x+a.w*stars[i][0],y=a.y+a.h*stars[i][1],r=Math.max(.7f,a.w*(i%3==0?.0023f:.0014f));tint((alpha<<24)|0xfff5de);c.drawCircle(x,y,r,p);}
        }
        for(TownMapGeometry.Site site:TownMapGeometry.sites()){
            TownMapGeometry.Box b=TownMapGeometry.building(a,site.id);float x=b.x+b.w*.5f,y=b.y+b.h*.73f,r=Math.max(1,Math.min(b.w,b.h)*.23f);
            tint(0xffffffff);p.setShader(new RadialGradient(x,y,r,((int)(night*100)<<24)|0xffdc9b,0x00ffcb7f,Shader.TileMode.CLAMP));
            c.drawCircle(x,y,r,p);p.setShader(null);
        }
    }
    private void drawTime(Canvas c,TownMapGeometry.Box a){
        float fs=Math.max(11,Math.min(18,a.w*.027f));p.setTypeface(font);p.setTextSize(fs);p.setTextAlign(Paint.Align.CENTER);
        float w=p.measureText(localTime),y=Math.max(32,Math.min(46,getWidth()*.052f)),x=Math.max(74,Math.min(99,getWidth()*.102f))+w/2;
        if(x+w/2>hudBox().x-4)return;
        // Floating manga lettering: clean white rim and a plum soft drop shadow, no backing card.
        tint(0x70554677);for(int i=-2;i<=2;i++)c.drawText(localTime,x+i*.55f,y+2.1f,p);
        tint(0xfffefaff);for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)c.drawText(localTime,x+dx*1.25f,y+dy*1.25f,p);
        tint(night>.5f?0xff7d61a0:0xff674d86);c.drawText(localTime,x,y,p);
    }
    private void drawControls(Canvas c){
        String[] text={"+","−","⌂"};
        for(int i=0;i<3;i++){
            TownMapGeometry.Box b=controlBox(i);float r=b.w*.26f;
            c.save();if(pressedControl==i)c.scale(.92f,.92f,b.x+b.w*.5f,b.y+b.h*.5f);
            tint(pressedControl==i?0xffe0d0fa:0xecfffaf4);
            c.drawRoundRect(b.x,b.y,b.right(),b.bottom(),r,r,p);
            tint(0xff6f5d8b);p.setTypeface(Typeface.DEFAULT);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(Math.max(12,b.h*.64f));
            c.drawText(text[i],b.x+b.w*.5f,b.y+b.h*.71f,p);c.restore();
        }
    }
    @Override protected void onDraw(Canvas c){
        TownMapGeometry.Box a=area(),v=viewport();c.save();c.clipRect(v.x,v.y,v.right(),v.bottom());
        if(land!=null)bitmap(c,land,0,0,land.getWidth(),land.getHeight(),a.x,a.y,a.w,a.h);else fallbackLand(c,a);
        for(TownMapGeometry.Decoration decoration:TownMapGeometry.decorations())drawDecoration(c,a,decoration);
        for(TownMapGeometry.Site site:TownMapGeometry.sites())drawBuilding(c,a,site.id);
        drawNight(c,a);
        drawAvatar(c,a);drawCorner(c,TownMapGeometry.INVENTORY,backpack);drawCorner(c,TownMapGeometry.SETTINGS,settings);drawControls(c);
        c.restore();
        drawTime(c,v);drawHud(c);
    }
}
