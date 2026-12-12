# 우르르

하나의 안드로이드 기기에서 앱을 여러 공간에 추가하고, 공간마다 별도의 앱 데이터와 계정을 분리해 사용하는 개인용 멀티 공간 앱입니다.

## 우르르v2 · ARM64

**[우르르v2 APK 다운로드](https://github.com/gitjoyoung/ururu/releases/download/ururu-v2-7.0.10.1205-arm64/Ururu-v2-arm64.apk)** · [릴리스 안내](https://github.com/gitjoyoung/ururu/releases/tag/ururu-v2-7.0.10.1205-arm64)

우르르v2는 Super Clone 7.0.10.1205의 광고 로딩을 변경하고 별도 인증서로 서명한 비공식 수정본입니다. 패키지명은 `app.ururu.v2.cloneclient`입니다.

**기존 앱을 지울 필요가 없습니다.** 우르르 v4.7.6, Super Clone 또는 SC Personal과 별도로 설치됩니다. 기존 복제 앱과 로그인 정보는 자동으로 이전되지 않습니다. 우르르v2에서 사용할 앱을 새로 복제하세요.

Premium 메뉴와 원본의 외부 통신 기능은 남아 있습니다. Android 17 에뮬레이터에서 시험 앱 복제, 실행, 재실행과 HTTPS 연결을 확인했습니다. 실제 메신저 로그인과 알림은 검증하지 않았습니다.

## 우르르 다운로드 및 설치

안드로이드 기기에서 아래 APK를 내려받아 바로 설치할 수 있습니다.

- **릴리스 페이지**: [v4.7.6 릴리스 바로가기](https://github.com/gitjoyoung/ururu/releases/tag/v4.7.6)
- **범용 APK (권장, 약 3.2 MB)**: [ururu-universal-release.apk 다운로드](https://github.com/gitjoyoung/ururu/releases/download/v4.7.6/ururu-universal-release.apk)
- **ARM64 전용 APK (약 3.1 MB)**: [ururu-arm64-v8a-release.apk 다운로드](https://github.com/gitjoyoung/ururu/releases/download/v4.7.6/ururu-arm64-v8a-release.apk)
- [32비트 ARM 전용 APK 다운로드](https://github.com/gitjoyoung/ururu/releases/download/v4.7.6/ururu-armeabi-v7a-release.apk)

> **업데이트 전 확인**  이 저장소의 v4.7.5를 사용 중이라면 기존 앱 위에 설치하세요. v4.7.1 이하이거나 서명이 다르면 업데이트가 거부될 수 있습니다. 우르르를 삭제하면 복제 앱 데이터도 지워지므로 필요한 데이터를 먼저 보관하세요.

### 빠른 설치 순서
1. 휴대폰 브라우저에서 위 APK 링크를 눌러 파일을 내려받습니다.
2. 내려받은 파일을 열면 나오는 **출처를 알 수 없는 앱 설치** 안내에서 설치를 허용합니다.
3. 우르르를 처음 실행할 때 요청하는 **모든 파일 접근 권한**을 허용합니다.
4. 카메라·마이크·위치·연락처·알림 등을 복제 앱에서 쓰려면 **⋮ → 설정 → 복제 앱 권한 설정**에서 권한을 허용합니다.

자세한 사용법은 **[우르르 사용 가이드](GUIDE.md)** 를 참고하세요.

## v4.7.6 변경 사항

- 같은 앱을 여러 공간에서 사용할 때 한쪽을 종료하면 다른 공간의 실행 기록까지 지워지는 문제를 수정했습니다.
- 복제 앱을 다시 열 때 기존 프로세스의 연결 상태를 확인합니다. 초기화가 실패하면 남은 기록을 정리해 다음 실행이 멈추는 문제를 줄였습니다.

## 주요 기능

- **공간별 완전 분리**: 같은 앱을 여러 공간에 복제해도 로그인 정보와 내부 데이터가 서로 섞이지 않습니다.
- **전체 앱 / 공간별 보기**: 복제한 모든 앱을 한 화면에서 바로 실행하거나, 공간 단위로 모아 관리할 수 있습니다.
- **개별 관리 및 홈 바로가기**: 복제본·공간 이름 변경, 홈 화면 바로가기 생성, 데이터 초기화, 개별 삭제를 지원합니다.
- **절전·얼리기**: 앱에서 나갈 때 자동으로 멈추는 **자동 얼리기**와 실행 중 화면에서 바로 끄는 **바로 얼리기 버튼**을 제공합니다.
- **선택적 구글 서비스(GMS)**: 구글 로그인이 필요한 공간에만 구글 서비스를 켜고 끌 수 있습니다.
- **복제 앱 권한 통합 관리**: 우르르가 허용받은 카메라·마이크·위치·연락처·알림·미디어 권한을 복제 앱에서도 그대로 이어받아 사용할 수 있습니다.

## 사용 요약

1. 우르르를 실행하고 필요한 파일 접근 권한을 허용합니다.
2. 오른쪽 아래 **+ 앱 추가**를 눌러 설치된 앱을 고르거나 **APK 열기**로 APK 파일을 선택하면 새 공간에 복제됩니다.
3. **전체 앱** 목록에서 앱 카드를 누르면 해당 공간의 복제본이 실행되며, 실행 중이던 화면 상태가 유지됩니다.
4. **공간별 보기** 또는 카드 오른쪽 **⋮** 메뉴에서 이름 변경, 바로가기 만들기, 삭제 등을 할 수 있습니다.

우르르는 복제 공간 수에 고정 상한을 두지 않습니다. 추가할 수 있는 공간 수는 기기의 저장 공간과 메모리에 영향을 받습니다.

## 빌드 방법

JDK 21, Android SDK 37, NDK 30.0.16248370이 필요합니다. Gradle 래퍼로 APK를 빌드할 수 있습니다.

```sh
./gradlew :app:assembleRelease
```

- 릴리스 APK 출력 경로: `app/build/outputs/apk/release/` (`universal`, `arm64-v8a`, `armeabi-v7a`)
- 릴리스 서명: 프로젝트 루트에 `keystore.properties`가 있으면 해당 키스토어로 서명하고, 없으면 `debug` 키로 폴백합니다.
- 디버그 APK 빌드: `./gradlew :app:assembleDebug` (`app/build/outputs/apk/debug/`)

## 기반 코드 및 라이선스

우르르는 Blacks BlackBox를 바탕으로 제작되었으며, 원본의 [Apache 2.0 라이선스](LICENSE)를 따릅니다.

- Black00Z - Blacks BlackBox
- ALEX5402 - NewBlackbox
- asLody - VirtualApp
- didi - VirtualAPK
- jmpews - Dobby
- hexhacking - xDL
- CodingGay - BlackReflection
- tiann - FreeReflection
