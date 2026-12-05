# FR-AI-01.5 사전규격 흐름 (예진 RAG 연결)

이슈 #779 · PR (미정) (01.3 위에 쌓음) · 수용 기준 [AI.md 「FR-AI-01.5」](../../requirements/AI.md) · 결정 D-84 6번, D-89 · 커밋 옮기기 `01e07932` / Red `c5e71f5a` / Green `1a00beb8` · `--fast`

## 빈틈 질문

- 원본 폴더 `ai/prespec-rag/`: A. `ai/server/prespec_rag/`로 `git mv` / B. 복사하고 원본 둠 / C. 원본 자리에서 import → **A** (지은). 원본이 한 벌이고 이력이 남는다. AI.md 정한 것 33번.
- 메타 근거: A. 질문 때 DB 행으로 바로 만듦 / B. 켤 때·매일 전체 색인 / C. 질문 때 그 한 건만 색인 → **A** (지은). 메타 근거는 ID로 꺼내는 것이라 임베딩이 필요 없다. 정한 것 34번.
- 두 흐름 설정: A. `AI_DATA_DIR` 하나 + 흐름별 하위 폴더, 모델은 코드 / B. 흐름별 접두사 환경변수 / C. 원본 이름 그대로 → **A** (지은). 정한 것 35번.
- 정한 것: `loc` 없음 → `""`, `url` `""` → `null`, `doc_notice` `""` → `null` (정한 것 36번). 사전규격 원문 필드 이름은 샘플로 확인(AI.md 「확인 필요」에서 닫음). 브리핑(`briefing.py`)은 옮기기만 하고 연결하지 않는다.

## 테스트 케이스 표 (2026-12-05 지은 승인, 빠른 모드)

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 원본 결과 `{answer, citations[n,title,loc,url,source_type…], notice, doc_notice}` | 어댑터 호출 | `RagResult(답, 근거 title·location·url)`, 다른 칸 버림 | 2 |
| 2 | 경계 | `doc_notice` `""` / 문구, `loc` 없음, `url` `""` | 같음 | `None` / 그대로, `""`, `None` | 2·3, 정한 것 36 |
| 3 | 예외 | DB에 없는 번호 | 같음 | 「대상 없음」, 원본 그래프 안 불림 | 1 |
| 4 | 정상 | 사업 정보 | 어댑터·원본 코드 | DB(01.3)에서 읽음, 패키지에 `prespec_items.json`·`load_items` 없음 | 1 |
| 5 | 정상 | 메타 근거 | 검색 | DB 행으로 바로 만듦, 메타 컬렉션 안 읽음 | 정한 것 34 |
| 6 | 정상 | 환경변수 `CHROMA_DIR`·`CHAT_MODEL` 있음 | 설정 읽기 | 색인 폴더 `AI_DATA_DIR/prespec` 아래, 모델 `gpt-6-luna` 그대로 | 4, 정한 것 35 |
| 7 | 회귀 보호 | 옮긴 원본 테스트 2개 파일 | `pytest` | 통과 | 5 |
| 8 | 정상 | `create_app`에 주입 없음 | 앱 만들기 | 사전규격 흐름에 이 어댑터가 붙음 | 연결 |

## 결과

- 2026-12-05: 새 테스트 9개, 전체 81 통과(옮긴 원본 테스트 19개 포함). 리뷰 반려 1회: 기본 데이터 폴더 `ai/server/data`가 git에 잡힘 → `ai/server/.gitignore`에 `data/`(지휘자가 고침, `git check-ignore`로 확인), 재리뷰 대신 지은 확인. 리뷰가 직접 확인: LangGraph 노드가 다른 스레드에서 돌아도 동시 30개 요청의 사업 정보가 섞이지 않음(`ContextVar` + `finally` reset), 옮기기 커밋은 import만 바뀜. 리팩터링 제안 3개 중 2개 적용(안 쓰는 `META_COLLECTION`, README 옛 안내). 뺀 것: `index_meta.py`, 재공개 계산, `check_spec_files.py` 스크립트 부분, `DATA_GO_KR_KEY`, `python-dotenv`. 범위 밖 2줄(backlog: `providers.py` `.env` 문구, 설계문서 옛 설명).
