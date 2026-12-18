# 계획: [Bug] Fix StateKit framework gaps found in #901 (bootstrap exceptions, cancellation, contracts) (#1001)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1001
- Requirements: docs/spec/issue1001/requirements.md
- Created: 2026-12-17
- Last Updated: 2026-12-17

## 배경/목표
#901 검토에서 찾은 StateKit 프레임워크 자체의 문제를 `master` 기준으로 고친다. bootstrap stream이 예외 하나로 영구히 멈추지 않게 하고, 취소 예외·node stack 반납·throwable 수집을 바로잡고, 지금까지 테스트로만 고정된 계약을 KDoc으로 남긴다. 공개 API는 바꾸지 않는다.

## 요구사항
requirements.md의 FR-1 ~ FR-11, NFR-1 ~ NFR-4를 따른다.

- FR-1 ~ FR-4, FR-9, FR-10: bootstrap 예외 보고, 재시작 규칙, action 실패 후 stream 유지, handler가 없을 때의 기존 전파 유지.
- FR-5: core·DSL effect node의 `CancellationException` 처리(scope가 취소됐으면 재던지기, 활성 상태면 수집).
- FR-6: `NodeStackPool.use`의 `try/finally` 반납.
- FR-7: `ThrowableCollector` 동시성 안전과 `snapshot()` 복사본.
- FR-8: 계약 KDoc.
- FR-11: `Store.dispatch` 경로는 바꾸지 않는다.

범위 외: #901의 A1-A9, `StateKitPluginInitializer`의 dispatcher 설정, B2(공유 serial dispatcher), B3 동작 변경.

## 설계
production 변경은 `:statekit:core`, `:statekit:dsl`, 그리고 KDoc만 바뀌는 `:statekit:androidx-lifecycle`에 있다. 새 선언은 모두 `private` 또는 `internal`이라 공개 API는 그대로다.

1. **`ThrowableCollector`** (FR-7): 내부 저장소를 `java.util.concurrent.ConcurrentLinkedQueue`로 바꿔 `collect`의 동시 호출에서 항목을 잃지 않게 한다(삽입 순서 유지). `snapshot()`은 `toList()`로 복사본을 돌려준다. 생성자·메서드 시그니처는 그대로다.
2. **`NodeStackPool.use`** (FR-6): `request` 뒤 `try { return block(acc) } finally { release(acc) }`. 공개 `inline` 함수의 시그니처는 그대로다.
3. **core effect** (`Effect.kt`, FR-5): `Effect.Node`와 `Effect.SuspendNode`의 `catch (t: Throwable)` 앞에 `catch (e: CancellationException) { scope.ensureActive(); collector.collect(e) }`를 둔다(`Node`는 effect의 coroutine scope, `SuspendNode`는 띄운 child coroutine의 `ensureActive()`). scope가 활성 상태면 다른 예외처럼 수집한다. `Node`에서 다시 던진 취소는 effect chain과 `dispatch`를 끝내고, `SuspendNode`에서 다시 던진 취소는 그 child coroutine만 취소한다(부모 scope를 실패시키지 않음). 2번 덕분에 node stack은 반납된다.
4. **DSL effect** (`DslEffect.kt`, FR-5): 3번과 같은 방식으로 `DslEffect.Node`, `DslEffect.SuspendNode`를 고친다.
5. **bootstrap 예외 처리** (`FlowToBootstraps.kt`, FR-1 ~ FR-4, FR-9, FR-10): `FlowBootstrap`이 action stream을 직접 `collect(actionDispatcher::dispatch)` 하던 것을 internal helper 하나로 감싼다.
   - action 하나의 `dispatch`를 `try`로 감싼다. 예외가 나면 report하고 다음 emission을 계속 받는다(FR-4).
   - collect 전체를 `try`로 감싼다. upstream 예외가 나면 report하고 collect를 끝낸다(FR-1).
   - report: `currentCoroutineContext()[CoroutineExceptionHandler]`가 있으면 `handleException(context, t)`, 없으면 `throw t`(FR-9, 지금과 같은 전파).
   - `CancellationException`은 두 `try` 모두에서 잡지 않고 다시 던진다.
   - 결과: `Eagerly`, `Lazily`는 report 뒤 job이 끝나 재시도하지 않는다(FR-3). `WhileSubscribed`는 collector가 정상 반환하므로 `collectWhileSubscribed`의 기존 `distinctUntilChanged` 규칙대로 비활성(구독 0, `stopTimeoutMillis` 경과) 뒤 재구독할 때 다시 collect한다(FR-2, FR-10). `internal/infra/Flows.kt`는 바꾸지 않는다.
   - `RootActionDispatcher`는 바꾸지 않는다. handler가 있으면 effect throwable은 이미 handler로 보고되고, 던지는 경우(transition 예외, `LifecycleNode` 예외. DSL의 `isMatch`, `transformSource` 포함)는 5번이 받는다. `Store.dispatch` 경로도 그대로다(FR-11).
