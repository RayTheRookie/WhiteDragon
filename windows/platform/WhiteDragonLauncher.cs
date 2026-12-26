using System;
using System.IO;
using System.Diagnostics;
using System.Reflection;
using System.Windows.Forms;

internal static class WhiteDragonLauncher {
    [STAThread]
    private static void Main() {
        try {
            string home = Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);
            string javaw = Path.Combine(home, "runtime", "bin", "javaw.exe");
            string jar = Path.Combine(home, "dragon.jar");
            if (!File.Exists(javaw) || !File.Exists(jar)) {
                MessageBox.Show("未找到完整的小白龙运行环境。请完整解压后再启动。", "GPT小白龙", MessageBoxButtons.OK, MessageBoxIcon.Warning);
                return;
            }
            var info = new ProcessStartInfo();
            info.FileName = javaw;
            info.Arguments = "-Dfile.encoding=UTF-8 -Ddragon.home=" + Quote(home) + " -cp " + Quote(jar) + " com.peachice.whitedragon.DesktopMain";
            info.WorkingDirectory = home;
            info.UseShellExecute = false;
            info.CreateNoWindow = true;
            using (Process started = Process.Start(info)) {
                if (started == null) throw new InvalidOperationException("运行环境没有启动");
            }
        } catch (Exception ex) {
            MessageBox.Show("小白龙启动失败。请检查压缩包是否完整。\r\n" + ex.Message, "GPT小白龙", MessageBoxButtons.OK, MessageBoxIcon.Error);
        }
    }
    private static string Quote(string s) {
        // Assembly paths on Windows cannot contain double quotes. Trim a trailing
        // directory separator to avoid escaping the surrounding quote in CreateProcess.
        if (s.EndsWith("\\", StringComparison.Ordinal)) s += "\\";
        return "\"" + s + "\"";
    }
}

