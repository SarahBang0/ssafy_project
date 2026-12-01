# FR-BID-03.4 `GET /api/bids/{bidNo}`
이슈 #139 · PR #176 (#175 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-03.4」](../../requirements/BID.md) · 커밋 수용 기준 141bed7 / Red ddac1d1 / 07 9d78374 / Green 0365e97 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
새로 물을 빈틈 없음. 공통 응답·키 19개·null 키 유지·`+09:00`·404/400/500·경로 값 가공 없음은 수용 기준과 「정한 것」 3·5·7·12번, D-52가 정함. 구조만 작은 선택으로 알림.

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| (작은 선택) 컨트롤러 | 상세만 `BidDetailController` / 검색과 한 `BidController` | 따로 | 02.7이 검색 서비스를 더해도 `@WebMvcTest(BidDetailController)` 테스트가 깨지지 않음 |
| (명세에 없음) `/api/bids/recommended` | 테스트 안 함 | - | MATCH-01이 고정 경로로 만들면 Spring이 `{bidNo}`보다 먼저 고름 |
| (리뷰에서 확인) 07 「공고 상세」 절 | 지휘자가 이 브랜치에서 작성 | - | 수용 기준 「리뷰에서 확인」 |

## 테스트 케이스 표 (2026-12-01 승인)
MockMvc, 서비스는 가짜.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 서비스가 상세 하나를 돌려줌 | 인증 헤더 없이 `GET /api/bids/R26BK01736987` | 200, `success` true, `error` null, 서비스에 `"R26BK01736987"` |
| 2 | 경계 | 〃 | `GET /api/bids/%20r26bk01773383%20` | 서비스에 `" r26bk01773383 "` 가공 없이 |
| 3 | 정상 | 공고종류·기관명·원문 링크·마감 등 null, `memo` null, 첨부 `[]` | 〃 | `data` 키가 정확히 19개(정한 것 7번), null 값도 키 유지, `isNegotiation`·`status` "ACTIVE"·`watched` false·`memo` null·`attachments` `[]` |
| 4 | 정상 | 마감·개찰 2026-11-11T10:00, 기준 시각 2026-12-03T10:00, 첨부 2개(하나는 파일명 null) | 〃 | `closeAt`·`openAt` `2026-11-11T10:00:00+09:00`, `collectedAt` `2026-12-03T10:00:00+09:00`, `attachments` `[{fileName, url}]` 순서 그대로, 파일명 null 키 유지 |
| 5 | 예외 | 서비스가 `BID_NOT_FOUND` | `GET /api/bids/R26BK00000000` | 404, `success` false, `data` null, `error.code` `BID_NOT_FOUND` |
| 6 | 예외 | 서비스가 `INVALID_INPUT` | `GET /api/bids/%20%20%20` | 400, `error.code` `INVALID_INPUT`, 서비스는 불렸음 |
| 7 | 예외 | 서비스가 `RuntimeException` | `GET /api/bids/R26BK01736987` | 500, `error.code` `INTERNAL_ERROR` |
| 8 | 경계 | - | `GET /api/bids` | 상세 서비스가 불리지 않음 |

## 결과
테스트 8개 통과 (전체 314, JDK 17 spotlessCheck 통과) · 리뷰 ✅ 반려 0 · 리팩터링 제안 2개(Swagger `ApiResponse` 전체 이름, 긴 예시 상수)는 `HomeController`와 같은 관례라 그대로 둠 · 범위 밖 없음. Red에서 7번(그 밖의 예외 500)·8번(`/api/bids`는 상세로 안 감)은 처음부터 통과 → 사용자 결정으로 회귀 테스트로 둠. 07 「공고 상세」 절·17행·찜 필드 줄·할 일 줄을 지휘자가 고침 (리뷰가 필드 표 = `BidDetail` 확인). Swagger 200 예시는 샘플 R26BK01736987 `001` 값, `collectedAt`만 예시용 값.
