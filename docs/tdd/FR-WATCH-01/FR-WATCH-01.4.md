# FR-WATCH-01.4 공고 상세 `watched`·`memo`
이슈 #280 · PR (미정) (01.3 #316 위에 쌓음) · 수용 기준 [WATCH.md 「FR-WATCH-01.4」](../../requirements/WATCH.md) · 커밋 Red 5c7f7e5 / Green f5c4570 · `--fast` · **지은 리뷰 필수** (`bid` 패키지 변경)

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 5줄이 응답·번호 정리·400/404 때 조회 0번을 정했다. 지휘자가 정하고 케이스 표와 함께 승인받은 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 조회 시점 | 상세를 찾은 뒤(번호 정리 포함)에만 그 회사 찜을 한 번 조회한다. 400·404면 조회 0번 | 수용 기준 5번 |
| 코드 자리 | 01.3과 같은 방식: `BidDetailController`가 `@AuthenticationPrincipal AuthMember`를 받아 `WatchedBidMarker`에 상세를 넘긴다. `BidDetailService`는 고치지 않는다. `BidDetail`에 `withWatch(watched, memo)`를 더한다 | 01.3 Green에서 바로잡은 방식(컨트롤러 + 표시기)을 그대로 따른다. 서비스가 예외를 던지면 표시기까지 가지 않아 조회 0번이 저절로 지켜진다 |
| 브랜치 | 01.3(#316) 위에 쌓는다 | 같은 `WatchedBidMarker`·`WatchMapper`를 고친다 |
| 기존 슬라이스 테스트 | `BidDetailControllerTest`(`@WebMvcTest`)의 `@Import`에 `WatchedBidMarker`, `@MockitoBean WatchMapper` 한 줄 (2줄). Red와 같은 `test:` 커밋이 아니라 따로 | 01.3 때 2026-12-02 승인한 결정 그대로 |
| `BidCategoryControllerTest` (Green 중 발견, 2026-12-02 결정) | 같은 2줄을 더한다 | 분류 목록과 상세의 경로 충돌을 보려고 `BidDetailController`를 같이 올리는 슬라이스라 5건이 깨졌다. 대안: 상세 컨트롤러가 표시기를 `ObjectProvider`로 받기(운영 코드를 테스트에 맞춰 비틂, 설정이 틀려도 조용히 빠짐) / 이 테스트에서 상세 컨트롤러 빼기(경로 충돌 확인이 사라짐) |

## 테스트 케이스 표 (2026-12-01 승인)
H2: 회사 9001(김철수 OWNER·이영희 MEMBER), 9002(박민수). 공고 A(최신 차수 있음)

| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 | 김철수 회사 찜 + 메모 | `watched: true`, `memo` 그 값 |
| 2 | 정상 | 찜 + 메모 없음 | `true`, `memo: null` |
| 3 | 정상 | 찜 없음 / 다른 회사(9002)만 찜 / 비로그인 | `false`, `memo: null` (키는 있음) |
| 4 | 경계 | 소문자·앞뒤 공백 경로로 찜한 공고 조회 | `watched: true`, 메모 그대로 |
| 5 | 정상 | 포기한 찜 | `true`, `memo` 그대로 |
| 6 | 예외 | 공백뿐인 번호(400) / 없는 번호(404), 로그인 | 오류 그대로, `watch` 매퍼 호출 0번 |
| 7 | 예외(회귀) | 잘못된 토큰 | 401 |
| 8 | 회귀 | 기존 상세 테스트 | 그대로 |
| 9 | 회귀 (2026-12-02 승인, Green 중 추가) | 지은의 `BidDetailControllerTest`·`BidCategoryControllerTest` 슬라이스에 표시기 `@Import` + `@MockitoBean WatchMapper` | 기존 테스트 뜻 그대로 통과 (비로그인은 표시기가 그대로 돌려줌). 고침은 `test:` 커밋 3eb900f로 따로 |

## 결과
테스트 10/10 통과 (케이스 1·2·4·5 실패 4건 → 통과, 케이스 3·6·7은 처음부터 통과: 3은 지금 동작과 같고, 6은 조회가 아직 없었고, 7은 회귀 보호) · 전체 861 · spotless 통과 · Green 1회 (`BidCategoryControllerTest` 5건 깨짐 → 결정 뒤 통과) · 리뷰 ✅ 반려 0
- 새 매퍼 `findMemoByCompanyAndBidNo`는 `id, memo`를 같이 고른다. `memo`만 고르면 메모가 NULL인 찜의 행이 MyBatis에서 null로 읽혀 찜이 아닌 것처럼 보인다 (케이스 2가 지킨다)
- 400·404는 서비스가 표시기 앞에서 던져 `watch` 조회 0번 (케이스 6, `verifyNoInteractions`)
- 리뷰 참고 반영: 07 API 문서의 「지금은 늘 `false`·`null`」 문구를 01.3(홈·검색 카드, `7d6efc4`)과 01.4(상세 필드표·선택 인증 설명·찜 필드 절, `d7ea8c3`)로 나눠 고쳤다
- 리팩터링 제안 미적용: `row == null ? null : row.memo()`가 `row != null`을 두 번 본다 (동작은 맞음). 표시기 이름이 `WatchedBidMarker`인데 상세에서는 메모도 채운다 (01.3과 모양을 맞춤)
