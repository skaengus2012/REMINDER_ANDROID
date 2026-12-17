# 요구사항 분석: [Task] Replace custom @Previews with Compose built-in multipreview annotations (#999)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/999
- Parent issue: 없음
- Labels: Refactor, Compose
- Created: 2026-12-15
- Last Updated: 2026-12-17
- Analysis Baseline: 2026-12-15T21:46:21Z

## 배경과 문제
- 프로젝트의 모든 `@Composable` preview가 커스텀 annotation `@Previews` 하나를 사용한다. 이 annotation은 360x640dp 휴대폰 화면의 light/dark만 렌더링한다.
- 화면(`HomeScreen`, `AllScreen`)도 작은 component와 같은 annotation을 써서, 다른 화면 크기(가로, foldable, tablet)의 layout을 확인할 수 없다.
- `@Previews`라는 이름으로는 무엇(theme, device)이 달라지는지 알 수 없다.
- Compose에 동등한 built-in multipreview(`@PreviewLightDark`, `@PreviewScreenSizes`)가 있으므로 커스텀 wrapper는 대체로 필요 없다.

## 목표
component preview와 화면 preview의 관심사를 두 프로젝트 multipreview annotation(`ComponentPreviews`, `DevicePreviews`)으로 나누고, 커스텀 `@Previews`를 없앤다.

이슈 본문은 Compose built-in annotation으로 바로 교체하는 방향이지만, 사용자 결정에 따라 프로젝트 annotation을 두는 방향으로 바뀌었다(아래 "충돌과 메모").

## 범위
### 포함
- `:core:androidx:compose:ui-tooling-preview` 모듈을 유지하고 `ComponentPreviews`, `DevicePreviews`를 정의
- 모든 component preview의 `@Previews`를 `@ComponentPreviews`로 교체
- 화면 preview(`HomeContentsPreview`, `AllScreenPreview`)의 `@Previews`를 `@DevicePreviews`로 교체
- 기존 `Box(Modifier.background(...))` wrapper 유지
- 커스텀 `@Previews` annotation 삭제
- `AGENTS.md`의 모듈 설명 중 틀리게 되는 문구 수정

### 제외
- 프로젝트 guideline에 사용 규칙 문서화 (이슈 Needs에 있으나 사용자 결정으로 불필요)
- wrapper가 없는 preview에 `Box(Modifier.background(...))` wrapper 추가
- GitHub 이슈 제목/본문 수정

## 기능 요구사항
| ID | 요구사항 | 출처 |
|----|----------|------|
| FR-1 | `HomeContentsPreview`, `AllScreenPreview`를 제외한 모든 `@Previews` 사용처(component preview 20개)를 `@ComponentPreviews`로 교체한다. | Body (Needs), 사용자 결정 |
| FR-2 | 화면 preview `HomeContentsPreview`, `AllScreenPreview`의 `@Previews`를 `@DevicePreviews`로 교체한다. | Body (Needs), 사용자 결정 |
| FR-3 | 기존 `Box(Modifier.background(...))` wrapper는 그대로 둔다. 새 wrapper는 추가하지 않는다. | Body (Needs), 사용자 결정 |
| FR-4 | 커스텀 `@Previews` annotation을 삭제하고 참조를 남기지 않는다. | Body (Needs), 사용자 결정 |
| ~~FR-5~~ | (Dropped: 사용자가 guideline 문서화는 불필요하다고 결정) | Body (Needs) |
| FR-6 | `:core:androidx:compose:ui-tooling-preview`에 `ComponentPreviews` multipreview annotation을 정의한다. light(`UI_MODE_NIGHT_NO`)와 dark(`UI_MODE_NIGHT_YES`) 두 `@Preview`로 구성하고, `showBackground = true`를 지정하며, `device`는 지정하지 않는다. | 사용자 결정 |
| FR-7 | 같은 모듈에 `DevicePreviews` multipreview annotation을 정의한다. built-in `@PreviewScreenSizes`에 phone dark `@Preview`(`UI_MODE_NIGHT_YES`, `showSystemUi = true`) 1개를 더해 구성한다. | 사용자 결정 |
| FR-8 | `:core:androidx:compose:ui-tooling-preview` 모듈을 삭제하지 않고 유지한다. | 사용자 결정 |
| FR-9 | `AGENTS.md` module tree의 `ui-tooling-preview/` 설명(`Shared @Previews annotation`)은 삭제되는 이름을 가리키게 되므로 새 annotation에 맞게 고친다. | 사용자 결정 (기존 문구가 틀리게 되면 수정) |

