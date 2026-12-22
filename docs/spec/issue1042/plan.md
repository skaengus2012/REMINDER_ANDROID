# 계획: [Task] Give each StateKit store its own serial dispatcher (#1042)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1042
- Requirements: docs/spec/issue1042/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## 배경/목표
앱의 모든 store가 serial dispatcher 하나를 공유해 서로를 늦춘다. store마다 serial dispatcher를 만들어 store 안의 순서는 지키고 store끼리의 대기는 없앤다.

## 요구사항
requirements.md의 FR-1 ~ FR-5, NFR-1 ~ NFR-3을 따른다.

## 설계
1. **`StoreConfiguration`** (FR-1, FR-2): `data class` 끝에 `val preferredCoroutineDispatcherFactory: (() -> CoroutineDispatcher)? = null`을 추가한다. 끝에 두어 기존 위치 인자 호출을 깨지 않는다. `init { require(preferredCoroutineDispatcher == null || preferredCoroutineDispatcherFactory == null) { ... } }`로 함께 설정을 거부한다. `copy`도 생성자를 거치므로 같이 막힌다.
2. **`createStore`** (FR-3, FR-4): `createStoreMaterialCoroutineScope`에 넘길 dispatcher를 `configuration.preferredCoroutineDispatcherFactory?.invoke() ?: configuration.preferredCoroutineDispatcher`로 고른다. `createStore` 호출 하나가 store 하나이므로 factory는 store당 한 번 불린다.
3. **앱** (FR-5): `StateKitPluginInitializer`에서 `preferredCoroutineDispatcher` 대신 `preferredCoroutineDispatcherFactory = { Dispatchers.Default.limitedParallelism(parallelism = 1) }`. `limitedParallelism`은 `Dispatchers.Default`의 thread pool 위의 가벼운 view라 store마다 만들어도 thread가 늘지 않는다.

## Tasks
각 Task는 테스트를 먼저 쓰고(red) 고쳐서 통과시킨다(green).

### Task 1
`StoreConfigurationTest`에 기본값 `preferredCoroutineDispatcherFactory == null`, 두 값을 함께 넣은 생성과 `copy`가 `IllegalArgumentException`을 던지는 테스트를 추가하고 설계 1번대로 고친다.
- **Verify**: `:statekit:foundation` 테스트 red → green.

### Task 2
`StoreFactoriesTest`에 추가한다.
- factory를 설정하고 store 두 개를 만들면 factory가 두 번 불리고, 각 store의 effect가 자기 dispatcher에서 실행된다.
- factory가 만든 serial dispatcher(`Dispatchers.Default.limitedParallelism(1)`) 위의 store A effect가 막혀 있는 동안 store B의 dispatch가 끝난다.
- 기존 단일 dispatcher 테스트는 그대로 둔다.
설계 2번대로 고친다.
- **Verify**: red → green.

### Task 3
앱 설정을 설계 3번대로 바꾼다.
- **Verify**: Draft PR의 GitHub CI(debug/release 빌드, 전체 unit test).

## Verification
testStrategy: unit

- 선택 이유: StateKit 설정과 store 생성만 바뀌고 Compose / layout UI는 바뀌지 않는다.
- **작업 환경 제약**: 이 환경은 Google Maven(dl.google.com)에 접근할 수 없어 저장소 Gradle 빌드를 돌릴 수 없다. `statekit/core`, `statekit/foundation`, `testkit`의 소스와 테스트를 저장소 밖 임시 JVM 빌드(Maven Central만 사용)로 그대로 컴파일·실행한다. 앱 변경은 GitHub CI로 확인한다.
- 요구사항 대응: FR-1, FR-2: Task 1 / FR-3, FR-4, NFR-1, NFR-3: Task 2 / FR-5: Task 3 / NFR-2: 기존 테스트가 수정 없이 통과.

## 미결 사항
없음

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 최초 작성 | requirements.md / 시니어 리뷰 계획 |
