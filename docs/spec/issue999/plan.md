# Plan: [Task] Replace custom @Previews with Compose built-in multipreview annotations (#999)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/999
- Requirements: docs/spec/issue999/requirements.md
- Created: 2026-12-17
- Last Updated: 2026-12-17

## Context/Goals
모든 preview가 커스텀 `@Previews`(360x640dp light/dark) 하나를 써서, 화면 preview에서 다른 화면 크기의 layout을 확인할 수 없고 이름만으로는 무엇이 달라지는지 알 수 없다. component preview는 `ComponentPreviews`, 화면 preview는 `DevicePreviews`로 나누고 `@Previews`를 없앤다. preview annotation만 바뀌며 실행되는 앱의 동작과 화면은 바뀌지 않는다.

이슈 본문과 `requirements.md`가 다른 부분은 `requirements.md`를 따른다.

## Requirements
`requirements.md`의 ID를 그대로 쓴다.

- FR-1: component preview 20개의 `@Previews`를 `@ComponentPreviews`로 교체한다.
- FR-2: `HomeContentsPreview`, `AllScreenPreview`의 `@Previews`를 `@DevicePreviews`로 교체한다.
- FR-3: 기존 `Box(Modifier.background(...))` wrapper는 그대로 두고 새 wrapper는 추가하지 않는다.
- FR-4: `@Previews` 선언과 참조(import 포함)를 남기지 않는다.
- FR-6: `ComponentPreviews` = light(`UI_MODE_NIGHT_NO`) + dark(`UI_MODE_NIGHT_YES`), `showBackground = true`, `device` 지정 없음.
- FR-7: `DevicePreviews` = `@PreviewScreenSizes` + phone dark `@Preview`(`UI_MODE_NIGHT_YES`, `showSystemUi = true`) 1개.
- FR-8: `:core:androidx:compose:ui-tooling-preview` 모듈을 유지한다.
- FR-9: `AGENTS.md` module tree의 `ui-tooling-preview/` 설명을 고친다.
- 제외: guideline 문서화, wrapper 추가, GitHub 이슈 제목/본문 수정.

## Architecture/Design

### annotation 정의
위치: `core/androidx/compose/ui-tooling-preview/src/main/kotlin/com/nlab/reminder/core/androidx/compose/ui/tooling/preview/`. package는 그대로이며, annotation마다 파일 하나를 둔다(`ComponentPreviews.kt`, `DevicePreviews.kt`). `Previews.kt`는 삭제한다. license header와 `@author` KDoc은 기존 파일의 형식을 따른다.

```kotlin
@Preview(
    name = "Light",
    uiMode = UI_MODE_NIGHT_NO,
    showBackground = true
)
@Preview(
    name = "Dark",
    uiMode = UI_MODE_NIGHT_YES,
    showBackground = true
)
annotation class ComponentPreviews
```

```kotlin
@PreviewScreenSizes
@Preview(
    name = "Phone - Dark",
    device = "spec:width=411dp,height=891dp",
    uiMode = UI_MODE_NIGHT_YES,
    showSystemUi = true
)
annotation class DevicePreviews
```

- phone dark의 `device`는 `@PreviewScreenSizes`의 `Phone` 항목과 같은 값이다. 프로젝트가 쓰는 `ui-tooling-preview` 1.13.1(compose-bom 2026.12.00)의 `classes.jar`에서 `Phone` = `name="Phone"`, `showSystemUi=true`, `device="spec:width=411dp,height=891dp"`(dpi 지정 없음)임을 확인했다.
- phone dark에는 `showBackground`를 지정하지 않는다. FR-7에 없고, built-in 6종도 지정하지 않는다.
- preview의 `name` 값(`Light`, `Dark`, `Phone - Dark`)은 이 계획에서 정한 것이다.

### 교체 방식
- 사용처에서는 annotation 줄과 import만 바꾼다. import 순서는 기존 정렬을 유지한다. 함수 본문, wrapper, 가시성은 건드리지 않는다.
- 새 annotation을 먼저 추가하고 `Previews`는 마지막에 삭제해, 각 task 후에도 컴파일되게 한다.
- 의존성과 `settings.gradle.kts`, convention plugin은 바꾸지 않는다. built-in annotation이 있는 `androidx.compose.ui:ui-tooling-preview`는 `AndroidCompose.kt`가 모든 Compose 모듈에 이미 추가한다.

## Tasks
1. `ComponentPreviews.kt`, `DevicePreviews.kt`를 추가한다 (FR-6, FR-7, FR-8). `Previews.kt`는 아직 남긴다.
   - **Verify**: `./gradlew :core:androidx:compose:ui-tooling-preview:compileDebugKotlin`
