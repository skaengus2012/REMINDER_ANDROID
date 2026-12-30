# Plan: [Task] Visualize StateKit state with Flocon (#1054)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1054
- Requirements: docs/spec/issue1054/requirements.md
- Created: 2026-12-26
- Last Updated: 2026-12-28

## 배경 및 목표
StateKit state는 `reduce.trace` 로그(클래스 이름만 출력)로만 확인할 수 있었다. 디버그 빌드에서 Flocon 데스크톱 앱의 Timeline으로 어떤 action이 호출되고 UiState가 어떻게 바뀌는지 trace로 볼 수 있게 한다.

현재 브랜치(PR #1057)는 Dashboard + Tables로 구현되어 있다. 화면을 Timeline 하나로 바꾸고 Dashboard, Tables, `flocon-tables` 의존성을 제거한다.

## 요구사항
- 화면은 Flocon Timeline만 사용한다. 데스크톱에서의 action dispatch는 하지 않는다.
- state를 바꾸지 않은 action을 포함해 모든 action을 기록하고, store 생성도 초기 state와 함께 기록한다.
- 이벤트 형식 (tag `StateKit`, level Debug)

| 이벤트 | value | params |
|--------|-------|--------|
| action 처리 | `action: <action>, current: <처리 전 state>` | `1. changed`, `2. action`(필드 포함), `3. store`, `4. occurredAt`, `5. before`, `6. after` |
| store 생성 | `created: <store>, current: <초기 state>` | `1. store`, `2. occurredAt`, `3. state` |

- `occurredAt`은 전송 시각이 아닌 실제 처리 시각이며 `HH:mm:ss.SSS` 형식이다.
- 모든 store를 자동 수집한다. `store`는 state 클래스 이름이며 sealed state는 상위 타입(예: `HomeUiState`)으로 묶는다. `before`, `after`, `state`에는 실행 시점의 클래스 이름을 표시한다.
- state는 필드 단위로 줄바꿈하고 목록과 map은 원소당 한 줄로 쓴다. 그 밖의 값은 80자를 넘을 때만 들여쓴다. 필드당 제한은 없고, state 하나당 100,000자를 넘으면 자르고 생략한 글자 수를 표시한다. 마스킹하지 않는다.
- `changed`는 바뀐 최상위 필드만 처리 전 → 처리 후로 보여 준다. 목록은 제거된 원소와 추가된 원소만 보여 준다.
- 문자열 변환은 Flocon 데스크톱이 연결된 동안에만 background thread에서 한다. 대기 이벤트는 연결 전 10건, 연결 중 100건까지이며 넘으면 오래된 것부터 버린다. 발생 순서대로 약 100,000자씩 나눠 보낸다.
- `statekit/foundation`의 관찰 hook은 Flocon을 모른다.
- 디버그 빌드에만 적용한다. Flocon `2.0.0` 유지, 기존 `reduce.trace` 로그 유지.

## 아키텍처 및 설계
작업을 모두 마친 뒤의 최종 상태다.

### 관찰 hook (`statekit/foundation`, `plugins` 패키지)
```kotlin
interface GlobalStateObserver {
    fun onStoreCreated(initState: Any)
    fun onActionProcessed(action: Any, before: Any, after: Any)
}
```
- `StoreConfiguration.defaultStateObservers`로 등록한다. `statekit/core`는 수정하지 않는다.
- `createStore`는 `createStoreOrigin` 호출 **전에** `onStoreCreated`를 호출한다. `DeliveryStarted.Eagerly` bootstrap의 action이 먼저 처리되는 것을 막기 위해서다.
- 처리 후 state 수집 (`StoreFactories.kt`). observer가 있을 때만 적용한다.
  - transition을 `Transition.LifecycleNode`로 감싼다. `transitionTo` 결과가 `current`와 다르면 `next`를 store별 `ThreadLocal`에 저장하고, 같으면 지운다. 재시도하면 덮어쓴다.
  - 관찰용 `Effect.Node`를 `Effect.Composite`의 **head**에 둔다. `ThreadLocal` 값을 꺼내 `after`로 쓰고(없으면 `current`) `onActionProcessed`를 호출한다.
  - transition 안에서 바로 알리지 않는 이유: `getAndUpdate`는 경합 시 transition을 다시 실행한다. effect는 반영이 끝난 뒤 dispatch당 한 번, 반영에 쓰인 `current`를 받는다.
  - head에 두므로 부모 action이 effect가 dispatch한 자식 action보다 먼저 기록된다.
- `stateVersion`은 제거한다. Dashboard의 현재 state를 최신 값으로만 갱신하는 데에만 쓰였다. 공유 counter(`AtomicLong`)와 `StateChange` class도 함께 없앤다.
- 전제와 한계
  - transition이 순수 함수여야 값이 정확하다.
  - 동시에 처리되는 action은 `onActionProcessed`의 호출 순서가 state가 바뀐 순서와 다를 수 있다. Timeline은 호출 순서를 따른다.

### Flocon 연동 (`app/src/debug`, 패키지 `com.nlab.reminder.apps.statekit`)
- `StateTextFormatter.kt`: 순수 함수. `toString()` 결과를 괄호를 따라 해석한다. reflection은 쓰지 않는다.
  - 첫 줄은 `state::class.qualifiedName`, 다음 줄부터 최상위 필드를 한 줄에 하나씩 쓴다. 최상위 필드는 들여쓰지 않는다.
  - 필드의 값이 원소가 있는 `[...]`, `{...}`이면 항상 원소를 한 줄에 하나씩 공백 2칸 더 들여 쓰고 닫는 괄호를 따로 둔다. 그 밖의 값과 원소는 들여쓰기를 포함해 80자 안에 들어오면 그대로 한 줄로 쓰고, 넘을 때만 같은 방식으로 펼친다. 구분 `,`는 펼친 곳에서는 쓰지 않는다.
  - 필드가 없는 `data object`는 클래스 이름만 쓴다. `Name(...)` 형태가 아닌 결과는 클래스 이름 다음 줄부터 같은 들여쓰기 규칙으로 쓴다.
  - 괄호 짝이 맞지 않으면 해석하지 않고 클래스 이름 다음 줄에 원문을 그대로 쓴다. 문자열 값 안의 괄호나 `,` 때문에 줄바꿈이 어긋날 수 있으나 예외 없이 문자열을 반환한다.
  - 필드당 제한은 없앤다. 완성된 결과(클래스 이름과 들여쓰기 포함)가 100,000자를 넘으면 앞 100,000자 뒤에 `\n… (<생략한 글자 수> chars omitted)`를 붙인다. 상한은 상수로 둔다. params의 `action`, `before`, `after`, `state`, `changed` 값마다 적용한다.
- `changed` 생성 (`StateTextFormatter.kt`의 순수 함수): 처리 전/후의 `toString()`에서 뽑은 최상위 필드 문자열(들여쓰기와 자르기 전)을 이름으로 짝지어 비교한다. 최상위 필드는 `, `에서만 나누고 값의 공백과 `,`는 다듬지 않는다.

| 경우 | `changed` 값 |
|------|--------------|
| 클래스가 같고 필드가 다름 | 다른 필드만 선언(`toString()`) 순서로 `name: <before> → <after>` |
| 위에서 한쪽 값이라도 여러 줄 | `name: <before>` 다음 줄에 `→ <after>`. 값은 위의 들여쓰기 규칙을 따른다 |
| 클래스가 다름 (`Loading` → `Success` 등) | `class: <before qualifiedName> → <after qualifiedName>` 한 줄. 이름이 같은 필드가 있어도 비교하지 않는다 |
| 바뀐 것이 없음 (같은 `data object` 포함) | `(no change)`. param은 항상 넣는다 |
| `Name(...)` 형태가 아니거나(`=`가 없는 필드 포함) 괄호 짝이 맞지 않고 문자열이 다름 | 값 전체를 `<before> → <after>`. 괄호 짝이 맞으면 들여쓰기 규칙을 적용하고, 한쪽이라도 여러 줄이면 `→ <after>`를 다음 줄에 쓴다 |
| 필드가 한쪽에만 있음 | 없는 쪽을 `(absent)`로 쓴다 |
| 필드 이름이 중복되거나(값 안의 `, x=...`) 문자열은 다른데 다른 필드를 찾지 못함 | 값 전체를 `<before> → <after>` (바로 위의 비 `Name(...)` 형태와 같은 표시) |
| 바뀐 필드의 양쪽 값이 목록(`[...]`) | `name: <이전 개수> → <이후 개수> items` 다음 줄부터 `- <제거된 원소>`, `+ <추가된 원소>`. 순서나 중복만 다르면 `(order or duplicates changed)` |

- `StateDisplayName.kt` (변경 없음): sealed state를 상위 타입 이름으로 묶는다. Dashboard가 없어도 `store` 값과 생성 이벤트의 value에 필요하다.
- `StateKitStateReporter.kt`: `GlobalStateObserver` 구현.
  - store별 최신 state 보관과 Dashboard 전송은 없앤다.
  - 생성과 action 처리를 하나의 대기 목록에 호출 순서대로 담고, 항상 목록의 앞에서부터 보낸다. 대기 중에는 참조만 가지며 그 객체는 그동안 메모리에서 해제되지 않는다. 전송 규칙은 아래 "나눠 보내기"를 따른다.
  - 처리 시각은 `onStoreCreated`, `onActionProcessed`를 호출한 thread에서 바로 읽는다. 문자열(`HH:mm:ss.SSS`, `Locale.ROOT`)로 바꾸는 것은 전송할 때 한다. `java.time`을 쓰며(core library desugaring 적용됨) time zone은 테스트를 위해 주입받는다.
  - 호출한 thread는 참조를 대기 목록에 넣기만 한다(lock으로 동기화). 변환과 전송은 주입받은 `Executor`(우선순위가 낮은 단일 thread)에서 실행한다.
- 나눠 보내기 (`StateKitStateReporter`)
  - 간격을 둔 실행은 `delayedExecutor`, 버린 건수 로그는 `dropReportExecutor`(1초 뒤 실행)로 주입받는다. 운영 코드는 단일 thread `ScheduledExecutorService` 하나를 함께 쓴다. 테스트는 task를 모아 두고 직접 실행하는 fake를 쓴다.
  - 전송 간격은 `sendIntervalMillisOf(기기가 지원하는 최대 주사율)`이며 초기화할 때 한 번 읽는다. 읽지 못하면 60Hz로 본다.
  - 상태는 `isConnected`, `isSending`(전송 단계가 제출 또는 예약됨), `droppedCount`이며 대기 목록과 함께 lock으로 보호한다.
  - 한 번의 전송 단계: 연결이 끊겼거나 목록이 비었으면 `isSending`을 끈다. 아니면 params 길이의 합이 100,000자가 될 때까지 앞에서부터 변환해 보내고(최소 1건), 남은 것이 있으면 다음 단계를 예약한다. 변환이나 전송에 실패한 이벤트는 건너뛰고 Logcat(`StateKitTrace`, warning)에 남긴다.
  - 새 이벤트와 연결됨: 연결 중이고 `isSending`이 아니면 전송 단계를 제출한다(대기 없음).
  - 제한: 연결 중 100건, 끊긴 동안 10건을 넘으면 오래된 것부터 버린다. 끊길 때도 최근 10건으로 줄인다. 연결 중에 버린 건수만 모아 최대 1초에 한 번 로그를 남긴다.
  - 처리 후 state는 보통 다음 action의 처리 전 state이므로, 마지막으로 변환한 state와 같은 인스턴스면 `toString()`과 변환 결과를 재사용한다.
  - action 이벤트의 params 키에는 읽을 순서대로 번호를 붙인다(`1. changed` … `6. after`). 데스크톱이 키 이름순으로 정렬하기 때문이다.
  - 변환이 나중에 실행되므로 state와 action은 불변이어야 한다.
  - value의 class 이름은 패키지명을 빼고 바깥 class 이름까지 쓴다(`classDisplayName`).
  - 전송부는 `value`와 `params`를 받는 함수 타입으로 주입받아 Flocon 없이 테스트한다. `StateHistory`는 이 타입으로 대체한다.
- `StateKitPluginDebugBuildInitializer`: 전송 함수에서 `Flocon.timelinePlugin.log`를 tag `StateKit`, level `FloconTimelineLevel.Debug`로 호출한다. 연결 상태 수집과 `reduce.trace` `GlobalEffect`는 그대로 둔다.
- `FloconInitializer`: `FloconNetwork`(StateKit과 무관, 유지)와 `FloconTimeline`을 설치한다.
- 의존성: `flocon-tables`를 지우고 `io.github.openflocon:flocon-timeline:2.0.0`을 `debugImplementation`으로 추가한다.

### Flocon `2.0.0` API (sources jar에서 확인)
| 용도 | API |
|------|-----|
| 설치 | `install(FloconTimeline)` (`io.github.openflocon.flocon.timeline`) |
| 이벤트 | `Flocon.timelinePlugin.log(tag: String, value: String, params: Map<String, String> = emptyMap(), level: FloconTimelineLevel = FloconTimelineLevel.Info)` |
| level | `io.github.openflocon.flocon.timeline.model.FloconTimelineLevel` (`Debug`, `Info`, `Warning`, `Error`) |
| 연결 상태 | `Flocon.connectionState` (`flocon`) |

- `log`는 호출 시점을 이벤트의 `timestamp`로 기록한 뒤 별도의 단일 coroutine에서 호출 순서대로 직렬화해 보낸다.
- 플러그인 설치 전의 `log`는 no-op이다. reporter는 연결된 뒤에만 보내므로 이 경우는 생기지 않는다.
- Flocon 자체도 연결 전 메시지를 메모리에 최대 5,000건 보관하고 연결되면 순서대로 보낸다(넘으면 오래된 것부터 버림). 그래도 reporter의 10건 보관은 필요하다. Flocon에 넘기려면 먼저 문자열로 변환해야 해서, 연결 중에만 변환한다는 요구사항과 맞지 않는다.

### 알려진 한계
- `changed`는 최상위 필드를 비교한다. 목록의 원소는 통째로 비교하므로 원소의 일부만 바뀌어도 `-`, `+` 두 줄이 된다. `HomeUiState.Success` 안의 `tagEditState`처럼 중첩된 객체는 통째로 보여 준다.
- `changed`는 `toString()` 문자열을 비교한다. `toString()`에 없는 값의 변화는 보이지 않고, `toString()`을 정의하지 않은 객체는 내용이 같아도 인스턴스가 다르면 바뀐 것으로 보인다.
- 연결 전 이벤트는 10건만 남으므로 생성 이벤트를 포함한 오래된 이벤트가 버려질 수 있다.
- 보관분 전송 크기: 값이 모두 100,000자 상한인 이벤트 10건은 약 12 MB로 추정되어 OkHttp websocket의 전송 대기열 한도(16 MiB)보다 작다. 측정하지 않은 추정이며, 간격을 두고 보내면 대기열에 한꺼번에 쌓이는 양은 더 줄어든다.
- 전송보다 빠르게 이벤트가 발생하면 대기 100건을 넘는 오래된 이벤트가 버려져 Timeline에서 비어 보인다. 생성 이벤트도 버려질 수 있다.
- 연결 전에 발생한 이벤트는 Flocon이 기록하는 `timestamp`가 전송 시각이 된다. 실제 처리 시각은 params의 `occurredAt`으로 확인한다.
- `occurredAt`에는 날짜가 없다.
- 같은 state 타입의 store가 여러 개면 `store` 값으로 구분되지 않는다.

## 작업
기존 작업 1~7은 현재 브랜치에 구현되어 있다. 남은 작업은 8번부터다. 실행 순서는 8 → 14 → 15 → 9 → 16 → 10 → 11 → 17 → 12 → 13이다.

- ~~작업 1~~ (Dropped: 구현 완료. `stateVersion` 제거는 작업 11)
- ~~작업 2~~ (Dropped: 구현 완료. `stateVersion` 제거는 작업 11)
- ~~작업 3~~ (Dropped: 구현 완료. formatter 변경은 작업 14, 15)
- ~~작업 4~~ (Dropped: Dashboard + Tables 기준. 작업 9로 대체)
- ~~작업 5~~ (Dropped: `flocon-tables`, Dashboard를 쓰지 않음. 작업 8, 10으로 대체)
- ~~작업 6~~ (Dropped: Dashboard + Tables 기준. 작업 9로 대체)
- ~~작업 7~~ (Dropped: 작업 12로 대체)

8. `gradle/libs.versions.toml`에 `flocon-timeline`(version.ref `flocon`)을 추가하고, `app/build.gradle.kts`에 `debugImplementation`으로 선언한 뒤 `FloconInitializer`에 `install(FloconTimeline)`을 추가한다.
   - **Verify**: `./gradlew :app:assembleDebug`
9. `StateKitStateReporter`를 TDD로 Timeline 이벤트 방식으로 바꾸고, `StateKitPluginDebugBuildInitializer`의 전송부를 `Flocon.timelinePlugin.log`로 연결한다. `StateKitStateReporterTest`의 Dashboard 검증은 이벤트 검증으로 바꾼다. 테스트 항목: 두 이벤트의 value와 params(`changed` 포함), `occurredAt` 형식과 호출 시각, state 불변 action, sealed state의 `store`와 클래스 이름, 호출 thread에서 변환하지 않음, 연결 전에는 변환·전송하지 않음, 연결 시 생성 이벤트를 포함해 발생 순서대로 한 번만 전송, 11건이면 가장 오래된 것(생성 이벤트 포함) 제거, 재연결, 같은 state 인스턴스는 한 번만 변환, 동시 호출.
   - **Verify**: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
10. `FloconInitializer`에서 `FloconDashboard`, `FloconTable` 설치를 지우고, `app/build.gradle.kts`와 `gradle/libs.versions.toml`에서 `flocon-tables`를 지운다. 작업 8, 9 이후에 한다.
    - **Verify**: `./gradlew :app:assembleDebug` 성공, `grep -rnE "FloconDashboard|FloconTable|dashboardPlugin|tablePlugin|flocon.tables|flocon-tables" app gradle --include=*.kt --include=*.kts --include=*.toml` 결과 없음
11. `GlobalStateObserver.onActionProcessed`에서 `stateVersion`을 제거하고 `StoreFactories.kt`, `StateKitStateReporter`, `StoreStateObserverTest` 등 사용처와 테스트를 정리한다. 작업 9 이후에 한다.
    - **Verify**: `./gradlew :statekit:foundation:test :app:testDebugUnitTest`, `grep -rn "stateVersion" statekit app/src` 결과 없음
12. 릴리스 빌드 격리와 Timeline 표시를 확인한다.
    - **Verify**: `./gradlew :app:assembleRelease` 성공, `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` 출력에 `openflocon` 없음, 아래 수동 확인 항목 통과
13. PR #1057의 제목과 설명을 Timeline 기준으로 갱신하고 수동 확인 결과(미확인 항목 포함)를 적는다.
    - **Verify**: `gh pr view 1057 --json title,body`에 현재 화면 구성으로서의 Dashboard, Tables 설명이 남아 있지 않음
14. `StateTextFormatter`를 TDD로 바꾼다. 200자 제한을 없애고, 중첩 들여쓰기와 100,000자 상한을 넣는다. 테스트 항목: 중첩 객체·목록·map·pair의 출력, 빈 괄호, `data object`, custom `toString()`, 괄호 짝 불일치, 200자를 넘는 값이 유지됨, 100,000자/100,001자 경계와 생략 글자 수.
    - **Verify**: `./gradlew :app:testDebugUnitTest`
15. `changed` 생성 함수를 TDD로 추가한다. 작업 14 이후에 한다. 테스트 항목: 설계 표의 각 경우(한 줄·여러 줄 값, `Loading` → `Success`, 변화 없음, `data object`, 비 `Name(...)` 형태, 한쪽에만 있는 필드), 목록 원소 변경 시 목록 전체 표시, 100,000자 상한.
    - **Verify**: `./gradlew :app:testDebugUnitTest`
16. 보관분을 나눠 보내는 동작을 TDD로 추가하고 `StateKitPluginDebugBuildInitializer`에서 `delayedExecutor`를 연결한다. 작업 9 이후에 한다. 테스트 항목(fake `delayedExecutor`, 실제 지연 없음): 단계마다 1건씩 순서대로 전송, 전송 중 발생한 이벤트가 뒤에 전송, 전송 중 10건을 넘어도 버리지 않음, 전송 중 끊기면 중단하고 최근 10건 유지, 재연결 시 이어서 전송, 예약된 단계가 남은 상태의 재연결에서 전송 흐름이 하나, 보관분이 없으면 새 이벤트를 바로 전송.
18. 대기 목록 100건 제한, 버린 건수 로그, 주사율 기반 간격을 TDD로 추가한다. 작업 16의 "전송 중 10건을 넘어도 버리지 않음"은 100건 제한으로 대체한다.
    - **Verify**: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
17. 태그 1,000개인 `HomeUiState.Success` 형태의 데이터로 `formatState`(`before`, `after`)와 `changed` 생성 시간을 측정한다. 작업 15 이후에 한다. 측정 코드는 commit하지 않는다(시간 기준 테스트는 불안정하다). `HomeUiState`는 `feature:home:impl`의 `internal`이므로 `app` test에는 같은 모양의 fixture를 만든다. 워밍업 뒤 반복 측정한 중앙값, 결과 글자 수, 잘림 여부, 측정 환경(개발 장비의 JVM이며 기기 수치가 아님)을 작업 13의 PR 설명에 적는다.
    - **Verify**: 수치가 보고되고 `git status`에 측정 코드가 남아 있지 않음

## 검증
testStrategy: unit

Compose나 layout UI는 바꾸지 않으므로 Maestro UI QA는 하지 않는다.

- 자동: `./gradlew :statekit:foundation:test :app:testDebugUnitTest`
- 빌드: `./gradlew :app:assembleDebug :app:assembleRelease`
- 성능: 태그 1,000개 state의 변환과 `changed` 생성 시간을 측정해 보고한다(작업 17). 통과 기준 시간은 두지 않는다.
- 수동 (연결된 실제 Android 기기의 디버그 빌드 + Flocon 데스크톱 `2.0.4`. 인수 조건 확인용이며 실행하지 못한 항목은 PR에 미확인으로 적는다)
  - [ ] `2.0.0` 클라이언트의 이벤트가 데스크톱 `2.0.4`의 Timeline에 표시된다.
  - [ ] 앱을 실행하면 `HomeUiState`, `UserMessageAggregateUiState`의 `created:` 이벤트가 초기 state와 함께 보인다.
  - [ ] 태그를 변경하면 action 이벤트의 tag가 `StateKit`, level이 Debug이고, value가 같은 action의 logcat `reduce.trace` 메시지와 일치한다.
  - [ ] params에 `store`, `action`(필드 포함), `changed`, `before`, `after`, `occurredAt`(`HH:mm:ss.SSS`)이 있다.
  - [ ] `before`, `after`에서 `HomeUiState.Loading`, `HomeUiState.Success`가 구분된다.
  - [ ] 데스크톱 `2.0.4`의 상세 화면에서 params의 줄바꿈과 들여쓰기가 유지되어 읽을 수 있다.
  - [ ] 태그가 있는 `HomeUiState.Success`의 `tags`가 잘리지 않고 원소별로 보인다.
  - [ ] `changed`에 바뀐 필드만 보이고, `Loading` → `Success`는 `class:` 한 줄로, 변화가 없는 action은 `(no change)`로 보인다.
  - [ ] 데스크톱을 늦게 연결했을 때 보관분을 받는 동안 연결이 끊기지 않고, 그동안 조작한 이벤트는 보관분 뒤에 보인다.
  - [ ] 데스크톱을 연결한 실제 기기에서 태그가 많은 상태로 스크롤, 태그 편집 등을 해도 화면이 끊기지 않는다. 확인한 태그 수를 함께 적는다.
  - [ ] state를 바꾸지 않은 action(`before`와 `after`가 같음)도 보인다. 앱에서 재현할 수 없으면 단위 테스트로 갈음한다.
  - [ ] 데스크톱 연결 없이 앱을 실행하고 조작한 뒤 연결하면, 최근 10건(그 안에 있으면 생성 이벤트 포함)이 발생 순서대로 보이고 `occurredAt`이 조작한 시각이다.
  - [ ] 새로 실행한 앱에서 StateKit의 Dashboard와 Tables가 생기지 않는다. 이전 빌드가 보낸 데이터가 데스크톱에 남아 있을 수 있으므로 지우거나 구분해서 확인한다.
  - [ ] logcat의 `reduce.trace` 로그가 그대로 출력된다.

---

## 변경 이력
| 날짜 | 변경 내용 | 출처 |
|------|-----------|------|
| 2026-12-26 | 최초 작성 | requirements.md, 사용자 결정 |
| 2026-12-26 | 자르는 기준 200자, sealed state의 묶음 이름과 실행 시점 클래스 이름 표시 확정. 미결 사항 삭제 | 사용자 답변 |
| 2026-12-27 | 관찰 hook에 `stateVersion` 추가, 처리 후 state 전달을 `ThreadLocal`로 변경, `app` jacoco 플러그인 적용 | 리뷰 피드백 |
| 2026-12-28 | 문자열 변환과 전송을 background 단일 thread로 옮기고 변환 결과를 재사용 | PR #1057 리뷰 |
| 2026-12-28 | Flocon이 연결된 동안에만 변환하고, 연결 전 이력은 최근 100건만 보관 | PR #1057 리뷰, 사용자 승인 |
| 2026-12-28 | 화면을 Flocon Timeline으로 전환. Dashboard, Tables, `flocon-tables`, `stateVersion` 제거. 이벤트 형식 반영, 작업 1~7 종료 처리 후 작업 8~13 추가 | requirements.md (결정 12~18), Flocon `2.0.0` sources jar |
| 2026-12-28 | 필드당 200자 제한을 state당 100,000자 상한으로 변경, 중첩 들여쓰기와 `changed` 추가, 작업 14·15 추가, 16 MiB 위험을 미결 사항으로 기록 | 사용자 결정, requirements.md (FR-5, FR-14, 결정 19, 20) |
| 2026-12-28 | 연결 전 보관을 100건에서 10건으로 줄이고 나눠 보내기 추가(작업 16), 성능 측정과 확인 항목 추가(작업 17), 미결 사항 삭제 | 사용자 결정, requirements.md (NFR-6, 결정 21) |
| 2026-12-28 | 작업 8~11, 14~17과 작업 12의 릴리스 빌드 확인을 구현. `changed`의 값 전체 표시 방식을 구체화. 작업 12의 수동 확인과 작업 13은 미실행 | 구현 |
| 2026-12-28 | 필드를 `, `에서만 나누고, 필드 이름이 중복되거나 다른 필드를 찾지 못하면 `changed`에 값 전체를 표시 | 리뷰 피드백 (F1) |
| 2026-12-28 | 작업 13 완료: push 후 PR #1057 제목과 설명 갱신. 작업 12의 수동 확인은 미실행 | 구현 |
| 2026-12-28 | params 키 번호, `changed` 목록의 `-`/`+` 표시, 80자 한 줄 접기를 구현. 태그 1,000개 중 1개 이름 변경 시 `changed`·`before`·`after` 생성 5.3ms(개발 장비 JVM 중앙값, 기기 수치 아님) | 사용자 승인, requirements.md (결정 22) |
| 2026-12-28 | 보관분 전송을 1건 단위에서 크기 단위로 변경 | 댓글 8137898308, requirements.md (NFR-6, 결정 23) |
| 2026-12-28 | 이벤트 value에서 패키지명 제거 | 사용자 답변, requirements.md (FR-9, 결정 24) |
| 2026-12-29 | 대기열 제한, 버린 건수 로그, 주사율 기반 간격 추가(작업 18) | 댓글 8172574325, requirements.md (NFR-6, 결정 25) |
| 2026-12-30 | 전송에 실패한 이벤트를 Logcat에 기록 | 댓글 8208210763 |
