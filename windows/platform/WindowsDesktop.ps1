# White Dragon local desktop bridge. Only fixed operations below are accepted.
# Change process-local DPI mode before accessing Win32 coordinates.
param([long]$OwnerPid = 0)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::InputEncoding = New-Object System.Text.UTF8Encoding($false)
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
Add-Type -TypeDefinition @'
using System;
using System.Collections.Generic;
using System.Runtime.InteropServices;
using System.Text;
public static class WDNative {
    [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left,Top,Right,Bottom; }
    [StructLayout(LayoutKind.Sequential, CharSet=CharSet.Auto)] public struct MONITORINFOEX {
        public int cbSize; public RECT rcMonitor, rcWork; public uint dwFlags;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst=32)] public string szDevice;
    }
    [StructLayout(LayoutKind.Sequential)] public struct POWER {
        public byte ACLineStatus,BatteryFlag,BatteryLifePercent,SystemStatusFlag; public int BatteryLifeTime,BatteryFullLifeTime;
    }
    public delegate bool EnumWindowsProc(IntPtr h,IntPtr l);
    public delegate bool MonitorProc(IntPtr h,IntPtr dc,ref RECT r,IntPtr l);
    [DllImport("user32.dll")] static extern bool EnumWindows(EnumWindowsProc f,IntPtr l);
    [DllImport("user32.dll")] static extern bool EnumDisplayMonitors(IntPtr dc,IntPtr clip,MonitorProc f,IntPtr l);
    [DllImport("user32.dll",CharSet=CharSet.Auto)] static extern bool GetMonitorInfo(IntPtr monitor,ref MONITORINFOEX info);
    [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
    [DllImport("user32.dll")] static extern bool IsIconic(IntPtr h);
    [DllImport("user32.dll")] static extern bool GetWindowRect(IntPtr h,out RECT r);
    [DllImport("user32.dll",CharSet=CharSet.Unicode)] static extern int GetWindowText(IntPtr h,StringBuilder s,int max);
    [DllImport("user32.dll",CharSet=CharSet.Unicode)] static extern int GetClassName(IntPtr h,StringBuilder s,int max);
    [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h,out uint p);
    [DllImport("user32.dll")] static extern IntPtr GetShellWindow();
    [DllImport("user32.dll",EntryPoint="FindWindowExW",CharSet=CharSet.Unicode)] static extern IntPtr FindWindowEx(IntPtr parent,IntPtr after,string cls,string title);
    [DllImport("user32.dll")] static extern bool SetProcessDPIAware();
    [DllImport("user32.dll")] static extern bool SetProcessDpiAwarenessContext(IntPtr c);
    [DllImport("dwmapi.dll",EntryPoint="DwmGetWindowAttribute")] static extern int DwmRect(IntPtr h,int a,out RECT r,int size);
    [DllImport("dwmapi.dll",EntryPoint="DwmGetWindowAttribute")] static extern int DwmInt(IntPtr h,int a,out int r,int size);
    [DllImport("kernel32.dll")] public static extern bool GetSystemPowerStatus(out POWER p);
    public static void DPI() { try { if(SetProcessDpiAwarenessContext(new IntPtr(-4))) return; } catch {} try {SetProcessDPIAware();} catch {} }
    public class Win { public long id; public string title, process, cls; public long pid; public int x,y,w,h; }
    public class Mon { public int x,y,w,h, wx,wy,ww,wh; public bool primary; public string device; }
    public static string Proc(IntPtr h) {
        uint p;GetWindowThreadProcessId(h,out p);
        try{return System.Diagnostics.Process.GetProcessById((int)p).ProcessName;}catch{return "";}
    }
    public static uint Pid(IntPtr h){uint p;GetWindowThreadProcessId(h,out p);return p;}
    public static string Class(IntPtr h) { var s=new StringBuilder(256);GetClassName(h,s,s.Capacity);return s.ToString(); }
    public static string Title(IntPtr h) { var s=new StringBuilder(512);GetWindowText(h,s,s.Capacity);return s.ToString(); }
    public static Win[] Windows(long owner,long helper) {
        var result=new List<Win>(); IntPtr shell=GetShellWindow();
        EnumWindows(delegate(IntPtr hwnd, IntPtr unused) {
            if(result.Count>=200)return false;
            try {
                if(hwnd==shell || !IsWindowVisible(hwnd) || IsIconic(hwnd))return true;
                uint p=Pid(hwnd);if(p==owner || p==helper || p==0)return true;
                string cls=Class(hwnd);
                if(cls=="Progman"||cls=="WorkerW"||cls=="Shell_TrayWnd"||cls=="Shell_SecondaryTrayWnd"||cls=="DV2ControlHost"||cls=="Windows.UI.Core.CoreWindow")return true;
                int cloak=0; try{if(DwmInt(hwnd,14,out cloak,4)==0 && cloak!=0)return true;}catch{}
                RECT r; bool got=false;
                try{got=DwmRect(hwnd,9,out r,Marshal.SizeOf(typeof(RECT)))==0;}catch{r=new RECT();}
                if(!got&&!GetWindowRect(hwnd,out r))return true;
                if(r.Right-r.Left<100 || r.Bottom-r.Top<48)return true;
                string title=Title(hwnd);if(String.IsNullOrWhiteSpace(title))return true;
                result.Add(new Win { id=hwnd.ToInt64(), pid=p, process=Proc(hwnd), title=title, cls=cls, x=r.Left,y=r.Top,w=r.Right-r.Left,h=r.Bottom-r.Top });
            } catch {}
            return true;
        },IntPtr.Zero);
        return result.ToArray();
    }
    public static Mon[] Monitors(){
        var result=new List<Mon>();
        EnumDisplayMonitors(IntPtr.Zero,IntPtr.Zero,delegate(IntPtr h,IntPtr dc,ref RECT dummy,IntPtr data){
            MONITORINFOEX i=new MONITORINFOEX();i.cbSize=Marshal.SizeOf(typeof(MONITORINFOEX));
            if(GetMonitorInfo(h,ref i))result.Add(new Mon {x=i.rcMonitor.Left,y=i.rcMonitor.Top,w=i.rcMonitor.Right-i.rcMonitor.Left,h=i.rcMonitor.Bottom-i.rcMonitor.Top,
                wx=i.rcWork.Left,wy=i.rcWork.Top,ww=i.rcWork.Right-i.rcWork.Left,wh=i.rcWork.Bottom-i.rcWork.Top,primary=(i.dwFlags&1)!=0,device=i.szDevice});
            return true;
        },IntPtr.Zero);
        return result.ToArray();
    }
    public static long DesktopList() {
        IntPtr item=IntPtr.Zero;
        EnumWindows(delegate(IntPtr hwnd,IntPtr unused){
            IntPtr def=FindWindowEx(hwnd,IntPtr.Zero,"SHELLDLL_DefView",null);
            if(def!=IntPtr.Zero){item=FindWindowEx(def,IntPtr.Zero,"SysListView32",null);if(item!=IntPtr.Zero)return false;}
            return true;
        },IntPtr.Zero);
        return item.ToInt64();
    }
}
'@
[WDNative]::DPI()
$uia = $false
try {
    Add-Type -AssemblyName UIAutomationClient, UIAutomationTypes, WindowsBase
    $uia = $true
} catch {}

