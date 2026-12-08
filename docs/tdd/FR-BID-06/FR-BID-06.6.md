# FR-BID-06.6 AI 서버 `POST /qualification` (Python)

이슈 #832 · PR (미정) · 수용 기준 [BID.md 「FR-BID-06.6」](../../requirements/BID.md) · 커밋 ① Red `de7de1ef` / Green `d20d52b3` · ② Red (미정) / Green (미정) · `--fast` (지은 12/08). Python만이라 `develop`에서 바로 만듦 (06.1~06.5 위에 쌓지 않음).

## 빈틈 질문

| 질문 | 대안 | 고른 것 (지은 12/08) | 이유 |
|---|---|---|---|
| 자격 항목을 어떻게 찾나 | 고정 검색어 + LLM이 목록 / 항목 고정·항목마다 검색 / 공고서 전체를 LLM에 | 고정 검색어 + LLM이 목록 | 기존 `bid_rag` 검색·`call_json`을 그대로 씀, 공고마다 다른 항목도 잡힘 |
| LLM JSON이 깨지거나 모양이 틀리면 | 한 번 다시·또 틀리면 500 / 바로 500 / `items []`로 200 | 한 번 다시, 또 틀리면 500 `AI_FAILED` | 「1회 재시도 후 생략」 규칙과 같음, 실패는 06.8 작업자가 처리 |
| 근거 번호가 없거나 목록에 없는 항목 | 남기고 `UNKNOWN` / 뺌 / 한 번 다시 묻기 | 남기고 `UNKNOWN`·`citations []` | 수용 기준 3번 문장 그대로 |
| 나누기 | 한 ID 두 바퀴 / 한 바퀴 / 06.6a·06.6b | 한 ID 안에서 두 바퀴 | 케이스가 바퀴마다 10개 이하, 이슈·PR은 하나 |

작은 선택 (지휘자, 다르게 하려면 말해 주세요):
- 모양: `app/main.py`에 `POST /qualification`, 처리 함수는 `app.state.bid_qualification` (`/ask`처럼 `create_app(bid_qualification=…)`로 가짜를 넣는다). 실제 구현은 `BidAdapter.qualify(bid_no, profile, server_judgement)`이고 프롬프트는 `bid_rag/prompts/p_qualification.txt`.
- 요청 검사: `bidNo` 문자열 1~40자, `profile`·`serverJudgement`가 객체가 아니면 400 `INVALID_INPUT`. 그 안의 칸 값은 검사하지 않고 프롬프트에 그대로 넣는다 (Spring이 계산해 보낸 값, 정한 것 12번).
- 항목 `status`가 3값 밖이거나 `items`가 배열이 아니면 「모양이 틀림」으로 본다 (한 번 다시 → 500).
- 근거 번호는 AI-01처럼 처음 나온 순서로 1부터 다시 매기고, 응답 `citations[]`에는 항목이 실제로 쓴 근거만 둔다. 근거가 하나도 없으면 `citations: []`·`notice`는 AI-01 고정 문구.
- 공고서를 못 읽으면 LLM을 부르지 않고 `items: []`, `docNotice` 「읽을 수 있는 공고서가 없어 자격 항목을 확인하지 못했어요. 원문을 확인해 주세요.」

## 테스트 케이스 표 ① 요청·응답·프롬프트

pytest + FastAPI TestClient(엔드포인트, 가짜 처리 함수) / 어댑터는 가짜 LLM·가짜 검색으로.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 엔드포인트: 가짜 처리 함수가 항목 2개·근거 2개 결과 | 200, `{items[{name, requirement, companyValue, status, citations}], citations[{n, title, location, url}], notice null, docNotice null}`, 처리 함수에 `bidNo`·`profile`·`serverJudgement`가 그대로 감 | 요청·응답 |
| 2 | 예외 | `bidNo` 없음 / `""` / 41자, `profile` 문자열, `serverJudgement` 없음, JSON 아님 | 400 `{code: INVALID_INPUT}`, 처리 함수 안 부름 | 요청 |
| 3 | 예외 | `X-Internal-Key` 없음 | 401 (회귀 보호: 기존 미들웨어) | 요청 |
| 4 | 정상 | 어댑터: 공고서 색인됨, LLM이 항목 2개(`[1]`·`[2]`, `MET`·`NOT_MET`) | 항목 2개 그대로, 근거 `location` `"3쪽"` 같은 쪽수, `n` 1·2 | 1·3 |
| 5 | 정상 | LLM이 근거 3 → 1 순서로 씀 | 응답 근거 `n` 1·2로 다시 매김, 항목의 번호도 바뀜, 안 쓴 근거는 빠짐 | 1 |
| 6 | 정상 | 프롬프트 확인 (가짜 LLM이 받은 글) | 프로필 `scale`·`directProduction`·업종 값, 서버 판정 지역·면허 값, 「지역·면허는 다시 판정하지 않는다」 규칙이 들어 있음 | 2 |
| 7 | 경계 | 한 항목은 `citations []`, 한 항목은 없는 번호 `[9]` | 둘 다 남고 `status UNKNOWN`·`citations []` | 3 |
| 8 | 경계 | 모든 항목에 근거 없음 | `citations []`, `notice` 고정 문구 | 4 |

## 테스트 케이스 표 ② 오류·재사용·공고서 없음

①의 리뷰가 짚은 두 곳(모양 틀림은 재시도 없이 500, 공고서 없어도 LLM을 부름)과 근거 정제 빈틈(같은 번호 두 번·`true`)을 이 표에 넣었다.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 9 | 경계 | 공고서 PDF가 없거나 못 읽어 색인 안 됨 | `items []`, `citations []`, `notice` 고정 문구, `docNotice` 「읽을 수 있는 공고서가 없어 자격 항목을 확인하지 못했어요. 원문을 확인해 주세요.」, 자격 프롬프트로 LLM을 부르지 않음 | 4 |
| 10 | 경계 | LLM이 첫 번째는 JSON 아님, 두 번째는 정상 | 정상 결과 (자격 프롬프트 2번 부름). 회귀 보호: `call_json`이 이미 JSON 깨짐은 다시 부름 | 정한 것 |
| 11 | 경계 | LLM이 첫 번째는 `items` 문자열 / `status "OK"`, 두 번째는 정상 | 정상 결과 (모양 틀림도 한 번 다시) | 정한 것 |
| 12 | 예외 | LLM이 두 번 다 깨짐 / 두 번 다 모양 틀림 | 어댑터가 예외 (엔드포인트에서 500). 회귀 보호: ①이 이미 예외를 냄 (재시도는 11이 봄) | 정한 것 |
| 13 | 경계 | 한 항목 `citations [1, 1, true]` | `citations [1]` (같은 번호 한 번, 불리언은 번호 아님) | 3 |
| 14 | 정상 | 같은 공고로 두 번 | 공고서 내려받기 1번 (두 번째는 색인 재사용). 회귀 보호: AI-01.4 재사용 | 5 |
| 15 | 예외 | 없는 공고 | 어댑터 `TargetNotFound`, 엔드포인트 404 `{code: TARGET_NOT_FOUND}` (엔드포인트 쪽은 회귀 보호) | 5 |
| 16 | 예외 | 처리 함수가 예외 | 500 `{code: AI_FAILED}` (회귀 보호: ①에서 넣은 처리) | 5 |
| 17 | 정상 | `qualify` 한 번 뒤 데이터 폴더 | 수집이 만드는 것(캐시·색인·수집 기록) 말고 새 파일 없음 (`collect_log.json` 말고 JSON 파일 없음으로 확인). 회귀 보호 | 5 |

## 결과

(미정)
