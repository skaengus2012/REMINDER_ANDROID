# 요구사항 분석: [Task] Visualize StateKit state with Flocon (#1054)

- 이슈: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1054
- 상위 이슈: 없음
- 라벨: StateKit, Feature
- 생성일: 2026-12-26
- 최종 수정일: 2026-12-26
- 분석 기준점: 2026-12-26T14:00:17Z

## 배경 및 문제
현재 StateKit의 state는 로그로만 확인할 수 있어 들여다보기 어렵다.

## 목표
Flocon을 사용해 StateKit state를 시각적으로 확인할 수 있다.

## 범위
### 포함
- Flocon을 이용한 StateKit state 시각화

### 제외
- Flocon 데스크톱에서 action을 dispatch하는 기능 (결정 1)

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | Flocon을 사용해 StateKit state를 시각화한다. | 본문 (Needs) |
| FR-2 | store별 현재 state와 변화 이력을 함께 보여 준다. 현재 state는 Flocon Dashboard, 이력은 Tables를 사용한다. | 결정 1, 2 |
| FR-3 | 이력에는 action, 처리 전 state, 처리 후 state를 기록한다. | 결정 3 |
| FR-4 | 모든 store를 자동 수집하고 state 클래스 이름으로 구분한다. | 결정 5 |
| FR-5 | state는 필드 단위로 줄바꿈하고 필드당 200자를 넘는 값은 자른다. 사용자 데이터는 마스킹하지 않는다. | 결정 7, 10 |
| FR-6 | sealed state는 상위 타입으로 묶고, 현재 state와 이력에는 실행 시점의 클래스 이름(예: `HomeUiState.Loading`)을 `reduce.trace` 로그처럼 표시한다. | 결정 11 |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 디버그 빌드에만 적용한다. | 결정 6 |
| NFR-2 | Flocon `2.0.0`을 유지한다. | 결정 8 |
| NFR-3 | 기존 `reduce.trace` 로그는 유지한다. | 결정 9 |
| NFR-4 | `statekit/foundation`에는 Flocon을 모르는 범용 관찰 hook을 추가한다. | 결정 4 |

## 인수 조건
- [ ] Flocon 데스크톱 앱에서 StateKit state를 시각적으로 확인할 수 있다.

## 영향 범위
코드(`57dcd731`)에서 확인한 내용만 적는다.

### StateKit
- `statekit/core`, `statekit/foundation`은 순수 JVM 모듈이다. `statekit/androidx-lifecycle`은 Android library이다.
- `statekit/foundation`의 `StateKitPlugin.configGlobalStore`로 `StoreConfiguration.defaultEffects`(`GlobalEffect`)와 `defaultSuspendEffects`를 전역 등록할 수 있다. `StoreMaterialScope.createStore`로 만든 store에 적용된다.
- `GlobalEffect.invoke(action: Any, current: Any)`의 제약:
  - `current`는 **transition 이전의 state**이다. `RootActionDispatcher`가 `getAndUpdate`의 반환값(갱신 전 값)을 effect에 넘긴다. 따라서 이 hook만으로는 action 처리 후의 state를 알 수 없다.
  - store를 식별하는 정보(이름, ID)를 받지 않는다.
  - action이 dispatch될 때만 호출된다. store 생성 시점의 초기 state는 전달되지 않는다.
- state 자체는 `Store.state: StateFlow<S>`로 노출된다.

### Store 사용처
`createStore` 호출은 두 곳이며, 둘 다 `retained { }`를 사용한다.

| 위치 | State |
|------|-------|
| `feature/home/impl/.../ui/HomeScreen.kt` | `HomeUiState` (태그 목록 등 사용자 데이터 포함) |
| `core/component/usermessage-eventbus/.../ui/UserMessageAggregateHandler.kt` | `UserMessageAggregateUiState` |

`feature/all/impl`에서는 `createStore` 호출이 확인되지 않았다.

