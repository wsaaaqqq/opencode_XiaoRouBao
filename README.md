<div align="center">

<img src="assets/icon.png" width="96" alt="小肉包">

# 小肉包 · XiaoRouBao

**把 OpenCode 装进口袋的 Android 原生客户端**

[**简体中文**](README.md) | [English](README.en.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [한국어](README.ko.md)

<img src="assets/xiaoroubao-promo.gif" width="340" alt="小肉包宣传动效">

</div>

## 简介

小肉包是一款使用 Kotlin 与 Jetpack Compose 构建的 Android 原生 OpenCode 客户端。连接你的 OpenCode server 后，可以在手机上继续会话、查看任务进展、使用语音通话与听写，并随时管理多个服务器连接。

所有能力都跟随**当前已连接的 OpenCode server**：服务器提供接口和模型时，App 自动显示并启用对应功能；服务器不支持时自动隐藏，不在客户端硬编码任何私有服务地址或密钥。

## 功能

- **随时续聊**：连接 OpenCode server，继续已有会话、发送消息、查看实时输出与工具调用。
- **多服务器管理**：支持配对链接、二维码和手动地址；可保存多个服务器并快速切换。
- **语音与听写**：探测当前服务器的实时语音与转录模型能力，使用服务器提供的语音通话和听写服务。
- **单手模式**：`设置 → 外观 → 单手操作` 选择右手或左手，抽屉、输入框、顶部栏与悬浮控件自动镜像。
- **应用内更新**：同时读取 GitHub 与 Gitee 的更新清单，并发测速、自动选择更快的下载源；失败时切换到备用源，并显示进度、速度和 SHA-256 校验。
- **连接备份**：`设置 → 服务器 → 服务器备份` 可以导出/导入连接备份，卸载重装后恢复服务器连接。
- **外观与语言**：支持浅色/深色/跟随系统主题，以及多语言界面。

## 下载安装

- **GitHub Releases**：<https://github.com/wsaaaqqq/opencode_XiaoRouBao/releases/latest>
- **Gitee Releases**：<https://gitee.com/haitao666/opencode_XiaoRouBao/releases/latest>

发布 APK 文件名：`xiaoroubao-latest.apk`

系统要求：

- Android 10（API 29）及以上
- 发布包仅包含 `arm64-v8a`（适配大多数现代手机）

安装说明：

1. 打开上面的 Release 页面，下载 `xiaoroubao-latest.apk`。
2. 在手机上允许浏览器或文件管理器“安装未知应用”。
3. 安装后打开小肉包，连接你的 OpenCode server。
4. 应用内更新会优先选择当前最快的公开源；如果下载失败会自动切换到另一个源。

> 从 `0.1.50` 开始使用固定发布签名。此前安装过 `0.1.48 / 0.1.49` 的用户由于旧版使用临时签名，需要先卸载旧版再安装新版；之后的应用内更新可以正常覆盖升级。

## 连接 OpenCode

在电脑上启动 OpenCode server，并生成一次性配对链接：

```bash
opencode pair --remote
```

如果通过自己的 HTTPS 反向代理访问，可以使用：

```bash
opencode pair --url https://your-opencode-server.example.com
```

然后：

1. 打开 App，粘贴配对链接或扫描配对二维码。
2. 也可以选择“手动输入服务器”，填写地址、用户名和密码。
3. 连接成功后即可在手机上打开并继续电脑上的会话。

如果使用 VPS / 反向代理，请确保代理同时转发 `/api/` 与 `/auth/connect/`，并为服务器配置有效的 HTTPS 证书。语音和听写能力取决于 OpenCode server 及其已配置的模型提供商。

## 服务器连接备份

服务器连接凭证保存在 Android Keystore 加密的 keychain 中。**正常应用内更新会保留这些数据**；卸载重装则会清除。

- 导出：`设置 → 服务器 → 服务器备份 → 导出服务器连接…`
- 导入：`设置 → 服务器 → 服务器备份 → 导入服务器连接…`，或首次连接页面中的“导入服务器备份”

> 备份文件包含服务器地址、密码/会话令牌和自定义请求头，请妥善保管，不要提交到仓库或公开分享。

## 构建

环境要求：

- JDK 21
- Android SDK：Platform 37.1（`platforms;android-37.1`）、Build Tools 37.0.0

```bash
# Debug APK（包含 x86_64，用于模拟器）
./gradlew :app:assembleDebug

# Benchmark APK（R8 优化，仅 arm64-v8a，用于发布）
OC_ARM64_ONLY=true ./gradlew :app:assembleBenchmark
```

发布由 GitHub Actions 自动完成：推送到 `main` 会自动递增 `version.properties` 中的版本号，构建 APK，发布到 GitHub 和 Gitee，并更新两个仓库的 `version.json`。

## 项目结构

```text
app/               应用入口、导航、更新器
core/              状态架构、共享存储、主题与基础 UI
server/            OpenCode HTTP / SSE 客户端与服务器模型
feature/session/   会话、输入框、语音听写入口
feature/drawer/    会话抽屉、侧栏与悬浮球
feature/settings/  设置、外观、语音与听写、服务器管理
feature/voice/     语音通话与悬浮通话
feature/composer/  输入框与附件
feature/transcript/消息与 Markdown 渲染
```

## 许可

本项目基于 OpenCode Android 修改，遵循 [MIT License](LICENSE)。
