# FR-BID-02.20 `GET /api/bids/categories`
이슈 #234 · PR #259 (#258 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-02.20」](../../requirements/BID.md) · 결정 [D-61](../../decisions/D-61-분류-선택지-목록-API.md) · 커밋 수용 기준·케이스 표 bac129f / Red a431d8b / Green d5802e3 · `--fast`(케이스 표 승인 뒤)

## 빈틈 질문 (케이스 표 전, 2026-12-01)

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| (작은 선택) 컨트롤러 자리 | 새 `BidCategoryController` / `BidSearchController`에 메서드 추가 | 새 컨트롤러 | 검색·상세도 기능마다 컨트롤러가 따로다 |
| (확인) 보안 설정 | 기존 `GET /api/bids/*` 공개 규칙 | 바꾸지 않음 | `/api/bids/categories`가 이미 그 규칙에 걸린다 |

## 테스트 케이스 표 (2026-12-01 승인)
MockMvc, 서비스는 가짜. 5번만 상세 컨트롤러와 같은 컨텍스트.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 서비스가 묶음 1개 (`X`, 3, [`SW 및 시스템 개발` 3]) + 기준 시각 2026-12-03T08:00 | Authorization 없이 `GET /api/bids/categories` | 200, `success` true, `data.groups[0]` 값, `collectedAt` `2026-12-03T08:00:00+09:00` |
| 2 | 경계 | 묶음 `largeName` null, 기준 시각 null | 같음 | `largeName`·`collectedAt` 키가 null로 남음 |
| 3 | 경계 | 아무 응답 | `?foo=1&category=x` | 200, 서비스 `read()` 정확히 한 번 |
| 4 | 예외 | 서비스 예외 | 같음 | 500, `success` false, `error.code` `INTERNAL_ERROR` |
| 5 | 경계 | 상세 컨트롤러와 같은 컨텍스트 | `GET /api/bids/categories` | 분류 서비스 호출, 상세 서비스는 호출 없음 |

## 결과
- 테스트 5개 통과 (`BidCategoryControllerTest`), 백엔드 전체 618개 통과 · 리뷰 ✅ (반려 0) · 리팩터링 제안 없음 · 범위 밖 발견 없음. Swagger 요약·예시와 07 「분류 목록」 절을 같은 커밋에 넣었다.