6. **KDoc** (FR-8): 동작은 바꾸지 않고 문서만 추가한다.
   - `Effect`: `current`는 transition 이전 state. effect 예외는 수집되어 effect chain이 모두 끝난 뒤 handler로 보고되고, handler가 없으면 첫 예외가 던져진다. `CancellationException`은 수집하지 않는다.
   - `Transition`: chain은 state를 바꾼 첫 node에서 멈추므로 같은 action의 다음 transition은 무시된다.
   - `ActionDispatcher.dispatch`, `Store.dispatch`: action의 모든 suspend effect가 끝난 뒤 반환(또는 `Job` 완료)된다. bootstrap action의 긴 effect는 다음 emission을 늦춘다.
   - `DeliveryStarted`: 각 값의 예외 처리(5번의 결과).
   - `retained`: 제거 경로가 없고 최상위 `NavBackStackEntry` 범위 화면용이다. key가 없으면 호출 위치마다 별도 store, 같은 owner 아래 같은 key는 같은 store. lazy list 안에서는 index가 아닌 `retained(key = stableId)`.

## Tasks
실행 순서는 나열 순서다. 각 Task는 테스트를 먼저 쓰고(red) 수정해서 통과시킨다(green). Task마다 commit rules에 맞춰 commit한다(예: `Fix #1001 - Release NodeStack when use block throws`).

### Task 1
`ThrowableCollectorTest`에 동시 `collect`(여러 thread에서 동시에 많은 수를 넣고 개수 확인)와 `snapshot()` 복사본(snapshot 뒤 collect해도 앞의 결과가 그대로) 테스트를 추가하고 설계 1번대로 고친다.
- **Verify**: `:statekit:core` 테스트에서 새 테스트가 수정 전 실패하고(red) 수정 후 통과한다(green).

### Task 2
`NodeStackPoolKtTest`에 block이 예외를 던진 뒤 stack이 반납되고(`isReady == false`), 같은 thread의 다음 `use`가 같은 stack을 다시 쓰는(pool이 늘지 않는) 테스트를 추가하고 설계 2번대로 고친다.
- **Verify**: Task 1과 같은 방식(red → green).

### Task 3
`EffectKtTest`에 `Effect.Node`, `Effect.SuspendNode`가 던진 `CancellationException`을 scope가 취소된 경우(수집하지 않고 전파, `Node` 뒤 effect는 실행 안 됨)와 활성 상태인 경우(수집)로 나눠 테스트하고 설계 3번대로 고친다.
- **Verify**: Task 1과 같은 방식(red → green).

### Task 4
`DslEffectKtTest`에 `DslEffect.Node`, `DslEffect.SuspendNode`에 대한 같은 테스트를 추가하고 설계 4번대로 고친다.
- **Verify**: `:statekit:dsl` 테스트에서 red → green.

### Task 5
`FlowBootstrapTest`에 upstream 예외 테스트를 추가하고 설계 5번의 upstream 부분을 구현한다.
- handler가 있을 때 `Eagerly`, `Lazily`, `WhileSubscribed` 각각 handler가 예외를 받는다(FR-1).
- `Eagerly`, `Lazily`는 report 뒤 다시 collect하지 않는다(FR-3).
- `WhileSubscribed`는 비활성 뒤 재구독하면 다시 collect하고, 타임아웃 안에 재구독하면 다시 collect하지 않는다(FR-2, FR-10).
- handler가 없으면 예외가 bootstrap job 밖으로 전파된다(FR-9).
- **Verify**: `:statekit:core` 테스트에서 red → green.

