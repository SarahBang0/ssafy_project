# 사전규격 RAG (FR-AI-01 원본 코드)

예진이 AI 코어 개인 과제(2026-10)로 만든 「사전규격 브리핑 챗봇」의 RAG 부분이다.
FR-AI-01(`docs/features.md` 4-C)에서 FastAPI로 감싸 Spring이 부를 원본으로 옮겨 두었다.
FastAPI(`ai/server/app/`)는 `app/prespec_adapter.py`로 이 패키지를 부르고, 사업 정보는 DB(`pre_spec`)에서 질문마다 읽어 넣는다 (FR-AI-01.5, `docs/requirements/AI.md` 정한 것 33~36).

- 무엇을 하나: 사전규격 1건을 고르고 질문하면, 그 사업의 규격서(PDF·HWP·HWPX)를 그때 내려받아 색인하고, 찾은 근거만으로 답한다. 답에는 `[근거 n]`과 출처(파일명 · 위치 · 원문 링크)가 붙고, 근거가 없으면 「사전규격 문서에서 확인되지 않습니다」라고 답한다.
- 구조와 겪은 문제 13가지: [docs/설계문서.md](docs/설계문서.md)
- 데이터 출처와 이용 조건: [DOMAIN.md](DOMAIN.md)

## 1. 넣은 것과 뺀 것

| 넣은 것 | 파일 |
|---|---|
| 질의응답 흐름 (LangGraph `retrieve → generate`) | `rag_graph.py` |
| 검색어 추출 → 문서 선별 → 청킹 → 색인 | `doc_index.py`, `doc_sources.py`, `doc_loader.py`(PDF·HWP·HWPX 글자 추출), `check_spec_files.py`(파일 이름 함수만 씀) |
| 검색 (메타 청크 + 규격서 Top-k, MMR) | `retriever.py`, `vector_store.py` |
| 근거 번호 다시 매기기, 금액 비교 | `citations.py`, `amounts.py` |
| 브리핑 카드 · 준비 체크리스트 | `briefing.py` |
| 프롬프트 · 설정 · GMS 연결 · 외부 호출 | `prompts.py`, `config.py`, `providers.py`, `http_client.py` |
| 사전규격 1건 → 색인 텍스트 (사업 정보는 요청마다 주입) | `prespec_data.py` |
| 테스트 (LLM·네트워크 없이 돎) | `ai/server/tests/prespec_rag/test_extract_queries.py`, `test_http_client.py` |

| 뺀 것 | 이유 |
|---|---|
| Streamlit 화면 (`app.py`, `styles.py`) | 화면은 Vue에서 만든다 |
| 수집 (`collect_prespec.py`)과 수집한 목록 `data/prespec_items.json` | 레포는 FR-DATA-09가 `pre_spec` 테이블에 모은다 (3장) |
| 조건 탐색 (`explore.py`) | 자연어 검색(AI-04)은 범위 밖이다. `prompts.py`의 프롬프트4·5도 이것용이라 지금은 안 쓴다 |
| 과제 제출물 (체크리스트·검증 문서·화면 캡처·검증 스크립트), 개발 메모 `CLAUDE.md` | 과제 평가용이다 |
| `tests/test_req_tags.py` | 뺀 검증 스크립트를 실행하는 테스트라 |
| 메타 색인 `index_meta.py`, `prespec_meta` 컬렉션 | 사업 정보는 DB에서 읽은 행으로 메타 근거를 바로 만든다 (FR-AI-01.5) |
| 재공개 계산 (`registered_at`, `republish_count`) | 전체 목록이 없어 계산하지 않는다 |
| `.env` 읽기 (`python-dotenv`) | 환경변수만 쓴다. `CHAT_MODEL`은 `gpt-6-luna`로 고정 |

원본에서 바꾼 것은 넷이다.