2. `core:designsystem`과 `core:component:blurlayer`의 component preview 9개를 `@ComponentPreviews`로 교체한다 (FR-1, FR-3).
   - 파일: `PlaneatBottomSheet`(3개), `PlaneatDropdownMenu`, `PlaneatButton`, `PlaneatIconButton`, `BasePlaneatBottomSheet`, `PlaneatDialog`, `HeadBlurLayer`(각 1개)
   - **Verify**: `./gradlew :core:designsystem:compileDebugKotlin :core:component:blurlayer:compileDebugKotlin`
3. `core:component:{tag,toolbar,schedulelist}`의 component preview 9개를 `@ComponentPreviews`로 교체한다 (FR-1, FR-3).
   - 파일: `TagCard`, `TagEditTaskSelectionDialog`, `TagMergeDialog`, `TagRenameDialog`, `TagDialogButtons`, `CompleteButton`, `Title`(각 1개), `ScheduleListToolbar`(2개)
   - **Verify**: `./gradlew :core:component:tag:compileDebugKotlin :core:component:toolbar:compileDebugKotlin :core:component:schedulelist:compileDebugKotlin`
4. feature 모듈의 preview를 교체한다 (FR-1, FR-2, FR-3).
   - `HomeScreen.kt`: `HomeContentsPreview`는 `@DevicePreviews`, `NewPlanButtonPreview`와 `NewPlanButtonRtlPreview`는 `@ComponentPreviews`
   - `AllScreen.kt`: `AllScreenPreview`는 `@DevicePreviews`
   - **Verify**: `./gradlew :feature:home:impl:compileDebugKotlin :feature:all:impl:compileDebugKotlin`
5. `Previews.kt`를 삭제하고 `AGENTS.md`의 `ui-tooling-preview/` 설명을 `Shared @ComponentPreviews and @DevicePreviews annotations`로 바꾼다 (FR-4, FR-9).
   - **Verify**: 아래 Verification 전체

## Verification
testStrategy: unit

preview annotation만 바뀌고 실행되는 앱의 화면은 달라지지 않으므로 Maestro UI QA는 하지 않는다. 새로 작성할 unit test는 없다(테스트할 로직이 없다).

1. 변경한 모든 모듈의 컴파일 확인:
   ```bash
   ./gradlew :core:androidx:compose:ui-tooling-preview:compileDebugKotlin \
     :core:designsystem:compileDebugKotlin \
     :core:component:blurlayer:compileDebugKotlin \
     :core:component:tag:compileDebugKotlin \
     :core:component:toolbar:compileDebugKotlin \
     :core:component:schedulelist:compileDebugKotlin \
     :feature:home:impl:compileDebugKotlin \
     :feature:all:impl:compileDebugKotlin
   ```
2. 변경한 모듈의 unit test (test source가 없는 모듈은 `NO-SOURCE`로 끝난다):
   ```bash
   ./gradlew :core:androidx:compose:ui-tooling-preview:testDebugUnitTest \
     :core:designsystem:testDebugUnitTest \
     :core:component:blurlayer:testDebugUnitTest \
     :core:component:tag:testDebugUnitTest \
     :core:component:toolbar:testDebugUnitTest \
     :core:component:schedulelist:testDebugUnitTest \
     :feature:home:impl:testDebugUnitTest \
     :feature:all:impl:testDebugUnitTest
   ```
3. 잔여 참조 (FR-4, FR-9): 다음 명령의 결과가 없어야 한다.
   ```bash
   grep -rnE "@Previews\b|preview\.Previews\b|class Previews\b" --include=*.kt --exclude-dir=build .
   grep -n "@Previews" AGENTS.md
   ```
4. 교체 개수 (FR-1, FR-2): 순서대로 20, 2가 나와야 한다.
   ```bash
   grep -rhx "@ComponentPreviews" --include=*.kt --exclude-dir=build . | wc -l
   grep -rhx "@DevicePreviews" --include=*.kt --exclude-dir=build . | wc -l
   ```
5. 본문과 wrapper가 그대로인지 (FR-3): 다음 명령의 결과가 없어야 한다.
   ```bash
   git diff -U0 -- core feature ':!core/androidx/compose/ui-tooling-preview' | grep -E '^[+-]' | grep -vE '^(\+\+\+|---)|Previews'
   ```
6. annotation 정의 (FR-6, FR-7, FR-8): 두 파일이 Architecture/Design의 정의와 같고, `settings.gradle.kts`에 모듈이 남아 있는지 확인한다.
7. 렌더 확인 (FR-6, FR-7): `android preview render` CLI로 component preview와 화면 preview를 몇 개 렌더링해, `ComponentPreviews`의 light/dark와 `DevicePreviews`의 화면 크기 및 phone dark가 나오는지 확인한다. CLI를 쓸 수 없거나 built-in multipreview를 지원하지 않으면, 실패 내용과 확인하지 못한 항목을 그대로 보고한다. 렌더 결과물은 commit하지 않는다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-17 | 최초 작성 | requirements.md |
| 2026-12-17 | Verification에 `android preview render` 렌더 확인 추가 | 사용자 결정 (Gate 2) |
