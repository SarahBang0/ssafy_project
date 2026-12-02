# FR-PLAN-01.4 단계 변경
이슈 #335 · PR (미정) (#365 위에 쌓음) · 수용 기준 [PLAN.md 「FR-PLAN-01.4」](../../requirements/PLAN.md) · 결정 D-30·D-37 · 커밋 Red 981224a / Green 8658c23 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
수용 기준 8줄과 PLAN 정한 것 4·17·18·23번, 07 「찜·보드」 `PATCH /api/plans/{watchId}/stage` 줄이 입력·404·409·검증 순서·원자성을 정했다. 나머지는 지휘자가 정해 케이스 표와 함께 승인받았다:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 코드 자리 | `PlanController`에 `PATCH /{watchId}/stage`, 새 `PlanStageService`·`PlanStageMapper`(갱신 한 문장 + 0행일 때 다시 읽기) | 보드 조회(`PlanBoardService`)와 책임을 나눈다 |
| `stage`를 받는 방식 | 요청 레코드의 글자로 받아 서비스가 대문자 5값과 정확히 비교한다. 틀리면 DB를 부르지 않는다 | 「입력 400이면 DB 조회 없음」(정한 것 18번, WATCH 메모 `cleanMemo` 선례). `""`·공백 섞임도 같은 길로 400 |
| `WATCH_GAVE_UP` 기본 문구 | 「포기한 카드예요」 | 화면 문구(PLAN 01.10 4번)와 같게 |
| 같은 칸으로 보낼 때 | 갱신 문장을 그대로 실행한다 (`status` 그대로, `updated_by`는 보낸 회원) | 한 문장 원칙을 지키고 분기를 늘리지 않는다 |
| 브랜치 | 01.2(#365) 위에 쌓는다 | 같은 `PlanController`·`plan` 패키지를 고친다 |

## 테스트 케이스 표 (2026-12-02 승인)
H2: 회사 9001(김철수·이영희), 9002(박민수)

| # | 분류 | 상황 (Given) | 기대 (Then) |
|---|---|---|---|
| 1 | 정상 | 김철수 회사 공고 찜(NOTICE)을 같은 회사 이영희가 `PREP`로 | 200 `data { watchId, stage: "PREP" }`. DB `status` PREP, `updated_by` = 이영희 |
| 2 | 정상 | 앞·뒤·건너뛰기(BID→NOTICE, NOTICE→RESULT), 사전규격 찜 PRE_SPEC→RESULT | 각각 200, DB 반영 |
| 3 | 경계 | 지금 칸과 같은 값 (PREP→PREP) | 200, `status` PREP 그대로 |
| 4 | 예외 | `stage`가 `"prep"`·`" PREP"`·`"PREP "`·`"DONE"`·`""`, 키 없음 `{}`, `null`, 본문 없음 | 400 `INVALID_INPUT`, 행 그대로, 매퍼 호출 0번 |
| 5 | 예외 | 없는 `watchId` / 다른 회사(9002)의 찜 / `watchId`가 `abc` | 404 `WATCH_NOT_FOUND` / 404 (그 행 그대로) / 400 `INVALID_INPUT` |
| 6 | 예외 | 포기한 찜 | 409 `WATCH_GAVE_UP`, `status`·`gave_up_at` 그대로 |
| 7 | 경계 | 검증 순서: 없는 찜 + 틀린 stage / 포기한 찜 + 틀린 stage / 다른 회사의 포기한 찜 + 맞는 stage | 400 / 400 / 404 |
| 8 | 정상 | 메모와 체크리스트 2개가 있는 찜 + 같은 회사의 다른 찜 | 옮긴 뒤 `gave_up_at`·`memo`·항목 2개(제목·완료)·다른 찜 `status`가 그대로 |
| 9 | 예외 (회귀 보호) | 헤더 없음 / 잘못된 토큰 | 401 |

## 결과
테스트 23/23 통과 (9번 회귀 보호 2개는 처음부터 통과, 백엔드 전체 945) · Green 1회 · 리뷰 ✅ 반려 0 · 리팩터링 제안 1 적용
- 검증은 `PlanStageService`가 5값과 정확히 비교하고, 틀리면 매퍼를 부르지 않는다 (`verifyNoInteractions`로 확인). 본문 없음은 `@RequestBody(required = false)`로 받아 같은 400 (`MemberController` 탈퇴 선례)
- 갱신 `UPDATE watch SET status, updated_by WHERE id AND company_id AND gave_up_at IS NULL` 한 문장. 같은 칸도 1행: Connector/J 기본 `useAffectedRows=false`(맞은 행 수)에 기댄다 → 운영 `DB_URL`에 `useAffectedRows=true`를 넣으면 같은 칸이 0행 경로로 빠진다
- 리팩터링 제안 1 (사용자 승인, Green 커밋에 포함): 처음 구현은 0행 뒤 다시 읽어 「있고 포기 아님」(갱신과 다시 읽기 사이에 01.5 되돌리기가 끼어든 경우)을 404로 뒀다. 찜이 있는데 「찾을 수 없음」은 뜻이 맞지 않아 「행이 있으면 409, 없으면 404」로 줄였다 (07 「0행이면 다시 읽어 404와 409를 가른다」). 이 분기는 테스트가 없다
