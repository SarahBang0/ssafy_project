# FR-WATCH-01.2 사전규격 찜·해제
이슈 #278 · PR (미정) (03.3 위에 쌓음) · 수용 기준 [WATCH.md 「FR-WATCH-01.2」](../../requirements/WATCH.md) · 커밋 Red 6ec4311 / Green e1e35ff · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 10줄과 WATCH 정한 것 7·23번이 응답·번호 정리·멱등을 정했다. 지휘자가 정하고 케이스 표와 함께 승인받은 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 코드 모양 | 01.1(공고 찜)과 같은 흐름(조회 → 있는지 확인 → 넣기, UK 충돌이면 다시 읽어 200)을 두 종류가 같이 쓰게 묶는다. 사전규격이 있는지는 `pre_spec` 테이블을 watch 쪽 쿼리로 읽기만 한다 | 01.1 수용 기준 6번과 같은 동시 요청 규칙. `@Transactional` 없음 이유도 같다 |
| #304 약속 | 메모 수정이 0행이면(조회와 수정 사이 해제) 404 `WATCH_NOT_FOUND`. 서비스 단위 테스트(매퍼 목)로 본다 | #304 리뷰 답글 |
| 브랜치 | 03.3 위에 쌓는다 | 같은 `WatchController`·테스트 바탕을 고친다 |

## 테스트 케이스 표 (2026-12-01 승인)
| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 | 처음 `POST /api/watches/pre-specs/R26BD00271700` | 201 `{ watchId, stage: PRE_SPEC }`, 행 `pre_spec_no`·`bid_no` NULL·`PRE_SPEC`·`created_by`/`updated_by` |
| 2 | 정상 | 두 번째 / 같은 회사 이영희 | 200 같은 `watchId`, 행 1, 메모·단계 그대로 |
| 3 | 경계 | `" r26bd00271700 "`·전각 공백 | 201, 정리된 번호 |
| 4 | 예외 | `"   "`·21자 | 400 `INVALID_INPUT`, 행 0 |
| 5 | 예외 | 없는 사전규격 | 404 `PRE_SPEC_NOT_FOUND`(새 코드), 행 0 |
| 6 | 정상 | 본공고 연결된 사전규격 / 의견 마감 지남·NULL | 201, `bid_no` NULL |
| 7 | 정상 | 다른 회사 | 201 다른 `watchId` |
| 8 | 정상 | 두 스레드 동시 POST | {201, 200} 같은 `watchId`, 행 1, 500 없음 |
| 9 | 정상 | 찜 뒤 | 체크리스트 0행 |
| 10 | 예외 (회귀) | 헤더 없음·잘못된 토큰 | POST·DELETE 401 |
| 11 | 정상 | DELETE 찜한 사전규격 + 체크리스트 | 200 `null`, 행·체크리스트 없음 |
| 12 | 정상 | DELETE 찜 안 함·없는 번호·두 번째 | 200 `null` (멱등) |
| 13 | 경계/예외 | DELETE 공백 번호 / `"   "`·21자 | 지워짐 / 400 |
| 14 | 정상 | 다른 회사 찜 + 같은 회사 공고 찜 | DELETE 뒤 둘 다 남음 |
| 15 | 예외 | (#304) 메모 수정 0행 (조회와 수정 사이 해제) | 404 `WATCH_NOT_FOUND` (서비스 단위) |
| 16 | 회귀 | 01.1~03.3 나머지 | 그대로 |

## 결과
테스트 30/30 통과 (`WatchPreSpecAddTest` 16·`WatchPreSpecRemoveTest` 11·`WatchPreSpecAddRaceTest` 1(30라운드)·`WatchServiceMemoTest` 2. Red 실패 26개, 10번 401 4개는 처음부터 통과, 백엔드 전체 822) · Green 1회 · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음
- 두 종류 묶음: `WatchService` 안의 private `record AddTarget(find, exists, notFound, insert, stage)`를 공고 찜·사전규격 찜이 각자 만들어 `addWatch(AddTarget)` 하나를 쓴다 (조회 → 대상 확인 → INSERT, `DuplicateKeyException`이면 다시 읽어 200). `@Transactional` 없음과 그 이유는 그대로
- 사전규격 있는지는 `WatchMapper.existsPreSpec`이 `pre_spec`을 읽기만 한다. `insertPreSpecWatch`는 `bid_no`를 컬럼 목록에 넣지 않는다 (둘 다 채운 행 없음). 해제는 그 회사의 `pre_spec_no` 행만, 체크리스트는 FK `ON DELETE CASCADE`
- #304 약속: `saveMemo`에서 `updateMemo`가 0행이면 404 `WATCH_NOT_FOUND` (공고·사전규격 둘 다)
- 같은 메모를 다시 저장해도 0행이 아니다: MySQL Connector/J 기본(`useAffectedRows=false`)은 일치한 행 수를 돌려준다. `application.yml` 기본 URL에는 그 옵션이 없다. `.env`의 `DB_URL`은 읽지 않아 PR에 확인을 부탁한다
- 리뷰 참고: `useAffectedRows=true`를 켜면 같은 값 재저장이 거짓 404가 된다
