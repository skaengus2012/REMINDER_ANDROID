# 요구사항 분석: [Task] Visualize StateKit state with Flocon (#1054)

- 이슈: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1054
- 상위 이슈: 없음
- 라벨: StateKit, Feature
- 생성일: 2026-12-26
- 최종 수정일: 2026-12-28
- 분석 기준점: 2026-12-27T16:05:11Z

## 배경 및 문제
현재 StateKit의 state는 로그로만 확인할 수 있어 들여다보기 어렵다.

Dashboard로 state 변화를 확인하는 구현을 본 뒤, 원하는 결과는 툴에서 trace를 보는 것이라는 의견이 추가되었다. 어떤 action이 호출되고 UiState가 어떻게 바뀌는지를 보는 것이며, 비슷한 기능이 지금 logcat의 trace로 보이고 있다 ([댓글](https://github.com/skaengus2012/REMINDER_ANDROID/issues/1054#issuecomment-8124545659)).

## 목표
Flocon 툴에서 어떤 action이 호출되고 UiState가 어떻게 바뀌는지 trace로 확인할 수 있다.

## 범위
### 포함
- Flocon Timeline을 이용한 StateKit action, state 변화 trace

### 제외
- Flocon 데스크톱에서 action을 dispatch하는 기능 (결정 1)
- Flocon Dashboard의 현재 state 화면 (결정 12)
- Flocon Tables의 이력 표 (결정 12)

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | Flocon을 사용해 StateKit state를 시각화한다. | 본문 (Needs) |
| ~~FR-2~~ | ~~store별 현재 state와 변화 이력을 함께 보여 준다. 현재 state는 Flocon Dashboard, 이력은 Tables를 사용한다.~~ (Dropped: 결정 12로 Timeline만 사용) | 결정 1, 2 |
| FR-3 | 이력에는 action, 처리 전 state, 처리 후 state를 기록한다. | 결정 3, 댓글 |
| FR-4 | 모든 store를 자동 수집하고 state 클래스 이름으로 구분한다. | 결정 5 |
| FR-5 | state는 필드 단위로 줄바꿈하고, 목록과 map은 원소를 한 줄에 하나씩 쓴다. 그 밖의 값은 80자를 넘을 때만 들여쓴다. 필드당 200자 제한은 두지 않는다. 안전 장치로 state 하나당 100,000자를 넘으면 자르고 생략한 글자 수를 표시한다. 사용자 데이터는 마스킹하지 않는다. | 결정 7, 19, 20, 22 |
| FR-6 | sealed state는 상위 타입으로 묶고, 이력에는 실행 시점의 클래스 이름(예: `HomeUiState.Loading`)을 `reduce.trace` 로그처럼 표시한다. | 결정 11 |
| FR-7 | 툴에서 어떤 action이 호출되고 UiState가 어떻게 바뀌는지 trace로 볼 수 있다. | 댓글 |
| FR-8 | Flocon 화면은 Timeline만 사용한다. Dashboard(현재 state)와 Tables(이력)는 제거한다. | 결정 12 |
| FR-9 | action 이벤트는 tag `StateKit`, level Debug로 남기고, value는 `reduce.trace` 로그와 같은 `action: <action>, current: <처리 전 state>` 형식으로 쓴다. class 이름은 목록에서 잘리지 않도록 패키지명을 빼고 바깥 class 이름까지 쓴다(예: `HomeUiState.Success`). | 결정 13, 24 |
| FR-10 | action 이벤트의 부가 정보는 params의 `1. changed`, `2. action`(필드 포함), `3. store`, `4. occurredAt`, `5. before`, `6. after`에 담는다. 데스크톱이 키 이름순으로 정렬하므로 읽을 순서대로 번호를 붙인다. | 결정 13, 20, 22 |
| FR-11 | `occurredAt`은 실제 처리 시각을 `HH:mm:ss.SSS` 형식으로 쓴다. | 결정 14 |
| FR-12 | store 생성을 초기 state와 함께 Timeline 이벤트로 남긴다. 이벤트는 tag `StateKit`, level Debug, value `created: <store>, current: <패키지명을 뺀 초기 state class 이름>`이며 params는 `1. store`, `2. occurredAt`, `3. state`이다. | 결정 15, 17 |
| FR-13 | state를 바꾸지 않은 action을 포함해 모든 action을 기록한다. | 결정 16 |
| FR-14 | action 이벤트의 params `1. changed`에는 바뀐 필드만 처리 전 → 처리 후로 보여 준다. 최상위 필드를 비교하며, 목록 필드는 제거된 원소(`-`)와 추가된 원소(`+`)만 보여 준다. | 결정 20, 22 |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 디버그 빌드에만 적용한다. | 결정 6 |
| NFR-2 | Flocon `2.0.0`을 유지한다. | 결정 8 |
| NFR-3 | 기존 `reduce.trace` 로그는 유지한다. | 결정 9 |
| NFR-4 | `statekit/foundation`에는 Flocon을 모르는 범용 관찰 hook을 추가한다. | 결정 4 |
| NFR-5 | state 문자열 변환은 Flocon 데스크톱이 연결된 동안에만 background thread에서 실행한다. | PR #1057 (사용자 승인) |
| NFR-6 | 연결 전에는 최근 이벤트 10건을 보관했다가 연결되면 보낸다. 연결 중 대기 이벤트는 100건까지이며, 넘으면 오래된 것부터 버리고 버린 건수를 Logcat(`StateKitTrace`, warning)에 최대 1초에 한 번 남긴다. 대기 이벤트는 발생 순서대로, params 길이 합이 약 100,000자가 될 때까지(최소 1건) 보내고 기기가 지원하는 최대 주사율의 한 frame만큼 쉰다(읽지 못하면 60Hz). 생성 이벤트도 같은 대기열과 제한에 포함한다. | 결정 18, 21, 23, 25 |

## 인수 조건
- [ ] Flocon 데스크톱 앱의 Timeline에서 호출된 action과 그에 따른 UiState 변화를 확인할 수 있다.
- [ ] 각 이력에서 action, 처리 전 state, 처리 후 state를 확인할 수 있다.
- [ ] action 이벤트의 tag, level, value가 FR-9의 형식이다.
- [ ] params에 `store`, `action`, `changed`, `before`, `after`, `occurredAt`(`HH:mm:ss.SSS`, 처리 시각)이 있다.
- [ ] `changed`에는 바뀐 최상위 필드만 처리 전 → 처리 후로 보인다.
- [ ] 중첩 객체와 목록이 들여쓰기되어 보이고, `HomeUiState.Success`의 `tags`가 잘리지 않고 보인다.
- [ ] state 하나가 100,000자를 넘으면 잘리고 생략한 글자 수가 표시된다.
- [ ] store를 생성하면 FR-12 형식의 이벤트가 초기 state와 함께 보인다.
- [ ] state를 바꾸지 않은 action도 보인다.
- [ ] sealed state의 실행 시점 클래스 이름이 구분되어 보인다.
- [ ] StateKit 관련 Dashboard와 Tables가 표시되지 않는다.
- [ ] 데스크톱을 늦게 연결해도 연결 전 이벤트(생성 이벤트를 포함한 최근 10건)가 발생 순서대로 보인다.
- [ ] 보관분을 보내는 동안 발생한 이벤트는 보관분 뒤에 보이고, 연결이 끊기지 않는다.
- [ ] 태그 1,000개인 state의 변환과 `changed` 생성 시간을 측정해 수치를 보고한다.
- [ ] 데스크톱을 연결한 실제 기기에서 화면 조작이 끊기지 않는다.
- [ ] logcat의 `reduce.trace` 로그가 그대로 출력된다.
- [ ] 릴리스 빌드에는 Flocon이 포함되지 않는다.

## 영향 범위
`feature/issue1054` 브랜치(`2a6ac91c`, PR #1057 open)의 코드에서 확인한 내용이다.

### `statekit/foundation`
- `plugins/GlobalStateObserver.kt`: `onStoreCreated(initState)`와 `onActionProcessed(action, before, after, stateVersion)`를 제공한다. Flocon에 의존하지 않는다.
- `StoreConfiguration.defaultStateObservers`와 `store/StoreFactories.kt`의 `createStore`가 observer를 호출한다.
- `onStoreCreated`의 초기 state와 `stateVersion`은 현재 reporter에서 Dashboard의 최신 state를 관리하는 데 쓰인다. Dashboard를 제거해도 `onStoreCreated`는 생성 이벤트(FR-12)에 필요하다.

### `app` (`src/debug`)
| 파일 | 현재 구현 | 이번 변경의 영향 |
|------|-----------|------------------|
| `startup/init/FloconInitializer.kt` | `FloconNetwork`, `FloconDashboard`, `FloconTable` 설치 | Dashboard, Tables 설치 제거, `FloconTimeline` 설치. `FloconNetwork`는 StateKit과 무관하다 |
| `startup/init/StateKitPluginDebugBuildInitializer.kt` | `registerDashboard`와 `tablePlugin.registerItems`로 전송, 연결 상태 수집, `reduce.trace` effect 등록 | 전송부 교체 |
| `statekit/StateKitStateReporter.kt` | store별 최신 state(Dashboard용)와 연결 전 이력 100건을 보관. 연결 시 둘 다 전송. state가 바뀌지 않은 action도 이력에 기록 | 최신 state 보관과 Dashboard 전송은 불필요해짐. 생성 이벤트를 새로 남겨야 함(FR-12). 처리 시각을 `HH:mm:ss.SSS`로 변환해야 함(FR-11). 모든 action 기록(FR-13)은 현재 동작과 같음. 보관 건수를 10건으로 줄이고 나눠 보내야 함(NFR-6) |
| `statekit/StateTextFormatter.kt` | 클래스 이름 줄과 최상위 필드별 줄, 필드당 200자 | FR-5 변경: 200자 제한 제거, 100,000자 안전 상한, 중첩 들여쓰기. `changed` 생성이 필요함(FR-14) |
| `statekit/StateDisplayName.kt` | sealed state의 묶음 이름 | FR-4, FR-6에 계속 필요 |

### 테스트, 빌드, 문서
- `app/src/testDebug/.../statekit/StateKitStateReporterTest.kt`: Dashboard 동작을 검증하는 테스트가 영향을 받는다.
- `gradle/libs.versions.toml`, `app/build.gradle.kts`: `flocon-tables`(`debugImplementation`)를 `flocon-timeline`으로 바꿔야 한다.
- `docs/spec/issue1054/plan.md`와 PR #1057 설명은 Dashboard + Tables 기준이라 갱신이 필요하다.

### Store 사용처
| 위치 | State |
|------|-------|
| `feature/home/impl/.../ui/HomeScreen.kt` | `HomeUiState` (태그 목록 등 사용자 데이터 포함) |
| `core/component/usermessage-eventbus/.../ui/UserMessageAggregateHandler.kt` | `UserMessageAggregateUiState` |

## 결정 사항
| 번호 | 결정 |
|------|------|
| 1 | ~~현재 state와 변화 이력을 모두 보여 준다.~~ (결정 12로 대체) 데스크톱에서 action을 dispatch하는 기능은 넣지 않는다. |
| 2 | ~~Flocon Dashboard + Tables를 사용한다. `flocon-tables`를 추가한다.~~ (Dropped: 결정 12로 대체) |
| 3 | action, 처리 전 state, 처리 후 state를 기록한다. |
| 4 | `statekit/foundation`에 범용 관찰 hook을 추가한다. |
| 5 | 모든 store를 대상으로 하고 state 클래스 이름으로 구분한다. |
| 6 | 디버그 빌드만 적용한다. |
| 7 | 필드 단위로 줄바꿈하고 긴 값은 자른다. 사용자 데이터는 마스킹하지 않는다. |
| 8 | Flocon `2.0.0`을 유지한다. |
| 9 | 기존 `reduce.trace` 로그를 유지한다. |
| 10 | ~~긴 값은 필드당 200자에서 자른다.~~ (Dropped: 결정 19로 대체) |
| 11 | sealed state는 상위 타입(예: `HomeUiState`)으로 묶되, 이력에는 실행 시점의 클래스 이름(`current::class.qualifiedName`)도 표시한다. |
| 12 | Flocon Timeline을 유일한 화면으로 사용한다. Dashboard와 Tables는 모두 제거한다. |
| 13 | 이벤트 구성은 사용자 답변 "기본적으로 trace 로그를 따라가도록 하면 좋겠음. 가능하면 부가 정보도 나와야함"을 따른다. 작업 세션이 이를 다음과 같이 해석했다: tag `StateKit`, level Debug(로그가 Timber `d`를 사용), value는 `reduce.trace` 로그 형식, 부가 정보는 params의 `store`, `action`, `before`, `after`, `occurredAt`. |
| 14 | `occurredAt`을 params에 `HH:mm:ss.SSS` 형식으로 넣는다. |
| 15 | store 생성을 초기 state와 함께 Timeline에 남긴다. |
| 16 | state를 바꾸지 않은 action을 포함해 모든 action을 기록한다. |
| 17 | 생성 이벤트는 trace 형식을 따른다: tag `StateKit`, level Debug, value `created: <store>, current: <초기 state qualifiedName>`, params `store`, `state`, `occurredAt`. |
| 18 | 생성 이벤트는 연결 전 목록 하나에 함께 보관한다(건수 제한은 결정 21). 먼저 버려질 수 있음을 받아들인다. |
| 19 | 필드당 200자 제한을 없애고 state 하나당 100,000자의 안전 상한만 둔다. 넘으면 생략한 글자 수를 표시한다. 이유: 자르기는 `toString()` 뒤에 일어나 변환 비용을 줄이지 못하고, `HomeUiState.tags` 같은 목록 필드를 가린다. 상한을 남기는 이유는 OkHttp websocket이 전송 대기열이 16 MiB를 넘으면 연결을 닫기 때문이다. |
| 20 | 가독성을 위해 중첩 객체와 목록을 들여쓰고(원소당 한 줄), action 이벤트에 바뀐 필드만 처리 전 → 처리 후로 보여 주는 `changed`를 추가한다. |
| 21 | 사용자 답변: "연결전 내용은 10건으로 줄이고, 나눠보내기 해줘. 100건 필요없을거 같아." 연결 전 보관은 10건이며(100건 대체), 보관분은 짧은 간격을 두고 하나씩 순서대로 보낸다. 생성 이벤트를 포함한 오래된 이벤트가 버려질 수 있음을 받아들인다. |
| 22 | 가독성 개선 3가지를 적용한다: params 키에 번호를 붙이고, `changed`의 목록은 달라진 원소만 보여 주며, 80자 안에 들어오는 값은 한 줄로 쓴다. 성능을 나쁘게 하지 않아야 한다. 결정 19의 원소 비교 제외를 대체한다. |
| 23 | 원격 기기 검증(PR 댓글 8137898308)에서 재연결 뒤 새 이벤트가 최대 약 44초 늦게 보였다(에뮬레이터, 초당 100건 초과 입력). 건수가 아니라 크기 단위로 나눠 보낸다. 큰 이벤트가 전송 대기열에 쌓이지 않는 성질은 유지한다(21의 "하나씩" 대체). |
| 24 | 사용자 답변: "패키지명 빼기". 이벤트 value의 class 이름에서 패키지명을 뺀다(13, 17의 qualifiedName 대체). 전체 이름은 상세의 state 첫 줄에 남는다. |
| 25 | 원격 기기 검증(PR 댓글 8172442855)에서 태그 200개, 초당 약 35 action이면 재연결 뒤 지연이 계속 늘었다. 수정 요청(댓글 8172574325)에 따라 대기열을 제한해 오래된 것부터 버리고, 전송 간격을 기기의 최대 주사율에 맞춘다. state는 socket 데이터로도 바뀌므로 사람의 입력 속도를 기준으로 삼지 않는다. 버린 구간은 Timeline에서 비어 보이는 것을 받아들인다. |

## 미결 사항
N/A

## 충돌 및 참고
- 댓글(2026-12-27, trace 요청)과 결정 1, 2(Dashboard + Tables)가 다르다. 이후의 댓글과 2026-12-28 사용자 결정(결정 12)을 따른다. 결정 12는 이슈에는 없고 작업 세션에서 내려졌다.
- 결정 13~18은 2026-12-28 작업 세션의 사용자 답변이며 이슈에는 없다. 결정 13의 구체적인 형식은 작업 세션의 해석이다.
- 상위 이슈는 없다.
- 연결 전 보관분의 전송 크기: state 값이 모두 100,000자 상한인 이벤트 10건은 약 12 MB로 추정되어 websocket 전송 대기열 한도(16 MiB)보다 작다. 측정하지 않은 추정이다.
- `io.github.openflocon:flocon-timeline:2.0.0`은 Maven Central에 있고 유일한 버전이므로 NFR-2와 충돌하지 않는다.
- 확인된 API: `install(FloconTimeline)`, `Flocon.timelinePlugin.log(tag: String, value: String, params: Map<String, String>, level: FloconTimelineLevel)`.
- 설치된 데스크톱 앱은 `2.0.4`이다. `2.0.0` 클라이언트의 Timeline 이벤트가 표시되는지, 여러 줄의 params가 읽을 수 있게 보이는지는 확인하지 않았다. Flocon `main` 소스의 상세 화면(`DetailKeyValueList`)은 `maxLines` 없이 `Text`를 그리므로 줄바꿈과 들여쓰기가 유지될 것으로 보이지만, `2.0.4`에서는 확인이 필요하다.
- 참고 이력: `docs/spec/issue875/` (Flocon 도입), `docs/spec/issue924/` (`2.0.0` 마이그레이션).

---

## 변경 이력
| 날짜 | 변경 내용 | 출처 |
|------|-----------|------|
| 2026-12-26 | 최초 작성 | 본문 |
| 2026-12-26 | 미결 사항 1~9 결정 반영 (FR-2~5, NFR-1~4, 제외 범위 추가) | 사용자 승인 |
| 2026-12-26 | 결정 10, 11 추가 (FR-5 갱신, FR-6 추가) | 사용자 답변 |
| 2026-12-28 | trace 확인 목표 반영, Timeline 단일 화면으로 전환 (FR-2 삭제, FR-7, FR-8 추가, FR-3·FR-6 갱신). PR #1057의 승인된 동작을 NFR-5, NFR-6으로 추가. 결정 12 추가, 결정 1, 2 대체. 결정이 끝난 이전 미결 사항 본문 삭제, 새 미결 사항 1~4 추가. 영향 범위를 현재 브랜치 코드로 갱신 | 댓글 8124545659, 사용자 결정, PR #1057 |
| 2026-12-28 | 이벤트 구성, `occurredAt`, 생성 이벤트, 모든 action 기록 확정 (FR-9~13, 결정 13~16 추가). 이전 미결 사항 1~4 해결, 새 미결 사항 1~2 추가 | 사용자 답변 (FR-9, FR-10의 형식은 작업 세션의 해석) |
| 2026-12-28 | 생성 이벤트 구성과 연결 전 보관 방식 확정 (FR-12, NFR-6 갱신, 결정 17, 18 추가). 미결 사항 1~2 해결 | 사용자 답변 |
| 2026-12-28 | 필드당 200자 제한을 state당 100,000자 안전 상한으로 변경, 중첩 들여쓰기와 `changed` 추가 (FR-5, FR-10 갱신, FR-14 추가, 결정 10 대체, 결정 19, 20 추가). 미결 사항 1 추가 | 사용자 결정 |
| 2026-12-28 | 연결 전 보관을 10건으로 줄이고 나눠 보내기로 변경 (NFR-6 갱신, 결정 21 추가, 결정 18 갱신). 성능 확인 인수 조건 추가. 미결 사항 1(16 MiB) 해결 | 사용자 답변 |
| 2026-12-28 | params 키 번호, 목록의 `-`/`+` 표시, 80자 한 줄 접기 (FR-5, FR-10, FR-12, FR-14 갱신, 결정 22 추가) | 사용자 승인 |
| 2026-12-28 | 보관분 전송을 1건 단위에서 크기 단위로 변경 (NFR-6 갱신, 결정 23 추가) | 댓글 8137898308 |
| 2026-12-28 | 이벤트 value에서 패키지명 제거 (FR-9, FR-12 갱신, 결정 24 추가) | 사용자 답변 |
| 2026-12-29 | 대기열 100건 제한, 버린 건수 로그, 주사율 기반 전송 간격 (NFR-6 갱신, 결정 25 추가) | 댓글 8172442855, 8172574325 |
