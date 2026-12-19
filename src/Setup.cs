using System;
using System.IO;
using System.Reflection;
using System.Windows.Forms;

internal static class Setup {
    internal static string Install(string parent) {
        parent = Path.GetFullPath(parent);
        var destination = Path.Combine(parent, "PZLight-" + ReleaseUpdate.Current);
        var staging = Path.Combine(parent, ".PZLight-setup-" + Guid.NewGuid().ToString("N"));
        if (Directory.Exists(destination)) throw new IOException("同じバージョンが既にあります。");
        Directory.CreateDirectory(staging);
        try {
            var zip = Path.Combine(staging, "payload.zip");
            using (var input = Assembly.GetExecutingAssembly().GetManifestResourceStream("PZLight.Payload"))
            using (var output = File.Create(zip)) input.CopyTo(output);
            var files = Path.Combine(staging, "files");
            ReleaseUpdate.Extract(zip, files);
            Directory.Move(files, destination);
            return destination;
        } finally {
            try { Directory.Delete(staging, true); } catch (IOException) {} catch (UnauthorizedAccessException) {}
        }
    }

    [STAThread]
    private static int Main(string[] args) {
        try {
            if (args.Length == 2 && args[0] == "--install") {
                Install(args[1]);
                return 0;
            }
            Application.EnableVisualStyles();
            using (var picker = new FolderBrowserDialog {
                Description = "PZ Light を配置する親フォルダーを選んでください。",
                SelectedPath = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData)
            }) {
                if (picker.ShowDialog() != DialogResult.OK) return 0;
                var destination = Install(picker.SelectedPath);
                MessageBox.Show("インストールが完了しました。\n" + destination, "PZ Light");
            }
            return 0;
        } catch (Exception ex) {
            if (args.Length == 0) MessageBox.Show(ex.Message, "PZ Light セットアップ");
            return 1;
        }
    }
}
