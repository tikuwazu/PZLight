using System;
using System.Windows.Forms;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Text.RegularExpressions;
using Microsoft.Win32;
using System.Collections.Generic;

class Launcher : Form {
    static string home=AppDomain.CurrentDomain.BaseDirectory;
    static string jar=Path.Combine(home,"Light.jar"), log=Path.Combine(home,"session.log");
    TextBox path=new TextBox();
    static bool Valid(string g){return File.Exists(Path.Combine(g,"ProjectZomboid64.exe")) && File.Exists(Path.Combine(g,"projectzomboid.jar"));}
    static string FindGame(){
        var roots=new List<string>();
        string steam=Registry.GetValue(@"HKEY_CURRENT_USER\Software\Valve\Steam","SteamPath","") as string;
        if(!String.IsNullOrEmpty(steam)){
            roots.Add(steam);
            string file=Path.Combine(steam,@"steamapps\libraryfolders.vdf");
            if(File.Exists(file))foreach(Match m in Regex.Matches(File.ReadAllText(file),"\"path\"\\s+\"([^\"]+)\"")) roots.Add(m.Groups[1].Value.Replace(@"\\",@"\"));
        }
        foreach(string root in roots){
            string g=Path.Combine(root,@"steamapps\common\ProjectZomboid");
            if(Valid(g))return g;
        }
        return "";
    }
    static string diag=Path.Combine(home,"diagnostic.log"), prefs=Path.Combine(home,"launcher.ini");
    static string[] modes={"cpu","balanced","lite","baseline","normal"};
    static string[] titles={"ISO 優先","標準","軽量","計測のみ","通常起動"};
    static string[] keys={"ai","path","physics","light","jobs","base","vp","gc","load","iso","meter"};
    static string[] names={"ゾンビ集団","経路探索","車両配置・物理・衝突","照明","チャンク読み込み","Lua・共通処理","Viewpoint","文字列共有","起動・読込の短縮","ISO 描画","時間・FPS 計測"};
    static string VP(string g){return Path.GetFullPath(Path.Combine(g,@"..\..\workshop\content\108600\3809306528\mods\Viewpoint\42\media\java\client\Viewpoint.jar"));}
    static Color ink=Color.FromArgb(22,42,63),muted=Color.FromArgb(71,95,115),teal=Color.FromArgb(0,111,96),pale=Color.FromArgb(222,246,239),line=Color.FromArgb(202,216,226),warn=Color.FromArgb(165,73,10);
    static Font Face(float size,bool bold){return new Font("Yu Gothic UI",size,bold?FontStyle.Bold:FontStyle.Regular);}
    static Label LabelAt(Control c,string text,int x,int y,int w,int h,float size,Color color,bool bold=false){
        var l=new Label{Text=text,ForeColor=color,Font=Face(size,bold),TextAlign=ContentAlignment.MiddleLeft,UseMnemonic=false,AutoEllipsis=true};
        l.SetBounds(x,y,w,h);c.Controls.Add(l);return l;
    }
    Button Btn(Control c,string text,int x,int y,int w,int h,Action act,bool primary=false){
        var b=new Button{Text=text,FlatStyle=FlatStyle.Flat,BackColor=primary?teal:Color.White,ForeColor=primary?Color.White:ink,Font=Face(primary?12:10,true),UseVisualStyleBackColor=false};
        b.FlatAppearance.BorderColor=primary?teal:line;b.SetBounds(x,y,w,h);
        b.Click+=delegate{try{act();}catch(Exception e){ShowError(e.Message);}};
        c.Controls.Add(b);return b;
    }
    RadioButton[] cards=new RadioButton[5];
    CheckBox[] opts=new CheckBox[10];
    Panel setup=new Panel(),board=new Panel();
    Label head,sub,summary,detect,metric,engineLabel;
    Button launch,check;
    TextBox raw=new TextBox();
    FlowLayoutPanel rows=new FlowLayoutPanel();
    Form details;
    Timer timer=new Timer{Interval=750};
    Process child;
    string restartPath;
    DateTime started;
    string token,game,profile,lastText="",summaryText="";
    List<string> off=new List<string>();
    bool testing,startNext,hasVP;
    Stopwatch elapsed=new Stopwatch();
    int index{get{return Array.FindIndex(cards,b=>b!=null&&b.Checked);}}
    void SetState(string a,string b,Color color){
        head.Text=a;head.ForeColor=color;sub.Text=b;
    }
    string LaunchLabel(){return index==4?"通常起動":index==3?"計測のみで起動":titles[index]+" でゲームを起動";}
    void Lock(bool busy){
        setup.Enabled=!busy;launch.Enabled=check.Enabled=!busy;
        launch.BackColor=busy?pale:teal;launch.Text=busy?"確認中":LaunchLabel();
        if(!busy)check.Enabled=index!=4;
    }
    void ShowError(string msg){
        SetState("確認が必要です",msg,warn);
        if(child==null)Lock(false);
    }
    void SelectMode(){
        if(index<0||child!=null)return;
        foreach(var c in cards){
            c.FlatAppearance.BorderColor=c.Checked?teal:line;
            c.FlatAppearance.BorderSize=c.Checked?2:1;
            c.BackColor=c.Checked?pale:Color.White;c.ForeColor=c.Checked?teal:ink;
        }
        bool vp=opts[6].Checked;
        summary.Text=index==4?"軽量化と計測を行わず、ゲームだけを起動します。":
            index==3?"軽量化を行わず、比較用に FPS とゲーム更新回数を記録します。":
            !vp?"Viewpoint の変更はオフです。選択した ISO 描画・共通処理を使います。":
            index==0?"通常視点を優先。Viewpoint の画質・フレーム生成はそのままです。":
            index==1?"Viewpoint の内部解像度を最大 67% に、影を最大 1024 に抑えます。":
            "Viewpoint の内部解像度を最大 50% に抑え、影・雲・輪郭を簡略化します。";
        if(index<3&&(!opts[8].Checked||!opts[9].Checked))summary.Text+=(!opts[9].Checked?"  ISO 描画オフ":"")+(!opts[8].Checked?"  読込短縮オフ":"");
        launch.Text=LaunchLabel();
        check.Enabled=index!=4;
        for(int i=0;i<10;i++)opts[i].Enabled=index<3&&(i!=7||index==2);
        bool ok=Valid(path.Text.Trim());
        detect.Text=ok?"ゲームを検出":"未検出";detect.ForeColor=ok?teal:warn;
        if(ok&&StorageIssue()!="")ShowError(StorageIssue());
        else if(!ok)ShowError("「参照」から ProjectZomboid64.exe を選択してください。");
        else SetState("起動前",index==4?"通常起動では適用状態を確認しません。":"起動時に自動診断します。ワールド読み込み後もこの画面で状態を確認できます。",ink);
        if(engineLabel!=null)engineLabel.Text=index>=3?"":new[]{"自動","互換","高速 OpenGL","Vulkan 実験","Java のみ","Rust 経路 実験","独自 Vulkan"}[engine];
        metric.Text="";
        summaryText="現在の設定で診断または起動すると、ここに結果を表示します。";lastText="";FillDetails();
    }
    static string[] engines={"auto","compat","fast","zink","java","path","nativevk"};
    static int engine=0;
    static string Hash(string file){
        using(var sha=System.Security.Cryptography.SHA256.Create())
        using(var input=File.OpenRead(file))return BitConverter.ToString(sha.ComputeHash(input)).Replace("-","");
    }
    static bool MesaOK(string dir){
        string a=Path.Combine(dir,"opengl32.dll"),b=Path.Combine(dir,"libgallium_wgl.dll");
        return File.Exists(a)&&File.Exists(b)&&Hash(a)=="2AE2472A335B400BBC0D16B99981FEACB3A7653EB4ADD6F694AC0E6D6351BBB3"&&Hash(b)=="8F6A0670AAF73604EA0AD8241AF583A4EBC21D8A0C112102FAFE2BF7695EF6C4";
    }
    void Settings(){
        using(var f=new Form{Text="機能の選択",ClientSize=new Size(480,586),StartPosition=FormStartPosition.CenterParent,BackColor=Color.White,ForeColor=ink,Font=Font,FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,AutoScaleMode=AutoScaleMode.Dpi}){
            LabelAt(f,"軽量化する処理",22,12,430,36,14,ink,true);
            LabelAt(f,"不具合がある場合は、関連する項目を外して起動できます。",22,50,442,34,10,muted);
            CheckBox[] boxes=new CheckBox[10];
            for(int i=0;i<10;i++){
                var b=boxes[i]=new CheckBox{Text=names[i]+(i==7?"（軽量のみ）":""),Checked=opts[i].Checked,Enabled=opts[i].Enabled};
                b.SetBounds(24+i%2*222,96+i/2*44,215,35);f.Controls.Add(b);
            }
            LabelAt(f,"エンジン（ISO 優先で画質を維持）",22,312,440,32,10,ink,true);
            var menu=new ComboBox{DropDownStyle=ComboBoxStyle.DropDownList,Enabled=index<3};
            menu.Items.AddRange(new object[]{"自動  /  Rust + OpenGL","互換  /  Rust + 従来の転送","高速  /  OpenGL 転送の拡張（実験）","Vulkan  /  Zink（実験）","Java のみ  /  Rust を使わない","Rust 経路探索（実験）","独自 Vulkan  /  Viewpoint 連携（実験）"});
            menu.SetBounds(22,349,432,34);menu.SelectedIndex=engine;f.Controls.Add(menu);
            var hint=LabelAt(f,"",22,389,438,62,9,muted);
            var prepare=Btn(f,"展開済みの x64 フォルダーを選択",22,457,380,36,delegate{
                try{
                    string dst=Path.Combine(home,"zink");
                    if(!MesaOK(dst))using(var d=new FolderBrowserDialog()){
                        if(d.ShowDialog(f)!=DialogResult.OK)return;
                        if(!MesaOK(d.SelectedPath)){hint.Text="指定版の DLL と一致しません。";return;}
                        Directory.CreateDirectory(dst);
                        foreach(var name in new[]{"opengl32.dll","libgallium_wgl.dll"})File.Copy(Path.Combine(d.SelectedPath,name),Path.Combine(dst,name));
                    }
                    hint.Text="Zink のファイルを確認しました。GPU の動作は未確認です。";
                }catch(Exception ex){hint.Text=ex.Message;}
            });
            Action refresh=delegate{
                prepare.Enabled=menu.Enabled&&menu.SelectedIndex==3;
                hint.Text=!menu.Enabled?"計測のみ・通常起動ではエンジンを変更しません。":new[]{"車両ゾーンの事前計算、ISO 一括転送、個体距離の先行計算、チャンク先読みを使います。","描画転送の相性問題を切り分ける設定です。","描画転送、物理座標の一括変換、個体距離の先行計算を試します。異常時は互換に戻してください。","mesa3d-26.3.1-release-msvc.7z が必要です。Viewpoint を含む動作は未確認です。","Rust を読み込まず Java の軽量化を使います。","A* の探索ループを Rust へ移します。呼び出し負荷のため比較用です。","対応版 Viewpoint 必須。3 回の画像一致後に ISO を部分置換。チャンクの非同期読込にも対応。"}[menu.SelectedIndex];
            };
            menu.SelectedIndexChanged+=delegate{refresh();};refresh();
            Btn(f,"すべてオン",22,520,132,42,()=>{foreach(var b in boxes)if(b.Enabled)b.Checked=true;});
            Btn(f,"索引を削除",161,520,130,42,delegate{
                if(child!=null||Process.GetProcessesByName("ProjectZomboid64").Length!=0){MessageBox.Show(f,"ゲームの終了後にお試しください。");return;}
                try{
                    string idx=Path.Combine(home,"load-v17.idx");
                    string anim=Path.Combine(home,"anim-v20.idx");
                    if(!File.Exists(idx)&&!File.Exists(anim)){MessageBox.Show(f,"保存済みの索引はありません。");return;}
                    File.Delete(anim);File.Delete(idx);MessageBox.Show(f,"PZ Light の読み込み索引を削除しました。次の読み込み時に作成されます。");
                }catch(Exception ex){MessageBox.Show(f,ex.Message);}
            });
            Btn(f,"決定",302,520,154,42,()=>{engine=menu.SelectedIndex;for(int i=0;i<10;i++)opts[i].Checked=boxes[i].Checked;SelectMode();f.Close();},true);
            f.ShowDialog(this);
        }
    }
    public static string ModReport(TextReader reader){
        int vp=0,gt=0,music=0,shader=0,other=0;
        string line;
        while((line=reader.ReadLine())!=null){
            if(line.Contains("[Viewpoint]") && line.Contains("past the texture limits"))shader++;
            if(!line.Contains("Exception thrown")||!line.Contains("Lua((MOD:"))continue;
            if(line.Contains("MOD:Viewpoint)"))vp++;
            else if(line.Contains("MOD:Atrax的GT痛车)"))gt++;
            else if(line.Contains("MOD:New Music: Extended Edition"))music++;
            else other++;
        }
        return "直近の DebugLog で検出した記録（末尾最大 16 MiB）\n\n"+
            "Viewpoint の Lua 例外    "+vp+(vp>0?"    建築カーソルの動作を確認してください。":"")+
            "\nAtrax GT の Lua 例外    "+gt+(gt>0?"    車両のアイテム生成時に注意してください。":"")+
            "\nNew Music の Lua 例外    "+music+"\nその他の MOD の Lua 例外    "+other+
            "\nViewpoint のテクスチャ使用警告    "+shader+
            "\n\n件数だけでは原因や互換性は判定できません。MOD 設定は変更していません。";
    }
    void ModDetails(){
        try{
            FileInfo latest=null;
            foreach(var f in new DirectoryInfo(Path.Combine(UserDir,@"Zomboid\Logs")).EnumerateFiles("*_DebugLog.txt"))
                if(latest==null||f.LastWriteTimeUtc>latest.LastWriteTimeUtc)latest=f;
            if(latest==null){MessageBox.Show(details,"DebugLog が見つかりません。");return;}
            string report;
            using(var stream=new FileStream(latest.FullName,FileMode.Open,FileAccess.Read,FileShare.ReadWrite|FileShare.Delete)){
                stream.Position=Math.Max(0,stream.Length-16777216);
                using(var reader=new StreamReader(stream))report=ModReport(reader);
            }
            MessageBox.Show(details,report,latest.Name);
        }catch(Exception ex){MessageBox.Show(details,"ログを読み込めません。"+ex.Message);}
    }
    public sealed class ModCost {
        public string id,slowEvent;
        public long calls,vehicleReads,slow;
        public double total,peak;
    }
    public static List<ModCost> ReadMods(TextReader reader){
        var data=new Dictionary<string,ModCost>(StringComparer.Ordinal);
        var pattern=new Regex(@"^[^,]+,""((?:[^""]|"""")*)"",""((?:[^""]|"""")*)"",(\d+),([0-9.E+-]+),([0-9.E+-]+)(?:,[0-9]+,[0-9.E+-]+,([0-9]+),([0-9]+)(?:,.*)?)?$");
        var ci=System.Globalization.CultureInfo.InvariantCulture;
        var style=System.Globalization.NumberStyles.Float;
        string line;
        while((line=reader.ReadLine())!=null){
            if(line.Length>4096)continue;
            var m=pattern.Match(line);
            long n;double ms,peak;
            if(!m.Success||!long.TryParse(m.Groups[3].Value,out n)||
                !double.TryParse(m.Groups[4].Value,style,ci,out ms)||!double.TryParse(m.Groups[5].Value,style,ci,out peak))continue;
            string id=m.Groups[1].Value.Replace("\"\"","\"");
            ModCost c;
            if(!data.TryGetValue(id,out c)){c=new ModCost{id=id};data.Add(id,c);}
            c.calls+=n;c.total+=ms;
            long count;
            if(long.TryParse(m.Groups[6].Value,out count))c.vehicleReads+=count;
            if(long.TryParse(m.Groups[7].Value,out count))c.slow+=count;
            if(c.slowEvent==null||peak>c.peak){c.peak=peak;c.slowEvent=m.Groups[2].Value.Replace("\"\"","\"");}
        }
        var result=new List<ModCost>(data.Values);
        result.Sort((a,b)=>b.total.CompareTo(a.total));return result;
    }
    void ShowMods(string file){
        var dialog=new Form{Text="MOD 別の Lua イベント時間",ClientSize=new Size(800,490),StartPosition=FormStartPosition.CenterParent,Font=Font,AutoScaleMode=AutoScaleMode.Dpi};
        var table=new ListView{View=View.Details,Dock=DockStyle.Fill,FullRowSelect=true,GridLines=true};
        table.Columns.Add("登録元 ID",215);table.Columns.Add("呼出回数",95);
        table.Columns.Add("合計 ms",112);table.Columns.Add("最長 ms",100);table.Columns.Add("最長のイベント",200);table.Columns.Add("平均 μs",90);table.Columns.Add("車両一覧取得",120);table.Columns.Add("2ms 以上",100);
        var note=new Label{Dock=DockStyle.Top,Height=52,Text="集計中…",Padding=new Padding(6)};
        dialog.Controls.Add(table);dialog.Controls.Add(note);
        dialog.Shown+=async delegate{
            try{
                var items=await System.Threading.Tasks.Task.Run(delegate{
                    using(var stream=new FileStream(file,FileMode.Open,FileAccess.Read,FileShare.ReadWrite|FileShare.Delete))
                    using(var reader=new StreamReader(stream))return ReadMods(reader);
                });
                if(dialog.IsDisposed)return;
                table.BeginUpdate();
                foreach(var item in items)table.Items.Add(new ListViewItem(new[]{item.id,item.calls.ToString(),item.total.ToString("F2"),item.peak.ToString("F3"),item.slowEvent,(item.total*1000/Math.Max(1L,item.calls)).ToString("F2"),item.vehicleReads.ToString(),item.slow.ToString()}));
                table.EndUpdate();
                note.Text=items.Count==0?"計測中です。数秒後に開き直してください。":"今回の起動から集計時点までの累計です。再表示で更新します。\n入れ子のイベントや Java の処理・待ち時間を含みます。MOD 全体の負荷や FPS 低下率ではありません。";
            }catch(Exception){if(!dialog.IsDisposed)note.Text="計測結果を読み込めませんでした。";}
        };
        dialog.Show(details);
    }
    string RunFolder(){
        if(token!=null&&Regex.IsMatch(token,"^[a-f0-9]{32}$")){
            var d=Path.Combine(home,"runs",token);
            if(Directory.Exists(d))return d;
        }
        return home;
    }
    void ISOTest(){
        try{
            if(child==null||child.HasExited||testing||(profile!="cpu"&&profile!="baseline")||off.Contains("meter")||!File.Exists(Path.Combine(RunFolder(),"effects.csv"))){
                MessageBox.Show(this,"「ISO 優先」か「計測のみ」でワールドに入ってください。");return;
            }
            if(MessageBox.Show(this,"ISO 視点でフレーム生成をオフにしてありますか？\n\n「はい」で 5 秒後から 30 秒間計測します。ゲーム画面に戻り、同じ場所・倍率・操作で比較してください。視点と生成設定は自動判定されません。","ISO の比較計測",MessageBoxButtons.YesNo,MessageBoxIcon.Question)!=DialogResult.Yes)return;
            using(File.Open(Path.Combine(RunFolder(),"iso.request"),FileMode.CreateNew,FileAccess.Write)){}
            metric.Text="計測を予約しました。ゲーム画面に戻ってください。";
        }catch(Exception ex){MessageBox.Show(this,ex.Message);}
    }
    void Details(){
        if(details==null||details.IsDisposed){
            details=new Form{Text="今回の診断・適用状況",ClientSize=new Size(690,650),StartPosition=FormStartPosition.CenterParent,Font=Font,BackColor=Color.White,ForeColor=ink,AutoScaleMode=AutoScaleMode.Dpi};
            raw=new TextBox{Multiline=true,ReadOnly=true,ScrollBars=ScrollBars.Both,WordWrap=false,Dock=DockStyle.Fill,Font=new Font("Consolas",10),BackColor=Color.White};
            rows=new FlowLayoutPanel{Dock=DockStyle.Top,Height=340,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(10)};
            details.Controls.Add(raw);details.Controls.Add(rows);
            var open=Btn(details,"計測 CSV とログのフォルダーを開く",0,0,420,42,()=>Process.Start(new ProcessStartInfo(RunFolder()){UseShellExecute=true}));
            Btn(details,"最適化の実行記録を開く",0,0,420,38,delegate{
                string report=Path.Combine(RunFolder(),"report.txt");
                if(!File.Exists(report)){MessageBox.Show(details,"今回の記録はまだありません。過去の記録は runs 内にあります。");return;}
                Process.Start(new ProcessStartInfo(report){UseShellExecute=true});
            }).Dock=DockStyle.Bottom;
            open.Dock=DockStyle.Bottom;
            Btn(details,"MOD イベントの計測結果を開く",0,0,420,38,delegate{
                string file=Path.Combine(RunFolder(),"mods-"+profile+".csv");
                if(!File.Exists(file)||File.GetLastWriteTime(file)<started){
                    MessageBox.Show(details,"今回の計測結果はまだありません。Lua・共通処理を有効にしてワールドに入ると約5秒ごとに集計します。");return;
                }
                ShowMods(file);
            }).Dock=DockStyle.Bottom;
            Btn(details,"ISO 30秒の比較結果を開く",0,0,420,38,delegate{
                string file=Path.Combine(home,"ISO-30s.csv");
                if(!File.Exists(file)){MessageBox.Show(details,"ISO 30秒計測が完了すると記録されます。");return;}
                var text=new System.Text.StringBuilder("時刻                     モード       表示FPS   1% Low   最長ms    超過回数    更新Hz\r\n");
                foreach(string line in Read(file).Split('\n')){
                    string[] a=line.Split(',');
                    if(a.Length!=17||a[0]=="time"||a[0].Length<19)continue;
                    text.AppendFormat("{0}   {1,-10} {2,8} {3,8} {4,9} {5,8} {6,10}\r\n",a[0].Substring(0,19),a[2],a[5],a[6],a[8],a[9],a[11]);
                }
                var dialog=new Form{Text="ISO 30秒   baseline は計測のみ、cpu は ISO 優先。同じ条件の行を比較してください",ClientSize=new Size(860,380),StartPosition=FormStartPosition.CenterParent};
                dialog.Controls.Add(new TextBox{ReadOnly=true,Multiline=true,WordWrap=false,ScrollBars=ScrollBars.Both,Dock=DockStyle.Fill,Font=new Font("Consolas",11),Text=text.ToString()});
                dialog.Show(details);
            }).Dock=DockStyle.Bottom;
            Btn(details,"直近の MOD エラーを確認",0,0,420,38,ModDetails).Dock=DockStyle.Bottom;
        }
        FillDetails();if(!details.Visible)details.Show(this);details.BringToFront();
    }
    void FillDetails(){
        if(details==null||details.IsDisposed)return;
        rows.SuspendLayout();
        while(rows.Controls.Count>0)rows.Controls[0].Dispose();
        foreach(string s in summaryText.Split('\n'))if(s.Length>0)LabelAt(rows,s,0,0,610,24,10,ink);
        raw.Text=lastText;rows.ResumeLayout();
    }
    static string DefaultCache(){return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),"Zomboid");}
    static string FullDisk(string folder){
        try{
            string root=Path.GetPathRoot(Path.GetFullPath(folder));
            if(new DriveInfo(root).AvailableFreeSpace==0)return root;
        }catch(Exception){}
        return "";
    }
    static string StorageIssue(){
        string disk=FullDisk(DefaultCache());
        if(disk!="")return disk+" の空き容量がありません。セーブのために空き容量を確保してください。";
        disk=FullDisk(Path.GetTempPath());
        if(disk!="")return disk+" の一時ファイルを展開する空き容量がありません。";
        return "";
    }
    static void Validate(string g,string mode){
        if(!Valid(g))throw new Exception("「参照」で ProjectZomboid64.exe を選んでください。");
        if(Process.GetProcessesByName("ProjectZomboid64").Length!=0)throw new Exception("ゲームが起動中です。終了してからやり直してください。");
        if(mode=="normal")return;
        if(FullDisk(home)!="")throw new Exception("ランチャーの保存先に空き容量がありません。別のドライブに展開してください。");
        if(!File.Exists(jar))throw new Exception("Light.jar がありません。ZIP 全体を展開してください。");
        if(!File.Exists(Path.Combine(g,@"jre64\bin\java.exe"))||!Regex.IsMatch(File.ReadAllText(Path.Combine(g,@"jre64\release")),"(?m)^JAVA_VERSION=\"25[.\"]"))throw new Exception("同梱の Java 25 が必要です。通常起動は利用できます。");
        if((Environment.GetEnvironmentVariable("JAVA_TOOL_OPTIONS")??"").IndexOf("Light.jar",StringComparison.OrdinalIgnoreCase)>=0)throw new Exception("Light.jar がすでに起動オプションにあります。重複を確認してください。");
    }
    static Process Run(string g,string mode,List<string> disabled,string id,bool test){
        Validate(g,mode);
        var p=new ProcessStartInfo(Path.Combine(g,"ProjectZomboid64.exe")){UseShellExecute=false,WorkingDirectory=g};
        if(mode!="normal"){
            if(test){
                p.FileName=Path.Combine(g,@"jre64\bin\java.exe");
                p.Arguments="-Xverify:all -cp \""+jar+";"+Path.Combine(g,"projectzomboid.jar")+";"+VP(g)+"\" pzlight.Check";
                p.CreateNoWindow=true;
            }
            var env=p.EnvironmentVariables;
            env["Path"]=Path.Combine(g,@"jre64\bin")+";"+Path.Combine(g,@"jre64\bin\server")+";"+g+";"+env["Path"];
            string prev=env["JAVA_TOOL_OPTIONS"]??"";
            env["JAVA_TOOL_OPTIONS"]=prev+" \"-javaagent:"+jar+"="+(test?"test":mode)+"\"";
            env["PZLIGHT_DISABLE"]=String.Join(",",disabled);
            string backend=mode=="baseline"?"java":engines[engine];
            if(backend=="nativevk"&&(mode!="cpu"||disabled.Contains("iso")||disabled.Contains("vp")||disabled.Contains("meter")||!File.Exists(VP(g))))
                throw new Exception("独自 Vulkan は ISO 優先・ISO 描画・Viewpoint・計測が必要です。");
            if(backend=="zink"){
                if(disabled.Contains("iso"))throw new Exception("Vulkan には ISO 描画をオンにしてください。");
                if(!MesaOK(Path.Combine(home,"zink")))throw new Exception("「機能の選択」で Zink を取り込んでください。");
                if(!File.Exists(Path.Combine(Environment.SystemDirectory,"vulkan-1.dll")))throw new Exception("Vulkan ランタイムがありません。互換を選んでください。");
                if(!test)env["GALLIUM_DRIVER"]="zink";
            }
            env["PZLIGHT_BACKEND"]=backend;
            env["PZLIGHT_PROFILE"]=mode;env["PZLIGHT_SESSION"]=id;
            if(mode=="lite"&&!disabled.Contains("gc")&&!prev.Contains("UseStringDeduplication")&&!File.ReadAllText(Path.Combine(g,"ProjectZomboid64.json")).Contains("UseStringDeduplication"))
                env["JAVA_TOOL_OPTIONS"]+=" -XX:+UseStringDeduplication";
            File.WriteAllText(test?diag:log,"");
        }
        return Process.Start(p);
    }