$msaa=$false
try{
Add-Type -ReferencedAssemblies 'Accessibility.dll' -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
using System.Collections.Generic;
using Accessibility;
public static class WDMSAA {
    [DllImport("oleacc.dll")] static extern int AccessibleObjectFromWindow(IntPtr hwnd,uint id,ref Guid iid,[MarshalAs(UnmanagedType.Interface)]out IAccessible acc);
    [DllImport("oleacc.dll")] static extern int AccessibleChildren(IAccessible acc,int start,int count,[Out,MarshalAs(UnmanagedType.LPArray,SizeParamIndex=2)]object[] children,out int obtained);
    public class Icon { public string name; public int x,y,w,h; }
    public static Icon[] Icons(long hwnd) {
        var icons=new List<Icon>();IAccessible acc=null;
        try{
            Guid iid=new Guid("618736e0-3c3d-11cf-810c-00aa00389b71");
            if(AccessibleObjectFromWindow(new IntPtr(hwnd),unchecked((uint)-4),ref iid,out acc)<0||acc==null)return icons.ToArray();
            int count=Math.Min(512,acc.accChildCount),obtained=0;
            if(count<1)return icons.ToArray();
            object[] children=new object[count];
            if(AccessibleChildren(acc,0,count,children,out obtained)<0)return icons.ToArray();
            for(int i=0;i<Math.Min(obtained,count);i++){
                try{
                    IAccessible node=children[i] as IAccessible;
                    object id=node==null?children[i]:(object)0;
                    if(node==null)node=acc;
                    int x,y,w,h;node.accLocation(out x,out y,out w,out h,id);
                    if(w<8||h<8||w>250||h>250)continue;
                    object state=node.get_accState(id);
                    int flags=state is int?(int)state:0;
                    if((flags & (0x8000|0x10000))!=0)continue; // invisible / offscreen
                    string name=node.get_accName(id);
                    if(String.IsNullOrWhiteSpace(name))continue;
                    // MSAA explorer list accessibility geometry; no process memory is read.
                    icons.Add(new Icon {name=name,x=x,y=y,w=w,h=h});
                }catch{}
            }
        }catch{}finally{if(acc!=null&&Marshal.IsComObject(acc))try{Marshal.ReleaseComObject(acc);}catch{}}
        return icons.ToArray();
    }
}
'@
$msaa=$true
}catch{}

