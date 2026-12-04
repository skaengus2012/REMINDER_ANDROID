# 요구사항 분석: Migrate `inject` module to `kotlinx:coroutine-inject` (#685)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/685
- Parent issue: None
- Labels: Refactor
- Created: 2025-12-29
- Last Updated: 2026-12-04
- Analysis Baseline: 2026-12-04T13:09:08Z (댓글이 없으므로 이슈 `updatedAt`)

## 배경과 문제
이슈 본문과 댓글은 비어 있다. 근거는 제목뿐이며, 제목은 `inject` 모듈을 `kotlinx:coroutine-inject`로 마이그레이션한다는 방향만 제시한다. 사용자 확인: 현재 `inject` 모듈에는 coroutine 관련 내용만 있으므로 변경이 필요하다.

## 목표
`core/inject`에 있는 coroutine 관련 내용을 레포 내 새 모듈 `kotlinx:coroutine-inject`로 옮기고, 사용처를 새 모듈 기준으로 바꾼다. 동작은 바꾸지 않는다.

## 범위
### 포함
- `core/inject`의 `Dispatcher` / `DispatcherOption`, `AppScope` qualifier 정의
- `AppScopeInjectModule`의 Dispatcher / AppScope 제공 로직 (Hilt 구조 유지)
- 새 모듈 생성 (`build.gradle.kts`, namespace, `settings.gradle.kts` 등록)
- 사용처 변경: `app`, `core/android`, `core/data-di`, `core/local`, `core/network`의 import와 의존성

### 제외
- 제목과 본문에 명시된 제외 범위는 없다.

## 기능 요구사항
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | `inject` 모듈의 coroutine 관련 내용을 레포 내 새 모듈 `kotlinx:coroutine-inject`로 마이그레이션한다. | Title, 사용자 답변 |

## 비기능 요구사항
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | 동작 동일성을 유지한다. `AppScope`는 `SupervisorJob() + Dispatchers.Default + CoroutineName("ReminderAppScope")`, `@Singleton`을 그대로 쓴다. | 사용자 답변 (Refactor 라벨) |
| NFR-2 | DI 구조는 Hilt(`@Module`, `@Provides`, qualifier)를 유지한다. | 사용자 답변 |
| NFR-3 | `Dispatchers.Main`은 새 모듈에서 제공하며, 이를 위해 `kotlinx-coroutines-android` 의존성을 추가한다. | 사용자 답변 |

## Acceptance Criteria
- `./gradlew :app:assembleDebug` 성공 (빌드만 요구, 테스트와 커버리지는 요구하지 않음).

## 결정 사항 (사용자 답변)
| 항목 | 결정 |
|------|------|
| 라이브러리 출처 | 레포 내 새 모듈 생성 (외부 의존성 아님) |
| 범위 | `core/inject`의 coroutine 관련 내용 전부 |
| DI 방식 | Hilt 구조 유지 |
| 사용처 | 이번 이슈에서 함께 변경 |
| 동작 동일성 | 동작 동일 유지 |
| Main Dispatcher | 새 모듈에 유지 (`kotlinx-coroutines-android` 추가) |
| 완료 기준 | 빌드만 (`./gradlew :app:assembleDebug`) |
| 작업 조율 | 다른 worktree의 `core/inject` 변경은 무시하고 진행 |

## Impact
코드에서 확인한 사실만 기록한다.

- `core/inject/build.gradle.kts`: `nlab.android.library`(Android 라이브러리), `nlab.android.hilt` 적용. namespace `com.nlab.reminder.core.inject`. 의존성 `implementation(projects.core.kotlinx.coroutines)`.
- `AppScopeInjectModule.kt`: Hilt `@Module` / `@InstallIn(SingletonComponent::class)`. `@Dispatcher(Default|IO|Main)`로 `CoroutineDispatcher`를 제공하고, `@Singleton @AppScope` `CoroutineScope`를 제공한다.
- `qualifiers/coroutine/Dispatcher.kt`, `AppScope.kt`: qualifier 정의.
- `settings.gradle.kts`에 `:core:inject`가 포함되어 있다. `:core:kotlinx:coroutines`, `:core:kotlinx:coroutines-android`는 있지만 `coroutine-inject`는 없다.
- `gradle/libs.versions.toml`: `kotlinxCoroutine = "1.11.0"`.
- `nlab.android.library.di` convention이 `implementation(project(":core:inject"))`를 자동 추가한다. 대상 모듈은 `app`, `core/android`, `core/data-di`, `core/local`, `core/network`.
- 사용처: `@AppScope` 7건, `@Dispatcher(` 9건. `DispatcherOption.Main`은 `core/android/.../AppScopeAndroidModule.kt`에서 참조한다.
- 다른 worktree(issue654, 924, 925, 930, 932 등)에 `core/inject` 사본이 있다. 사용자 결정에 따라 무시한다.

## Conflicts and Notes
- 본문과 댓글이 비어 있어 충돌은 없다.
- 요구사항 출처가 제목과 사용자 답변뿐이다. 스킬은 본문, 댓글, 부모 이슈를 출처로 제한하므로 이 차이를 여기 기록한다.
- 초기 Open Questions의 "목표 버전"은 레포 내 모듈로 결정되어 해당 없음.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-04 | Initial draft (본문, 댓글, 부모 이슈 없음. 제목과 코드 기준) | Title, Code |
| 2026-12-04 | 사용자 답변 반영: 레포 내 새 모듈, 전체 coroutine 범위, Hilt 유지, 사용처 포함, 동작 동일, Main 새 모듈 유지, 빌드만 완료 기준, worktree 무시 | 사용자 답변 |
