# 요구사항 분석: Preserve related data and use delete-insert on schedule completion (#745)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/745
- Parent issue: #601
- Labels: Feature
- Created: 2026-03-07
- Last Updated: 2026-12-09
- Analysis Baseline: 2026-12-07T02:53:53Z

> **우선순위**: 2026-12-08 사용자 결정으로 범위가 바뀌었다. 이 결정은 이슈 본문과 이전 결정보다 우선한다. 이슈 본문은 수정하지 않았으므로 본문의 delete-and-insert, backlog 이전, fade 애니메이션 항목은 이 문서와 다르다.

## 배경과 문제
- 반복이 없는 schedule을 완료 처리하면 row를 제자리에서 update하므로 RecyclerView가 이동(move) 애니메이션을 재생한다. 원하는 동작은 삭제 후 삽입과 같은 fade out/in 애니메이션이다.
- 반복 schedule을 완료 처리하면 삽입되는 복사본에 tag가 없고, `isComplete`에 목표 값이 아닌 현재 값이 들어간다.

## 목표
- 반복 schedule의 완료 처리로 새로 생기는 복사본이 원본의 tag와 올바른 완료 상태를 갖게 한다.

## 범위
### 포함
- 반복 schedule 복사본의 `isComplete` 값 수정
- 반복 schedule 복사본에 원본의 tag 연결
- 완료 처리의 데이터 변경을 단일 transaction으로 처리하고, 해당 로직을 `core/local`의 transaction으로 이동
- ~~`core/local`에 Robolectric 기반 JVM DAO test 추가 (local 실행)~~ (Dropped: PR #978 리뷰. 프로젝트에서 Room test 방식을 아직 정하지 않았고 `core/local`은 coverage 대상 모듈이 아님)

### 제외
- 반복 없는 schedule의 delete-and-insert 전환. 지금은 제자리 update를 유지한다(DB 관점에서 id는 schedule의 식별자다).
- fade out/in 애니메이션. Compose migration 때 item key를 id + `isComplete`로 두어 처리한다. 이번에는 UI/목록을 변경하지 않는다.
- 반복 정보의 복사 (정책)
- 반복 schedule 원본의 변경 (OQ-5)
- backlog의 복사와 이전
- `ScheduleCompletionWorker`, `UpdateAllScheduleQuery.Completes`, `ScheduleCompletionBacklogRepository` 변경
- CI 설정 변경(`core/local`에 jacoco plugin을 적용하지 않는다)
- check 표시 깜빡임. 기존 read 측 구조의 문제이며 다루지 않는다.

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | ~~반복 없는 schedule의 완료 처리는 제자리 update 대신 delete-and-insert로 수행한다.~~ (Dropped: 제자리 update 유지, FR-9) | Body (Needs) |
| FR-2 | ~~반복 없는 schedule의 완료 처리는 삭제 후 삽입과 같은 fade out/in 애니메이션으로 보여야 한다.~~ (Dropped: Compose migration 때 처리) | Body (Problem) |
| FR-3 | 완료 처리로 새로 삽입되는 schedule(반복 schedule의 복사본)에 원본의 tag를 연결한다. | Body (Needs), 사용자 결정 |
| FR-4 | 새로 삽입되는 schedule에 반복 정보는 복사하지 않는다. | Body (Needs) |
| FR-5 | ~~반복 없는 schedule의 대기 중인 completion backlog와 deletion backlog를 새 id로 이전한다.~~ (Dropped: id가 바뀌지 않음) | Body (Needs) |
| FR-6 | 반복 schedule의 복사본은 목표 `isComplete` 값으로 삽입한다. | Body (Needs) |
| FR-7 | ~~처리한 completion backlog는 완료 처리와 같은 transaction에서 삭제한다.~~ (Dropped: OQ-1 결정 번복) | 사용자 결정 (OQ-1) |
| FR-8 | 완료 상태가 바뀌거나 새로 삽입되는 schedule의 `visiblePriority`는 현재 규칙(목표 그룹의 맨 뒤, 기존 상대 순서)을 유지한다. | 사용자 결정 (OQ-2) |
| FR-9 | 반복 없는 schedule의 완료 처리는 id를 유지한 채 제자리 update한다. | 사용자 결정 (2026-12-08) |
| FR-10 | 반복 schedule의 원본은 변경하지 않으며, backlog는 복사본에 복사하지 않는다. | 사용자 결정 (2026-12-08) |

## 비기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| NFR-1 | 완료 처리의 schedule 변경, 삽입, tag 연결은 단일 transaction에서 실행한다. | Body (Needs), 사용자 결정 |
| NFR-2 | ~~완료 처리 transaction은 `core/local`의 JVM test(Robolectric)로 검증한다. test는 local에서만 실행한다.~~ (Dropped: PR #978 리뷰로 `core/local` test 제거. 개발 중에만 이 test로 확인) | 사용자 결정 (OQ-6, 2026-12-08) |

## 완료 조건
- [ ] 반복 없는 schedule의 완료 상태를 바꾸면 같은 id의 row가 목표 `isComplete` 값을 갖는다.
- [ ] 반복 schedule의 복사본이 목표 `isComplete` 값을 갖는다.
- [ ] 반복 schedule의 복사본이 원본과 같은 tag를 갖는다.
- [ ] 반복 schedule의 복사본에는 `repeatType`, `repeatInterval`, `repeat_detail`이 없다.
- [ ] 반복 schedule의 원본과 backlog는 변하지 않는다.
- [ ] 중간 단계가 실패하면 완료 처리의 데이터 변경 전체가 rollback된다.
- [ ] 변경되거나 삽입된 schedule은 목표 그룹의 맨 뒤에 기존 상대 순서대로 배치된다.

## 영향 범위
코드에서 확인한 내용이다.

- `core/local` `ScheduleDAO.updateByCompletes`: 완료 처리의 현재 구현. 반복 없는 것은 `update`, 반복은 `isComplete`가 현재 값인 복사본 `insert`.
- `schedule`을 참조하는 table: `schedule_tag_list`, `repeat_detail`, `schedule_completion_backlog`, `schedule_deletion_backlog`. 복사본에 연결할 대상은 `schedule_tag_list`뿐이다. `link`는 `schedule`의 column이고 `link_metadata`는 link 문자열이 key이다.
- `core/data-impl` `LocalScheduleRepository.updateAll(UpdateAllScheduleQuery.Completes)`: DAO 호출 지점.
- `core/component/schedule` `ScheduleCompletionWorker`: 완료 처리 후 처리한 backlog를 별도 호출로 삭제한다. 이 순서는 유지한다.
- `core/component/schedulelist`: 이번 범위에서 변경하지 않는다.
- `core/local`에는 test source set이 없다.

## 결정 사항
모두 사용자 결정이며, 남은 미결 사항은 없다.

| ID | 질문 | 결정 |
|----|------|------|
| OQ-1 | 처리한 completion backlog의 삭제도 같은 transaction에 넣을 것인가? | (b) 현재 구조를 유지한다. worker는 `updateAll` 후 별도로 삭제한다(2026-12-08 번복, 이전 결정 (a)). 그 사이에 worker가 취소되거나 실패해 다시 실행되면 반복 schedule의 복사본이 중복 삽입될 수 있는 위험은 남는다. |
| OQ-2 | 새로 삽입되는 schedule의 `visiblePriority`는? | (a) 현재 규칙을 유지한다. |
| OQ-3 | ~~이전 id에 묶인 화면 상태(편집, 선택)는?~~ | (Dropped: id가 바뀌지 않음) |
| OQ-4 | ~~교체와 동시에 들어온 이전 id 대상 요청은?~~ | (Dropped: id가 바뀌지 않음) |
| OQ-5 | 반복 schedule 원본은 그대로 두는가? | (a) 원본을 유지한다. 범위에서 제외한다. |
| OQ-6 | 검증 방법은? | (b) Robolectric 기반 JVM DAO test를 추가한다(새 test dependency). CI는 변경하지 않고 local에서만 실행한다. → 2026-12-09 PR #978 리뷰로 번복: 개발 중 확인 후 test와 Robolectric 환경을 제거한다. |

## 충돌 및 참고
- 이슈에 comment는 없다. 본문의 delete-and-insert, backlog 이전, fade 애니메이션은 2026-12-08 사용자 결정과 충돌하며, 사용자 결정을 따른다.
- 부모 이슈 #601("Make all scheduleList")의 본문은 `#821` checklist뿐이며, 이 이슈에 대한 추가 요구사항은 없다.

---

## Change History
| 날짜 | 변경 | 출처 |
|------|------|------|
| 2026-12-07 | 최초 작성 | Body |
| 2026-12-07 | OQ-1 ~ OQ-6 결정 반영 (FR-7, FR-8, NFR-2, 범위, 완료 조건 추가, 미결 사항을 결정 사항으로 이동) | 사용자 결정 |
| 2026-12-08 | 범위 변경: 제자리 update 유지(FR-1, FR-5 제외, FR-9 추가), fade 애니메이션 제외(FR-2), OQ-1 번복(FR-7 제외), FR-10 추가, OQ-3/OQ-4 제외, CI 미변경, check 표시 깜빡임 미처리. 이슈 본문과 이전 결정보다 우선 | 사용자 결정 (Gate 2) |
| 2026-12-09 | Robolectric test 범위 제외, NFR-2 Dropped, OQ-6 번복 | PR #978 리뷰 |
