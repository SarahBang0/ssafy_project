# FR-DATA-10.1 「사전규격 ○일 먼저 공개」 값
이슈 #839 · PR #870 · 수용 기준 [DATA.md 「FR-DATA-10.1」](../../requirements/DATA.md) · Red `d83b2ecb` / Green `c9d86079` · `--fast` (지은 12/07 「DATA-10.1~10.5 순서대로 쌓은 브랜치로 자동 진행, PR은 마지막에 한 번에 승인」)

## 빈틈 질문 (케이스 표 전, 2026-12-07)
수용 기준(정한 것 2·8·14번, 10.1 기준 1~5)이 경계·빈 값·시간대·기존 테스트 처리까지 정해 두어 사람에게 물을 빈틈은 없었다. 지휘자가 정한 것 (다르게 하려면 말해 주세요):
- 계산은 순수 로직(`PreSpecLeadDays` 같은 작은 계산기)과 읽기(새 매퍼 쿼리: 그 공고 000 행의 `raw_json`·`noticed_at`, 사전규격 `registered_at`)로 나눠, 경계는 계산기 단위 테스트에서만 본다 (D-70: 같은 규칙은 한 곳에서).
- `raw_json`에서 `bfSpecRgstNo`를 꺼내는 일은 Java(Jackson)에서 한다 (H2·MySQL JSON 함수 차이를 피하려고, DATA-10.2의 쉼표 나누기와 같은 이유).

## 테스트 케이스 표 (2026-12-07, `--fast`)
| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 (계산기) | 사전규격 등록 2026-09-07 10:00, 000 공고 2026-09-21 09:00 (R26BK01736987 실측) | 번호 `R26BD00271850`, 일수 14 |
| 2 | 경계 (계산기) | 등록 2026-09-06 23:59 → 공고 2026-09-07 00:01 / 같은 날 09:00 → 18:00 | 1 / 0 |
| 3 | 경계 (계산기) | 등록이 공고보다 늦음 (일수 음수) | 번호만, 일수 `null` |
| 4 | 경계 (계산기) | `registered_at` `null` / `noticed_at` `null` | 번호만, 일수 `null` |
| 5 | 경계 (계산기) | 000 행 없음 / `raw_json`에 `bfSpecRgstNo` 없음 / `""` / `pre_spec`에 그 번호 없음 | 둘 다 `null`, 예외 없음 |
| 6 | 정상 (H2 매퍼) | 공고 000(`raw_json`에 `bfSpecRgstNo`)·001 정정, `pre_spec` 행 있음 | 000 행의 `raw_json`·`noticed_at`과 사전규격 `registered_at`을 읽는다 (001 값이 아님) |
| 7 | 정상 (서비스) | 상세 서비스가 위 값을 붙인다 | `BidDetail.preSpecNo`·`preSpecLeadDays` 채워짐, 없으면 `null` |
| 8 | 정상 (컨트롤러) | `GET /api/bids/{bidNo}` | `data.preSpecNo`·`data.preSpecLeadDays` 키가 있고 값이 `null`이어도 남음, 키 22개 |
| - | 기존 테스트 | `BidDetailControllerTest`·`BidDetailTest`·`BidDetailServiceTest`의 키 개수·생성자 | Red 커밋에서만 키 20→22·생성자 인자 추가, 다른 확인 값은 그대로 (수용 기준 5번) |

## Red 메모 (2026-12-07)
- 처음부터 통과 3개: 컨트롤러 케이스 8 두 개(record에 칸을 더한 껍데기만으로 JSON에 키가 생김)와 서비스 「000 행 없으면 `null`」(Red 서비스가 늘 `null`). 칸 추가가 곧 시그니처라 Red에서 실패시킬 수 없어 그대로 둔다 (지휘자 판단, 다르게 하려면 말해 주세요).
- 기존 테스트 수정(수용 기준 5번, 생성자·키만): `BidDetailControllerTest`(인자 `null, null`, 키 20→22, 새 케이스 1), `BidDetailServiceTest`(`@Mock PreSpecLeadMapper`), `BidDetailAgencyCodeTest`(생성자 인자 하나 — 5번 목록에 없던 파일이지만 같은 생성자 변경이라 같은 방식).

## 결과
새 테스트 15개(계산기 10 · 매퍼 H2 3 · 서비스 2) + 컨트롤러 1, 처음부터 통과 3개(Red 메모). 전체 백엔드 2,662 통과·spotlessCheck 통과 · 리뷰 ✅ 반려 0회 · 리팩터링 제안 3개(예외 범위 좁히기, `PreSpecLead.EMPTY`, `with…` 인자 복사)는 적용 안 함 · 범위 밖 없음
