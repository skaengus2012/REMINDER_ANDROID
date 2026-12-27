# 요구사항 분석: [Bug] 다크 모드에서 bottom sheet를 열면 system bar가 light 모양으로 바뀜 (#1055)

- 이슈: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1055
- 상위 이슈: 없음
- 라벨: bug, Compose
- 생성일: 2026-12-26
- 최종 수정일: 2026-12-27
- 분석 기준 시점: 2026-12-26T14:01:22Z

## 배경 및 문제

다크 모드에서 Planeat bottom sheet를 열면 system bar의 모양이 바뀐다.

- navigation bar가 밝게 바뀐다.
- status bar의 아이콘과 시계가 어둡게 바뀌어, 어두운 배경에서 보이지 않는다.

재현 절차 (API 35 에뮬레이터, 3-button navigation):

1. 다크 모드를 켠다.
2. Home에서 태그를 길게 누르고 삭제를 선택한다.
3. 삭제 bottom sheet가 열리면서 system bar가 바뀐다.

이슈 본문은 `core:designsystem`이 `master`에서도 동일하므로 `BasePlaneatBottomSheet` / `PlaneatBottomSheet`의 모든 호출부가 영향을 받는다고 적고 있다. #1012를 테스트하던 중 발견되었다.

## 목표

Planeat bottom sheet가 열려 있는 동안 status bar와 navigation bar가 현재 테마에 맞게 보인다. 다른 overlay에도 같은 문제가 있으면 함께 해결한다.

## 범위

### 포함
- Planeat bottom sheet가 열려 있는 동안의 status bar, navigation bar 모양 (light / dark 모드 모두)
- `BasePlaneatBottomSheet` / `PlaneatBottomSheet`를 사용하는 모든 bottom sheet (현재는 태그 삭제 sheet)
- sheet의 기본 content color가 Planeat 테마(`content1`)를 따르도록 바뀌는 것 (허용)
- `PlaneatDialog`, `PlaneatDropdownMenu`, 태그 편집 dialog에 같은 system bar 문제가 있는지 확인하고, 있으면 이번 PR에서 수정
- 근본 원인 수정: `PlaneatTheme`이 Planeat 색을 Material `colorScheme`에 연결하고, 루트의 기본 content color를 `content1`로 지정

### 제외
- 새 자동화 테스트 추가

## 기능 요구사항

| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | Planeat bottom sheet가 열려 있는 동안 status bar는 light / dark 모드 각각에서 현재 테마에 맞는 모양이어야 한다. | 본문 (Needs, Expected) |
| FR-2 | Planeat bottom sheet가 열려 있는 동안 navigation bar는 light / dark 모드 각각에서 현재 테마에 맞는 모양이어야 한다. | 본문 (Needs, Expected) |
| FR-3 | FR-1, FR-2는 `BasePlaneatBottomSheet` / `PlaneatBottomSheet`의 모든 호출부에 적용되어야 한다. | 본문 (Needs, 영향 범위 설명) |
| FR-4 | `PlaneatDialog`, `PlaneatDropdownMenu`, 태그 편집 dialog에 같은 system bar 문제가 있는지 확인하고, 있으면 이번 PR에서 수정해야 한다. 현 단계의 확인은 소스 분석으로 할 수 있다. | 사용자 결정 (2026-12-26) |
| FR-5 | `PlaneatTheme`의 Material `colorScheme`은 light / dark 모드에 맞는 Planeat 색을 사용하고, 색을 지정하지 않은 content의 기본색은 `content1`이어야 한다. | 사용자 결정 (2026-12-27) |

## 비기능 요구사항

| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 회귀 확인은 스크린샷을 사용한 수동 / UI QA로 하며, 사용자가 요청할 때 수행한다. 새 자동화 테스트는 요구하지 않는다. | 사용자 결정 (2026-12-26, 2026-12-27) |

## 인수 조건

화면에서 확인하는 항목은 2026-12-27에 API 35 에뮬레이터에서 확인했다.

- [x] 다크 모드에서 태그 삭제 bottom sheet를 열어도 status bar의 아이콘과 시계가 밝은 색으로 유지되어 보인다.
- [x] 다크 모드에서 태그 삭제 bottom sheet를 열어도 navigation bar가 밝게 바뀌지 않는다.
- [x] 라이트 모드에서 태그 삭제 bottom sheet를 열었을 때 status bar와 navigation bar가 라이트 테마의 모양을 유지한다.
- [x] `PlaneatDialog`, `PlaneatDropdownMenu`, 태그 편집 dialog의 확인 결과가 기록되어 있고, 같은 문제가 발견된 곳은 이번 PR에서 수정되어 있다.
- [x] 색 인자를 지정하지 않은 bottom sheet가 light / dark 모드에서 Planeat 배경색을 사용하고, system bar가 테마에 맞는다.

