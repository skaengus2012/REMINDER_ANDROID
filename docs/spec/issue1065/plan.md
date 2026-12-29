# 계획: [Task] Write down StateKit usage conventions for new stores (#1065)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1065
- Requirements: docs/spec/issue1065/requirements.md
- Created: 2026-12-29
- Last Updated: 2026-12-29

## 배경/목표
StateKit 규칙이 KDoc과 PR 결정 코멘트에 흩어져 있다. 새 store를 쓸 때 읽을 문서 하나를 만든다.

## 요구사항
requirements.md의 FR-1 ~ FR-10, NFR-1 ~ NFR-3을 따른다.

## 설계
상위 모델(Opus) 검토로 정했다.

1. **문서 위치**: `statekit/README.md` + `AGENTS.md` 한 줄(선택).
   - 버린 안 (b) `docs/guidelines/statekit.md`: 코드에서 멀다. StateKit 모듈을 여는 사람이 바로 보지 못한다.
   - 버린 안 (c) KDoc만 더 쓰기: KDoc은 한 클래스의 계약을 적는 곳이라, 여러 기능에 걸친 규칙(실패 메시지, CAS action, 저장을 store 밖에서 하는 이유)을 담을 수 없다.
2. **내용 원칙**: 영어, 짧게. KDoc에 있는 계약은 링크만 하고 다시 쓰지 않는다. 규칙마다 실제 코드 예시를 가리킨다. 이 브랜치에 없는 코드는 있는 브랜치(`epic/issue601`, `feature/issue963`)를 적는다.
3. **순서**: 모델 → 스레드와 순서 → 실패 → 오래된 `current`와 CAS → 내부 action → 확인 guard → `retained{}` → 테스트 → 알려진 빈틈.
4. **dispatcher 설명**: serial dispatcher를 요구사항으로 적는다. `master`는 `Dispatchers.Default`, `epic/issue601`은 `limitedParallelism(1)`이라고 적되, #1046의 factory API 이름은 적지 않는다(아직 merge 전이고 바뀔 수 있음).

## Tasks
### Task 1
`statekit/README.md`를 쓴다.
- **Verify**: 문서의 코드 참조를 모두 `git grep`으로 확인한다(이 브랜치, 또는 적힌 브랜치).

### Task 2
`AGENTS.md`의 Guidelines Index에 README 줄을 넣는다.
- **Verify**: 링크 경로가 맞다.

### Task 3
최종 검증. `git diff --stat origin/feature/issue1043`에서 변경 파일이 문서뿐인지 확인한다. Draft PR의 base를 잠깐 `master`로 바꿔 CI를 한 번 돌리고 되돌린다.

## Verification
testStrategy: none (문서만)

- 선택 이유: 코드가 바뀌지 않는다. 테스트를 추가하지 않는다.
- 빌드 영향은 GitHub CI로 한 번 확인한다.

## 위험
- 문서가 코드와 어긋날 수 있다. 계약은 KDoc을 링크해서 한 곳에만 두고, README는 규칙과 예시 위치만 적는다.
- #1048, #1046이 merge되기 전에는 문서의 일부(bootstrap 동작, dispatcher)가 `master` 코드보다 앞서 있다. PR 본문에 적는다.

## 미결 사항
없음

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-29 | 최초 작성 | requirements.md, senior review 결정 |
