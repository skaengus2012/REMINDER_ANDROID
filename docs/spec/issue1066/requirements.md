# 요구사항 분석: [Bug] User messages are dropped when two are sent close together (#1066)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1066
- Parent issue: #901
- Created: 2026-12-29
- Last Updated: 2026-12-29
- Analysis Baseline: 2026-12-29 (댓글 없음, PR #1067 리뷰 반영)

## 배경과 문제
`UserMessageBroadcastMonitor`는 메시지를 `Channel(Channel.RENDEZVOUS)`에 `trySend`로 넣고 결과를 무시한다. rendezvous 채널의 `trySend`는 받는 쪽이 `receive`에서 기다리고 있을 때만 성공한다.

받는 쪽은 `UserMessageAggregateHandler` store의 `Lazily` bootstrap(`UserMessagePostedFlow`의 `receiveAsFlow()`)이다. 메시지 하나를 받으면 그 메시지를 store dispatcher에서 dispatch하는 동안 다시 기다리지 않는다. 그 사이에 온 두 번째 메시지는 아무 표시 없이 사라진다.

실제로 이런 경우가 있다(코드로 확인).
- `RootActionDispatcher.dispatch`는 모아 둔 effect 실패를 `throwableSnapshots.forEach { handleException }`로 연달아 보고한다. `StateKitPluginInitializer`는 `UserMessageException`마다 `UserMessageBroadcast.send`를 부른다. 그래서 action 하나가 두 군데서 실패하면 첫 메시지만 보인다.
- 서로 다른 store의 실패, `SystemTimeUsageObserveInitializer`의 원격 시간 오류와 store 실패가 겹칠 때도 같다. store dispatcher는 `Dispatchers.Default`라 여러 thread에서 보낸다.
- `UserMessageAggregateReduce`는 메시지를 쌓아 두고 `UserMessageHandler`가 하나씩 보여 주는 구조다. 연달아 온 메시지를 버리는 것은 이 설계와 맞지 않는다.

- 전달만 고쳐서는 사용자가 모두 보지 못한다(PR #1067 리뷰). `PlaneatApp`의 `showUserMessage`는 toast를 띄우고 바로 돌아오고, 앱 `Toast`는 새 toast를 띄우기 전에 지금 toast를 취소한다. 그래서 연달아 온 메시지는 마지막 것만 보인다(수정 전에는 첫 것만 보였다).

## 목표
handler가 구독 중일 때 보낸 메시지는 연달아 보내도 모두 순서대로 전달하고, 하나씩 차례로 보여 준다. 구독 전에 보낸 메시지는 지금처럼 전달하지 않는다.

## 범위
### 포함
- `UserMessageBroadcastMonitor`의 전달 방식
- `UserMessageMonitor.message`의 타입과 `UserMessagePostedFlow`
- `usermessage-eventbus` 모듈의 테스트
- `PlaneatApp`의 `showUserMessage`가 toast가 보이는 시간만큼 기다린 뒤 돌아오게 하는 것(리뷰 반영)

### 제외
- StateKit(`RootActionDispatcher`, plugin)
- 메시지를 보여 주는 방식 자체(toast를 snackbar로 바꾸기, priority)
- #901의 다른 항목

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | 구독 중에 연달아 보낸 메시지는 모두 보낸 순서대로 전달된다. | Body (Needs) |
| FR-2 | 구독자가 없을 때 보낸 메시지는 나중에 구독해도 전달되지 않는다(앱 시작 때 지난 메시지가 뜨지 않음). | Body (Needs), 기존 테스트 |
| FR-3 | 보내는 쪽은 지금처럼 suspend하지 않는다(`CoroutineExceptionHandler`에서 부름). | 코드 |
| FR-4 | 연달아 온 메시지는 toast로 하나씩, 앞 toast가 보이는 시간(2초)이 지난 뒤 다음 것이 뜬다. | PR #1067 리뷰 |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 메모리 사용은 상한이 있다. | Body (Needs) |
| NFR-2 | 테스트를 먼저 쓴다. 받는 쪽을 `StandardTestDispatcher`에 두어 지금 코드에서 실패하는 테스트로 확인한다. | Body (Needs) |
| NFR-3 | `./gradlew test`가 통과한다(GitHub CI). | 관례 |

## 인수 조건
- [ ] 구독 중 연달아 보낸 두 메시지가 순서대로 모두 전달된다(FR-1). 수정 전에는 실패한다.
- [ ] 구독 전에 보낸 메시지는 전달되지 않는다(FR-2).
- [ ] `UserMessageBroadcast.send`의 시그니처가 그대로다(FR-3).
- [ ] 버퍼가 넘칠 때의 동작이 테스트로 고정된다(NFR-1).
- [ ] `showUserMessageForDuration`이 표시 시간이 지나야 돌아오는 것이 테스트로 고정된다(FR-4). 기다리지 않으면 실패한다.

## 영향 범위
| 모듈 | 파일 | 관련 요구사항 |
|------|------|---------------|
| `:core:component:usermessage-eventbus` | `impl/UserMessageBroadcastMonitor.kt`, `UserMessageMonitor.kt`, `UserMessageAggregateFeatures.kt` | FR-1~3, NFR-1 |
| `:core:component:usermessage-eventbus` | `UserMessageBroadcastMonitorTest`, `UserMessagePostedFlowTest` | NFR-2 |
| `:core:component:usermessage` | `ShowUserMessageForDuration.kt`, `ShowUserMessageForDurationKtTest` | FR-4 |
| `:core:android` | `widget/Toast.kt`(`LENGTH_SHORT_MILLIS`) | FR-4 |
| `:app` | `PlaneatApp.kt` | FR-4 |

`UserMessageMonitor.message`를 쓰는 곳은 `UserMessagePostedFlow` 하나다(`master`, `epic/issue601`, `epic/issue932`에서 확인). handler는 `PlaneatApp`에 하나만 있다. DI(`AppScopeUserMessageEventBusModule`)는 바꿀 필요가 없다.

## 미결 질문
없음

## 충돌과 메모
- PR #1050(base `epic/issue601`)은 AllReduce 실패를 user message로 더 보고한다. 연달아 오는 메시지가 더 잦아지므로 이 문제가 더 잘 보이게 된다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-29 | 초안 작성 | Body, senior review |
| 2026-12-29 | toast 표시 순서(FR-4)와 범위 추가 | PR #1067 리뷰 |
