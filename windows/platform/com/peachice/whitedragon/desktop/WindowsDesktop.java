package com.peachice.whitedragon.desktop;

import org.json.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.time.*;

/**
 * Optional native Windows desktop bridge. Its window/icon information stays local:
 * only foregroundProcess is intended for an opt-in model-context setting.
 * UI code must not call remote/privileged methods on the EDT.
 */
public final class WindowsDesktop implements AutoCloseable {
    public record Rect(int x,int y,int width,int height) {
        public int right(){return x+width;}
        public int bottom(){return y+height;}
        public boolean has(int px,int py){return px>=x&&px<right()&&py>=y&&py<bottom();}
        public boolean horizontalOverlap(double center,double halfWidth){return center+halfWidth>x&&center-halfWidth<right();}
        public Rectangle awt(){return new Rectangle(x,y,width,height);}
        private static Rect from(Rectangle r){return new Rect(r.x,r.y,r.width,r.height);}
    }
    public record Window(long id,String title,String process,Rect bounds,long pid){public Window(long id,String title,String process,Rect bounds){this(id,title,process,bounds,0);}}
    public record DesktopIcon(String name,Rect bounds){}
    public record Monitor(String device,Rect bounds,Rect workArea,boolean primary){}
    public record Snapshot(Rect workArea,List<Monitor> monitors,List<Window> windows,List<DesktopIcon> icons,
                           String foregroundProcess,long foregroundId,int battery,boolean charging,long sampledAt,boolean available){
        public Snapshot{monitors=List.copyOf(monitors);windows=List.copyOf(windows);icons=List.copyOf(icons);}
        public Optional<Window> windowById(long id){return windows.stream().filter(w->w.id==id).findFirst();}
        /** Visible continuous segment of a ledge inside the character's foot area,
         * subtracting the Z-ordered windows that actually cover the edge. */
        private double exposedSpan(Rect ledge,double x,double radius,int frontCount){
            double left=Math.max(ledge.x(),x-Math.max(.75,radius));
            double right=Math.min(ledge.right(),x+Math.max(.75,radius));
            if(right<=left)return 0;
            ArrayList<Rect> blockers=new ArrayList<>();
            for(int i=0;i<frontCount;i++){
                Rect b=windows.get(i).bounds;
                if(b.y()<=ledge.y()&&b.bottom()>ledge.y()&&b.x()<right&&b.right()>left)blockers.add(b);
            }
            blockers.sort((a,b)->Integer.compare(a.x(),b.x()));
            double cursor=left,best=0;
            for(Rect b:blockers){
                if(b.right()<=cursor)continue;
                if(b.x()>cursor)best=Math.max(best,Math.min(right,b.x())-cursor);
                cursor=Math.max(cursor,b.right());
                if(cursor>=right)return best;
            }
            return Math.max(best,right-cursor);
        }
        private boolean exposed(Rect ledge,double x,double radius,int frontCount,boolean retain){
            // Entry requires a real foothold, while retention allows a tiny overhang.
            double pad=retain?2.5:0;
            double need=Math.min(Math.max(.55,radius*.34),retain?2.0:7.0);
            return exposedSpan(ledge,x,radius+pad,frontCount)+1e-6>=need;
        }
        public boolean windowLedgeExposed(long id,double x,double radius,boolean retain){
            if(!available)return false;
            for(int i=0;i<windows.size();i++){Window w=windows.get(i);if(w.id==id)return exposed(w.bounds,x,radius,i,retain);}
            return false;
        }
        public boolean iconLedgeExposed(DesktopIcon icon,double x,double radius,boolean retain){
            return available&&icon!=null&&exposed(icon.bounds,x,radius,windows.size(),retain);
        }
        /** Continuous downward sweep. Evaluate horizontal overlap precisely at impact,
         * not at the beginning/end of a frame; icons and windows compete by earliest
         * time of impact. minTop/maxTop constrain a sprite to the active work area. */
        public Optional<SurfaceHit> sweptLedge(double x0,double x1,double radius,double iconRadius,
                double bottom0,double bottom1,double minTop,double maxTop,boolean useWindows,boolean useIcons){
            if(!available||bottom1<=bottom0+1e-6)return Optional.empty();
            SurfaceHit best=null;
            double travel=bottom1-bottom0;
            if(useWindows)for(int i=0;i<windows.size();i++){
                Window w=windows.get(i);Rect b=w.bounds;
                if(b.y()<minTop||b.y()>maxTop||b.y()<bottom0-.35||b.y()>bottom1+.001)continue;
                double t=Math.max(0,Math.min(1,(b.y()-bottom0)/travel));
                double x=x0+(x1-x0)*t;
                if((best==null||t<best.time()-1e-7)&&exposed(b,x,radius,i,false))best=new SurfaceHit(w,null,t,x);
            }
            if(useIcons)for(DesktopIcon icon:icons){
                Rect b=icon.bounds;
                if(b.y()<minTop||b.y()>maxTop||b.y()<bottom0-.35||b.y()>bottom1+.001)continue;
                double t=Math.max(0,Math.min(1,(b.y()-bottom0)/travel));
                double x=x0+(x1-x0)*t;
                if((best==null||t<best.time()-1e-7)&&exposed(b,x,iconRadius,windows.size(),false))best=new SurfaceHit(null,icon,t,x);
            }
            return Optional.ofNullable(best);
        }
        public Optional<Window> surfaceAt(double x,double previousBottom,double proposedBottom){
            return surfaceAt(x,0,previousBottom,proposedBottom);
        }
        public Optional<Window> surfaceAt(double x,double halfWidth,double previousBottom,double proposedBottom){
            return sweptLedge(x,x,halfWidth,0,previousBottom,proposedBottom,workArea.y(),workArea.bottom(),true,false).map(SurfaceHit::window);
        }
        public Optional<DesktopIcon> iconNear(double x,double y,double distance){
            DesktopIcon best=null;double bd=distance*distance;
            for(DesktopIcon icon:icons){
                Rect r=icon.bounds;double dx=Math.max(0,Math.max(r.x()-x,x-r.right())),dy=Math.max(0,Math.max(r.y()-y,y-r.bottom()));
                double dd=dx*dx+dy*dy;
                if(dd<=bd){
                    int px=(int)Math.max(r.x(),Math.min(r.right()-1,x)),py=(int)Math.max(r.y(),Math.min(r.bottom()-1,y));
                    boolean covered=windows.stream().anyMatch(w->w.bounds.has(px,py));
                    if(!covered){bd=dd;best=icon;}
                }
            }
            return Optional.ofNullable(best);
        }
    }
    /** Exactly one of window/icon is set; coordinates are logical screen units. */
    public record SurfaceHit(Window window,DesktopIcon icon,double time,double center){
        public Rect bounds(){return window!=null?window.bounds():icon.bounds();}
    }
    public record Result(boolean ok,String message) {}
    /** Local approval UI only; token cannot come from model JSON. */
    public record ButtonProposal(long foregroundId,String target,String runtimeId,Rect bounds,long expiresAt){}
    public record ScreenText(String process,List<String> lines){public ScreenText{lines=List.copyOf(lines);}}
    public record AppStatus(String time,String foregroundProcess,int battery,boolean charging){}
    private final Path helper;
    private final boolean windows=System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("windows");
    private final ExecutorService bridge=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"dragon-native-bridge");t.setDaemon(true);return t;});
    private final ScheduledExecutorService alarms=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"dragon-local-alarms");t.setDaemon(true);return t;});
    private final AtomicBoolean refreshing=new AtomicBoolean();
    private volatile Snapshot cache=fallback();
    private volatile long lastAttempt, nextStart;
    private volatile boolean closed=false, iconsEnabled=true;
    private Process process;
    private BufferedWriter input;
    private BlockingQueue<String> replies;
    public WindowsDesktop(Path helperFile){helper=helperFile.toAbsolutePath().normalize();}
    public boolean supported(){return windows&&Files.isRegularFile(helper);}
    public void setIconsEnabled(boolean value){iconsEnabled=value;}
    public Snapshot snapshot(){
        Snapshot c=cache;
        if(c.available&&System.currentTimeMillis()-c.sampledAt>4000)
            return new Snapshot(c.workArea,c.monitors,List.of(),List.of(),"",0,c.battery,c.charging,c.sampledAt,false);
        return c;
    }
    public Optional<Window> surfaceAt(double x,double previousBottom,double proposedBottom){return snapshot().surfaceAt(x,previousBottom,proposedBottom);}
    public Optional<Window> windowById(long id){return snapshot().windowById(id);}
    /** Safe from the EDT or physics tick; native polling happens in a separate daemon thread. */
    public void refresh(){refresh(false);}
    public void refresh(boolean responsive){
        long now=System.currentTimeMillis();
        if(closed||!supported()||now-lastAttempt<(responsive?155:320)||!refreshing.compareAndSet(false,true))return;
        lastAttempt=now;
        try {bridge.execute(()->{
            try {
                JSONObject r=request(new JSONObject().put("op","snapshot").put("icons",iconsEnabled));
                if(r.optBoolean("ok")){cache=parseSnapshot(r,System.currentTimeMillis());}
            } catch(Exception ignored) {} finally{refreshing.set(false);}
        });}catch(RejectedExecutionException ex){refreshing.set(false);}
    }
    public AppStatus status(){
        Snapshot s=snapshot();
        return new AppStatus(ZonedDateTime.now().toString(),s.foregroundProcess(),s.battery(),s.charging());
    }
    private static Rect workAreaFallback(){
        if(GraphicsEnvironment.isHeadless())return new Rect(0,0,1280,720);
        try {
            GraphicsConfiguration config=GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
            Rectangle b=config.getBounds();Insets in=Toolkit.getDefaultToolkit().getScreenInsets(config);
            return new Rect(b.x+in.left,b.y+in.top,b.width-in.left-in.right,b.height-in.top-in.bottom);
        }catch(Exception e){return new Rect(0,0,1280,720);}
    }
    private static Snapshot fallback(){
        Rect r=workAreaFallback();
        return new Snapshot(r,List.of(new Monitor("",r,r,true)),List.of(),List.of(),"",0,-1,false,System.currentTimeMillis(),false);
    }
    private record Mapping(Rect nativeBounds,Rect logicalBounds) {
        double sx(){return logicalBounds.width/(double)Math.max(1,nativeBounds.width);}
        double sy(){return logicalBounds.height/(double)Math.max(1,nativeBounds.height);}
        Rect map(Rect r){
            int a=logicalBounds.x+(int)Math.round((r.x-nativeBounds.x)*sx());
            int b=logicalBounds.y+(int)Math.round((r.y-nativeBounds.y)*sy());
            int c=logicalBounds.x+(int)Math.round((r.right()-nativeBounds.x)*sx());
            int d=logicalBounds.y+(int)Math.round((r.bottom()-nativeBounds.y)*sy());
            return new Rect(a,b,Math.max(1,c-a),Math.max(1,d-b));
        }
    }
    private static Rect parseRect(JSONObject o,String p){
        return new Rect(o.optInt(p+"x"),o.optInt(p+"y"),o.optInt(p+"w"),o.optInt(p+"h"));
    }
    private static List<Mapping> mappings(JSONArray mons){
        ArrayList<Mapping> result=new ArrayList<>();
        GraphicsDevice[] devices=GraphicsEnvironment.isHeadless()?new GraphicsDevice[0]:GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices();
        boolean[] used=new boolean[devices.length];
        for(int i=0;i<mons.length();i++){
            JSONObject mon=mons.optJSONObject(i);if(mon==null)continue;
            Rect nativeR=parseRect(mon,"");if(nativeR.width<=0||nativeR.height<=0)continue;
            Rect logical=nativeR;
            int best=-1; double score=Double.MAX_VALUE;
            for(int j=0;j<devices.length;j++){
                if(used[j])continue;
                GraphicsDevice d=devices[j];Rectangle awt=d.getDefaultConfiguration().getBounds();
                DisplayMode mode=d.getDisplayMode();
                boolean primary=d==GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
                double s=Math.abs(mode.getWidth()-nativeR.width)+Math.abs(mode.getHeight()-nativeR.height)
                    +.01*(Math.abs(awt.x-nativeR.x)+Math.abs(awt.y-nativeR.y));
                if(primary!=mon.optBoolean("primary"))s+=100000;
                if(d.getIDstring().equalsIgnoreCase(mon.optString("device")))s-=1000000;
                if(s<score){score=s;best=j;}
            }
            if(best>=0){used[best]=true;logical=Rect.from(devices[best].getDefaultConfiguration().getBounds());}
            result.add(new Mapping(nativeR,logical));
        }
        return result;
    }
    private static long area(Rect a,Rect b){
        return (long)Math.max(0,Math.min(a.right(),b.right())-Math.max(a.x,b.x))*Math.max(0,Math.min(a.bottom(),b.bottom())-Math.max(a.y,b.y));
    }
    private static Rect mapRect(Rect r,List<Mapping> maps){
        Mapping best=null;long overlap=-1;
        for(Mapping m:maps){long v=area(r,m.nativeBounds);if(v>overlap){overlap=v;best=m;}}
        return best==null?r:best.map(r);
    }
    private static JSONArray array(JSONObject r,String k){JSONArray a=r.optJSONArray(k);return a==null?new JSONArray():a;}
    static Snapshot parseSnapshot(JSONObject r,long sampledAt){
        JSONArray mons=array(r,"monitors");List<Mapping> maps=mappings(mons);
        List<Monitor> monitors=new ArrayList<>();Rect work=workAreaFallback();
        for(int i=0;i<mons.length();i++){
            JSONObject m=mons.optJSONObject(i);if(m==null)continue;
            Rect b=parseRect(m,""),w=parseRect(m,"w");if(b.width<=0||b.height<=0||w.width<=0||w.height<=0)continue;
            Rect bb=mapRect(b,maps),ww=mapRect(w,maps);
            Monitor mo=new Monitor(m.optString("device"),bb,ww,m.optBoolean("primary"));
            monitors.add(mo);if(mo.primary())work=ww;
        }
        List<Window> wins=new ArrayList<>();JSONArray arr=array(r,"windows");
        for(int i=0;i<Math.min(200,arr.length());i++){
            JSONObject w=arr.optJSONObject(i);if(w==null)continue;Rect b=mapRect(parseRect(w,""),maps);
            if(w.optLong("id")==0||b.width<1||b.height<1)continue;
            wins.add(new Window(w.optLong("id"),w.optString("title"),w.optString("process"),b,w.optLong("pid",0)));
        }
        List<DesktopIcon> icons=new ArrayList<>();arr=array(r,"icons");
        for(int i=0;i<Math.min(512,arr.length());i++){
            JSONObject ic=arr.optJSONObject(i);if(ic==null)continue;Rect b=mapRect(parseRect(ic,""),maps);
            if(b.width>0&&b.height>0)icons.add(new DesktopIcon(ic.optString("name"),b));
        }
        return new Snapshot(work,monitors,wins,icons,r.optString("foreground"),r.optLong("foregroundId"),r.optInt("battery",-1),r.optBoolean("charging"),sampledAt,r.optBoolean("ok"));
    }
    private JSONObject request(JSONObject r)throws Exception{
        if(closed||!supported())return new JSONObject().put("ok",false).put("error","not_supported");
        try{
            ensureStarted();
            if(process==null)return new JSONObject().put("ok",false).put("error","bridge_unavailable");
            input.write(r.toString());input.newLine();input.flush();
            String line=replies.poll(4500,TimeUnit.MILLISECONDS);
            if(line==null||line.length()>512000)throw new IOException("Desktop helper timeout");
            return new JSONObject(line);
        }catch(Exception e){stopHelper();nextStart=System.currentTimeMillis()+2500;throw e;}
    }
    private void ensureStarted()throws Exception{
        if(process!=null&&process.isAlive())return;
        if(System.currentTimeMillis()<nextStart)return;
        stopHelper();
        String root=System.getenv("SystemRoot");
        if(root==null||root.isBlank())return;
        Path exe=Path.of(root,"System32","WindowsPowerShell","v1.0","powershell.exe");
        if(!Files.isRegularFile(exe))return;
        Process started=new ProcessBuilder(exe.toString(),"-NoLogo","-NoProfile","-NonInteractive","-ExecutionPolicy","Bypass","-File",helper.toString(),"-OwnerPid",Long.toString(ProcessHandle.current().pid())).start();
        process=started;input=new BufferedWriter(new OutputStreamWriter(started.getOutputStream(),StandardCharsets.UTF_8));
        BlockingQueue<String> q=new LinkedBlockingQueue<>(6);replies=q;
        Thread reader=new Thread(()->{
            try(BufferedReader in=new BufferedReader(new InputStreamReader(started.getInputStream(),StandardCharsets.UTF_8))){
                String l;
                while((l=in.readLine())!=null){if(!q.offer(l)){started.destroyForcibly();break;}}
            }catch(IOException ignored){}
        },"dragon-bridge-output");reader.setDaemon(true);reader.start();
        Thread err=new Thread(()->{try(InputStream e=started.getErrorStream()){e.transferTo(OutputStream.nullOutputStream());}catch(IOException ignored){}},"dragon-bridge-errors");
        err.setDaemon(true);err.start();
        String ready=q.poll(12,TimeUnit.SECONDS);
        if(ready==null||!new JSONObject(ready).optBoolean("ready"))throw new IOException("Desktop helper startup failed");
    }
    private void stopHelper(){
        Process p=process;process=null;input=null;replies=null;
        if(p!=null){p.destroyForcibly();}
    }
    private <T> CompletableFuture<T> async(Callable<T> op,T failValue){
        CompletableFuture<T> f=new CompletableFuture<>();
        if(closed){f.complete(failValue);return f;}
        try{bridge.execute(()->{try{f.complete(op.call());}catch(Exception e){f.complete(failValue);}});}
        catch(RejectedExecutionException ex){f.complete(failValue);}
        return f;
    }
    private static Result result(JSONObject r,String success){return r.optBoolean("ok")?new Result(true,success):new Result(false,r.optString("error","操作没有完成"));}
    /** Caller MUST get explicit current user confirmation, not merely rely on a model suggestion. */
    public CompletableFuture<Result> openApp(String exactStartMenuLabel,boolean userConfirmed){
        if(!userConfirmed||exactStartMenuLabel==null||exactStartMenuLabel.isBlank()||exactStartMenuLabel.length()>100||
            exactStartMenuLabel.matches(".*[\\\\/:;|&<>\\x00-\\x1f].*"))return CompletableFuture.completedFuture(new Result(false,"需要确认或应用名无效"));
        return async(()->{
            JSONObject r=request(new JSONObject().put("op","openApp").put("target",exactStartMenuLabel));
            return result(r,"已打开 "+r.optString("app",exactStartMenuLabel));
        },new Result(false,"无法打开应用"));
    }
    /** Pet-running, local reminders; unlike Android system alarms, these stop on application exit. */
    public Result timer(int seconds,String label,boolean userConfirmed,Runnable onDue){
        if(!userConfirmed||seconds<1||seconds>86400)return new Result(false,"需要确认或时间无效");
        alarms.schedule(()->SwingUtilities.invokeLater(()->{
            if(onDue!=null)onDue.run();
            else JOptionPane.showMessageDialog(null,safeLabel(label,"时间到啦！"),"小白龙 · 计时器",JOptionPane.INFORMATION_MESSAGE);
        }),seconds,TimeUnit.SECONDS);
        return new Result(true,"计时器已设置");
    }
    public Result alarm(int hour,int minute,String label,boolean userConfirmed,Runnable onDue){
        if(!userConfirmed||hour<0||hour>23||minute<0||minute>59)return new Result(false,"需要确认或时间无效");
        ZonedDateTime n=ZonedDateTime.now(),due=n.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
        if(!due.isAfter(n))due=due.plusDays(1);
        int secs=(int)Math.min(90000,Math.max(1,Duration.between(n,due).toSeconds()+1));
        alarms.schedule(()->SwingUtilities.invokeLater(()->{
            if(onDue!=null)onDue.run();
            else JOptionPane.showMessageDialog(null,safeLabel(label,"闹钟响啦！"),"小白龙 · 闹钟",JOptionPane.INFORMATION_MESSAGE);
        }),secs,TimeUnit.SECONDS);
        return new Result(true,"小白龙闹钟 "+due.toLocalDateTime().toString());
    }
    private static String safeLabel(String label,String def){
        if(label==null||label.isBlank())return def;String s=label.replaceAll("[\\p{Cntrl}]+"," ");
        return s.substring(0,Math.min(80,s.length()));
    }
    /** Capture remains local; the caller must show a preview and get separate approval before sending to a model. */
    public Optional<BufferedImage> screenshot(boolean userConfirmed) {
        if(!userConfirmed||GraphicsEnvironment.isHeadless())return Optional.empty();
        try{
            GraphicsDevice d=GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            Rectangle b=d.getDefaultConfiguration().getBounds();
            return Optional.of(new Robot(d).createScreenCapture(b));
        }catch(Exception e){return Optional.empty();}
    }
    public CompletableFuture<Optional<ScreenText>> readControls(long approvedForegroundId,boolean userConfirmed){
        if(!userConfirmed||approvedForegroundId==0)return CompletableFuture.completedFuture(Optional.empty());
        return async(()->{
            JSONObject r=request(new JSONObject().put("op","readControls").put("foregroundId",approvedForegroundId));
            if(!r.optBoolean("ok"))return Optional.empty();
            ArrayList<String> lines=new ArrayList<>();JSONArray arr=array(r,"controls");
            for(int i=0;i<Math.min(32,arr.length());i++){JSONObject c=arr.optJSONObject(i);if(c!=null)lines.add(c.optString("name"));}
            return Optional.of(new ScreenText(snapshot().foregroundProcess(),lines));
        },Optional.empty());
    }
    /** Explicit exact-button target; revalidated against the same HWND and UI Automation runtime identity. */
    public CompletableFuture<Optional<ButtonProposal>> prepareButton(long approvedForegroundId,String name,boolean userConfirmed){
        if(!userConfirmed||approvedForegroundId==0||name==null||name.isBlank()||name.length()>120)return CompletableFuture.completedFuture(Optional.empty());
        return async(()->{
            JSONObject r=request(new JSONObject().put("op","prepareButton").put("foregroundId",approvedForegroundId).put("target",name));
            if(!r.optBoolean("ok")||r.optString("runtimeId").isBlank())return Optional.empty();
            return Optional.of(new ButtonProposal(approvedForegroundId,name,r.optString("runtimeId"),parseRect(r,""),System.currentTimeMillis()+20000));
        },Optional.empty());
    }
    /** Call only after displaying proposal target and asking the user to approve this specific button. */
    public CompletableFuture<Result> invokeButton(ButtonProposal p,boolean secondConfirmation){
        if(!secondConfirmation||p==null||System.currentTimeMillis()>p.expiresAt())return CompletableFuture.completedFuture(new Result(false,"未确认或目标已过期"));
        return async(()->{
            Rect b=p.bounds();JSONObject q=new JSONObject().put("op","invokeButton").put("target",p.target()).put("foregroundId",p.foregroundId()).put("runtimeId",p.runtimeId()).put("x",b.x).put("y",b.y).put("w",b.width).put("h",b.height);
            return result(request(q),"已点击指定按钮");
        },new Result(false,"点击没有完成"));
    }
    /** Scroll one unambiguous UI Automation view in that approved foreground window. */
    public CompletableFuture<Result> scroll(long approvedForegroundId,String direction,boolean userConfirmed){
        if(!userConfirmed||approvedForegroundId==0||direction==null||!List.of("up","down","left","right").contains(direction))return CompletableFuture.completedFuture(new Result(false,"未确认或方向无效"));
        return async(()->result(request(new JSONObject().put("op","scroll").put("foregroundId",approvedForegroundId).put("direction",direction)),"已滚动指定方向"),new Result(false,"滚动没有完成"));
    }
    /** Notification access is not silently emulated by reading unrelated private files. */
    public Result readNotifications(){return new Result(false,"Windows 通知访问需要另行授权的系统组件，本版没有读取通知中心。");}
    @Override public void close(){
        closed=true;alarms.shutdownNow();bridge.shutdownNow();stopHelper();
    }
}