### Task 6
`FlowBootstrapTest`에 action 하나의 `dispatch`가 예외를 던져도 다음 action이 dispatch되고 handler가 예외를 받는 테스트를 추가하고 설계 5번의 action 부분을 구현한다(FR-4). store 수준 테스트(`StoreFactoriesKtTest`)도 추가한다. 실제 `createStore`에 handler를 붙이고, bootstrap의 첫 action에서 transition이 던지는 경우와 `Effect.LifecycleNode`가 던지는 경우에 둘째 action이 state에 반영되는지 확인한다.
- **Verify**: `:statekit:core` 테스트에서 red → green.

### Task 7
설계 6번의 KDoc을 추가한다(`Effect`, `Transition`, `ActionDispatcher`, `Store`, `DeliveryStarted`, `retained`). 코드 동작은 바꾸지 않는다.
- **Verify**: `:statekit:core`, `:statekit:dsl` 컴파일과 테스트 통과. `Retained.kt`는 `git diff`로 KDoc 외 변경이 없는지 확인한다.

### Task 8
최종 검증과 범위 확인.
- **Verify**: `:statekit:core`, `:statekit:dsl` 전체 테스트 통과. `git diff master`에서 새 선언이 모두 `private`/`internal`이고 공개 선언의 시그니처 변경이 없다(NFR-2). 변경 파일이 `statekit/`, `docs/spec/issue1001/`, `StateKitPluginInitializer.kt`에만 있다. Draft PR의 GitHub CI(`jacocoTestReportJvm`, `jacocoTestReportRelease`, `assembleDebug`, 전체 unit test 포함)가 통과한다(NFR-3).

## Verification
testStrategy: unit

- 선택 이유: StateKit 프레임워크 로직과 KDoc만 바꾸고 Compose / layout UI는 바꾸지 않는다. 실기기 확인도 필요 없다.
- **작업 환경 제약**: 이 작업 환경은 Google Maven(dl.google.com)에 접근할 수 없어 저장소의 Gradle 빌드가 Android Gradle Plugin을 받지 못하고 설정 단계에서 멈춘다. 그래서 로컬 검증은 저장소 밖의 임시 JVM 빌드(Maven Central만 사용, 같은 Kotlin 2.3.21·coroutines 1.11.0·mockk·JUnit 버전)로 `statekit/core`, `statekit/dsl`, `statekit/test`, `testkit`의 소스와 테스트를 그대로 컴파일·실행한다. 이 빌드는 저장소에 들어가지 않는다. `./gradlew test` 전체(NFR-3)와 `:statekit:androidx-lifecycle`의 컴파일은 Draft PR의 GitHub CI로 확인한다.
- 요구사항 대응:
  - FR-1, FR-2, FR-3, FR-9, FR-10: Task 5
  - FR-4: Task 6
  - FR-5: Task 3, 4
  - FR-6: Task 2
  - FR-7: Task 1
  - FR-8: Task 7
  - FR-11: 설계상 `Store.dispatch`와 `RootActionDispatcher`를 바꾸지 않으며, 기존 `StoreImplTest`, `RootActionDispatcherTest`가 그대로 통과한다(Task 8).
  - NFR-1: Task 1 ~ 6의 red → green. NFR-2, NFR-3: Task 8. NFR-4: Task 1의 동시성 테스트와, dispatcher를 가정하지 않는 설계(공유 상태는 `ThrowableCollector`뿐).

## 미결 사항
없음

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-17 | 최초 작성 | requirements.md / 사용자 결정 (Gate 1) |
| 2026-12-17 | 코드 리뷰 반영: bootstrap이 활성 상태일 때 던져진 `CancellationException`은 취소로 보지 않고 보고한다(Task 5 보강). handler 없는 dispatch 실패 테스트, DSL `isMatch`/`transformSource` bootstrap 테스트, dispatcher와 `LifecycleNode` 계약 KDoc 보강을 추가했다 | 리뷰어 지적 F1~F7 |
| 2026-12-18 | PR #1011 리뷰 반영: effect node도 활성 scope에서 던져진 `CancellationException`은 수집하도록 설계 3·4번과 Task 3·4 테스트를 바꿨다. bootstrap의 handler 없는 취소 동작과 `retained` 재진입 동작을 KDoc에 적었다 | PR #1011 리뷰 |
| 2026-12-18 | 앱 handler의 `CancellationException` 무시 분기를 제거했다(dispatcher 설정은 그대로 범위 밖) | PR #1011 리뷰, 사용자 결정 |
