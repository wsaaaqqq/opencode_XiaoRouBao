<div align="center">

<img src="assets/icon.png" width="96" alt="小肉包">

# 小肉包 · XiaoRouBao

**把 OpenCode 裝進口袋的 Android 原生用戶端**

[简体中文](README.md) | [English](README.en.md) | [**繁體中文**](README.zh-TW.md) | [日本語](README.ja.md) | [한국어](README.ko.md)

<img src="assets/xiaoroubao-promo.gif" width="340" alt="小肉包宣傳動效">

</div>

## 簡介

小肉包是一款以 Kotlin 與 Jetpack Compose 打造的 Android 原生 OpenCode 用戶端。連接你的 OpenCode server 後，可以在手機上繼續會話、查看任務進度、使用語音通話與聽寫，並隨時管理多個伺服器連線。

所有能力都跟隨**目前連接的 OpenCode server**：伺服器提供介面與模型時，App 自動顯示並啟用；伺服器不支援時自動隱藏，不在用戶端硬編碼任何私有服務位址或金鑰。

## 功能

- **隨時續聊**：連接 OpenCode server，繼續既有會話、傳送訊息、查看即時輸出與工具呼叫。
- **多伺服器管理**：支援配對連結、二維碼與手動位址；可儲存多個伺服器並快速切換。
- **語音與聽寫**：探測目前伺服器的即時語音與轉錄模型能力，使用伺服器提供的語音通話與聽寫服務。
- **單手模式**：`設定 → 外觀 → 單手操作` 選擇右手或左手，抽屜、輸入框、頂部列與懸浮控制項自動鏡像。
- **應用內更新**：同時讀取 GitHub 與 Gitee 的更新清單，並行測速、自動選擇更快的下載來源；失敗時切換備用來源，並顯示進度、速度與 SHA-256 驗證。
- **連線備份**：`設定 → 伺服器 → 伺服器備份` 可匯出/匯入連線備份，解除安裝重裝後恢復伺服器連線。
- **外觀與語言**：支援淺色/深色/跟隨系統主題，以及多語言介面。

## 下載安裝

- **GitHub Releases**：<https://github.com/wsaaaqqq/opencode_XiaoRouBao/releases/latest>
- **Gitee Releases**：<https://gitee.com/haitao666/opencode_XiaoRouBao/releases/latest>

發布 APK 檔名：`xiaoroubao-latest.apk`

系統需求：

- Android 10（API 29）以上
- 發布包僅包含 `arm64-v8a`（適用大多數現代手機）

安裝說明：

1. 開啟上方 Release 頁面，下載 `xiaoroubao-latest.apk`。
2. 在手機上允許瀏覽器或檔案管理器「安裝未知應用程式」。
3. 安裝後開啟小肉包，連接你的 OpenCode server。
4. 應用內更新會優先選擇目前最快的公開來源；下載失敗時自動切換另一個來源。

> 從 `0.1.50` 開始使用固定發布簽章。先前安裝過 `0.1.48 / 0.1.49` 的使用者因舊版使用臨時簽章，需要先解除安裝舊版再安裝新版；之後的應用內更新可正常覆蓋升級。

## 連接 OpenCode

在電腦上啟動 OpenCode server，並產生一次性配對連結：

```bash
opencode pair --remote
```

如果透過自己的 HTTPS 反向代理存取：

```bash
opencode pair --url https://your-opencode-server.example.com
```

然後：

1. 開啟 App，貼上配對連結或掃描配對二維碼。
2. 也可以選擇「手動輸入伺服器」，填寫位址、使用者名稱與密碼。
3. 連線成功後即可在手機上開啟並繼續電腦上的會話。

如果使用 VPS / 反向代理，請確保代理同時轉送 `/api/` 與 `/auth/connect/`，並為伺服器設定有效的 HTTPS 憑證。語音與聽寫能力取決於 OpenCode server 及其已設定的模型供應商。

## 伺服器連線備份

伺服器連線憑證儲存在 Android Keystore 加密的 keychain 中。**正常應用內更新會保留這些資料**；解除安裝則會清除。

- 匯出：`設定 → 伺服器 → 伺服器備份 → 匯出伺服器連線…`
- 匯入：`設定 → 伺服器 → 伺服器備份 → 匯入伺服器連線…`，或首次連線頁面的「匯入伺服器備份」

> 備份檔包含伺服器位址、密碼/會話權杖與自訂請求標頭，請妥善保管，不要提交到倉庫或公開分享。

## 建置

環境需求：

- JDK 21
- Android SDK：Platform 37.1（`platforms;android-37.1`）、Build Tools 37.0.0

```bash
# Debug APK（包含 x86_64，用於模擬器）
./gradlew :app:assembleDebug

# Benchmark APK（R8 最佳化，僅 arm64-v8a，用於發布）
OC_ARM64_ONLY=true ./gradlew :app:assembleBenchmark
```

發布由 GitHub Actions 自動完成：推送到 `main` 會自動遞增 `version.properties` 中的版本號，建置 APK，發布到 GitHub 與 Gitee，並更新兩個倉庫的 `version.json`。

## 專案結構

```text
app/                應用入口、導覽、更新器
core/               狀態架構、共用儲存、主題與基礎 UI
server/             OpenCode HTTP / SSE 用戶端與伺服器模型
feature/session/    會話、輸入框、語音聽寫入口
feature/drawer/     會話抽屜、側欄與懸浮球
feature/settings/   設定、外觀、語音與聽寫、伺服器管理
feature/voice/      語音通話與懸浮通話
feature/composer/   輸入框與附件
feature/transcript/ 訊息與 Markdown 渲染
```

## 授權

本專案基於 OpenCode Android 修改，遵循 [MIT License](LICENSE)。
