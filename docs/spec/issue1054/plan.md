# Plan: [Task] Visualize StateKit state with Flocon (#1054)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1054
- Requirements: docs/spec/issue1054/requirements.md
- Created: 2026-12-26
- Last Updated: 2026-12-28

## 배경 및 목표
StateKit state는 지금 `reduce.trace` 로그(클래스 이름만 출력)로만 확인할 수 있다. 디버그 빌드에서 Flocon 데스크톱 앱으로 store별 현재 state와 변화 이력을 볼 수 있게 한다.

## 요구사항
- 현재 state는 Flocon Dashboard에, 변화 이력은 Flocon Tables에 표시한다. 데스크톱에서의 action dispatch는 하지 않는다.
- 이력에는 action, 처리 전 state, 처리 후 state를 기록한다.
- `statekit/foundation`에 Flocon을 모르는 범용 관찰 hook을 추가한다.
- 모든 store를 자동 수집하고 state 클래스 이름으로 구분한다.
- 디버그 빌드에만 적용한다 (`debugImplementation`, `src/debug`).
- 필드 단위로 줄바꿈하고, 필드당 200자를 넘는 값은 자른다. 마스킹하지 않는다.
- sealed state는 상위 타입(예: `HomeUiState`)으로 묶되, 현재 state와 이력에는 `reduce.trace` 로그처럼 실행 시점의 클래스 이름(예: `HomeUiState.Loading`, `HomeUiState.Success`)을 함께 표시한다.
- Flocon `2.0.0` 유지, 기존 `reduce.trace` 로그 유지.

## 아키텍처 및 설계

### 관찰 hook (`statekit/foundation`, `plugins` 패키지)
```kotlin
interface GlobalStateObserver {
    fun onStoreCreated(initState: Any)
    fun onActionProcessed(action: Any, before: Any, after: Any, stateVersion: Long)
}
```
- `StoreConfiguration`에 `defaultStateObservers: Collection<GlobalStateObserver> = emptyList()`를 추가한다. `statekit/core`는 수정하지 않는다.
- `createStore`는 `createStoreOrigin` 호출 **전에** `onStoreCreated`를 호출한다. `DeliveryStarted.Eagerly` bootstrap의 action이 먼저 처리되는 것을 막기 위해서다.
- 처리 후 state 수집 (`StoreFactories.kt`의 `createStoreMaterialReduce`). observer가 있을 때만 적용한다.
  - transition을 `Transition.LifecycleNode`로 감싼다. 원본의 `transitionTo` 결과가 `current`와 다르면 `next`와 version을 store별 `ThreadLocal`에 저장한다. 재시도하면 덮어쓴다.
  - version은 모든 store가 공유하는 counter에서 transition을 시도할 때마다 뽑는다. `current`를 읽은 뒤에 뽑으므로 state가 바뀐 순서대로 커진다. state가 바뀌지 않으면 `0`이다.
  - 관찰용 `Effect.Node`를 `Effect.Composite`의 **head**에 둔다. `ThreadLocal` 값을 꺼내 `next`를 얻고(없으면 `current`), `onActionProcessed`를 호출한다. head effect는 transition과 같은 thread에서 중단 없이 이어 실행된다.
  - 이렇게 하는 이유: `getAndUpdate`는 경합 시 transition을 다시 실행하므로 transition 안에서 바로 알리면 반영되지 않은 결과가 기록될 수 있다. effect는 반영이 끝난 뒤 dispatch당 한 번, 반영에 쓰인 `current`를 받는다.
  - head에 두므로 부모 action이 effect가 dispatch한 자식 action보다 먼저 기록된다.
- 전제와 한계
  - transition이 순수 함수여야 값이 정확하다 (`getAndUpdate`의 전제와 같다).
  - `onActionProcessed`의 호출 순서는 state가 바뀐 순서와 다를 수 있다. 현재 state는 `stateVersion`이 더 큰 값으로만 갱신한다. Tables의 행 순서는 호출 순서를 따른다.
  - `getAndUpdate`는 값을 `equals`로 비교하므로, transition 도중에 state가 다른 값이 되었다가 되돌아오면 version 순서가 어긋날 수 있다. 디버그 도구이므로 감수한다.

