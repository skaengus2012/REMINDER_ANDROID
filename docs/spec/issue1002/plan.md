# 계획: [Bug] Tag merge dialog never opens when renaming a tag to an existing name (#1002)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1002
- Requirements: docs/spec/issue1002/requirements.md
- Created: 2026-12-17
- Last Updated: 2026-12-17

## 배경/목표
태그 이름을 다른 태그의 이름으로 바꾸고 확인하면 아무 일도 일어나지 않는다. `TagEditStateMachine.tryUpdateName`이 인자 하나짜리 `TagEditTask` factory로 결과를 만드는데, 이 factory는 `current`와 `next`를 모두 목표 state로 설정한다. 그래서 `GetTagEditTaskTransitionFlowUseCase`는 `current == next`로 판단해 transition을 emit하지 않는다. 자신의 이름 분기와 빈 이름 분기도 형태가 같다.

목표: rename을 확인하면 기대한 다음 단계(사용 중인 다른 태그의 이름이면 merge dialog, 태그 자신의 이름이거나 빈 이름이면 rename dialog 닫힘)로 이어진다. 입력 앞뒤에 공백이 있어도 같고, transition이 다시 유실되면 테스트가 실패한다.

## 요구사항
requirements.md의 FR-1 ~ FR-5, NFR-1, NFR-2를 따른다.

- FR-1: 사용 중인 다른 태그의 이름이면 merge dialog가 열린다.
- FR-2: 태그 자신의 이름이면 rename dialog가 닫힌다.
- FR-3: `tryUpdateName`은 `Rename`을 `current`로 유지하고 `Merge` / `None`을 `next`에 담는다.
- FR-4: 빈 이름이면 태그 이름을 바꾸지 않고 rename dialog가 닫힌다.
- FR-5: 중복 검사는 trim한 입력을 비교한다.
- NFR-1, NFR-2: 테스트는 위의 모든 경우에 대해 `current`, `next`, emit되는 transition을 검증한다.

