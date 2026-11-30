# FR-BID-03.3 상세 응답 조립
이슈 #138 · PR #175 (#170·#173 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-03.3」](../../requirements/BID.md) · 커밋 수용 기준 9299586 / Red 1d0ba91 / Green ecf46ad · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
새로 물을 빈틈 없음. 기준 시각(`findLastBidSuccessEnd`, 없으면 null)·첨부 그대로·03.1 예외 그대로·찜/회원 조회 없음은 수용 기준과 「정한 것」 13·16·17번이 정함. 구조만 작은 선택으로 알림.

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| (작은 선택) 서비스·이음새 모양 | `BidDetailService.getDetail(String)` + `BidAttachmentReader.read(BidNotice)` / reader가 공고번호만 받음 | `read(BidNotice)` | 03.5가 최신 차수(공고번호·차수)의 `raw_json`을 읽음 |
| (작은 선택) 빈 몸체 테스트 | 하지 않음 / 「빈 목록」 테스트 | 하지 않음 | 03.5가 몸체를 채울 때 03.3 테스트를 고치지 않게 (정한 것 17번) |
| (리뷰에서 확인) 찜·회원 조회 없음 | 서비스 의존이 셋(03.1 조회·reader·`CollectLogMapper`)뿐 | - | 테스트 대신 구조로 확인 |

## 테스트 케이스 표 (2026-12-01 승인)
서비스 단위 테스트, 의존 셋은 가짜.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 조회가 R26BK01736987 `001` 공고, 기준 시각 2026-12-03T10:00, reader가 첨부 2개 | `getDetail("R26BK01736987")` | `collectedAt` 12/03 10:00, `attachments` 2개 순서 그대로, `bidNoticeNo` 공고 값, reader는 그 공고로 한 번 |
| 2 | 예외 | 1과 같고 성공 수집 없음 | 〃 | `collectedAt`만 null, 첨부·공고 필드 정상 |
| 3 | 예외 | 조회가 `BID_NOT_FOUND`를 던짐 | `getDetail("R26BK00000000")` | 같은 `BID_NOT_FOUND`가 그대로, reader·수집 기록 매퍼 호출 없음 |
| 4 | 예외 | 조회가 `INVALID_INPUT`을 던짐 | `getDetail("   ")` | 같은 `INVALID_INPUT`이 그대로, reader·수집 기록 매퍼 호출 없음 |
| 5 | 경계 | 조회가 아무 공고나 돌려줌 | `getDetail(" r26bk01736987 ")` | 조회에 `" r26bk01736987 "`가 그대로 넘어감 (정리는 03.1 몫) |

## 결과
테스트 5개 통과 (전체 306, JDK 17 spotlessCheck 통과) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 범위 밖 없음. test-writer가 Red 전에 spotlessApply를 돌려 Green 때 테스트 서식 변경이 없었음 (backlog 12/01 하네스 줄의 효과 확인). 브랜치는 03.2(#173) 위에 03.1(#170)을 머지해 시작.