$lastIconPoll = [DateTime]::MinValue
$cachedIcons = @()
function Get-DesktopIcons {
    # Windows Explorer often exposes icon list geometry through MSAA instead of UIA.
    if ($msaa) {
        try {
            $h=[WDNative]::DesktopList()
            if($h -ne 0){$raw=@([WDMSAA]::Icons($h));if($raw.Count -gt 0){return $raw}}
        } catch {}
    }
    if (!$uia) { return @() }
    try {
        $h = [WDNative]::DesktopList()
        if ($h -eq 0) { return @() }
        $root = [System.Windows.Automation.AutomationElement]::FromHandle([IntPtr]$h)
        $cond = [System.Windows.Automation.PropertyCondition]::new([System.Windows.Automation.AutomationElement]::ControlTypeProperty,[System.Windows.Automation.ControlType]::ListItem)
        $list = $root.FindAll([System.Windows.Automation.TreeScope]::Children,$cond)
        if ($list.Count -eq 0) { $list = $root.FindAll([System.Windows.Automation.TreeScope]::Descendants,$cond) }
        $items = @()
        for($i=0; $i -lt [Math]::Min($list.Count,512); $i++){
            try {
                $cur=$list[$i].Current; $r=$cur.BoundingRectangle
                if ($r.IsEmpty -or $r.Width -lt 8 -or $r.Height -lt 8 -or $r.Width -gt 250 -or $r.Height -gt 250 -or $cur.IsOffscreen) { continue }
                $items+=@{name=$cur.Name; x=[int][Math]::Round($r.X); y=[int][Math]::Round($r.Y); w=[int][Math]::Round($r.Width);h=[int][Math]::Round($r.Height)}
            }catch{}
        }
        return $items
    } catch {return @()}
}
function Get-Snapshot($query){
    if ($query.icons -eq $true -and (([DateTime]::UtcNow-$lastIconPoll).TotalMilliseconds -gt 1800)) {
        $script:cachedIcons=@(Get-DesktopIcons)
        $script:lastIconPoll=[DateTime]::UtcNow
    }
    $fg=[WDNative]::GetForegroundWindow()
    $pwr = New-Object WDNative+POWER
    $battery=-1; $charging=$false
    if([WDNative]::GetSystemPowerStatus([ref]$pwr)){
        if($pwr.BatteryLifePercent -le 100 -and $pwr.BatteryFlag -ne 128){$battery=[int]$pwr.BatteryLifePercent}
        $charging=$pwr.ACLineStatus -eq 1
    }
    $fgpid=[WDNative]::Pid($fg);$fgprocess=''
    if($fgpid -ne $OwnerPid -and $fgpid -ne $PID){$fgprocess=[WDNative]::Proc($fg)}
    return @{ok=$true; windows=@([WDNative]::Windows($OwnerPid,$PID)); monitors=@([WDNative]::Monitors());icons=@($(if($query.icons -eq $true){$cachedIcons})); foreground=$fgprocess; foregroundId=$fg.ToInt64(); battery=$battery; charging=$charging}
}
# Exact app IDs are obtained from Windows Start Menu only; never execute supplied paths,
# command lines, URLs, arguments, or scripts.
function Open-InstalledApp($target){
    if($target -isnot [string] -or $target.Length -gt 100 -or $target -match '[\\/:;|&<>\x00-\x1f]'){return @{ok=$false;error='invalid_app'}}
    $apps=@(Get-StartApps | Where-Object {$_.Name -ieq $target})
    if($apps.Count -ne 1){return @{ok=$false;error='app_not_unique'}}
    $id=$apps[0].AppID
    if([string]::IsNullOrWhiteSpace($id) -or $id -match '[\x00-\x1f]'){ return @{ok=$false;error='app_unavailable'} }
    $shell=New-Object -ComObject Shell.Application
    $folder=$shell.NameSpace('shell:AppsFolder')
    $item=$folder.ParseName($id)
    if($null -eq $item){return @{ok=$false;error='app_unavailable'}}
    $item.InvokeVerb('open')
    return @{ok=$true;app=$apps[0].Name}
}
# Interface automation remains local until the UI explicitly requests and previews it.
# Block potentially sensitive windows; never look into password inputs.
function Is-Restricted([string]$s){
    return $s -match '(?i)(password|passcode|payment|checkout|wallet|bank|credential|security|defender|bitlocker|authenticat|otp|sign.?in|log.?in|settings|administrator|registry|powershell|terminal|cmd\.exe|taskmgr|控制面板|密码|支付|验证码|授权|安全|银行|登录|付款|账户|设置|管理员|终端|转账|购买|订单)'
}
function Is-BlockedAction([string]$s){
    return (Is-Restricted $s) -or $s -match '(?i)(delete|remove|uninstall|reset|confirm|allow|subscribe|send|purchase|install|approve|accept|agree|share|upload|post|publish|submit|buy|删除|移除|卸载|重置|确认|允许|订阅|发送|安装|批准|接受|同意|分享|上传|发布|提交|购买)'
}
function Get-ApprovedForeground($query){
    if(!$uia -or $query.foregroundId -isnot [ValueType]){return $null}
    $h=[WDNative]::GetForegroundWindow()
    if($h.ToInt64() -ne [long]$query.foregroundId -or [WDNative]::Pid($h) -eq $OwnerPid -or [WDNative]::Pid($h) -eq $PID){return $null}
    $title=[WDNative]::Title($h)
    $proc=[WDNative]::Proc($h)
    if((Is-Restricted $title) -or (Is-Restricted $proc)){return $null}
    try{return [System.Windows.Automation.AutomationElement]::FromHandle($h)}catch{return $null}
}
function Read-WindowControls($query){
    $root=Get-ApprovedForeground $query
    if($null -eq $root){return @{ok=$false;error='foreground_changed_or_restricted'}}
    $result=@()
    $walker=[System.Windows.Automation.TreeWalker]::ControlViewWalker
    $queue=New-Object 'System.Collections.Generic.Queue[System.Windows.Automation.AutomationElement]'
    $queue.Enqueue($root)
    $visited=0
    while($queue.Count -gt 0 -and $visited -lt 150 -and $result.Count -lt 32){
        $n=$queue.Dequeue();$visited++
        try{
            $cur=$n.Current
            if(!$cur.IsPassword -and !$cur.IsOffscreen -and !$cur.BoundingRectangle.IsEmpty){
                $name=$cur.Name
                if(![string]::IsNullOrWhiteSpace($name) -and !(Is-Restricted $name)){
                    $name=[regex]::Replace($name,'(?i)\b[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}\b|\b\d{6,}\b|\b(?:sk|pk|api)[-_][a-z0-9_-]{10,}\b','[已隐藏]')
                    if($name.Length -gt 120){$name=$name.Substring(0,120)}
                    $result+=@{name=$name;type=$cur.ControlType.ProgrammaticName}
                }
                # Do not traverse password or editable text descendants.
                if($cur.ControlType -ne [System.Windows.Automation.ControlType]::Edit -and $cur.ControlType -ne [System.Windows.Automation.ControlType]::Document){
                    $c=$walker.GetFirstChild($n);$i=0
                    while($null -ne $c -and $i -lt 50){$queue.Enqueue($c);$c=$walker.GetNextSibling($c);$i++}
                }
            }
        }catch{}
    }
    return @{ok=$true;controls=$result}
}
function Get-Button($query,[bool]$invoke){
    if($query.target -isnot [string] -or $query.target.Length -gt 120 -or [string]::IsNullOrWhiteSpace($query.target) -or (Is-BlockedAction $query.target)){return @{ok=$false;error='restricted_target'}}
    $root=Get-ApprovedForeground $query
    if($null -eq $root){return @{ok=$false;error='foreground_changed_or_restricted'}}
    $nameCond=[System.Windows.Automation.PropertyCondition]::new([System.Windows.Automation.AutomationElement]::NameProperty,[string]$query.target)
    $roleCond=[System.Windows.Automation.PropertyCondition]::new([System.Windows.Automation.AutomationElement]::ControlTypeProperty,[System.Windows.Automation.ControlType]::Button)
    $and=[System.Windows.Automation.AndCondition]::new([System.Windows.Automation.Condition[]]@($nameCond,$roleCond))
    $list=$root.FindAll([System.Windows.Automation.TreeScope]::Descendants,$and)
    $found=@()
    foreach($n in $list){
        try{
            $c=$n.Current
            if(!$c.IsPassword -and !$c.IsOffscreen -and $c.IsEnabled -and !$c.BoundingRectangle.IsEmpty){$found+=,$n}
        }catch{}
    }
    if($found.Count -ne 1){return @{ok=$false;error='button_not_unique'}}
    $node=$found[0];$rect=$node.Current.BoundingRectangle
    $rid=[string]::Join(',', $node.GetRuntimeId())
    if(!$invoke){return @{ok=$true;target=$query.target;runtimeId=$rid;x=[int]$rect.X;y=[int]$rect.Y;w=[int]$rect.Width;h=[int]$rect.Height}}
    if($query.runtimeId -cne $rid -or [Math]::Abs([int]$rect.X-[int]$query.x) -gt 4 -or [Math]::Abs([int]$rect.Y-[int]$query.y) -gt 4 -or [Math]::Abs([int]$rect.Width-[int]$query.w) -gt 4 -or [Math]::Abs([int]$rect.Height-[int]$query.h) -gt 4){return @{ok=$false;error='button_changed'}}
    $pattern=$null
    if(!$node.TryGetCurrentPattern([System.Windows.Automation.InvokePattern]::Pattern,[ref]$pattern)){return @{ok=$false;error='button_not_invokable'}}
    if([WDNative]::GetForegroundWindow().ToInt64() -ne [long]$query.foregroundId){return @{ok=$false;error='foreground_changed'}}
    $pattern.Invoke()
    return @{ok=$true}
}
# Scroll only an unambiguous visible UI Automation scroll view in the approved window.
# It never synthesizes keyboard shortcuts or globally moves the pointer.
function Scroll-Window($query){
    if($query.direction -cnotin @('up','down','left','right')){return @{ok=$false;error='invalid_direction'}}
    $root=Get-ApprovedForeground $query
    if($null -eq $root){return @{ok=$false;error='foreground_changed_or_restricted'}}
    $cond=[System.Windows.Automation.PropertyCondition]::new([System.Windows.Automation.AutomationElement]::IsScrollPatternAvailableProperty,$true)
    $list=$root.FindAll([System.Windows.Automation.TreeScope]::Descendants,$cond)
    $patterns=@()
    foreach($node in $list){
        try{
            $c=$node.Current
            if($c.IsPassword -or $c.IsOffscreen -or !$c.IsEnabled -or $c.BoundingRectangle.IsEmpty -or (Is-Restricted $c.Name)){continue}
            $p=$null
            if(!$node.TryGetCurrentPattern([System.Windows.Automation.ScrollPattern]::Pattern,[ref]$p)){continue}
            if($query.direction -in @('up','down') -and $p.Current.VerticallyScrollable){$patterns+=,$p}
            elseif($query.direction -in @('left','right') -and $p.Current.HorizontallyScrollable){$patterns+=,$p}
        }catch{}
    }
    if($patterns.Count -ne 1){return @{ok=$false;error='scroll_target_not_unique'}}
    if([WDNative]::GetForegroundWindow().ToInt64() -ne [long]$query.foregroundId){return @{ok=$false;error='foreground_changed'}}
    $none=[System.Windows.Automation.ScrollAmount]::NoAmount
    $decrement=[System.Windows.Automation.ScrollAmount]::SmallDecrement
    $increment=[System.Windows.Automation.ScrollAmount]::SmallIncrement
    switch -CaseSensitive ($query.direction){
        'up' {$patterns[0].Scroll($none,$decrement)}
        'down' {$patterns[0].Scroll($none,$increment)}
        'left' {$patterns[0].Scroll($decrement,$none)}
        'right' {$patterns[0].Scroll($increment,$none)}
    }
    return @{ok=$true}
}
# Strict line protocol: no remote text is treated as code or a PowerShell expression.
[Console]::WriteLine('{"ready":true}')
while($null -ne ($line=[Console]::ReadLine())){
    try{
        if($line.Length -gt 4096){throw 'request_too_large'}
        $query=ConvertFrom-Json -InputObject $line
        $result=switch -CaseSensitive ($query.op){
            'snapshot' {Get-Snapshot $query}
            'openApp' {Open-InstalledApp $query.target}
            'readControls' {Read-WindowControls $query}
            'prepareButton' {Get-Button $query $false}
            'invokeButton' {Get-Button $query $true}
            'scroll' {Scroll-Window $query}
            default {@{ok=$false;error='unsupported_operation'}}
        }
        [Console]::WriteLine((ConvertTo-Json -InputObject $result -Depth 6 -Compress))
    }catch{[Console]::WriteLine('{"ok":false,"error":"bridge_operation_failed"}')}
}
