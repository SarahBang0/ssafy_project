# FR-USER-02.3 보호 API 인증
이슈 #151 · PR (미정) · 수용 기준 [USER.md 「FR-USER-02.3」](../../requirements/USER.md) · 결정 [D-58](../../decisions/D-58-보호-API-인증-구조.md) · 커밋 Red (미정) / Green (미정) · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 인증 구조 | A 인터셉터 + `@Login` / B Spring Security + JWT 필터 / C 서블릿 필터 + URL 목록 | B | 실무 표준, 기본 차단, 찜·보드 API 전에 정해야 함 (D-58 1번). 처음 질문에 「실무에서 뭘 더 쓰나」를 물어 비교 뒤 고름 |
| `/api/auth/**`에 Access 헤더 | A 아예 안 봄 / B 다른 공개 API처럼 401 / C 프론트가 안 붙이게 약속 | A | 만료 토큰을 단 재발급이 실제로 생김 (D-58 2번) |
| 헤더 형식 | A 어떤 값이든 검사 / B 빈 값은 비로그인 / C `bearer` 대소문자 무시 | A | 수용 기준 그대로 (D-58 3번) |

## 테스트 케이스 표 (2026-12-01 승인)
고정 시계 KST 12/01 10:00 · 토큰은 02.1 `AccessTokenProvider`로 발급 (회원 999·회사 10·OWNER, DB에 없는 회원) · 테스트 전용 컨트롤러: 보호 `/api/test-auth/me`, 공개(선택 인증) `/test-auth/optional`, auth 경로 `/api/auth/test-echo`

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 유효한 `Bearer <Access>` (DB에 없는 회원 999) | 보호 API | 200, 컨트롤러가 받은 값 = 999·10·OWNER |
| 2 | 예외 | 헤더 없음 | 보호 API | 401, `{ success: false, error: { code: "UNAUTHORIZED" } }` |
| 3 | 예외 | `""` · `"Basic abc"` · `"bearer <유효토큰>"` · `"Bearer "` | 보호 API | 모두 401 `UNAUTHORIZED` |
| 4 | 예외 | `Bearer abc` · 만료(10:30 정각 시계) · 다른 키 서명 | 보호 API | 모두 401 `UNAUTHORIZED` |
| 5 | 정상 | 헤더 없음 | 공개 API | 200, 로그인 회원 없음(null) |
| 6 | 정상 | 유효한 토큰 | 공개 API | 200, 회원 999·10·OWNER |
| 7 | 예외 | 만료 · `Basic abc` | 공개 API | 401 `UNAUTHORIZED` |
| 8 | 경계 | 만료 토큰 · `Basic abc` | `/api/auth/**` | 401이 아니라 200 (헤더를 안 봄) |
| 9 | 정상·예외 | 헤더 없음 | 실제 공개 `GET /api/home` · `/api/bids` · `/v3/api-docs` / 목록에 없는 `/api/anything` | 앞 셋은 401 아님 / 마지막은 401 (기본 차단) |
| 10 | 정상 | - | `GET /v3/api-docs` | Bearer 보안 스킴(`bearerAuth`, http·bearer·JWT) 있음 |

## 결과
(미정)
