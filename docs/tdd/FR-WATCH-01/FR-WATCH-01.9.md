# FR-WATCH-01.9 공고 상세 `watchId`
이슈 #1601 · PR #1614 · 수용 기준 [WATCH.md 「FR-WATCH-01.9」](../../requirements/WATCH.md) · 커밋 Red 78cba88f / Green 6f0dfbc0 · 케이스 표 승인 뒤 끝까지 이어서

## 빈틈 질문 (케이스 표 전, 2026-12-17)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 이미 담긴 항목을 화면이 어떻게 알게 할까 | 상세에 `watchId` / 상세에 담긴 제목 목록 / 그대로 두기 | 상세에 `watchId` | D-109 |
| 사전규격 상세에도 넣을까 | 넣기 / 안 넣기 | 안 넣기 | 요청이 공고 상세뿐이다 |

## 테스트 케이스 표 (2026-12-17 승인)
| # | 분류 | 상황 | 기대 | 위치 |
|---|---|---|---|---|
| 1 | 정상 | 찜한 공고, 메모 있음 (다른 회사도 찜함) | `watchId`에 우리 회사의 찜 번호, `watched`와 `memo`는 그대로 | `WatchedDetailIdTest` |
| 2 | 경계 | 찜했지만 메모 없음 | `watchId`는 있고 `memo`만 `null` | `WatchedDetailIdTest` |
| 3 | 정상 | 로그인했지만 찜 안 함 | `watchId: null`, `watched: false` | `WatchedDetailIdTest` |
| 4 | 예외 (권한) | 다른 회사만 찜함 | `watchId: null` (남의 찜 번호가 나가지 않음) | `WatchedDetailIdTest` |
| 5 | 경계 | 포기한 찜 | `watchId`가 그대로 나옴 | `WatchedDetailIdTest` |
| 6 | 경계 | 비로그인 | `watchId: null`이고 찜을 조회하지 않음 | `WatchedDetailIdTest` |
| 7 | 경계 | 응답 모양 | 키 24개에 `watchId` 포함, `null`이어도 키가 남음 | `BidDetailControllerTest` (기존 고침, 승인받음) |

## 결과 (2026-12-17)
- 테스트: 새 6개 + 기존 키 테스트 23→24. Red에서 번호가 나와야 하는 3개(1·2·5)가 `null`이라 실패. 3·4·6·7은 칸만 생기면 통과. 백엔드 전체 4,044 통과 · `spotlessCheck` 통과.
- 구현: `BidDetail`에 `watchId`(memo 다음)와 `withWatchId`. `WatchedBidMarker`가 이미 읽던 찜 `id`를 싣는다. 쿼리·테이블은 그대로.
- 리뷰: 리뷰 에이전트는 돌리지 않고 구현한 세션이 diff를 확인함. Red 이후 테스트 변경 없음, 범위 밖 0.
