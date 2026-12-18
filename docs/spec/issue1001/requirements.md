# 요구사항 분석: [Bug] Fix StateKit framework gaps found in #901 (bootstrap exceptions, cancellation, contracts) (#1001)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1001
- Parent issue: #901
- Labels: bug, StateKit
- Created: 2026-12-17
- Last Updated: 2026-12-17
- Analysis Baseline: 2026-12-16T10:51:55Z (댓글 없음, 이슈 `updatedAt`)

## 배경과 문제
#901에서 Home/All의 StateKit 사용을 검토하다 찾은 프레임워크 자체의 문제(#901의 B 항목)를 따로 떼어 `master` 기준으로 고치는 이슈다. 이슈 본문은 모든 항목을 `master` 코드로 다시 확인했다고 적고 있다.

1. **예외 하나로 bootstrap이 영구히 멈춘다 (B1)**
   - `FlowBootstrap`(`FlowToBootstraps.kt`)과 `collectWhileSubscribed`(`internal/infra/Flows.kt`)는 action stream을 `catch`나 재시작 없이 `launch` 하나에서 collect한다. upstream flow가 예외를 던지면(예: `.catch`가 없는 repository의 `*AsStream` flow에서 Room `SQLiteException`, DataStore `IOException`) job이 끝나고, store를 다시 만들 때까지 state 동기화가 멈춘다.
   - `RootActionDispatcher.dispatch`도 transition이 예외를 던지거나(transition은 `try` 밖에서 실행됨) `Effect.LifecycleNode`가 예외를 던지면 bootstrap collector로 예외를 던진다. DSL effect는 모두 `LifecycleNode`로 실행되므로, DSL의 `isMatch`나 `transformSource` lambda의 예외도 stream을 끝낸다.
2. **Effect가 `CancellationException`을 수집한다 (B4)**
   - `Effect.kt`(`Node`, `SuspendNode`)와 `DslEffect.kt`(`Node`, `SuspendNode`)가 `Throwable`을 catch한다. 취소가 실패처럼 수집·보고되고, `CoroutineExceptionHandler`가 없으면 `RootActionDispatcher`가 그것을 첫 번째 throwable로 다시 던진다.
3. **`NodeStackPool.use`가 예외 시 반납하지 않는다**
   - `use`에 `try/finally`가 없어, block이 예외를 던지면 `NodeStack`이 사용 중으로 남고 내용도 그대로 남는다. 실패할 때마다 thread-local pool이 stack 하나씩 늘어난다.
4. **`ThrowableCollector`가 병렬 effect에 안전하지 않다 (B5)**
   - 병렬로 launch된 suspend effect들이 동기화되지 않은 `mutableList`에 추가하고, `snapshot()`이 실제 list를 그대로 돌려준다.
   - `master`의 앱은 `Dispatchers.Default`에서 store를 실행하므로(`StateKitPluginInitializer`), 같은 action의 effect 둘이 동시에 `collect`를 호출해 throwable을 잃을 수 있다. StateKit 자체는 serial dispatcher를 요구하지 않는다.
5. **암묵적 계약이 문서화되어 있지 않다 (B3, B6)**
   - effect에 전달되는 `current`는 transition *이전* state다(`RootActionDispatcherTest`로만 고정됨).
   - transition chain은 state를 바꾼 첫 node에서 멈추므로, 같은 action의 두 번째 transition은 무시된다.
   - `dispatch`는 그 action의 모든 suspend effect가 끝난 뒤에 반환된다. 그래서 bootstrap action의 오래 걸리는 effect는 다음 emission을 늦추고, 오류는 effect chain 전체가 끝난 뒤에야 보고된다.
   - `retained{}`에는 제거 경로가 없고 최상위의 `NavBackStackEntry` 범위 화면용이다. key가 없으면 호출 위치마다 별도 store를 갖고(`rememberSaveable` Uuid), 같은 owner 아래 같은 key는 같은 store를 돌려준다. lazy list 안에서는 index가 아니라 `retained(key = stableId)`를 쓴다.

## 목표
bootstrap stream이 예외 하나로 멈추지 않게 하고, 취소·node stack·throwable 수집을 올바르게 만들며, StateKit의 암묵적 계약을 KDoc으로 남긴다. 공개 API는 바꾸지 않는다.

