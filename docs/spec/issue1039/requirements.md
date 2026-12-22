# 요구사항 분석: [Bug] Surface AllReduce failures as user messages, guard cleanup confirmation, and add AllReduce tests (#1039)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1039
- Parent issue: #901
- Labels: bug
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: 2026-12-22T10:34:05Z (댓글 없음, 이슈 `updatedAt`)

## 배경과 문제
#901에서 Home/All의 StateKit 사용을 검토하다 찾은 All 화면의 항목 A2, A3, A9를 `epic/issue601` 기준으로 고치는 이슈다.

1. **`AllReduce`가 실패 결과를 버린다 (A2)**
   - `deleteSchedule`(두 곳), `scheduleRepository.updateAll`, `scheduleRepository.save`, `editScheduleListResource`, `completedScheduleShownRepository.setShown`, `updateScheduleCompletion`의 결과를 무시한다. 네 곳에는 TODO만 있고, 실패는 로그로도 남지 않는다.
   - 순서 변경 저장이 실패하면 UI는 새 순서를 보여 주지만 DB는 이전 순서로 남는다.
   - Home은 `getOrThrowMessage`로 실패를 `UserMessage`로 바꿔 보고한다(앱의 `StateKitPluginInitializer` handler가 `UserMessageException`을 `userMessageBroadcast.send`로 보낸다). All에는 이런 규칙이 없다.
2. **`CleanupConfirmAnswered`가 확인 상태를 보지 않는다 (A3)**
   - `SchedulesDeletionConfirmAnswered`와 달리 effect가 `completedSchedulesCleanupConfirmation is Present`를 확인하지 않아, 두 번 누르면 정리가 두 번 실행될 수 있다.
3. **`AllReduce` 테스트가 없다 (A9)**
   - `replayStamp` compare-and-set, 선택 자동 해제, 두 확인 흐름이 검증되지 않았다.

## 목표
All 화면의 실패를 Home과 같은 방식으로 사용자 메시지로 보고하고, 순서 변경 저장 실패 시 목록을 저장된 순서로 되돌리며, 정리 확인을 중복 실행에서 보호하고, `AllReduce` 전체 동작을 테스트로 고정한다.

## 범위
### 포함
- `AllEnvironment`에 `UserMessageFactory` 추가와 DI·테스트 generator 연결
- `Result` 실패를 `getOrThrowMessage`로 보고
- `ScheduleJobResult`는 `Failure`만 보고
- 순서 변경 저장 실패 시 복원 후 보고
- `CleanupConfirmAnswered` effect의 `Present` 확인
- `AllReduceKtTest` 추가(테스트 먼저)

### 제외
- 낙관적 완료 토글이 실패했을 때 UI를 되돌리는 것(메시지만 보여 준다)
- `Retrying` 뒤 최종 실패한 job을 보고하는 것
- #1040의 선택 모드 action hop 제거와 삭제 대상 계산 변경

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | `AllEnvironment`는 Home과 같이 `UserMessageFactory`를 갖는다. | Body (Needs) |
| FR-2 | `Result`를 반환하는 호출(`updateAll`, `save`, `editScheduleListResource`, `setShown`)이 실패하면 `getOrThrowMessage { userMessageFactory.createExceptionSource() }`로 `UserMessageException`을 던진다. | Body (Needs) |
| FR-3 | `ScheduleJobResult`를 반환하는 호출(`deleteSchedule` 두 곳, `updateScheduleCompletion`)은 `Failure`일 때만 보고한다. `Success`, `Cancelled`, `Retrying`은 조용히 지나간다. | Body (Needs) |
| FR-4 | 순서 변경 저장(`updateAll`)이 실패하면 먼저 `ScheduleRestoreRequested`로 목록을 저장된 순서로 되돌린 뒤 보고한다. | Body (Needs) |
| FR-5 | `CleanupConfirmAnswered` effect는 확인했고(`confirmed`) 이전 상태의 `completedSchedulesCleanupConfirmation`이 `Present`일 때만 정리를 실행한다. | Body (Needs) |
| FR-6 | 실패 처리 TODO 주석 네 개를 지운다. | Body (Problem 1) |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | `AllReduceKtTest`를 먼저 작성한다. state sync, `replayStamp` compare-and-set, 선택 자동 해제, 두 확인 흐름, 실패 보고를 다룬다. | Body (Needs) |
| NFR-2 | 기존 성공 경로의 동작은 바꾸지 않는다. | #901 |
| NFR-3 | `:feature:all:impl` 테스트와 CI(debug·release 빌드, jacoco)가 통과한다. | 저장소 규칙 |

## 인수 조건
- [ ] Result 반환 호출이 실패하면 effect에서 `UserMessageException`이 보고된다 (FR-2).
- [ ] `deleteSchedule`·`updateScheduleCompletion`이 `Failure`면 보고되고, `Retrying`·`Cancelled`·`Success`면 보고되지 않는다 (FR-3).
- [ ] `updateAll` 실패 시 `ScheduleRestoreRequested`가 dispatch되고 메시지가 보고된다 (FR-4).
- [ ] `CleanupConfirmAnswered(confirmed = true)`라도 확인 상태가 `Absent`면 삭제하지 않는다 (FR-5).
- [ ] `AllReduceKtTest`가 이슈가 나열한 흐름을 모두 다룬다 (NFR-1).

## 미결 사항
없음. 판단이 필요한 항목은 상위 검토(고급 모델)의 결정을 따른다(plan.md 참고).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 최초 작성 | 이슈 #1039 본문, #901 |
