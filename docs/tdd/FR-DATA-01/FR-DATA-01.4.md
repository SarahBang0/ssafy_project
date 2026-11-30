# FR-DATA-01.4 받은 공고를 (공고번호, 차수)로 중복 없이 저장 (upsert)
이슈 #48 · PR #84 (#83 위에 쌓음) · 수용 기준 [DATA.md 「FR-DATA-01.4」](../../requirements/DATA.md) · 커밋 수용 기준 fe47efd·ffd0c7e / Red 1352f0f (+ b8d9d18 정리) / Green 64074a8

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 기준 브랜치 | A #83(04.2) 위에 쌓기 / B #83 머지 뒤 develop / C develop (04.2 없이) | A | `CleanedBidNotice`가 필요, 12/1 일정 (D-48 쌓기) |
| upsert SQL | A `INSERT … ON DUPLICATE KEY UPDATE` + `bid` `INSERT IGNORE` / B 자바에서 조회 후 INSERT·UPDATE / C `MERGE` | A | 운영 MySQL에서 한 문장, H2 MySQL 모드도 지원 |
| 입출력 | A `List<CleanedBidNotice>` → 저장·건너뛴 건수 / B 반환 없음 / C `G2bBidNotice`를 받아 안에서 정제 | A | 정제와 저장이 나뉘고 FR-DATA-05 `failed_count`가 바로 씀 |
| 롤백 테스트 | A `@SpringBootTest` + 일부러 DB 예외 / B `@MybatisTest`만 / C 가짜 매퍼 | A | 실제 `@Transactional` 동작을 확인 |

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 빈 DB, 새 공고 1건 | `save` | `bid` 1·`bid_notice` 1, ACTIVE, 칸 값 그대로(`is_renotice`·`raw_json`), `collected_at` = 시계, 저장 1·건너뜀 0 |
| 2 | 정상 | 같은 (번호, 차수) 있음, CANCELED | 바꿔서 나중 시각에 `save` | 행 수 그대로, 공고명·원문·`collected_at` 갱신, CANCELED 그대로 |
| 3 | 경계 | `'000'` 있음 | `'001'` 저장 | `bid_notice` 2·`bid` 1 |
| 4 | 경계 | `'000'`·`'0'` | 저장 | 다른 행 2개 |
| 5 | 경계 | 3건 목록 | 두 번 `save` | 행 수 같음 |
| 6 | 경계 | 목록 안 같은 (번호, 차수) 2개 | `save` | 1행, 나중 값 |
| 7 | 예외 | 정상 2 + 공고명 NULL 1 / 공고번호 NULL 1 | `save` | 2건 저장, 건너뜀 1, 예외 없음, WARN에 공고번호(없으면 순번) |
| 8 | 예외 | 기존 행 1 + [새 공고, `raw_json` NULL 공고] | `save` | DB 예외, 새 공고 없음·기존 행 그대로 |
| 9 | 경계 | 빈 목록 | `save` | 0·0, 행 없음 |

## 결과
테스트 11/11 통과 (전체 151) · 리뷰 ✅ 반려 0 · Green 중 결정 2개: H2 JSON 칸은 매퍼가 `FORMAT JSON`([D-49](../../decisions/D-49-테스트-H2-JSON-칸.md)), 커밋하는 저장 테스트가 02.1 테스트와 충돌해 `@AfterEach` 정리 추가(b8d9d18, 검증 그대로) · Red 검토에서 `ClockConfig` 빈 추가·순번 1부터 · 리팩터링 제안 2건: WARN 메서드 분리 안 함, `VALUES()` → 새 문법은 backlog · 범위 밖 없음
리뷰 반영 (#84 예진 11/30): `bid` 넣기를 `INSERT IGNORE` → `ON DUPLICATE KEY UPDATE`(90f5a7c) · 케이스 7 WARN 단언을 「목록 순번 7」로 조임(9079e77, Red 뒤 테스트 변경, 검증을 엄격하게, 지은 승인) · D-49 MySQL JSON 정리 저장 반영(507ff90). 테스트 151 통과.
