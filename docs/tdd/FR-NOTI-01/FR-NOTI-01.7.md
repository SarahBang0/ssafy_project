# FR-NOTI-01.7 정기 실행

이슈 #852 · PR #944 (#942 위에 쌓음) · 수용 기준 [NOTI.md 「FR-NOTI-01.7」](../../requirements/NOTI.md) · 커밋 Red `b4faa127` / Green `c37fe8ac` · `--fast`

## 빈틈 질문

- 새로 물을 빈틈 없음 (정한 것 10과 수용 기준이 자세함). 12/08 지은 님이 「01.7·BID-06까지 빠른 모드로 끝까지, 표 승인 없이」로 정함.
- 정한 것(작은 선택): 클래스는 `NotificationScheduler`(`notification/scheduler`), DATA-10.3 `PreSpecLinkScheduler`와 같은 모양. 01.4 `WatchChangeNotifier.run()`은 변경·취소를 합친 건수라 INFO 한 줄에서 「변경·취소」 하나로 적는다. 예외가 난 종류는 INFO 줄에 `실패`로 적는다.

## 테스트 케이스 표

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | `run()` 메서드 | 어노테이션 확인 | `@Scheduled(cron = "0 40 0/2 * * *", zone = "Asia/Seoul")`, cron 말고 `fixedDelay`·`initialDelay` 없음 (기동 즉시 실행 없음) | 1 |
| 2 | 정상 | 클래스 | 어노테이션 확인 | `@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")` | 1 |
| 3 | 정상 | 알림 4종 모두 정상 | `run()` | 01.2 → 01.3 → 01.4 → 01.6 순서로 한 번씩 호출 | 2 |
| 4 | 예외 | 01.3이 `RuntimeException` | `run()` | 01.4·01.6도 호출, WARN 한 줄, `run()`은 예외 없음 | 2 |
| 5 | 정상 | 각 1·2·3·4건 | `run()` | INFO 한 줄에 종류별 건수 (연결 1 · 마감 2 · 변경·취소 3 · 맞춤 4) | 3 |
| 6 | 예외 | 4번 상황 | `run()` | INFO 한 줄은 그대로 남고 마감 칸은 `실패` | 2·3 |

## 결과

- 테스트 6개 추가 (Mockito·어노테이션 검사), 전체 2,776개 통과·포맷 검사 통과. 리뷰 ✅, 반려 0회.
- 운영 순서: 수집 :00 → 사전규격 연결 :20 → 알림 :40 (2시간마다, 같은 `collect.schedule.enabled`).
- 리팩터링 제안 2개(cron 값 상수로 모으기, 로그 라벨을 한 곳에)는 안 함: 다른 스케줄러도 각자 cron을 두는 모양이라 맞춤.
- 범위 밖: 없음.
