# FR-BID-03.2 상세 객체 변환 `BidDetail`
이슈 #137 · PR #173 · 수용 기준 [BID.md 「FR-BID-03.2」](../../requirements/BID.md) · 커밋 수용 기준 084f4c3 / Red 96acf93 (+ e75c8b0 서식만) / Green deb31dd · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
새로 물을 빈틈 없음. 필드·값·NULL·1원·직찰·취소·원문 링크·`watched`/`memo`는 수용 기준과 「정한 것」 6~12번이 정함. 구조만 작은 선택으로 알림.

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| (작은 선택) 첨부 한 줄 타입 | `bid/dto` record `BidAttachment(fileName, url)` / `Map` | record | 03.5가 같은 타입을 채움, 응답 키 고정 |
| (작은 선택) 테스트의 `BidNotice` 만들기 | 샘플 → `clean` → 도우미가 필드 채움(`ReflectionTestUtils`) / H2 저장 후 조회 | 도우미 | 변환만 보는 단위 테스트, `HomeServiceTest`와 같은 방식. 취소 `status`는 직접 넣음 |
| (명세에 없음) 첨부 `null` | 다루지 않음 | - | 03.3이 reader 결과(늘 목록)를 넘김 |
| (리뷰에서 확인) `@JsonProperty("isNegotiation")` | - | - | 직렬화 키 확인은 03.4 |

## 테스트 케이스 표 (2026-12-01 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 샘플 R26BK01736987 `001` 정제 | `from(공고, [], null)` | 차수 `001`, `closeAt` 2026-11-11T10:00, 추정 1401818182(Long), 배정 1553562760, `contractMethod` 일반경쟁, `awardMethodName` 「협상에의한계약-협상에 의한 낙찰자 결정(SW사업)」, `status` "ACTIVE", 제목·기관명·공고종류·개찰일시는 정제 값 그대로 |
| 2 | 정상 | 낙찰방법코드 `낙030005` / `낙030002` / NULL 공고 3개 | `from` | `isNegotiation` true / false / false |
| 3 | 경계 | 샘플 R26BK01774739 (추정·배정 1원) | `from` | 추정 1, 배정 1 그대로 |
| 4 | 경계 | 기관명·계약방법·낙찰방법·개찰일시·마감·공고종류·원문 링크 모두 NULL | `from` | 그 칸들만 null, 예외 없음 |
| 5 | 경계 | 샘플 직찰 R26BK01774551 | `from` | `closeAt`·`openAt` 둘 다 2026-11-04T14:30 |
| 6 | 경계 | 샘플 취소 R26BK01766517 `002` + `status` CANCELED | `from` | `status` "CANCELED", `closeAt` 2026-10-23T18:00 (개찰일시 그대로) |
| 7 | 정상 | 샘플 R26BK01736987 `001` 정제 | `from` | `detailUrl`이 `https://www.g2b.go.kr/link/PNPE027_01/single/`로 시작, `bidPbancNo=R26BK01736987`·`bidPbancOrd=001` 포함 |
| 8 | 정상 | 첨부 2개(이름·URL), 기준 시각 2026-12-03T10:00 | `from(공고, 첨부, 시각)` | 첨부·기준 시각 그대로, `watched` false, `memo` null |
| 9 | 경계 | 첨부 빈 목록, 기준 시각 null | `from(공고, [], null)` | `attachments` `[]`(null 아님), `collectedAt` null |

## 결과
테스트 9개 통과 (전체 286, JDK 17 spotlessCheck 통과) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 범위 밖 없음. spotlessApply가 Red 테스트 한 문장 줄바꿈만 합쳐 서식 커밋 e75c8b0로 따로 둠 (값·단언 그대로, 리뷰 확인). 원문 링크 사람 확인 (정한 것 11번): 12/01 방지은이 `https://www.g2b.go.kr/link/PNPE027_01/single/?bidPbancNo=R26BK01736987&bidPbancOrd=001`을 브라우저로 열어 나라장터 그 공고 상세가 열림.
