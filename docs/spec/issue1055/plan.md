# 계획: [Bug] 다크 모드에서 bottom sheet를 열면 system bar가 light 모양으로 바뀜 (#1055)

- 이슈: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1055
- 요구사항: docs/spec/issue1055/requirements.md
- 목업: 없음
- 생성일: 2026-12-26
- 최종 수정일: 2026-12-27

## 배경 및 목표

다크 모드에서 Planeat bottom sheet를 열면 status bar와 navigation bar가 light 모양으로 바뀐다. sheet가 열려 있는 동안 두 system bar가 현재 테마에 맞게 보이도록 고친다.

### 원인

material3 1.5.0 소스(`ModalBottomSheet.kt`, `ModalBottomSheet.android.kt`, `ColorScheme.kt`)를 읽어 확인했다. 실행해서 확인하지는 않았다.

1. `ModalBottomSheet`의 `contentColor` 기본값은 `contentColorFor(containerColor)`이다.
2. `contentColorFor`는 `MaterialTheme.colorScheme`에 일치하는 색이 없으면 `LocalContentColor.current`를 반환한다. `bgDialogSurface`(`#F0F0F0` / `#242525`)는 일치하는 색이 없다.
3. sheet의 dialog window는 `properties`에 지정이 없으면 `isAppearanceLightStatusBars`와 `isAppearanceLightNavigationBars`를 모두 `contentColor.isDark()`로 정한다.
4. 따라서 `LocalContentColor`가 검정이면 다크 모드에서도 light appearance가 적용된다.

## 요구사항

| ID | 내용 | 담당 작업 |
|----|------|-----------|
| FR-1 | sheet가 열려 있는 동안 status bar가 light / dark 모드에서 현재 테마에 맞는다. | 작업 1 |
| FR-2 | sheet가 열려 있는 동안 navigation bar가 light / dark 모드에서 현재 테마에 맞는다. | 작업 1 |
| FR-3 | `BasePlaneatBottomSheet` / `PlaneatBottomSheet`의 모든 호출부에 적용된다. | 작업 1 |
| FR-4 | `PlaneatDialog`, `PlaneatDropdownMenu`, 태그 편집 dialog를 확인하고, 같은 문제가 있으면 수정한다. | 작업 2 |
| FR-5 | Material `colorScheme`이 Planeat 색을 사용하고, 기본 content color가 `content1`이다. | 작업 4 |
| NFR-1 | 화면 회귀 확인은 사용자가 따로 요청할 때 수행한다. UI 자동화 테스트는 추가하지 않는다. | 검증 |

## 설계

### 수정 위치

`core/designsystem/src/main/kotlin/com/nlab/reminder/core/designsystem/component/BasePlaneatBottomSheet.kt`의 `ModalBottomSheet` 호출에 다음 인자를 추가한다.

```kotlin
contentColor = PlaneatTheme.colors.content1,
```

- `content1`은 다크 모드에서 흰색, 라이트 모드에서 `#393939`이다. 따라서 `contentColor.isDark()`가 다크 모드에서 `false`, 라이트 모드에서 `true`가 되어 두 system bar가 테마를 따른다.
- 공통 컴포넌트 한 곳을 고치므로 모든 호출부에 적용된다. 현재 호출 경로는 `TagDeleteBottomSheet` → `PlaneatBottomSheet` → `BasePlaneatBottomSheet` 하나이다.
- sheet의 기본 content color가 `content1`로 바뀐다 (허용된 변경). `PlaneatBottomSheet`의 제목, 본문, 버튼은 색을 명시하고 있어 영향이 없다.
- 함수 시그니처는 바꾸지 않는다.

### 채택하지 않은 방법

`ModalBottomSheetProperties`에 `isAppearanceLightStatusBars` / `isAppearanceLightNavigationBars`를 직접 지정하는 방법은 쓰지 않는다. `PlaneatTheme`이 다크 여부를 노출하지 않아 별도의 판별이 필요하고, 인자 하나를 추가하는 방법보다 변경이 커진다.

### 근본 원인 수정 (FR-5)

`PlaneatTheme`이 `MaterialTheme`에 `colorScheme`을 넘기지 않아, 다크 모드에서도 Material의 light 기본색이 쓰였다.

- `theme/MaterialColorScheme.kt`의 `PlaneatColorScheme.toMaterialColorScheme(isDarkTheme)`: 테마에 맞는 Material 기본 색 구성에서 `primary`, `onPrimary`, `error`, `background`, `onBackground`, `surface`, `onSurface`, `onSurfaceVariant`, `surfaceContainerLow`, `surfaceContainer`, `outline`, `outlineVariant`를 Planeat 색으로 바꾼다.
- `PlaneatTheme`은 `LocalContentColor`에 `content1`을 제공한다.
- `BasePlaneatBottomSheet`의 `contentColor` 인자는 의도를 드러내기 위해 유지한다.

