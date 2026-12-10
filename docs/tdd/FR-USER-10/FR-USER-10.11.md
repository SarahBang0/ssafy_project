# FR-USER-10.11 구글 쪽 변경 (확인표 provider, `OTHER_PROVIDER`)
이슈 #1277 · PR #1328 (#1327 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-10.11」](../../requirements/USER.md) · 결정 [D-100](../../decisions/D-100-네이버-로그인은-구글과-같은-틀로-따로-두고-다른-쪽-가입-회원은-안내한다.md) 6·7·11번 · 커밋 Red 410a5368 / Green 4fe90274 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은이 「백엔드 USER-10은 TDD를 쭉 돌리고 PR만 마지막에 승인」으로 정해, 이 세부는 케이스 표 승인 없이 지휘자가 정하고 알린다.

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| provider 칸이 `GOOGLE`도 없음도 아닌 값(`NAVER`·`KAKAO`·`""`·소문자 `google`) | 모두 `INVALID_GOOGLE_TICKET` | 수용 기준 「`GOOGLE`이거나 없는 확인표만 받는다」를 글자 그대로 |
| 비밀번호 없는 회원에 다른 구글 계정과 네이버가 둘 다 이어짐 | 409가 먼저 (정한 것 7번 ①이 ②보다 앞) | 수용 기준 「비밀번호 없는 회원이어도 409가 먼저」 |
| 「네 테이블 행 수 그대로」 | 10.2 테스트가 세는 네 테이블과 같게 | 같은 규칙은 한 곳에서 |

## 테스트 케이스 표 (2026-12-10, 지휘자 작성)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 같은 이메일 ACTIVE 회원: 비밀번호 없음, `NAVER`만 이어짐. 구글 계정은 처음 | `POST /api/auth/google` | 200, `data`의 키가 정확히 `status: "OTHER_PROVIDER"`·`provider: "NAVER"`. Set-Cookie 없음, 확인표 없음, 네 테이블 행 수 그대로 |
| 2 | 회귀 | 같은 이메일 ACTIVE 회원: 비밀번호 있음, `NAVER` 이어짐 | 구글 로그인 | `PASSWORD_REQUIRED` |
| 3 | 회귀 | 같은 이메일 ACTIVE 회원: 비밀번호 없음, 다른 구글 계정과 `NAVER`가 둘 다 이어짐 | 구글 로그인 | 409 `GOOGLE_ACCOUNT_CONFLICT` |
| 4 | 회귀 | 같은 이메일 ACTIVE 회원: 비밀번호도 이어진 provider도 없음 | 구글 로그인 | `PASSWORD_REQUIRED` |
| 5 | 회귀 | 같은 이메일 회원이 INACTIVE (비밀번호 없음, `NAVER` 이어짐) | 구글 로그인 | `WITHDRAWN` |
| 6 | 정상 | 구글 로그인이 `SIGNUP_REQUIRED`·`PASSWORD_REQUIRED`로 낸 확인표 | 확인표를 읽음 | provider 칸이 `GOOGLE` |
| 7 | 경계 | provider 칸이 없는 `signup`·`link` 확인표 (10.11 배포 전 발급, 10분 안) | 구글 가입 · 구글 잇기 | 각각 정상 (201 · 200) |
| 8 | 예외 | provider 칸이 `NAVER`·`KAKAO`·`""`·`google`인 `signup`·`link` 확인표 | 구글 가입 · 구글 잇기 | 각각 400 `INVALID_GOOGLE_TICKET`, 행이 생기지 않음 |

- 테스트가 아니라 리뷰로 보는 것: 07 명세에 `OTHER_PROVIDER`.
- 기존 구글 테스트는 고치지 않고 통과한다 (전체 테스트로 확인).

## 결과
테스트 18/18 통과 (새 클래스 2개, 회귀 보호 6개는 처음부터 통과, 전체 3,539) · 리뷰 ✅ 반려 0 · 리뷰 제안(`"GOOGLE"` 상수로 빼기, 응답 생성자 null 인자 줄이기)은 적용하지 않음 · 범위 밖 없음 · 시간: test-writer 5분, implementer 5분, reviewer 23분
- 구현자가 정한 것: 비밀번호 없는 회원에 이어진 provider는 `ORDER BY id LIMIT 1`로 하나 (정한 것 6번이 둘을 막아 정상 데이터는 한 행).
- 10.11과 화면 10.16은 같은 배포에 올린다 (배포 때 지킬 것).
