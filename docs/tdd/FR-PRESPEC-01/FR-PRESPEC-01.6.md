# FR-PRESPEC-01.6 `watched`·`memo` 채우기
이슈 #766 · PR #794 (#793 위에 쌓음) · 수용 기준 [PRESPEC.md 「FR-PRESPEC-01.6」](../../requirements/PRESPEC.md) · 커밋 Red 52a843db / Green d4904685 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-05)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 찜·메모를 어디서 채우나 (정한 것 13번 「서비스만 고친다」로는 01.4·01.5 테스트를 고쳐야 함) | 새 마커 클래스 `WatchedPreSpecMarker` + 컨트롤러가 `mark` / 서비스가 `getDetail(번호, 회원)` / 서비스가 `SecurityContextHolder`에서 읽음 | 새 마커 (지은) | 공고 상세(FR-WATCH-01.4 `WatchedBidMarker`)와 같은 구조. 서비스·01.4 테스트 그대로, 01.5 컨트롤러 테스트는 연결 설정 2줄만(단언 그대로). 「정한 것」 14번에 적음 |

## 테스트 케이스 표 (2026-12-05 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | H2: 회사 10이 R26BD00271675 찜, 메모 「제안서 준비」, 찜한 사람은 같은 회사 다른 구성원 | 회사 10 회원으로 `mark` | `watched: true`, `memo: "제안서 준비"` |
| 2 | 경계 | 회사 10 찜, 메모 NULL | 〃 | `true`, `null` |
| 3 | 경계 | 회사 20만 찜 / 아무도 안 찜 | 회사 10 회원으로 `mark` | 둘 다 `false`, `null` |
| 4 | 정상 | 회사 10 찜이 포기(`gave_up_at` 있음), 메모 있음 | 〃 | `true`, 메모 그대로 |
| 5 | 경계 | 찜 행에 `pre_spec_no`와 `bid_no`가 둘 다 있음 | 〃 | `true` |
| 6 | 예외 | 비로그인(회원 null) | `mark(null, 상세)` | 상세 그대로(`false`·`null`), 찜 조회 안 함 |
| 7 | 정상 | 전체 흐름(H2·실제 서비스·보안): 회사 10이 찜 | 토큰을 붙여 `GET /api/pre-specs/%20r26bd00271675%20` | 200, `watched: true` (DB 번호로 찜을 찾음) |
| 8 | 예외 | 서비스가 404 / 400 | 토큰을 붙여 GET | 404 / 400, 마커·찜 조회 안 부름 |

앞 테스트 변경: 01.5 `PreSpecDetailControllerTest`에 `@Import(WatchedPreSpecMarker)`·`@MockitoBean WatchMapper` (연결 설정만, 단언 그대로, 지은 승인).

## 결과
테스트 10개 통과 (H2 마커 6 = 케이스 3을 둘로, 단위 1, 전체 흐름 1, 오류 2. 01.5 컨트롤러 7개는 연결 설정만) · 전체 2394 통과, spotlessCheck 통과(JDK 17) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 범위 밖 없음.
- 테스트 값은 `WatchApiTestBase` 시드 재사용 (회사 9001·9002, 사전규격 R26BD00271700). 케이스 표의 10·20·R26BD00271675와 다르지만 같은 규칙을 봄 (리뷰 확인).
