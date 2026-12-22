# 계획: [Task] Let StateKit bootstrap dispatch the next action without waiting for suspend effects (#1043)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1043
- Requirements: docs/spec/issue1043/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## 배경/목표
bootstrap collector가 emission마다 `dispatch`(모든 suspend effect 종료까지 대기)를 기다려, 긴 suspend effect가 state 동기화와 오류 보고를 늦춘다. 다음 emission이 앞 emission의 suspend effect를 기다리지 않게 하되, transition 순서와 #1001의 보고 규칙은 지킨다.

## 요구사항
requirements.md의 FR-1 ~ FR-8, NFR-1 ~ NFR-3을 따른다.

## 설계
production 코드 변경은 `statekit/core/.../bootstrap/FlowToBootstraps.kt`의 private 함수 `collectReporting` 하나다. 나머지는 KDoc이다. `RootActionDispatcher`, `Store.dispatch`, `internal/infra/Flows.kt`는 바꾸지 않는다.

1. **emission마다 child coroutine** (FR-1, FR-2): `collectReporting`은 `coroutineScope { ... }` 안에서 collect하고, emission마다 `launch(start = CoroutineStart.UNDISPATCHED) { dispatchReporting(action) }`를 띄운다.
   - `UNDISPATCHED`라 child는 collect하는 thread에서 바로 실행된다. `dispatch`의 transition(`getAndTransition`)과 동기 effect(`Node`, `LifecycleNode`), suspend effect의 launch는 suspend 지점이 없으므로 `launch`가 반환되기 전에 끝난다. 그래서 dispatcher와 관계없이 transition은 emission 순서대로 적용된다.
   - child가 suspend하는 곳은 `dispatch`의 `coroutineScope(block)`이 suspend effect를 기다리는 지점뿐이다. 그때 `launch`가 반환되고 collect가 다음 emission을 받는다. 겹치는 것은 suspend effect뿐이다.
   - 다음 child를 띄우기 전에 scope의 `ensureActive()`를 확인한다. handler가 없어 앞 child가 실패해 scope가 취소된 뒤에는 다음 emission을 dispatch하지 않는다(`flow {}`가 아닌 upstream에서도).
2. **보고 규칙** (FR-3 ~ FR-6)
   - handler가 있으면 `dispatchReporting`이 실패를 보고하므로 child는 실패하지 않고 stream은 계속된다(FR-3).
   - handler가 없으면 child가 실패하고, 구조적 동시성대로 scope가 다른 child와 collect를 취소한 뒤 예외를 던져 bootstrap job이 실패한다(FR-4). 지금과 같은 즉시 전파다.
   - 활성 상태에서 던져진 `CancellationException`(handler 없음)은 child만 취소하고 끝나지 않도록 scope를 같은 예외로 취소한다. #1001처럼 bootstrap job을 조용히 취소하고 stream을 멈춘다.
   - upstream 예외는 `coroutineScope` 안의 `try`에서 잡는다. handler가 있으면 보고하고 본문이 정상 반환되므로, `coroutineScope`는 실행 중인 child(effect)를 취소하지 않고 끝날 때까지 기다린다(FR-5). handler가 없으면 지금처럼 바로 던진다(실행 중인 effect는 취소된다).
   - `WhileSubscribed`가 멈추면 `collectLatest`가 collector를 취소하고, scope의 child도 함께 취소된다(FR-6).
3. **재시작 규칙** (FR-7): collector는 upstream이 끝나거나 예외가 보고된 뒤, 실행 중인 effect가 모두 끝나면 정상 반환한다. `Eagerly`/`Lazily`의 job은 그때 끝나고, `WhileSubscribed`의 재구독 규칙은 `collectWhileSubscribed`가 그대로 처리한다.
4. **KDoc** (FR-8): `ActionDispatcher.dispatch`, `Store.dispatch`, `DeliveryStarted`에서 "bootstrap의 긴 effect가 다음 emission을 늦춘다"를 새 동작으로 바꾼다. upstream이 빠르게 emit하고 effect가 느리면 effect가 계속 쌓인다는 것(backpressure가 없어짐)도 적는다.