### 로깅, DI, Flocon 설정 (`app`)
- `src/debug/.../startup/init/StateKitPluginDebugBuildInitializer.kt`: `GlobalEffect`를 등록해 action과 state의 **클래스 이름만** Timber(`reduce.trace`)로 출력한다.
- `src/main/.../startup/init/StateKitPluginInitializer.kt`: dispatcher와 `CoroutineExceptionHandler`를 설정한다. Hilt `EntryPoint`로 `UserMessageBroadcast`를 가져온다.
- `src/debug/.../startup/init/FloconInitializer.kt`: `startFlocon(context) { install(FloconNetwork) }`. 네트워크 플러그인만 설치되어 있다.
- `src/debug/AndroidManifest.xml`: 위 초기화 클래스들을 `androidx.startup`으로 등록한다. `StateKitPluginDebugBuildInitializer`와 `FloconInitializer` 사이에는 선언된 의존 관계가 없다.
- `app/build.gradle.kts`: Flocon 의존성은 모두 `debugImplementation`이다. `gradle/libs.versions.toml`의 버전은 `2.0.0`이다.

## 결정 사항
아래 "미결 사항"은 2026-12-26에 사용자가 모두 결정했다. 선택지와 권장 근거는 기록으로 남긴다.

| 번호 | 결정 |
|------|------|
| 1 | 현재 state와 변화 이력을 모두 보여 준다. 데스크톱에서 action을 dispatch하는 기능은 넣지 않는다. (C) |
| 2 | Flocon Dashboard + Tables를 사용한다. `flocon-tables`를 추가한다. (D) |
| 3 | action, 처리 전 state, 처리 후 state를 기록한다. (C) |
| 4 | `statekit/foundation`에 범용 관찰 hook을 추가한다. (B) |
| 5 | 모든 store를 대상으로 하고 state 클래스 이름으로 구분한다. (A) |
| 6 | 디버그 빌드만 적용한다. (A) |
| 7 | 필드 단위로 줄바꿈하고 긴 값은 자른다. 사용자 데이터는 마스킹하지 않는다. (B) |
| 8 | Flocon `2.0.0`을 유지한다. (A) |
| 9 | 기존 `reduce.trace` 로그를 유지한다. (A) |
| 10 | 긴 값은 필드당 200자에서 자른다. |
| 11 | sealed state는 상위 타입(예: `HomeUiState`)으로 묶되, 현재 state와 이력에는 실행 시점의 클래스 이름(`current::class.qualifiedName`)도 표시한다. |

## 미결 사항 (모두 결정됨)

### 1. 무엇을 보여 줄 것인가
본문은 "state"만 언급한다.
- A. store별 현재 state만
- B. action과 state의 변화 이력만
- C. 현재 state와 변화 이력 모두
- D. C에 더해 Flocon 데스크톱에서 action을 dispatch하는 기능

**권장: C.** 로그로 들여다보기 어렵다는 문제에는 현재 값과 변화 과정이 모두 필요하다. D는 "시각화" 범위를 넘으므로 별도 이슈가 적절하다.

### 2. 어떤 Flocon 기능을 사용할 것인가
공개 문서에서 state/MVI 전용 inspector는 확인되지 않았다.
- A. Dashboard: `Flow` 값이 바뀔 때마다 화면 갱신. `2.0.0`의 `flocon`에 포함 (`install(FloconDashboard)`)
- B. Tables: 행이 누적되는 이력 표. `flocon-tables` 추가 필요
- C. Analytics: 이벤트 이름과 key/value 이력. `flocon-analytics` 추가 필요
- D. A + B

**권장: D** (1번에서 C를 고를 때). A만 고르면 새 의존성이 없다.

### 3. 어느 시점의 state를 보여 줄 것인가
기존 `GlobalEffect`는 transition 이전 state만 전달한다.
- A. 처리 후 state
- B. action과 처리 전 state (기존 hook만으로 가능)
- C. action, 처리 전 state, 처리 후 state