범위 외: 사용되지 않는 태그의 이름으로 바꾸는 경우(#1003), `epic/issue601`의 별도 수정, 그 밖의 태그 편집 관련 발견 사항(#901). 수정 대상은 `master`다.

## 설계
production 코드 변경은 모두 `core/component/tag` (`com.nlab.reminder.core.component.tag.edit`)에 있다. `feature/home/impl`은 테스트만 추가한다.

1. **`TagEditTask.kt`**: 처리 작업이 필요 없는 transition용 internal factory `TagEditTask(current, next)`를 추가한다. `processAndGet`은 `Result.success(next)`를 반환하므로 flow는 transition을 정확히 하나(`current`에서 `next`) emit한다. 기존의 인자 하나짜리 factory는 `next = current`로 이 factory에 위임한다. Jacoco report를 위해 파일이 쓰는 non-suspend lambda 형태를 유지한다.
2. **`TagEditStateMachine.tryUpdateName`**:
   - 빈 이름 분기: `current`는 `Rename` state, `next`는 `None`.
   - 중복 분기: `current`는 `Rename` state, `next`는 `None` (자신의 이름) 또는 `Merge` (다른 태그의 이름).
   - 빈 이름 검사 뒤에 `core:kotlin`의 기존 `NonBlankString.trim()`으로 한 번만 trim한다. trim한 값을 중복 검사와 `SaveTagQuery.Modify`에 모두 사용한다. `LocalTagRepository`가 저장할 때 이미 trim하므로 저장되는 이름은 달라지지 않는다.
   - `Rename`이 아닌 분기는 인자 하나짜리 factory를 그대로 쓴다.
3. `GetTagEditTaskTransitionFlowUseCase`, `HomeReduce`, Compose 코드는 **변경하지 않는다**. `HomeReduce`는 각 transition을 `previous`에 대한 compare-and-set으로 적용하는데, 수정 후 `previous`는 화면의 `Rename` state가 되며, `TagEditStateHandler`는 이미 `Merge`와 `None`을 처리한다.
4. **Home 경로 테스트**: `HomeReduceKtTest`에서 실제 `TagEditStateMachine`(`TagRepository`는 mock)과 실제 `GetTagEditTaskTransitionFlowUseCase`를 연결해 `TagRenameConfirmClicked`를 검증한다. 세 분기 모두 repository를 호출하지 않는다.

## Tasks
실행 순서는 아래 나열 순서(1, 2, 7, 3, 4, 5, 6)다. Task 7은 나중에 추가되어 다음 번호를 받았고, production 수정(Task 3) 전에 실패를 확인해야 하므로 Task 3 앞에 둔다.

### Task 1
`TagEditTask(current, next)` factory를 추가하고 인자 하나짜리 factory가 여기에 위임하게 한다. `TagEditTaskKtTest`에 `current`, `next`, `processAndGet`을 검증하는 테스트를 추가한다.
- **Verify**: `./gradlew :core:component:tag:testDebugUnitTest --tests '*TagEditTaskKtTest'` 통과.

### Task 2
`TagEditStateMachineTest`의 빈 이름, 자신의 이름, 중복 이름 테스트를 확장해 `current`, `next`, `processAndGet`, 그리고 실제 `GetTagEditTaskTransitionFlowUseCase`가 emit하는 transition(정확히 하나: `Rename`에서 `None` / `Merge`)을 검증한다.
- **Verify**: `./gradlew :core:component:tag:testDebugUnitTest --tests '*TagEditStateMachineTest'`에서 이 세 테스트가 실패한다 (red).

### Task 7
`HomeReduceKtTest`에 실제 `TagEditStateMachine`과 실제 `GetTagEditTaskTransitionFlowUseCase`를 연결한 rename 확인 테스트를 추가한다. 현재 state는 `Rename`이며, 확인 후 `tagEditState`를 검증한다.
- 사용 중인 다른 태그의 이름: `Merge`.
- 태그 자신의 이름: `None`.
- 빈 이름: `None`.
- **Verify**: `./gradlew :feature:home:impl:testDebugUnitTest --tests '*HomeReduceKtTest'`에서 새 테스트가 실패한다 (red).

### Task 3
`tryUpdateName`의 빈 이름 분기와 중복 분기에 새 factory를 사용한다.
- **Verify**: Task 2와 Task 7의 명령이 모두 통과한다 (green).

### Task 4
앞뒤 공백(앞, 뒤, 양쪽) 테스트를 `TagEditStateMachineTest`에 추가한 다음 `tryUpdateName`에서 입력을 trim한다.
- 사용 중인 다른 태그의 이름: `Merge`, Task 2와 같은 검증.
- 태그 자신의 이름: `None`, Task 2와 같은 검증.
- 새 이름: `SaveTagQuery.Modify`에 trim한 이름이 담긴다.
- **Verify**: Task 2의 명령이 trim 전에는 새 테스트에서 실패하고 (red), trim 후에는 통과한다 (green).

### Task 5
변경 모듈의 전체 테스트를 실행하고 변경 범위를 확인한다.
- **Verify**: `./gradlew :core:component:tag:test :feature:home:impl:test` 통과. `git status`의 변경이 `core/component/tag`, `feature/home/impl/src/test`, `docs/spec/issue1002/`에만 있다.

### Task 6
실기기 확인. **agent가 수행한다.** 연결된 실기기에 debug app을 설치하고(`./gradlew :app:installDebug`) Home에서 인수 조건을 확인한다. 기기의 태그 데이터가 바뀔 수 있음은 사용자가 수용했다. schedule에 연결된 태그를 사용하고, 필요하면 만든다. 설치를 위해 기존 앱 삭제가 필요하면 앱 데이터 전체가 지워지므로 삭제하지 않고 사용자에게 먼저 확인한다.

다음 입력으로 rename을 확인한다.
- 사용 중인 다른 태그의 이름 (앞뒤 공백 없이, 있게): merge dialog가 표시된다.
- 태그 자신의 이름 (앞뒤 공백 없이, 있게): rename dialog가 닫힌다.
- 빈 이름: rename dialog가 닫히고 태그 이름은 바뀌지 않는다.
- **Verify**: 다섯 가지 결과를 모두 관찰해 PR 설명에 기록한다. 기기가 연결되어 있지 않는 등 확인할 수 없으면 사용자에게 알리고 PR 설명에도 적는다.

## Verification
testStrategy: unit

- 선택 이유: state machine과 task factory의 로직만 바꾸며 Compose / layout UI 코드는 변경하지 않으므로 Maestro UI QA는 strategy에 포함하지 않는다.
- **수동 실기기 확인은 별도로 필요하다.** `testStrategy: unit`과 무관하게 Task 6을 agent가 수행해야 작업이 완료된다.
- Unit test 범위: 변경 모듈 `./gradlew :core:component:tag:test :feature:home:impl:test`.
- 요구사항 대응:
  - FR-1 ~ FR-3: Task 2, 3, 7.
  - FR-4: Task 2, 3, 7.
  - FR-5: Task 4.
  - NFR-1, NFR-2: Task 1, 2, 4. Home 경로는 Task 7.
- "Home에서" 인수 조건 중 reducer 경로(다른 태그의 이름, 자신의 이름, 빈 이름)는 Task 7이 자동으로 검증한다. 앞뒤 공백 경우는 Task 4에서 state machine 수준으로 검증한다. dialog가 화면에 표시되고 닫히는 것은 Task 6에서 확인한다.

## 미결 사항
없음

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-17 | 최초 작성 (trim한 입력 비교 FR-5 포함) | requirements.md / 사용자 결정 |
| 2026-12-17 | 문서를 한국어로 옮겼다. Task 6의 수행자를 agent로 확정했다. 실제 state machine과 use case를 연결한 `HomeReduceKtTest` 추가(Task 7)를 반영하고 unit test 범위와 변경 범위 점검에 `feature/home/impl`을 포함했다. 미결 사항 2건을 해결했다 | 사용자 결정 |
