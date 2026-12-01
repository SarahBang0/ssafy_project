# FR-WATCH-01.1 공고 찜·해제
이슈 #277 · PR #302 · 수용 기준 [WATCH.md 「FR-WATCH-01.1」](../../requirements/WATCH.md) (#295) · 결정 D-37 · 커밋 Red bd50bab / Green cbfa016 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 14줄과 WATCH 정한 것 5·7·10·20~23번이 응답·번호 정리·멱등·회사 단위를 정해 사람에게 물을 빈틈은 없었다. 지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 탈퇴(INACTIVE) 회원의 남은 Access로 찜 | 확인하지 않는다 (만료까지 유효) | USER 정한 것 8번·D-62: USER-05 네 API 밖의 보호 API는 필터 그대로 |
| 코드 자리 | 새 `watch` 패키지 (controller·service·mapper·domain·dto. `domain/`은 #300 규칙으로 Green 뒤에 나눔). 지은의 `bid` 코드는 고치지 않는다 | 한 ID 범위. 번호 정리는 `BidNoticeFinder`와 같은 규칙(정한 것 23번)을 `watch` 쪽에 둔다 |
| 201/200 가르기·동시 요청 | 먼저 조회 → 없으면 넣기(201) → UK 충돌(`DuplicateKeyException`)이면 다시 읽어 200 | 수용 기준 2·6번. 500이 나가지 않게 |
| 공고가 있는지 보는 곳 | `bid` 테이블 (`fk_watch_bid`가 가리키는 곳) | 없는 번호는 넣기 전에 404 `BID_NOT_FOUND` |

## 테스트 케이스 표 (2026-12-01 승인)
H2: 회사 9001(김철수 OWNER·이영희 MEMBER), 9002(박민수). 공고 R26BK01736987(차수 000·정정 001), 마감 지남 1, 취소 1, 20자 번호 공고 1, 사전규격 1

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 김철수, 찜 없음 | `POST /api/watches/R26BK01736987` | 201 `{ watchId, stage: NOTICE }`, 행 1개: 9001·bid_no·pre_spec_no NULL·NOTICE·gave_up_at·memo NULL·created_by·updated_by 김철수 |
| 2 | 정상 | #1 뒤 | 같은 POST | 200 같은 watchId·NOTICE, 행 1개 |
| 3 | 정상 | 9001 찜이 PREP·메모·포기 있음 | 이영희 POST | 200 같은 watchId·PREP, 메모·단계·포기·updated_by 그대로 |
| 4 | 경계 | 찜 없음 | POST `" r26bk01736987 "`·전각 공백 | 201, bid_no `R26BK01736987` |
| 5 | 예외 | 찜 없음 | POST `"   "`·21자 | 400 `INVALID_INPUT`, 행 0 |
| 6 | 경계 | 20자 번호 공고 | POST 20자·앞뒤 공백 포함 22자(정리 뒤 20자) | 201 |
| 7 | 예외 | - | POST 없는 번호 | 404 `BID_NOT_FOUND`, 행 0 |
| 8 | 정상 | 9001 찜 있음 | 박민수(9002) POST | 201 다른 watchId, 행 2 |
| 9 | 정상 | 찜 없음 | 김철수 두 스레드 동시 POST | {201, 200}, 같은 watchId, 행 1, 500 없음 |
| 10 | 정상 | - | 마감 지남·취소·정정 차수 공고 POST | 각각 201 |
| 11 | 정상 | #1 뒤 | - | `plan_checklist_item` 행 0 |
| 12 | 예외 (회귀 보호) | 헤더 없음·잘못된 토큰 | POST·DELETE | 401 `UNAUTHORIZED`, 행 그대로 |
| 13 | 정상 | 9001 찜 + 체크리스트 2개 | DELETE | 200 `data: null`, watch·체크리스트 행 없음 (CASCADE) |
| 14 | 정상 | 포기한 찜 / 이영희가 만든 찜 | 김철수 DELETE | 200, 지워짐 |
| 15 | 정상 | 찜 안 함·없는 번호·두 번째 DELETE | DELETE | 200 `data: null` (멱등) |
| 16 | 경계/예외 | 9001 찜 | DELETE `" r26bk01736987 "` / `"   "`·21자 | 지워짐 / 400, 행 그대로 |
| 17 | 정상 | 9001·9002 둘 다 찜 + 9001 사전규격 찜 | 9002 DELETE | 9001 공고 찜·사전규격 찜 남음 |
| 17-2 | 정상 | 9001 공고 찜 + 9001 사전규격 찜 | 김철수 DELETE 공고 | 200, 공고 찜만 지워지고 사전규격 찜 남음 (Red 중 test-writer 제안으로 추가, 수용 기준 13번 뒷부분) |

## 결과
테스트 34/34 통과 (케이스 4·5·6·10·12·15·16 파라미터화·나눔으로 17→34, 12번 회귀 보호 4개는 처음부터 통과, 전체 675) · Green 1회 · 리뷰 ✅ 반려 0 · 리팩터링 제안 미적용(Swagger `ApiResponse` 완전 수식 반복·`normalize`는 01.2 때 watch 공용으로) · 범위 밖: 번호 정리 규칙이 `BidNoticeFinder`와 중복(backlog)
- 동시 요청은 `@Transactional` 없이 문장마다 자동 커밋: 조회 → 공고 확인 → INSERT, `DuplicateKeyException`이면 새 문장으로 다시 읽어 200
  - 안 붙이는 이유 (#302 리뷰로 바로잡음): 붙이면 MySQL REPEATABLE READ에서 다시 읽기가 첫 SELECT의 스냅샷을 봐 동시 요청이 넣은 행이 안 보이고 500이 난다. H2는 READ COMMITTED라 `WatchAddRaceTest`로는 잡히지 않는다 (`WatchService` 주석이 안전장치)
- 패키지: 12/01 #300에서 정한 규칙대로 DB 행·키(`WatchRef`·`GeneratedWatchId`)는 `domain/`, 서비스 결과(`WatchAddResult`)는 `service/`, 응답(`WatchAddResponse`)은 `dto/`
