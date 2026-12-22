# 계획: [Bug] Surface AllReduce failures as user messages, guard cleanup confirmation, and add AllReduce tests (#1039)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1039
- Requirements: docs/spec/issue1039/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## 배경/목표
`AllReduce`가 버리던 실패 결과를 Home과 같은 `UserMessage` 규칙으로 보고하고, 순서 변경 저장 실패 시 목록을 되돌리며, 정리 확인을 중복 실행에서 보호한다. 먼저 `AllReduceKtTest`로 현재 동작을 고정하고, 바뀌는 동작은 실패하는 테스트부터 쓴다.

## 요구사항
requirements.md의 FR-1 ~ FR-6, NFR-1 ~ NFR-3을 따른다. 범위 외: 완료 토글 UI rollback, `Retrying` 뒤 최종 실패 보고, #1040 항목.

## 설계
변경은 `:feature:all:impl`에만 있다.

1. **`AllEnvironment`** (FR-1): 생성자 마지막에 `val userMessageFactory: UserMessageFactory`를 추가한다. `HomeEnvironment`와 같이 Hilt가 `AppScopeUserMessageModule`의 singleton을 주입하므로 DI 모듈 변경은 없다. 테스트 `genAllEnvironment`에도 같은 인자를 추가한다.
2. **`Result` 실패** (FR-2): `setShown`, `updateAll`, `save`, `editScheduleListResource`의 결과에 `getOrThrowMessage { environment.userMessageFactory.createExceptionSource() }`를 붙인다.
3. **`ScheduleJobResult` 실패** (FR-3): `AllReduce.kt`에 private 확장 `ScheduleJobResult.throwMessageIfFailure(userMessageFactory)`를 둔다. `Failure`일 때만 `Result.failure<Unit>(throwable).getOrThrowMessage { ... }`로 던진다. `getOrThrowMessage`를 거치므로 `throwable`이 이미 `UserMessageException`이면 그 메시지를 유지하는 규칙도 Result 경로와 같다. `Success`·`Cancelled`·`Retrying`은 아무것도 하지 않는다.
4. **순서 변경 실패** (FR-4): `updateAll`이 실패하면 기존 잘못된 순서 처리와 같은 `ScheduleRestoreRequested(prevScheduleResources = current.scheduleResources, prevReplayStamp = current.replayStamp)`를 먼저 dispatch(완료까지 대기)한 뒤 메시지를 던진다. CAS가 맞지 않으면(그 사이 새 sync가 옴) 복원은 무시되고 메시지만 보고된다. 새 sync가 이미 최신 목록을 그리므로 그것으로 충분하다.
5. **정리 확인 보호** (FR-5): `CleanupConfirmAnswered` effect를 `SchedulesDeletionConfirmAnswered`와 같은 모양으로 바꾼다. `!action.confirmed`이거나 이전 상태의 `completedSchedulesCleanupConfirmation !is Present`면 바로 반환한다. 두 번째 탭은 첫 탭의 transition이 이미 `Absent`로 바꾼 상태를 보므로 삭제하지 않는다(store dispatcher는 serial).
6. **TODO 제거** (FR-6): 네 개의 TODO 주석을 지운다.

## Tasks
실행 순서는 나열 순서다. 테스트를 먼저 쓰고(red) 수정해서 통과시킨다(green). Task마다 commit한다.

### Task 1
`AllTestGenerator.kt`에 `genAllUiStateSuccess`, `genAllActionStateSyncCompleted`, `genAllScheduleListStats` 등 generator를 추가하고, 현재 동작을 고정하는 `AllReduceKtTest`를 작성한다: StateSyncCompleted(Loading→Success 기본값, Success의 필드 갱신·`replayStamp` 0·메뉴/선택/확인 유지, effect의 선택 자동 해제 세 경우), `ScheduleRestoreRequested` CAS, ItemPositionUpdated의 잘못된 순서 복원과 올바른 id 목록 저장, 정리·삭제 확인 transition과 삭제 matrix, 메뉴, 선택 저장소 교체, 선택 모드 on/off, 추가(빈 note → null), 편집(없는 id → 호출 안 함), 완료 항목 표시 토글, 완료 갱신.
- **Verify**: 현재 코드에서 모두 통과한다(동작 고정).

### Task 2
`AllEnvironment`에 `userMessageFactory`를 추가하고(`genAllEnvironment` 포함), 실패 보고 테스트를 먼저 추가한다: `setShown`, `save`, `editScheduleListResource` 실패, `deleteSchedule`(정리·선택 삭제) `Failure`, `updateScheduleCompletion` `Failure`는 `UserMessageException`, `Retrying`·`Cancelled`는 보고 없음. 그 뒤 설계 2·3·6번을 구현한다.
- **Verify**: 새 실패 테스트가 수정 전 실패하고(red) 수정 후 통과한다(green).

### Task 3
`updateAll` 실패 시 `ScheduleRestoreRequested` dispatch와 메시지 보고를 함께 확인하는 테스트를 먼저 추가하고 설계 4번을 구현한다.
- **Verify**: red → green.

### Task 4
`CleanupConfirmAnswered(confirmed = true)`이고 이전 상태가 `Absent`면 삭제하지 않는 테스트를 먼저 추가하고 설계 5번을 구현한다.
- **Verify**: red → green.

### Task 5
최종 검증. `git diff`가 `feature/all/impl`과 `docs/spec/issue1039/`에만 있는지 확인하고, Draft PR의 GitHub CI(unit test, debug·release 빌드, jacoco)가 통과하는지 본다.

## Verification
testStrategy: unit

- 선택 이유: reducer 로직과 environment만 바꾸고 Compose/layout UI는 바꾸지 않는다.
- **작업 환경 제약**: 이 작업 환경은 Google Maven에 접근할 수 없어 저장소 Gradle 빌드를 실행할 수 없다. 로컬에서는 저장소 밖의 임시 JVM 빌드(Maven Central만 사용)에 `AllReduce`와 의존하는 순수 Kotlin 소스를 그대로 연결하고, Android 전용 annotation·`ViewModel`만 stub으로 두어 `AllReduceKtTest`를 실행한다. 이 빌드는 저장소에 들어가지 않는다. 최종 확인은 Draft PR의 GitHub CI로 한다.
- 요구사항 대응: FR-1 ~ FR-3, FR-6: Task 2. FR-4: Task 3. FR-5: Task 4. NFR-1: Task 1 ~ 4. NFR-2: Task 1의 동작 고정 테스트. NFR-3: Task 5.

## 결정 사항 (상위 검토)
- `ScheduleJobResult`는 `Failure`만 보고한다. `Retrying`은 WorkManager가 다시 시도하는 중이므로 오류가 아니다.
- 순서 변경 실패는 기존 잘못된 순서 경로(`ScheduleRestoreRequested`)를 재사용한다.
- 완료 토글 UI rollback과 `Retrying` 뒤 최종 실패 보고는 범위 밖이다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 최초 작성 | requirements.md, 상위 검토 결정 |
