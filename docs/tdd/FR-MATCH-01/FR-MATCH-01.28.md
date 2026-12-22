# FR-MATCH-01.28 맞춤 사전규격 `sort` 4가지

이슈 #1749 · PR #1754 · 수용 기준 [MATCH.md 「FR-MATCH-01.28」](../../requirements/MATCH.md) · 커밋 Red 246f0429 / Green c6bbd163

## 빈틈 질문

배포 검수 12/22 예진 요청(지은 댓글 「정렬 드롭박스 빠짐」). `/tdd --fast`.

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| `sort` 값 이름 | ① `score`·`latest`·`closeAt`·`price` ② `latest`·`closeAt`·`price`만 ③ 맞춤 공고와 똑같이(`latest` 없음) | ① | 기본 순서도 값으로 고를 수 있어 화면 코드가 갈리지 않고, 맞춤 공고(`score`)·전체 사전규격 탭(`latest`)과 이름이 맞는다 |
| 정렬 세부 규칙 | ① 전체 사전규격 탭(FR-BID-02.34)과 똑같이 ② 같은 값이면 점수 → 번호 ③ 맞춤 공고 규칙(01.9) | ① | 두 탭이 같은 순서로 보이고 검증된 SQL을 그대로 쓴다. 같은 값이면 번호순 |

- 모양 (작은 선택): enum `RecommendedPreSpecSort`를 새로 두고, 요청 DTO·서비스·Reader·매퍼의 인자 순서는 맞춤 공고(01.9)와 같게 했다.

## 테스트 케이스 표 (2026-12-22 승인)

`RecommendedPreSpecReaderSortTest`(H2) + `RecommendedPreSpecControllerSortTest`(MockMvc) + `RecommendedPreSpecServiceSortTest` + `RecommendedPreSpecSecurityTest` 한 건.

| # | 분류 | 상황 (Given) | 동작 | 기대 (Then) |
|---|---|---|---|---|
| 1 | 회귀 보호 | 점수·등록일이 다른 사전규격 여러 건 | `SCORE`로 조회 | 지금 순서 그대로 (점수 → 등록일 최신 → 번호) |
| 2 | 정상 | 등록일이 다르고 하나는 등록일 없음 | `LATEST` | 최신순, 등록일 없음이 맨 뒤, 점수와 무관 |
| 3 | 정상 | 의견 마감이 다르고 하나는 마감 없음 | `CLOSE_AT` | 가까운 순, 마감 없음이 맨 뒤 |
| 4 | 정상 | 금액이 다르고 하나는 금액 1원 | `PRICE` | 높은 순, 금액 1원(표시 금액 없음)이 맨 뒤 |
| 5 | 경계 | 마감·금액이 같은 두 건 | `CLOSE_AT`, `PRICE` | 번호 오름차순 |
| 6 | 정상 | 같은 조건 | 네 가지 `sort` 각각 | `totalCount`와 나오는 번호 묶음이 같음 |
| 7 | 정상 | 컨트롤러, 로그인 | `sort` 생략·빈 값 / `latest`·`closeAt`·`price`·`score` | 생략·빈 값은 `SCORE`, 나머지는 그대로 서비스에 넘어감 |
| 8 | 예외 | 컨트롤러 | `sort=CLOSEAT`·`abc` (로그인) / Access 없이 `sort=abc` | 400 `INVALID_INPUT`(서비스 안 부름) / 401 |
| 9 | 정상 | 서비스, 조건이 모두 빈 회사 | `LATEST`로 조회 | 지금의 빈 응답, Reader를 부르지 않음 |

## 결과

백엔드 전체 4166개 통과 · spotlessCheck 통과 · reviewer ✅ 승인 (반려 0회) · 리팩터링 제안 적용 안 함 · 범위 밖 없음.
- Red는 10건이 기능 미구현으로 실패했다 (정렬 5건, 컨트롤러 5건). 처음부터 통과한 것은 케이스 1(회귀 보호)·6·9와 8의 401로, 지금 동작이 이미 맞는 것들이다.
- 기존 `RecommendedPreSpec*` 테스트 8개 파일은 `recommend`·`read` 호출에 `SCORE`·`any()`를 끼운 것만 고쳤다 (수용 기준 8번, 요구사항 변경).
- 리팩터링 제안(반려 아님): `sortOrDefault()`의 값 매핑을 enum으로 모으기 · XML의 표시 금액 `CASE`를 `<sql>` 조각으로 빼기.
- 막힌 것: 이 PC 기본 JDK가 25라 `spotlessApply`가 `NoSuchMethodError`로 깨졌다. [트러블슈팅 11/28 기록](../../log/troubleshooting.md)대로 JDK 17 + `--rerun-tasks`로 해결.