## 영향 범위

현재 코드:

- `PlaneatTheme`(`theme/Theme.kt`)의 변경은 앱 전체에 적용된다. 기본색을 쓰는 Material 컴포넌트 중 매핑한 role은 Planeat 색을, 나머지는 테마에 맞는 Material 기본색을 쓴다.
- `BasePlaneatBottomSheet`는 `containerColor`와 `contentColor`를 지정하지 않고 테마의 기본값을 사용한다.

수정 전 코드에서 확인한 내용:

- `core/designsystem/src/main/kotlin/com/nlab/reminder/core/designsystem/component/BasePlaneatBottomSheet.kt`: `ModalBottomSheet`에 `containerColor`와 `scrimColor`만 전달하며, `contentColor`와 `properties`는 전달하지 않는다.
- `core/designsystem/src/main/kotlin/com/nlab/reminder/core/designsystem/component/PlaneatBottomSheet.kt`: `BasePlaneatBottomSheet`를 사용한다. 제목, 본문, 버튼의 글자색은 명시적으로 지정되어 있다.
- `core/component/tag/src/main/kotlin/com/nlab/reminder/core/component/tag/edit/ui/compose/TagDeleteBottomSheet.kt`: `PlaneatBottomSheet`의 유일한 호출부이다.

원인 확인 (material3 1.5.0 소스를 읽은 결과이며, 실행해서 확인하지는 않음):

- `ModalBottomSheet`의 `contentColor` 기본값은 `contentColorFor(containerColor)`이다.
- system bar의 light appearance 값은 `properties`에 지정이 없으면 `contentColor.isDark()`로 정해진다.
- `bgDialogSurface`(`#F0F0F0` / `#242525`)는 Material color scheme에 해당하는 색이 없으면 `LocalContentColor`로 대체된다. 이슈의 추정대로 검정이 되면, 다크 모드에서도 light appearance가 적용된다.

다른 overlay 확인 (FR-4, Compose UI 1.13.1 / material3 1.5.0 소스 분석이며 실행해서 확인하지는 않음):

- `PlaneatDialog`: Compose `Dialog`를 사용한다. `AndroidDialog.android.kt`에는 `contentColor`나 system bar appearance를 지정하는 코드가 없어, bottom sheet와 같은 원인은 없다. dialog window의 system bar 속성은 Android 테마를 따르며, 앱 테마는 DayNight 기반이고 `windowLightStatusBar` / `windowLightNavigationBar`를 `true`로 지정하는 것은 `values/themes.xml`(라이트)뿐이다.
- 태그 편집 dialog (`TagEditTaskSelectionDialog`, `TagRenameDialog`, `TagMergeDialog`): 모두 `PlaneatDialog`를 사용하며 별도의 window 설정이 없다.
- `PlaneatDropdownMenu`: material3 `DropdownMenu`(Compose `Popup`)를 사용한다. `AndroidPopup.android.kt`와 `AndroidMenu.android.kt`에 system bar appearance를 지정하는 코드가 없다.
- 결론: 소스 분석에서는 같은 문제가 발견되지 않아, 현재로서는 추가 수정 대상이 없다. 플랫폼이 적용하는 dialog 테마 속성과 실제 화면은 확인하지 않았으므로 QA에서 확인한다.

## 미해결 질문

해당 없음

## 충돌 및 참고 사항

- 댓글이 없어 본문과 댓글 사이의 충돌은 없다.
- 이슈의 "Suspected cause"와 `contentColor` 전달 방법은 검증되지 않은 제안이므로 요구사항으로 다루지 않았다.
- `contentColor`를 전달해 sheet의 기본 content color가 `content1`로 바뀌는 것은 허용된다 (사용자 결정, 2026-12-26). 구현 방법을 이것으로 한정하는 결정은 아니다.

---

## 변경 이력

| 날짜 | 변경 내용 | 출처 |
|------|-----------|------|
| 2026-12-26 | 최초 작성 | 본문 |
| 2026-12-26 | content color 변경 허용, FR-4와 NFR-1 추가, 기기 검증 보류와 자동화 테스트 제외 반영, overlay 소스 분석 결과 추가, 미해결 질문 4건 해소 | 사용자 결정 |
| 2026-12-27 | 근본 원인 수정(FR-5)을 범위에 추가, 색 매핑 unit test 포함 | 사용자 결정 |
| 2026-12-27 | 색 매핑 unit test를 제외, 에뮬레이터 확인 결과 반영 | PR #1056 리뷰, 사용자 결정 |
