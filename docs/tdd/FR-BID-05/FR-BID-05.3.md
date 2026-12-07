# FR-BID-05.3 `GET /api/bids/{bidNo}/changes`
이슈 #821 · PR (미정, FR-BID-05.2 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-05.3」](../../requirements/BID.md) · Red `2bfeeab6` / Green `1e3e9a4a` · `--fast` (지은 12/07 「BID-05.1~05.5 순서대로 TDD, PR은 마지막에 승인」)

## 빈틈 질문 (케이스 표 전, 2026-12-07)
사람에게 물을 빈틈은 없었다. 지휘자가 정한 것 (다르게 하려면 말해 주세요):
- 공개 주소: 보안 설정의 공개 GET 목록 `/api/bids/*`는 한 칸만 맞아서 `/api/bids/*/changes`를 따로 더한다 (사전규격 `…/checklist`와 같은 방식). 로그인해도 응답은 같다 (찜 칸 없음).
- 컨트롤러는 상세 `BidDetailController`에 메서드를 더하지 않고 새 `BidChangeTimelineController`로 둔다 (상세 컨트롤러 테스트의 생성자를 건드리지 않으려고).

## 테스트 케이스 표 (2026-12-07, `--fast`)
| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 | Authorization 없이 GET, 가짜 서비스가 묶음 1개(변경 2건: `CLOSE_AT` `…+09:00`, `ATTACHMENT_REMOVED` 뒤 값 `null`)와 `collectedAt` 반환 | 200 `success: true`, `error: null`, `data.bidNoticeNo`, `steps[0]`의 `bidNoticeOrd`·`prevBidOrd`·`changedAt`(`2026-10-16T…+09:00`)·`changes[0..1]`의 `type`·`oldValue`·`newValue`, `collectedAt` `+09:00` |
| 2 | 경계 | `steps[0].changedAt`·`collectedAt`·`newValue`가 `null` | 키는 있고 값 `null` |
| 3 | 경계 | `steps: []` | `data.steps` 빈 배열 |
| 4 | 예외 | 서비스가 `BID_NOT_FOUND` / `INVALID_INPUT` | 404·400과 그 코드 |
| 5 | 정상 (보안 통합) | 실제 보안 설정으로 토큰 없이 GET | 401이 아님 (공개) |

## 결과
새 테스트 6개(컨트롤러 5: 케이스 4는 404·400 둘로 · 보안 통합 1), 모두 처음에는 401로 실패. 보안 설정을 고쳐 전체 백엔드 2,605 통과·spotlessCheck 통과 · 리뷰 ✅ 반려 0회 · 리뷰 제안(07 `changedAt` 설명에 `registered_at`·`null`)은 적용 · 범위 밖 없음