## 비기능 요구사항
N/A (이슈와 사용자 결정에 명시된 항목 없음)

## 인수 조건
- [ ] `ui-tooling-preview` 모듈이 남아 있고 `ComponentPreviews`, `DevicePreviews`가 정의되어 있다 (FR-6, FR-7, FR-8).
- [ ] `ComponentPreviews`는 light/dark 두 preview이고 `showBackground = true`이며 `device` 지정이 없다 (FR-6).
- [ ] `DevicePreviews`는 `@PreviewScreenSizes`와 phone dark preview(`showSystemUi = true`)로 구성된다 (FR-7).
- [ ] component preview 20개가 `@ComponentPreviews`를, 화면 preview 2개가 `@DevicePreviews`를 사용한다 (FR-1, FR-2).
- [ ] 기존 background wrapper가 그대로이고 새 wrapper는 없다 (FR-3).
- [ ] `@Previews` 선언과 참조(import 포함)가 코드에 남아 있지 않다 (FR-4).
- [ ] `AGENTS.md`에 `@Previews` 설명이 남아 있지 않다 (FR-9).

## 영향 범위
`feature/issue999`(`dd2c0f13`)의 코드에서 확인한 내용이다.

### `@Previews` 사용처: 7개 모듈, preview 함수 22개
| 모듈 | 파일: preview 함수 | 자체 배경 |
|------|--------------------|-----------|
| `feature:all:impl` | `AllScreen`: `AllScreenPreview` | wrapper 없음 (`AllScreen`이 `bg2`를 직접 그림) |
| `feature:home:impl` | `HomeScreen`: `HomeContentsPreview`, `NewPlanButtonPreview`, `NewPlanButtonRtlPreview` | 있음 |
| `core:designsystem` | `PlaneatBottomSheet`: `NoneTitlePreview`, `TextTitlePreview`, `OnlyButtonsPreview` | 있음 (`modifier.background`) |
| `core:designsystem` | `PlaneatDropdownMenu`: `PlaneatDropdownTrailingMenuItemPreview` | 있음 |
| `core:designsystem` | `PlaneatButton`, `PlaneatIconButton`, `BasePlaneatBottomSheet`, `PlaneatDialog`의 preview 각 1개 | 없음 |
| `core:component:tag` | `TagCard`: `TagCardPreview` | 있음 |
| `core:component:tag` | `TagEditIntroDialogPreview`, `TagMergeDialogPreview`, `TagRenameDialogPreview`, `TagDialogButtonsPreviews` | 없음 |
| `core:component:toolbar` | `CompleteButtonPreviews`, `TitlePreviews` | 있음 |
| `core:component:blurlayer` | `HeadBlurPreview` | 있음 |
| `core:component:schedulelist` | `ScheduleListToolbarPreview`, `ScheduleListToolbarWithTitlePreview` | 있음 |

- 배경이 있는 preview는 13개, 배경 wrapper가 없는 preview는 9개다.
- `HomeScreen.kt`에서 화면에 해당하는 preview는 `HomeContentsPreview`(`HomeScreen`의 본문 `HomeContents`를 렌더링)이고, `NewPlanButton` preview 2개는 component preview다.