## 범위
### 포함
- bootstrap upstream 예외 보고와 `WhileSubscribed` 재구독 시 재시작
- bootstrap action 하나의 dispatch 실패(transition 또는 effect)를 보고하고 stream 유지
- 앱 store handler가 stray `CancellationException`을 로그로 남기기
- core·DSL의 모든 effect node에서 `CancellationException` 재던지기
- `NodeStackPool.use`의 `try/finally` 반납
- `ThrowableCollector.collect` 동시성 안전, `snapshot()` 복사본 반환
- 항목 5 계약의 KDoc 문서화(`Effect`, `Transition`, `ActionDispatcher`/`Store.dispatch`, `retained`)
- 각 변경의 테스트를 먼저 작성

### 제외
- #901의 기능 단위 항목 A1-A9(태그 편집 rollback, `AllReduce` 실패 처리와 테스트 등)
- 앱의 `StateKitPluginInitializer` dispatcher 설정 변경
- 보류(Deferred): B2(모든 store가 공유하는 serial dispatcher 하나). `master`에는 해당하지 않으며 #601이 `limitedParallelism(1)`을 merge한 뒤 다시 본다.
- 보류(Deferred): B3(bootstrap이 effect를 기다림). 동작은 유지하고 항목 5에 문서화만 한다.

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | bootstrap의 upstream flow 예외를 store의 `CoroutineExceptionHandler`에 보고한다. | Body (Needs) |
| FR-2 | `DeliveryStarted.WhileSubscribed`는 upstream 예외 뒤 다음 구독에서 collect를 다시 시작한다. | Body (Needs) |
| FR-3 | `DeliveryStarted.Eagerly`와 `DeliveryStarted.Lazily`는 upstream 예외를 보고한 뒤 멈춘다. 자동 재시도 loop는 두지 않는다. | Body (Needs) |
| FR-4 | bootstrap action 하나의 dispatch가 실패하면(transition 또는 effect) 그 실패를 보고하고 stream을 유지해, 다음 emission도 dispatch된다. | Body (Needs) |
| FR-5 | core(`Effect.Node`, `Effect.SuspendNode`)와 DSL(`DslEffect.Node`, `DslEffect.SuspendNode`)의 모든 effect node는 effect scope가 취소되어 생긴 `CancellationException`을 수집하지 않고 다시 던진다. scope가 아직 활성 상태인데 던져진 `CancellationException`(예: `withTimeout` 실패)은 다른 예외처럼 수집한다. | Body (Needs) |
| FR-6 | `NodeStackPool.use`는 block이 예외를 던져도 `try/finally`로 `NodeStack`을 반납한다. | Body (Needs) |
| FR-7 | `ThrowableCollector.collect`는 동시 호출에 안전하고, `snapshot()`은 내부 list가 아닌 복사본을 돌려준다. | Body (Needs) |
| FR-8 | 항목 5의 계약(effect의 `current`는 transition 이전 state, transition chain은 state를 바꾼 첫 node에서 멈춤, `dispatch`는 모든 suspend effect가 끝난 뒤 반환, `retained`의 제거 경로·key 규칙)을 `Effect`, `Transition`, `ActionDispatcher`/`Store.dispatch`, `retained`의 KDoc에 적는다. | Body (Needs, 항목 5) |
| FR-9 | store scope에 `CoroutineExceptionHandler`가 없으면 bootstrap의 upstream 예외와 dispatch 실패를 지금처럼 그대로 전파한다(그 bootstrap job은 끝남). 보고와 stream 유지는 handler가 있을 때만 한다. | 사용자 결정 (Q1) |
| FR-10 | `WhileSubscribed`의 "다음 구독"은 기존 규칙을 따른다. 구독 수가 0이 되고 `stopTimeoutMillis`가 지나 비활성이 된 뒤 다시 구독될 때 재시작한다. 타임아웃 안에 다시 구독하면 재시작하지 않는다. | 사용자 결정 (Q2) |
| FR-11 | `Store.dispatch`로 보낸 action의 실패 처리는 바꾸지 않는다. | 사용자 결정 (Q3) |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 각 변경의 테스트를 먼저 작성한다(`:statekit:core:test`, `:statekit:dsl:test`, 필요하면 `:statekit:androidx-lifecycle:test`). | Body (Needs) |
| NFR-2 | 공개 API를 바꾸지 않는다. | Body (Needs) |
| NFR-3 | `./gradlew test`가 통과한다. | Body (Needs) |
| NFR-4 | 수정은 병렬 dispatcher와 serial dispatcher 양쪽에서 동작해야 한다. | Body (Out of scope) |

