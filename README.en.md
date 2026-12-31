<div align="center">

<img src="assets/icon.png" width="96" alt="XiaoRouBao">

# XiaoRouBao

**OpenCode in your pocket — a native Android client**

[简体中文](README.md) | [**English**](README.en.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [한국어](README.ko.md)

<img src="assets/xiaoroubao-promo.gif" width="340" alt="XiaoRouBao promo animation">

</div>

## Overview

XiaoRouBao is a native Android client for OpenCode, built with Kotlin and Jetpack Compose. Connect it to your OpenCode server to continue sessions, follow running tasks, use voice calls and dictation, and manage multiple server connections from your phone.

All capabilities follow the **currently connected OpenCode server**: when the server exposes the required APIs and models, the app shows and enables the features automatically; otherwise they stay hidden. No private service addresses or credentials are hard-coded in the client.

## Features

- **Continue anywhere**: connect to an OpenCode server, continue existing sessions, send messages, and follow live output and tool calls.
- **Multiple servers**: pair with a link, scan a pairing QR code, or enter an address manually; save several servers and switch quickly.
- **Voice & dictation**: discover the connected server's realtime voice and transcription models and use its voice call and dictation capabilities.
- **One-handed mode**: choose right- or left-handed layout in `Settings → Appearance → One-Handed Mode`; the drawer, composer, header, and floating controls mirror automatically.
- **In-app updates**: reads release manifests from both GitHub and Gitee, benchmarks download sources, picks the faster one, falls back on failure, and shows progress, speed, and SHA-256 verification.
- **Connection backup**: `Settings → Server → Server Backup` exports/imports saved connections so you can restore them after reinstalling.
- **Appearance & languages**: light, dark, and system themes, plus a multilingual interface.

## Download

- **GitHub Releases**: <https://github.com/wsaaaqqq/opencode_XiaoRouBao/releases/latest>
- **Gitee Releases**: <https://gitee.com/haitao666/opencode_XiaoRouBao/releases/latest>

Release APK filename: `xiaoroubao-latest.apk`

Requirements:

- Android 10 (API 29) or newer
- Release builds ship `arm64-v8a` only (covers most modern phones)

Installation:

1. Open a release page above and download `xiaoroubao-latest.apk`.
2. Allow your browser or file manager to install unknown apps on the phone.
3. Open XiaoRouBao and connect to your OpenCode server.
4. In-app updates automatically choose the fastest reachable public source and fall back to the other source if a download fails.

> Starting with `0.1.50`, releases use a fixed signing key. Builds `0.1.48 / 0.1.49` used a temporary debug key, so users upgrading from those versions must uninstall once before installing the new APK; later in-app updates install normally.

## Connect to OpenCode

Start OpenCode on your computer and create a one-time pairing link:

```bash
opencode pair --remote
```

When using your own HTTPS reverse proxy:

```bash
opencode pair --url https://your-opencode-server.example.com
```

Then:

1. Open the app and paste the pairing link or scan its QR code.
2. You can also choose **Enter a Server Manually** and type the address, username, and password.
3. Once connected, open and continue sessions from your computer on the phone.

For a VPS or reverse proxy, forward both `/api/` and `/auth/connect/` and use a valid HTTPS certificate. Voice and dictation capabilities depend on the OpenCode server and its configured model providers.

## Server connection backup

Server credentials are stored in an Android Keystore-encrypted keychain. **Normal in-app updates preserve this data**; uninstalling removes it.

- Export: `Settings → Server → Server Backup → Export Server Connections…`
- Import: `Settings → Server → Server Backup → Import Server Connections…`, or **Import Server Backup** on the first-run connection screen.

> The backup file contains server addresses, passwords/session tokens, and custom headers. Keep it private; never commit it or share it publicly.

## Build

Requirements:

- JDK 21
- Android SDK: Platform 37.1 (`platforms;android-37.1`), Build Tools 37.0.0

```bash
# Debug APK (includes x86_64 for emulators)
./gradlew :app:assembleDebug

# Benchmark APK (R8 optimized, arm64-v8a only, for releases)
OC_ARM64_ONLY=true ./gradlew :app:assembleBenchmark
```

Releases are published by GitHub Actions: pushing to `main` automatically bumps the version in `version.properties`, builds the APK, publishes it to GitHub and Gitee, and updates `version.json` in both repositories.

## Project layout

```text
app/                App entry, navigation, updater
core/               State architecture, shared storage, theme, base UI
server/             OpenCode HTTP / SSE client and server models
feature/session/    Sessions, composer, dictation entry
feature/drawer/     Session drawer, sidebar, floating ball
feature/settings/   Settings, appearance, voice & dictation, servers
feature/voice/      Voice calls and floating call UI
feature/composer/   Composer and attachments
feature/transcript/ Messages and Markdown rendering
```

## License

Based on OpenCode Android and licensed under the [MIT License](LICENSE).
