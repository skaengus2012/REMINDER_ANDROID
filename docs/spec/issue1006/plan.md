# Plan: [Bug] Tag editing gets stuck in Processing when a tag operation fails (#1006)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1006
- Requirements: docs/spec/issue1006/requirements.md
- Created: 2026-12-18
- Last Updated: 2026-12-26

## Context/Goals
태그 작업이 실패하면 `tagEditState`가 `Processing`에 머물러 태그 편집을 다시 쓸 수 없다. 실패 시 작업 시작 상태로 되돌리고, 실패는 지금처럼 사용자에게 알린다.

## Requirements
- FR-1: 실패하면 작업의 `current` 상태로 복원한다.
- FR-2: 복원 후에도 실패를 보고한다(`UserMessageException` 경로와 문구 유지).
- FR-3: 롤백 전이(`next` -> `current`)를 실패 `Result`보다 먼저 emit한다.
- FR-4: `save`(이름 변경, 병합), `getUsageCount`(이름 변경/삭제 다이얼로그 열기), `delete` 실패에 모두 적용한다.
- FR-5: 삭제가 실패하면 삭제 바텀시트가 다시 나오고 실패를 보고한다.
- FR-6: 삭제 바텀시트는 애니메이션과 함께 닫힌 뒤 삭제를 실행한다.
- FR-7: `Processing`이 길어지면 loading을 보인다.
- FR-8: `Processing` 동안 터치와 뒤로 가기를 차단한다.
- NFR-1: 롤백을 검증하는 테스트를 둔다.

범위 제외: `CancellationException` 처리, #1003. 기기 검증은 인수 조건이 아니다(UI QA는 test strategy로만 수행한다).

## Architecture/Design
- `TagEditState.Delete`에 `revision`을 두고, `rollback()`은 `revision`을 1 올린 값을 돌려준다. 다른 상태는 `current` 그대로 복원한다.
- 시트는 삭제 전에 이미 `hide()`되어 있다. 한 프레임 안에 실패하면 UI가 `Processing`을 보지 못해 숨겨진 시트를 재사용하므로, `TagEditStateHandler`가 `key(state.revision)`으로 시트를 새로 만든다.
- `onFailure`에서 `current != next`이면 롤백 전이를 먼저 emit하고, 이어서 `Result.failure`를 emit한다.
- `HomeReduce`는 바꾸지 않는다. effect 안의 `dispatch`는 상태를 바로 갱신하므로, 롤백 `CompareAndSetTagEditState`가 적용된 뒤에 실패 `Result`에서 throw한다.
- `TagDeleteBottomSheet`는 바꾸지 않는다. 삭제와 취소 버튼은 `hide()` 후 `onConfirm`, `onCancel`을 호출한다.
- `TagEditStateHandler`는 `Processing`에 `TagProcessingDialog`를 보인다. `FLAG_DIM_BEHIND`를 제거한 `Dialog`가 바로 입력을 차단하고, `DelayedContent(500ms)`로 감싼 `PlaneatLoading`만 늦게 보인다. 표시 상태는 저장하지 않아(`rememberUnsavedDelayedContentState`), 화면이 다시 만들어지면 지연을 처음부터 센다.

### 알려진 사항
- 작업이 끝나지 않으면 입력 차단도 풀리지 않는다. 지금의 작업은 모두 로컬 DB 호출이라 시간 제한을 두지 않는다.
- 처리 중에는 다이얼로그와 시트가 보이지 않는다. 실패하면 닫혔다가 다시 나온다.
- 이름 변경: 복원된 다이얼로그는 `current`의 `shouldUserInputReady`를 그대로 쓰므로, 키보드가 자동으로 다시 올라오지 않는다.

## Tasks
1. 롤백 전이를 TDD로 추가한다.
   - `GetTagEditTaskTransitionFlowUseCaseTest`의 `Given task with next and failure` 테스트 기대값을 `next` 전이 -> 롤백 전이 -> 실패 순서로 바꿔 실패를 확인한다.
   - `current == next`인 task가 실패하면 실패만 emit하는 테스트를 추가한다.
   - `GetTagEditTaskTransitionFlowUseCase`를 수정하고 KDoc을 갱신한다.
   - **Verify**: `./gradlew :core:component:tag:test`
