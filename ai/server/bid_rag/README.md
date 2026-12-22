# 공고 RAG (FR-AI-01.4 원본 코드)

지은이 만든 「공고 질의응답 RAG」(개인 프로젝트)를 AI 서버로 옮긴 것이다.
FastAPI(`ai/server/app/`)는 `app/bid_adapter.py`로 이 패키지를 부른다. 공고 정보는 질문마다 DB(`bid_notice`)에서 읽어 넣는다 (`docs/requirements/AI.md` 「FR-AI-01.4」, 정한 것 37~43).

- 원본: 비공개 레포 `SarahBang0/RAG_PJT`, 커밋 `6e56ba2`
- 무엇을 하나: 공고 1건을 고르고 질문하면, 그 공고의 첨부 PDF(공고서는 항상, 나머지는 LLM이 고른 것)를 그때 내려받아 색인하고, 찾은 근거만으로 답한다. 답에는 `[근거 n]`과 출처(공고 정보·파일 이름 · 쪽 · 원문 링크)가 붙고, 근거가 없으면 「제공된 문서에서 확인되지 않습니다」라고 답한다.

## 1. 넣은 것과 뺀 것

| 넣은 것 | 파일 |
|---|---|
| 질의응답 흐름 (LangGraph `retrieve → generate`) | `graph.py` |
| 첨부 후보 선별(프롬프트2) → 내려받기 → 청킹 → 색인 | `collector.py`, `doc_fetcher.py`, `doc_rules.py`, `chunking.py` |
| 검색 (공고 정보 1건 + 용어 설명 + 공고 문서 Top-k, 하이브리드) | `retriever.py`, `keywords.py`, `synonyms.txt`, `glossary.py`, `glossary.yaml`, `store.py` |
| 답 점검 (`[근거 n]` 읽기, 근거 없는 숫자, 단정 문장) | `citations.py`, `notices.py` |
| 공고 정보 → 근거 텍스트 | `bid_fields.py`, `item_text.py` |
| 프롬프트 · 설정 · LLM 연결 | `prompts/`, `config.py`, `llm.py` |
| 테스트 (LLM·네트워크 없이 돎) | `ai/server/tests/bid_rag/test_answer.py`, `ai/server/tests/test_bid_adapter.py` |

| 뺀 것 | 이유 |
|---|---|
| 공통 규정(공고 전체의 계약예규 PDF 모음, `build_common_pool`·`prune_common`·`match_common`, 국가/지방 구분 `gov_level.py`)과 프롬프트1(검색어 추출) | AI 서버는 공고 한 건만 읽는다. 그 공고 첨부만 근거로 쓴다 (정한 것 37) |
| 스냅샷 수집·`build_snapshot`·`daily_update` | 공고는 백엔드가 DB(`bid_notice`)에 모은다 |
| 메타 색인 `index_meta`, `bid_meta` 컬렉션, `pipeline.py` | 공고 정보는 질문 때 DB에서 읽은 행으로 바로 만든다. 연결은 `app/bid_adapter.py`가 한다 |
| 프롬프트4~6 (참가자격 체크카드·조건 탐색·후보 판정·매칭) | 이번 범위 밖이다 |
| Streamlit·웹 화면, API 서버 (`ui/`, `web/`, `api/`, `services/`) | 화면은 Vue에서 만든다 |
| 평가 스크립트·과제 제출물·`.env`·`config.yaml`·`settings.py` | 과제 평가용이다. 환경변수만 쓴다 |
| PyMuPDF | PDF 글자 추출을 `pypdf`로 바꿨다 (새 라이브러리·AGPL을 늘리지 않으려고, 정한 것 38) |
| HWP 읽기 | PDF만 읽는다. 공고서 PDF가 없으면 공고 정보만으로 답하고 안내를 붙인다 (정한 것 39) |

원본에서 바꾼 것

- 채팅 모델 `gpt-6-luna`(원본은 `gpt-4.1-mini`, D-119), 임베딩 `text-embedding-3-small`, LLM 제한 12초·재시도 2번은 `config.py`에 고정했다. 저장 폴더는 `AI_DATA_DIR/bid`(없으면 `ai/server/data/bid`)이고, GMS는 환경변수 `GMS_KEY`·`GMS_BASE_URL`이다 (정한 것 43).
- 같은 공고의 내려받기·색인은 `app/bid_adapter.py`의 공고별 잠금으로 한 번에 하나만 한다. 한 번 색인한 문서는 `collect_log.json`에 적어 서버를 다시 켠 뒤에도 다시 받지 않는다 (정한 것 41).
- 답 내용을 남기던 로그(단정 문장·근거 없는 숫자·인용 없는 답)와 LLM 응답 앞부분 로그는 내용 없이 남긴다. 질문·답 글자는 로그에 남기지 않는다 (정한 것 42).
- 답의 `[근거 n]`은 처음 나온 순서로 1부터 다시 매기고, 출처 목록(citations) 순서와 맞춘다 (정한 것 40).
- 프롬프트 3의 「공통 규정」 문구는 원본 그대로 두었다 (공통 규정 근거가 없어 효과는 없다).
