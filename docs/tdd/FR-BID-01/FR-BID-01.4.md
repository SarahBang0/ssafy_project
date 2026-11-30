# FR-BID-01.4 홈 응답 조립
이슈 #89 · PR (미정) · 수용 기준 [BID.md 「FR-BID-01.4」](../../requirements/BID.md) · 커밋 수용 기준 831ed12 / Red f1c72c9 / Green c964f4e

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| `+09:00` 문자열 | A `LocalDateTime` 그대로, 문자열 확인은 01.5 / B 01.4에서 JSON(@JsonTest)으로 확인 / C 01.4에서 문자열로 변환 | A | #96 `JacksonConfig`가 이미 변환, 변환을 한 곳에만 둠 (수용 기준 한 줄을 01.5로 옮김) |
| 상한·시각 전달 | A 상한 6만 넘김으로 고침 / B 01.4가 시각도 계산(01.2·01.3 수정) / C 그 줄 지움 | A | 시각 계산은 01.2·01.3 조회 서비스가 이미 맡음, B는 열린 PR #112·#118 코드를 고쳐야 함 |

작은 선택 (알림): `HomeService.getHome()` → `bid/dto/HomeResponse`·`HomeSectionResponse`·`BidSummary`, 의존 3개(`CollectLogMapper`·`TodayBidReader`·`ClosingSoonBidReader`)는 Mockito 가짜.

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 오늘 구역에 공고 행 1개 (공고번호·차수·제목·수요기관·추정가격·배정예산·마감·종류 채움) | `getHome()` | 카드 10필드가 행 값 그대로, `watched` false, `score` 없음 |
| 2 | 경계 | 추정가격 1원·배정예산 0원 행, 둘 다 NULL 행 | 〃 | 1·0 그대로, NULL은 null |
| 3 | 경계 | 수요기관·공고종류·마감 모두 NULL 행 | 〃 | 세 필드 null (예외 없음) |
| 4 | 경계 | 낙찰방법코드 `낙030005` / `낙030002` / NULL 행 3개 | 〃 | `isNegotiation` true / false / false |
| 5 | 정상 | 기준 시각 12/03 10:00, 오늘 전체 48(카드 6), 마감 임박 전체 23(카드 6) | 〃 | `collectedAt` 12/03 10:00, `totalCount` 48·23 |
| 6 | 예외 | 기준 시각 없음, 두 구역 카드 있음 | 〃 | `collectedAt`만 null, 두 구역 정상 |
| 7 | 예외 | 두 구역 모두 0건 | 〃 | 두 구역 `totalCount` 0, 빈 목록 |
| 8 | 정상 | (가짜 조회) | 〃 | 두 조회 서비스가 각각 `read(6)`으로 한 번씩 |
| 9 | 경계 | 같은 공고가 두 조회 결과에 모두 | 〃 | 두 구역에 모두 담김 |

## 결과
테스트 10개 통과 (케이스 1을 값·필드 수 두 테스트로 나눔, 전체 208, JDK 17 spotlessCheck 통과) · 리뷰 ✅ 반려 0 · 리팩터링 제안(카드 변환을 서비스·매퍼로)은 변환이 하나뿐이라 미적용, FR-BID-02에서 다시 봄 · 범위 밖 없음. 협상 코드는 `BidSummary.NEGOTIATION_CODE`, 상한은 `HomeService.SECTION_LIMIT`. Mockito `LENIENT`(기본값 스텁을 `@BeforeEach`에 둠).
