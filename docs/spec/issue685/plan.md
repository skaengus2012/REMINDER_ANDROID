# Plan: Migrate `inject` module to `kotlinx:coroutine-inject` (#685)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/685
- Requirements: docs/spec/issue685/requirements.md
- Created: 2026-12-04
- Last Updated: 2026-12-04

## Context/Goals
`core/inject`에 남아 있는 coroutine 관련 내용(`Dispatcher` / `DispatcherOption`, `AppScope` qualifier, `AppScopeInjectModule`의 Hilt 제공 로직)을 레포 내 새 모듈 `kotlinx:coroutine-inject`로 옮기고, 사용처를 새 모듈 기준으로 바꾼다. 동작은 바꾸지 않는다.

## Requirements
(requirements.md의 "결정 사항" 표를 그대로 따른다.)

- FR-1: `core/inject`의 coroutine 관련 내용을 레포 내 새 모듈로 마이그레이션한다. 범위는 전부다.
- NFR-1: 동작 동일. `AppScope`는 `SupervisorJob() + Dispatchers.Default + CoroutineName("ReminderAppScope")`, `@Singleton`을 유지한다.
- NFR-2: Hilt 구조(`@Module`, `@Provides`, `@InstallIn(SingletonComponent::class)`, qualifier)를 유지한다.
- NFR-3: `Dispatchers.Main`은 새 모듈에서 제공하며, 이를 위해 `kotlinx-coroutines-android` 의존성을 추가한다.
- 사용처(`app`, `core/android`, `core/data-di`, `core/local`, `core/network`)의 import와 의존성을 이번 이슈에서 함께 바꾼다.
- 다른 worktree(`.claude/worktrees/*`)의 `core/inject` 사본은 무시한다.
- 완료 기준: `./gradlew :app:assembleDebug` 성공. 테스트와 커버리지는 요구하지 않는다.

## Architecture/Design

### 현재 상태 (코드 확인)
- `core/inject/build.gradle.kts`: `nlab.android.library`, `nlab.android.hilt` 적용, namespace `com.nlab.reminder.core.inject`, `implementation(projects.core.kotlinx.coroutines)`.
- 파일 3개: `di/AppScopeInjectModule.kt`, `qualifiers/coroutine/Dispatcher.kt`, `qualifiers/coroutine/AppScope.kt`. 모두 coroutine 관련이다. 즉 이동 후 `core/inject`에는 남는 내용이 없다.
- `build-logic/convention/.../nlab.android.library.di.gradle.kts`가 `implementation(project(":core:inject"))`를 DI 모듈에 자동 추가한다.
- `settings.gradle.kts` 80행에 `":core:inject"`가 등록되어 있다.
- `app/build.gradle.kts` 72행에 `implementation(projects.core.inject)`가 직접 선언되어 있다.
- 기존 coroutine 모듈: `core/kotlinx/coroutines`(JVM, `api(libs.kotlinx.coroutines.core)`), `core/kotlinx/coroutines-android`(Android, `api(libs.kotlinx.coroutines.android)`). 새 모듈은 `core/kotlinx/` 아래에 둔다.

### 설계 방향
1. 새 모듈은 `core/inject`와 같은 종류로 만든다: `nlab.android.library` + `nlab.android.hilt`. `nlab.android.library.di`는 적용하지 않는다. 적용하면 자기 자신을 의존하게 되므로 순환이 생긴다.
2. 의존성: `implementation(projects.core.kotlinx.coroutines)`, `implementation(libs.kotlinx.coroutines.android)` (NFR-3).
3. 파일은 `git mv`로 옮겨 이력을 보존하고, package를 새 namespace에 맞춘다. 로직은 바꾸지 않는다.
4. `nlab.android.library.di` convention은 `:core:inject` 대신 새 모듈을 `implementation`으로 추가한다. 그러면 DI 사용 모듈은 이전과 같은 방식으로 Hilt 모듈을 본다.
5. 기존 `core/inject`는 이동 후 디렉터리째 삭제하고 `settings.gradle.kts`에서 제거한다. 빈 모듈로 남기지 않는다.

### 확정 결정
- 모듈 경로: `core/kotlinx/coroutines-inject` (Gradle path `:core:kotlinx:coroutines-inject`). 이름에 `inject`를 써서 기존 `core/inject`와 맞춘다.
- Kotlin package / namespace: `com.nlab.reminder.core.kotlinx.coroutines.inject`. 옛 package는 `core/inject`와 함께 사라지므로 새 namespace에 맞춘다.
- `kotlinx-coroutines-android`: `libs.kotlinx.coroutines.android`를 직접 의존한다. 래퍼 모듈은 거치지 않는다.
- `core/inject` 삭제: 이동 후 모듈을 지우고, `settings.gradle.kts`, convention, 모든 사용처 의존성을 새 모듈로 바꾼다.

