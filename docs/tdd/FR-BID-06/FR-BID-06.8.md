# FR-BID-06.8 작업자 처리·조회 (`task=QUALIFICATION`)

이슈 #834 · PR #946 (#945 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-06.8」](../../requirements/BID.md) · 커밋 Red `697d0eeb` / Green `a6d9b18a` · `--fast` (지은 12/08). 06.7 브랜치 위에 쌓음.

## 빈틈 질문

| 질문 | 대안 | 고른 것 (지은 12/08) | 이유 |
|---|---|---|---|
| AI 서버로 보내는 프로필에 06.5의 직접생산 품목 글도 넣나 | 넣음 / 안 넣음 / 나중에 | 넣음 (`profile` 키 6개) | AI가 공고서 품목 요건과 바로 비교. 06.6은 프로필 값을 검사 없이 프롬프트에 넣어 Python은 그대로 |

작은 선택 (지휘자, 다르게 하려면 말해 주세요):
- 작업자가 질문한 회원을 알아야 해서 `AiQuestionTask`에 `memberId`를 더한다 (`findPending`에 칸 하나).
- 프로필은 `CompanyProfileService.getProfile(memberId)`, 서버 판정은 06.4 `BidQualificationService.getQualification(memberId, bidNo)`의 `region`·`license`를 그대로 `serverJudgement`로 보낸다 (정한 것 12번: Spring이 다시 계산).
- `profile` 모양: `{scale, directProduction, directProductionItems, region, licenses[{code, name}], industry}`.
- `AiClient.qualification(bidNo, profile, serverJudgement)` → `{items, citations, notice, docNotice}`. 모양이 틀리면 체크리스트와 같은 실패 코드.
- 처리 전에 공고가 없어지면 `TARGET_NOT_FOUND`(AI-01.8 코드), 회원이 탈퇴하는 등 예상 못 한 오류는 `AI_FAILED`.
- 조회 응답 `AiQuestionDetail`에 `items` 키를 더한다 (다른 `task`는 `null`).

## 테스트 케이스 표

`AiClient`는 기존 `AiClientChecklistTest`처럼 가짜 HTTP 서버, 작업자는 `AiQuestionWorkerTest`처럼 가짜 `AiClient`·고정 시계·H2, 조회는 `AiQuestionGetControllerTest`처럼 MockMvc.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | `AiClient.qualification` 200 | `POST /qualification`, 본문 `{bidNo, profile, serverJudgement}`, `X-Internal-Key`, 결과 `items`·`citations`·`notice`·`docNotice` | 1 |
| 2 | 예외 | 응답에 `items` 없음 / 500 | 체크리스트와 같은 `AiCallException` 코드 | 2 |
| 3 | 정상 | `QUALIFICATION` 행 (회사 규모·직접생산·품목·지역·면허 있음, 공고 지역 제한 행) | `qualification` 한 번, `profile` 6키 값 그대로, `serverJudgement.region`·`license`가 06.4 판정과 같음, `DONE`·`answer_json`·`collected_at`·`canceled`·`finished_at` 고정 시각 | 1·2 |
| 4 | 경계 | 프로필이 빈 회사 | 그래도 부름, `profile` 값 `null`·`licenses []` | 1 |
| 5 | 예외 | `qualification`이 `AiCallException(TIMEOUT)` | `FAILED`·`error_code TIMEOUT` | 2 |
| 6 | 예외 | 처리 전에 공고가 없어짐 / 회원이 탈퇴함 | `FAILED` `TARGET_NOT_FOUND` / `AI_FAILED`, AI 안 부름 (공고 없음은 회귀 보호: 기존 작업자가 이미 `TARGET_NOT_FOUND`) | 2 |
| 7 | 정상 | `CHAT`·`CHECKLIST` 행 | 그대로 `ask`·`checklist` (회귀 보호) | 1 |
| 8 | 정상 | 내 `DONE` `QUALIFICATION` 질문 조회 | 200, `task QUALIFICATION`, `items`·`citations`·`notice`·`docNotice`·`canceled`·`collectedAt`, `answer`·`sections` `null` | 3 |
| 9 | 예외 | 남의 `QUALIFICATION` 질문 조회 | 404 (회귀 보호) | 3 |
| 10 | 경계 | 내 `DONE` `CHAT` 질문 조회 | `items` 키가 있고 `null`, 나머지 그대로 (Red 껍데기에서 `items` 칸을 더해 통과) | 3 |

## 결과

- 테스트 14개 추가 (회귀 보호 4개: CHAT·CHECKLIST 그대로, 남의 질문 404, 공고 없음 `TARGET_NOT_FOUND`), 전체 2,888개 통과·포맷 검사 통과. 리뷰 ✅, 반려 0회.
- Red에 컴파일용 껍데기(`AiQualification`, `AiQuestionDetail.items` 칸과 기존 생성 호출의 `null`, 작업자 8인자 생성자)를 넣었다. 리뷰가 로직 없음을 확인.
- AI 시간 초과 코드는 기존 `AI_TIMEOUT`을 그대로 씀.
- 작업자 스레드에서 부르는 `CompanyProfileService`·`BidQualificationService`는 보안 컨텍스트·트랜잭션에 기대지 않음 (리뷰 확인). 앱 컨텍스트를 올리는 테스트까지 통과해 빈 연결 문제 없음.
- 리팩터링 제안 4개(서비스 null 분기 주석, 프로필·판정 맵 만들기 분리, citations 파싱 공통화, 조회 생성 호출 팩토리)는 안 함.
- 범위 밖: 없음.
