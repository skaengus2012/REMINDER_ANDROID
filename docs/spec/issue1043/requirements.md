# 요구사항 분석: [Task] Let StateKit bootstrap dispatch the next action without waiting for suspend effects (#1043)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1043
- Parent issue: #901 (finding B3)
- Related: #1001 (PR #1011, 이 작업의 base). #1001은 이 동작을 문서화만 하고 유지했다.
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: 2026-12-22 (댓글 없음)

## 배경과 문제
`RootActionDispatcher.dispatch`는 transition을 동기로 적용한 뒤(`getAndTransition`), `coroutineScope(block)`으로 그 action의 모든 suspend effect가 끝날 때까지 기다린다. `feature/issue1001`의 bootstrap collector(`FlowToBootstraps.kt`의 `collectReporting`)는 `collect { dispatchReporting(it) }`로 emission마다 `dispatch`가 반환된 뒤에 다음 emission을 받는다.

그래서 bootstrap action에 오래 걸리는 suspend effect가 있으면:
- 다음 emission의 transition(state 동기화)이 그 effect가 끝날 때까지 늦어진다.
- 그 effect의 오류도 effect chain 전체가 끝난 뒤에야 보고된다.

## 목표
bootstrap이 앞 emission의 suspend effect를 기다리지 않고 다음 emission을 dispatch하게 한다. transition은 어떤 dispatcher에서도 emission 순서대로 적용되어야 하고, #1001의 보고 규칙은 그대로 지킨다.

## 범위
### 포함
- bootstrap collector(`collectReporting`)의 dispatch 방식 변경
- #1001이 쓴 KDoc(`ActionDispatcher`, `Store`, `DeliveryStarted`)을 새 동작에 맞게 수정
- `statekit:core`에 테스트를 먼저 작성

### 제외
- `Store.dispatch`와 `RootActionDispatcher`의 동작(#1001 FR-11)
- #901의 다른 항목(A1-A9, B2)
- 앱의 dispatcher 설정(`StateKitPluginInitializer`)

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | bootstrap은 앞 emission의 suspend effect가 끝나기를 기다리지 않고 다음 emission을 dispatch한다. | Body (Needs) |
| FR-2 | transition은 어떤 dispatcher(예: `Dispatchers.Default`)에서도 emission 순서대로 적용된다. | Body (Needs) |
| FR-3 | handler가 있으면 action 하나의 dispatch 실패(transition, effect)는 보고되고 stream은 계속된다. | Body (Needs), #1001 FR-4 |
| FR-4 | handler가 없으면 예외는 지금처럼 bootstrap job 밖으로 전파된다. | Body (Needs), #1001 FR-9 |
| FR-5 | upstream 예외는 이미 실행 중인 effect를 취소하지 않는다. | Body (Needs) |
| FR-6 | `WhileSubscribed`가 멈추면 실행 중인 effect는 취소된다. | Body (Needs) |
| FR-7 | `Eagerly`/`Lazily`는 upstream 예외 뒤 멈추고, `WhileSubscribed`는 비활성 뒤 재구독할 때 다시 collect한다(#1001 FR-2, FR-3, FR-10). | #1001 |
| FR-8 | `Store.dispatch`는 바꾸지 않고, 관련 KDoc을 새 동작에 맞게 고친다. | Body (Needs) |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 테스트를 먼저 작성한다(`:statekit:core:test`). | Body (Needs) |
| NFR-2 | 공개 API를 바꾸지 않는다. | #1001 NFR-2 |
| NFR-3 | `./gradlew test`가 통과한다(GitHub CI). | 관례 |

## 인수 조건
- [ ] emission 1의 suspend effect가 아직 suspend 중일 때 emission 2의 transition이 적용된다 (FR-1).
- [ ] `Dispatchers.Default`에서 많은 emission의 transition이 emission 순서대로 적용된다 (FR-2).
- [ ] 실패한 effect가 보고되고 뒤의 emission이 계속 dispatch된다 (FR-3).
- [ ] handler가 없으면 예외가 전파된다 (FR-4).
- [ ] upstream 예외 뒤에도 실행 중인 effect가 끝까지 실행된다 (FR-5).
- [ ] `WhileSubscribed`가 멈추면 실행 중인 effect가 취소된다 (FR-6).
- [ ] #1001의 `FlowBootstrapTest`, `StoreFactoriesKtTest`가 그대로 통과한다 (FR-7).
- [ ] `Store.dispatch` 코드가 바뀌지 않고, KDoc이 새 동작을 설명한다 (FR-8).

## 영향 범위
| 모듈 | 파일 | 관련 요구사항 |
|------|------|---------------|
| `:statekit:core` | `bootstrap/FlowToBootstraps.kt` (`collectReporting`, `DeliveryStarted` KDoc) | FR-1~7 |
| `:statekit:core` | `dispatch/ActionDispatcher.kt`, `store/Store.kt` (KDoc) | FR-8 |

앱에서 bootstrap을 쓰는 곳(코드로 확인):
- `master`: Home `StateSyncFlow`(`HomeAction.StateSynced`, transition만), `UserMessagePostedFlow`(transition만). bootstrap action에 suspend effect가 없다.
- `epic/issue601`: 위 둘과 All `AllUiStateSyncedFlow`(`AllAction.StateSyncCompleted`). suspend effect는 선택 모드에서 목록이 바뀌면 `SelectionModeChangeRequested(enabled = false)`를 dispatch하는 것 하나뿐이며, 여러 번 실행되어도 결과가 같다.

## 미결 질문
없음

## 충돌과 메모
- #1001의 requirements는 B3를 "동작 유지, 문서화만"으로 두었고, 이 이슈가 그 동작을 바꾼다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 초안 작성 | Body, #1001 |
