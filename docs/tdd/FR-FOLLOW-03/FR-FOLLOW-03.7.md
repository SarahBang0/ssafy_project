# FR-FOLLOW-03.7 기관 새 공고 알림 만들기
이슈 #1265 · PR #1320 (03.5·03.6 브랜치를 합친 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-03.7」](../../requirements/FOLLOW.md) · 커밋 Red f9ecfec4 / Green 751a58f8 · 빠른 모드

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은 님이 FOLLOW-03 서버를 끝까지 돌린 뒤 PR 전에 한 번에 승인하기로 해서(12/10), 새로 물을 빈틈은 없었다. 빈틈은 /req에서 정한 것 8~13번으로 닫혔다.

작은 선택: 맞춤 새 공고 알림(`MatchNewBidNotifier`, NOTI-01.6)과 같은 모양으로 `notification/service/AgencyNewBidNotifier.run()` → 만든 건수. 대상 (회원, 공고) 쌍은 매퍼 SQL 하나(`AgencyNewBidMapper`)로 고른다 — 새 공고(최근 4시간 첫 수집) × 최신 차수 수요기관 코드 = `agency.code` × `agency_follow` × ACTIVE 회원 × `bid.created_at > agency_follow.created_at`. 저장은 기존 `NotificationWriter.saveAll`(끈 회원 거르기·`insertIfAbsent`). 시계는 주입(고정 2026-12-10 10:00 KST).

## 테스트 케이스 표 (2026-12-10, PR 전 한 번에 승인)
| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 06:00:00(정각)에 처음 수집된 공고 B1, 최신 차수 수요기관 = 내가 팔로우한 A1 (팔로우는 그 전) | `AGENCY_NEW` 1건 (`target_key`·`link_id` = B1), 반환 1 | 1 |
| 2 | 경계 | 05:59:59에 처음 수집된 공고, 정정 차수만 오늘 들어온 공고(첫 수집은 어제), 최신 차수가 취소공고인 공고 | 0건 | 2 |
| 3 | 경계 | 수요기관 코드 NULL·`''`인 공고, 팔로우하지 않은 기관 공고, 코드 대소문자만 다른 공고(`a1` vs `A1`) | 0건 | 3 |
| 4 | 경계 | 공고 첫 수집 = 팔로우 시각 / 1초 앞 / 1초 뒤 (세 회원) | 1초 뒤 회원만 1건 | 4 |
| 5 | 예외 | 팔로우한 회원이 INACTIVE | 0건 | 5 |
| 6 | 정상 | A1 새 공고 3건, 한 회원이 A1·A2 팔로우하고 A2 새 공고 1건, 두 회원이 A1 팔로우 | 회원·공고마다 한 건 (합계 대로) | 6 |
| 7 | 정상 | 같은 시각으로 두 번 실행 | 두 번째 반환 0, 행은 그대로 | 7 |
| 8 | 정상 | 같은 공고에 그 회원의 `MATCH_NEW`가 이미 있음 | `AGENCY_NEW`도 1건 | 8 |
| 9 | 예외 | `AGENCY_NEW`를 끈 회원 | 0건 (다른 회원은 받음) | 9 |
| 10 | 경계 | 새 공고 없음 / 팔로우 없음 | 0, 예외 없음 | 10 |

저장·계산이라 경계와 실패까지 둔다 (D-70). 10개.

## 결과 (2026-12-10)
- 테스트: 새 11개 (통합 `AgencyNewBidNotifierTest`, 표 #10 「새 공고 없음 / 팔로우 없음」을 두 테스트로 나눔 — 한 테스트에 두 경우가 섞이지 않게). Red에서 11개 모두 실패(`run()` 미구현). `AgencyNewBidNotifierTest`·`MatchNewBidNotifierTest` 18 통과, `spotlessCheck` 통과(첫 실행은 PC 메모리 부족으로 시스템이 멈춰 다시 돌림). 백엔드 전체는 03.8에서.
- 구현: `AgencyNewBidNotifier.run()` — KST 시계 초 단위, 4시간 전부터. `AgencyNewBidMapper.findTargets` SQL 하나로 (회원, 공고) 쌍: 최근 4시간 첫 수집 × 최신 차수(`MAX(bid_ord)`, 취소 제외, 코드 NULL·`''` 제외) × `agency`(코드 `CAST(… AS BINARY(80))` 비교, `AgencyMapper.xml` 선례) × `agency_follow`(`b.created_at > f.created_at`) × ACTIVE 회원. 저장은 `NotificationWriter.saveAll`.
- 정한 것: `bid_notice.demand_agency_code`는 테이블 기본 콜레이션(대소문자 무시)이라 MySQL에서 `rf37a1`=`RF37A1`이 될 수 있어 바이트 비교로 했다. 길이 없는 `BINARY`는 H2에서 1바이트로 잘려 `BINARY(80)`.
- 리뷰: ✅ 승인, 반려 0, Red 이후 테스트 변경 없음, 범위 밖 0. 참고: `bid.created_at` 인덱스 없음·CAST로 코드 인덱스 못 씀 — 4시간분·팔로우 수가 작아 지금은 괜찮음 (backlog). 리팩터링 제안 2개(4시간 창 계산 공통화, 매퍼 주석 문구)는 적용 안 함.
- MySQL에서는 직접 돌려 보지 않았다 (H2만). 12/11 배포 때 확인.
