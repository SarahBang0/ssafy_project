# FR-BID-07.4 개찰 결과 API

이슈 #1520 · PR (미정) · 수용 기준 [BID.md 「FR-BID-07.4」](../../requirements/BID.md) · 커밋 Red d0ac4491 / Green c5f461dc

## 빈틈 질문

- 07.2 위에 쌓는다. 사용자 지시(12/14)로 단계 승인 없이 진행한다.
- 모양 (작은 선택 12/14):
  - `GET /api/bids/{bidNo}/opening-result` → `bid/controller/BidOpeningController`, 서비스 `bid/service/BidOpeningService.get(bidNo)`, 응답 `bid/dto/BidOpeningResponse`(+ 안쪽 `FirstPlace`·`Row` record). `status`는 글자(`OK`·`EMPTY`·`NOT_OPENED`·`CANCELED`).
  - 흐름: `BidNoticeFinder.find` → 지금(주입한 `Clock`, KST, 초 단위) → 취소·개찰 전 판단 → `BidOpeningStore.find` → (필요하면) `G2bAwardClient.fetchOpeningRows` → `BidOpeningRowCleaner.clean` → `BidOpeningStore.replace` → 응답. 재사용 순서는 REVIEW-04.5 참가 확인(`AgencyReviewService.verifyParticipation`)과 같다.
  - 취소는 개찰 전보다 먼저 본다 (취소된 공고는 `open_at`과 관계없이 `CANCELED`).
  - 동시 첫 저장(6a): `replace`에서 `DuplicateKeyException`이 나면 `find`로 다시 읽어 응답한다. 다시 읽어도 없으면 그 예외를 그대로 낸다(500, 일어나기 어려움).
  - `mine`은 이 세부에서 모두 `false`(07.5에서 계산).
- 비로그인 200을 위해 `SecurityConfig` GET 공개 목록에 `/api/bids/*/opening-result`를 넣는다. 수용 기준 07.5 「SecurityConfig에서 이 주소를 연다」를 07.4에서 먼저 한다(07.4 수용 기준 1번 비로그인 200을 지키려면 필요). 07.5는 선택 인증(만료 토큰 401) 확인만 한다 (작은 선택).
- 투찰률 JSON은 숫자다. 저장분(DECIMAL(9,3))을 읽으면 `88.430`처럼 0이 붙을 수 있어 테스트는 값으로 비교한다 (작은 선택).
- 함께 고침(수용 기준): 07 명세(응답 모양·오류·`fetchedAt` 이름 이유), Swagger 예시(OK·EMPTY·NOT_OPENED·404·503), `docs/runbook/배포.md`에 배포 전 CREATE TABLE 2개. `schema.sql`·03-ERD는 07.2에서 했다.

## 테스트 케이스 표 (2026-12-14, 마지막에 함께 승인)

서비스는 Mockito(공고 찾기·저장소·Client 목, 정리는 실물, 고정 시계 2026-12-14 11:20:00 KST)로, 컨트롤러는 `@SpringBootTest`+MockMvc로 본다. 조회지만 외부 호출·저장이 있어 케이스를 10개 넘게 둔다 (D-83).

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 개찰 끝남, 저장분 없음, 조달청 일반 샘플 6줄 | `OK`, 6줄(정리 순서), 1순위 동우바이오(주) 154100·88.201, `fetchedAt` `2026-12-14T11:20:00+09:00`, `mine` 모두 `false`, `replace(OK, 지금, 6줄)` 한 번 | 3·7 |
| 2 | 경계 | `open_at` = 지금(정각) | 개찰 끝남으로 보고 조달청을 부른다 | 2 |
| 3 | 경계 | `open_at` = 지금 + 1초 / `open_at` 없음 | `NOT_OPENED`, `fetchedAt` `null`, 0·`null`·`[]`, 조달청·저장 안 부름 | 2 |
| 4 | 경계 | 최신 차수 취소(`open_at` 지남) | `CANCELED`, 조달청·저장 안 부름 | 2 |
| 5 | 경계 | 저장분 `OK`가 있는데 최신 차수 취소 / `open_at`이 미래로 미뤄짐 | `CANCELED` / `NOT_OPENED`, 저장분 안 건드림 | 2a |
| 6 | 정상 | 저장분 `OK`(시각 10:00) | 조달청 안 부름, `fetchedAt` `…T10:00:00+09:00`, 저장분 줄 그대로 | 4 |
| 7 | 경계 | 첫 호출 0건 | `replace(EMPTY, 지금, [])`, `EMPTY`, `fetchedAt` 지금 | 3a |
| 8 | 경계 | 저장분 `EMPTY`, 시각 = 지금 − 59분 59초 | 조달청 안 부름, `EMPTY`, `fetchedAt` 저장 시각 | 5 |
| 9 | 경계 | 저장분 `EMPTY`, 시각 = 지금 − 1시간(정각), 다시 부르니 6줄 | `replace(OK, 지금, 6줄)`, `OK` | 5 |
| 10 | 경계 | 저장분 `EMPTY` 1시간 지남, 또 0건 | `replace(EMPTY, 지금, [])` | 5 |
| 11 | 예외 | 조달청 실패: `G2bCallException`·`G2bApiException`·`G2bConfigException` | `BusinessException(G2B_UNAVAILABLE)`, `replace` 안 부름 | 6 |
| 12 | 예외 | `replace`가 `DuplicateKeyException`, 다시 읽으니 저장분 `OK` | 저장분으로 `OK` 응답(예외 없음) | 6a |
| 13 | 정상 | 컨트롤러: 비로그인 GET, 개찰 끝남 + 일반 샘플(Client 목, 저장은 H2 실물) | 200 `success: true`, `data`에 응답 모양 칸 전부, 본문에 `businessNo`·사업자번호 값(`3058157751` 등)·대표자명(`김용호` 등) 없음 | 1·7 |
| 14 | 예외 | 컨트롤러: 없는 공고 / 공고번호 21자 / 조달청 실패 | 404 `BID_NOT_FOUND` / 400 `INVALID_INPUT` / 503 `G2B_UNAVAILABLE`, 앞의 둘은 Client 안 부름 | 1·6 |

## 결과

테스트 20개(서비스 16·컨트롤러 4, 케이스 14개) 통과 · 전체 4014 통과 · reviewer ✅ 반려 0 (코드 대조 뒤 전체 테스트 결과는 지휘자가 XML로 확인) · 구현에서 정한 것: 응답 `bidNo`는 DB 값, 보안 공개 목록에 이 주소만 추가 · 함께 고침(07 명세 「개찰 결과」 절·2차 표, Swagger 예시 5개, runbook DDL)은 Green 커밋에 · 리팩터링 제안 3개(Swagger 이름 겹침, `mine` 자리, `+09:00` 헬퍼)는 적용 안 함 · 범위 밖 없음
