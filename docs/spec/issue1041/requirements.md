# 요구사항 분석: [Task] Seed rememberAccumulatedStateStream with the last accumulated value on re-subscription (#1041)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1041
- Parent issue: #901 (항목 A8)
- Labels: Refactor
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: 2026-12-22T10:34:08Z (댓글 없음, 이슈 `updatedAt`)

## 배경과 문제
`epic/issue601`의 `rememberAccumulatedStateStream`(`core/androidx/compose/ktx`, `RememberAccumulatedStateStream.kt`)은 `remember` 안에서 한 번 계산한 `initialValue`를 `scan`의 seed로 쓴다.

- `stateIn`의 `SharingStarted.WhileSubscribed(5_000)`는 구독이 0이 되고 5초가 지나면 upstream collect를 멈추고, 다시 구독되면 upstream을 처음부터 다시 collect한다.
- 다시 collect할 때 `scan`은 처음과 같은 `initialValue`로 시작한다. 그래서 accumulator의 `prev`가 마지막으로 누적된 값이 아니라 처음 값이 된다.
- `AllScreen`의 accumulator(`reuseScheduleListIfUnchanged`)는 `prev`의 `IdentityList`를 재사용해 같은 일정 목록이면 같은 instance를 유지한다. `prev`가 오래된 값이면 재사용에 실패해 `IdentityList`를 새로 만들고, 목록 전체를 다시 diff한다.
- 같은 이유로 다시 collect할 때 `scan`이 seed(오래된 `initialValue`)를 먼저 내보내, 현재 값과 다르면 `StateFlow` 값이 잠시 처음 값으로 돌아간다.

#901은 이 항목을 성능 문제(우선순위 Low)로 분류했다.

## 목표
새 collect마다 마지막으로 누적된 값으로 누적을 시작해, 재구독 뒤에도 accumulator가 직전 결과를 `prev`로 받게 한다.

## 범위
### 포함
- 누적 로직을 composable이 아닌 internal 함수로 떼어 내 JVM 단위 테스트로 검증한다.
- 새 collect의 seed를 마지막 누적 값으로 바꾼다.
- `core/androidx/compose/ktx`에 단위 테스트 설정을 추가한다.

### 제외
- `AllScreen`의 accumulator(`reuseScheduleListIfUnchanged`, `convertToOptimizedState`) 변경
- `WhileSubscribed(5_000)` 시간이나 dispatcher(`Dispatchers.Default`) 변경
- composable의 공개 시그니처 변경

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | 첫 collect는 지금처럼 `initialValueTransform(현재 upstream 값)`으로 시작한다. 이 값이 `StateFlow`의 초기값이자 accumulator의 첫 `prev`다. | Body (Needs) |
| FR-2 | 타임아웃이 지나 collect가 멈춘 뒤 다시 구독되면, accumulator는 마지막으로 누적된 값을 `prev`로 받는다. | Body (Needs) |
| FR-3 | 구독이 없는 동안에도 `StateFlow`의 값은 마지막 누적 값으로 유지된다. | Body (Needs) |
| FR-4 | composable `rememberAccumulatedStateStream`의 시그니처와 `WhileSubscribed(5_000)` 동작을 유지한다. | Body (Needs) |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | FR-1~FR-3의 테스트를 먼저 작성한다. | Body (Needs) |
| NFR-2 | 성능 개선만 하고 화면의 동작은 바꾸지 않는다. | Body (Problem), #901 |

## 인수 조건
- [ ] 첫 구독에서 값과 accumulator의 첫 `prev`가 `initialValueTransform`의 결과다 (FR-1).
- [ ] 타임아웃 뒤 재구독하면 accumulator가 마지막 누적 값(같은 instance)을 `prev`로 받는다 (FR-2).
- [ ] 구독이 없는 동안 `value`가 마지막 누적 값이다 (FR-3).
- [ ] composable의 시그니처가 그대로다 (FR-4).

## 영향 범위
`epic/issue601`(`f65d6404`)의 코드에서 확인했다.

| 모듈 | 파일 | 관련 요구사항 |
|------|------|---------------|
| `:core:androidx:compose:ktx` | `runtime/RememberAccumulatedStateStream.kt` | FR-1~FR-4 |
| `:core:androidx:compose:ktx` | `build.gradle.kts` (테스트 설정 없음) | NFR-1 |
| `:feature:all:impl` | `ui/AllScreen.kt` (유일한 호출처, 변경 없음) | NFR-2 |

## 미결 질문
없음

## 충돌과 메모
- 댓글이 없어 본문과 댓글 사이 충돌은 없다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 초안 작성 | Body, #901 |
