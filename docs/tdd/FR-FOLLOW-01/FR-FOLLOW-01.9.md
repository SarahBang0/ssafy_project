# FR-FOLLOW-01.9 회사 카드
이슈 #948 · PR (미정, #947 브랜치 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-01.9」](../../requirements/FOLLOW.md) · 커밋 Red 2ae19f1f / Green 99c54320 · 케이스 표 8개 세부를 한 번에 승인

## 빈틈 질문 (2026-12-08 `/req` 때 함께 정함)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 비로그인 공개 범위 | 모두 공개 / 팔로워 목록만 로그인 / 전부 로그인 | 모두 공개 | 07 「—」·게시판 공개와 같음 |
| 회원이 모두 탈퇴한 회사 | 카드 404·내 팔로잉엔 남김 / 팔로잉에서도 뺌 / 카드도 200 | 카드 404 | 정한 것 4번 그대로 |
| 규모·가입 월·직접생산 글자 | 서버 원값만 / 서버가 글자 / 둘 다 | 원값만 | 날짜 ISO 약속과 같음 |
| 버튼 `following` 기준 | 개인 / 회사 / 둘 다 | 개인 | 팔로우·취소가 개인 행 |

## 테스트 케이스 표 (2026-12-08 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 업종·지역·scale SME·direct_production true, 면허 둘(license_code 큰 것을 먼저 넣음), created_at 2026-11-03 10:00:00 | 비로그인 GET /api/companies/{id} | 200, 키 11개(companyId, companyName, industry, regionName, scale, directProduction, licenses, joinedAt, followerCount, followingCount, following) 값, licenses = license_name 배열 id 오름차순(넣은 순서), joinedAt "2026-11-03T10:00:00+09:00", 사업자번호·회원 이름·이메일·회원 번호 키 없음 |
| 2 | 경계 | 업종·지역·규모·직접생산 NULL, 면허 없음 | 같음 | 키는 있고 null, licenses [] |
| 3 | 정상 | 팔로워: A 동료 둘 + C 하나. 이 회사 회원이 D·E 팔로우 | 같음 | followerCount 2, followingCount 2 |
| 4 | 정상 | 내가 팔로우 중 / 동료만 팔로우 중 | 로그인 GET | following true / false |
| 5 | 경계 | 비로그인 / 탈퇴 회원의 남은 Access | GET | 200 following false |
| 6 | 경계 | 내 회사 번호 | 로그인 GET | 200 following false |
| 7 | 예외 | 9999·0·-1·9223372036854775807, 회원이 모두 탈퇴한 회사 | GET | 404 COMPANY_NOT_FOUND |
| 8 | 예외 | abc·99999999999999999999 | GET | 400 INVALID_INPUT |
| 9 | 예외 | 만료 Access | GET | 401 |
| 10 | 경계 (회귀 보호일 수 있음) | 로그인 | GET /api/companies/me | 지금처럼 회사 프로필 응답 (카드 아님) |

9·10번은 처음부터 통과(회귀 보호: 공개로 열어도 만료 Access 401, `/api/companies/me`는 계속 로그인 필요).

## 결과
새 테스트 11개(4번을 둘로 나눔), 전체 백엔드 2,925 통과 / 실패 0 · 리뷰 ✅ 승인, 반려 0번 · 리팩터링 제안 3개(Swagger 예시 반복, `following` 판정 private 메서드, 회사 행·활성 회원 쿼리 두 번, PR 전 지은 님이 정함) · 범위 밖 없음 · 막힌 것 없음
