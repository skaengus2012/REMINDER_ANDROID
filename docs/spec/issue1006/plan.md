# Plan: [Bug] Tag editing gets stuck in Processing when a tag operation fails (#1006)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1006
- Requirements: docs/spec/issue1006/requirements.md
- Created: 2026-12-18
- Last Updated: 2026-12-29

## Context/Goals
태그 작업이 실패하면 `tagEditState`가 `Processing`에 머물러 태그 편집을 다시 쓸 수 없다. 실패 시 작업 시작 상태로 되돌리고, 실패는 지금처럼 사용자에게 알린다.

## Requirements
- FR-1: 실패하면 작업의 `current` 상태로 복원한다.
- FR-2: 복원 후에도 실패를 보고한다(`UserMessageException` 경로와 문구 유지).
- FR-3: 롤백 전이(`next` -> `current`)를 실패 결과보다 먼저 emit한다.
- FR-4: `save`(이름 변경, 병합), `getUsageCount`(이름 변경/삭제 다이얼로그 열기), `delete` 실패에 모두 적용한다.
- FR-5: 삭제가 실패하면 삭제 바텀시트가 다시 나오고 실패를 보고한다.
- FR-6: 삭제 바텀시트는 애니메이션과 함께 닫힌 뒤 삭제를 실행한다.
- FR-7: `Processing`이 길어지면 loading을 보인다.
- FR-8: (Dropped 2026-12-27) `Processing` 동안의 입력 차단. 차단이 없어도 데이터와 상태에 문제가 없어 폐기했다.
- NFR-1: 롤백을 검증하는 테스트를 둔다.

범위 제외: `CancellationException` 처리, #1003. 기기 검증은 인수 조건이 아니다(UI QA는 test strategy로만 수행한다).

## Architecture/Design
- 편집 단계는 sealed 타입 `TagEditStep`이 나타내고, `TagEditState`가 `step`과 `revision`(`Long`, 최솟값에서 시작)을 함께 감싼다. 시작 단계는 `TagEditState.initial(step)`에 직접 넣는다. `TagEditState.transition`은 단계가 바뀔 때만 `revision`을 올리고, 같으면 자기 자신을 돌려준다. `CompareAndSetTagEditStep`은 기대 단계가 다르면 `transition`을 호출하지 않는다. 그래서 무시된 전이가 열려 있는 삭제 시트를 다시 만들지 않는다.
- `TagEditStateMachine`, `TagEditTask`, UseCase는 `TagEditStep`만 다루고 `revision`을 모른다. `HomeReduce`가 `transition`으로 결과를 적용한다.
- 롤백은 `next`에서 `current` 단계로 돌아가는 전이다. 적용되면 `revision`이 올라가므로 복원된 상태는 작업 전과 `revision`만 다르다.
- 시트는 삭제 전에 이미 `hide()`되어 있다. 한 프레임 안에 실패하면 UI가 `Processing`을 보지 못해 숨겨진 시트를 재사용하므로, `TagEditStateHandler`가 `key(state.revision)`으로 시트를 새로 만든다.
- UseCase는 `TagEditTaskEvent`(sealed)를 내보낸다. `ApplyTransition`은 상태 전이 명령, `Finished`는 작업 종료(`result: Result<Unit>`)이며 항상 마지막에 한 번 나온다. 실패하면 `current != next`일 때 롤백 `ApplyTransition`을 먼저, 이어서 실패한 `Finished`를 emit한다.
- `ProcessTagEditTaskUseCase`는 이 이벤트를 처리하는 기본 구현이다. `ApplyTransition`은 `applyTransition` 람다로 넘기고, 실패한 `Finished`는 `UserMessageException`으로 throw한다. 다르게 처리하려면 `GetTagEditTaskTransitionFlowUseCase`의 Flow를 직접 쓴다.
- `HomeReduce`는 `applyTransition`에서 `CompareAndSetTagEditStep`을 dispatch한다. effect 안의 `dispatch`는 상태를 바로 갱신하므로 롤백이 적용된 뒤에 throw된다.
- `TagDeleteBottomSheet`는 바꾸지 않는다. 삭제와 취소 버튼은 `hide()` 후 `onConfirm`, `onCancel`을 호출한다.
- `TagEditStateHandler`는 `Processing`에 `DelayedContent(500ms)`로 감싼 `PlaneatLoadingContent`를 보인다. 표시 상태는 저장하지 않아(`rememberDelayedContentState`의 `saveable` 기본값 `false`), 화면이 다시 만들어지면 지연을 처음부터 센다. 기존의 `HomeScreen`, `AllScreen` 호출부는 `saveable = true`로 이전 동작을 유지한다.

