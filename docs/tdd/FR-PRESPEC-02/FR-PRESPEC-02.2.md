# FR-PRESPEC-02.2 AI 서버 `POST /checklist`

이슈 #797 · PR #809 (#808 위에 쌓음) · 수용 기준 [PRESPEC.md 「FR-PRESPEC-02.2」](../../requirements/PRESPEC.md) · Red `11c766bf` / Green `14585cbd` · `--fast`

## 빈틈 질문

- 사람에게 따로 물은 빈틈은 없음. 케이스 표 승인 때 아래 작은 선택을 함께 승인 (지은).
- 정한 것 (작은 선택): 검색어 뽑기 건너뛰기는 `doc_index.collect()`에 `queries` 인자(주면 프롬프트1을 안 부름), `rag_graph` 검색 단계는 `search_queries`가 있으면 그것을 `collect`에 넘김(chat은 그대로). 수집 검색어는 원본 `TASKS["checklist"]` 4개만(`'{사업명} 규격서'` 고정 검색어는 안 넣음, 규격서 후보는 첨부 전부라 결과 같음). 연결은 `PrespecAdapter.checklist(번호)` → 원본 `ask`(task=checklist) → 02.1 `to_checklist`, `create_app`에 `prespec_checklist` 주입 자리. 요청 로그는 `/ask`와 같은 모양.

## 테스트 케이스 표 (2026-12-07 지은 승인, 빠른 모드)

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 가짜 checklist 함수가 02.1 모양 반환 | `POST /checklist {preSpecNo}` + 내부 키 | 200, 본문 그대로, 함수는 번호로 한 번 | 1 |
| 2 | 경계·예외 | `preSpecNo` 없음 / `""` / 41자 / 숫자 / JSON 아님, 그리고 40자 | 같음 | 앞 다섯은 400 `INVALID_INPUT`·함수 안 불림, 40자는 통과 | 6 |
| 3 | 예외 | 함수가 `TargetNotFound` | 같음 | 404 `TARGET_NOT_FOUND` | 6 |
| 4 | 예외 | 함수가 `RuntimeError("비밀 gms-secret")` | 같음 | 500 정확히 `{"code":"AI_FAILED"}` | 6 |
| 5 | 회귀 보호 | 내부 키 없음 | 같음 | 401, 함수 안 불림 | AI-01.1 |
| 6 | 정상 | 어댑터 + 가짜 ask(`doc_notice` 문구) | `adapter.checklist(no)` | ask가 `(no, 고정 질문, task="checklist", search_queries=고정 4개)`로 한 번, 결과는 `to_checklist` 모양·`docNotice` 채워짐, `briefing.make` 안 불림·캐시 파일 없음 | 1·3·5 |
| 7 | 예외 | 어댑터, 없는 번호 | 같음 | `TargetNotFound`, ask 안 불림 | 6 |
| 8 | 정상 | 가짜 LLM·출처·저장소, `collect(item, q, queries=고정 4개)` | 수집 | 프롬프트1 호출 0번, 보고 `queries` = 고정 4개 | 2 |
| 9 | 경계 | 8번 뒤 같은 검색어로 다시 수집 | 수집 | 가짜 내려받기·임베딩 0번 | 4 |
| 10 | 정상 | `retrieve_node`에 `search_queries` 있음 / 없음 | 실행(가짜 collect·검색) | 있으면 그 검색어를 `collect`에, 없으면 `queries=None` | 2 |

## 결과

- 2026-12-07: 새 테스트 16개(케이스 2는 입력별 6개로 나눔), AI 서버 전체 109 통과. 처음부터 통과: 5번(회귀 보호), 10번의 「없으면 None」 쪽(있는 쪽은 Red). 리뷰 ✅ 반려 0회. 리팩터링 제안 2개(`/ask`·`/checklist` 로그 구조 묶기는 세 번째 생기면, 어댑터 `__call__`·`checklist` 공통 부분 빼기) 안 함. 범위 밖 없음 (작업 트리 CRLF 경고는 저장소에는 LF로 들어감).
- 2026-12-07 리뷰 반영 (#807·#808·#809 예진 참고, 지은 결정): 근거 없음 `notice`를 `/ask` 고정 문구로(어댑터), 실패 문서가 있으면 검색어를 적지 않음(`collect`). 새 테스트 3개(`test_checklist_notice.py` 2, `prespec_rag/test_collect_retry.py` 1), 기존 테스트 변경 없음, AI 서버 전체 112 통과. 수용 기준 8·9번 추가.
