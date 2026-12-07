# Plan: Preserve related data and use delete-insert on schedule completion (#745)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/745
- Requirements: docs/spec/issue745/requirements.md
- Created: 2026-12-07
- Last Updated: 2026-12-08

## Context/Goals
- 반복 schedule의 완료 처리로 삽입되는 복사본은 tag가 없고 `isComplete`가 현재 값이다. 두 문제를 고친다.
- 완료 처리 로직을 `ScheduleDAO`에서 `core/local`의 transaction으로 옮긴다.
- 반복 없는 schedule은 제자리 update를 유지한다. 이슈 본문의 delete-and-insert와 fade 애니메이션은 사용자 결정으로 제외됐다.

## Requirements
requirements.md의 FR-3, FR-4, FR-6, FR-8, FR-9, FR-10, NFR-1, NFR-2를 따른다. worker, `UpdateAllScheduleQuery.Completes`, `ScheduleCompletionBacklogRepository`, UI, CI 설정은 변경하지 않는다.

## Architecture/Design

### `UpdateScheduleCompletesTransaction` (새 파일, public)
`database/transaction`의 기존 방식을 따른다: `@Reusable`, `@Inject internal constructor`, `suspend operator fun invoke(idToCompleteTable: Map<Long, Boolean>)`. `invoke`가 전체를 `TransactionScope.runIn`으로 감싸며, 내부 함수와 helper는 transaction을 새로 열지 않는다.

기존 `ScheduleDAO.updateByCompletes`의 분기와 순서를 그대로 옮긴다.

1. 대상 id의 schedule을 조회하고, 목표 값과 현재 값이 같은 것은 제외한다. 존재하지 않는 id는 조회에서 빠진다.
2. 현재 `isComplete`별로 묶고, 목표 그룹의 max `visiblePriority`(없으면 -1)를 구한다.
3. 기존 `visiblePriority` 순서대로 `max + index + 1`을 부여하며 두 경로 중 하나를 호출한다.

두 경로는 별도의 private 함수로 둔다.

| 함수 | 대상 | 동작 |
|------|------|------|
| `completeNonRepeating` | `repeatType == null` | 같은 id로 `isComplete`(목표 값)와 `visiblePriority`를 update |
| `insertCompletionCopy` | `repeatType != null` | 새 id, 목표 `isComplete`, `repeatType`/`repeatInterval`은 null로 insert 후 `CopyScheduleExtra` 호출. 원본은 변경하지 않음 |

`completeNonRepeating`에는 나중에 remove -> insert로 바꿀 때 필요한 작업을 짧은 주석으로 남긴다. 이 함수 하나를 교체하면 되도록 호출부는 결과에 의존하지 않는다.

```kotlin
// Updated in place because the id is the identity of a schedule.
// Switching to remove -> insert also requires re-pointing backlogs to the new id
// and handling stale schedule ids in the workers.
```

### `CopyScheduleExtra` (새 파일, internal)
- `invoke(fromScheduleId: Long, toScheduleId: Long)`
- 원본의 tag id를 읽어 기존 `InsertAndGetScheduleExtra`를 `repeatDetailAggregates = emptySet()`으로 호출한다. 새 insert 로직은 만들지 않는다.
- `ScheduleTagListDAO`에 suspend 조회 `findTagIdsByScheduleId`를 추가한다.

### `ScheduleDAO`
- `updateByCompletes`와 그 `@Transaction`을 제거한다.
- transaction이 필요로 하는 함수만 `internal`로 연다: `insert`, `update`, `findByIds`, `findMaxVisiblePriorityByComplete`. `internal` DAO 함수는 `RepeatDetailDAO`에 선례가 있다.

### 상위 계층
- `LocalScheduleRepository`는 `scheduleDAO.updateByCompletes` 대신 `UpdateScheduleCompletesTransaction`을 호출한다. `AppScopeDataModule`에서 주입한다.

### Test 구성
- `core/local/src/test`를 새로 만들고 in-memory `ReminderDatabase`를 Robolectric에서 실행한다.
- dependency: `org.robolectric:robolectric`(version catalog에 추가, 4.16 기준), `projects.testkit`. Context는 `RuntimeEnvironment.getApplication()`을 사용해 `androidx.test:core`를 추가하지 않는다.
- Robolectric SDK는 `src/test/resources/robolectric.properties`에 `sdk=35`(현재 `targetSdk`)로 고정한다.
- jacoco plugin을 적용하지 않으므로 이 test는 local에서만 실행된다.

