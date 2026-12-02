# FR-PLAN-01.1 보드 조회 뼈대 (공고 찜)
이슈 #332 · PR #362 · 수용 기준 [PLAN.md 「FR-PLAN-01.1」](../../requirements/PLAN.md) · 결정 D-26·D-30·D-37 · 커밋 Red 36b3877 / Green 29c22bd · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
수용 기준 9줄과 PLAN 정한 것 15·19번, 07 「찜·보드」 절이 응답 모양·회사 단위·포기 제외·데이터 이상 처리를 정했다. 코드 자리는 사람에게 물었고, 나머지는 지휘자가 정해 케이스 표와 함께 승인받았다:
| 빈틈 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 보드 API 코드를 둘 패키지 | ① 새 `plan` 패키지 ② `watch` 패키지 안 ③ `plan` 패키지 + WARN 쿼리까지 따로 | ① 새 `plan` 패키지(controller·service·mapper·dto). 비정상 찜 WARN 쿼리는 `WatchListMapper.findBidWatchesWithoutNotice`를 다시 쓴다 (사람이 고름) | API 경로·요구사항 이름과 맞고 `watch` 패키지가 더 커지지 않는다. 같은 SQL을 두 곳에 두지 않는다 |
| 체크리스트 완료·전체 수를 가져오는 방식 (수용 기준 5번) | - | 보드 쿼리 하나에서 `plan_checklist_item`을 찜별로 집계해 붙인다 | 「카드마다 쿼리를 날리지 않고 한 번의 집계」 |
| 공고 행과 비정상 찜 (수용 기준 4·7번) | - | 최신 차수 `bid_notice`와 INNER JOIN(`BidNoticeMapper.latestOrdOnly` include). 사전규격 찜(`bid_no` NULL)과 공고 행 없는 찜이 함께 빠진다 | WATCH-03.1과 같은 규칙 |
| 칸 안 순서 | - | 임시로 `watch.id` 내림차순 (01.2가 3그룹 정렬로 바꾼다) | 수용 기준 범위 밖에 「임시 순서도 괜찮다」 |
| 브랜치 | - | `develop`에서 만든다. 요구사항 PR #353과 독립 | 겹치는 파일이 없다 |

## 테스트 케이스 표 (2026-12-02 승인)
H2: 회사 9001(김철수·이영희), 9002(박민수). 공고 R26BK01736987(차수 000·001, 001이 최신이고 제목·마감이 다름)

| # | 분류 | 상황 (Given) | 기대 (Then) |
|---|---|---|---|
| 1 | 정상 | 김철수 회사 공고 찜 1, 항목 4개 중 2개 완료 | 200 `data` 키는 `items`·`collectedAt`만(`page`·`size`·`totalCount` 없음). 항목 12개 필드, `stage NOTICE`, `targetType BID`, `bidNoticeNo`, `preSpecNo null`, 제목·기관·`closeAt`은 001 차수 값, `checklistDone 2`·`checklistTotal 4` |
| 2 | 정상 | 9001(김철수 찜 1, 이영희 찜 1) + 9002 찜 1 | 김철수에게 9001 것 2장(이영희 찜 포함), 9002 것 없음. `watch.id` 내림차순 (임시, 01.2가 바꿈) |
| 3 | 정상 | 포기한 찜 + 정상 찜 | 포기한 찜은 빠짐. `gave_up_at`을 NULL로 되돌리면 다시 나옴 |
| 4 | 정상 | `PREP` 단계 찜, 수요기관명 없는 공고 | `stage PREP`, `demandAgencyName null` |
| 5 | 경계 | 찜 3장: 항목 0개 / 1·3 / 4·4 | 각각 `0·0`, `1·3`, `4·4`. 보드 쿼리는 카드 수와 관계없이 1번 (매퍼 호출 횟수로 확인) |
| 6 | 경계 | 찜 0장 | 200 `items []` + `collectedAt` |
| 7 | 예외 | `bid_notice` 없는 찜 + 정상 찜 | 500 아님, 정상 찜만 나옴. WARN 로그에 `watchId`·`bidNo` |
| 8 | 정상 | 성공 수집 있음 / 없음 | `collectedAt` = 마지막 성공 끝 `+09:00` / `null` |
| 9 | 정상 | 사전규격 찜, 마감 지난·취소 공고 찜 | 사전규격은 안 나옴 (01.3 전). 마감·취소 공고는 나오고 `closed`·`canceled` `false` (임시, 01.2) |
| 10 | 예외 (회귀 보호) | 헤더 없음 / 잘못된 토큰 | 401 `UNAUTHORIZED` (`/api/**` 기본 차단이라 처음부터 통과) |

## 결과
테스트 12/12 통과 (10번 회귀 보호 2개는 처음부터 통과, 백엔드 전체 916) · Green 1회 · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음
- 보드 쿼리 한 번: `watch` ⋈ 최신 차수 `bid_notice`(`latestOrdOnly` include) ⟕ `plan_checklist_item` 찜별 집계 서브쿼리(`COUNT(*)`·`SUM(CASE WHEN done …)`, `COALESCE` 0). INNER JOIN이라 사전규격 찜과 공고 행 없는 찜이 함께 빠진다
- 비정상 찜 WARN은 `WatchListMapper.findBidWatchesWithoutNotice`를 다시 쓴다. 보드는 쪽이 없어 요청마다 남긴다 (내 찜은 1쪽일 때만)
- Red에 `plan` 껍데기(컨트롤러·서비스·매퍼 인터페이스·DTO)를 넣었다: 5번의 `@MockitoSpyBean PlanBoardMapper`가 인터페이스를 필요로 해서. `WatchApiTestBase`는 다른 패키지에서 상속하려고 가시성만 `public`/`protected`로 올렸다
- MySQL 8은 읽어서만 확인했다 (`SUM` DECIMAL → int, `FALSE` → boolean, `ONLY_FULL_GROUP_BY` 위반 없음)
