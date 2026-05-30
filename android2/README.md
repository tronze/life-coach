# Health Connect Viewer

Kotlin, Jetpack Compose, Material 3 기반의 Health Connect 데이터 열람 앱입니다. Health Connect에서 읽을 수 있는 피트니스/웰니스 record 타입을 카탈로그로 보여주고, 권한이 승인된 타입은 최근 30일의 원본 샘플 데이터를 확인할 수 있습니다.

## 주요 기능

- Health Connect 설치/지원 상태 표시
- 전체, 카테고리별, 개별 데이터 타입 권한 요청
- 30일 이전 데이터 접근을 위한 `READ_HEALTH_DATA_HISTORY` 권한 요청
- 활동, 신체 측정, 수면, 바이탈, 영양/수분, 생리/주기, 웰니스 데이터 타입 표시
- 각 데이터 타입의 설명, 단위, 권한 상태, 웨어러블/외부 기기 필요 가능성 표시
- 최근 record의 시간, 값 요약, 출처 앱, 기록 방식, 기기 정보, 원본 요약 표시
- Health Connect 설정 및 설치/업데이트 화면 진입
- Health Connect 권한 화면에 앱이 표시되도록 권한 rationale activity와 permission usage alias 선언

## 구현 메모

- Health Connect provider package: `com.google.android.apps.healthdata`
- 앱 ID: `com.iljo.healthviewer`
- 최소 SDK: 28
- Target/Compile SDK: 36
- Health Connect client: `androidx.health.connect:connect-client:1.1.0`

개인 의료 기록(Personal Health Record/FHIR) API는 Health Connect의 별도 experimental API와 의료 데이터 권한 흐름이 필요합니다. 이 앱은 일반 Health Connect fitness/wellness record 타입 열람에 초점을 둡니다.

## 빌드

Android Studio에서 `/android2`를 열어 실행하거나, Gradle 9.1.0 이상으로 다음을 실행합니다.

```bash
gradle :app:assembleDebug
```

현재 환경에서는 아래 명령으로 빌드를 검증했습니다.

```bash
/Users/tronze/.gradle/wrapper/dists/gradle-9.1.0-bin/9agqghryom9wkf8r80qlhnts3/gradle-9.1.0/bin/gradle :app:assembleDebug
```

## 실제 기기 확인

1. Android 14 이상 기기 또는 Health Connect 앱이 설치된 Android 9 이상 기기에서 실행합니다.
2. 앱 첫 화면에서 `전체 권한 요청` 또는 카테고리별 권한 요청을 누릅니다.
3. Health Connect 권한 화면에서 읽기 권한을 승인합니다.
4. 목록에서 데이터 타입을 선택해 최근 record 샘플을 확인합니다.
5. Health Connect 설정의 앱 권한 목록에 `Health Connect Viewer`가 표시되는지 확인합니다.