### 알려진 사항
- loading은 터치를 막지 않는다. 편집은 `None`에서만 시작하므로 처리 중의 long press는 무시되고 작업이 겹치지 않는다. 화면을 이동해도 작업은 계속되며, 그 사이에 실패하면 돌아왔을 때 다이얼로그나 시트가 다시 보인다.
- 처리 중에는 다이얼로그와 시트가 보이지 않는다. 실패하면 닫혔다가 다시 나온다.
- 이름 변경: 실패로 복원된 다이얼로그에는 키보드가 다시 올라와 있었다(2026-12-27 에뮬레이터 관찰).

## Tasks
1. 롤백 전이를 TDD로 추가한다.
   - `GetTagEditTaskTransitionFlowUseCaseTest`의 `Given task with next and failure` 테스트 기대값을 `next` 전이 -> 롤백 전이 -> 실패 순서로 바꿔 실패를 확인한다.
   - `current == next`인 task가 실패하면 실패만 emit하는 테스트를 추가한다.
   - `GetTagEditTaskTransitionFlowUseCase`를 수정하고 KDoc을 갱신한다.
   - **Verify**: `./gradlew :core:component:tag:test`
2. `HomeReduceKtTest`에 롤백 회귀 테스트를 추가한다.
   - `ProcessTagEditTaskUseCase`를 mock해 전이 2건을 넘긴 뒤 throw하게 한다. UseCase의 롤백 정책이 바뀌어도 이 테스트는 영향을 받지 않는다.
   - 대상: 삭제(`delete`) 1건. 작업별 `Processing(current)` 생성은 `TagEditStateMachineTest`가, 롤백 전이는 UseCase 테스트가 확인한다.
   - `effectScenario()`의 trace로 `CompareAndSetTagEditStep(Delete, Processing)` -> `CompareAndSetTagEditStep(Processing, Delete)`가 throw 전에 순서대로 dispatch되는지 단언한다. 단계가 바뀔 때 `revision`이 올라가는지는 `TagEditStateTest`가 확인한다. 실패 보고(FR-2)는 기존 실패 테스트가 확인한다.
   - 기존 실패 테스트는 삭제 확인(`delete failed`) 1건만 남긴다. 사용자 메시지 변환은 `ProcessTagEditTaskUseCaseTest`가 확인한다.
   - **Verify**: `./gradlew :feature:home:impl:test`
3. 롤백한 상태를 `revision`으로 구분하고 `Processing`에 loading을 추가한다.
   - UseCase 테스트, `HomeReduceKtTest`의 기대값을 먼저 바꿔 실패를 확인한다.
   - **Verify**: `./gradlew :core:component:tag:test :feature:home:impl:test :app:assembleDebug`, 그리고 아래 UI QA.

## Verification
testStrategy: unit+ui

- 단위 테스트: `./gradlew :core:component:tag:test :feature:home:impl:test`
- 회귀 확인: Task 1의 production 수정을 되돌리면 Task 1, 2의 롤백 테스트가 실패해야 한다.
- UI QA(Maestro): debug build(`com.nlab.reminder.debug`). Home에 태그가 1개 이상 있어야 한다.

### UI QA (2026-12-27, 에뮬레이터 `Pixel_10_Pro_Fold`, 통과)
`1caaadf9`의 코드를 QA 전용 applicationId의 빌드로 확인했다. 앞선 QA 기록은 이 결과로 대체한다.

임시 변경 없는 빌드(실패는 `tag` table의 DB trigger):
1. 삭제, 이름 변경, 병합 성공: 결과가 태그 목록에 반영된다.
2. 삭제, 이름 변경, 병합 실패: toast가 뜨고 삭제 시트, 입력한 텍스트가 남은 이름 변경 다이얼로그, 병합 다이얼로그가 각각 다시 나온다.
3. 삭제 실패 후 다시 삭제를 눌러 실패해도 시트가 다시 나온다.
4. 취소 버튼, 뒤로 가기: 삭제 시트가 닫힌다.

실패를 바로 돌려주는 임시 빌드:

5. `getUsageCount` 실패(이름 변경, 삭제 다이얼로그 열기): toast가 뜨고 작업 선택 다이얼로그가 다시 나온다.
6. 한 프레임 안의 삭제 실패: 삭제 시트가 다시 나온다.

`save`, `delete`에 8초 지연을 넣은 임시 빌드(loading 지연은 500ms 그대로):

7. 삭제, 이름 변경, 병합 처리 중 약 1초에 loading이 보이고, 끝나면 사라진다.
8. 처리 중 태그 long press는 무시되고, 작업은 끝까지 실행된다.
9. 삭제 중 "전체" 화면으로 이동한 사이에 실패하면, Home으로 돌아왔을 때 삭제 시트가 다시 나온다.

`startDelete` 3초, `delete` 8초, loading 지연 5초의 임시 빌드:

10. loading이 보일 때 다른 화면에 다녀온 뒤 다음 태그를 삭제하면, loading은 지연 없이 보이지 않는다.

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-18 | Initial draft | requirements.md |
| 2026-12-18 | Added FR-5 and Task 3 (delete bottom sheet); testStrategy unit -> unit+ui | User request |
| 2026-12-18 | Recorded accepted animation trade-off and consent for QA DB trigger | User (Gate 2) |
| 2026-12-21 | Reduced HomeReduce rollback tests from five to one (delete) | PR #1012 review |
| 2026-12-21 | Keep the delete sheet during Processing and animate it out on success (replaces removing `hide()`) | PR #1012 review |
| 2026-12-21 | Synced plan with the new design: FR-6, three production files, cancel-during-processing risk, outdated QA notes | PR #1012 re-review |
| 2026-12-26 | Close the sheet before deleting, reset to None on delete failure, show a delayed loading during Processing | User |
| 2026-12-26 | Restore a failed delete with a new `revision` and remove `TagEditTask.rollback` | PR #1012 review |
| 2026-12-27 | Block input during Processing with a dialog (FR-8) | PR #1012 review |
| 2026-12-27 | Do not save the loading visibility of Processing (FR-7) | PR #1012 review |
| 2026-12-27 | Matched the HomeReduce rollback test description to its assertions | PR #1012 review |
| 2026-12-27 | Recorded UI QA of the input blocking and the loading delay | PR #1012 review |
| 2026-12-27 | Removed the input blocking (FR-8), rewrote the UI QA for the final code, and corrected the keyboard note | PR #1012 review |
| 2026-12-27 | Replaced the separate unsaved state factory with a `saveable` parameter | PR #1012 review |
| 2026-12-27 | Changed the `saveable` default to `false` and kept the existing callers saved | PR #1012 review |
| 2026-12-27 | Moved the rollback target into `TagEditState.rollback` so that the use case does not check the state type | PR #1012 review |
| 2026-12-27 | Extracted the rollback target into the `Rollbackable` interface | PR #1012 review |
| 2026-12-27 | Replaced the consecutive success and failure results with the sealed `TagEditTaskResult` | PR #1012 review |
| 2026-12-27 | Replaced `Rollbackable` with the exhaustive `TagEditState.rollback` extension | PR #1012 review |
| 2026-12-27 | Rechecked every UI QA item on the latest code and replaced the earlier records | PR #1012 review |
| 2026-12-27 | Removed the rollback from `Failed` and emit it as `Changed` before the failure | PR #1012 review |
| 2026-12-27 | Moved `rollback` into the use case file as a private function | PR #1012 review |
| 2026-12-27 | Wrapped `revision` in the `Revision` value class (`Long`, starts from the minimum) | PR #1012 review |
| 2026-12-27 | Replaced `TagEditTaskResult` with `TagEditTaskEvent`, which separates the transition command from the finish | PR #1012 review |
| 2026-12-27 | Flattened `Finished` into a data class with a `Result` | PR #1012 review |
| 2026-12-27 | Moved `revision` to `TagEditState` and advance it on every transition, which replaces `rollback()` | PR #1012 review |
| 2026-12-27 | Made the `Revision` constructor private and added the `Revision.initial()` factory | PR #1012 review |
| 2026-12-27 | Moved the transition logic out of `TagEditState` | PR #1012 review |
| 2026-12-27 | Removed the default `revision` and made `None` a data class | PR #1012 review |
| 2026-12-27 | Split the steps into `TagEditStep` and wrapped them with `revision` in `TagEditState` | PR #1012 review |
| 2026-12-27 | Replaced the `Revision` value class with `Long` because only `TagEditState` advances it | PR #1012 review |
| 2026-12-27 | Let the caller give the first step to `TagEditState.initial` | PR #1012 review |
| 2026-12-27 | Advance `revision` on every `transition`, and skip `transition` when the compare-and-set does not match | PR #1012 review |
| 2026-12-27 | Added `ProcessTagEditTaskUseCase` as the default handling of the task events | PR #1012 review |
| 2026-12-28 | Kept only one failure test in `HomeReduceKtTest` because `ProcessTagEditTaskUseCase` handles the failure | PR #1012 review |
| 2026-12-28 | Skip `transition` when a long press is ignored | PR #1012 review |
| 2026-12-28 | Always emit the rollback on failure, because every task which can fail goes through `Processing` | PR #1012 review |
| 2026-12-28 | Emit the rollback only when the step changed again, comparing the steps once | PR #1012 review |
| 2026-12-28 | Let `transition` ignore an equal step so that callers do not compare the steps | PR #1012 review |
| 2026-12-29 | Mock `ProcessTagEditTaskUseCase` in the `HomeReduce` rollback test | PR #1012 review |
