# 계획: [Task] Seed rememberAccumulatedStateStream with the last accumulated value on re-subscription (#1041)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1041
- Requirements: docs/spec/issue1041/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## 배경/목표
`rememberAccumulatedStateStream`은 `WhileSubscribed(5_000)`로 upstream collect를 다시 시작할 때 `remember` 시점의 오래된 값으로 `scan`을 시작한다. 새 collect마다 마지막 누적 값으로 시작하게 해, `AllScreen`이 재구독 뒤에도 `IdentityList`를 재사용하게 한다.

## 요구사항
requirements.md의 FR-1 ~ FR-4, NFR-1 ~ NFR-2를 따른다.

범위 외: `AllScreen`의 accumulator 변경, 공유 시간과 dispatcher 변경, composable 시그니처 변경.

## 설계
1. **누적 로직 분리**: `runtime/AccumulatedStateIn.kt`에 composable이 아닌 internal 함수 `StateFlow<T>.accumulatedStateIn(scope, started, accumulator, initialValueTransform): StateFlow<R>`를 둔다. composable은 `remember(this, coroutineScope)` 안에서 이 함수를 `coroutineScope + Dispatchers.Default`, `SharingStarted.WhileSubscribed(5_000)`로 호출한다. 시그니처는 그대로다.
2. **seed 갱신**: 마지막 누적 값을 함수 안의 지역 변수(`lastAccumulated`)에 둔다. 시작값은 `initialValueTransform(value)`이다. upstream은 `flow { emitAll(scan(lastAccumulated) { prev, next -> accumulator(prev, next).also { lastAccumulated = it } }) }`로, collect할 때마다 그 시점의 `lastAccumulated`로 `scan`을 시작한다.
   - `stateIn`이 upstream collect를 한 coroutine에서 순서대로(이전 collect를 끝낸 뒤 다음 collect) 실행하므로 `latest`에 동시 접근은 없다.
   - `stateIn`의 결과 값을 다시 읽는 방식(`lateinit` 결과 참조)은 쓰지 않는다. `SharingStarted.Eagerly`이면 결과가 대입되기 전에 collect가 시작될 수 있기 때문이다.
   - `scan`이 처음 내보내는 seed는 현재 `StateFlow` 값과 같으므로 `StateFlow`가 걸러 새 값이 나가지 않는다. 지금처럼 처음 값으로 잠시 돌아가는 일도 없어진다.
   - upstream이 `StateFlow`라 다시 collect하면 현재 값을 한 번 더 accumulator에 넣는다. 지금도 같고(seed만 다름), `AllScreen`의 accumulator는 같은 입력에서 `prev`의 `IdentityList`를 재사용하므로 문제없다. 동작은 바꾸지 않는다.
3. **테스트 설정**: `core/androidx/compose/ktx/build.gradle.kts`에 `testImplementation(projects.testkit)`과, CI가 이 모듈의 단위 테스트를 실행하도록 `nlab.android.library.jacoco` plugin을 추가한다(CI는 `jacocoTestReportRelease`로 단위 테스트를 실행한다).

## Tasks
### Task 1
설계 1번대로 기존 동작 그대로 함수를 떼어 낸다.
- **Verify**: composable의 시그니처와 동작이 그대로다(diff 확인).

### Task 2
설계 3번의 테스트 설정을 추가한다.
- **Verify**: CI에서 모듈의 단위 테스트가 실행된다.

### Task 3
`AccumulatedStateInTest`를 먼저 쓴다(`runTest`, `backgroundScope`, 가상 시간).
- 첫 구독: 값과 accumulator의 첫 `prev`가 `initialValueTransform`의 결과다 (FR-1).
- 타임아웃 뒤 재구독: accumulator의 `prev`가 마지막 누적 값과 같은 instance다 (FR-2).
- 재구독할 때 구독자가 처음 값을 다시 받지 않는다 (설계 2번).
- 구독이 없는 동안 값이 유지된다 (FR-3).
- **Verify**: Task 1의 코드에서 FR-2 테스트가 실패한다(red).

### Task 4
설계 2번대로 고친다.
- **Verify**: Task 3의 테스트가 모두 통과한다(green).

## Verification
testStrategy: unit

- 선택 이유: Compose 화면이나 layout은 바꾸지 않고, `StateFlow` 누적 로직만 바꾼다. 화면에 보이는 변화가 없다.
- **작업 환경 제약**: 이 작업 환경은 Google Maven(dl.google.com)에 접근할 수 없어 Android 모듈을 빌드할 수 없다. 그래서 로컬에서는 저장소 밖의 임시 JVM 빌드(Maven Central만 사용, 같은 Kotlin·coroutines·JUnit 버전)로 `AccumulatedStateIn.kt`와 테스트를 그대로 컴파일·실행한다. 모듈 빌드와 테스트는 Draft PR의 GitHub CI로 확인한다.
- 요구사항 대응: FR-1~FR-3은 Task 3·4, FR-4는 Task 1, NFR-1은 Task 3의 red → Task 4의 green, NFR-2는 `AllScreen.kt`가 바뀌지 않음으로 확인한다.

## 미결 사항
없음

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | 최초 작성 | requirements.md, 상위 리뷰의 계획 |
| 2026-12-22 | 설계 2번의 변수 이름을 구현에 맞췄다(`lastAccumulated`) | 구현 |
