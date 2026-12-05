# FR-USER-04.1 조건 조회
이슈 #356 · PR #364 (#361 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-04.1」](../../requirements/USER.md) · 결정 [D-64](../../decisions/D-64-회사-API-company-패키지.md) · 커밋 Red `fe7eeaf` / Green `5b37fcb` · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 회사 조건 API 코드를 어느 패키지에 둘까 | A. 새 `company` 패키지 (회원 확인은 `MemberMapper.findActiveInfoById`) / B. `member` 안 / C. `company` + 회원 확인 쿼리도 새로 | **A** (D-64) | URL·테이블 이름과 맞고 USER-03도 같은 자리. 회원 확인 쿼리는 한 곳 |

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 회사 id 출처 | 토큰의 `companyId`가 아니라 ACTIVE로 다시 읽은 회원의 `companyId` | USER.md FR-USER-04 머리말·USER-05 정한 것 9번 |
| 쿼리 수 | 회사 행 1 + 키워드 1(INCLUDE·EXCLUDE 함께) + 분류 1 | 작고 단순 |

## 테스트 케이스 표 (2026-12-02 승인)
H2: 회사 10 가나다건설(김철수 OWNER·박구성 MEMBER·탈퇴자 OWNER INACTIVE, 예산 10,000,000~9,000,000,000, 협상만 true, 관심 101 「클라우드」·102 「AI」, 제외 103 「유지보수」, 분류 201 「정보통신」·202 「소프트웨어」) · 회사 20 라마바설비(이영희 OWNER, 관심 「건축」, 분류 「건설」, 예산 1,000~2,000) · 회사 30 빈회사(최빈 OWNER, 조건 없음).

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 김철수 Access | `GET /api/companies/me/conditions` | 200, `data` 키 정확히 6개. `includeKeywords` `["클라우드","AI"]` · `excludeKeywords` `["유지보수"]` · `budgetMin` 10000000 · `budgetMax` 9000000000 · `categories` `["정보통신","소프트웨어"]` · `negotiationOnly` true. 회사 20 값 섞이지 않음 |
| 2 | 경계 | 최빈 (회사 30, 저장한 적 없음) | GET | 200 `[]`·`[]`·`null`·`null`·`[]`·`false` |
| 3 | 경계 | 회사 30에 `budget_max`만 5000 | GET | `budgetMin` null · `budgetMax` 5000 |
| 4 | 정상 | 박구성(MEMBER, 회사 10) Access | GET | 200, #1과 같은 값 |
| 5 | 예외 | 탈퇴자(INACTIVE) Access | GET | 401 `UNAUTHORIZED` |
| 6 | 예외 | 유효한 Access, 회원 id 999 없음 | GET | 401 `UNAUTHORIZED` |
| 7 | 예외 (회귀 보호) | Access 없음 / 서명이 틀린 토큰 | GET | 401 `UNAUTHORIZED` |
| 8 | 정상 | 회사 10 관심 키워드를 id 110 「나」, 105 「다」 순서로 INSERT | GET | `includeKeywords`가 id 오름차순 (`다`, `나`) |

## 결과
테스트 9개(7번을 7a·7b로 나눔, 7a·7b는 회귀 보호로 처음부터 통과) 모두 통과 · 전체 888 통과 · spotlessCheck 통과 · reviewer ✅ 승인 (반려 0) · 리팩터링 제안 2개(키워드 type 글자 비교, 회사 행 null) 미적용: 04.2에서 키워드 type 정할 때 함께 본다 · 범위 밖 없음 · 막힌 것 없음