### 다른 overlay (FR-4)

`requirements.md`의 소스 분석(Compose UI 1.13.1 / material3 1.5.0, 실행 확인 없음)에서는 `PlaneatDialog`, `PlaneatDropdownMenu`, 태그 편집 dialog(`TagEditTaskSelectionDialog`, `TagRenameDialog`, `TagMergeDialog`)에 같은 문제가 발견되지 않았다. 현재 수정 대상은 없으며, 실제 화면은 확인되지 않았으므로 PR의 수동 확인 항목에 넣는다.

## 작업 목록

### 공통 제약 (구현자, 리뷰어, 검증자 모두에게 적용)

- **`adb`, 에뮬레이터, Maestro(Maestro MCP 도구 포함)를 사용하지 않는다.** 기기에서 다른 작업이 실행 중이다.
- 기기가 필요한 Gradle 작업(`connectedAndroidTest`, `installDebug` 등)을 실행하지 않는다.
- UI 확인은 직접 하지 않고 PR의 수동 확인 항목으로 남긴다. 실행하지 않은 확인을 통과로 기록하지 않는다.

### 작업

1. `BasePlaneatBottomSheet`의 `ModalBottomSheet`에 `contentColor = PlaneatTheme.colors.content1`을 전달한다.
   - **Verify**: `./gradlew :core:designsystem:compileDebugKotlin`이 성공하고, diff가 해당 파일의 인자 추가에 한정된다.
2. overlay 확인 결과(FR-4)를 PR 설명에 기록한다. 위 "다른 overlay" 내용과, 소스 분석일 뿐 화면은 확인하지 않았다는 점을 함께 적는다.
   - **Verify**: PR 설명에 `PlaneatDialog`, `PlaneatDropdownMenu`, 태그 편집 dialog의 결과가 각각 있다. 코드에서 `PlaneatDialog` / `PlaneatDropdownMenu`에 window나 system bar 설정이 없음을 다시 확인한다.
3. PR 설명에 아래 "수동 확인 항목"을 체크되지 않은 상태로 적는다.
   - **Verify**: PR 설명에 수동 확인 항목이 모두 있고, 기기 검증을 하지 않았다고 명시되어 있다.
4. 색 매핑과 루트 content color를 적용한다. 매핑 unit test를 먼저 작성한다.
   - **Verify**: `./gradlew testDebugUnitTest :app:assembleDebug`가 성공하고, 에뮬레이터에서 light / dark 화면을 확인한다 (2026-12-27 사용자 요청).

## 검증

testStrategy: unit

- 색 매핑은 `MaterialColorSchemeKtTest`로 검증한다. `core:designsystem`에는 jacoco plugin이 없어 CI의 coverage task에는 포함되지 않는다.
- UI 자동화 테스트는 추가하지 않는다. system bar 모양은 dialog window의 속성이다.
- 기존 unit test와 빌드로 회귀를 확인한다.

```bash
./gradlew :core:designsystem:testDebugUnitTest :core:component:tag:testDebugUnitTest
./gradlew :app:assembleDebug
```

- unit test는 system bar 모양을 검증하지 않는다. 화면은 2026-12-27에 API 35 에뮬레이터(3-button navigation)에서 확인했다.
- **구현자, 리뷰어, 검증자는 `adb`, 에뮬레이터, Maestro를 사용하지 않는다.** UI 검증은 PR의 수동 확인 항목으로 남기며, 사용자가 요청할 때 수행한다.

### 수동 확인 항목 (PR에 기록)

- [ ] 다크 모드: 태그 삭제 bottom sheet를 열어도 status bar의 아이콘과 시계가 밝은 색으로 보인다.
- [ ] 다크 모드: 태그 삭제 bottom sheet를 열어도 navigation bar가 밝게 바뀌지 않는다 (3-button navigation).
- [ ] 라이트 모드: 태그 삭제 bottom sheet를 열어도 status bar와 navigation bar가 라이트 테마의 모양을 유지한다.
- [ ] light / dark 모드: `PlaneatDialog`를 쓰는 태그 편집 dialog와 `PlaneatDropdownMenu`를 열었을 때 system bar가 현재 테마에 맞게 보인다.

---

## 변경 이력

| 날짜 | 변경 내용 | 출처 |
|------|-----------|------|
| 2026-12-26 | 최초 작성 | requirements.md, 사용자 결정 (기기 검증 보류) |
| 2026-12-27 | 근본 원인 수정(FR-5, 작업 4) 추가, 에뮬레이터 확인 반영 | 사용자 결정 |