## 인수 조건
- [ ] upstream flow가 예외를 던지면 store의 `CoroutineExceptionHandler`가 그 예외를 받는다 (FR-1).
- [ ] `WhileSubscribed` bootstrap은 upstream 예외 뒤 다음 구독에서 다시 collect한다 (FR-2).
- [ ] `Eagerly`, `Lazily` bootstrap은 예외를 보고한 뒤 다시 collect하지 않는다 (FR-3).
- [ ] bootstrap action의 transition이나 effect(DSL `isMatch`, `transformSource` 포함)가 예외를 던져도 다음 emission이 dispatch된다 (FR-4).
- [ ] effect scope가 취소된 상태에서 effect node가 던진 `CancellationException`은 `ThrowableCollector`에 수집되지 않고 전파되며, `Node`라면 뒤의 effect가 실행되지 않는다. scope가 활성 상태일 때 던진 것은 수집된다 (FR-5).
- [ ] `NodeStackPool.use`의 block이 예외를 던진 뒤에도 stack이 반납되어 pool이 늘지 않는다 (FR-6).
- [ ] 동시 `collect` 호출에서 throwable이 사라지지 않고, `snapshot()` 결과가 이후 `collect`에 영향받지 않는다 (FR-7).
- [ ] handler가 없으면 예외가 지금처럼 전파된다 (FR-9).
- [ ] `WhileSubscribed`는 비활성(`stopTimeoutMillis` 경과) 뒤 재구독할 때만 다시 collect한다 (FR-10).
- [ ] `Store.dispatch` 경로의 동작이 바뀌지 않는다 (FR-11).
- [ ] 지정된 네 곳의 KDoc에 항목 5의 계약이 적혀 있다 (FR-8).
- [ ] 새 테스트가 각 변경을 다루고 `./gradlew test`가 통과하며 공개 API 변경이 없다 (NFR-1~3).

## 영향 범위
`master`(`72a1dd7f`)의 코드에서 확인한 내용이다.

| 모듈 | 파일 | 관련 요구사항 |
|------|------|---------------|
| `:statekit:core` | `bootstrap/FlowToBootstraps.kt` (`FlowBootstrap`) | FR-1~4 |
| `:statekit:core` | `internal/infra/Flows.kt` (`collectWhileSubscribed`) | FR-2 |
| `:statekit:core` | `store/RootActionDispatcher.kt` (handler가 없으면 첫 throwable을 던짐) | FR-1, FR-4, FR-5 |
| `:statekit:core` | `reduce/Effect.kt` | FR-5, FR-8 |
| `:statekit:core` | `reduce/Transition.kt` | FR-8 |
| `:statekit:core` | `reduce/NodeStackPool.kt` (`use`는 공개 `inline` 함수) | FR-6 |
| `:statekit:core` | `reduce/ThrowableCollector.kt` (공개 class, `internal` 생성자) | FR-7 |
| `:statekit:core` | `dispatch/ActionDispatcher.kt`, `store/Store.kt` | FR-8 |
| `:statekit:dsl` | `dsl/reduce/DslEffect.kt` | FR-4, FR-5 |
| `:statekit:androidx-lifecycle` | `store/compose/Retained.kt` | FR-8 |

- store의 `CoroutineExceptionHandler`는 `:statekit:foundation`의 `createStore`가 store coroutine scope에 붙인다(`StoreConfiguration.defaultCoroutineExceptionHandler`, 앱은 `StateKitPluginInitializer`에서 설정). core의 `createStore`는 전달받은 scope를 그대로 쓴다.
- 기존 테스트: `FlowBootstrapTest`, `RootActionDispatcherTest`, `EffectKtTest`, `NodeStackPoolKtTest`, `ThrowableCollectorTest`(core), `DslEffectKtTest`(dsl).

## 미결 질문
없음

## 충돌과 메모
- 댓글이 없어 본문과 댓글 사이 충돌은 없다.
- 본문의 문제 서술(항목 1~4)은 `master` 코드와 일치함을 확인했다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-17 | 초안 작성 | Body |
| 2026-12-17 | 미결 질문 Q1~Q3를 제안대로 해결하고 FR-9~FR-11로 추가했다 | 사용자 결정 (Gate 1 승인) |
| 2026-12-17 | FR-1/FR-4 보강: bootstrap 코루틴이 취소되지 않았는데 던져진 `CancellationException`도 다른 예외처럼 보고한다 | 코드 리뷰 (F2) |
| 2026-12-18 | FR-5 범위 조정: effect node도 bootstrap과 같이, scope가 활성 상태일 때 던져진 `CancellationException`은 수집한다 | PR #1011 리뷰 |
| 2026-12-18 | 앱 handler의 `CancellationException` 무시 분기 제거를 범위에 추가했다 | PR #1011 리뷰, 사용자 결정 |
