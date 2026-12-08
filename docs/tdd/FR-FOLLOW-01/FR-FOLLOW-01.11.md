# FR-FOLLOW-01.11 회사 작성 리뷰
이슈 #950 · PR (미정, #949 브랜치 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-01.11」](../../requirements/FOLLOW.md) · 커밋 Red b8acd5e1 / Green 5f0d909b · 케이스 표 8개 세부를 한 번에 승인

## 빈틈 질문 (2026-12-08 `/req` 때 함께 정함)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 줄에 `author`·`mine`을 넣을지 | 뺀다 / 넣는다 | 뺀다 | 회사 화면이라 글쓴이 회사가 이미 정해져 있음 (analyst 초안, 지은 확인) |
| 쪽 경계 테스트 | 01.10과 같이 다 / 한두 개 | 한두 개 | 같은 `PageParams`를 씀 (점검 지적) |

## 테스트 케이스 표 (2026-12-08 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | A의 ACTIVE 리뷰 둘(같은 시각), A 탈퇴 회원 리뷰, 다른 회사 리뷰 | GET /api/companies/A/reviews | A 리뷰 둘, 리뷰 번호 큰 것 먼저, 키 8개(reviewId, agencyCode, agencyName, ratingChange, ratingPayment, ratingCommunication, summaryLine, createdAt), content·글쓴이 없음 |
| 2 | 정상 | 60자가 넘는 본문 | 같음 | summaryLine = 기관 리뷰 목록(REVIEW 정한 것 7번)과 같은 값 |
| 3 | 경계 | 리뷰 없음 | 같음 | 200 빈 items |
| 4 | 경계 | 리뷰 2개, size=1&page=2 | 같음 | 한 줄, totalCount 2 |
| 5 | 예외 | 탈퇴한 회사 / page=0 / 만료 Access | 같음 | 404 / 400 / 401 |

## 결과
새 테스트 5개, 전체 백엔드 2,939 통과 / 실패 0 · 리뷰 ✅ 승인, 반려 0번 · 리팩터링 제안 없음(Swagger 설명이 01.10과 비슷한 것은 취향) · 범위 밖 없음 · 막힌 것 없음