### Flocon 연동 (`app/src/debug`, 패키지 `com.nlab.reminder.apps.statekit`)
- `StateTextFormatter.kt`: 순수 함수.
  - `toString()` 결과를 최상위 필드 단위로 줄바꿈한다. `()`, `[]`, `{}` 안의 `,`에서는 나누지 않는다.
  - 필드 값이 200자를 넘으면 200자에서 자르고 `…`를 붙인다. 기준 길이는 상수로 둔다.
  - state를 표시할 때는 첫 줄에 `state::class.qualifiedName`(`reduce.trace` 로그와 같은 값)을 쓰고, 다음 줄부터 필드를 쓴다. 클래스 이름 줄은 자르지 않는다.
  - `data object`처럼 필드가 없으면 클래스 이름만 쓴다. `Name(...)` 형태가 아닌 `toString()` 결과는 클래스 이름 다음 줄에 그대로 쓰고 200자 기준을 적용한다.
  - 문자열 값 안의 괄호나 `,` 때문에 줄바꿈 위치가 어긋날 수 있다. 예외 없이 문자열을 반환해야 한다.
- `StateDisplayName.kt`: state의 표시 이름. Dashboard section과 `store` column에 쓰는 묶음 이름이다. sealed state는 `Loading`/`Success`가 아니라 상위 타입 이름(`HomeUiState`)으로 묶는다. `Any` 직전의 superclass까지 올라가고, sealed interface에 중첩된 타입은 그 interface까지 올라간다.
- `StateKitStateReporter.kt`: `GlobalStateObserver` 구현.
  - store 표시 이름별 최신 state를 보관하고, 연결된 동안 갱신할 때마다 Dashboard 전체를 다시 그린다.
  - 늦게 도착한 이전 변경과 state를 바꾸지 않은 action은 Dashboard를 갱신하지 않는다.
  - action이 처리될 때마다 Tables에 행을 추가한다. state가 바뀌지 않은 action도 기록한다.
  - Dashboard의 현재 state와 Tables의 `before`, `after`는 모두 `StateTextFormatter` 결과를 써서 실행 시점의 클래스 이름이 보이게 한다.
  - 문자열 변환 비용은 state 크기에 비례한다. 호출한 thread(store 생성 시 composition, action 처리 시 `Dispatchers.Default`)를 막지 않도록 변환, 갱신, 전송을 주입받은 `Executor`에서 실행한다. 우선순위가 낮은 단일 thread를 써서 호출 순서를 유지하고 lock을 없앤다.
  - 처리 후 state는 보통 다음 action의 처리 전 state이므로, 마지막으로 변환한 state와 같은 인스턴스면 결과를 재사용한다.
  - 변환이 나중에 실행되므로 state와 action은 불변이어야 한다.
  - 변환은 `Flocon.connectionState`가 `Connected`일 때만 한다. 연결 전에는 store별 최신 state와 최근 이력 100건의 참조만 보관하고, 연결되면 변환해서 보낸다. 보관 중인 객체는 그동안 메모리에서 해제되지 않는다.
  - 이력의 시각은 전송 시점이 아니라 action이 처리된 시점이다.
  - 전송부는 함수 타입으로 주입받아 Flocon 없이 테스트한다.
- Flocon 호출 (`2.0.0` sources jar에서 확인)

| 용도 | API |
|------|-----|
| 설치 | `install(FloconDashboard)` (`plugins.dashboard`, `flocon`에 포함), `install(FloconTable)` (`tables`, `flocon-tables`) |
| 현재 state | `Flocon.dashboardPlugin.registerDashboard(id) { section(name) { plainText(label, value) } }` (`plugins.dashboard.dsl`) |
| 이력 | `Flocon.tablePlugin.registerItems(listOf(TableItem(...)))` (`tables`, `tables.model`). `table { }` DSL은 전송 시점을 행의 시각으로 쓰므로 사용하지 않는다 |
| 연결 상태 | `Flocon.connectionState` (`flocon`) |

  - 같은 `id`로 `registerDashboard`를 다시 호출하면 마지막 구성을 보관했다가 데스크톱 연결 시 다시 보낸다. section 수가 store에 따라 늘어나므로 flow 고정 방식의 `dashboard(id, scope)`는 쓰지 않는다.
  - 플러그인이 설치되기 전의 호출은 no-op이 되어 crash가 나지 않는다.
  - Flocon은 연결 전의 메시지를 메모리에 최대 5,000건 보관한다. reporter가 연결 전에는 보내지 않으므로 state 문자열은 쌓이지 않는다.
- Dashboard id와 table 이름은 `StateKit`, table column은 `store`, `action`, `before`, `after`다.
- 등록 위치: 기존 `StateKitPluginDebugBuildInitializer`. `reduce.trace` `GlobalEffect`는 그대로 둔다.