- User-Agent의 저장소 주소를 과제 저장소(SSAFY GitLab) → 이 레포로 바꿨다 (`config.py:38`, 테스트 1곳).
- `docs/설계문서.md`에서 뺀 파일로 가던 링크를 풀고, 증빙 줄을 뺐다.
- 과제 요구사항 번호(코드 주석·문서)와 설계문서의 요구사항 대응 장 두 개(화면 구성, 비기능 요구사항)를 뺐다. 장 번호는 한 칸씩 당겼다.
- `requirements.txt`에서 화면용 `streamlit`을 뺐다.

## 2. 돌려 보기

Python 3.12. 레포 루트가 아니라 `ai/server`에서 한다.

```bash
cd ai/server
python3.12 -m venv .venv && source .venv/bin/activate
pip install -r requirements-dev.txt
pytest -q        # GMS를 부르지 않는다
```

질문까지 하려면 환경변수를 설정한다 (`.env`는 읽지 않는다).

| 이름 | 뜻 | 필수 |
|---|---|---|
| `GMS_KEY`, `GMS_BASE_URL` | SSAFY GMS 키와 OpenAI 호환 주소 | ✅ |
| `AI_DATA_DIR` | 저장 폴더. 없으면 `ai/server/data` | 선택 |
| `EMBED_MODEL` | 임베딩 모델 (기본 `text-embedding-3-small`). 채팅 모델은 `gpt-6-luna` 고정 | 기본값 있음 |
| `CHUNK_SIZE`, `TOP_K`, `SEARCH_TYPE` 등 | 청킹·검색 설정. 기본값과 뜻은 `config.py` | 선택 |

실행하면 `<AI_DATA_DIR>/prespec/chroma_db/`(벡터 DB · 수집 기록 · 브리핑 결과)와 `spec_files/`(내려받은 규격서)가 생긴다. 커밋하지 않는다.

## 3. FR-AI-01로 옮길 때 볼 것

**부를 함수**

```python
from rag_graph import ask
state = ask("R26BD00284466", "평가 배점이 어떻게 돼?")
state["answer"]      # [근거 n]이 붙은 답 (마크다운)
state["citations"]   # [{n, title, source_type, loc, label, url, chunk_id}] 답에 실제로 쓴 근거만, 1부터
state["notice"]      # 인용이 하나도 없을 때 안내 (없으면 빈 값)
state["doc_notice"]  # 읽을 수 있는 규격서가 없어 사전규격 정보만으로 답했을 때 안내

import briefing
briefing.make("R26BD00284466", "briefing")   # 또는 "checklist". 한 번 만들면 저장해 두고 다시 쓴다
```

**바꿔야 하는 곳**

1. **사업 정보는 요청마다 주입한다.** `app/prespec_adapter.py`가 DB의 `pre_spec.raw_json` 행을 `prespec_data.set_item_source`로 넣고 `ask`를 부른다. 원본이 쓰던 `data/prespec_items.json`은 없다. 원본은 `getPublicPrcureThngInfoServcPPSSrch`, 레포(D-27)는 `getPublicPrcureThngInfoServc`로 수집해서 필드 이름(`bfSpecRgstNo`, `prdctClsfcNoNm`, `specDocFileUrl1~5` 등)이 같은지 확인해야 한다.
2. **진행 상태.** `ask(..., on_status=함수)`로 「검색어를 뽑는 중…」 같은 단계 문구를 받는다. 화면에 안 보여 줄 거면 빼면 된다.
3. **응답 시간.** 처음 묻는 사업은 규격서를 내려받아 색인하느라 평균 25초, 이미 수집한 사업도 14~23초 걸렸다 (GMS 응답이 대부분). Spring에서 부를 때 타임아웃을 60초보다 길게 두거나, 비동기로 받아야 한다.
4. **같이 띄울 것.** `chroma_db/`와 `spec_files/`가 서버 디스크에 남아야 다음 질문이 빠르다.

본공고 RAG(입찰 레이더)와 합치는 방법, FastAPI 주소·응답 모양은 AI-01 `/req`에서 정한다.
