# FR-BID-06.7 근거 설명 접수 `POST /api/bids/{bidNo}/qualification/explain`

이슈 #833 · PR (미정) · 수용 기준 [BID.md 「FR-BID-06.7」](../../requirements/BID.md) · 커밋 Red `eb1d583a` / Green `14ab6895` · `--fast` (지은 12/08). 06.5 브랜치 위에 쌓음 (06.4의 공고 찾기·06.5 프로필 위).

## 빈틈 질문

- 수용 기준이 순서·응답·DB 칸까지 정해서 사람에게 물을 빈틈은 없었다. 작은 선택만 지휘자가 정했다 (다르게 하려면 말해 주세요).
- **`task` 칸 길이**: `QUALIFICATION`은 13자라 지금 `VARCHAR(10)`에 안 들어간다. `VARCHAR(20)`으로 늘리고, 이미 만든 DB용 `ALTER … MODIFY`를 CHECK `ALTER`와 함께 runbook·배포 문서에 적는다 (수용 기준 1·3을 지키려면 꼭 필요).
- 401은 PRESPEC-02.4처럼 `lockActiveMember`(탈퇴 회원이면 401)로 맨 먼저. 429에는 PRESPEC-02.4처럼 진행 중 `questionId`를 같이 준다.
- 고정 질문 문구: 「이 공고의 참가 자격을 우리 회사 정보와 비교해 근거와 함께 설명해 줘.」
- 자리: 컨트롤러는 06.4의 `BidQualificationController`에 `POST`를 더하고, 서비스는 `BidQualificationExplainService`를 새로 둔다 (06.4 판정 서비스와 섞지 않음).

## 테스트 케이스 표

H2 + MockMvc + 고정 시계. 기본: 회사 지역·면허·규모가 모두 비어 있는 회사의 대표, 공고 `R26BK01773383` 000.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 프로필이 빈 회사의 대표가 접수 | 202 `{questionId, status PENDING}`, 새 행 `task QUALIFICATION`·`target_type BID`·`target_no R26BK01773383`·고정 질문·`PENDING`·`created_at` 고정 시각 | 2·3 |
| 2 | 정상 | 경로 `" r26bk01773383 "` (공백·소문자) | 202, `target_no`는 DB 번호 `R26BK01773383` | 2 |
| 3 | 예외 | 토큰 없음 / 탈퇴 회원 토큰 | 401 `UNAUTHORIZED`, 행 없음 (토큰 없음은 회귀 보호) | 2 |
| 4 | 예외 | 공백만 / 21자 | 400 `INVALID_INPUT`, 행 없음 | 2 |
| 5 | 예외 | 없는 번호 | 404 `BID_NOT_FOUND`, 행 없음 | 2 |
| 6 | 예외 | 그 회원의 `PENDING` 질문(CHAT) / `RUNNING` 질문 있음 | 429 `AI_QUESTION_IN_PROGRESS` + 그 `questionId`, 행 안 늘어남 | 2 |
| 7 | 경계 | 다른 회원만 `PENDING` 있음 / 내 질문은 `DONE`·`FAILED`뿐 | 둘 다 202 | 2 |
| 8 | 경계 | 탈퇴 회원 + 없는 번호 / 없는 번호 + 진행 중 질문 | 401 / 404 (순서 401 → 400 → 404 → 429) | 2 |
| 9 | 정상 | `ai_question`에 `task = 'QUALIFICATION'` 행 직접 넣기 | 들어감 (CHECK·칸 길이) | 1 |

## 결과

- 테스트 14개 추가 (토큰 없음 401은 회귀 보호), 전체 2,871개 통과·포맷 검사 통과. 리뷰 ✅, 반려 0회.
- `ai_question.task`를 `VARCHAR(20)`으로 늘리고 CHECK에 `QUALIFICATION`. 이미 만든 DB용 `ALTER` 3줄(MODIFY·DROP CHECK·ADD)을 로컬 runbook·배포 문서에 schema.sql과 글자까지 같게 적음.
- 06.8 전에는 작업자가 `QUALIFICATION`을 `CHAT`처럼 `/ask`로 보낸다 (멈추지는 않음). 06.7과 06.8은 같은 릴리스에 넣는다.
- 쌓은 06.5 브랜치에 다른 세션의 `3be81f3a`(규모 4값·직접생산 품목 칸, 12/08 지은 결정)가 있어 그 위에서 만들었다. 06.7은 규모 값을 쓰지 않아 영향 없음.
- 리팩터링 제안 2개(고정 질문·429 블록 공통화는 세 번째 사용처 때, Swagger 이름 반복)는 안 함.
- 범위 밖: 없음.