### 알려진 한계
- 같은 state 타입의 store가 여러 개면 Dashboard section을 공유해 마지막 값만 보인다.
- store가 해제되어도 section은 앱 프로세스가 끝날 때까지 남는다.
- state 변경은 action을 통해서만 일어나므로, 생성 시 초기값과 action 처리 결과로 현재 값을 구성한다.

## 작업
1. `GlobalStateObserver`와 `StoreConfiguration.defaultStateObservers`를 추가하고 `StoreConfigurationTest`, `StateKitPluginTest`를 갱신한다.
   - **Verify**: `./gradlew :statekit:foundation:test`
2. `createStore`에 `onStoreCreated`, `onActionProcessed` 연결을 TDD로 구현한다. 테스트 항목: 초기 state 전달(Eagerly bootstrap보다 먼저), 처리 전/후 값, state 불변 action, transition 없는 reduce, 기존 effect·global effect와 함께 동작, 자식 action 기록 순서, 여러 observer, observer가 없을 때 기존 동작.
   - **Verify**: `./gradlew :statekit:foundation:test`
3. `StateTextFormatter`와 `StateDisplayName`을 테스트(`app/src/testDebug/kotlin`)와 함께 추가한다. 테스트 항목: 200자/201자 경계, 클래스 이름 줄, `data object`, sealed class·sealed interface의 묶음 이름. `app`의 첫 unit test이므로 test source set 동작도 확인한다.
   - **Verify**: `./gradlew :app:testDebugUnitTest`
4. `StateKitStateReporter`를 테스트와 함께 추가한다 (전송 함수는 fake). sealed state가 `Loading`에서 `Success`로 바뀌면 같은 section이 갱신되고 클래스 이름이 바뀌는지 확인한다.
   - **Verify**: `./gradlew :app:testDebugUnitTest`
5. `gradle/libs.versions.toml`에 `flocon-tables`를 추가하고, `app/build.gradle.kts`에 `debugImplementation`으로 선언한 뒤 `FloconInitializer`에 `FloconDashboard`, `FloconTable`을 설치한다.
   - **Verify**: `./gradlew :app:assembleDebug`
6. reporter의 전송 함수를 Flocon API로 연결하고 `StateKitPluginDebugBuildInitializer`에서 observer를 등록한다.
   - **Verify**: `./gradlew :app:assembleDebug :app:testDebugUnitTest`
7. 릴리스 빌드 격리와 실제 표시를 확인한다.
   - **Verify**: `./gradlew :app:assembleRelease` 성공, `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` 출력에 `openflocon` 없음, 아래 수동 확인 항목 통과

## 검증
testStrategy: unit

Compose나 layout UI는 바꾸지 않으므로 Maestro UI QA는 하지 않는다.

- 자동: `./gradlew :statekit:foundation:test :app:testDebugUnitTest`
- 빌드: `./gradlew :app:assembleDebug :app:assembleRelease`
- 수동 (Flocon 데스크톱 앱과 디버그 빌드 필요. 인수 조건 확인용이며 실행하지 못하면 PR에 미확인으로 적는다)
  - Dashboard에 `HomeUiState`, `UserMessageAggregateUiState` section이 보이고, 태그 변경 시 값이 갱신된다.
  - `HomeUiState` section과 Tables의 `before`, `after`에 `HomeUiState.Loading`, `HomeUiState.Success`가 구분되어 표시된다.
  - Tables `StateKit`에 action, before, after가 누적된다.
  - 필드 줄바꿈이 데스크톱 화면(Dashboard, Tables)에서 읽을 수 있게 표시된다.
  - 앱 실행 후 데스크톱을 나중에 연결해도 현재 state가 보인다.
  - logcat의 `reduce.trace` 로그가 그대로 출력된다.

---

## 변경 이력
| 날짜 | 변경 내용 | 출처 |
|------|-----------|------|
| 2026-12-26 | 최초 작성 | requirements.md, 사용자 결정 |
| 2026-12-26 | 자르는 기준 200자, sealed state의 묶음 이름과 실행 시점 클래스 이름 표시 확정. 미결 사항 삭제 | 사용자 답변 |
| 2026-12-27 | 관찰 hook에 `stateVersion` 추가, 처리 후 state 전달을 `ThreadLocal`로 변경, `app` jacoco 플러그인 적용 | 리뷰 피드백 |
| 2026-12-28 | 문자열 변환과 전송을 background 단일 thread로 옮기고 변환 결과를 재사용 | PR #1057 리뷰 |
| 2026-12-28 | Flocon이 연결된 동안에만 변환하고, 연결 전 이력은 최근 100건만 보관 | PR #1057 리뷰, 사용자 승인 |
