# Requirements Analysis: [Bug] Tag editing gets stuck in Processing when a tag operation fails (#1006)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1006
- Parent issue: None
- Labels: bug
- Created: 2026-12-17
- Last Updated: 2026-12-28
- Analysis Baseline: 2026-12-17T02:34:44Z

## Background and Problem
Home 화면에서 태그 작업이 실패하면 `tagEditState`가 `Processing`에 머물고 태그 편집이 동작하지 않는다. #901(finding A1)에서 분리된 이슈이며, `master`와 `epic/issue601`의 코드가 동일하다. 코드 읽기로 발견했으며 기기에서 재현하지는 않았다.

영향받는 작업:

| 작업 | 실패하는 호출 |
|---|---|
| 이름 변경, 병합 | `TagRepository.save` |
| 이름 변경/삭제 다이얼로그 열기 | `TagRepository.getUsageCount` |
| 삭제 | `TagRepository.delete` |

원인:
- `GetTagEditTaskTransitionFlowUseCase`가 `Processing` 전이를 먼저 emit하고, 실패 시에는 실패한 `Result`만 emit한다.
- `HomeReduce.mapOrThrowCompareAndSetTagEditState`가 그 결과에서 throw하며 상태를 복원하지 않는다.
- `TagEditStateHandler`는 `Processing`에 UI를 보여주지 않아 취소할 수 없고, `startEditing`은 `None`에서만 동작한다.
- `StateSynced`가 `tagEditState`를 유지하므로 Home store가 살아있는 동안 상태가 유지된다.

실패하는 이름 변경의 알려진 트리거 하나는 #1003에 기술되어 있다.

## Goals
태그 작업이 실패해도 시작 시점의 상태로 되돌아가 태그 편집을 다시 사용할 수 있게 하고, 실패는 계속 사용자에게 알린다.

## Scope
### In Scope
- 실패한 태그 작업(`save`, `getUsageCount`, `delete`)의 상태 복원
- 복원 전이와 실패 `Result`의 emit 순서
- 롤백 테스트 추가
- 삭제 바텀시트를 애니메이션과 함께 닫은 뒤 삭제를 실행하는 것
- `Processing` 동안 지연 표시되는 loading

### Out of Scope
- #1002 (#1004에서 처리), #1003 (이슈에서 별개로 명시된 관련 이슈), #901의 다른 finding

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | 태그 작업이 실패하면 작업을 시작했던 상태로 `tagEditState`를 복원하여 태그 편집을 다시 사용할 수 있어야 한다. | Body (Needs) |
| FR-2 | 실패는 복원 후에도 사용자에게 계속 보고되어야 한다. | Body (Needs) |
| FR-3 | 롤백 전이(`next` -> `current`)는 실패 결과보다 먼저 emit되어야 한다. `ProcessTagEditTaskUseCase`가 실패 결과에서 throw하므로 그 뒤에 emit된 것은 적용되지 않는다. | Body (Needs) |
| FR-4 | 위 복원은 `TagRepository.save`(이름 변경, 병합), `TagRepository.getUsageCount`(이름 변경/삭제 다이얼로그 열기), `TagRepository.delete`(삭제) 실패 모두에 적용되어야 한다. | Body (Affected operations) |
| FR-5 | 삭제가 실패하면 삭제 바텀시트가 다시 나와야 하고 실패를 보고해야 한다. 아주 빨리 실패해도 시트가 숨겨진 채로 남지 않아야 한다. | User |
| FR-6 | 삭제 바텀시트는 애니메이션과 함께 닫힌 뒤 삭제를 실행해야 한다. | User |
| FR-7 | `Processing` 상태가 길어지면 loading을 보여야 한다. 짧게 끝나는 작업에는 보이지 않아야 한다(`DelayedContent`). | User |
| FR-8 | (Dropped 2026-12-27) `Processing` 동안 터치와 뒤로 가기를 차단한다. 차단이 없어도 데이터와 상태에 문제가 없어 폐기했다. | PR #1012 review |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | 롤백을 검증하는 테스트가 있어야 한다. 기존 `HomeReduceKtTest`의 실패 테스트는 `UserMessageException` trace만 검증한다. | Body (Needs) |

