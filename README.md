# 우르르

하나의 안드로이드 기기에서 앱을 여러 공간에 추가하고, 공간마다 별도의 앱 데이터와 계정을 사용하는 개인용 앱입니다.

## 다운로드 및 설치

안드로이드 기기에서 아래 APK를 내려받아 바로 설치할 수 있습니다.

- **최신 릴리스 페이지**: [GitHub Releases (v4.7.1)](https://github.com/gitjoyoung/ururu/releases/tag/v4.7.1)
- **범용 APK 다운로드 (권장, 약 3.2 MB)**: [ururu-universal-release.apk](https://github.com/gitjoyoung/ururu/releases/download/v4.7.1/ururu-universal-release.apk)
- **ARM64 전용 APK 다운로드 (약 3.1 MB)**: [ururu-arm64-v8a-release.apk](https://github.com/gitjoyoung/ururu/releases/download/v4.7.1/ururu-arm64-v8a-release.apk)

> 기기에서 브라우저로 APK를 연 뒤 **"출처를 알 수 없는 앱 설치"**를 허용하면 설치됩니다. (대부분의 최신 안드로이드 폰은 `ururu-arm64-v8a-release.apk` 또는 `ururu-universal-release.apk` 모두 동작합니다.)

## 사용 방법

1. 우르르를 실행하고 앱 목록에 필요한 권한을 허용합니다.
2. 첫 화면에서 **앱 추가**를 누르고 앱을 고르면 새 공간에 복제됩니다.
3. **전체 앱**에서 앱을 누르면 해당 공간의 복제본이 실행됩니다. 이미 실행 중이면 열어 둔 화면으로 돌아갑니다.
4. 앱 카드 오른쪽의 메뉴에서 해당 복제본의 이름을 바꾸거나 삭제할 수 있습니다. **공간 열기**에서는 같은 공간에 앱을 더 추가할 수 있습니다.
5. **홈 화면 바로가기 추가**가 켜져 있으면 복제가 끝난 뒤 홈 화면에 추가를 요청합니다. 홈 앱에 따라 확인 화면이 표시됩니다.

우르르는 복제 공간 수에 고정 상한을 두지 않습니다. 추가할 수 있는 공간 수는 기기의 저장 공간과 메모리에 영향을 받습니다.

## 빌드

JDK 21, Android SDK 37, NDK 30.0.16248370이 필요합니다. Gradle Wrapper로 APK를 빌드합니다.

```sh
./gradlew :app:assembleRelease
```

릴리스 APK는 `app/build/outputs/apk/release/`에, 디버그 APK(`./gradlew :app:assembleDebug`)는 `app/build/outputs/apk/debug/`에 생성됩니다. 범용 APK에는 ARM64와 ARMv7 라이브러리가 포함됩니다.

## 기반 코드

우르르는 Blacks BlackBox를 바탕으로 합니다. 원본의 [Apache 2.0 라이선스](LICENSE)를 확인할 수 있습니다.

- Black00Z - Blacks BlackBox
- ALEX5402 - NewBlackbox
- asLody - VirtualApp
- didi - VirtualAPK
- jmpews - Dobby
- hexhacking - xDL
- CodingGay - BlackReflection
- tiann - FreeReflection