## Tasks
실행 순서는 나열 순서다. 각 Task는 테스트를 먼저 쓰고(red) 고쳐서 통과시킨다(green).

### Task 1
`FlowBootstrapTest`에 다음 테스트를 추가한다. 실제 `RootActionDispatcher`를 쓰려고 `createStore`를 쓰거나, `ActionDispatcher` mock에서 suspend를 흉내 낸다.
- emission 1의 suspend effect가 suspend 중일 때 emission 2가 dispatch된다(red).
- upstream 예외 뒤에도 실행 중인 effect가 끝까지 실행된다(red: 지금은 effect가 끝난 뒤에야 예외가 나므로, effect 중 예외가 나는 upstream으로 확인).
- 실패한 effect가 보고되고 뒤의 emission이 계속된다, handler가 없으면 전파된다, `WhileSubscribed`가 멈추면 실행 중인 effect가 취소된다, handler 없이 활성 상태에서 던진 `CancellationException`은 stream을 멈춘다(동작 고정용, 지금도 통과).
- **Verify**: 새 테스트 중 FR-1, FR-5 테스트가 수정 전 실패한다.

### Task 2
설계 1~3번대로 `collectReporting`을 고친다.
- **Verify**: `:statekit:core:test` 전체 통과(green).

### Task 3
`StoreFactoriesKtTest`에 store 수준 테스트를 추가한다: bootstrap action에 긴 suspend effect가 있어도 다음 emission의 transition이 바로 state에 반영된다. `Dispatchers.Default`에서 많은 emission의 transition 순서를 확인하는 테스트도 둔다.
- **Verify**: 수정 전 커밋 기준으로 긴 effect 테스트가 실패하고 수정 후 통과한다.

### Task 4
설계 4번의 KDoc을 고친다.
- **Verify**: `:statekit:core`, `:statekit:dsl` 테스트 통과.

### Task 5
최종 검증. `git diff origin/feature/issue1001`에서 공개 선언 변경이 없고 변경 파일이 `statekit/core`와 `docs/spec/issue1043/`에만 있는지 확인한다. Draft PR의 GitHub CI가 통과한다.

## Verification
testStrategy: unit

- 선택 이유: StateKit 프레임워크 로직과 KDoc만 바꾸고 UI는 바꾸지 않는다.
- **작업 환경 제약**: 이 환경은 Google Maven에 접근할 수 없어 저장소의 Gradle 빌드를 실행할 수 없다. 로컬 검증은 저장소 밖의 임시 JVM 빌드(Maven Central만 사용, 같은 Kotlin·coroutines·mockk·JUnit 버전)로 `statekit/core`, `statekit/dsl`, `statekit/test`, `testkit`의 소스와 테스트를 그대로 실행한다. `./gradlew test` 전체는 Draft PR의 GitHub CI로 확인한다.
- 요구사항 대응: FR-1, FR-5 → Task 1·2(red → green). FR-2 → Task 3. FR-3, FR-4, FR-6, FR-7 → Task 1과 #1001의 기존 테스트. FR-8 → Task 4. NFR → Task 5.

## 위험
- 의도한 프레임워크 동작 변경은 이것 하나다. `master`의 bootstrap action(Home `StateSynced`, `UserMessagePosted`)에는 suspend effect가 없어 영향이 없다. `epic/issue601`에서는 All `StateSyncCompleted`의 선택 모드 자동 해제 effect만 겹쳐 실행될 수 있고, 여러 번 실행되어도 결과가 같다.
- upstream이 빠르게 emit하고 effect가 느리면 effect가 계속 쌓인다(KDoc에 적는다).

## 미결 사항
없음

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 최초 작성 | requirements.md, senior review 계획 |
