# FR-USER-02.8 라우터 가드
이슈 #102 · PR #122 (#121 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-02.8」](../../requirements/USER.md) · 커밋 수용 기준 8c2bdb5 / Red 884d8b3 / Green eab788c

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 로그인한 사람을 `/recommended`로 보낼 때 로그인·가입 화면을 무엇으로 알아보나 | A 주소(`/login`·`/signup`) 비교 / B `meta.guestOnly` 표시 | A | 수용 기준에 주소가 그대로 있고, 화면을 만들 때 표시를 달 필요가 없다. 주소를 바꾸면 가드도 같이 고친다 |

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 비로그인, 테스트 라우트 `/private`(`meta.requiresAuth`) | `push('/private?tab=memo')` | `/login`, `query.redirect` = `/private?tab=memo` (쿼리 포함) |
| 2 | 정상 | 비로그인, 공개 라우트 `/public` | `push('/public')` | 그대로 `/public` |
| 3 | 정상 | 로그인 상태, `/private` | `push('/private')` | 그대로 `/private` |
| 4 | 정상 | 로그인 상태 (`/login`·`/signup` 두 가지) | `push('/login')`·`push('/signup')` | `/recommended` |
| 5 | 경계 | 비로그인 | `push('/login')` | 그대로 `/login` (다시 보내기가 돌지 않음) |
| 6 | 경계 | 시작 복구 성공 (새로고침) | 첫 이동 `push('/private')` | 그대로 `/private` (복구 뒤 판단) |
| 7 | 경계 | 시작 복구 실패 (401) | 첫 이동 `push('/private')` | `/login?redirect=/private` |
| 8 | 정상 | 실제 `router/index.js`, 복구 성공 | `push('/login')` | `/recommended` (복구 가드 뒤에 이 가드가 등록됨) |

## 결과
테스트 38/38 통과 (새 9, 껍데기에서도 통과하는 반대쪽 확인 4개: 2·3·5·6) · 리뷰 ✅ 반려 0 · 선택 1건: 주석 「추천으로」→「맞춤 목록으로」 적용 · 범위 밖: `/login/`·`/LOGIN`처럼 글자가 다른 주소는 주소 비교(A)에 안 걸림 → backlog 김예진 절 · 막힌 것 없음