    class Result{
        public int total,done,failed;
        public bool valid,finished,gcFail;
        public string desc="",first="";
        public Result(string text,string id,string mode,int pid,bool vp,bool gc,bool test){
            var lines=text.Replace("\r","").Split('\n');
            valid=Array.IndexOf(lines,"session "+id+" "+mode+" "+pid)>=0;
            if(!valid)return;
            finished=Array.IndexOf(lines,"Offline check complete. No game or graphics initialized.")>=0;
            var ok=new HashSet<string>();var bad=new HashSet<string>();
            foreach(string s in lines){
                var p=s.Split(' ');if(p.Length<2)continue;
                if(p[0]=="applied")ok.Add(p[1]);
                if(p[0]=="skip"||p[0]=="unavailable")bad.Add(p[1]);
            }
            for(int i=0;i<keys.Length;i++){
                int n=0,a=0,b=0;
                foreach(string s in lines)if(s.StartsWith("target "+keys[i]+" ")){
                    var name=s.Split(' ')[2];
                    if(keys[i]=="vp"&&!vp&&!ok.Contains(name)&&!bad.Contains(name))continue;
                    if(keys[i]=="vp"&&!vp&&test)continue;
                    n++;
                    if(bad.Contains(name)){b++;if(first=="")first=names[i];}
                    else if(ok.Contains(name))a++;
                }
                if(n>0)desc+=names[i]+"    "+a+" / "+n+(b>0?"    適用不可 "+b:a<n?(test?"    未確認":"    読み込み待ち"):(test?"    診断 OK":"    変換済み"))+"\n";
                else if(keys[i]=="vp"&&!vp)desc+="Viewpoint    標準の場所に見つかりません\n";
                total+=n;done+=a;failed+=b;
            }
            if(gc){gcFail=!text.Contains("StringDeduplication flag true");desc+="文字列共有    "+(gcFail?"有効化を確認できません":"起動オプションあり")+"\n";}
            if(!test&&mode=="lite"&&text.Contains("target vp "))desc+="雲    "+(text.Contains("shader cloud")?"変更済み":"未確認")+"      輪郭    "+(text.Contains("shader ink")?"変更済み":"未確認")+"\n";
        }
        public bool Passed{get{return valid&&finished&&total>0&&done==total&&failed==0&&!gcFail;}}
    }
    internal static int Dependency(string active,string raw,string hash){
        if(!Regex.IsMatch(active,@"(?im)^\s*mod\s*=\s*\\?pz_mmd\s*(?:,|$)"))return 0;
        if(String.IsNullOrEmpty(hash))return -2;
        if(!Regex.IsMatch(active,@"(?im)^\s*mod\s*=\s*\\?Viewpoint\s*(?:,|$)"))return -3;
        if(String.IsNullOrWhiteSpace(raw))return 1;
        object ver,list;
        var root=new System.Web.Script.Serialization.JavaScriptSerializer().DeserializeObject(raw) as Dictionary<string,object>;
        if(root==null||!root.TryGetValue("formatVersion",out ver)||Convert.ToString(ver)!="2"||
            !root.TryGetValue("mods",out list)||!(list is object[]))return 0;
        int result=1;
        foreach(object entry in (object[])list){
            var item=entry as Dictionary<string,object>;
            object id,workshop,digest,decision;
            if(item!=null&&item.TryGetValue("id",out id)&&"Viewpoint".Equals(id)&&
               item.TryGetValue("workshop_id",out workshop)&&Convert.ToString(workshop)=="3809306528"&&
               item.TryGetValue("jar_hash",out digest)&&String.Equals(digest as string,hash,StringComparison.OrdinalIgnoreCase)&&
               item.TryGetValue("decision",out decision)&&decision is bool){
                if(!(bool)decision)return -1;
                result=2;
            }
        }
        return result;
    }
    static string UserDir=Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
    static int CurrentDependency(string g){
        try{
            string active=Read(Path.Combine(UserDir,@"Zomboid\mods\default.txt"));
            string approvals=Read(Path.Combine(UserDir,@".zombie_buddy\mod_approvals.json"));
            return Dependency(active,approvals,File.Exists(VP(g))?Hash(VP(g)):"");
        }catch(Exception){return 0;}
    }
    internal static string ViewFailure(string s){
        if(!s.Contains("NoClassDefFoundError: viewpoint/core/View")||!s.Contains("InventoryAvatar.queue"))return "";
        if(s.Contains("Blocking Java mod by stored denial: Viewpoint ("))
            return "ZombieBuddy が Viewpoint を拒否したため PZ_MMD が停止しました。";
        return "PZ_MMD が Viewpoint を読み込めず停止しました。Java MOD の状態を確認してください。";
    }
    string CurrentFailure(){
        try{
            string p=Path.Combine(UserDir,@"Zomboid\console.txt");
            if(File.GetLastWriteTime(p)<started)return "";
            using(var f=new FileStream(p,FileMode.Open,FileAccess.Read,FileShare.ReadWrite|FileShare.Delete)){
                f.Position=Math.Max(0,f.Length-4194304);
                using(var reader=new StreamReader(f))return ViewFailure(reader.ReadToEnd());
            }
        }catch(Exception){return "";}
    }
    int dependency;
    void Begin(bool play){
        if(child!=null)return;
        game=path.Text.Trim();profile=modes[index];Validate(game,profile);
        if(play&&StorageIssue()!="")throw new Exception(StorageIssue());
        if(play&&Process.GetProcessesByName("steam").Length==0)throw new Exception("Steam を起動してからもう一度お試しください。");
        off.Clear();for(int i=0;i<10;i++)if(!opts[i].Checked)off.Add(keys[i]);
        hasVP=File.Exists(VP(game));
        dependency=CurrentDependency(game);
        if(dependency<0){
            string reason=dependency==-1?"現行の Viewpoint に ZombieBuddy の拒否記録があります。":dependency==-2?"標準の場所に Viewpoint.jar がありません。":"有効な MOD 一覧に Viewpoint がありません。";
            SetState("PZ_MMD の依存関係を確認",reason,warn);
            if(!play||MessageBox.Show(this,reason+"\nPZ_MMD が Viewpoint を参照すると起動中に停止する可能性があります。\n設定を変更せずに起動しますか？","起動前の確認",MessageBoxButtons.YesNo,MessageBoxIcon.Warning,MessageBoxDefaultButton.Button2)!=DialogResult.Yes)return;
        }
        if(index<3&&Array.TrueForAll(new[]{"ai","path","physics","light","jobs","base","load","iso"},off.Contains)&&(!hasVP||off.Contains("vp")))throw new Exception("「機能の選択」で軽量化する処理を選んでください。");
        try{File.WriteAllLines(prefs,new[]{game,profile,String.Join(",",off),engines[engine]});}
        catch(UnauthorizedAccessException){if(profile!="normal")throw new Exception("書き込みできる場所に ZIP 全体を展開してください。");}
        startNext=play;Lock(true);StartProcess(profile!="normal");
    }
    void StartProcess(bool test){
        launch.Text=test?"起動前の診断中":"ゲーム起動中";testing=test;token=Guid.NewGuid().ToString("N");metric.Text="";
        lastText="";summaryText=test?"診断中":"起動中";FillDetails();
        started=DateTime.Now;child=Run(game,profile,off,token,test);
        elapsed.Restart();timer.Start();
        if(!test){
            try{File.WriteAllText(Path.Combine(home,"launch.id"),child.Id+"|"+child.StartTime.ToUniversalTime().Ticks+"|"+profile+"|"+token);}
            catch(Exception){}
        }
        SetState(test?"起動前の診断中":profile=="normal"?"通常起動中":"ゲームを起動中",test?"選択した設定でファイルと互換性を確認しています。":profile=="normal"?"軽量化はオフです。":"今回起動したゲームからの応答を待っています。",ink);
    }
    void Release(){
        timer.Stop();child.Dispose();child=null;Lock(false);
    }
    static string ReadTail(string file){
        try{
            using(var stream=new FileStream(file,FileMode.Open,FileAccess.Read,FileShare.ReadWrite|FileShare.Delete,1024)){
                stream.Position=Math.Max(0,stream.Length-1024);
                using(var reader=new StreamReader(stream)){
                    var text=reader.ReadToEnd();
                    int end=text.LastIndexOf('\n');
                    return end<0?"":text.Substring(0,end);
                }
            }
        }catch(IOException){return "";}catch(UnauthorizedAccessException){return "";}
    }
    static string Read(string file){
        try{using(var s=new FileStream(file,FileMode.Open,FileAccess.Read,FileShare.ReadWrite|FileShare.Delete))
        using(var r=new StreamReader(s))return r.ReadToEnd();}catch(IOException){return "";}
    }
    static string Duration(string text,string key){
        var m=Regex.Matches(text,@"\b"+key+@"=(\d+)");
        return m.Count==0?"－":(Double.Parse(m[m.Count-1].Groups[1].Value)/1000).ToString("F1")+" 秒";
    }
    void Poll(){
        if(child==null)return;
        bool end=child.HasExited;
        if(end&&!testing){
            var problem=CurrentFailure();
            if(problem!=""){
                Release();SetState("Viewpoint の読み込みに失敗",problem,warn);
                summaryText=problem+"\n"+summaryText;FillDetails();return;
            }
        }
        if(profile=="normal"){if(end){Release();SetState("ゲーム終了","通常起動のため、軽量化は行っていません。",ink);}else SetState("通常起動中","軽量化はオフです。",ink);return;}
        if(testing&&!end){
            if(elapsed.Elapsed.TotalSeconds>30)SetState("診断に時間がかかっています","診断が完了するまで自動起動を保留しています。",warn);
            return;
        }
        string text=Read(testing?diag:log);
        var result=new Result(text,token,profile,child.Id,hasVP,profile=="lite"&&!off.Contains("gc"),testing);
        if(result.valid&&text!=lastText){lastText=text;summaryText=(testing?"事前診断（ゲーム内の適用は起動後に確認）":"ゲーム内の変換結果")+"   /   "+titles[index]+"\n"+result.desc;
            if(text.Contains("backend Java fallback"))summaryText+="Rust を使用できず Java に戻りました。ログを確認してください。\n";
            else if(text.Contains("backend Rust"))summaryText+="Rust 読込済み    "+(text.Contains("Rust AVX2")?"AVX2":"汎用")+"\n";
            if(text.Contains("ISO Vulkan ABI ready"))summaryText+=text.Contains("ISO Vulkan fallback")?"独自 Vulkan は停止。OpenGL を使用\n":text.Contains("ISO Vulkan presented")?"独自 Vulkan から転送命令を実行済み\n":text.Contains("ISO Vulkan 3 matching")?"3 回一致。画面反映待ち\n":"独自 Vulkan 読込済み。描画は未確認\n";
            if(text.Contains("Rust world positions active"))summaryText+="物理座標の一括変換を確認済み\n";
            if(text.Contains("chunk verified snapshot consumed"))summaryText+="検証済みの非同期チャンクを使用済み\n";
            if(text.Contains("chunk read-ahead active"))summaryText+="チャンク先読みを確認済み\n";
            if(text.Contains("Rust A* adapter ready"))summaryText+="Rust 経路探索の準備完了\n";
            if(text.Contains("ISO bulk indices active"))summaryText+="ISO の標準パターンの一括転送を確認済み\n";
            if(text.Contains("Rust ISO indices active"))summaryText+="ISO のインデックス一括転送を確認済み\n";
            if(text.Contains("GL range active"))summaryText+="OpenGL の転送拡張を確認済み\n";
            if(text.Contains("Zink=true"))summaryText+="Zink 描画を確認済み\n";
            if(!testing){
                if(text.Contains("ISO batch active"))summaryText+="ISO の頂点転送を確認済み\n";
                int pos=text.LastIndexOf("load worldStart=",StringComparison.Ordinal);
                string recent=pos<0?"":text.Substring(pos);
                summaryText+="メニューまで "+Duration(text,"menuMs")+"    開始待ちまで "+Duration(recent,"readyMs")+"    開始処理 "+Duration(recent,"enterMs")+"\n";
            }
            FillDetails();}
        if(testing){
            bool pass=child.ExitCode==0&&result.Passed;
            Release();
            if(!pass){
                ShowError(!result.valid?"診断を開始できませんでした。ZIP 全体を再展開し、Java とパスを確認してください。":
                    result.gcFail?"文字列共有を有効にできません。「機能の選択」でオフにして再診断してください。":
                    (result.first==""?"一部の処理":result.first)+" が未対応です。詳細を確認し、該当機能を外して再診断してください。");
                return;
            }
            if(engine==6&&profile!="baseline"&&!text.Contains("ISO Vulkan pack verified")){ShowError("独自 Vulkan の DLL または Viewpoint が未対応です。自動を選択してください。");return;}
            if(engine==3&&profile!="baseline"&&text.Contains("backend Java fallback")){ShowError("Vulkan の準備ができません。互換を選ぶか、詳細を確認してください。");return;}
            if(startNext){Lock(true);StartProcess(false);}
            else if(dependency==1)SetState("Java MOD の確認が必要です","現行の Viewpoint は未決定です。次回起動時の ZombieBuddy の表示を確認してください。",warn);
            else if(text.Contains("backend Java fallback"))SetState("Java のみで利用可能","Rust を読み込めません。DLL とログを確認してください。",warn);
            else SetState("診断 OK    "+result.done+" / "+result.total,"事前確認が完了しました。実際の適用はゲームの起動後に確認します。"+(!hasVP?"  Viewpoint 未検出":""),teal);
            return;
        }
        if(result.valid){
            bool measure=profile=="baseline";
            bool partial=result.failed>0||result.gcFail||text.Contains("backend Java fallback")||text.Contains("ISO Vulkan fallback");
            string count=result.done+" / "+result.total;
            bool complete=result.total>0&&result.done==result.total&&!partial;
            string title=(end?"終了時   ":"")+(partial?"一部適用不可   ":measure?"計測のみ   ":complete?"軽量化を適用   ":end?"一部未確認   ":"適用確認中   ")+count;
            string msg=result.gcFail?"文字列共有の有効化を確認できません。":partial?result.first+" で未適用があります。詳細を確認してください。":
                measure?"軽量化はオフです。描画とゲーム更新を計測します。":
                !complete?(end?"読み込まれなかった処理があります。詳細を確認してください。":"ワールドの読み込みに合わせて反映されます。"):"対象クラスの変換を確認しました。";
            if(text.Contains("backend Java fallback"))msg="Rust を使用できず Java に戻りました。詳細を確認してください。";
            if(text.Contains("ISO Vulkan fallback"))msg="独自 Vulkan を停止し OpenGL に戻しました。詳細を確認してください。";
            else if(text.Contains("ISO Vulkan ABI ready")&&!text.Contains("ISO Vulkan presented")&&complete)msg="独自 Vulkan は読込済みです。対象の描画転送は未確認です。";
            if(!hasVP&&!measure&&!off.Contains("vp"))msg+="  Viewpoint 未検出";
            if(profile=="lite"&&hasVP&&!off.Contains("vp"))msg+=text.Contains("shader cloud")&&text.Contains("shader ink")?"  雲・輪郭を変更済み":"  雲・輪郭の変更は未確認";
            SetState(title,msg,partial?warn:complete?teal:ink);
            var csv=ReadTail(Path.Combine(RunFolder(),"swaps-"+profile+".csv")).TrimEnd().Split('\n');
            if(csv.Length>1){
                var p=csv[csv.Length-1].Split(',');
                DateTime stamp;
                if(p.Length==9&&DateTime.TryParse(p[0],out stamp)&&stamp>=started)
                {
                    string line="表示（生成含む） "+p[2]+" FPS    1% Low "+p[8].Trim();
                    var updates=ReadTail(Path.Combine(RunFolder(),"updates-"+profile+".csv")).TrimEnd().Split('\n');
                    var u=updates[updates.Length-1].Split(',');
                    DateTime sample;
                    if(u.Length==6&&DateTime.TryParse(u[0],out sample)&&sample>=started&&Math.Abs((stamp-sample).TotalSeconds)<15)
                        line+="    更新 16.67 ms 以内 "+u[3]+"%    最長 "+u[4]+" ms";
                    string status=Path.Combine(RunFolder(),"status.txt");
                    string info=ReadTail(status).Trim();
                    metric.Text=info.Length>0&&File.GetLastWriteTime(status)>=started&&(DateTime.Now-File.GetLastWriteTime(status)).TotalSeconds<36?info:line;
                }
            }
        }else if(end||(DateTime.Now-started).TotalSeconds>15)ShowError("ゲーム側の応答を確認できません。軽量化の適用は未確認です。");
        if(end){
            int code=0;try{code=child.ExitCode;}catch(InvalidOperationException){} Release();
            if(code!=0)ShowError(StorageIssue()!=""?StorageIssue():"ゲームが終了しました（終了コード "+code+"）。詳細を確認してください。");
        }
    }

