# 계획: [Task] Remove the selection mode action hop and read the selection store at deletion in AllReduce (#1040)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1040
- Requirements: docs/spec/issue1040/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## 배경/목표
#1039 위에서 `AllReduce`의 선택 처리 두 가지를 정리한다. 선택 모드 변경은 action 하나로 끝내고, 선택 삭제 대상은 flow를 거쳐 늦게 반영되는 `scheduleResources[*].selected` 대신 `UserSelectedSchedulesStore`에서 바로 읽는다.

## 요구사항
requirements.md의 FR-1 ~ FR-4, NFR-1 ~ NFR-3을 따른다. 범위 외: 내부 action용 sealed type, 선택의 reducer state 이전, `replayStamp` event화.

## 설계
변경은 `:feature:all:impl`의 `AllReduce.kt`, `AllAction.kt`에만 있다.

1. **선택 모드** (FR-1, FR-2): `suspendEffect<SelectionModeClicked> { dispatch(SelectionModeChangeRequested(...)) }`를 지우고 `transition<SelectionModeClicked> { current.copy(selectionEnabled = action.enabled) }`와 `effect<SelectionModeClicked> { if (action.enabled.not()) userSelectedSchedulesStore.clear() }`를 둔다. `clear()`는 `MutableStateFlow`에 값을 쓰는 동기 함수라 `ItemSelectionUpdated`처럼 plain effect로 충분하다. `SelectionModeChangeRequested`의 transition·effect는 그대로 두고 자동 해제에서만 쓴다.
2. **삭제 대상** (FR-3): `SelectedSchedulesDeletionClicked` transition에서 `val selectedIds = environment.userSelectedSchedulesStore.selectedIds.value`를 읽고 `current.scheduleResources.mapToScheduleIds { it.schedule.id in selectedIds }`로 대상을 만든다. `GetUserScheduleListResourcesFlowUseCase.userSelectedIdsFlowOf`와 같은 필터(store id ∩ 목록 id)이고, 목록 순서를 유지한다.
3. **순서 보장 확인** (FR-3): `ItemSelectionUpdated`의 store 쓰기가 뒤이은 삭제 클릭보다 먼저 일어나는지 `epic/issue601`에서 확인한다.
   - 앱은 store를 `Dispatchers.Default.limitedParallelism(1)`에서 실행한다(`StateKitPluginInitializer`). `Store.dispatch`는 action마다 `launch`하므로 같은 store의 action은 FIFO로 하나씩 시작한다.
   - `RootActionDispatcher.dispatch`는 transition을 동기로 실행한 뒤 `coroutineScope` 안에서 effect를 실행한다. DSL effect는 `Effect.LifecycleNode`이고 그 안의 plain `effect`(`DslEffect.Node`)는 첫 suspension 전에 동기로 실행된다.
   - 따라서 `ItemSelectionUpdated`의 `replace`는 다음 action의 coroutine이 시작되기 전에 끝나고, 뒤이은 `SelectedSchedulesDeletionClicked` transition은 갱신된 store 값을 읽는다.
4. **KDoc** (FR-4): 세 action에 "bootstrap 또는 reducer만 dispatch한다. UI에서 보내지 않는다"는 KDoc을 단다. 동작 변경은 없다.

## Tasks
### Task 1
`AllReduceKtTest`에 `SelectionModeClicked` 테스트를 먼저 추가한다: effect가 다른 action을 dispatch하지 않음(켜기·끄기), transition만으로 `selectionEnabled`가 바뀜, 끌 때만 store가 비워짐. 그 뒤 설계 1번을 구현한다.
- **Verify**: dispatch 없음·transition 테스트가 수정 전 실패하고(red) 수정 후 통과한다(green). #1039의 자동 해제 테스트도 통과한다.

### Task 2
`SelectedSchedulesDeletionClicked` 테스트를 먼저 추가·수정한다: `selected` 플래그가 늦어도 store 값을 따름, 목록에 없는 id는 빠짐, 교집합이 비면 `Absent`. 그 뒤 설계 2번을 구현한다.
- **Verify**: red → green.

### Task 3
설계 4번의 KDoc을 추가한다.
- **Verify**: 테스트 통과, `git diff`로 KDoc 외 변경 없음.

### Task 4
최종 검증. 변경 파일이 `feature/all/impl`과 `docs/spec/issue1040/`에만 있고, Draft PR의 GitHub CI가 통과한다.

## Verification
testStrategy: unit

- 선택 이유: reducer 로직만 바꾸고 Compose/layout UI는 바꾸지 않는다.
- **작업 환경 제약**: #1039와 같이 Google Maven에 접근할 수 없어, 저장소 밖의 임시 JVM 빌드에서 실제 `AllReduce` 소스로 `AllReduceKtTest`를 실행한다. 최종 확인은 Draft PR의 GitHub CI로 한다.
- 요구사항 대응: FR-1, FR-2: Task 1. FR-3: Task 2, 설계 3번. FR-4: Task 3. NFR-1: Task 1, 2. NFR-2: 기존 선택 모드·삭제 확인 테스트 통과. NFR-3: Task 4.

## 결정 사항 (상위 검토)
- `SelectionModeChangeRequested`는 지우지 않고 자동 해제 전용으로 남긴다.
- 별도 sealed type, 선택의 reducer state 이전, `replayStamp` event화는 범위 밖이다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 최초 작성 | requirements.md, 상위 검토 결정 |
