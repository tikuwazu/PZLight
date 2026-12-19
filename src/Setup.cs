using System;
using System.IO;
using System.Reflection;
using System.Windows.Forms;

internal static class Setup {
    internal static string Install(string parent, string previous = null) {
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
            InstallLinks.CopySettings(previous, files);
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
            Application.Run(new SetupWindow());
            return 0;
        } catch (Exception ex) {
            if (args.Length == 0) MessageBox.Show(ex.Message, "PZ Light セットアップ");
            return 1;
        }
    }
}


internal sealed class SetupWindow : Form {
    private readonly TextBox location = new TextBox();
    private readonly Label status = new Label();
    private readonly Button install = new Button();
    private readonly CheckBox launch = new CheckBox();
    private string previous;
    private bool busy;

    internal SetupWindow() {
        Text = "PZ Light セットアップ";
        Font = new System.Drawing.Font("Yu Gothic UI", 10);
        AutoScaleMode = AutoScaleMode.Dpi;
        ClientSize = new System.Drawing.Size(620, 315);
        StartPosition = FormStartPosition.CenterScreen;
        FormBorderStyle = FormBorderStyle.FixedDialog;
        MaximizeBox = false;
        AddLabel("PZ Light " + ReleaseUpdate.Current + " をインストール", 20, 18, 580);
        AddLabel("通常は下の推奨先のまま進めます。管理者権限は不要です。", 20, 56, 580);
        AddLabel("インストール先の親フォルダー", 20, 96, 580);
        location.SetBounds(20, 124, 475, 28);
        location.Text = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "PZLight");
        Controls.Add(location);
        AddButton("変更", 505, 120, 95, delegate {
            using (var picker = new FolderBrowserDialog { Description = "インストール先の親フォルダーを選択" })
                if (picker.ShowDialog(this) == DialogResult.OK) location.Text = picker.SelectedPath;
        });
        AddButton("旧版の設定を引き継ぐ", 20, 164, 215, delegate {
            using (var picker = new OpenFileDialog { Filter = "PZ Light ランチャー|PZLight.exe", CheckFileExists = true }) {
                if (picker.ShowDialog(this) != DialogResult.OK) return;
                string folder = Path.GetDirectoryName(picker.FileName);
                if (!File.Exists(Path.Combine(folder, "launcher.ini"))) {
                    status.Text = "このフォルダーには引き継げる設定がありません。";
                    return;
                }
                previous = folder;
                status.Text = "旧版の設定を引き継ぎます。";
            }
        });
        launch.Text = "完了後に PZ Light を開く";
        launch.Checked = true;
        launch.SetBounds(255, 169, 340, 25);
        Controls.Add(launch);
        status.Text = "スタートメニューに「PZ Light」を追加します。";
        status.SetBounds(20, 213, 580, 40);
        Controls.Add(status);
        install.Text = "インストール";
        install.SetBounds(443, 264, 157, 35);
        install.Click += Install;
        Controls.Add(install);
        AcceptButton = install;
        FormClosing += delegate(object sender, FormClosingEventArgs args) { if (busy) args.Cancel = true; };
    }

    private void AddLabel(string text, int x, int y, int width) {
        var label = new Label { Text = text };
        label.SetBounds(x, y, width, 30);
        Controls.Add(label);
    }
    private void AddButton(string text, int x, int y, int width, EventHandler click) {
        var button = new Button { Text = text };
        button.SetBounds(x, y, width, 35);
        button.Click += click;
        Controls.Add(button);
    }
    private async void Install(object sender, EventArgs args) {
        if (busy) return;
        busy = true;
        string parent = location.Text.Trim();
        string source = previous;
        bool openLauncher = launch.Checked;
        foreach (Control control in Controls) if (control != status) control.Enabled = false;
        status.Text = "インストールしています…";
        try {
            if (!Path.IsPathRooted(parent)) throw new IOException("インストール先を選んでください。");
            string destination = Path.Combine(Path.GetFullPath(parent), "PZLight-" + ReleaseUpdate.Current);
            if (!InstallLinks.Complete(destination))
                destination = await System.Threading.Tasks.Task.Run(() => Setup.Install(parent, source));
            InstallLinks.Activate(destination, source, InstallLinks.ProgramFolder);
            status.Text = "完了しました。スタートメニューから PZ Light を開けます。";
            if (openLauncher) System.Diagnostics.Process.Start(InstallLinks.Executable(destination));
            busy = false;
            MessageBox.Show(this, status.Text, "PZ Light");
            Close();
        } catch (Exception error) {
            status.Text = "インストールを完了できませんでした。";
            MessageBox.Show(this, error.Message, "PZ Light セットアップ");
        } finally {
            busy = false;
            foreach (Control control in Controls) control.Enabled = true;
        }
    }
}
