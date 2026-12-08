# FR-FOLLOW-01.12 회사 팔로워 목록
이슈 #951 · PR (미정, #950 브랜치 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-01.12」](../../requirements/FOLLOW.md) · 커밋 Red e8f977b2 / Green f7da0fb5 · 케이스 표 8개 세부를 한 번에 승인

## 빈틈 질문 (2026-12-08 `/req` 때 함께 정함)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 팔로워 줄 단위 | 회사 / 회원 | 회사 (줄 수 = `followerCount`) | 서버 정한 것 1번 |
| `followedAt`에 탈퇴 회원 팔로우를 넣을지 | 넣음 / ACTIVE만 | ACTIVE만 | 점검 지적, 정한 것 1번 취지 |
| 같은 값일 때 정렬 방향 | `recent`는 번호 내림차순, `oldest`·`name`은 오름차순 | 그대로 | 점검 지적 |
| 줄의 `following` 기준 | 개인 / 회사 | 개인 | 서버 정한 것 3번 |

## 테스트 케이스 표 (2026-12-08 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | B를 A 동료 둘(10시·11시)과 C(9시)가 팔로우 | GET /api/companies/B/followers | 두 줄, A의 followedAt 10시(+09:00), 키 6개(companyId, companyName, industry, regionName, following, followedAt), totalCount 2 = 카드 followerCount |
| 2 | 경계 | A의 탈퇴 회원이 8시에 팔로우 + ACTIVE가 10시 | 같음 | A followedAt 10시 |
| 3 | 경계 | D는 탈퇴 회원의 팔로우만 있음 | 같음 | D 줄 없음 |
| 4 | 정상 | 보는 사람(A 소속)이 C 팔로우 중 | 로그인 GET | C줄 following true, A줄(내 회사) false. 비로그인은 모두 false |
| 5 | 정상 | 같은 followedAt 두 회사 | sort 없음(=recent) | followedAt 내림차순, 같으면 회사 번호 큰 것 먼저 |
| 6 | 정상 | 같음 | sort=oldest | 오름차순, 같으면 회사 번호 작은 것 먼저 |
| 7 | 정상 | 이름 「다」「가」「나」 | sort=name | 가·나·다 (같은 이름이면 회사 번호 작은 것 먼저) |
| 8 | 예외·경계 | sort=foo / sort= | 같음 | 400 / 200 기본 |
| 9 | 경계 | 팔로워 3, size=2&page=2 | 같음 | 한 줄, totalCount 3 |
| 10 | 예외 | 회원이 모두 탈퇴한 회사 | 같음 | 404 |

## 결과
새 테스트 10개, 전체 백엔드 2,949 통과 / 실패 0 · 리뷰 ✅ 승인, 반려 0번 · 리팩터링 제안 없음 · 범위 밖 없음 · 같은 이름 회사의 순서(번호 작은 것 먼저)는 테스트 없이 코드로 확인 · 가나다순이 MySQL과 H2에서 같은지는 수용 기준의 「확인 필요」대로 배포 뒤 MySQL에서 본다
