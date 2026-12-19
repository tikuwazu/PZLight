using System;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;

internal static class InstallLinks {
    private const string Marker = ".start-menu";
    internal static string ProgramFolder {
        get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "PZ Light"); }
    }
    internal static string Executable(string directory) {
        return Path.Combine(directory, "PZLight.exe");
    }
    internal static bool Complete(string directory) {
        foreach (var name in new[] { "PZLight.exe", "Light.jar", "PZKernels.dll" })
            if (!File.Exists(Path.Combine(directory, name))) return false;
        return true;
    }
    internal static void CopySettings(string previous, string destination) {
        if (String.IsNullOrEmpty(previous)) return;
        string source = Path.Combine(previous, "launcher.ini");
        if (File.Exists(source)) File.Copy(source, Path.Combine(destination, "launcher.ini"), false);
    }
    internal static void Activate(string directory, string previous, string menu) {
        if (!Complete(directory)) throw new IOException("インストールに必要なファイルが見つかりません。");
        Directory.CreateDirectory(menu);
        if (!String.IsNullOrEmpty(previous) && Complete(previous) &&
            !String.Equals(Path.GetFullPath(previous).TrimEnd('\\'),Path.GetFullPath(directory).TrimEnd('\\'),StringComparison.OrdinalIgnoreCase)) {
            WriteLink(Path.Combine(menu, "PZ Light - 旧版に戻す.lnk"), previous);
        }
        WriteLink(Path.Combine(menu, "PZ Light.lnk"), directory);
        File.WriteAllText(Path.Combine(directory, Marker), "");
    }
    internal static bool Managed(string home) {
        return File.Exists(Path.Combine(home, Marker));
    }
    private static void WriteLink(string file, string directory) {
        string temp = Path.Combine(Path.GetDirectoryName(file), Guid.NewGuid().ToString("N") + ".lnk");
        object shell = null, link = null;
        try {
            shell = Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell", true));
            link = shell.GetType().InvokeMember("CreateShortcut", BindingFlags.InvokeMethod, null, shell, new object[] { temp });
            var type = link.GetType();
            type.InvokeMember("TargetPath", BindingFlags.SetProperty, null, link, new object[] { Executable(directory) });
            type.InvokeMember("WorkingDirectory", BindingFlags.SetProperty, null, link, new object[] { directory });
            type.InvokeMember("Save", BindingFlags.InvokeMethod, null, link, null);
            if (File.Exists(file)) File.Replace(temp, file, null);
            else File.Move(temp, file);
        } finally {
            if (link != null) Marshal.FinalReleaseComObject(link);
            if (shell != null) Marshal.FinalReleaseComObject(shell);
            if (File.Exists(temp)) File.Delete(temp);
        }
    }
}
