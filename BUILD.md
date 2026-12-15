# 우르르 Android 빌드

Gradle 프로젝트 이름은 Ururu입니다. 기존 APK를 내려받거나 분해하는 단계는 없습니다. 앱과 엔진을 각각 컴파일합니다.

| 경로 | 내용 |
| --- | --- |
| `app/src/main/java/app/ururu/ui/` | 홈, 복제본 관리, 웹 앱, 업데이트, 실행 화면 |
| `app/src/main/AndroidManifest.xml` | 앱 ID, 버전, 권한과 구성 요소 |
| `app/src/main/assets/` | 한국어 이용약관, 개인정보 처리방침, 로고 |
| `app/src/main/res/` | 런처 아이콘 |
| `engine/src/main/` | 로컬 엔진의 Smali, XML 리소스, ARM64 네이티브 라이브러리 |
| `tools/` | 엔진 컴파일, 앱 패키징, 서명과 검증 |

## 빌드 환경

macOS에서 JDK 21, Android SDK Platform 35, Build Tools 37.0.0, Python 3, zip을 사용합니다. `JAVA_HOME`과 `ANDROID_HOME`을 지정하고 JDK의 bin 디렉터리를 PATH에 추가합니다.

엔진은 기존 앱에서 복원한 Smali와 리소스를 사용하며 네이티브 엔진의 C++ 소스는 없습니다. 공개 저장소에는 엔진 파일과 컴파일 도구, 서명 키를 포함하지 않습니다. 새 환경에는 별도로 보관하는 `engine/src/main/` 전체와 APKEditor 1.4.9가 필요합니다. 컴파일 도구는 `tools/APKEditor.jar`에 두거나 `APKEDITOR_JAR`로 지정합니다. Gradle에서 사용자 정의 작업으로 XML과 Smali를 컴파일한 뒤 Java 화면을 D8으로 빌드합니다.

## 실행

```sh
./gradlew clean :app:assembleUnsigned
./gradlew :app:assembleRelease
```

결과물은 `app/build/outputs/apk/` 아래에 생성됩니다. 서명하지 않은 `Ururu-unsigned.apk`는 검사용입니다. 배포용 `Ururu-v2-Linear-arm64.apk`는 기존 배포 인증서와 일치해야 합니다. 서명 파일은 로컬의 `.signing/release.p12`와 `.signing/release.pass`를 사용합니다. 다른 경로를 쓰려면 `URURU_KEYSTORE`와 `URURU_PASSWORD_FILE`을 지정합니다.

## 업데이트 호환성

- 앱 ID는 `app.ururu.v2.cloneclient`로 유지합니다. 기존 사용자에게 설치할 때 앱을 삭제하거나 저장공간을 초기화하지 마세요.
- 버전 이름은 매니페스트에서 변경합니다. 앱 정보에 쓰는 버전도 여기서 생성됩니다. 이전 버전으로 돌아갈 수 있도록 데이터 형식이 호환되는 동안 버전 코드는 7014를 유지합니다.
- GitHub 릴리스 태그는 버전 이름 앞에 v를 붙입니다. 본문에 `버전 코드 7014`를 적고 배포용 파일 이름을 유지합니다.
- 배포 전에는 기존 버전 위에 설치해 복제본 재실행과 6번째 이후 추가 복제, 웹 앱 프로필, 이용약관, 업데이트 목록을 확인합니다.

## 릴리스 식별자 일관성

버전 이름·버전 코드·패키지는 `app/src/main/AndroidManifest.xml` 한 곳이 기준입니다. 앱 정보 화면의 버전은 `tools/verify.py`가 이 매니페스트에서 생성하고(`BuildInfo.java`), 배포 문서(`README.md`, `GUIDE.md`, `docs/index.html`)의 버전 배지·다운로드·릴리스 링크·APK SHA-256은 `tools/release.py`가 맞춥니다. 저장소 상수는 `tools/release.py`의 `REPO`와 `APK_NAME`뿐입니다.

- `python3 tools/release.py check` — 문서가 매니페스트 버전과 다르거나, 빌드된 릴리스 APK가 있는데 문서의 SHA-256과 다르면 실패합니다.
- `python3 tools/release.py sync` — 매니페스트 버전과 빌드된 APK로 문서를 다시 씁니다. `tools/package.sh`의 Release 단계가 서명 APK를 만든 뒤 자동으로 실행하므로, `./gradlew :app:assembleRelease` 한 번이면 문서가 그 APK와 일치합니다.

과거 버전을 가리키는 본문(예: "7.2.0부터")은 `vX.Y.Z` 또는 백틱 `` `X.Y.Z` `` 형식이 아니라서 바뀌지 않습니다.

### 버전 올리기

1. `AndroidManifest.xml`의 `versionName`을 올립니다. (데이터 형식이 호환되면 `versionCode` 7014 유지)
2. `./gradlew :app:assembleRelease` — 서명 APK를 만들고 문서를 그 APK에 맞춰 갱신합니다.
3. 바뀐 문서와 함께 커밋하고, GitHub에 `v<버전>` 태그로 릴리스를 만들어 `app/build/outputs/apk/Ururu-v2-Linear-arm64.apk`를 올립니다. 문서의 다운로드 링크와 SHA-256이 이 파일과 일치합니다.
