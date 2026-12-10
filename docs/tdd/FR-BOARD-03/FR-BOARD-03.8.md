# FR-BOARD-03.8 글 목록·관련 글 한 줄의 공고 요약

이슈 #1225 · PR #1232 (#1228 위에 쌓음) · 수용 기준 [BOARD.md 「FR-BOARD-03.8」](../../requirements/BOARD.md) · 커밋 Red 60cb0abc / Green 0c6f140f

## 빈틈 질문

- 글 목록 응답에 공고를 넣을지 → 대안: 한 줄에 `bid` 요약 / 화면이 줄마다 글 보기 호출 / 3차로 미룸. **첫째를 골랐다** (2026-12-10 지은, #1167 예진 질문 1). 목록 요청 한 번으로 칩을 그린다.
- `bid` 모양 → 대안: `{bidNoticeNo, title, status}` / 03.2 카드 7키 / 평평한 `bidNo`·`bidTitle`·`bidStatus`. **첫째를 골랐다** (2026-12-10 지은, #1167 질문 2). 칩에 필요한 것만, 키 이름은 03.2와 같다.
- 관련 글 `GET /api/bids/{bidNo}/posts`도 같은 목록 코드를 써서 함께 바뀐다 → 대안: 함께 / 관련 글은 빼기 / 03.7에 합치기. **함께** (2026-12-10 지은). BID-04 정한 것 1번(한 줄 모양 같음)을 지킨다.
- 키를 정확히 세는 기존 테스트(`PostListTest`·`BidRelatedPostsTest`) → 03.2와 같이 키 목록에 `bid`만 더한다 (수용 기준 2번).

## 테스트 케이스 표 (2026-12-10 지은 승인, 빠른 모드)

글은 SQL로 넣고 `bid_no`를 채운다. 공고는 `bid`·`bid_notice`를 SQL로 넣는다. 따로 적지 않으면 비로그인 요청이다.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 공고 A(`'000'` ACTIVE)를 붙인 글 → `GET /api/posts` | 그 줄 `bid` 키가 정확히 `bidNoticeNo`·`title`·`status`, 값은 A 번호·제목·`"ACTIVE"` | 1 |
| 2 | 정상 | 공고 없는 글 | `bid` 키는 있고 `null`. 기존 `PostListTest` 키 목록에 `bid`만 더함 (7개) | 2 |
| 3 | 경계 | 공고 A에 `'000'`·`'001'` (제목 다름) | `title`이 `'001'` 제목 | 3 |
| 4 | 경계 | `'000'` ACTIVE · `'001'` CANCELED | `status` `"CANCELED"` | 4 |
| 5 | 경계 | `bid` 행만 있고 `bid_notice` 없음 | `bid` `null` | 5 |
| 6 | 경계 (회귀 보호) | 두 차수 공고를 붙인 글 1개뿐 | `items` 1줄, `totalCount` 1 (지금도 통과, 구현의 차수 JOIN이 줄을 늘리지 않는지 지킨다. 12/10 지은) | 6 |
| 7 | 정상 | 공고 A를 붙인 글 → 목록과 `GET /api/posts/{id}` | 두 `bid`의 세 값이 같음 | 7 |
| 8 | 정상 | 공고를 붙인 글, 글쓴이 INACTIVE | `author.withdrawn` true, `bid` 그대로 | 8 |
| 9 | 정상 | 질문 글(공고 A, 제목에 「지역」) + 자유 글 → `?category=QUESTION&keyword=지역` | 남은 1줄에 `bid` | 8 |
| 10 | 정상 | 공고 A를 붙인 글 2개 → `GET /api/bids/{소문자·앞뒤 공백}/posts?size=1` 1쪽·2쪽 | 두 쪽 모두 `bid.bidNoticeNo`가 A 정리 값. 기존 `BidRelatedPostsTest` 키 목록에 `bid`만 더함 | 9 |

## 결과

새 테스트 10개(6번 회귀 보호) + 기존 키 목록 2곳 · 백엔드 전체 3383개 통과 · reviewer ✅ (반려 0) · 리팩터링 제안 1개(`PostListBid.of`로 빼기, 필수 아님) 적용 안 함 · 범위 밖 없음. 12/10 승인 뒤 6번을 「회귀 보호」로 표시했다 (처음부터 통과, 지은 승인).
