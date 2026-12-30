# 요구사항 분석: [Task] Write down StateKit usage conventions for new stores (#1065)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1065
- Parent issue: #901
- Related: #1001 (PR #1011), #1043 (PR #1048, 이 작업의 base), #1038 (PR #1045), #1039 (PR #1050), #1040 (PR #1051), #1042 (PR #1046)
- Created: 2026-12-29
- Last Updated: 2026-12-29
- Analysis Baseline: 2026-12-29 (댓글 없음)

## 배경과 문제
StateKit 사용법을 적은 문서가 없다. `statekit/README.md`가 없고 `AGENTS.md`에는 StateKit 설명이 한 줄뿐이다.
#901의 A1~A3은 Home과 All이 서로 다른 규칙으로 store를 쓴 데서 나왔다(한쪽은 실패를 메시지로 보여 주고 다른 쪽은 버림, 한쪽만 확인 상태를 다시 확인함).
그 뒤 정한 규칙은 KDoc과 PR #1011, #1045, #1048, #1050, #1051, #1046의 결정 코멘트에만 있다.
Today, Timetable 화면은 아직 만들지 않아서 곧 새 store가 생기고, 많은 경우 agent가 쓴다. 그런데 읽을 곳이 없다.

## 목표
새 store를 쓰는 사람(또는 agent)이 한 곳에서 규칙을 읽을 수 있게 한다. 코드와 동작은 바꾸지 않는다.

## 범위
### 포함
- `statekit/README.md` 추가(영어)
- `AGENTS.md`에 README를 가리키는 한 줄

### 제외
- StateKit이나 기능 코드의 변경
- 내부 action을 별도 타입으로 나누기

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | 모델을 설명한다: transition, effect, suspend effect, bootstrap(`DeliveryStarted`), `Store.dispatch`와 effect가 받는 dispatcher의 차이. | Needs, #1011 |
| FR-2 | 스레드와 순서: store마다 serial dispatcher가 필요하다는 요구사항, `master`(`Dispatchers.Default`)와 `epic/issue601`(`limitedParallelism(1)`)의 현재 설정, bootstrap이 suspend effect를 기다리지 않음(#1043, 순서는 어떤 dispatcher에서도 지켜짐), 시작 전에 scope가 취소된 action은 버려짐과 그래서 Compose 목록 저장이 store를 거치지 않음(#961, #963). | Needs, #1046, #1048, #961, #963 |
| FR-3 | 실패 규칙: 실패는 `getOrThrowMessage`로 사용자 메시지가 된다. `ScheduleJobResult`는 `Failure`만 알리고, `Failure` 안의 `CancellationException`은 알리지 않는다. `Result`는 `suspendRunCatching`으로 만든다. store 밖으로 옮긴 저장은 실패를 직접 알린다. | Needs, #1050, PR #1068 리뷰 |
| FR-4 | effect의 `current`는 오래된 값일 수 있고, state를 되돌리거나 덮어쓸 때는 compare-and-set action을 쓴다(`CompareAndSetTagEditStep`, `ScheduleRestoreRequested`). | Needs, #1006, #1050 |
| FR-5 | 내부 action은 KDoc에 표시하고 UI는 보내지 않는다. | Needs, #1045, #1051 |
| FR-6 | 확인(confirmation) guard는 transition 이전 state를 본다. | Needs, #1050 |
| FR-7 | `retained{}` key 규칙. 다른 store끼리 key가 겹치지 않게 이름을 붙인다. | Needs, #1011, PR #1068 리뷰 |
| FR-8 | `statekit:test`로 테스트하는 법과 예시 테스트. 실패 경로는 오류와 되돌리는 action을 확인하고, 그 action의 transition을 따로 테스트한다. | Needs, PR #1068 리뷰 |
| FR-9 | 알려진 빈틈: `transformSource` scope의 transition은 변환된 `current`와 비교한다. | Needs |
| FR-10 | `AGENTS.md`에 README를 가리키는 한 줄을 넣는다. | Needs |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | KDoc 계약은 반복하지 않고 링크한다. | Needs |
| NFR-2 | 문서의 모든 코드 참조(클래스, 함수, 파일)를 커밋 전에 브랜치에서 grep으로 확인한다. 다른 브랜치에만 있는 것은 그 브랜치를 적는다. | 품질 |
| NFR-3 | 코드가 바뀌지 않으므로 테스트는 추가하지 않는다. 빌드에 영향이 없는지는 CI로 한 번 확인한다. | 관례 |

## 인수 조건
- [ ] `statekit/README.md`가 FR-1~FR-9를 다룬다.
- [ ] README의 코드 참조가 모두 실제로 있다(없는 브랜치는 표시).
- [ ] `AGENTS.md`의 Guidelines Index에 README 줄이 있다.
- [ ] 변경 파일이 `statekit/README.md`, `AGENTS.md`, `docs/spec/issue1065/`뿐이다.
- [ ] Draft PR의 CI가 통과한다.

## 영향 범위
| 위치 | 파일 | 관련 요구사항 |
|------|------|---------------|
| `statekit/` | `README.md` (새 파일) | FR-1~FR-9 |
| 루트 | `AGENTS.md` | FR-10 |

## 미결 질문
없음

## 충돌과 메모
- 이 브랜치는 #1043(`feature/issue1043`) 위에 있어서 bootstrap 설명은 #1043의 새 동작 기준이다. #1048이 merge되기 전에는 `master`와 다르다.
- `master`의 앱 설정은 아직 `Dispatchers.Default`(병렬)다. README는 serial dispatcher를 요구사항으로 적고, 지금 설정을 사실대로 적는다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-29 | 초안 작성 | Body, PR 결정 코멘트 |
| 2026-12-29 | FR-2, FR-3, FR-7, FR-8 보완 | PR #1068 리뷰 |
