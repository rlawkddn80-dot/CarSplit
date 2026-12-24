# CarSplit (카분할) — 카블릿 자동 2:1 분할 실행 앱

AutoStart Plus와 연동하여 차량 시동 후 **왼쪽 2/3(카카오내비) + 오른쪽 1/3(YouTube Music)** 분할 화면을 자동으로 띄워주는 안드로이드 13 카블릿 전용 앱입니다.

## 주요 기능
- **아이콘 2개 분리:**
  - `카분할 실행`: 실행 즉시 설정된 좌/우 앱을 분할 화면으로 띄우고 자동 종료 (**AutoStart Plus에 이 앱을 지정**)
  - `카분할 설정`: 언제든 좌/우 앱 변경, 2:1 비율 자동 조절, 분할 방식, 대기시간 설정 및 즉시 테스트
- **기본값 자동 세팅:** 왼쪽 `카카오내비(com.locnall.KimGiSa)`, 오른쪽 `YouTube Music(com.google.android.apps.youtube.music)`
- **3가지 분할 엔진:** 안드로이드 13 기본 분할(`LAUNCH_ADJACENT`) + 접근성 강제 분할 자동 폴백
- **자동 2:1 비율 드래그:** 분할 후 중앙 경계선을 67%(2:1) 위치로 자동 스와이프 (카블릿이 비율을 자체 기억하는 경우 스위치 OFF 가능)

---

## PC 프로그램 설치 없이 GitHub에서 APK 파일 만들기 (가장 쉬운 방법)
1. [GitHub](https://github.com) 로그인 후 우측 상단 `+` → **New repository** 클릭 (이름 예: `CarSplit`, Private/Public 자유)
2. 생성된 저장소에서 **uploading an existing file** 클릭 후, 압축을 푼 `CarSplit` 폴더 **안의 모든 파일과 폴더(`.github`, `app`, `gradle`, `build.gradle`, `settings.gradle`, `gradle.properties`)** 를 드래그해서 올리고 **Commit changes** 클릭
   - 주의: `.github` 폴더가 숨김 파일로 보이지 않을 수 있으니 탐색기에서 '숨긴 항목' 표시를 켜서 꼭 함께 올려주세요.
3. 상단 **Actions** 탭 클릭 → `Build CarSplit APK` 실행 완료(약 1~2분) 대기
4. 완료된 항목을 클릭 → 하단 **Artifacts** 에서 `CarSplit-APK` 다운로드 후 압축을 풀면 `CarSplit-v1.0.apk` 완성!

## Android Studio로 직접 빌드하는 경우
1. Android Studio에서 압축을 푼 `CarSplit` 폴더 열기
2. Gradle 동기화 완료 후 상단 메뉴 `Build` → `Build Bundle(s) / APK(s)` → `Build APK(s)` 클릭
3. `app/build/outputs/apk/debug/app-debug.apk` 파일을 카블릿으로 복사해 설치

---

## 카블릿 초기 세팅 방법 (최초 1회)
1. `CarSplit-v1.0.apk`를 카블릿에 설치합니다.
2. **`카분할 설정`** 앱을 실행합니다.
   - 왼쪽(카카오내비), 오른쪽(YouTube Music)이 제대로 잡혀 있는지 확인합니다.
   - 2:1 비율 자동 조절이나 강제 분할을 쓰려면 **[접근성 설정 열기]** → 설치된 앱 → **`카분할 자동 비율/분할 도우미`** 를 켭니다.
3. 우측 상단 **[지금 분할 테스트]** 를 눌러 정상적으로 2:1 분할이 되는지 확인합니다.
4. 하단 **[설정 저장]** 을 누릅니다.
5. **AutoStart Plus** 앱에서 기존 카카오내비 대신 **`카분할 실행`** 앱을 10초 지연 실행으로 지정합니다.
