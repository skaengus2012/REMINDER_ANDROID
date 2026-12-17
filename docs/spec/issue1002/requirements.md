# 요구사항 분석: [Bug] Tag merge dialog never opens when renaming a tag to an existing name (#1002)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1002
- 상위 이슈: 없음
- Labels: bug
- Created: 2026-12-16
- Last Updated: 2026-12-17
- 분석 기준 시점: 2026-12-16T15:55:47Z

## 배경과 문제
태그 이름을 다른 태그의 이름으로 바꾸면 merge dialog가 열려야 하지만 아무 일도 일어나지 않는다. rename dialog는 열린 채로 남고 OK를 눌러도 효과가 없다. 실기기에서 재현되었다. 이슈에 따르면 `master` (`804d432d`)와 `epic/issue601` (`b904d2fd`)에 같은 코드가 있다.

재현 절차:
1. Home에서 태그를 길게 누르고 rename을 선택한다.
2. 이미 존재하는 다른 태그의 이름을 입력한다.
3. OK를 누른다.

원인 (이슈 기준): 중복된 이름이면 `TagEditStateMachine.tryUpdateName`이 `TagEditTask(TagEditState.Merge(...))`를 반환한다. 이 factory는 `current`와 `next`를 모두 전달받은 state로 설정하므로, `GetTagEditTaskTransitionFlowUseCase`는 `current == next`로 판단해 transition을 emit하지 않는다. task가 출발한 `Rename` state가 사라진다.

이름이 태그 자신의 이름일 때 `TagEditState.None`을 반환하는 분기도 형태가 같다. 따라서 코드상으로는 그 경우에도 dialog가 닫히지 않는다 (실기기에서 재현하지 않음).

`TagEditStateMachineTest`는 `next`와 `processAndGet`의 결과만 검증하고 `current`는 검증하지 않아 통과한다.

#998을 검증하던 중 발견했다. 관련: #901, #601.

## 목표
태그 rename을 확인하면 기대한 다음 단계(다른 태그의 이름이면 merge dialog, 태그 자신의 이름이거나 빈 이름이면 rename dialog 닫힘)로 이어지고, transition이 다시 유실되면 테스트가 실패한다.

## 범위
### 범위 내
- 태그 이름을 다른 태그의 이름으로 바꾸는 경우.
- 태그 자신의 이름으로 rename을 확인하는 경우.
- 빈 이름(공백만 있는 이름)으로 rename을 확인하는 경우.
- 중복 검사 시 입력 trim: 앞이나 뒤에 공백이 있는, 사용 중인 다른 태그의 이름 또는 태그 자신의 이름.
- 위 경우들에서 `tryUpdateName`이 반환하는 task.
- `current`, `next`에 대한 테스트.
- `master`에 대한 수정. 이후 merge를 통해 `epic/issue601`에 반영된다.

### 범위 외
- 사용되지 않는 태그(어떤 schedule도 사용하지 않는 태그)의 이름으로 바꾸는 경우. `epic/issue601`을 대상으로 하는 #1003에서 처리한다 (충돌 및 참고 사항 참조).
- 이 이슈를 위한 `epic/issue601`의 별도 수정.
- 그 밖의 태그 편집 관련 발견 사항. 이슈는 이를 #901로 안내한다.

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | 태그 이름을 다른 태그의 이름으로 바꾸면 merge dialog가 열린다. | 본문 (Needs) |
| FR-2 | 태그 자신의 이름으로 rename을 확인하면 rename dialog가 닫힌다. | 본문 (Needs) |
| FR-3 | `tryUpdateName`은 `Rename` state를 `current`로 유지하고 `Merge` / `None`을 `next`에 담는다. | 본문 (Needs) |
| FR-4 | 빈 이름(공백만 있는 이름)으로 rename을 확인하면 태그 이름을 바꾸지 않고 rename dialog가 닫힌다 (`current`는 `Rename`, `next`는 `None`). | 사용자 결정 (2026-12-17) |
| FR-5 | `tryUpdateName`의 중복 검사는 trim한 입력을 비교한다. 앞이나 뒤에 공백이 있는 다른 사용 중인 태그의 이름이면 merge dialog가 열리고, 앞이나 뒤에 공백이 있는 태그 자신의 이름이면 rename dialog가 닫힌다. | 사용자 결정 (2026-12-17) |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 테스트는 빈 이름과 앞뒤 공백 경우를 포함해 `current`와 `next`를 모두 검증한다. | 본문 (Needs); 사용자 결정 (2026-12-17) |
| NFR-2 | 이 결함이 다시 조용히 통과하지 않도록, 테스트는 빈 이름과 앞뒤 공백 경우를 포함해 emit되는 transition을 다룬다. state machine test의 `current`·`next` 검증과 `GetTagEditTaskTransitionFlowUseCaseTest`의 조합으로 충족하며, state machine test에서 use case를 실행하지 않는다. | 본문 (Needs); 사용자 결정 (2026-12-17) |