**권장: C.** 어떤 action이 무엇을 바꿨는지 바로 비교할 수 있다. 다만 A와 C는 4번에서 StateKit 확장이 필요할 수 있다.

### 4. StateKit 모듈을 수정해도 되는가
- A. 수정하지 않고 `app`의 debug source set에서 기존 hook만 사용 (처리 후 state와 store 식별에 제약)
- B. `statekit/foundation`에 Flocon을 모르는 범용 관찰 hook을 추가하고, Flocon 연동은 `app` debug에 둠
- C. Flocon 연동 전용 모듈을 새로 추가 (예: `:statekit:flocon`)

**권장: B.** StateKit을 Flocon과 분리한 채 3번의 C를 지원할 수 있다.

### 5. 대상 store와 구분 방법
- A. 모든 store를 자동 수집하고 state 클래스 이름으로 구분
- B. 모든 store를 자동 수집하고, 생성 시 이름을 선택적으로 지정
- C. 지정한 store만 opt-in

**권장: A.** 현재 store는 2개이고 state 타입이 서로 다르다. 같은 타입의 store를 여러 개 동시에 구분해야 하면 B가 필요하다.

### 6. 적용 빌드
- A. 디버그 빌드만 (`debugImplementation`, 릴리스에는 코드 미포함)
- B. 호출 코드는 공통에 두고 릴리스는 `flocon-no-op` 계열 사용

**권장: A.** #875의 "릴리스 빌드에 Flocon 미포함" 결정 및 현재 구성과 일치한다.

### 7. state 표현 형식과 큰 값 처리
- A. `toString()` 문자열 그대로
- B. `toString()` 결과를 필드 단위로 줄바꿈하고, 긴 값은 자름
- C. JSON으로 직렬화 (state와 도메인 모델에 직렬화 수단 필요)

**권장: B.** 모델을 바꾸지 않고 가독성을 높일 수 있다. 태그 이름 같은 사용자 데이터가 데스크톱 앱에 표시되는데, 디버그 빌드 한정이면 마스킹 없이 표시해도 되는지도 함께 확인이 필요하다.

### 8. Flocon 버전
- A. `2.0.0` 유지
- B. `2.0.1` 이상이 Maven Central에 배포될 때까지 대기한 뒤 업그레이드와 함께 진행

**권장: A.** 2026-12-26 현재 `flocon`, `flocon-tables`, `flocon-analytics`의 Maven Central 최신 버전은 `2.0.0`이다 (#981 참고).

### 9. 기존 `reduce.trace` 로그
- A. 유지
- B. 제거하고 Flocon으로 대체

**권장: A.** 본문에 제거 요청이 없고, Flocon 데스크톱 없이도 흐름을 확인할 수 있다.

## 충돌 및 참고
- 댓글과 상위 이슈가 없어 충돌 사항은 없다.
- 참고 이력: `docs/spec/issue875/` (Flocon 도입), `docs/spec/issue924/` (`2.0.0` 마이그레이션).
- 참고한 공개 문서: [Dashboard](https://openflocon.github.io/Flocon/dashboard/), [Tables](https://openflocon.github.io/Flocon/table/), [Analytics](https://openflocon.github.io/Flocon/analytics/), [Kotlin 설치](https://openflocon.github.io/Flocon/install-kotlin/). 문서의 API는 구현 시 `2.0.0` 아티팩트에서 다시 확인해야 한다.

---

## 변경 이력
| 날짜 | 변경 내용 | 출처 |
|------|-----------|------|
| 2026-12-26 | 최초 작성 | 본문 |
| 2026-12-26 | 미결 사항 1~9 결정 반영 (FR-2~5, NFR-1~4, 제외 범위 추가) | 사용자 승인 |
| 2026-12-26 | 결정 10, 11 추가 (FR-5 갱신, FR-6 추가) | 사용자 답변 |
