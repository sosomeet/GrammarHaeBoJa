# 그래머해보자

홈 화면에서 좌우로 밀거나 상단 탭을 눌러 문법집과 문제집을 전환합니다. 문법집에서 Summit 2 Unit 1~10을 읽을 수 있습니다. 문제집을 열면 선택 시험의 Day 범위와 최대 문제 수를 설정할 수 있습니다. 가져온 문제집은 기기에 저장됩니다.

## Excel 양식

첫 번째 시트의 첫 번째 행에 아래 열을 순서대로 입력하고, 한 행에 한 문제씩 작성합니다. 파일을 `.xlsx`로 저장한 뒤 앱에서 **Excel 문제집 불러오기**를 누릅니다.

| 문제 | 선지1 | 해설1 | 선지2 | 해설2 | 선지3 | 해설3 | 선지4 | 해설4 | 정답 | Day |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| She ___ to school every day. | go | 주어가 3인칭 단수입니다. | goes | 현재 시제에서 3인칭 단수 주어와 함께 goes를 씁니다. | going | 진행형에는 be동사가 필요합니다. | gone | 과거분사만으로는 문장의 동사가 될 수 없습니다. | 2 | 1 |

정답은 선지 번호 `1`부터 `4`까지 입력합니다. Day에 `1` 또는 `Day 1`을 입력하면 같은 그룹에 포함됩니다. 해설 열은 양식에 유지하고, 각 해설 칸은 비워도 됩니다. 선지를 선택하면 정오답과 작성된 해설이 표시됩니다.

## 빌드

Windows에서 [Build_GrammarHaeBoJa.bat](APK_Builder/Build_GrammarHaeBoJa.bat)을 더블클릭하면 Android Studio를 열지 않고도 현재 소스로 디버그 APK를 빌드할 수 있습니다. 완료된 APK는 빌더 폴더에 `GrammarHaeBoJa-debug.apk`로 저장됩니다. 이전 APK, 빌드 로그, SHA-256이 기록된 빌드 정보도 같은 폴더에서 확인할 수 있습니다.

빌더에는 JDK 17과 Android SDK Platform 32가 필요합니다. 다른 폴더에서 빌더를 실행하려면 `APK_Builder` 폴더를 함께 옮기고, 처음 실행할 때 Android 프로젝트 폴더를 입력하세요.

Android Studio에서 이 폴더를 열어 실행하거나 JDK 17과 Android SDK Platform 32가 설치된 환경에서 다음 명령을 실행합니다.

```powershell
.\gradlew.bat :app:assembleDebug
```

APK 경로는 `app/build/outputs/apk/debug/app-debug.apk`입니다.
