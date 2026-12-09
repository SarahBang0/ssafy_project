# FR-AI-06.5 `GET /api/bids/{bidNo}/changes`에 해설 더하기
이슈 #1148 · PR #1185 · 수용 기준 [AI.md 「FR-AI-06.5」](../../requirements/AI.md) · 정한 것 4·5 · 커밋 Red `5a8aa4c5` / Green `20b2d597` · `--fast`처럼 표 승인 뒤 자동 (지은 12/09)

## 빈틈 질문 (케이스 표 전, 2026-12-09)

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 05.2가 응답 DTO를 직접 만드는데 칸을 어디에 더할지 | 컨트롤러용 새 응답 DTO / 기존 DTO에 칸 / 컨트롤러에서 JSON 직접 | 새 응답 DTO (지은) | 05.1·05.2 그대로(수용 기준 4), JSON은 기존 칸 + `explanation`이라 BID-05.3 기대값도 그대로 |

반영: AI.md 06.5 6번.
작은 선택 (지휘자): 읽기는 `bid/service/BidChangeNoteReadService.findByBidNo(bidNo) → Map<차수, 해설>`(AI-02.5 `BidSummaryReadService`와 같은 자리), 매퍼는 06.3 `BidChangeNoteMapper`에 `findByBidNo` 추가. `madeAt`은 AI-02.5와 같은 `+09:00` 형식.

## 테스트 케이스 표

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 차수 001에 해설 저장(`made_at` 2026-12-09 12:00) | 읽기 서비스 | 001 → `{ text, madeAt: "2026-12-09T12:00:00+09:00" }` |
| 2 | 경계 | 저장된 `note_text`가 공백뿐 | 읽기 서비스 | 그 차수는 없음(→ `null`) |
| 3 | 예외 | 해설 읽기에서 DB 오류 | 읽기 서비스 | 빈 결과, 예외가 밖으로 안 나감, WARN 한 줄 |
| 4 | 정상 | 비로그인, 차수 001(해설 있음)·002(해설 없음)·003(`changes: []`) | `GET /api/bids/{bidNo}/changes` | 200, `steps[]` 칸마다 `explanation` 키가 있음: 001은 `text`·`madeAt`, 002·003은 `null`. 기존 칸(`bidNoticeOrd`·`changes` 등)·`collectedAt` 그대로 |
| 5 | 예외 | 해설 읽기 서비스가 빈 결과(DB 오류 뒤) | 같음 | 200, 모든 `explanation`이 `null`, 나머지 정상 |
| 6 | 회귀 보호 | 기존 BID-05.3 `BidChangeTimelineControllerTest`·`BidChangeTimelineSecurityTest` | `@MockitoBean` 한 줄씩만 더함 | 기대값 그대로 통과 (400·404·`steps: []`·비로그인 200) |

테스트 수: 새로 7개 + 기존 회귀. 조회라 대표와 사용자가 바로 겪는 경계만 (D-70·D-83). 수용 기준 5(07 명세)는 문서.

## 결과
새 테스트 5개 통과 + BID-05.3 회귀 그대로 통과, 백엔드 전체 3,272개·spotlessCheck 통과(리뷰어) · 리뷰 ✅ (반려 0번) · Red 뒤 테스트 변경 없음 · 리팩터링 제안 2개 적용(지은): 시각 상수 이름 `ISO_LOCAL`, 응답 DTO `of(...)` · 범위 밖 없음