2. `HomeReduceKtTest`에 롤백 회귀 테스트를 추가한다.
   - 실제 `GetTagEditTaskTransitionFlowUseCase`와 `TagEditStateMachine`을 쓰고 `TagRepository`만 실패하도록 mock한다.
   - 대상: 삭제(`delete`) 1건. 작업별 `Processing(current)` 생성은 `TagEditStateMachineTest`가, 롤백 전이는 UseCase 테스트가 확인한다.
   - `effectScenario(dispatchWithTransition = true)`의 trace로 `CompareAndSetTagEditState(current, Processing)` -> `CompareAndSetTagEditState(Processing, Delete(revision + 1))` 순서를 단언한다. 롤백 action이 적용되는 시점의 상태가 `Processing`인지도 확인한다. 실패 보고(FR-2)는 기존 실패 테스트가 확인한다.
   - 기존 실패 테스트는 그대로 둔다.
   - **Verify**: `./gradlew :feature:home:impl:test`
3. 삭제의 롤백에 `revision`을 적용하고 `Processing`에 loading을 추가한다.
   - UseCase 테스트, `HomeReduceKtTest`의 기대값을 먼저 바꿔 실패를 확인한다.
   - **Verify**: `./gradlew :core:component:tag:test :feature:home:impl:test :app:assembleDebug`, 그리고 아래 UI QA.

## Verification
testStrategy: unit+ui

- 단위 테스트: `./gradlew :core:component:tag:test :feature:home:impl:test`
- 회귀 확인: Task 1의 production 수정을 되돌리면 Task 1, 2의 롤백 테스트가 실패해야 한다.
- UI QA(Maestro): debug build(`com.nlab.reminder.debug`). Home에 태그가 1개 이상 있어야 한다.

### UI QA (2026-12-26, 에뮬레이터 `Lite_API_35`, 통과)
QA 전용 applicationId의 빌드에 테스트 태그를 넣고, 실패는 `tag` table의 DB trigger로, 지연은 다른 `sqlite3` 프로세스의 `BEGIN IMMEDIATE`로 만들었다.
1. 삭제 성공: 시트가 닫히고 태그가 사라진다.
2. 삭제 실패: 시트가 닫혔다가 다시 나오고 toast가 뜨며 태그가 남는다. 다시 삭제를 눌러 실패해도 같다.
3. 취소 버튼, 뒤로 가기: 시트가 닫힌다.
4. 삭제 지연: 0.2초에는 loading이 없고 약 1초에 보이며, 끝나면 사라진다.
5. 이름 변경 실패: 입력한 텍스트를 유지한 채 다이얼로그가 복원된다.
6. 한 프레임 안의 삭제 실패: `delete`가 바로 실패를 돌려주는 임시 빌드로 확인했다. `key(state.revision)`이 없으면 시트가 숨겨진 채로 남고, 있으면 다시 나온다.

4번은 `revision` 적용 전 빌드에서 확인했고, loading 코드는 그 뒤 바뀌지 않았다.

### UI QA (2026-12-27, 에뮬레이터 `Pixel_10_Pro_Fold`, 통과)
QA 전용 applicationId의 빌드로 확인했다. 지연은 `startDelete`, `delete`, loading의 지연 시간을 늘린 임시 빌드로 만들었다.
1. 처리 중 차단: loading 전과 후 모두 카드 터치와 뒤로 가기가 동작하지 않고, 끝나면 태그가 사라진다.
2. 처리 중 status bar icon이 처리 전과 같게 보인다.
3. loading이 보일 때 dark mode를 전환해 화면을 다시 만들면, loading은 지연 시간이 지난 뒤에 다시 보인다.
4. 임시 변경 없는 빌드: 삭제 성공, 삭제 실패(시트 재표시와 toast).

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
