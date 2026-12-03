# OPS-01.1 Refresh 쿠키에 SameSite=Lax와 Secure
이슈 #590 · PR #595 (#584 위에 쌓음) · 수용 기준 [OPS.md 「OPS-01.1」](../../requirements/OPS.md) · 결정 [D-82](../../decisions/D-82-배포-서버와-올리는-방법.md) 3번 · 커밋 Red 4092ad13 / Green 39de33fa · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
값(`SameSite=Lax`, 배포에서만 `Secure`, 기본 `false`)은 같은 날 `/req`에서 정했다. 케이스 표에서 물은 것은 하나다.

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 어느 API까지 확인할까 | **로그인·로그아웃을 두 설정에서 + 설정 파일 기본값 (5개)** / 가입·재발급도 더함 / 로그인 2개와 설정 1개만 | 5개 | 쿠키는 모두 `RefreshCookies` 한 곳에서 만든다. 붙이기와 지우기를 하나씩 보면 된다 |

지휘자가 정하고 알린 것: ID가 `FR-`로 시작하지 않아 Red·Green 커밋은 `chore: … (#590)`로 쓴다 (D-53).

## 테스트 케이스 표 (2026-12-03 승인)
API를 실제로 부르고(H2) 응답의 `Set-Cookie`를 본다.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | `auth.cookie.secure` 설정 없음 | 로그인 | `SameSite=Lax` 있음, `Secure` 없음. `HttpOnly`·`Path=/api/auth`·`Max-Age=1209600` 그대로 |
| 2 | 정상 | `auth.cookie.secure=true` | 로그인 | `Secure`·`SameSite=Lax` 있음, 나머지 그대로 |
| 3 | 정상 | 설정 없음 | 로그아웃 | 값이 비고 `Max-Age=0`, `SameSite=Lax` 있음, `Secure` 없음 |
| 4 | 정상 | `auth.cookie.secure=true` | 로그아웃 | 값이 비고 `Max-Age=0`, `Secure`·`SameSite=Lax` 있음 |
| 5 | 경계 | 운영 `application.yml` | `AUTH_COOKIE_SECURE`가 없을 때와 `true`일 때 `auth.cookie.secure`를 읽음 | `false` / `true` |

## 결과
새 테스트 5/5 통과 (전체 1,719) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 브라우저와 HTTPS에서는 확인하지 않음 (12/4 연습 배포에서 봄) · 범위 밖 없음 · 시간: test-writer 3분 51초, implementer 2분 14초, reviewer 31초 · 막힌 것: 포맷을 맞추며 쓴 `gradlew --stop`이 같은 PC의 다른 세션 테스트를 멈췄다. `--no-daemon`만 쓴다
