# PZ Light

Project Zomboid 向けの Windows x64 ランチャーと最適化エージェントです。対応するゲームビルドのクラスだけに最適化を適用します。実際の FPS と MOD 互換性は環境に依存します。

[Releases](https://github.com/tikuwazu/PZLight/releases) から PZLight-Setup の EXE を起動してインストールしてください。インストール先の PZLight.exe がランチャーです。ゲームと MOD は Steam から別途入手してください。

起動時に GitHub の最新リリースを確認します。新版を承認すると SHA-256 検証後に隣のフォルダーへ展開します。ランチャー設定を引き継ぎ、以前のフォルダーから旧版を再起動できます。設定を変更せず新版のフォルダーから実行できます。

ソースは src にあります。ビルドには対象ゲームをインストールした Windows、JDK、Rust のツールチェーンが必要です。配布 ZIP の許可ファイル一覧は updater の Extract を参照してください。タグと ZIP 名は v2.4.2、PZLight-2.4.2.zip の形式です。

