# 📱 동영상 다운로더 (Android APK 자동 빌드 프로젝트)

동영상 주소(URL)를 붙여넣으면 **유튜브·틱톡·인스타그램·X(트위터)** 등 수천 개 사이트의 동영상을 내려받고 MP3로 변환까지 해 주는 안드로이드 앱입니다.
이 프로젝트는 GitHub에 올리기만 하면 **GitHub Actions가 자동으로 `.apk` 파일을 만들어 주도록** 구성되어 있어, 내 PC에 Android Studio나 Java를 설치하지 않아도 됩니다.

---

## ✨ 앱 기능 한눈에 보기

| 기능 | 설명 |
| --- | --- |
| 주소 입력 + **붙여넣기 버튼** | 클립보드에 복사한 동영상 주소를 한 번에 붙여넣기 (공유 문구 속 주소도 자동 추출) |
| 화질/형식 선택 | **최고 화질 MP4 / 1080p 이하 / 720p 이하 / MP3 오디오 추출** |
| 진행률 + 로그 | 진행률 바, 남은 시간(ETA), 실시간 진행 로그 표시 |
| 취소 버튼 | 다운로드 중 언제든 취소 가능 |
| 저장 위치 | 내부 저장소 `Download/VideoDownloader` 폴더 (갤러리·음악 앱에도 자동 인식) |
| yt-dlp 업데이트 | 버튼 한 번으로 내장된 최신 `yt-dlp` 다운로드 엔진 업데이트 (유튜브 봇 차단 대응) |
| aria2c 옵션 | 선택 시 더 빠른 다중 연결 다운로드(aria2c) 사용 |

