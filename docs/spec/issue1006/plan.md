# Plan: [Bug] Tag editing gets stuck in Processing when a tag operation fails (#1006)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1006
- Requirements: docs/spec/issue1006/requirements.md
- Created: 2026-12-18
- Last Updated: 2026-12-21

## Context/Goals
태그 작업이 실패하면 `tagEditState`가 `Processing`에 머물러 태그 편집을 다시 쓸 수 없다. 실패 시 작업 시작 상태로 복원하고, 실패는 지금처럼 사용자에게 알린다.

## Requirements
- FR-1: 실패하면 작업의 `current` 상태로 복원한다.
- FR-2: 복원 후에도 실패를 보고한다(`UserMessageException` 경로와 문구 유지).
- FR-3: 롤백 전이(`next` -> `current`)를 실패 `Result`보다 먼저 emit한다.
- FR-4: `save`(이름 변경, 병합), `getUsageCount`(이름 변경/삭제 다이얼로그 열기), `delete` 실패에 모두 적용한다.
- FR-5: 삭제가 실패해 `Delete`로 복원되면 삭제 바텀시트가 보이고 조작할 수 있어야 한다.
- FR-6: 삭제가 성공하면 삭제 바텀시트는 애니메이션과 함께 닫혀야 한다.
- NFR-1: 롤백을 검증하는 테스트를 둔다.

범위 제외: `CancellationException` 처리, #1003. 기기 검증은 인수 조건이 아니다(UI QA는 test strategy로만 수행한다).

## Architecture/Design
- 수정하는 production 파일은 `core/component/tag/.../edit/` 아래 `GetTagEditTaskTransitionFlowUseCase.kt`, `ui/compose/TagEditStateHandler.kt`, `ui/compose/TagDeleteBottomSheet.kt` 세 개다.
- `onFailure`에서 `current != next`이면 `Result.success(TagEditStateTransition(next, current))`를 먼저 emit하고, 이어서 `Result.failure`를 emit한다. `current == next`이면 지금처럼 실패만 emit한다.
- KDoc의 실패 동작과 emit 개수(최대 3개) 설명을 갱신한다.
- `HomeReduce`는 바꾸지 않는다. effect 안의 `dispatch`는 상태를 바로 갱신하므로, 롤백 `CompareAndSetTagEditState`가 적용된 뒤에 실패 `Result`에서 throw한다.
- `TagEditStateHandler`는 `Delete`와 `Processing(Delete)`에서 같은 `TagDeleteBottomSheet`를 유지한다. 처리 중에 시트가 제거되지 않으므로, 삭제가 실패해 `Delete`로 돌아와도 시트는 그대로 보인다.
- 상태가 삭제 흐름을 벗어나면(성공, 취소) 마지막 대상으로 시트를 유지한 채 `sheetState.hide()`를 실행하고, 애니메이션이 끝나면 제거한다. 삭제와 취소 버튼은 각각 `onConfirm`, `onCancel`만 호출한다.

### 삭제 바텀시트 위험의 근거 (코드 읽기, 기기에서 확인하지 않음)
- 수정 전 코드는 `hide()` 후 `onConfirm()`을 호출한다. store의 effect는 `Dispatchers.Default`에서 돌기 때문에(`StateKitPluginInitializer`) `Delete` -> `Processing` -> `Delete`가 한 frame 안에 끝날 수 있다. 그러면 `TagEditStateHandler`는 같은 `TagDeleteBottomSheet`와 숨겨진 `sheetState`를 유지하고, `show()`를 다시 호출하는 경로가 없다.
- material3 1.5.0 source 기준으로, 숨겨진 `ModalBottomSheet`의 dialog window는 남는다. 화면에는 아무것도 보이지 않지만 첫 터치는 scrim이 가로채 `onCancel`(-> `None`)로 처리한다. 뒤로 가기는 dialog의 `cancel()`이 비어 있어 동작하지 않는 것으로 읽힌다. 즉 영구 고착이 아니라, 시트가 사라진 것처럼 보이고 터치 한 번이 먹히는 증상이다.

### 알려진 위험 (기기에서 확인하지 않음)
- 삭제 처리 중(`Processing(Delete)`) 시트를 취소하면(취소 버튼, scrim, 뒤로 가기, 스와이프) 시트는 닫히고 상태는 `None`이 되지만, 이미 요청한 삭제는 그대로 실행된다. 성공하면 사용자가 취소했어도 태그가 삭제되고, 실패하면 오류 메시지만 보인다. 로컬 DB 삭제 한 번의 짧은 구간이라 수용한다. `onCancel`만 무시하는 수정은 scrim, 뒤로 가기, 스와이프가 `onCancel` 전에 시트를 먼저 숨기므로 FR-5를 깨뜨릴 수 있어 적용하지 않는다.
- 이름 변경: 복원된 다이얼로그는 `current`의 `shouldUserInputReady`를 그대로 쓰므로, 키보드가 자동으로 다시 올라오지 않을 수 있다.

