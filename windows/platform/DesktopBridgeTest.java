package com.peachice.whitedragon.desktop;
import org.json.*;
import java.util.List;
import java.nio.file.Path;
public final class DesktopBridgeTest {
    private static void check(boolean value,String what){if(!value)throw new AssertionError(what);}
    public static void main(String[] args){
        JSONObject j=new JSONObject("""
            {"ok":true,"monitors":[{"x":0,"y":0,"w":1920,"h":1080,"wx":0,"wy":0,"ww":1920,"wh":1040,"primary":true}],
            "windows":[{"id":1,"x":200,"y":100,"w":600,"h":400,"title":"front","process":"app1"},
                       {"id":2,"x":300,"y":300,"w":600,"h":400,"title":"back","process":"app2"},
                       {"id":3,"x":1100,"y":700,"w":600,"h":320,"title":"right","process":"app3"}],
            "icons":[{"name":"covered","x":400,"y":300,"w":48,"h":80},{"name":"visible","x":20,"y":20,"w":48,"h":80}],
            "foreground":"app1","foregroundId":1,"battery":42,"charging":true}
            """);
        WindowsDesktop.Snapshot s=WindowsDesktop.parseSnapshot(j,System.currentTimeMillis());
        check(s.available()&&s.windows().size()==3&&s.icons().size()==2,"snapshot decode");
        check(s.workArea().bottom()==1040,"work area");
        check(s.surfaceAt(450,0,900).orElseThrow().id()==1,"first crossed ledge");
        check(s.surfaceAt(450,150,400).isEmpty(),"occluded back ledge");
        check(s.surfaceAt(850,275,350).orElseThrow().id()==2,"exposed back ledge");
        check(s.surfaceAt(1400,680,710).orElseThrow().id()==3,"right ledge");
        check(s.surfaceAt(450,400,100).isEmpty(),"no landing upward");
        check(s.windowById(2).orElseThrow().bounds().y()==300,"stable window id");
        check(s.iconNear(425,320,1).isEmpty(),"covered icon not interactive");
        check(s.iconNear(35,35,1).orElseThrow().name().equals("visible"),"visible icon interaction");
        try(WindowsDesktop d=new WindowsDesktop(Path.of("fake.ps1"))){
            check(!d.openApp("Calculator",false).join().ok(),"model cannot authorize launch");
            check(!d.openApp("cmd;bad",true).join().ok(),"command target rejected");
            check(!d.timer(1,"x",false,null).ok(),"model cannot authorize timer");
            check(!d.alarm(1,30,"x",false,null).ok(),"model cannot authorize alarm");
            check(d.screenshot(false).isEmpty(),"model cannot authorize screen capture");
            check(d.prepareButton(1,"Click",false).join().isEmpty(),"model cannot authorize click");
            check(!d.scroll(1,"down",false).join().ok(),"model cannot authorize scroll");
            check(!d.readNotifications().ok(),"no unapproved notification workaround");
        }
        System.out.println("Windows desktop snapshot / ledge / occlusion / icon / authorization assertions passed");
    }
}
