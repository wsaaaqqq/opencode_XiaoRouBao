<div align="center">

<img src="assets/icon.png" width="96" alt="XiaoRouBao">

# XiaoRouBao（小肉包）

**OpenCode をポケットに入れる Android ネイティブクライアント**

[简体中文](README.md) | [English](README.en.md) | [繁體中文](README.zh-TW.md) | [**日本語**](README.ja.md) | [한국어](README.ko.md)

<img src="assets/xiaoroubao-promo.gif" width="340" alt="XiaoRouBao プロモーションアニメーション">

</div>

## 概要

XiaoRouBao は Kotlin と Jetpack Compose で作られた OpenCode の Android ネイティブクライアントです。お使いの OpenCode server に接続すると、スマートフォンからセッションの続きを開いたり、実行状況を確認したり、音声通話・ディクテーションを使ったり、複数のサーバー接続を管理したりできます。

すべての機能は**現在接続している OpenCode server** に従います。サーバーが API とモデルを提供していれば自動で表示・有効化し、提供していなければ非表示にします。クライアントに私有サービスのアドレスやキーを埋め込むことはありません。

## 機能

- **どこでも続きから**：OpenCode server に接続し、既存セッションの続き、メッセージ送信、リアルタイム出力やツール呼び出しの確認ができます。
- **複数サーバー**：ペアリングリンク、QR コード、手動アドレス入力に対応。複数のサーバーを保存して素早く切り替えられます。
- **音声とディクテーション**：現在のサーバーのリアルタイム音声・文字起こしモデルの能力を検出し、サーバー側の音声通話とディクテーションを利用します。
- **片手モード**：`設定 → 外観 → 片手操作` で右手／左手を選択すると、ドロワー、入力欄、ヘッダー、フローティング操作が自動で左右反転します。
- **アプリ内アップデート**：GitHub と Gitee の両方の更新マニフェストを読み込み、並列に速度を測定して速い配布元からダウンロード。失敗時はもう一方に切り替え、進捗・速度・SHA-256 検証を表示します。
- **接続バックアップ**：`設定 → サーバー → サーバーバックアップ` で接続情報をエクスポート／インポートでき、再インストール後に復元できます。
- **外観と言語**：ライト／ダーク／システムテーマ、および多言語 UI に対応しています。

## ダウンロード

- **GitHub Releases**：<https://github.com/wsaaaqqq/opencode_XiaoRouBao/releases/latest>
- **Gitee Releases**：<https://gitee.com/haitao666/opencode_XiaoRouBao/releases/latest>

リリース APK 名：`xiaoroubao-latest.apk`

動作要件：

- Android 10（API 29）以上
- リリースビルドは `arm64-v8a` のみ収録（ほとんどの最新スマートフォンに対応）

インストール：

1. 上記の Release ページから `xiaoroubao-latest.apk` をダウンロードします。
2. ブラウザまたはファイルマネージャーに「不明なアプリのインストール」を許可します。
3. アプリを開き、OpenCode server に接続します。
4. アプリ内アップデートは到達可能な公開配布元を速度で選び、失敗時は別の配布元へ自動で切り替えます。

> `0.1.50` から固定の署名キーを使用しています。`0.1.48 / 0.1.49` は一時的な debug 署名だったため、これらのバージョンから更新する場合は一度アンインストールしてから新しい APK をインストールしてください。それ以降のアプリ内更新はそのまま上書きできます。

## OpenCode への接続

パソコンで OpenCode を起動し、使い捨てのペアリングリンクを作成します。

```bash
opencode pair --remote
```

自前の HTTPS リバースプロキシを使う場合：

```bash
opencode pair --url https://your-opencode-server.example.com
```

手順：

1. アプリを開き、ペアリングリンクを貼り付けるか QR コードを読み取ります。
2. **手動でサーバーを入力** からアドレス、ユーザー名、パスワードを入力することもできます。
3. 接続後、パソコン上のセッションをスマートフォンで開いて続きを操作できます。

VPS やリバースプロキシを使う場合は、`/api/` と `/auth/connect/` の両方を転送し、有効な HTTPS 証明書を設定してください。音声通話とディクテーションは OpenCode server と設定済みのモデルプロバイダーに依存します。

## サーバー接続のバックアップ

サーバー接続情報は Android Keystore で暗号化された keychain に保存されます。**通常のアプリ内アップデートでは保持**されますが、アンインストールすると削除されます。

- エクスポート：`設定 → サーバー → サーバーバックアップ → サーバー接続をエクスポート…`
- インポート：`設定 → サーバー → サーバーバックアップ → サーバー接続をインポート…`、または初回接続画面の「サーバーバックアップをインポート」

> バックアップファイルにはサーバーアドレス、パスワード／セッショントークン、カスタムヘッダーが含まれます。安全に保管し、リポジトリへのコミットや公開共有はしないでください。

## ビルド

必要なもの：

- JDK 21
- Android SDK：Platform 37.1（`platforms;android-37.1`）、Build Tools 37.0.0

```bash
# Debug APK（エミュレーター用 x86_64 を含む）
./gradlew :app:assembleDebug

# Benchmark APK（R8 最適化、arm64-v8a のみ、リリース用）
OC_ARM64_ONLY=true ./gradlew :app:assembleBenchmark
```

リリースは GitHub Actions で自動化されています。`main` にプッシュすると `version.properties` のバージョンが自動的に上がり、APK をビルドして GitHub と Gitee にリリースし、両リポジトリの `version.json` を更新します。

## プロジェクト構成

```text
app/                アプリ入口、ナビゲーション、アップデーター
core/               状態管理、共有ストレージ、テーマ、基本 UI
server/             OpenCode HTTP / SSE クライアントとサーバーモデル
feature/session/    セッション、入力欄、ディクテーション入口
feature/drawer/     セッションドロワー、サイドバー、フローティングボール
feature/settings/   設定、外観、音声とディクテーション、サーバー管理
feature/voice/      音声通話とフローティング通話
feature/composer/   入力欄と添付ファイル
feature/transcript/ メッセージと Markdown 表示
```

## ライセンス

OpenCode Android をベースにしており、[MIT License](LICENSE) の下で公開されています。
