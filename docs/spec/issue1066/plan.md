# 계획: [Bug] User messages are dropped when two are sent close together (#1066)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1066
- Requirements: docs/spec/issue1066/requirements.md
- Created: 2026-12-29
- Last Updated: 2026-12-29

## 배경/목표
rendezvous 채널의 `trySend`가 받는 쪽이 바쁠 때 메시지를 버린다. 구독 중에는 연달아 보낸 메시지도 모두 전달하고, 구독 전 메시지는 지금처럼 버린다.

## 요구사항
requirements.md의 FR-1 ~ FR-3, NFR-1 ~ NFR-3을 따른다.

## 설계
1. **`MutableSharedFlow`로 바꾼다** (FR-1, FR-2, FR-3): `MutableSharedFlow<UserMessage>(replay = 0, extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)`를 쓰고 `send`는 `tryEmit`을 부른다.
   - 구독자가 있으면 구독자가 바쁜 동안 온 메시지는 버퍼에 쌓였다가 순서대로 전달된다.
   - 구독자가 없으면 `replay = 0`이라 `tryEmit`은 값을 버린다. 구독 전 메시지는 전달되지 않는다.
   - `DROP_OLDEST`라 `tryEmit`은 늘 성공하고 suspend하지 않는다.
2. **API** : `UserMessageMonitor.message`를 `ReceiveChannel<UserMessage>`에서 `Flow<UserMessage>`로 바꾸고, `UserMessagePostedFlow`에서 `receiveAsFlow()`를 뺀다. 쓰는 곳은 `UserMessagePostedFlow` 하나뿐이다. DI는 그대로다.
3. **버퍼 크기와 넘칠 때** (NFR-1): 64개, 넘치면 오래된 것부터 버린다. 메시지는 toast 하나가 3초 넘게 보이는 정도의 빈도이고, 실제 연달아 오는 수는 action 하나의 실패 수(몇 개) 정도다. store의 bootstrap은 transition만 하므로 버퍼는 곧바로 비워진다. 64는 store가 멈춘 이상한 경우에만 찬다. 그때는 최근 메시지가 지금 상태를 더 잘 설명하므로 오래된 것을 버린다.
4. **KDoc**: Channel과 달리 SharedFlow는 모든 구독자에게 같은 메시지를 준다. 지금 구독자는 `PlaneatApp`의 handler 하나뿐이다. handler를 두 개 동시에 두면 메시지가 두 번 보인다는 것을 `UserMessageMonitor`와 구현에 적는다. `MainActivity`가 두 개 열린 경우(멀티 윈도)도 여기에 해당한다는 것을 적는다(리뷰 반영).
5. **toast를 차례로 보여 주기** (FR-4, 리뷰 반영): `UserMessageHandler`는 `showUserMessage`가 돌아온 뒤에야 다음 메시지를 꺼낸다. `showUserMessageForDuration(displayDurationMillis, show)`를 `:core:component:usermessage`에 두고, 메시지를 띄운 뒤 `delay`로 표시 시간만큼 기다린다(시계는 쓰지 않음). `PlaneatApp`은 이 함수로 toast를 띄우고 `Toast.LENGTH_SHORT_MILLIS`(2초)를 기다린다. `Toast`의 취소 동작은 그대로 둔다(다른 화면의 toast에도 쓰임).

## Tasks
### Task 1
`UserMessageBroadcastMonitorTest`에 "구독 중 두 메시지를 연달아 보내면 둘 다 순서대로 받는다"를 추가한다. 받는 쪽은 `StandardTestDispatcher`(runTest 기본)에서 돌린다. unconfined dispatcher는 받는 쪽이 바로 다시 기다려 버그가 가려지므로 쓰지 않는다.
- **Verify**: 수정 전 코드에서 실패한다(첫 메시지만 받음).

### Task 2
설계 1, 2번대로 고치고 테스트를 Flow API로 바꾼다. "구독 전 메시지는 전달하지 않음", "구독 후 전달" 테스트를 유지하고, 버퍼가 넘칠 때 오래된 것을 버리는 테스트를 추가한다. `UserMessagePostedFlowTest`는 mock이 `flowOf(userMessage)`를 돌려주게 바꾼다.
- **Verify**: `usermessage-eventbus` 테스트 전체 통과.

### Task 3
설계 4번의 KDoc을 쓴다.

### Task 5 (리뷰 반영)
설계 5번. `ShowUserMessageForDurationKtTest`를 먼저 쓴다(표시 시간이 지나야 돌아옴, 두 메시지가 2초 간격으로 뜸).
- **Verify**: `delay`를 빼면 실패하고, 넣으면 통과한다.

### Task 4
최종 검증. Draft PR의 GitHub CI(`./gradlew test` 포함)가 통과한다.

## Verification
testStrategy: unit

- 선택 이유: 이벤트 전달 로직만 바꾸고 UI는 바꾸지 않는다.
- **작업 환경 제약**: 이 환경은 Google Maven에 접근할 수 없어 저장소의 Gradle 빌드를 실행할 수 없다. 로컬 검증은 저장소 밖의 임시 JVM 빌드(Maven Central만 사용)로 `usermessage-eventbus`의 소스와 테스트를 그대로 실행한다. Android 의존(`ViewModel`, Hilt 어노테이션, 리소스 어노테이션)은 빈 stub으로 대신하고 `ui`, `di` 패키지는 뺀다. 전체는 GitHub CI로 확인한다.
- 요구사항 대응: FR-1 → Task 1, 2(red → green). FR-2, FR-3, NFR-1 → Task 2. NFR-3 → Task 4.

## 위험
- 앱 동작이 바뀐다. 구독 중 보낸 메시지는 이제 모두 보인다. 연달아 실패하면 toast가 2초 간격으로 차례로 뜬다(의도된 설계).
- toast가 떠 있는 2초 안에 화면을 돌리면 그 메시지가 한 번 더 뜬다. 메시지는 다 보인 뒤에야 보인 것으로 처리되기 때문이다. 메시지를 잃는 것보다 낫다고 보고 받아들인다.
- 접근성 설정으로 toast 표시 시간이 늘어난 경우, 다음 toast가 앞 toast를 2초에 끊는다. 후속으로 다룬다.
- handler를 동시에 두 개 두면 메시지가 두 번 보인다(KDoc에 적는다).
- StateKit은 바꾸지 않는다.

## 미결 사항
없음

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-29 | 최초 작성 | requirements.md, senior review 계획 |
| 2026-12-29 | 설계 5번, Task 5, 위험 추가 | PR #1067 리뷰 |