> **지원 OS:** Android 7.0(API 24) 이상 · Android 10~14의 저장소 정책(스코프 스토리지) 대응
> **처리 엔진:** [youtubedl-android](https://github.com/yausername/youtubedl-android) `0.18.1` (yt-dlp + Python + FFmpeg + aria2c 내장, Maven Central)

---

## 🚀 초보자용: GitHub에 올려서 APK 받는 방법 (단계별)

준비물은 **GitHub 계정**과 **웹 브라우저**뿐입니다.

### 1단계. GitHub 저장소 만들기

1. <https://github.com> 에 로그인합니다.
2. 오른쪽 위 **`+` → New repository** 를 누릅니다.
3. **Repository name** 에 `video-downloader-android` 를 입력합니다.
4. 공개 범위는 **Public**(무료 Actions 시간이 무제한) 또는 **Private** 중 편한 것을 고릅니다.
   - Private로 만들면 무료 계정 기준 한 달 2,000분의 Actions 시간이 사용됩니다(빌드 1회 약 3~5분).
5. 나머지 항목은 그대로 두고 **Create repository** 를 누릅니다.

### 2단계. 프로젝트 파일 올리기 (둘 중 하나만 하면 됩니다)

#### 방법 A — GitHub 웹에서 끌어다 놓기 (설치 없음)

1. 저장소 화면에서 **Add file → Upload files** 를 누릅니다.
2. 이 압축 파일(`video-downloader-android.zip`)을 풀고, **`video-downloader-android` 폴더 안에 있는 모든 항목**을 한꺼번에 끌어다 놓습니다.
   - `app`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `README.md`, `.gitignore`, `.github` …
3. 아래 **Commit changes** 를 누릅니다.
4. ⚠️ **꼭 확인하세요:** 점(`.`)으로 시작하는 `.github` 폴더는 웹 업로드에서 빠질 수 있습니다.
   - 저장소 상단 **Go to file** 에서 `.github/workflows/build-apk.yml` 이 보이면 정상입니다.
   - 보이지 않으면 **Add file → Create new file** 를 누르고, 파일 이름 칸에 아래처럼 입력합니다(슬래시 `/`를 치면 폴더가 자동으로 생깁니다):
     ```
     .github/workflows/build-apk.yml
     ```
     그다음 이 프로젝트의 `.github/workflows/build-apk.yml` 파일 내용을 전부 복사해 붙여넣고 **Commit changes** 를 누릅니다.

#### 방법 B — GitHub Desktop 프로그램으로 폴더 통째로 올리기 (`.github` 누락 걱정 없음)

1. [GitHub Desktop](https://desktop.github.com) 을 설치하고 GitHub 계정으로 로그인합니다.
2. **File → Add local repository** → 압축을 푼 `video-downloader-android` 폴더를 선택합니다.
3. **Publish repository** 를 누르고 이름을 `video-downloader-android` 로 정한 뒤 게시합니다.

### 3단계. 자동으로 APK 만들기 (GitHub Actions)

1. 저장소 상단의 **Actions** 탭을 누릅니다.
2. 왼쪽 목록에서 **Build Debug APK** 를 선택합니다.
3. 빌드를 시작하는 방법은 세 가지입니다.
   - **파일을 올리자마자 자동 시작** (main/master 브랜치 푸시)
   - **수동 실행:** 오른쪽 **Run workflow → Run workflow** 버튼
   - **태그 푸시:** `v1.0` 처럼 `v`로 시작하는 태그를 만들면 자동 빌드
4. 실행 목록에서 가장 위의 빌드를 누르면 진행 상황을 볼 수 있습니다.
   - 🟡 노란색(진행 중) → 🟢 초록색(성공)으로 바뀔 때까지 약 3~5분 기다립니다.
   - ⚠️ 만약 파일을 수정했는데 Actions 탭이 안 보이거나 워크플로우가 나타나지 않으면, `.github/workflows/build-apk.yml` 파일이 제대로 올라갔는지 2단계를 다시 확인하세요.
5. 초록색 체크가 뜨면, 그 페이지 아래쪽 **Artifacts** 영역에서
   **`video-downloader-debug-apk`** 를 눌러 압축 파일(zip)을 내려받습니다.
6. 내려받은 zip을 풀면 안에 **`app-debug.apk`** 파일이 들어 있습니다. (약 110MB)

> 💡 Artifacts는 30일 동안만 보관됩니다. 나중에 다시 필요하면 **Actions → Build Debug APK → Run workflow** 로 언제든 새로 만들 수 있습니다.

### 4단계. 안드로이드 폰에 설치하기

1. **APK 파일을 폰으로 옮깁니다.** (아무 방법이나 편한 대로)
   - 폰 브라우저에서 GitHub에 로그인해 직접 다운로드
   - 카카오톡 "나에게 보내기", 이메일 첨부, Google Drive, USB 케이블 등
2. 폰의 **내 파일(파일 관리자)** 앱에서 `app-debug.apk` 를 눌러 설치합니다.
3. **"출처를 알 수 없는 앱 설치"** 안내가 나오면
   - **설정** 을 누르고 → **이 출처 허용**(예: Chrome, 내 파일) 스위치를 켠 뒤 → 뒤로 가서 **설치** 를 누릅니다.
4. Google Play 프로텍트가 **"알 수 없는 앱"** 경고를 띄우면 **설치 계속 / 무시하고 설치** 를 누릅니다.
   - 서명되지 않은 개인용(디버그) APK라서 나오는 정상 경고입니다.
5. Android 10 이하 기기에서 첫 다운로드 시 **저장소 권한 허용** 팝업이 뜨면 **허용** 을 눌러 주세요. (Android 11 이상은 권한 요청이 없습니다.)

> 설치 공간이 약 250~300MB 필요합니다. 설치가 안 된다면 저장 공간을 확인하세요.

---

## 📖 앱 사용 방법

1. 앱을 엽니다. (첫 실행 시 내장 python/ffmpeg 압축을 푸느라 몇 초 정도 걸립니다.)
2. 유튜브 앱 등에서 **공유 → 링크 복사** 로 동영상 주소를 복사합니다.
3. 앱에서 **[붙여넣기]** 버튼을 누르면 주소가 입력됩니다.
4. 원하는 형식을 고릅니다.
   - **최고 화질 MP4** — 사이트가 제공하는 가장 높은 화질
   - **1080p 이하 MP4** — Full HD 이하
   - **720p 이하 MP4** — HD 이하 (용량 절약)
   - **MP3 오디오만 추출** — 음원만 MP3 파일로 저장
5. **[다운로드 시작]** 을 누르고 진행률이 100%가 될 때까지 기다립니다.
6. 완료되면 **내 파일 → 내부 저장소 → Download → VideoDownloader** 폴더에 저장됩니다.
   - 동영상은 갤러리(Google 포토 등)에서도 바로 보입니다.

### 💡 문제 해결 팁

| 증상 | 해결 방법 |
| --- | --- |
| 유튜브에서 **"봇 확인을 요구합니다"** 오류 | [yt-dlp 업데이트] 버튼을 누른 뒤 다시 시도하세요. 그래도 안 되면 잠시 후 또는 다른 네트워크(Wi-Fi/모바일 데이터)에서 시도해 보세요. |
| **"지원하지 않는 주소"** | 오타가 없는지 확인하고, 사이트의 공유 링크(예: `https://youtu.be/...`)를 사용해 보세요. |
| 다운로드가 너무 느리다 | [aria2c 고속 다운로더 사용]을 체크해 보세요. |
| MP3 변환이 실패한다 | MP3로 변환할 수 없는 사이트일 수 있습니다. MP4로 받은 뒤 별도 앱으로 변환해 보세요. |
| `요청한 화질/형식` 오류 | 다른 화질(720p 등)을 선택해 보세요. |

> ⚖️ **이용 안내:** 이 앱은 개인 소장 등 **저작권법이 허용하는 범위 안에서만** 사용하세요. DRM으로 보호된 콘텐츠(넷플릭스, 디즈니+ 등)나 유료 구독 전용 스트리밍은 지원하지 않습니다. 각 사이트의 이용약관을 지켜 주세요.

---

## 🗂️ 프로젝트 구조

```
video-downloader-android/
├── .github/workflows/build-apk.yml   # GitHub Actions: APK 자동 빌드 + 아티팩트 업로드
├── settings.gradle.kts               # 저장소(google, mavenCentral) 및 모듈 설정
├── build.gradle.kts                  # AGP 8.5.2 · Kotlin 1.9.24 플러그인 선언
├── gradle.properties                 # Gradle/AndroidX 설정
├── README.md
└── app/
    ├── build.gradle.kts              # 앱 모듈 (compileSdk 34, minSdk 24, youtubedl-android 0.18.1)
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml       # 권한·앱 설정 (requestLegacyExternalStorage 포함)
        ├── java/com/ice2322/videodownloader/
        │   ├── App.kt                # youtubedl-android / FFmpeg / aria2c 초기화
        │   └── MainActivity.kt       # UI + 다운로드/진행률/취소/업데이트 로직
        └── res/
            ├── layout/activity_main.xml
            ├── values/strings.xml, themes.xml, colors.xml
            ├── drawable/ic_launcher_foreground.xml
            └── mipmap-anydpi*/        # 런처 아이콘 (Android 7~14)
```

### 빌드 워크플로우 요약 (`.github/workflows/build-apk.yml`)

- **트리거:** `main`/`master` 브랜치 푸시, `v*` 태그 푸시, Pull Request, 수동 실행(`workflow_dispatch`)
- **환경:** `actions/checkout@v4` → `actions/setup-java@v4` (Temurin JDK 17) → `gradle/actions/setup-gradle@v4` (Gradle 8.7, `gradlew` 없이 동작) → Android SDK 34 설치 → `gradle assembleDebug`
- **결과물:** `app/build/outputs/apk/debug/app-debug.apk` → `actions/upload-artifact@v4` 로 업로드 (보관 30일)

### 직접 개발할 때 (선택)

- Android Studio(최신)에서 이 폴더를 열면 그대로 프로젝트로 인식됩니다.
- 명령줄 빌드:
  ```bash
  gradle assembleDebug          # 또는 Android Studio에서 Run ▶
  ```
- 빌드 산출물: `app/build/outputs/apk/debug/app-debug.apk`

---

## 📜 라이선스 및 출처

- 다운로드 엔진: [youtubedl-android](https://github.com/yausername/youtubedl-android) (`io.github.junkfood02.youtubedl-android:library/ffmpeg/aria2c:0.18.1`, **GPL-3.0**) — yt-dlp, Python, FFmpeg, aria2c 포함
- 앱 코드는 개인용으로 자유롭게 수정·사용할 수 있습니다. youtubedl-android의 GPL-3.0 조건에 따라 재배포 시 라이선스와 소스 고지를 유지해 주세요.