## Acceptance Criteria
- [ ] `save`/`getUsageCount`/`delete` 각각이 실패한 뒤 `tagEditState`가 작업 시작 시점의 상태로 돌아오고 태그 편집을 계속할 수 있다.
- [ ] 삭제가 실패하면 삭제 바텀시트가 다시 나온다.
- [ ] 삭제를 확정하면 바텀시트가 닫힌 뒤 삭제가 실행된다.
- [ ] 처리가 지연될 때만 loading이 보인다.
- (Dropped, FR-8) 처리 중에는 아래 화면을 조작할 수 없다.
- [ ] 각 실패에서 사용자에게 실패가 여전히 보고된다.
- [ ] 롤백 전이가 실패 결과보다 먼저 emit됨이 테스트로 검증된다.
- [ ] 롤백 상태를 단언하는 테스트가 추가되어 회귀 시 실패한다.

## Impact
코드에서 확인된 관련 파일:
- `core/component/tag/src/main/kotlin/com/nlab/reminder/core/component/tag/edit/GetTagEditTaskTransitionFlowUseCase.kt` (테스트: `GetTagEditTaskTransitionFlowUseCaseTest.kt`)
- `core/component/tag/src/main/kotlin/com/nlab/reminder/core/component/tag/edit/ui/compose/TagEditStateHandler.kt`
- `core/component/tag/src/main/kotlin/com/nlab/reminder/core/component/tag/edit/ui/compose/TagDeleteBottomSheet.kt`
- `feature/home/impl/src/main/kotlin/com/nlab/reminder/feature/home/impl/HomeReduce.kt` (테스트: `HomeReduceKtTest.kt`, `HomeTestGenerator.kt`)
- `feature/home/impl/src/main/kotlin/com/nlab/reminder/feature/home/impl/HomeEnvironment.kt`
- `feature/home/impl/src/main/kotlin/com/nlab/reminder/feature/home/impl/ui/HomeScreen.kt`

## Open Questions
없음. 아래는 Gate 1에서 사용자가 수용한 결정이다.

- 수정 위치: 롤백 전이는 `GetTagEditTaskTransitionFlowUseCase`에서 emit한다.
- 실패 보고: 현행 `UserMessageException` 경로를 유지하며 문구는 바꾸지 않는다.
- 복원 대상: 작업의 `current` 상태로 복원한다. 복원된 상태는 `revision`만 다르다(2026-12-27 변경).
- 코루틴 취소(`CancellationException`) 처리는 이번 범위에서 제외한다.
- 기기 검증은 인수 조건에 포함하지 않는다.
- #1003은 이번 범위에서 제외한다.

## Conflicts and Notes
댓글이 없어 충돌은 없다. 본문의 "Needs"를 요구사항 원천으로 사용했고, 원인 서술은 코드 읽기 기반이며 기기에서 재현되지 않았다.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-17 | Initial draft | Body |
| 2026-12-18 | Resolved Open Questions | User (Gate 1) |
| 2026-12-18 | Added FR-5 (delete bottom sheet after failed delete) to scope | User |
| 2026-12-21 | Added FR-6 (animate the delete sheet out on success) | PR #1012 review |
| 2026-12-26 | Delete closes the sheet first and resets to None on failure (replaces FR-5, FR-6); added FR-7 (delayed loading) | User |
| 2026-12-26 | A failed delete shows the sheet again instead of resetting to None (FR-1, FR-3, FR-5) | PR #1012 review |
| 2026-12-27 | Added FR-8 (block input during Processing) | PR #1012 review |
| 2026-12-27 | Dropped FR-8 (input blocking during Processing) | PR #1012 review |
| 2026-12-27 | Deliver the rollback and the failure as one result (FR-3) | PR #1012 review |
| 2026-12-27 | Emit the rollback as a state change before the failure again (FR-3) | PR #1012 review |
| 2026-12-27 | Every restored state has a new `revision`, not only the delete | PR #1012 review |
| 2026-12-28 | Corrected what throws the failure to `ProcessTagEditTaskUseCase` (FR-3) | PR #1012 review |
