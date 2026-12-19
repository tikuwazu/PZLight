using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Security.Cryptography;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Forms;

internal static class ReleaseUpdate {
    private const string Api = "https://api.github.com/repos/tikuwazu/PZLight/releases/latest";
    private const string Download = "https://github.com/tikuwazu/PZLight/releases/download/";
    internal const string Current = "1.0.2";
    private const long Limit = 32L * 1024 * 1024;
    public sealed class Release {
        public string tag_name { get; set; }
        public Asset[] assets { get; set; }
    }
    public sealed class Asset {
        public string name { get; set; }
        public string digest { get; set; }
        public string browser_download_url { get; set; }
    }
    private static HttpWebResponse Open(string url) {
        ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
        var request = (HttpWebRequest)WebRequest.Create(url);
        request.UserAgent = "PZLight/" + Current;
        request.Timeout = 10000;
        request.ReadWriteTimeout = 15000;
        return (HttpWebResponse)request.GetResponse();
    }
    private static Release Latest() {
        using (var response = Open(Api))
        using (var reader = new StreamReader(response.GetResponseStream())) {
            return new JavaScriptSerializer().Deserialize<Release>(reader.ReadToEnd());
        }
    }
    internal static bool Newer(string tag) {
        return tag != null && Regex.IsMatch(tag, @"\Av\d{1,6}\.\d{1,6}\.\d{1,6}\z")
            && Version.Parse(tag.Substring(1)) > Version.Parse(Current);
    }
    private static string Install(Release release, string home) {
        string name = "PZLight-" + release.tag_name.Substring(1);
        string expected = Download + release.tag_name + "/" + name + ".zip";
        var asset = Array.Find(release.assets ?? new Asset[0], a => a != null && a.name == name + ".zip");
        if (asset == null || asset.browser_download_url != expected ||
            !Regex.IsMatch(asset.digest ?? "", @"\Asha256:[0-9a-fA-F]{64}\z"))
            throw new InvalidDataException("リリースのファイルまたは SHA-256 を確認できません。");
        string parent = Directory.GetParent(home.TrimEnd(Path.DirectorySeparatorChar)).FullName;
        string destination = Path.Combine(parent, name);
        string stage = Path.Combine(parent, ".PZLight-update-" + Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(stage);
        try {
            string zip = Path.Combine(stage, "release.zip");
            using (var response = Open(expected))
            using (var input = response.GetResponseStream())
            using (var output = File.Create(zip)) {
                byte[] buffer = new byte[65536];
                int read;
                while ((read = input.Read(buffer, 0, buffer.Length)) > 0) {
                    if (output.Length + read > Limit) throw new InvalidDataException("ZIP のサイズ上限を超えました。");
                    output.Write(buffer, 0, read);
                }
            }
            using (var sha = SHA256.Create())
            using (var file = File.OpenRead(zip)) {
                string actual = BitConverter.ToString(sha.ComputeHash(file)).Replace("-", "");
                if (!actual.Equals(asset.digest.Substring(7), StringComparison.OrdinalIgnoreCase))
                    throw new InvalidDataException("SHA-256 が一致しません。");
            }
            string files = Path.Combine(stage, "files");
            Extract(zip, files);
            InstallLinks.CopySettings(home, files);
            Directory.Move(files, destination);
            return destination;
        } finally {
            try { Directory.Delete(stage, true); } catch (IOException) {} catch (UnauthorizedAccessException) {}
        }
    }
    internal static void Extract(string zip, string files) {
        Directory.CreateDirectory(files);
        long size = 0;
        using (var archive = ZipFile.OpenRead(zip)) {
            foreach (var entry in archive.Entries) {
                switch (entry.FullName) {
                    case "PZLight.exe": case "Light.jar": case "PZKernels.dll":
                    case "VulkanDev/PZIsoVk.dll": case "README.md": break;
                    default: throw new InvalidDataException("配布対象外の ZIP エントリがあります。");
                }
                if (entry.Length > Limit - size) throw new InvalidDataException("展開のサイズ上限を超えました。");
                size += entry.Length;
                string target = Path.Combine(files, entry.FullName);
                Directory.CreateDirectory(Path.GetDirectoryName(target));
                entry.ExtractToFile(target);
            }
        }
        foreach (string file in new[] { "PZLight.exe", "Light.jar", "PZKernels.dll" })
            if (!File.Exists(Path.Combine(files, file))) throw new InvalidDataException("必要なファイルがありません。");
    }
    internal static async Task Check(Form owner, string home, bool manual,
                                     Action<string> status, Action<string> open) {
        bool installing = false;
        try {
            status("確認中…");
            Release release = await Task.Run(() => Latest());
            if (owner.IsDisposed) return;
            if (!Newer(release.tag_name)) {
                if (manual) MessageBox.Show(owner, "最新版です。", "PZ Light");
                return;
            }
            string parent = Directory.GetParent(home.TrimEnd(Path.DirectorySeparatorChar)).FullName;
            string dest = Path.Combine(parent, "PZLight-" + release.tag_name.Substring(1));
            bool alreadyInstalled = Directory.Exists(dest);
            if (alreadyInstalled && !manual) return;
            if (alreadyInstalled && !InstallLinks.Complete(dest))
                throw new IOException("新版のフォルダーに必要なファイルがありません。セットアップEXEを別の場所に導入してください。");
            if (!alreadyInstalled) {
                if (MessageBox.Show(owner, release.tag_name + " に更新しますか？\n設定を引き継ぎ、旧版も残します。",
                    "PZ Light 更新", MessageBoxButtons.YesNo, MessageBoxIcon.Question) != DialogResult.Yes) return;
                installing = true;
                status("更新中…");
                dest = await Task.Run(() => Install(release, home));
            }
            if (owner.IsDisposed) return;
            if (InstallLinks.Managed(home))
                InstallLinks.Activate(dest, home, InstallLinks.ProgramFolder);
            string prompt = alreadyInstalled ? "インストール済みの新版を開きますか？" : "更新が完了しました。新版のランチャーを開きますか？";
            if (MessageBox.Show(owner, prompt, "PZ Light 更新", MessageBoxButtons.YesNo) == DialogResult.Yes)
                open(dest);
        } catch (Exception ex) {
            if ((manual || installing) && !owner.IsDisposed)
                MessageBox.Show(owner, ex.Message, "PZ Light 更新エラー");
            else if (!owner.IsDisposed && ex is InvalidDataException)
                MessageBox.Show(owner, ex.Message, "PZ Light 更新エラー");
        }
    }
}
