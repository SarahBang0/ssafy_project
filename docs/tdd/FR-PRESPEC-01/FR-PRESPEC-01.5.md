# FR-PRESPEC-01.5 `GET /api/pre-specs/{preSpecNo}`
이슈 #765 · PR #792 (#791 위에 쌓음) · 수용 기준 [PRESPEC.md 「FR-PRESPEC-01.5」](../../requirements/PRESPEC.md) · 커밋 Red fec98fd2 / Green cfd09cab · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-05)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| `/api/pre-specs/*`를 열면 로그인 전용 `GET /api/pre-specs/recommended`(FR-MATCH 맞춤 사전규격)도 열리는가 | 맞춤 사전규격을 먼저 `authenticated`로 적고 상세를 연다 / 그대로 연다 | 먼저 막는다 | 공고 쪽 `/api/bids/recommended`와 같은 방식. 기존 `RecommendedPreSpecSecurityTest`가 401을 지키므로 새 테스트는 만들지 않음 (작은 선택) |
| (작은 선택) 테스트 나누기 | 보안(SpringBootTest + 가짜 서비스) + 컨트롤러(WebMvcTest) / 하나로 | 둘로 | 공고 상세(BID-03.4)·기관 상세와 같음 |

## 테스트 케이스 표 (2026-12-05 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 보안 필터 켬, 서비스는 상세를 줌 | 헤더 없이 `GET /api/pre-specs/R26BD00271675` | 200 |
| 2 | 경계 (회귀 보호) | 〃 | 헤더 없이 `POST /api/pre-specs/x` · `GET /api/pre-specs` · `GET /api/pre-specs/x/y` | 셋 다 401 |
| 3 | 예외 (회귀 보호) | 〃 | 만료 토큰 / `Bearer abc` | 둘 다 401 `UNAUTHORIZED` |
| 4 | 정상 | 서비스가 상세를 줌 | `GET /api/pre-specs/R26BD00271675` | 200 `success: true`, `error: null`, 서비스에 `"R26BD00271675"` |
| 5 | 경계 | 〃 | `GET /api/pre-specs/%20r26bd00271675%20` | 서비스에 `" r26bd00271675 "` 그대로 |
| 6 | 경계 | 기관·금액·날짜·사업 기간·기준 시각·memo `null`, 첨부·본공고 빈 목록 | 〃 | `data` 키 정확히 14개, `null`도 키 남음, 첨부·본공고 번호 `[]` |
| 7 | 정상 | 날짜 넷(의견 마감·등록일·납품 기한·기준 시각)과 첨부 2개 | 〃 | 날짜 `2026-09-12T23:59:00+09:00` 모양, 첨부 순서대로 `fileName: null` |
| 8 | 예외 | 서비스가 `PRE_SPEC_NOT_FOUND` | 〃 | 404, `success: false`, `data: null`, 코드 `PRE_SPEC_NOT_FOUND` |
| 9 | 예외 | 서비스가 `INVALID_INPUT` | `GET /api/pre-specs/%20` | 400 `INVALID_INPUT` |
| 10 | 예외 | 서비스가 `RuntimeException` | 〃 | 500 `INTERNAL_ERROR` |

Swagger 요약·설명·200/400/404 예시와 07 명세 「사전규격 상세」 절은 리뷰로 확인 (수용 기준 6번).

## 결과
테스트 10개 통과 (컨트롤러 7, 보안 3 중 회귀 보호 2) · 전체 2358 통과, spotlessCheck 통과(JDK 17) · 리뷰 ✅ 반려 0 · 리팩터링 제안 2개(Swagger `ApiResponse` 전체 이름, 설명 줄 나누기) 적용 안 함 · 범위 밖 1개 → `docs/backlog.md`.