## Tasks
1. **새 모듈 골격 생성**: `core/kotlinx/coroutines-inject/`에 `build.gradle.kts`(`nlab.android.library`, `nlab.android.hilt`, namespace `com.nlab.reminder.core.kotlinx.coroutines.inject`, `implementation(projects.core.kotlinx.coroutines)`, `implementation(libs.kotlinx.coroutines.android)`), `src/main/AndroidManifest.xml`, `.gitignore`를 `core/inject`에서 가져온다.
   - **Verify**: `./gradlew :core:kotlinx:coroutines-inject:assembleDebug` 성공

2. **qualifier와 Hilt 모듈 이동**: `Dispatcher.kt`, `DispatcherOption`, `AppScope.kt`, `AppScopeInjectModule.kt`를 `git mv`로 새 모듈로 옮기고 package를 `com.nlab.reminder.core.kotlinx.coroutines.inject`로 바꾼다. 로직과 Hilt 어노테이션은 그대로 둔다.
   - **선행**: Task 1
   - **Verify**: `./gradlew :core:kotlinx:coroutines-inject:assembleDebug` 성공. `grep -rn "core.inject" core/kotlinx/coroutines-inject/src` 결과 없음

3. **settings와 convention 등록**: `settings.gradle.kts`의 `":core:inject"`를 `":core:kotlinx:coroutines-inject"`로 바꾼다. `build-logic/convention/.../nlab.android.library.di.gradle.kts`의 `project(":core:inject")`를 `project(":core:kotlinx:coroutines-inject")`로 바꾼다.
   - **선행**: Task 2
   - **Verify**: `./gradlew projects`에 `:core:kotlinx:coroutines-inject`가 보인다. `./gradlew :core:local:assembleDebug` 성공 (convention 경로 확인)

4. **사용처 import 변경**: `core/network/.../NetworkDataSourceModule.kt`, `core/local/.../DataStoreModule.kt`, `core/data-di/.../AppScopeDataModule.kt`, `core/android/.../AppScopeAndroidModule.kt`, `app/.../SystemTimeUsageObserveInitializer.kt`의 import를 `com.nlab.reminder.core.kotlinx.coroutines.inject`로 바꾼다.
   - **선행**: Task 2
   - **Verify**: `grep -rn "com.nlab.reminder.core.inject" --include=*.kt app core` 결과 없음

5. **의존성 선언 변경**: `app/build.gradle.kts` 72행 `implementation(projects.core.inject)`를 `implementation(projects.core.kotlinx.coroutinesInject)`로 바꾼다. 다른 사용처는 convention으로 이미 의존하므로 변경하지 않는다.
   - **선행**: Task 3
   - **Verify**: `./gradlew :app:dependencies --configuration debugRuntimeClasspath`에 `:core:kotlinx:coroutines-inject`가 나온다

6. **기존 `core/inject` 삭제**: `core/inject/` 디렉터리를 삭제한다. Task 2에서 파일을 모두 옮긴 뒤 남은 파일이 없는지 확인한다.
   - **선행**: Task 3, 4, 5
   - **Verify**: `grep -rn "core:inject\|core\.inject\|projects.core.inject" --include=*.kts --include=*.kt . | grep -v worktrees | grep -v /build/` 결과 없음. `core/inject` 디렉터리가 없다

7. **전체 빌드**: `./gradlew :app:assembleDebug`를 실행한다. 실패하면 원인을 Task 단위로 되돌아가 고친다.
   - **선행**: Task 1~6
   - **Verify**: `./gradlew :app:assembleDebug` 성공 (완료 기준)

## Verification
testStrategy: unit

- 이 이슈는 Compose나 layout UI를 바꾸지 않는다. 테스트 전략은 unit이다.
- 완료 기준은 `./gradlew :app:assembleDebug` 성공 하나다 (사용자 결정). 테스트와 커버리지는 요구하지 않는다.
- 동작 동일성은 코드 리뷰로 확인한다. `AppScopeInjectModule`의 provider 본문과 `AppScope` 설정(`SupervisorJob`, `Dispatchers.Default`, `CoroutineName("ReminderAppScope")`, `@Singleton`)이 이동 전후 같은지 diff로 대조한다.
- Hilt 주입 누락은 `assembleDebug` 단계의 Hilt/KSP 생성 코드 단계에서 검출된다.
- Task별 Verify 명령은 각 Task 항목에 적었다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-04 | Initial draft. requirements.md의 결정 사항 기준. Q1~Q4를 열린 질문으로 기록 | requirements.md, 코드 확인 |
| 2026-12-04 | Q1~Q4 확정 반영: 모듈 `core/kotlinx/coroutines-inject`, `core/inject` 삭제(빈 모듈 없음), package `com.nlab.reminder.core.kotlinx.coroutines.inject`, `libs.kotlinx.coroutines.android` 직접 의존. Open Questions 제거, Task 경로와 Verify 갱신 | 사용자 답변 (coordinator 전달) |
