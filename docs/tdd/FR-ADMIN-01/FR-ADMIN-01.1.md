# FR-ADMIN-01.1 관리자 구분
이슈 #526 · PR #532 · 수용 기준 [ADMIN.md 「FR-ADMIN-01.1」](../../requirements/ADMIN.md) · 결정 D-77 · 커밋 Red c81a9bb2 / Green cf129680 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 관리자를 어떻게 구분할까 | `member`에 관리자 칸 / 환경변수 이메일 목록 / `role`에 ADMIN | **`member`에 관리자 칸** (사용자) | D-77 2번 |
| 내 정보 응답이 정확히 6칸인지 보는 `MemberMeTest` | `admin`을 더해 7칸으로 / 칸 검사를 지움 / 내 정보에는 `admin`을 안 넣음 | **7칸으로** (지휘자) | 수용 기준 3번이 내 정보 응답에 `admin`을 넣으라고 한다. 정확히 세는 검사는 남겨 다른 값이 새는 것을 계속 막는다 |

## 테스트 케이스 표 (2026-12-03 승인)
H2, 고정 시계. 새 테스트 클래스 `member/controller/MemberAdminFlagTest`

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | DB에서 `admin`을 TRUE로 바꾼 대표 회원 | 로그인 | 200, `data.member.admin` true, `role`은 `OWNER` 그대로 |
| 2 | 정상 | 1의 회원이 받은 Refresh 쿠키 | 재발급 | 200, `data.member.admin` true |
| 3 | 정상 | 1의 회원 | `GET /api/members/me` | 200, `data.admin` true |
| 4 | 정상 | `admin`을 적지 않고 넣은 일반 회원 (칸 기본값) | 로그인 · 재발급 · 내 정보 | 셋 다 `admin` false (키가 없으면 실패) |
| 5 | 경계 | 관리자로 로그인한 뒤 DB에서 FALSE로 바꿈 | 같은 Refresh로 재발급, 같은 Access로 내 정보 | 둘 다 `admin` false |
| 6 | 예외 | 가입 요청 본문에 `admin: true`가 더 들어 있음 | 가입 | 가입 성공, 응답 `data.member.admin` false, DB `admin`도 FALSE |
| 7 | 정상 | 관리자 회원 | 이름 수정 | 200, 새 이름과 `data.admin` true, DB `admin` TRUE |
| 8 | 예외 | 일반 회원이 이름 수정 본문에 `admin: true`를 넣음 | 이름 수정 | 200, `data.admin` false, DB `admin` FALSE |

기존 테스트 중 이 요구사항 때문에 고치는 것: `MemberUpdateNameRaceTest`(생성자 인자에 `false` 하나 더함), `MemberMeTest`(응답 칸 6개 → `admin`을 더해 7개).

## 결과
새 테스트 8/8 통과 (처음부터 통과한 회귀 보호 4·6·8 포함), 백엔드 전체 통과 · Green 1회 · 리뷰 ✅ 승인, 반려 0 · 리팩터링 제안 없음 · 범위 밖 발견 없음
- 리뷰에서 재발급 조회의 `m.admin`을 일부러 `FALSE`로 바꾸니 케이스 2가 실패했다 (되돌림)
- MySQL 8에서는 아직 `ALTER TABLE`을 돌려 보지 않았다 (H2만)
