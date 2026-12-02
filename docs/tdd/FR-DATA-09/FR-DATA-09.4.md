# FR-DATA-09.4 중복 없이 저장 (upsert)
이슈 #326 · PR (미정, 09.3 위에 쌓음) · 수용 기준 [DATA.md 「FR-DATA-09.4」](../../requirements/DATA.md) · 커밋 Red (미정) / Green (미정) · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 수집 시각: 주입한 시계가 UTC면? | A 공고처럼 시계 그대로 / B 시계와 상관없이 KST로 바꿈 / C backlog | A | 앱 시계는 `ClockConfig`가 Asia/Seoul, 공고 01.4와 같음 |
| 다시 받은 값이 NULL이면 | A 빈 값도 그대로 덮음 / B `bid_notice_nos`만 있던 값 유지 / C 모든 칸 있던 값 유지 | B (지은) | 한 번 나온 본공고 연결이 사라져 맞춤 목록에 다시 보이지 않게 |
| 결과 타입 | A 새 `PreSpecSaveResult` / B 공고 `SaveResult` 재사용 / C `global`로 옮김 | A | 정한 것 5번 (공고 코드 안 고침, 재사용 목록에 없음) |

## 테스트 케이스 표 (2026-12-02 승인, `@SpringBootTest` H2, 시계 고정 KST)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 빈 DB, 사전규격 1건 (`bid_notice_nos` NULL), 시계 12-02 10:00 | `save` | 행 1, 칸 값 넣은 대로, `collected_at` 12-02 10:00, 결과 저장 1·건너뜀 0 |
| 2 | 정상 | A 행 있음 (사업명 「원래」, `bid_notice_nos` NULL, 수집 09:00) | A를 사업명 「바뀜」·`bid_notice_nos` "R26BK01"·원문 바뀜으로, 시계 11:00 `save` | 행 1 그대로, 사업명·원문·`bid_notice_nos`·`collected_at` 11:00 갱신 |
| 3 | 경계 | A 행 `bid_notice_nos` "R26BK01" | A를 `bid_notice_nos` NULL·사업명 「바뀜」으로 `save` | `bid_notice_nos` "R26BK01" 유지, 사업명 「바뀜」 |
| 4 | 경계 | 빈 DB, 2건 목록 | 같은 목록 두 번 `save` | 행 2 |
| 5 | 경계 | 한 목록 안에 A 두 번 (사업명 「앞」 → 「뒤」) | `save` | 행 1, 사업명 「뒤」 |
| 6 | 예외 | 정상 2건 + 사업명 NULL 1건 | `save` | 저장 2·건너뜀 1, 예외 없음, WARN에 그 사전규격번호 |
| 7 | 예외 | 3건 중 2번째가 사전규격번호 NULL | `save` | 건너뜀 1, WARN에 「목록 순번 2」 |
| 8 | 예외 | B 행 있음 (「원래」), 목록 = 새 A + B(원문 NULL → NOT NULL 위반) | `save` | DB 예외, A 행 없음, B 「원래」 그대로 (롤백) |
| 9 | 경계 | A 행 + A를 가리키는 `watch` 행 | A 다시 `save` | 예외 없음, `watch` 행(id·상태·메모) 그대로, A 갱신 |
| 10 | 경계 | 빈 목록 | `save` | 저장 0·건너뜀 0, 행 없음 |

## 결과
(미정)
