# 계획: [Bug] Reconcile Home tag edit state with synced tags and remove dead category actions (#1038)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1038
- Requirements: docs/spec/issue1038/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## 배경/목표
Home의 태그 편집 상태가 이미 삭제되거나 병합된 태그를 계속 들고 있지 않게 하고, 쓰이지 않는 category action을 지우고, 내부 action을 KDoc으로 구분한다. #1006(PR #1012) 위에 쌓는 작업이다.

## 요구사항
requirements.md의 FR-1 ~ FR-5, NFR-1 ~ NFR-2를 따른다.

범위 외: 다른 곳에서 이름이 바뀐 태그의 `Tag` 객체 갱신, 내부/UI action 타입 분리.

## 설계
1. **`TagEditStateMachine.reconcile`** (FR-1, FR-2): `fun reconcile(current: TagEditStep, tags: Collection<Tag>): TagEditStep`를 추가한다. (#1006이 상태를 `TagEditState(revision, step)`로 감싼 뒤로는 step 단위로 판단하고, `HomeReduce`는 `tagEditState.transition { reconcile(it, tags) }`로 적용한다.)
   - 상태가 참조하는 태그 id를 모은다. `None` → 없음, `AwaitTaskSelection` → `tag`, `Rename` → `tag`, `Merge` → `from`, `to`, `Delete` → `tag`, `Processing` → 내부 상태의 id(재귀).
   - 그 id가 모두 `tags`의 id 집합에 있으면 `current`를 그대로, 하나라도 없으면 `None`을 돌려준다.
   - id만 비교한다. 이름이 바뀐 태그의 갱신은 범위 밖이다.
   - state machine에 두는 이유: 상태 타입별 규칙을 이미 이 클래스가 갖고 있고, `HomeEnvironment`가 이미 주입받으며 `HomeReduceKtTest`가 mock으로 경계를 나눈다.
2. **`HomeReduce`** (FR-1 ~ FR-3): `StateSynced`의 `transition<Success>`에서 `tagEditState = environment.tagEditStateMachine.reconcile(current.tagEditState, action.sortedTags)`. `transition<Loading>`은 그대로 `None`.
   - #1006과의 관계(NFR-2): `Processing` 중에 `None`이 되면, 뒤에 오는 CAS(`Processing` → 결과 또는 rollback)는 기대값이 맞지 않아 무시된다. 실패 `Result`는 CAS 뒤에 `getOrThrowMessage`로 던져지므로 실패 메시지는 그대로 보인다. 삭제나 병합이 성공한 경우에는 동기화가 CAS보다 먼저 와도 최종 상태가 `None`으로 같다.
3. **dead action 삭제** (FR-4): `HomeAction`에서 세 object를 지우고, `HomeScreen`에서 dispatch를 감싸던 lambda를 navigation callback 직접 전달로 바꾼다.
4. **KDoc** (FR-5): `StateSynced`, `CompareAndSetTagEditStep`에 bootstrap(`StateSyncFlow`) 또는 reducer만 dispatch하고 UI 코드는 dispatch하지 않는다고 적는다.

## Tasks
실행 순서는 나열 순서다. 테스트를 먼저 쓰고 고친다.

### Task 1
`TagEditStateMachineTest`에 `reconcile` 테스트를 추가한다: 상태 타입마다 참조 태그(`Merge`는 `from`, `to` 각각)가 없을 때 `None`, `Processing`의 내부 상태 태그가 없을 때 `None`, 모두 있을 때 같은 상태, `None`은 `None`. 그다음 설계 1번을 구현한다.
- **Verify**: `:core:component:tag:testDebugUnitTest`(CI).

### Task 2
`HomeReduceKtTest`의 `Success` + `StateSynced` 테스트를 `reconcile` stub 기반으로 바꾸고(결과 상태가 `reconcile`의 결과), `Loading` + `StateSynced`가 `reconcile`을 부르지 않는지 확인한다. 그다음 설계 2번을 구현한다.
- **Verify**: `:feature:home:impl:testDebugUnitTest`(CI).

### Task 3
설계 3번(dead action 삭제). 컴파일로만 확인한다.
- **Verify**: CI의 assemble·unit test.

### Task 4
설계 4번(KDoc). 동작 변경 없음.
- **Verify**: CI.

## Verification
testStrategy: unit

- 선택 이유: reducer와 state machine 로직, action 정리, KDoc만 바뀐다. 화면 레이아웃은 바뀌지 않는다.
- **작업 환경 제약**: 이 작업 환경은 Google Maven(dl.google.com)에 접근할 수 없어 Android 모듈(`:core:component:tag`, `:feature:home:impl`)을 로컬에서 빌드할 수 없다. 검증은 Draft PR의 GitHub CI로 한다.
- 요구사항 대응: FR-1, FR-2: Task 1, 2. FR-3: Task 2. FR-4: Task 3. FR-5: Task 4. NFR-1: Task 1, 2. NFR-2: 설계 2번의 분석과 #1006의 기존 rollback 테스트가 그대로 통과하는 것.

## 미결 사항
없음

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 최초 작성 | requirements.md / 시니어 리뷰 결정(자율 모드) |
| 2026-12-27 | #1006의 revision 모델(`TagEditState(revision, step)`, `CompareAndSetTagEditStep`)을 병합하고 `reconcile`을 `TagEditStep` 기준으로 바꿨다 | feature/issue1006 동기화 |
