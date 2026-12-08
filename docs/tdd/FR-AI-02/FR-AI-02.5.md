# FR-AI-02.5 조회 API `GET /api/bids/{bidNo}/summary`
이슈 #996 · PR #1066 (#1040 위에 쌓음) · 수용 기준 [AI.md 「FR-AI-02.5」](../../requirements/AI.md) · 정한 것 10·12 · 커밋 Red `c2d75e01` / Green `6f8e0fa8` · `--fast` (지은 12/08)

## 빈틈 질문 (케이스 표 전, 2026-12-08)

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 저장된 `lines_json`이 깨졌거나 3줄이 아니면 | `summary: null` + WARN / 읽힌 만큼 내려줌 / 500 | `null` + WARN (지은) | 수용 기준 4(저장 장애가 API를 실패시키지 않음)와 같은 쪽 |

작은 선택 (지휘자): 서비스 `BidSummaryReadService.get(bidNo)`는 `BidNoticeFinder`(정리·400·404·최신 차수, 변경 내역 API와 같음)로 공고를 찾고 `BidSummaryMapper.find(bidNo, bidOrd)`로 그 차수 한 행만 읽는다. `bid_summary` 읽기 DB 오류도 `null`. `madeAt`은 `+09:00`을 붙인 ISO 8601. `SecurityConfig` 공개 목록에 `/api/bids/*/summary`를 더한다. 07 명세에 절 하나.

## 테스트 케이스 표 (승인 2026-12-08)

| # | 분류 | 상황(Given) | 동작(When) | 기대(Then) |
|---|---|---|---|---|
| 1 | 정상 | 최신 차수 001에 요약 있음 (`made_at` 2026-12-08 12:00) | 서비스 `get` | `bidNoticeNo`, `bidNoticeOrd: "001"`, `lines` 3개, `madeAt: "2026-12-08T12:00:00+09:00"` |
| 2 | 경계 | 000에만 요약 있고 최신 001에는 없음 | 서비스 `get` | `bidNoticeOrd: "001"`, `summary: null` (앞 차수 것을 쓰지 않음) |
| 3 | 예외 | `lines_json`이 ① JSON이 아님 ② 줄 2개 | 서비스 `get` | `summary: null` + WARN (값마다 하나, 2개) |
| 4 | 예외 | `bid_summary` 읽기에서 DB 오류 | 서비스 `get` | `summary: null`, 예외가 밖으로 안 나감 |
| 5 | 정상 | 비로그인, 요약 있음 | `GET /api/bids/{bidNo}/summary` | 200, `data.summary.lines` 3개 |
| 6 | 정상 | 비로그인, 요약 없음 | 같음 | 200, `data`에 `summary` 키가 있고 값은 `null` |
| 7 | 정상 | 경로 값이 소문자·앞뒤 공백 | 같음 | 대문자 공고번호로 찾아 200 (연결 확인 하나) |
| 8 | 예외 | 없는 공고번호 | 같음 | 404 `BID_NOT_FOUND` |

## 결과

새 테스트 9개(서비스 5·컨트롤러 4) 통과, 전체 3,084 통과 · reviewer ✅ 승인(반려 0) · 리팩터링 제안 2개는 고칠 것 없음(빈 줄은 02.3이 막음, 20자는 `BidNoticeFinder` 상수와 같음) · 범위 밖 없음
