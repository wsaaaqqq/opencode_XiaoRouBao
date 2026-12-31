<div align="center">

<img src="assets/icon.png" width="96" alt="XiaoRouBao">

# XiaoRouBao (小肉包)

**OpenCode를 주머니에 쏙 — 안드로이드 네이티브 클라이언트**

[简体中文](README.md) | [English](README.en.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [**한국어**](README.ko.md)

<img src="assets/xiaoroubao-promo.gif" width="340" alt="XiaoRouBao 홍보 애니메이션">

</div>

## 소개

XiaoRouBao는 Kotlin과 Jetpack Compose로 만든 OpenCode 안드로이드 네이티브 클라이언트입니다. OpenCode server에 연결하면 휴대폰에서 세션을 이어 가고, 작업 진행 상황을 확인하고, 음성 통화와 받아쓰기를 사용하고, 여러 서버 연결을 관리할 수 있습니다.

모든 기능은 **현재 연결된 OpenCode server**를 따릅니다. 서버가 필요한 API와 모델을 제공하면 앱이 자동으로 표시하고 활성화하며, 지원하지 않으면 숨깁니다. 클라이언트에 사설 서비스 주소나 키를 하드코딩하지 않습니다.

## 기능

- **어디서든 이어서**: OpenCode server에 연결해 기존 세션을 계속하고, 메시지를 보내고, 실시간 출력과 도구 호출을 확인합니다.
- **다중 서버**: 페어링 링크, QR 코드, 수동 주소 입력을 지원하며 여러 서버를 저장하고 빠르게 전환할 수 있습니다.
- **음성 및 받아쓰기**: 현재 서버의 실시간 음성과 전사 모델 능력을 감지하고 서버가 제공하는 통화 및 받아쓰기 기능을 사용합니다.
- **한손 모드**: `설정 → 외관 → 한손 조작`에서 오른손/왼손을 선택하면 서랍, 입력창, 상단 바, 떠 있는 컨트롤이 자동으로 좌우 반전됩니다.
- **앱 내 업데이트**: GitHub와 Gitee의 업데이트 목록을 동시에 읽고 다운로드 속도를 측정해 더 빠른 배포처를 선택합니다. 실패하면 다른 배포처로 전환하며 진행률, 속도, SHA-256 검증을 표시합니다.
- **연결 백업**: `설정 → 서버 → 서버 백업`에서 연결 정보를 내보내거나 가져와 재설치 후에도 서버 연결을 복원할 수 있습니다.
- **외관 및 언어**: 라이트/다크/시스템 테마와 다국어 UI를 지원합니다.

## 다운로드

- **GitHub Releases**: <https://github.com/wsaaaqqq/opencode_XiaoRouBao/releases/latest>
- **Gitee Releases**: <https://gitee.com/haitao666/opencode_XiaoRouBao/releases/latest>

릴리스 APK 파일명: `xiaoroubao-latest.apk`

요구 사항:

- Android 10(API 29) 이상
- 릴리스 빌드는 `arm64-v8a`만 포함합니다(대부분의 최신 휴대폰 지원).

설치:

1. 위의 Release 페이지에서 `xiaoroubao-latest.apk`를 다운로드합니다.
2. 브라우저 또는 파일 관리자에 “알 수 없는 앱 설치” 권한을 허용합니다.
3. 앱을 열고 OpenCode server에 연결합니다.
4. 앱 내 업데이트는 접근 가능한 공개 배포처 중 빠른 곳을 선택하고, 실패하면 다른 배포처로 자동 전환합니다.

> `0.1.50`부터 고정 서명 키를 사용합니다. `0.1.48 / 0.1.49`는 임시 debug 서명을 사용했으므로 해당 버전에서 업그레이드하려면 한 번 제거한 뒤 새 APK를 설치해야 합니다. 이후 앱 내 업데이트는 정상적으로 덮어쓸 수 있습니다.

## OpenCode 연결

컴퓨터에서 OpenCode를 실행하고 일회용 페어링 링크를 만듭니다.

```bash
opencode pair --remote
```

직접 운영하는 HTTPS 리버스 프록시를 사용하는 경우:

```bash
opencode pair --url https://your-opencode-server.example.com
```

사용 방법:

1. 앱을 열고 페어링 링크를 붙여넣거나 QR 코드를 스캔합니다.
2. **서버 직접 입력**을 선택해 주소, 사용자 이름, 비밀번호를 입력할 수도 있습니다.
3. 연결되면 컴퓨터의 세션을 휴대폰에서 열고 계속 작업할 수 있습니다.

VPS나 리버스 프록시를 사용하는 경우 `/api/`와 `/auth/connect/`를 모두 전달하고 유효한 HTTPS 인증서를 설정하세요. 음성 통화와 받아쓰기 기능은 OpenCode server와 설정된 모델 공급자에 따라 달라집니다.

## 서버 연결 백업

서버 연결 정보는 Android Keystore로 암호화된 keychain에 저장됩니다. **일반 앱 내 업데이트에서는 유지**되지만 앱을 제거하면 삭제됩니다.

- 내보내기: `설정 → 서버 → 서버 백업 → 서버 연결 내보내기…`
- 가져오기: `설정 → 서버 → 서버 백업 → 서버 연결 가져오기…` 또는 첫 연결 화면의 **서버 백업 가져오기**

> 백업 파일에는 서버 주소, 비밀번호/세션 토큰, 사용자 지정 헤더가 포함됩니다. 안전하게 보관하고 저장소에 커밋하거나 공개적으로 공유하지 마세요.

## 빌드

요구 사항:

- JDK 21
- Android SDK: Platform 37.1(`platforms;android-37.1`), Build Tools 37.0.0

```bash
# Debug APK (에뮬레이터용 x86_64 포함)
./gradlew :app:assembleDebug

# Benchmark APK (R8 최적화, arm64-v8a 전용, 릴리스용)
OC_ARM64_ONLY=true ./gradlew :app:assembleBenchmark
```

릴리스는 GitHub Actions가 자동으로 처리합니다. `main`에 푸시하면 `version.properties`의 버전을 자동으로 올리고 APK를 빌드해 GitHub와 Gitee에 게시하며 두 저장소의 `version.json`을 업데이트합니다.

## 프로젝트 구조

```text
app/                앱 진입점, 내비게이션, 업데이터
core/               상태 아키텍처, 공유 저장소, 테마, 기본 UI
server/             OpenCode HTTP / SSE 클라이언트와 서버 모델
feature/session/    세션, 입력창, 받아쓰기 진입점
feature/drawer/     세션 서랍, 사이드바, 플로팅 볼
feature/settings/   설정, 외관, 음성 및 받아쓰기, 서버 관리
feature/voice/      음성 통화 및 플로팅 통화
feature/composer/   입력창과 첨부 파일
feature/transcript/ 메시지와 Markdown 렌더링
```

## 라이선스

OpenCode Android를 기반으로 하며 [MIT License](LICENSE)를 따릅니다.
