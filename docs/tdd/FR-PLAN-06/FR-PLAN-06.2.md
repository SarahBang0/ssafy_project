# FR-PLAN-06.2 일괄 추가 서비스
이슈 #1032 · PR (미정, 06.1 #1039 위에 쌓음) · 수용 기준 [PLAN.md 「FR-PLAN-06.2」](../../requirements/PLAN.md) · 정한 것 2·4·8 · 커밋 Red `28aaefab` / Green `3ddc5c70` · Refactor `144e974c` · `--fast`처럼 표 승인 뒤 자동 (지은 12/08)

## 빈틈 질문 (케이스 표 전, 2026-12-08)

수용 기준(1~7)이 `/req`에서 자세히 정해져(여러 행 `INSERT` 한 문장, 제목 비교는 자바, 0개면 저장 안 부름) 새로 물은 빈틈은 없다.
작은 선택 (지휘자): 서비스 메서드 `addBatchToBid`·`addBatchToPreSpec`(회원, 번호, `titles` 칸) → `ChecklistBatchResponse(added, skipped, items)`. DB로 볼 수 있는 것은 H2 통합 테스트로, 매퍼 호출 횟수·끼어들기(저장 0행)는 매퍼 목 서비스 테스트로 본다 (02.2와 같음).

## 테스트 케이스 표 (2026-12-08)

| # | 분류 | 상황 (Given) | 기대 (Then) |
|---|---|---|---|
| 1 | 정상 | 공고 찜에 기본 4개(서류 확인·제안서·가격 결정·투찰, 순서 1~4), `["면허 확인", "서류 확인", "직접생산확인증명서 준비"]` | `added` 2·`skipped` 1, `items` 면허 확인(5)·직접생산…(6) 순서·`done=false`, 체크리스트 6개 |
| 2 | 정상 | 항목 0개인 사전규격 찜에 2개 | 순서 1·2 |
| 3 | 경계 | 기존 「ABC 확인」, 요청 「abc 확인」 | 넣음 (대소문자 구분) |
| 4 | 경계 | 기존 제목만 담음 | `added` 0·`items` [], 저장 매퍼 안 부름 |
| 5 | 예외 | 다른 회사의 찜 / 찜 없는 공고번호 / 찜 없는 사전규격번호 | 404 `WATCH_NOT_FOUND`, 행 없음 |
| 6 | 예외 | `titles` `[]` | 400 `INVALID_INPUT`, 매퍼 호출 0 |
| 7 | 예외 | 찜은 찾았는데 저장 0행 (그 사이 해제) | 404 `WATCH_NOT_FOUND` |
| 8 | 정상 | 포기한 찜 | 들어감 |
| 9 | 정상 | 3개 담기 | 저장 매퍼 호출 1번 |
| 10 | 정상 | 기존 「서류 확인」, `["A", "A", "서류 확인"]` | `added` 1·`skipped` 2 |

## 결과

- 새 테스트 10개(`ChecklistBatchTest` DB 6·`ChecklistBatchServiceTest` 목 4) 통과, 처음부터 통과 0. 리팩터링 뒤 백엔드 전체 3,086 통과·`spotlessCheck` 통과.
- 구현: `ChecklistService.addBatchToBid`·`addBatchToPreSpec` → 찜 찾기 → 기존 제목과 자바 비교 → `insertItems` 한 문장(`UNION ALL` 파생 테이블, 순서 = 기존 최댓값 + 요청 순번) → 넣은 항목만 다시 읽음. `@Transactional` 없음.
- 리뷰 ✅ 승인, 반려 0회. 리팩터링 제안 2개 적용 (지은): 제목 검사(strip·빈 값·100자)를 `ChecklistTitleBatch.cleanTitle` 한 곳으로 모아 직접 추가(02.2·02.3)도 그것을 부름, 인자 이름 `authMember`로 맞춤. 주석 한 줄(「넣지 않은」→「방금 넣은」)은 지휘자가 고침.
- 한계: 같은 찜에 동시에 두 번 담으면 `sort_order`가 겹칠 수 있음(수용 기준 4번에 이미 적음). `insertItems` SQL은 H2에서만 돌림 — 배포 뒤 MySQL에서 이모지 100자 제목까지 확인할 것. 범위 밖 없음. 막힌 것 없음.
