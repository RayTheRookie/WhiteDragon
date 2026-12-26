package com.peachice.whitedragon;

import android.content.Context;
import com.peachice.whitedragon.desktop.WindowsDesktop.Snapshot;
import com.peachice.whitedragon.desktop.WindowsDesktop.Window;
import java.util.Locale;
import java.util.Optional;
import java.util.function.LongFunction;
import java.nio.file.Path;
import java.util.regex.Pattern;

/** Local, opt-in Windows usage reward. A renamed executable/window title is
 * not app identity. Only a process running the genuine protected Store package
 * is counted; we do not inspect content, registry, command-line args, or files. */
final class UsageReward {
    private final Context c;
    private long last=0;private boolean was=false;
    private static final Pattern STORE_PACKAGE=Pattern.compile(
       "openai\\.(codex|chatgpt-desktop|chatgpt)_[0-9]+(?:\\.[0-9]+){3}_(?:x64|x86|arm64|neutral)__2p2nqsd0c76g0");
    UsageReward(Context c){this.c=c;}
    static boolean allowed(Context c){return c.getSharedPreferences(MainActivity.PREFS,0).getBoolean("desktop_usage",false);}
    void reset(){last=0;was=false;}
    private static boolean chatGpt(String name){
        return "chatgpt".equalsIgnoreCase(name)||"chatgpt.exe".equalsIgnoreCase(name);
    }
    /** The publisher ID and exact protected directory come from the installed
     * official OpenAI package, not a self-authored executable name/version. */
    static boolean trustedExecutable(String executable,String programFiles){
        if(executable==null||programFiles==null||programFiles.isBlank())return false;
        try{
            Path apps=Path.of(programFiles).toAbsolutePath().normalize().resolve("WindowsApps");
            Path command=Path.of(executable);
            if(!command.isAbsolute())return false;
            command=command.normalize();
            if(!command.startsWith(apps))return false;
            Path relative=apps.relativize(command);
            if(relative.getNameCount()!=2&&relative.getNameCount()!=3)return false;
            if(!STORE_PACKAGE.matcher(relative.getName(0).toString().toLowerCase(Locale.ROOT)).matches())return false;
            if(relative.getNameCount()==3&&!"app".equalsIgnoreCase(relative.getName(1).toString()))return false;
            return "chatgpt.exe".equalsIgnoreCase(command.getFileName().toString());
        }catch(RuntimeException e){return false;}
    }
    static boolean active(Snapshot snap,long now,String programFiles,LongFunction<Optional<String>> command){
        if(snap==null||!snap.available()||snap.sampledAt()>now||now-snap.sampledAt()>4000||!chatGpt(snap.foregroundProcess()))return false;
        Window foreground=snap.windowById(snap.foregroundId()).orElse(null);
        if(foreground==null||foreground.pid()<=0||!chatGpt(foreground.process()))return false;
        // No title inspection; ensure the actual current PID is the verified exe.
        try{return trustedExecutable(command.apply(foreground.pid()).orElse(null),programFiles);}
        catch(RuntimeException e){return false;}
    }
    private static Optional<String> command(long pid){
        return ProcessHandle.of(pid).filter(ProcessHandle::isAlive).flatMap(p->p.info().command());
    }
    long poll(boolean visible){
        long now=System.currentTimeMillis();
        // No additional process lookup when the reward setting is disabled.
        boolean active=allowed(c)&&visible&&active(DesktopMain.desktop.snapshot(),now,
             System.getenv("ProgramW6432")==null?System.getenv("ProgramFiles"):System.getenv("ProgramW6432"),UsageReward::command);
        return credit(active,now);
    }
    long credit(boolean active,long now){
        long elapsed=last==0?0:now-last;
        long result=active&&was&&elapsed>0&&elapsed<=15000?elapsed:0;
        last=now;was=active;return result;
    }
}