## Tasks
1. 롤백 전이를 TDD로 추가한다.
   - `GetTagEditTaskTransitionFlowUseCaseTest`의 `Given task with next and failure` 테스트 기대값을 `next` 전이 -> 롤백 전이 -> 실패 순서로 바꿔 실패를 확인한다.
   - `current == next`인 task가 실패하면 실패만 emit하는 테스트를 추가한다.
   - `GetTagEditTaskTransitionFlowUseCase`를 수정하고 KDoc을 갱신한다.
   - **Verify**: `./gradlew :core:component:tag:test`
2. `HomeReduceKtTest`에 롤백 회귀 테스트를 추가한다.
   - 실제 `GetTagEditTaskTransitionFlowUseCase`와 `TagEditStateMachine`을 쓰고 `TagRepository`만 실패하도록 mock한다.
   - 대상: 삭제(`delete`) 1건. 작업별 `Processing(current)` 생성은 `TagEditStateMachineTest`가, 롤백 전이는 UseCase 테스트가 확인한다.
   - `effectScenario(dispatchWithTransition = true)`의 trace로 `CompareAndSetTagEditState(current, Processing)` -> `CompareAndSetTagEditState(Processing, current)` -> `UserMessageException` 순서를 단언한다. 롤백 action이 적용되는 시점의 상태가 `Processing`인지도 확인한다.
   - 기존 실패 테스트는 그대로 둔다.
   - **Verify**: `./gradlew :feature:home:impl:test`
3. 삭제 바텀시트를 처리 중에도 유지하고, 삭제 흐름을 벗어날 때 애니메이션으로 닫는다.
   - 유지 대상을 정하는 `deleteSheetTargetOrNull`을 TDD로 추가한다(`TagDeleteSheetTargetTest`).
   - 애니메이션과 시트 표시는 `core:component:tag`에 Compose UI 테스트 기반이 없어 UI QA로 확인한다.
   - **Verify**: `./gradlew :core:component:tag:test :app:assembleDebug`, 그리고 아래 UI QA.

## Verification
testStrategy: unit+ui

- 단위 테스트: `./gradlew :core:component:tag:test :feature:home:impl:test`
- 회귀 확인: Task 1의 production 수정을 되돌리면 Task 1, 2의 롤백 테스트가 실패해야 한다.
- UI QA(Maestro): debug build(`com.nlab.reminder.debug`). Home에 태그가 1개 이상 있어야 한다.

### 삭제 실패 재현 (소스 수정 없음, 2026-12-21 수행)
- 앱을 force-stop한 뒤 `run-as`로 `databases/reminder_common.db`에 trigger를 넣는다. 기기에 `sqlite3`가 없으면 DB 파일(`-wal`, `-shm` 포함)을 꺼내 host에서 수정하고 다시 넣는다. 먼저 원본을 백업한다.
  ```sql
  CREATE TRIGGER qa_fail_tag_delete BEFORE DELETE ON tag BEGIN SELECT RAISE(ABORT, 'qa'); END;
  ```
- QA 후 `DROP TRIGGER qa_fail_tag_delete;`로 되돌린다.
- 기기의 앱 데이터를 바꾸는 작업은 사용자가 동의했다(2026-12-18, debug 앱 DB 한정, 백업 후 진행). QA가 실패하거나 중단돼도 trigger 제거와 복원 확인을 반드시 수행하고 결과에 보고한다.

### UI QA 시나리오
1. 실패(trigger 있음): 태그 long press -> 삭제 -> 확정 -> 삭제 바텀시트가 그대로 남아 있다 -> 취소 -> 다시 long press하면 선택 다이얼로그가 뜬다. 실패 toast는 screenshot 또는 logcat tag `reduce.globalErr`로 확인한다.
2. 성공(trigger 없음, 테스트용 태그): 삭제 확정 후 시트가 애니메이션으로 닫히고 태그가 사라진다.
3. 취소: 바텀시트의 취소와 scrim 터치가 지금처럼 동작한다.

### 재현할 수 없는 것
- `Processing`이 composition에 반영되지 않는 타이밍은 Maestro로 강제할 수 없다. 시나리오 1은 실패 후 복원을 확인할 뿐이고, 그 타이밍에 대한 방어는 코드 검토로 확인한다(`Delete`와 `Processing(Delete)`에서는 `isDismissing`이 `false`라 삭제가 실패해도 `hide()`가 호출되지 않는다).
- trigger를 넣을 수 없으면 삭제 실패는 UI QA에서 재현할 수 없다. 이 경우 시나리오 2, 3만 수행한다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-18 | Initial draft | requirements.md |
| 2026-12-18 | Added FR-5 and Task 3 (delete bottom sheet); testStrategy unit -> unit+ui | User request |
| 2026-12-18 | Recorded accepted animation trade-off and consent for QA DB trigger | User (Gate 2) |
| 2026-12-21 | Reduced HomeReduce rollback tests from five to one (delete) | PR #1012 review |
| 2026-12-21 | Keep the delete sheet during Processing and animate it out on success (replaces removing `hide()`) | PR #1012 review |
| 2026-12-21 | Synced plan with the new design: FR-6, three production files, cancel-during-processing risk, outdated QA notes | PR #1012 re-review |
