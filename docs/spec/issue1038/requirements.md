# 요구사항 분석: [Bug] Reconcile Home tag edit state with synced tags and remove dead category actions (#1038)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1038
- Parent issue: #901
- Labels: bug
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: 2026-12-22T10:34:04Z (댓글 없음, 이슈 `updatedAt`)

## 배경과 문제
#901의 finding A4, A5와 A6의 Home 부분을 다루는 이슈다. #1006(PR #1012, 태그 편집 실패 시 `Processing` rollback)이 같은 reducer와 테스트를 바꾸므로 그 위에서 작업한다.

1. **태그 편집 상태가 동기화된 태그 목록과 맞춰지지 않는다 (A4)**
   - `HomeReduce`의 `StateSynced` → `Success` transition은 새 태그 목록을 복사하지만 `tagEditState`는 그대로 둔다.
   - `TagEditStateMachine`(`startRename`, `startDelete`, `delete`, `merge`)은 상태에 담긴 `Tag`를 그대로 쓴다. 그 사이 태그가 삭제되거나 병합되었다면 이름 변경·삭제가 이미 없는 `Tag`로 실행될 수 있다.
2. **쓰이지 않는 action (A5)**
   - `HomeAction.TodayCategoryClicked`, `TimetableCategoryClicked`, `AllCategoryClicked`를 처리하는 reducer가 없다. `HomeScreen`은 이 action들을 dispatch한 뒤 navigation callback을 직접 호출한다.
3. **내부 action이 UI action처럼 보인다 (A6, Home)**
   - `StateSynced`와 `CompareAndSetTagEditStep`는 UI action과 같은 sealed type에 있고, 내부용이라는 표시가 없다.

## 목표
동기화된 태그 목록에 없는 태그를 참조하는 태그 편집 상태를 `None`으로 되돌리고, 쓰이지 않는 action을 지우고, 내부 action을 KDoc으로 구분한다.

## 범위
### 포함
- `tagEditState`가 참조하는 태그가 동기화된 목록에 없으면 `None`으로 재설정
- 세 개의 category action과 그 dispatch 호출 삭제(navigation은 유지)
- `StateSynced`, `CompareAndSetTagEditStep`의 KDoc
- `TagEditStateMachineTest`, `HomeReduceKtTest`의 테스트를 먼저 작성

### 제외
- 다른 곳에서 이름이 바뀐 태그에 대해 편집 상태가 들고 있는 `Tag` 객체를 갱신하는 것(지금은 그런 경로가 없음)
- 내부 action과 UI action을 별도 타입으로 나누는 것

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | `Success` 상태에서 `StateSynced`를 받으면, `tagEditState`가 참조하는 태그(`AwaitTaskSelection.tag`, `Rename.tag`, `Merge.from`, `Merge.to`, `Delete.tag`, 그리고 `Processing`의 내부 상태가 참조하는 태그) 중 하나라도 새 태그 목록에 없을 때 `tagEditState`를 `None`으로 바꾼다. | Body (Needs) |
| FR-2 | 참조하는 태그가 모두 목록에 있으면 `tagEditState`를 바꾸지 않는다. 비교는 태그 id로 한다. | Body (Needs, Out of scope) |
| FR-3 | `Loading`에서 `StateSynced`를 받으면 지금처럼 `tagEditState = None`인 `Success`가 된다. | 기존 동작 |
| FR-4 | `HomeAction.TodayCategoryClicked`, `TimetableCategoryClicked`, `AllCategoryClicked`와 `HomeScreen`의 dispatch 호출을 지운다. 각 category 클릭은 지금처럼 navigation callback만 호출한다. | Body (Needs) |
| FR-5 | `StateSynced`와 `CompareAndSetTagEditStep`의 KDoc에 bootstrap이나 reducer만 dispatch하고 UI 코드는 dispatch하지 않는다고 적는다. 타입 구조는 바꾸지 않는다. | Body (Needs) |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 테스트를 먼저 작성한다(`TagEditStateMachineTest`, `HomeReduceKtTest`). | Body (Needs) |
| NFR-2 | #1006의 rollback 동작과 충돌하지 않는다. `Processing` 중에 `None`으로 재설정되면 뒤의 CAS는 아무것도 바꾸지 않고, 실패 메시지는 그대로 보인다. | Parent (#1006과 같은 reducer) |

## 인수 조건
- [ ] 각 상태 타입에서 참조하는 태그(또는 `Merge.to`)가 목록에 없으면 `reconcile`이 `None`을 돌려준다 (FR-1).
- [ ] 참조하는 태그가 모두 있으면 같은 상태를, `None`이면 `None`을 돌려준다 (FR-2).
- [ ] `Success` + `StateSynced`의 결과 `tagEditState`가 `reconcile`의 결과다 (FR-1, FR-2).
- [ ] `Loading` + `StateSynced`는 `reconcile`을 부르지 않고 `None`이다 (FR-3).
- [ ] 세 action이 코드에서 사라지고 컴파일된다 (FR-4).
- [ ] 두 action에 KDoc이 있다 (FR-5).

## 영향 범위
`feature/issue1006`(`cc939e14`)의 코드에서 확인한 내용이다.

| 모듈 | 파일 | 관련 요구사항 |
|------|------|---------------|
| `:core:component:tag` | `edit/TagEditStateMachine.kt` | FR-1, FR-2 |
| `:feature:home:impl` | `HomeReduce.kt` | FR-1~3 |
| `:feature:home:impl` | `HomeAction.kt` | FR-4, FR-5 |
| `:feature:home:impl` | `ui/HomeScreen.kt` | FR-4 |

- 세 category action은 `HomeAction.kt`와 `HomeScreen.kt` 밖에서 참조되지 않는다(테스트, preview 포함).
- 기존 테스트: `TagEditStateMachineTest`(core/component/tag), `HomeReduceKtTest`(feature/home/impl). `genHomeEnvironment`의 `tagEditStateMachine` 기본값은 strict `mockk()`이다.

## 미결 질문
없음

## 충돌과 메모
- 댓글이 없어 본문과 댓글 사이 충돌은 없다.
- #1006 확인: `GetTagEditTaskTransitionFlowUseCase`는 실패 시 rollback 전이(`Processing` → 원래 상태)를 먼저 emit하고 실패 `Result`를 emit한다. `HomeReduce`는 rollback을 CAS로 dispatch한 뒤 실패에서 user message 예외를 던진다. 상태가 이미 `None`이면 CAS는 기대값이 맞지 않아 아무것도 바꾸지 않고, 예외는 그대로 던져진다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 초안 작성 | Body |
| 2026-12-27 | #1006에서 이름이 바뀐 `CompareAndSetTagEditStep`으로 표기를 맞췄다 | feature/issue1006 동기화 |