    void ResumeSession(){
        var running=Process.GetProcessesByName("ProjectZomboid64");
        if(running.Length==0)return;
        string note="起動中のゲームを照合できません。終了後にこのランチャーから起動してください。";
        try{
            var receipt=Read(Path.Combine(home,"launch.id")).TrimEnd().Split('|');
            if(receipt.Length==4&&receipt[2]==modes[index]&&Regex.IsMatch(receipt[3],"^[a-f0-9]{32}$")){
                foreach(var p in running){
                    if(p.Id.ToString()!=receipt[0]||p.StartTime.ToUniversalTime().Ticks.ToString()!=receipt[1])continue;
                    game=path.Text.Trim();profile=receipt[2];token=receipt[3];
                    started=p.StartTime;hasVP=File.Exists(VP(game));
                    for(int i=0;i<10;i++)if(!opts[i].Checked)off.Add(keys[i]);
                    child=p;Lock(true);launch.Text="ゲーム起動中";elapsed.Restart();timer.Start();
                    SetState("起動中のゲームに再接続",profile=="normal"?"通常起動です。軽量化はオフです。":"前回の起動情報を確認しています。",ink);
                    return;
                }
            }
        }catch(Exception){}
        ShowError(note);
    }

    Launcher(){
        Text="PZ Light 1.0.2   |   Project Zomboid";Font=Face(10,false);BackColor=Color.FromArgb(243,247,250);ForeColor=ink;
        AutoScaleMode=AutoScaleMode.Dpi;ClientSize=new Size(738,600);StartPosition=FormStartPosition.CenterScreen;FormBorderStyle=FormBorderStyle.FixedSingle;MaximizeBox=false;
        var top=new Panel{BackColor=ink};top.SetBounds(0,0,738,68);Controls.Add(top);
        LabelAt(top,"PZ Light",24,7,145,50,21,Color.White,true);
        LabelAt(top,"1.0.2",165,12,84,44,11,Color.Aquamarine,true);
        LabelAt(top,"Project Zomboid    /    Windows 64 bit",410,12,310,44,10,Color.White).TextAlign=ContentAlignment.MiddleRight;
        setup.SetBounds(0,68,738,306);Controls.Add(setup);
        LabelAt(setup,"ゲームの場所",24,10,205,32,11,ink,true);
        detect=LabelAt(setup,"",520,10,194,32,10,teal,true);detect.TextAlign=ContentAlignment.MiddleRight;
        path.SetBounds(24,48,586,32);path.ReadOnly=true;path.BackColor=Color.White;path.BorderStyle=BorderStyle.FixedSingle;path.Font=Face(11,false);setup.Controls.Add(path);
        Btn(setup,"参照",620,45,94,35,delegate{using(var d=new OpenFileDialog{Filter="Project Zomboid|ProjectZomboid64.exe"})if(d.ShowDialog()==DialogResult.OK){path.Text=Path.GetDirectoryName(d.FileName);SelectMode();}});
        LabelAt(setup,"起動モード",24,94,228,34,11,ink,true);
        engineLabel=LabelAt(setup,"",310,93,202,34,10,teal,true);engineLabel.TextAlign=ContentAlignment.MiddleRight;
        Btn(setup,"機能の選択",528,92,186,35,Settings);
        string[] hints={"画質を維持","最大 67%","最大 50%","比較用","変更なし"};
        for(int i=0;i<5;i++){
            var c=cards[i]=new RadioButton{Appearance=Appearance.Button,Text=titles[i]+"\n"+hints[i],TextAlign=ContentAlignment.MiddleCenter,FlatStyle=FlatStyle.Flat,Font=Face(11,true),UseVisualStyleBackColor=false};
            c.SetBounds(24+i*140,138,130,75);c.FlatAppearance.CheckedBackColor=pale;
            c.CheckedChanged+=delegate{if(c.Checked)SelectMode();};setup.Controls.Add(c);
        }
        summary=LabelAt(setup,"",24,219,690,36,10,muted);
        LabelAt(setup,"診断・適用状況",24,265,320,34,11,ink,true);
        board.SetBounds(24,373,690,125);board.BackColor=Color.White;Controls.Add(board);
        head=LabelAt(board,"",16,8,375,36,13,ink,true);
        sub=LabelAt(board,"",16,45,659,39,10,muted);
        metric=LabelAt(board,"",16,84,650,30,10,teal,true);
        Btn(board,"ISO 30秒計測",398,10,138,34,ISOTest);
        Btn(board,"詳細・ログ",546,10,128,34,Details);
        check=Btn(this,"診断だけ実行",24,522,191,54,()=>Begin(false));
        launch=Btn(this,"",230,522,484,54,()=>Begin(true),true);
        for(int i=0;i<10;i++)opts[i]=new CheckBox{Checked=true};
        int sel=0;path.Text=FindGame();
        if(File.Exists(prefs)){
            var a=File.ReadAllLines(prefs);
            if(a.Length>=3){
                if(a.Length>=4)engine=Math.Max(0,Array.IndexOf(engines,a[3]));
                if(Valid(a[0]))path.Text=a[0];
                sel=Math.Max(0,Array.IndexOf(modes,a[1]));
                for(int i=0;i<10;i++)opts[i].Checked=Array.IndexOf(a[2].Split(','),keys[i])<0;
            }
        }
        cards[sel].Checked=true;
        ResumeSession();
        var update = Btn(setup,"更新を確認",546,263,168,35,()=>{});
        Func<bool, System.Threading.Tasks.Task> checkUpdate = async manual => {
            if (!update.Enabled) return;
            update.Enabled = false;
            try { await ReleaseUpdate.Check(this, home, manual, text => { if (!update.IsDisposed) update.Text = text; }, OpenUpdatedLauncher); }
            finally { if (!update.IsDisposed) { update.Enabled = true; update.Text = "更新を確認"; } }
        };
        update.Click += async delegate { await checkUpdate(true); };
        Shown += async delegate { await checkUpdate(false); };
        timer.Tick+=delegate{try{Poll();}catch(Exception e){ShowError(e.Message);}};
    }
    void OpenUpdatedLauncher(string directory) {
        if (child != null && !child.HasExited) {
            MessageBox.Show(this, "ゲーム終了後に旧ランチャーを閉じ、新版を開いてください。\n" + directory, "PZ Light 更新");
            return;
        }
        restartPath = InstallLinks.Executable(directory);
        Close();
    }
    [STAThread] static int Main(string[] args){
        try{
            bool first;
            string restart = null;
            using(var mutex=new System.Threading.Mutex(true,@"Local\PZLight05Launcher",out first)){
                if(!first){if(args.Length==0)MessageBox.Show("PZ Light はすでに起動しています。");return 2;}
                if(args.Length>0&&args[0]=="/check"){
                    string mode=args.Length>1?args[1]:"lite",id=Guid.NewGuid().ToString("N"),g=FindGame();
                    if(Array.IndexOf(modes,mode)<0||mode=="normal")return 2;
                    using(var p=Run(g,mode,new List<string>(),id,true)){
                        if(!p.WaitForExit(30000)||p.ExitCode!=0)return 1;
                        if(CurrentDependency(g)<0)return 3;
                        return new Result(Read(diag),id,mode,p.Id,File.Exists(VP(g)),mode=="lite",true).Passed?0:1;
                    }
                }
                Application.EnableVisualStyles();
                using (var launcher = new Launcher()) {
                    Application.Run(launcher);
                    restart = launcher.restartPath;
                }
            }
            if (restart != null) Process.Start(restart);
            return 0;
        }catch(Exception e){if(args.Length==0)MessageBox.Show(e.Message);return 1;}
    }
}