### 알려진 위험 (수용)
worker가 `updateAll`과 backlog 삭제 사이에 취소되거나 실패해 다시 실행되면 반복 schedule의 복사본이 중복 삽입될 수 있다. OQ-1 결정에 따라 이번에는 다루지 않는다.

## Tasks
실행 순서는 1 → 8 → 4 → 5다.

1. `core/local`에 Robolectric test 환경을 추가하고, in-memory DB에 schedule과 tag를 저장해 다시 읽는 test를 작성한다.
   - 파일: `gradle/libs.versions.toml`(알파벳 순서 유지), `core/local/build.gradle.kts`, `core/local/src/test/resources/robolectric.properties`, test 파일
   - **Verify**: `./gradlew :core:local:testDebugUnitTest`
2. ~~Task 2~~ (Dropped: backlog 이전이 범위에서 빠졌고, tag 연결은 Task 8로 대체)
3. ~~Task 3~~ (Dropped: `insertByCompletesAndGet`을 만들지 않고 로직을 transaction으로 옮김)
4. `UpdateScheduleCompletesTransaction`을 test와 함께 추가하고, 필요한 `ScheduleDAO` 함수를 `internal`로 연다. 기존 `updateByCompletes`는 Task 5까지 둔다.
   - **Verify**: `./gradlew :core:local:testDebugUnitTest`. 다음을 확인한다.
     - 반복 없음: 같은 id가 목표 `isComplete`를 가지며 row 수가 늘지 않고 tag와 backlog 유지
     - 반복: 원본과 `repeat_detail`, backlog 유지. 복사본은 목표 `isComplete`와 원본의 tag를 가지며 반복 정보와 backlog 없음
     - 목표 값과 현재 값이 같거나 존재하지 않는 id는 변화 없음
     - `visiblePriority`: 목표 그룹의 맨 뒤, 기존 상대 순서(두 방향이 섞인 입력 포함)
     - `CopyScheduleExtra`가 예외를 던지면 앞서 처리한 update와 insert까지 rollback
5. `LocalScheduleRepository`와 `AppScopeDataModule`을 새 transaction에 연결하고 `LocalScheduleRepositoryTest`를 갱신한다. `ScheduleDAO.updateByCompletes`를 제거한다.
   - **Verify**: `./gradlew :core:local:testDebugUnitTest :core:data-impl:testDebugUnitTest :app:assembleDebug`
6. ~~Task 6~~ (Dropped: `ScheduleCompletionBacklogRepository`를 변경하지 않음)
7. ~~Task 7~~ (Dropped: fade 애니메이션과 check 표시 깜빡임이 범위에서 빠져 실기기 확인 대상이 없음)
8. `ScheduleTagListDAO.findTagIdsByScheduleId`와 `CopyScheduleExtra`를 test와 함께 추가한다.
   - **Verify**: `./gradlew :core:local:testDebugUnitTest` (원본의 tag만 대상에 연결, 원본 유지, tag가 없으면 insert 없음, `repeat_detail` 미복사)

## Verification
testStrategy: unit

- Compose와 layout UI를 변경하지 않으므로 `unit`을 선택한다.
- 범위: `./gradlew :core:local:testDebugUnitTest :core:data-impl:testDebugUnitTest`, `./gradlew :app:assembleDebug`(DI 구성 확인)
- `core/local`의 test는 CI에서 실행되지 않으므로 PR 전에 local 실행 결과를 확인한다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-07 | Initial draft | requirements.md, 사용자 결정 (OQ-1 ~ OQ-6) |
| 2026-12-08 | 범위 변경 반영: 제자리 update 유지, backlog 이전/삭제와 상위 query 변경 제외, 로직을 transaction으로 이동, `CopyScheduleExtra` 추가. Task 2, 3, 6, 7 Dropped, Task 8 추가, 미결 사항(Q-1, Q-2) 해소 | 사용자 결정 (Gate 2) |
