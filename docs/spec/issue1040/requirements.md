# 요구사항 분석: [Task] Remove the selection mode action hop and read the selection store at deletion in AllReduce (#1040)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1040
- Parent issue: #901
- Labels: Refactor
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: 2026-12-22T10:34:07Z (댓글 없음, 이슈 `updatedAt`)

## 배경과 문제
#901의 항목 A7과 A6의 All 부분을 `epic/issue601` 기준으로 고치는 이슈다. #1039(`AllReduce` 실패 처리와 `AllReduceKtTest`) 위에서 작업한다.

1. **선택 모드에 불필요한 hop이 있다 (A6)**
   - `SelectionModeClicked`는 suspend effect에서 `SelectionModeChangeRequested`를 다시 dispatch한다. coroutine launch가 하나 더 생긴다.
2. **삭제가 늦은 선택 상태를 읽을 수 있다 (A7)**
   - 선택은 UI → effect → `UserSelectedSchedulesStore` → flow → `StateSyncCompleted` 순서로 반영된다. `SelectedSchedulesDeletionClicked`는 `scheduleResources[*].selected`를 읽으므로 store보다 늦은 값을 볼 수 있다.

## 목표
선택 모드 변경을 action 하나로 처리하고, 선택 삭제 대상을 store의 최신 값에서 계산한다. 내부 전용 action을 KDoc으로 표시한다.

## 범위
### 포함
- `SelectionModeClicked`를 transition과 plain effect로 처리(끌 때 store를 비움)
- `SelectedSchedulesDeletionClicked`의 대상을 store 값과 현재 목록의 교집합으로 계산
- 내부 action(`StateSyncCompleted`, `ScheduleRestoreRequested`, `SelectionModeChangeRequested`) KDoc
- `AllReduceKtTest`에 테스트 먼저 추가

### 제외
- 내부 action을 위한 별도 sealed type
- 선택을 reducer state로 옮기는 것, `replayStamp`를 event로 바꾸는 것(Compose 전환에서 목록 UI와 함께 다룬다)

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | `SelectionModeClicked`는 transition으로 `selectionEnabled`를 바꾸고, 끌 때(`enabled = false`) plain effect로 store를 비운다. 다른 action을 dispatch하지 않는다. | Body (Needs) |
| FR-2 | `SelectionModeChangeRequested`는 유지하고 `StateSyncCompleted` effect의 자동 해제에서만 쓴다. | Body (Needs), 상위 검토 |
| FR-3 | `SelectedSchedulesDeletionClicked`는 `UserSelectedSchedulesStore.selectedIds.value` 중 현재 `scheduleResources`에 있는 id만 대상으로 한다. 교집합이 비면 `Absent`다. | Body (Needs) |
| FR-4 | `StateSyncCompleted`, `ScheduleRestoreRequested`, `SelectionModeChangeRequested`에 bootstrap 또는 reducer만 dispatch하는 내부 action이라는 KDoc을 단다. | Body (Needs) |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | `AllReduceKtTest`에 테스트를 먼저 작성한다. | Body (Needs) |
| NFR-2 | 사용자에게 보이는 동작은 바꾸지 않는다(선택 모드 on/off, 삭제 확인). | Labels (Refactor) |
| NFR-3 | CI(unit test, debug·release 빌드, jacoco)가 통과한다. | 저장소 규칙 |

## 인수 조건
- [ ] `SelectionModeClicked`가 다른 action을 dispatch하지 않고 `selectionEnabled`가 바뀌며, 끌 때만 store가 비워진다 (FR-1).
- [ ] 선택 자동 해제는 여전히 동작한다 (FR-2).
- [ ] `scheduleResources`의 `selected`가 늦어도 삭제 대상은 store 값을 따른다 (FR-3).
- [ ] 목록에 없는 id는 대상에서 빠지고, 교집합이 비면 `Absent`다 (FR-3).
- [ ] 세 내부 action에 KDoc이 있다 (FR-4).

## 미결 사항
없음. 판단이 필요한 항목은 상위 검토(고급 모델)의 결정을 따른다(plan.md 참고).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 최초 작성 | 이슈 #1040 본문, #901 |
