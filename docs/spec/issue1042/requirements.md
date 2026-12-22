# 요구사항 분석: [Task] Give each StateKit store its own serial dispatcher (#1042)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1042
- Parent issue: #901
- Labels: StateKit
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: 2026-12-22T10:34:09Z (댓글 없음, 이슈 `updatedAt`)

## 배경과 문제
#901 검토의 B2 항목이다. 설정은 `epic/issue601`에 있다.

- `StateKitPluginInitializer`가 `preferredCoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)`을 설정한다. 이 dispatcher는 인스턴스 하나이고, `:statekit:foundation`의 `createStore`가 모든 store의 coroutine scope에 같은 인스턴스를 붙인다.
- 그래서 한 store의 무거운 작업(정렬, `combine` 등)이 다른 모든 store의 state 갱신을 늦춘다.
- serial dispatcher는 #661(`a4719629`)에서 store 하나의 dispatch 순서를 지키려고 넣었다. 이 목적에는 store마다 serial dispatcher 하나면 충분하다.

## 목표
store마다 자기 serial dispatcher를 갖게 해, store 안의 순서는 지키고 store끼리는 서로 막지 않게 한다.

## 범위
### 포함
- `StoreConfiguration`에 store마다 dispatcher를 만드는 factory를 추가한다(추가만 하는 공개 API).
- dispatcher와 factory를 함께 설정하면 거부한다.
- 앱이 store마다 새 `Dispatchers.Default.limitedParallelism(1)`을 쓰게 한다.
- `:statekit:foundation`에 테스트를 먼저 작성한다.

### 제외
- `preferredCoroutineDispatcher` 자체의 제거나 동작 변경(기존 사용처 유지).
- #901의 다른 항목(A1-A9, B3, B5 등).
- 열린 PR #1011(`feature/issue1001`, base `master`)이 `StateKitPluginInitializer.kt`의 가까운 줄을 바꾼다. 그 충돌은 이후 master → `epic/issue601` 동기화에서 푼다.

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | `StoreConfiguration`에 `preferredCoroutineDispatcherFactory: (() -> CoroutineDispatcher)?`(기본값 `null`)를 추가한다. 기존 생성자 인자 순서와 기본값은 그대로 둔다. | Body (Needs) |
| FR-2 | `preferredCoroutineDispatcher`와 `preferredCoroutineDispatcherFactory`를 함께 설정하면 `IllegalArgumentException`으로 거부한다(`copy` 포함). | Body (Needs) |
| FR-3 | `StoreMaterialScope.createStore`는 factory가 있으면 store 하나당 한 번 호출해, 그 결과를 그 store의 scope에 붙인다. | Body (Needs) |
| FR-4 | factory가 없으면 지금처럼 `preferredCoroutineDispatcher`(있을 때)를 모든 store에 붙인다. | Body (additive API) |
| FR-5 | 앱의 `StateKitPluginInitializer`는 `preferredCoroutineDispatcherFactory = { Dispatchers.Default.limitedParallelism(1) }`을 설정해, store마다 새 serial dispatcher를 쓴다. | Body (Needs) |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 테스트를 먼저 작성한다(`:statekit:foundation`): store마다 dispatcher 하나, 막힌 store가 다른 store를 늦추지 않음. | Body (Needs) |
| NFR-2 | 공개 API는 추가만 한다. 기존 호출부는 바뀌지 않는다. | Body (Needs) |
| NFR-3 | store 하나의 dispatch 순서(#661)는 그대로 지켜진다. | Body (Problem) |

## 인수 조건
- [ ] 두 값을 함께 넣으면 `StoreConfiguration` 생성과 `copy`가 실패한다 (FR-2).
- [ ] factory를 설정하면 store를 만들 때마다 factory가 한 번 호출되고, 각 store의 effect는 그 store용 dispatcher에서 실행된다 (FR-3).
- [ ] 기존 단일 dispatcher 테스트가 그대로 통과한다 (FR-4).
- [ ] factory가 만든 serial dispatcher 두 개에서, store A의 effect가 막혀 있어도 store B의 dispatch는 끝난다 (FR-3, NFR-1).
- [ ] 앱 설정이 factory를 쓴다 (FR-5). CI 빌드와 테스트가 통과한다.

## 영향 범위
`epic/issue601`(`f65d6404`)의 코드에서 확인한 내용이다.

| 모듈 | 파일 | 관련 요구사항 |
|------|------|---------------|
| `:statekit:foundation` | `plugins/StoreConfiguration.kt` (`data class`) | FR-1, FR-2 |
| `:statekit:foundation` | `store/StoreFactories.kt` (`StoreMaterialScope.createStore`) | FR-3, FR-4 |
| `:app` | `apps/startup/init/StateKitPluginInitializer.kt` | FR-5 |

- store를 만드는 곳: `HomeScreen`, `AllScreen`, `UserMessageAggregateHandler`. 서로의 dispatch 순서에 기대는 코드는 없다.
- 저장소에는 `.api` dump나 binary-compatibility validator, explicit API mode가 없다. 갱신할 API 파일은 없다.

## 미결 질문
없음

## 충돌과 메모
- 댓글이 없어 본문과 댓글 사이 충돌은 없다.
- 본문의 서술은 `epic/issue601` 코드와 일치함을 확인했다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 초안 작성 | Body, 시니어 리뷰 계획 |