### annotation 정의
| Annotation | 렌더링 | `showBackground` |
|------------|--------|------------------|
| 현재 `@Previews` (삭제) | 360x640dp(480dpi) light, dark | `true` |
| `ComponentPreviews` (신규) | light, dark. device 지정 없음 | `true` |
| `@PreviewScreenSizes` (`ui-tooling-preview` 1.13.1) | Phone(411x891dp), Phone landscape, Unfolded Foldable, Tablet, Tablet landscape, Desktop. `showSystemUi=true`, light만 | 지정 없음 |
| `DevicePreviews` (신규) | 위 6종 + phone dark | built-in 6종은 지정 불가 |

### 화면의 배경
`@PreviewScreenSizes`의 항목에는 `showBackground`를 지정할 수 없다. 두 화면 preview는 자체 배경이 있어 이를 받아들인다. 배경을 그리는 위치는 서로 다르다.
- `AllScreen`은 composable이 직접 `bg2`를 화면 전체에 그린다.
- `HomeContents`는 화면 전체 배경을 직접 그리지 않는다. 배경은 `HomeContentsPreview`의 `Box(Modifier.background(PlaneatTheme.colors.bg1))` wrapper가 그린다(FR-3으로 유지).

### 빌드와 문서
- built-in annotation은 `androidx.compose.ui:ui-tooling-preview`에 있고, 이 의존성은 `build-logic/.../AndroidCompose.kt`가 모든 Compose 모듈에 이미 추가한다.
- `:core:androidx:compose:ui-tooling-preview` 모듈에는 현재 `Previews.kt` 하나만 있다. 모듈을 유지하므로 `settings.gradle.kts`, `nlab.android.library.component.gradle.kts`, `core:designsystem`, `core:component:blurlayer`의 의존성 선언은 그대로다.
- `AGENTS.md`에서 `@Previews`를 언급하는 곳은 module tree의 `ui-tooling-preview/` 설명 한 줄이다. `docs/guidelines/`에는 preview 관련 문서가 없다.

### 참고
- preview 크기가 달라진다. `ComponentPreviews`는 device를 지정하지 않고, `@PreviewScreenSizes`에는 360dp 폭 휴대폰이 없다. 따라서 `fillMaxWidth` 등을 쓰는 preview의 렌더링 결과가 달라질 수 있다.
- phone dark preview의 `device` 값은 사용자 결정에 없다. 계획 단계에서 정한다.
- 관련 이슈 #998(종료)이 `@Previews`를 지금의 모듈로 옮기고 designsystem의 preview까지 적용 대상을 넓혔다. #930은 `android preview render`를 위해 `@Previews`의 device spec을 바꿨다. 새 annotation의 CLI 렌더링 여부는 확인하지 않았다.

## Open Questions
- 없음

## 충돌과 메모
이슈에 comment와 parent issue가 없어 출처 간 충돌은 없다. 이슈 본문과 사용자 결정이 다른 부분은 사용자 결정을 따른다. 이슈 제목/본문은 수정하지 않는다.

| 항목 | 이슈 본문 | 사용자 결정 |
|------|-----------|-------------|
| 교체 대상 annotation | built-in `@PreviewLightDark`, `@PreviewScreenSizes`를 직접 사용 | 프로젝트 annotation `ComponentPreviews`, `DevicePreviews`를 정의해 사용 |
| component 배경 | built-in이 `showBackground`를 설정하지 않으므로 기존 wrapper 유지 | wrapper를 유지하고 `ComponentPreviews`에 `showBackground = true`도 지정 |
| 화면 dark theme | 언급 없음 | `DevicePreviews`에 phone dark 1개 추가 |
| 사용 규칙 문서화 | 필요 (Needs) | 불필요 |

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-17 | 최초 작성 | Body |
| 2026-12-17 | built-in 직접 교체 대신 모듈 유지 + `ComponentPreviews`/`DevicePreviews` 정의로 변경(FR-1~4 수정, FR-6~9 추가), 문서화 요구(FR-5) 제외, Open Questions 4건 해소(wrapper 추가 안 함, 화면은 phone dark 추가, 모듈 유지, 규칙 문서 없음) | User decisions |
