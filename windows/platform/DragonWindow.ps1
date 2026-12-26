# This subprocess is private to one picker. Only a numeric selection from its
# own inventory is accepted. No desktop DC, screen coordinates or image files.
param([int]$OwnerPid)
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing
$source = @'
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
public static class DragonWindow {
    delegate bool EnumProc(IntPtr w, IntPtr data);
    [StructLayout(LayoutKind.Sequential)] struct Rect { public int Left,Top,Right,Bottom; }
    [DllImport("user32.dll")] static extern bool EnumWindows(EnumProc cb, IntPtr data);
    [DllImport("user32.dll",CharSet=CharSet.Unicode)] static extern int GetWindowText(IntPtr w,StringBuilder text,int count);
    [DllImport("user32.dll")] static extern IntPtr GetShellWindow();
    [DllImport("user32.dll")] static extern IntPtr GetDesktopWindow();
    [DllImport("user32.dll",CharSet=CharSet.Unicode)] static extern int GetClassName(IntPtr w,StringBuilder text,int count);
    [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr w,out int id);
    [DllImport("user32.dll")] static extern bool GetClientRect(IntPtr w,out Rect r);
    [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr w);
    [DllImport("user32.dll")] static extern bool IsIconic(IntPtr w);
    [DllImport("user32.dll")] static extern bool GetWindowDisplayAffinity(IntPtr w,out uint affinity);
    [DllImport("user32.dll")] static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] static extern bool PrintWindow(IntPtr w, IntPtr dc, uint flags);
    [DllImport("user32.dll")] static extern bool SetProcessDPIAware();
    [DllImport("dwmapi.dll")] static extern int DwmGetWindowAttribute(IntPtr w,int attribute,out int value,int size);
    class Target {
        internal IntPtr window;
        internal int pid;
        internal uint thread;
        internal long birth;
    }
    static List<Target> items=new List<Target>();
    static bool ShellSurface(IntPtr w){
        if(w==GetShellWindow()||w==GetDesktopWindow())return true;
        StringBuilder name=new StringBuilder(256);
        if(GetClassName(w,name,name.Capacity)==0)return true;
        switch(name.ToString()){
            case "Progman":case "WorkerW":case "Shell_TrayWnd":case "Shell_SecondaryTrayWnd":return true;
            default:return false;
        }
    }
    static bool Cloaked(IntPtr w){
        int state;
        return DwmGetWindowAttribute(w,14,out state,4)==0 && state!=0;
    }
    public static string List(int owner){
        SetProcessDPIAware();
        items.Clear();
        List<string> entries=new List<string>();
        EnumWindows(delegate(IntPtr w,IntPtr unused){
            try {
                if(!IsWindowVisible(w)||Cloaked(w)||ShellSurface(w)||items.Count>=256)return true;
                int id;uint thread=GetWindowThreadProcessId(w,out id);
                if(id==owner||thread==0||id<=0)return true;
                StringBuilder text=new StringBuilder(241);
                if(GetWindowText(w,text,text.Capacity)==0)return true;
                using(Process p=Process.GetProcessById(id)){
                    long birth=p.StartTime.ToUniversalTime().Ticks;
                    string label=p.ProcessName+"   |   "+text.ToString();
                    items.Add(new Target{window=w,pid=id,thread=thread,birth=birth});
                    entries.Add(Convert.ToBase64String(Encoding.UTF8.GetBytes(label)));
                }
            }catch(Exception){}
            return true;
        },IntPtr.Zero);
        return "LIST "+String.Join(",",entries.ToArray());
    }
    static string State(Target t){
        try{
            int pid;uint thread=GetWindowThreadProcessId(t.window,out pid);
            if(pid!=t.pid||thread!=t.thread||ShellSurface(t.window))return "CLOSED";
            using(Process p=Process.GetProcessById(pid)){
                if(p.StartTime.ToUniversalTime().Ticks!=t.birth)return "CLOSED";
            }
            if(t.window!=GetForegroundWindow()||!IsWindowVisible(t.window)||IsIconic(t.window)||Cloaked(t.window))return "PAUSE";
            uint affinity;
            if(GetWindowDisplayAffinity(t.window,out affinity) && affinity!=0)return "BLOCKED";
            return "READY";
        }catch(Exception){return "CLOSED";}
    }
    public static string Read(int index,bool frame){
        if(index<0||index>=items.Count)return "CLOSED";
        Target t=items[index];
        string state=State(t);
        if(!frame||state!="READY")return state;
        Rect r;
        if(!GetClientRect(t.window,out r)||r.Right<64||r.Bottom<48||r.Right>8192||r.Bottom>8192||
            (long)r.Right*r.Bottom>18000000)return "BLOCKED";
        using(Bitmap raw=new Bitmap(r.Right,r.Bottom,PixelFormat.Format24bppRgb)){
            using(Graphics g=Graphics.FromImage(raw)){
                g.Clear(Color.Black);
                IntPtr dc=g.GetHdc();
                try{
                    // PW_CLIENTONLY | PW_RENDERFULLCONTENT. Never switch to BitBlt of the desktop.
                    if(!PrintWindow(t.window,dc,3))return "BLOCKED";
                }finally{g.ReleaseHdc(dc);}
            }
            state=State(t);
            if(state!="READY")return state;
            double scale=Math.Min(1,1280.0/Math.Max(raw.Width,raw.Height));
            using(Bitmap small=new Bitmap((int)(raw.Width*scale),(int)(raw.Height*scale),PixelFormat.Format24bppRgb)){
                using(Graphics g=Graphics.FromImage(small)){
                    g.InterpolationMode=System.Drawing.Drawing2D.InterpolationMode.HighQualityBilinear;
                    g.DrawImage(raw,0,0,small.Width,small.Height);
                }
                using(MemoryStream bytes=new MemoryStream()){
                    small.Save(bytes,ImageFormat.Jpeg);
                    if(bytes.Length>512000)return "BLOCKED";
                    state=State(t);
                    return state=="READY"?"JPEG "+Convert.ToBase64String(bytes.ToArray()):state;
                }
            }
        }
    }
}
'@
Add-Type -TypeDefinition $source -ReferencedAssemblies "System.dll","System.Drawing.dll"
[Console]::WriteLine([DragonWindow]::List($OwnerPid))
while ($null -ne ($line = [Console]::ReadLine())) {
    if ($line -notmatch '^(state|frame) ([0-9]{1,3})$') { break }
    [Console]::WriteLine([DragonWindow]::Read([int]$Matches[2], ($Matches[1] -eq 'frame')))
}
