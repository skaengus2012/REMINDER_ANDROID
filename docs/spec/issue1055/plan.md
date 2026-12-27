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
| NFR-1 | 화면 회귀 확인은 사용자가 요청할 때 수행한다. 새 자동화 테스트는 추가하지 않는다. | 검증 |

## 설계

### 수정 위치

`core/designsystem/.../component/BasePlaneatBottomSheet.kt`의 `ModalBottomSheet`에는 `containerColor`와 `contentColor`를 지정하지 않는다. 아래 "근본 원인 수정"의 `colorScheme`에 따라 기본값이 정해진다.

- 배경색 기본값 `surfaceContainerLow`는 `bgDialogSurface`이다.
- content color 기본값은 `onSurface`, 즉 `content1`이므로 두 system bar가 테마를 따른다.
- `scrimColor`는 Material 기본값과 투명도가 달라 계속 지정한다.

### 채택하지 않은 방법

`ModalBottomSheetProperties`에 system bar 모양을 직접 지정하거나, `ModalBottomSheet`에 `contentColor`만 전달하는 방법은 쓰지 않는다. 테마의 색 구성이 잘못된 근본 원인이 남는다.

### 근본 원인 수정 (FR-5)

`PlaneatTheme`이 `MaterialTheme`에 `colorScheme`을 넘기지 않아, 다크 모드에서도 Material의 light 기본색이 쓰였다.

- `theme/MaterialColorScheme.kt`의 `LightMaterialColorScheme`, `DarkMaterialColorScheme`: `lightColorScheme` / `darkColorScheme`에 `primary`, `onPrimary`, `error`, `background`, `onBackground`, `surface`, `onSurface`, `onSurfaceVariant`, `surfaceContainerLow`, `surfaceContainer`, `outline`, `outlineVariant`를 `LightPlaneatColorScheme` / `DarkPlaneatColorScheme`의 색으로 지정한다. `surfaceTint`는 builder 기본값에 따라 `primary`를 따른다.
- `PlaneatTheme`은 테마에 맞는 구성을 골라 `MaterialTheme`에 넘긴다.
- `PlaneatTheme`은 `LocalContentColor`에 `content1`을 제공한다.

### 다른 overlay (FR-4)

`requirements.md`의 소스 분석(Compose UI 1.13.1 / material3 1.5.0, 실행 확인 없음)에서는 `PlaneatDialog`, `PlaneatDropdownMenu`, 태그 편집 dialog(`TagEditTaskSelectionDialog`, `TagRenameDialog`, `TagMergeDialog`)에 같은 문제가 발견되지 않았다. 현재 수정 대상은 없으며, 실제 화면은 확인되지 않았으므로 PR의 수동 확인 항목에 넣는다.

## 작업 목록

### 작업

1. `PlaneatTheme`에 색 매핑과 루트 content color를 적용한다.
2. `BasePlaneatBottomSheet`에서 `containerColor`, `contentColor` 인자를 제거한다.
3. overlay 확인 결과(FR-4)와 화면 확인 결과를 PR 설명에 기록한다.
   - **Verify**: `./gradlew testDebugUnitTest :app:assembleDebug`가 성공하고, 에뮬레이터에서 light / dark 화면을 확인한다.

## 검증

- 새 자동화 테스트는 추가하지 않는다. 기존 unit test와 빌드로 회귀를 확인한다.

```bash
./gradlew testDebugUnitTest :app:assembleDebug
```

- 화면은 2026-12-27에 API 35 에뮬레이터(3-button navigation)에서 확인했다.

### 수동 확인 항목

- [x] 다크 모드: 태그 삭제 bottom sheet를 열어도 status bar의 아이콘과 시계가 밝은 색으로 보인다.
- [x] 다크 모드: 태그 삭제 bottom sheet를 열어도 navigation bar가 밝게 바뀌지 않는다.
- [x] 라이트 모드: 태그 삭제 bottom sheet를 열어도 status bar와 navigation bar가 라이트 테마의 모양을 유지한다.
- [x] light / dark 모드: 태그 편집 dialog와 `PlaneatDropdownMenu`를 열었을 때 system bar가 현재 테마에 맞게 보인다. `PlaneatDropdownMenu`는 앱 화면에서 쓰이지 않아 임시 debug Activity로 확인했다.

---

## 변경 이력

| 날짜 | 변경 내용 | 출처 |
|------|-----------|------|
| 2026-12-26 | 최초 작성 | requirements.md, 사용자 결정 (기기 검증 보류) |
| 2026-12-27 | 근본 원인 수정(FR-5, 작업 4) 추가, 에뮬레이터 확인 반영 | 사용자 결정 |
| 2026-12-27 | unit test와 bottom sheet의 색 인자 제거, 작업 목록과 검증을 현재 상태로 정리 | PR #1056 리뷰, 사용자 결정 |
| 2026-12-27 | 색 구성을 매핑 함수 대신 light / dark 최상위 `val`로 선언 | PR #1056 리뷰, 사용자 결정 |
