# FR-NOTI-04.2 끈 종류의 알림은 만들지 않기

이슈 #1253 · PR #1273 (#1271 위에 쌓음) · 수용 기준 [NOTI.md 「FR-NOTI-04.2」](../../requirements/NOTI.md) · 커밋 Red e47fa54e / Green 3a9e5cf1

## 빈틈 질문

- 어디서 거를지 → 대안: 저장 SQL(`insertIfAbsent`) 한 곳 / `NotificationWriter`에서 끈 목록을 읽어 건너뜀 / 알림 종류마다(Notifier 6곳). **저장 SQL 한 곳** (요구사항 정한 것 3번, 2026-12-10 지은). 6종류 모두 `NotificationWriter.saveAll` → `insertIfAbsent`를 지난다.
- 다시 켤 때 → 다음 회차부터 아직 조건에 맞는 사건은 알린다 (정한 것 4번, 2026-12-10 지은).

## 테스트 케이스 표 (2026-12-10 지은 승인, 빠른 모드)

H2, `NotificationWriter.saveAll`로 저장, 끈 행은 SQL로 넣는다.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | A가 `WATCH_DEADLINE`을 끔, A·B에게 D-3 두 건 한 번에 저장 | B 것만 생김, 돌려준 건수 1 | 1 |
| 2 | 회귀 보호 | A가 `COMMENT_NEW`만 끔, A에게 `WATCH_DEADLINE` 저장 | 생김, 건수 1 | 2 |
| 3~8 | 정상 | 6종류 각각 그 종류를 끈 회원에게 저장 (값 6개) | 건수 0, 행 없음 | 3 |
| 9 | 회귀 보호 | A가 받은 `WATCH_DEADLINE` 알림이 있는데 그 뒤 끔 | 알림 행 남고 안 읽은 수 1 | 4 |
| 10 | 정상 | 끈 동안 저장(0건) → 켬 → 같은 `target_key`로 다시 저장 | 생김, 건수 1 | 5 |

## 결과

테스트 10개 추가(2·9번 회귀 보호, 2번은 Red에서 처음부터 통과해 표시), 알림 쪽 176 통과 · 전체는 PR CI (PC 메모리 부족) · 리뷰 ✅ (반려 0) · 리팩터링 제안 없음 · 범위 밖 없음 · 바뀐 것은 `insertIfAbsent` 조건 한 곳, 6종류 모두 이 SQL만 지남 (리뷰 grep)