## 인수 조건
- [ ] Home에서 schedule이 사용하는 다른 태그의 이름으로 rename을 확인하면 merge dialog가 표시된다.
- [ ] Home에서 태그 자신의 이름으로 rename을 확인하면 rename dialog가 닫힌다.
- [ ] Home에서 빈 이름(공백만 있는 이름)으로 rename을 확인하면 rename dialog가 닫히고 태그 이름은 바뀌지 않는다.
- [ ] Home에서 앞이나 뒤에 공백이 있는, 사용 중인 다른 태그의 이름으로 rename을 확인하면 merge dialog가 표시된다.
- [ ] Home에서 앞이나 뒤에 공백이 있는 태그 자신의 이름으로 rename을 확인하면 rename dialog가 닫힌다.
- [ ] 위의 모든 경우에 `tryUpdateName`이 반환하는 task는 `current`가 `Rename` state이고, `next`가 `Merge` (다른 태그의 이름) 또는 `None` (자신의 이름, 빈 이름)이다.
- [ ] 테스트는 앞뒤 공백의 두 경우를 포함해 위의 모든 경우에 대해 `current`, `next`를 검증한다. emit 규칙은 `GetTagEditTaskTransitionFlowUseCaseTest`가 검증한다.

## 영향 범위
코드에서 확인한 내용:
- `core/component/tag` (`com.nlab.reminder.core.component.tag.edit`)
  - `TagEditStateMachine.tryUpdateName`: 빈 이름, 자신의 이름, 중복 이름 분기가 인자 하나짜리 `TagEditTask` factory를 사용한다.
  - `TagEditTask.kt`, `GetTagEditTaskTransitionFlowUseCase.kt`: 원인에서 설명한 동작을 정의한다.
  - `TagEditStateMachineTest`: 빈 이름, 자신의 이름, 중복 이름 테스트가 `next`와 `processAndGet`만 검증한다.
- `feature/home/impl`
  - `HomeReduce`: `TagRenameConfirmClicked`에서 `current.tags`를 `tryUpdateName`에 전달하고, emit되는 각 transition을 그 `previous` state에 대한 compare-and-set으로 적용한다.
  - `HomeReduceKtTest`: rename 확인 테스트가 task와 transition flow를 모두 mock하므로 이 결함을 실행하지 않는다.
  - `StateSyncFlow`: `tags`는 `GetTagQuery.OnlyUsed`에서 온다.

## 미결 사항
없음

## 충돌 및 참고 사항
- 이슈에 comment가 없으므로 출처 간 충돌은 없다.
- **빈 이름**: 이슈 본문은 이 경우를 언급하지 않는다. 사용자 결정(2026-12-17)으로 추가했다. 코드상으로는 자신의 이름 분기와 형태가 같다 (실기기에서 재현하지 않음).
- **앞뒤 공백**: 이슈 본문은 이 경우를 언급하지 않는다. 처음에는 범위 외로 결정했다가 사용자 결정(2026-12-17)으로 범위 내로 옮겼다. 코드상으로는 중복 검사가 trim하지 않은 입력을 비교하는 반면 repository는 저장 전에 trim한다 (실기기에서 재현하지 않음).
- **FR-1과 사용되지 않는 태그**: 이 이슈에서 "다른 태그"는 사용되지 않는 태그를 포함하지 않는다. Home은 schedule이 사용하는 태그(`GetTagQuery.OnlyUsed`)와만 비교하고 `tag.name`에는 unique index가 있으므로, 코드상으로는 사용되지 않는 태그의 이름으로 바꾸면 저장에 실패한다.
- **사용되지 않는 태그 이슈(#1003)의 배경**, `origin/epic/issue601` (`b904d2fd`)의 코드를 읽어 확인했으며 실기기에서 재현하지 않았다:
  - All 화면은 schedule의 태그를 편집한다 (`AllScreen` -> `AllReduce` -> `EditScheduleListResourceUseCase`).
  - schedule에서 태그를 제거해도 태그 row는 남는다.
  - `DeleteUnusedTagsTransaction`은 호출되지 않는다. `master`에서도 마찬가지다. `master`에는 WorkManager가 없고, epic의 worker들은 태그를 삭제하지 않는다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-17 | 최초 작성 | 본문 |
| 2026-12-17 | FR-4(빈 이름)를 추가하고 NFR-1, NFR-2, 인수 조건을 확장했다. 모든 미결 사항을 해결했다: 빈 이름은 범위 내, 사용되지 않는 태그의 이름으로 바꾸는 경우는 범위 외(`epic/issue601`을 대상으로 하는 별도 이슈), 앞뒤 공백은 범위 외, 수정 대상은 `master`만 | 사용자 결정 |
| 2026-12-17 | 앞뒤 공백을 범위 외에서 범위 내로 옮겼다: FR-5를 추가하고 NFR-1, NFR-2, 인수 조건을 확장했다. 사용되지 않는 태그 이슈를 #1003으로 기록했다 | 사용자 결정 |
| 2026-12-17 | 문서를 한국어로 옮겼다 (내용, 범위, ID 번호는 변경 없음) | 사용자 결정 |
| 2026-12-17 | NFR-2의 충족 방식과 인수 조건을 바꿨다: state machine test에서 use case 검증을 제거했다 | PR #1004 리뷰 / 사용자 결정 |
