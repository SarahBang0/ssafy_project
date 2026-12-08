# 세부 요구사항: AI (공고·사전규격 질의응답)

상위 FR은 `docs/features.md`가 원본이다. 여기에는 `/req`로 정한 세부 요구사항·수용 기준만 둔다. 진행 상태는 GitHub 이슈.

## FR-AI-01 공고·사전규격 질의응답 RAG (서버) (#775)

상위: `features.md` 4-C (Must, 필수 13). `/req` 2026-12-05 방지은. 범위: **서버 몫만**이다. 화면(홈 「AI에게 묻기」 상자·챗봇 아이콘·AI 화면)은 예진이 프론트 `/req`로 나눠 이 표에 더한다. → 2차 화면은 오른쪽 아래 챗봇 창 하나다: FR-AI-01.13 (예진 2026-12-08, 아래 「프론트」).
결정: D-84 6번 그대로 (AI 서버 하나에 RAG 두 흐름, 강사님이 FastAPI 서버를 따로 두는 것을 허락함 12/05), D-89(이번 `/req`: 비동기 작업·새 라이브러리·코드 위치).

원본 코드: 공고 RAG = 방지은 「입찰 레이더」(비공개 레포 `SarahBang0/RAG_PJT`, AI 코어 2회차), 사전규격 RAG = 김예진 「사전규격 브리핑 챗봇」(레포 `ai/prespec-rag`, 2회차 core02를 옮긴 것). 두 원본 모두 Python 3.12 · LangGraph · ChromaDB · GMS(OpenAI 호환), 임베딩 `text-embedding-3-small`. 6차 팀 챗봇(`ssafy_Chatbot_PJT`)은 원본이 아니다.

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-AI-01.1 | AI 서버 뼈대: FastAPI, `GET /health`, 내부 키, 설정은 환경변수 | 백(Python) | - | S | #776 |
| FR-AI-01.2 | AI 서버 응답 모양: `POST /ask` 공통 응답과 오류 (RAG는 가짜) | 백(Python) | 01.1 | S | #777 |
| FR-AI-01.3 | AI 서버 DB 읽기(읽기 전용): 공고 최신 차수 원문·첨부, 사전규격 원문 | 백(Python) | 01.1 | M | #778 |
| FR-AI-01.5 | 사전규격 흐름: 예진 RAG 연결 | 백(Python) | 01.2, 01.3 | M | #779 |
| FR-AI-01.4 | 공고 흐름: 지은 RAG를 `ai/server/bid_rag/`로 옮겨 연결 | 백(Python) | 01.2, 01.3 | L | #780 |
| FR-AI-01.6 | Spring `AiClient`: AI 서버 호출, 제한 시간, 실패를 오류 코드로 | 백 | 01.2 | M | #781 |
| FR-AI-01.7 | 질문 접수 `POST /api/ai/questions` → 202 질문 번호, `ai_question` 테이블, 회원당 대기 1개 | 백 | 01.6 | M | #782 |
| FR-AI-01.8 | 작업자: 3개씩 처리하고 나머지는 줄, 상태 바꾸기, 취소 여부·기준 시각 적기 | 백 | 01.7 | M | #783 |
| FR-AI-01.12 | 켤 때 복구: 앱이 켜지기 전의 대기·처리 중 질문을 실패로, 그 뒤에 작업자 시작 | 백 | 01.8 | S | #784 |
| FR-AI-01.9 | 결과 조회 `GET /api/ai/questions/{questionId}` | 백 | 01.8 | S | #785 |
| FR-AI-01.10 | 정리: 7일 지난 질문 지우기 | 백 | 01.7 | S | #786 |
| FR-AI-01.11 | 배포: compose `ai` 서비스, 색인 볼륨, `.env` 키, CI pytest 잡 | 백 | 01.1 | M | #787 |
| FR-AI-01.13 | 오른쪽 아래 AI 챗봇 창 (공고·사전규격 상세에서 연결) | 프론트 | 01.7, 01.9 | M | #917 |
| FR-AI-01.14 | 로그인 메인 「AI에게 묻기」 상자 (찜한 사업을 골라 질문 → 챗봇 창) | 프론트 | 01.13, FR-BID-01.12 | M | #924 |

구현 순서: 01.1 → 01.2 → 01.3 → 01.5 → 01.4 → 01.6 → 01.7 → 01.8 → 01.12 → 01.9 → 01.10 → 01.11. 01.4를 나눌 때는 「내려받기·색인(01.4의 2·5번)」과 「답하기(3·4·6번)」로 나눈다. 01.5를 01.4보다 먼저 하는 것은 코드와 테스트가 이미 레포에 있어 두 흐름이 한 서버에서 도는 모양을 먼저 확인할 수 있어서다. 
### 정한 것 (2026-12-05)
1. AI 서버(FastAPI) **하나**에 두 흐름을 둔다. `targetType`이 `BID`면 공고 RAG, `PRE_SPEC`이면 사전규격 RAG (지은, D-84 6번).
2. 코드는 `ai/server/`에 FastAPI를 두고, 두 RAG를 독립 패키지 `ai/server/bid_rag/`·`ai/server/prespec_rag/`로 두어 어댑터 하나씩으로 부른다. 설정(모델·Chroma 폴더)도 흐름마다 따로다. HWP 읽기 등 겹치는 코드를 한 모듈로 뽑는 것은 backlog (지은).
3. 지은 RAG는 필요한 부분만 옮긴다(`rag/`·`data_prep/`·쓰는 `domain/`). 과제 제출물(체크리스트·증빙·스냅샷 JSON·Streamlit 화면)은 옮기지 않고 원본 주소를 README에 적는다. 예진 RAG를 옮긴 방식과 같다 (지은).
4. 질문은 **비동기**다. `POST`가 질문 번호를 바로 주고(202), 화면은 `GET`으로 상태와 답을 확인한다 (권장 간격 2초). 한 질문은 대체로 14~25초, 길면 61.7초 걸린다(#606) (지은).
5. 질문 작업은 DB 테이블 `ai_question`에 둔다. 상태는 `PENDING`(대기) → `RUNNING`(처리 중) → `DONE`(끝) / `FAILED`(실패) (지은).
6. 질문할 수 있는 사람은 **로그인한 회원이면 어느 공고·사전규격이든**이다. 찜한 사업만 고르는 것은 홈 상자 화면이 한다. 공공데이터라 찜으로 막아 지키는 것이 없고, 막으면 공고 상세 「이 공고에 묻기」와 자격 검사(FR-BID-06)가 찜 없이는 막힌다 (지은).
7. 동시 처리: 작업자 3개가 동시에 처리하고 나머지는 줄을 선다. 한 회원은 `PENDING`·`RUNNING` 질문을 하나만 가질 수 있다 (넘으면 429). 하루 횟수 제한은 두지 않는다 (GMS는 SSAFY 지원, backlog) (지은).
8. 질문과 답은 **7일** 두고 지운다. 내 질문 목록 API는 만들지 않는다 (AI 화면 그림에서 필요하면 더함). 이전 질문을 기억하는 후속 질문은 없다 (두 원본 RAG가 한 번짜리) (지은).
9. 근거는 두 흐름 모두 `{n, title, location, url}`로 맞춘다. `n`은 1부터 이어지고 `location`은 문자열(「3쪽」 등)이다 (지은).
10. 질문은 앞뒤 공백을 뺀 뒤 1~500자(코드포인트, 이모지 1자), 대상 번호는 1~40자 (지은 RAG 원본 `/api/ask`와 같음) (지은).
11. AI 서버는 같은 EC2의 compose 컨테이너로 두고 밖에 포트를 열지 않는다. Spring만 헤더 `X-Internal-Key`로 부른다 (지은, D-82 2번).
12. 테스트는 GMS·네트워크·실제 DB를 부르지 않는다. LLM·임베딩·문서 내려받기·DB 읽기를 가짜로 주입한다. Python은 pytest, Spring은 가짜 HTTP 서버. 실제 GMS는 사람이 한 번 돌려 본다 (지은).
13. CI에 pytest 잡을 더하되 `ai/**`가 바뀐 PR에서만 돈다 (지은).
14. 답이 만들어지는 중에 서버가 다시 켜지면(배포 등) 그때 `PENDING`·`RUNNING`이던 질문을 `FAILED`(`SERVER_RESTARTED`)로 바꾼다. 자동으로 다시 처리하지 않는다 (지은).
15. 취소된 공고(최신 차수 `status = CANCELED`)에도 답하고, 응답의 `canceled: true`로 화면이 안내를 붙인다 (지은).
16. 답 응답에 기준 시각 `collectedAt`(그 공고 최신 차수·사전규격을 마지막으로 수집한 시각)과 `answeredAt`을 넣는다 (지은, 실시간이 아닌 데이터 원칙).
17. 남의 질문 번호를 조회하면 403이 아니라 404다. 있는지도 알리지 않는다 (지은, 작은 선택).
18. 질문과 답의 내용은 로그에 남기지 않는다. 질문 번호·대상 번호·걸린 시간·결과 상태만 남긴다 (작은 선택).
19. 한 회원의 동시 접수는 접수 트랜잭션에서 그 회원 행을 `SELECT … FOR UPDATE`로 잠근 뒤 대기 중 질문을 확인하고 저장해서 막는다 (지은, 점검 뒤).
20. 켤 때 복구는 「`created_at`이 앱이 켜진 시각(주입한 시계) 이전인 `PENDING`·`RUNNING`」만 실패로 바꾸고, 복구가 끝난 뒤에 작업자를 시작한다 (지은, 점검 뒤). 이를 01.12로 뗐다.
21. 취소 여부(`canceled`)와 기준 시각(`collectedAt`)은 AI 서버가 아니라 Spring 작업자가 `DONE`으로 바꾸기 직전에 DB에서 읽어 적는다. 즉 **답한 시점** 값이다 (작은 선택, 점검 뒤).
22. 공고·사전규격 번호 비교는 대소문자까지 구분한다 (`BINARY` 비교). 기본 정렬이 대소문자를 구분하지 않기 때문이다 (REVIEW 정한 것 23번과 같은 이유, H2로는 못 잡아 MySQL에서 한 번 확인) (작은 선택).
23. 공고 첨부는 `bid_attachment`가 아니라 최신 차수 `raw_json`의 `ntceSpecDocUrl1~10`·`ntceSpecFileNm1~10`에서 읽는다 (D-54, `BidAttachmentReader`와 같음) (작은 선택).
24. 확인 순서: 접수는 401 → 400(입력) → 404(대상) → 429, 조회는 401 → 400(번호) → 404. 기관 리뷰(입력 검사가 뒤)와 다른 것은, 접수가 DB를 읽기 전에 틀린 입력을 거르는 편이 싸기 때문이다 (작은 선택).
25. AI 서버는 DB 읽기 전용 계정(`AI_DB_USER`, SELECT 권한만)으로 붙는다. Spring 계정 비밀번호를 AI 컨테이너에 주지 않는다. 계정 만들기는 01.11 (지은, 01.1 TDD 때).
26. FastAPI 테스트용 `httpx`는 개발용(`ai/server/requirements-dev.txt`)에만 둔다. 실행용 라이브러리는 그 세부가 쓸 때 더한다 (지은, 01.1 TDD 때).
27. 근거 번호 `n`은 AI 서버가 RAG가 준 순서대로 1부터 다시 매긴다. 어댑터는 `title`·`location`·`url`만 준다 (지은, 01.2 TDD 때). 01.4·01.5 어댑터는 답 본문의 `[n]` 표시와 순서를 맞춘다.
28. 근거가 없을 때 `notice`는 AI 서버가 고정 문구 「답의 근거가 된 문서를 찾지 못했어요. 원문을 확인해 주세요.」로 넣는다. `docNotice`는 RAG가 준다 (지은, 01.2 TDD 때).
29. `targetNo`는 받은 그대로 길이를 센다(앞뒤 공백을 빼지 않음, 01.3에서 없음). `question`은 앞뒤 공백을 뺀 값을 RAG에 넘긴다. JSON이 아니거나 칸이 없거나 형식이 다르면 400 `INVALID_INPUT`, 모르는 칸은 무시한다. 로그에는 `targetType`·`targetNo`·결과 코드·걸린 시간만 (작은 선택, 01.2 TDD 때).
30. AI 서버의 MySQL 드라이버는 PyMySQL이다. 질문마다 연결하고 닫는다 (지은, 01.3 TDD 때).
31. DB 읽기 테스트는 가짜 연결로 보낸 SQL·값을 보고, 차수 정렬(`009`·`010`·`099`·`100`)·대소문자·끝 공백 비교는 로컬 MySQL에서 한 번 돌려 TDD 기록에 남긴다 (지은, 01.3 TDD 때).
32. 첨부 주소·파일 이름은 앞뒤 공백을 빼고, 빈 주소는 건너뛰고 빈 이름은 없음(`None`)으로 둔다. 사전규격 규격서는 원문에 파일 이름이 없어 이름이 `None`이다. `raw_json`이 깨졌으면 첨부는 빈 목록이다 (Spring `BidAttachmentReader`와 같음, 작은 선택).
33. 예진 원본 `ai/prespec-rag/`는 `ai/server/prespec_rag/`로 `git mv`로 옮기고 import만 패키지 방식으로 바꾼다. 원본 테스트도 함께 옮긴다 (지은, 01.5 TDD 때. PR에서 예진에게 알림).
34. 사전규격 메타 근거는 질문 때 DB 행(01.3)으로 바로 만든다. 메타 전체 색인(`index_meta.py`)과 전체 목록이 필요한 재공개 계산(`load_items`·`republish_count`)은 뺀다 (지은, 01.5 TDD 때).
35. AI 서버 데이터는 `AI_DATA_DIR` 한 곳(배포 때 볼륨 하나) 아래 흐름별 하위 폴더(`prespec/`·`bid/`)에 둔다. 값이 없으면 `ai/server/data`. 채팅 모델은 흐름마다 코드에 고정한다(사전규격 `gpt-6-luna`). `.env` 읽기(`load_dotenv`)와 흐름별 `CHROMA_DIR`·`CHAT_MODEL` 환경변수는 쓰지 않는다 (지은, 01.5 TDD 때).
36. 원본 근거의 `loc`이 없으면 `location`은 빈 문자열, `url`이 빈 문자열이면 `null`이다. `doc_notice`가 빈 문자열이면 `null`이다 (작은 선택).
37. 공고 흐름은 원본의 「공통 규정」(스냅샷 전체 공고의 계약예규 PDF 모음)과 그것에만 쓰던 프롬프트1(법령 검색어)을 뺀다. 그 공고에 붙은 첨부만 근거다. AI 서버는 공고 한 건만 읽기 때문이다(01.3). DB에서 전체 첨부를 읽는 안은 backlog (지은, 01.4 TDD 때).
38. 공고 흐름의 PDF 글자 추출은 원본 PyMuPDF(AGPL, 새 라이브러리) 대신 이미 있는 pypdf로 한다 (지은, 01.4 TDD 때).
39. 공고 흐름은 PDF만 읽는다. 공고서 PDF가 없거나(HWP만·첨부 없음) 못 내려받거나 못 읽으면 `docNotice`는 「읽을 수 있는 공고서가 없어 공고 정보만 보고 답했어요.」이다. 공고서가 아닌 첨부가 실패하면 로그만 남긴다. HWP 읽기는 두 흐름 공통 모듈 backlog(정한 것 2번)와 함께 (지은, 01.4 TDD 때. 문구는 사전규격에 맞춘 작은 선택).
40. 공고 흐름 근거: 공고 정보는 title 「공고 정보」·location 빈 문자열·url 상세 주소(`bidNtceDtlUrl`, 없으면 `null`), 첨부는 파일 이름(없으면 「공고 첨부」)·「n쪽」·첨부 주소, 용어 설명은 「용어 설명」·출처·`null`. 답 본문의 `[근거 n]`은 처음 나온 순서로 1부터 다시 매겨 `citations` 순서와 맞춘다 (작은 선택).
41. 같은 공고의 내려받기·색인은 잠금으로 한 번에 하나만 한다. 작업자가 3개를 동시에 처리해서다(01.8) (작은 선택).
42. 원본 로그 중 답 내용을 남기던 것(단정 문장 다시 쓰기, 인용 없는 답 차단)은 내용 없이 남긴다 (정한 것 18번, 작은 선택).
43. 공고 흐름의 채팅 모델 `gpt-4.1-mini`, 임베딩 `text-embedding-3-small`, LLM 제한 12초·재시도 2번은 원본 그대로 코드에 고정한다. 데이터는 `AI_DATA_DIR/bid/`. 용어 사전을 읽는 PyYAML은 langchain-core가 이미 설치하는 6.0.4를 `requirements.txt`에 적는다 (작은 선택).
44. Spring `AiClient` 실패는 전용 `AiCallException`(코드 `AI_TIMEOUT`·`AI_UNAVAILABLE`·`AI_FAILED`·`TARGET_NOT_FOUND`)이다. 화면 응답용 `ErrorCode`와 섞지 않는다. 200인데 본문이 JSON이 아니거나 `answer`가 없으면 `AI_FAILED`, 5xx는 본문 `code`가 `AI_FAILED`면 상태 번호와 관계없이 `AI_FAILED`, 아니면 `AI_UNAVAILABLE` (지은, 01.6 TDD 때).
45. `AI_BASE_URL`·`AI_INTERNAL_KEY`가 비어도 Spring은 켜진다. 부를 때 요청하지 않고 `AI_UNAVAILABLE`, 로그 「AI 서버 설정이 비어 있어요」 (구글 로그인과 같은 방식) (지은, 01.6 TDD 때).
46. 「확인 필요」의 프롬프트 위치 규칙은 이 FR에서 고치지 않고, 따로 하네스 PR로 `backend/CLAUDE.md`에 「AI 서버(Python) 프롬프트는 `ai/server` 안」 한 줄을 더해 예진 리뷰를 받는다 (지은, 01.6 TDD 때).
47. `ai_question` 칼럼: `id` BIGINT 자동 증가, `member_id` BIGINT FK(ON DELETE CASCADE), `target_type` VARCHAR(10) CHECK(`BID`·`PRE_SPEC`), `target_no` VARCHAR(40), `question` VARCHAR(500)(utf8mb4), `status` VARCHAR(10) CHECK 네 값, `answer_json` MEDIUMTEXT(JSON 문자열, H2와 같게 동작하도록 JSON 타입은 안 씀), `error_code` VARCHAR(30), `canceled` BOOLEAN, `collected_at`·`created_at`·`started_at`·`finished_at` DATETIME(KST), 색인 `(member_id, status)`·`(status, created_at)` (지은, 01.7 TDD 때).
48. 429 `AI_QUESTION_IN_PROGRESS`는 기다리는 질문 번호를 `error.details.questionId`로 준다. 화면을 새로고침해도 그 번호로 이어서 기다릴 수 있다 (기관 리뷰 409 `details.reviewId`와 같은 방식) (지은, 01.7 TDD 때).
49. 동시 접수(정한 것 19번)는 H2에서 스레드 2개 테스트로 보고, 로컬 MySQL에서 한 번 돌려 TDD 기록에 남긴다. 대소문자 구분 비교(22번)도 그때 함께 본다 (지은, 01.7 TDD 때).
50. 정한 것 47번의 `question` 칼럼은 `VARCHAR(1000)`으로 둔다. 테스트 DB H2는 VARCHAR 길이를 UTF-16 단위로 세서 이모지 포함 500자(코드포인트)가 `VARCHAR(500)`에 안 들어간다. 500자 규칙은 서비스의 코드포인트 검사가 지키고 칼럼은 여유다 (지은, 01.7 Green 때).
51. 작업자는 스레드 3개짜리 일꾼 풀과 「빈 자리 수」를 둔다. 1초마다 빈 자리 수만큼만 `PENDING`을 가져가고, 끝나면(성공·실패·예외 모두) `finally`에서 자리를 돌려준다. 테스트는 「한 번 돌기」 메서드를 직접 부르고 가짜 `AiClient`로 멈춰 두기·실패를 만든다 (지은, 01.8 TDD 때).
52. `DONE`일 때 `answer_json`은 AI 서버 답 4칸 `{answer, citations[{n,title,location,url}], notice, docNotice}`를 JSON 문자열로 저장한다. 01.9는 이것을 그대로 읽는다 (지은, 01.8 TDD 때).
53. AI 서버가 답했어도 `DONE`으로 바꾸기 직전 대상(공고·사전규격)이 DB에 없으면 `FAILED` `TARGET_NOT_FOUND`로 둔다. 기준 시각 없이 답을 보여 주지 않는다 (지은, 01.8 TDD 때).
54. 켤 때 복구는 작업자 설정(`AiQuestionWorkerConfig`)이 작업자 빈을 만들기 전에 부른다. 빈 만들기는 예약 작업 시작보다 항상 앞이라 「복구 뒤 작업자」가 저절로 지켜진다. 복구 실패는 잡아서 로그만 남긴다. 작업자를 끄면(`ai.worker.enabled=false`) 복구도 안 돈다 (처리할 주체가 없어 상관없음) (지은, 01.12 TDD 때).
55. 7일 지난 질문 정리(01.10)는 작업자와 같은 설정 `ai.worker.enabled`로 켜고 끈다. 켤 때 정리는 복구(54)처럼 작업자 설정이 빈을 만들 때 부르고, 실패하면 로그만 남긴다 (지은, 01.10 TDD 때).
56. AI 서버 이미지와 CI는 Python 3.12다(금액 정규식의 원자 그룹은 3.11 이상). pytest가 멈추는 경우는 새 라이브러리(`pytest-timeout`) 없이 CI 잡 `timeout-minutes: 10`으로 끊는다 (지은, 01.11 때).
57. AI 서버의 읽기 전용 DB 계정 `bidalarm_ai`(AI 서버가 읽는 `bid_notice`·`pre_spec` 두 표의 `SELECT`만, #844 예진 리뷰)는 운영 DB가 이미 있어 `docs/runbook/배포.md` 17단계 SQL로 사람이 한 번 만든다. 초기화 스크립트는 두지 않는다 (지은, 01.11 때).
58. `ai` 컨테이너 메모리 상한은 처음 1.5GB(`mem_limit: 1536m`)로 두고, 질문 세 개를 동시에 돌려 잰 값을 배포.md 17단계 표에 적어 고친다 (지은, 01.11 때).
59. pytest는 `ci.yml`이 아니라 따로 `.github/workflows/ai.yml`에 두고 `paths: ai/**`로 거른다. 수용 기준 5번 문구를 이에 맞춰 고쳤다 (지은, 01.11 때).

### FR-AI-01.1 AI 서버 뼈대
- 1. `GET /health`는 키 없이 200 `{"status":"ok"}`다.
- 2. `/health` 밖의 주소는 `X-Internal-Key`가 없거나 틀리면 401 `{"code":"UNAUTHORIZED"}`다. 비교는 시간이 일정한 비교(`hmac.compare_digest`)로 한다.
- 3. 필수 환경변수(`AI_INTERNAL_KEY`, `GMS_KEY`, `GMS_BASE_URL`, `AI_DB_HOST`·`AI_DB_PORT`·`AI_DB_NAME`·`AI_DB_USER`·`AI_DB_PASSWORD`)가 비어 있거나 공백뿐이면 서버가 켜지지 않고, 빠진 **이름만** 로그에 나온다 (값은 안 나온다).
- 4. 키 값은 어떤 응답·로그에도 나오지 않는다.
- 5. pytest가 GMS·네트워크·DB 없이 돈다. 실행 방법을 `ai/server/README.md`에 적는다.

### FR-AI-01.2 AI 서버 응답 모양 (`POST /ask`)
- 요청 `{targetType, targetNo, question}`.
- 1. 성공 200 `{answer, citations: [{n, title, location, url}], notice, docNotice}`. `citations`의 `n`은 1부터 빈틈 없이 이어진다.
- 2. 근거가 하나도 없으면 `citations`는 `[]`이고 `notice`에 안내가 있다. 읽을 수 있는 문서가 없어 원문 정보만으로 답했으면 `docNotice`에 안내가 있다. 없으면 둘 다 `null`.
- 3. `targetType`이 `BID`·`PRE_SPEC`이 아니거나, `targetNo`가 1~40자가 아니거나, `question`이 앞뒤 공백을 뺀 뒤 1~500자가 아니면 400 `{"code":"INVALID_INPUT"}`이다. FastAPI 기본 422는 내지 않는다.
- 4. 대상이 DB에 없으면 404 `{"code":"TARGET_NOT_FOUND"}`다.
- 5. RAG 안에서 예외가 나면 500 `{"code":"AI_FAILED"}`다. 응답에 예외 내용·스택·키가 없다.
- 6. 위 1~5를 두 흐름 모두 가짜 RAG(함수 주입)로 확인한다. `BID`는 공고 흐름만, `PRE_SPEC`은 사전규격 흐름만 부른다.

### FR-AI-01.3 AI 서버 DB 읽기 (읽기 전용)
- 1. 공고 번호로 읽으면 그 공고의 가장 큰 `bid_ord` 행의 `raw_json`·`title`과, 그 `raw_json`의 `ntceSpecDocUrl1~10`·`ntceSpecFileNm1~10`(순번 순, 최대 10개)을 준다. `bid_ord`는 세 자리 문자열이라 `ORDER BY bid_ord DESC LIMIT 1`로 고른다 (`009`·`010`·`099`·`100`으로 확인).
- 2. 사전규격 번호로 읽으면 `pre_spec`의 `raw_json`·`title`을 준다. 규격서 주소는 `raw_json`의 `specDocFileUrl1~5`에서 읽는다.
- 3. 없는 번호는 「없음」이다. 앞뒤 공백이 붙은 번호, 대소문자만 다른 번호도 「없음」이다 (정한 것 22번).
- 4. 주소가 빈 첨부는 건너뛴다.
- 5. SQL은 `SELECT`만 있다. 운영에서는 읽기 전용 DB 계정을 쓴다 (01.11).
- 6. 테스트는 가짜 읽기 객체와 `docs/samples/`의 원문으로 한다.

### FR-AI-01.5 사전규격 흐름 (예진 RAG)
- 1. 사전규격 목록을 JSON 파일(`data/prespec_items.json`) 대신 01.3에서 읽는다. 파일을 읽는 코드가 없다.
- 2. 원본 `ask`의 결과(`answer`·`citations`·`notice`·`doc_notice`)를 01.2 모양으로 바꾼다 (`doc_notice`→`docNotice`, `loc`→`location`, 그 밖의 근거 칸은 버림).
- 3. 읽을 수 있는 규격서가 없으면 `docNotice`가 채워진다.
- 4. 두 흐름은 서로의 설정(채팅 모델·Chroma 폴더·컬렉션 이름)을 바꾸지 않는다. 같은 프로세스에서 두 흐름을 번갈아 불러도 각자 설정 그대로다.
- 5. 원본 테스트(`tests/`)가 옮긴 뒤에도 통과한다.

### FR-AI-01.4 공고 흐름 (지은 RAG)
- 1. 공고 목록은 스냅샷 JSON 대신 01.3에서 받는다. 스냅샷을 읽는 코드가 없다.
- 2. 공고서는 01.3이 준 첨부 주소에서만 내려받는다 (나라장터 웹을 긁지 않는다, 원본도 API가 준 주소만 씀).
- 3. 공고서가 있으면 답에 `[근거 n]`이 붙고 `citations[].location`에 쪽수(「3쪽」)가 있다.
- 4. 공고서를 못 내려받거나 못 읽으면 공고 정보만으로 답하고 `docNotice`가 채워진다.
- 5. 같은 공고를 두 번째 물으면 내려받기·색인을 다시 하지 않는다.
- 6. 근거를 못 찾으면 `citations`는 `[]`이고 `notice`가 채워진다.
- 7. 옮긴 코드의 README에 원본 주소와 옮기지 않은 것을 적는다.
- 3~6은 가짜 LLM·임베딩과 고정 PDF로 확인한다.

### FR-AI-01.6 Spring AiClient
- 1. AI 서버 주소·키는 환경변수(`AI_BASE_URL`, `AI_INTERNAL_KEY`)로 읽는다. 연결 제한 3초, 응답 제한 120초.
- 2. 정상 응답을 DTO로 바꾼다.
- 3. 응답 제한을 넘으면 `AI_TIMEOUT`, 연결 실패와 본문 `code`가 없는 5xx면 `AI_UNAVAILABLE`, 본문 `code`가 `AI_FAILED`인 500이면 `AI_FAILED`, 404면 `TARGET_NOT_FOUND`, 그 밖의 4xx(키 틀림 401 포함)면 `AI_FAILED`인 예외다. 다시 시도하지 않는다. 401은 설정 오류라 로그에 「AI 서버 키 거절」을 따로 남긴다 (키 값은 없이).
- 4. AI 서버가 꺼져 있어도 Spring은 켜지고 다른 API는 그대로다 (켤 때 AI 서버에 붙어 보지 않는다).
- 5. 테스트는 가짜 HTTP 서버로 한다. 키가 헤더에 실려 가는지도 본다.

### FR-AI-01.7 질문 접수 `POST /api/ai/questions`
- 요청 `{targetType, targetNo, question}` → **202** `data: {questionId, status: "PENDING"}`.
- 1. Access가 없거나 만료·잘못되면 401, 탈퇴한 회원의 남은 Access도 401이다.
- 2. 확인 순서는 401 → 400(입력) → 404(대상) → 429(대기 중) 이다.
- 3. 입력 규칙은 정한 것 10번이다. 어기면 400 `INVALID_INPUT`. `targetType`은 `BID`·`PRE_SPEC` 두 값만 (대소문자 그대로).
- 4. 대상이 없으면 404 `BID_NOT_FOUND`(공고 `bid`에 없음) / `PRE_SPEC_NOT_FOUND`이다. 번호는 대소문자까지 그대로 비교한다 (정한 것 22번).
- 5. 그 회원의 `PENDING`·`RUNNING` 질문이 있으면 429 `AI_QUESTION_IN_PROGRESS`이고 행을 만들지 않는다. 동시에 두 번 보내도 행은 하나만 생긴다 (정한 것 19번).
- 6. 정상이면 `ai_question`에 `PENDING` 행을 만든다 (질문은 앞뒤 공백을 뺀 값, `created_at`은 주입한 시계의 KST).
- 7. 테이블 `ai_question`: `id`, `member_id`(FK, 회원이 지워지면 함께 지움), `target_type`, `target_no`, `question`, `status`(CHECK 네 값), `answer_json`(NULL), `error_code`(NULL), `canceled`(NULL), `collected_at`(NULL), `created_at`, `started_at`(NULL), `finished_at`(NULL). 칼럼 형식·길이·색인(`member_id, status`·`status, created_at`)은 `/tdd` 케이스 표에서 정하고 `schema.sql`·03-ERD에 반영한다. `question`은 500자(이모지 포함)가 들어가야 한다.
- 8. 07 명세에 접수·조회 두 절과 폴링 안내(2초)를 더한다.

### FR-AI-01.8 작업자
- 1. 작업자는 주기적으로(1초) `PENDING`을 찾아 처리한다. 동시에 처리하는 것은 3개까지이고 나머지는 기다린다. 순서는 `created_at, id` 오름차순이다.
- 1-1. 하나를 가져갈 때 `UPDATE … SET status='RUNNING' WHERE id=? AND status='PENDING'`의 바뀐 행이 1일 때만 처리한다 (두 번 처리하지 않음).
- 2. 처리를 시작하면 `RUNNING`과 `started_at`, 끝나면 `DONE`과 `answer_json`·`finished_at`, 실패하면 `FAILED`와 `error_code`·`finished_at`이다. 실패 코드와 화면 문구(`errorMessage`, 01.9):

  | `error_code` | 언제 | `errorMessage` |
  |---|---|---|
  | `AI_TIMEOUT` | AI 서버가 120초 안에 답하지 않음 | 답을 만드는 데 너무 오래 걸렸어요. 다시 물어봐 주세요 |
  | `AI_UNAVAILABLE` | AI 서버에 연결 못 함, 본문 없는 5xx | 지금 AI를 쓸 수 없어요. 잠시 뒤 다시 물어봐 주세요 |
  | `AI_FAILED` | AI 서버의 `AI_FAILED`, 그 밖의 4xx, 작업자 안의 예상 못 한 예외 | 답을 만들지 못했어요. 다시 물어봐 주세요 |
  | `TARGET_NOT_FOUND` | 접수 뒤 대상이 없어짐 | 공고나 사전규격을 찾을 수 없어요 |
  | `SERVER_RESTARTED` | 처리 중에 서버가 다시 켜짐 (01.12) | 서버가 다시 켜져 답을 만들지 못했어요. 다시 물어봐 주세요 |
- 3. `DONE`으로 바꾸기 직전에 Spring이 대상의 `collected_at`과 (공고면) 최신 차수가 `CANCELED`인지를 DB에서 읽어 `collected_at`·`canceled`에 적는다 (정한 것 21번, 답한 시점 값).
- 4. 한 질문이 실패해도 다음 질문은 처리된다. 실패·시간 초과 뒤에도 처리 자리가 돌아온다 (자리가 새지 않는다).
- 5. 테스트는 가짜 `AiClient`와 고정 시계로 한다 (실패·시간 초과·성공이 섞인 경우 포함).

### FR-AI-01.12 켤 때 복구
- 1. 앱이 켜질 때, `created_at`이 켜진 시각보다 앞선 `PENDING`·`RUNNING` 질문을 `FAILED`(`SERVER_RESTARTED`)·`finished_at`으로 바꾼다 (정한 것 20번).
- 2. 켜진 시각 이후에 접수된 질문은 바꾸지 않는다.
- 3. 작업자(01.8)는 복구가 끝난 뒤에 시작한다.
- 4. 복구가 실패해도 앱은 켜지고 작업자는 시작한다 (로그만 남김).
- 5. 테스트는 고정 시계로 켜진 시각 1초 전·같은 시각·1초 뒤 접수를 본다.

### FR-AI-01.9 결과 조회 `GET /api/ai/questions/{questionId}`
- 200 `data: {questionId, targetType, targetNo, question, status, answer, citations, notice, docNotice, canceled, errorCode, errorMessage, collectedAt, createdAt, answeredAt}`. 시각은 ISO 8601 `+09:00`.
- 1. `DONE`이 아니면 `answer`·`citations`·`notice`·`docNotice`·`canceled`·`collectedAt`·`answeredAt`은 `null`이다. `FAILED`면 `errorCode`와 화면에 보일 `errorMessage`가 있다.
- 2. Access가 없거나 만료·잘못되면 401, 탈퇴한 회원의 남은 Access도 401이다.
- 3. 남의 질문, 없는 번호(`0`·`-1` 포함), `지금 − created_at ≥ 168시간`인 질문은 모두 404 `AI_QUESTION_NOT_FOUND`이다. 행이 아직 지워지지 않았어도 시간으로 판정한다. 번호가 숫자가 아니거나 Long을 넘으면 400. 고정 시계로 167시간 59분·168시간·168시간 1분을 본다.
- 4. `canceled`는 공고(`BID`)일 때만 `true`/`false`, 사전규격이면 `null`이다.

### FR-AI-01.10 정리
- 1. 매일 0시(KST)와 앱을 켤 때, `지금 − created_at ≥ 168시간`인 질문을 상태와 관계없이 지운다 (01.9와 같은 경계).
- 2. 탈퇴(`status = INACTIVE`)는 회원 행을 남기므로 탈퇴한 회원의 질문도 7일 안에 위 규칙으로 지워진다. 회원 행이 지워지는 경우(탈퇴 30일 뒤, FR-USER-09.5)에는 FK로 함께 지워진다. 따로 지우는 코드는 없다.
- 3. 지우다 실패해도 앱은 켜진다 (로그만 남김).
- 4. 테스트는 고정 시계로 167시간 59분·168시간·168시간 1분을 본다. 스케줄 식(`0 0 0 * * *`, `Asia/Seoul`)도 테스트로 확인한다.

### FR-AI-01.11 배포
- 1. `deploy/compose.yml`에 `ai` 서비스를 더한다. `ports`가 없어 밖에서 못 부르고, `app`만 compose 네트워크로 부른다.
- 2. Chroma와 내려받은 문서 폴더는 이름 있는 볼륨에 둔다. 컨테이너를 다시 만들어도 남는다.
- 3. `GMS_KEY`·`GMS_BASE_URL`·`AI_INTERNAL_KEY`·읽기 전용 DB 계정은 `deploy/.env`에서만 읽는다. 없으면 켜지지 않고 이름을 알려 준다 (기존 `:?` 방식).
- 4. `ai` 컨테이너에 메모리 상한을 두고, 질문 세 개를 동시에 돌려 MySQL·Spring과 함께 4GB 안에서 도는지 재서 `docs/runbook/배포.md`에 적는다.
- 5. GitHub 워크플로(`.github/workflows/ai.yml`, 정한 것 59)에 pytest 잡을 더하고 `ai/**`가 바뀐 PR에서만 돈다.
- 6. `docs/runbook/배포.md`에 확인 절차(`/health`, 실제로 한 번 묻기)와 오류별 해결을 더한다.
- 자동으로 확인되는 것은 5번이고, 1~4·6번은 배포 때 사람이 한 번 본다 (인프라라 TDD가 아니다).

### 범위 밖
- 화면 전부: AI 화면·홈 상자·챗봇 아이콘·기다리는 모습·폴링 (예진 프론트 `/req`).
- 자격 검사(FR-BID-06), 3줄 요약(FR-AI-02), 준비할 것 미리 보기(FR-PRESPEC-02), 체크리스트에 담기(FR-PLAN-06). 모두 이 AI 서버를 쓰는 별도 FR이다.
- 내 질문 목록, 하루 횟수 제한, 스트리밍(SSE), 후속 질문, 두 RAG의 공통 모듈 (backlog).

### 확인 필요
- ~~사전규격 원문 필드 이름이 원본과 레포에서 같은지~~ → 12/05 샘플(`docs/samples/prespec/…20260907-day.json`)로 확인: 원본이 쓰는 `bfSpecRgstNo`·`prdctClsfcNoNm`·`orderInsttNm`·`rlDminsttNm`·`specDocFileUrl1~5`가 모두 있다.
- GMS 키 하나로 두 흐름을 부를 때 속도 제한이 있는지, 두 흐름의 채팅 모델(`gpt-4.1-mini` / `gpt-6-luna`)을 하나로 맞출지 (01.4 뒤 실제로 한 번 돌려 보고).
- EC2 디스크에 색인·내려받은 문서가 얼마나 쌓이는지와 지울 규칙 (01.11).
- ~~`backend/CLAUDE.md`의 「프롬프트는 `resources/prompts/`」 규칙: 이 FR의 프롬프트는 AI 서버(Python)에 있다. 규칙 문구를 고칠지 (01.6 때).~~ → 정한 것 46번 (따로 하네스 PR).

### 프론트 (`/req` 2026-12-08 김예진)
PR #893으로 먼저 만든 화면을 기준으로 적었다.

#### 프론트 정한 것 (2026-12-08, 예진)
1. 2차의 AI 화면은 오른쪽 아래 챗봇 창 하나다. 홈 「AI에게 묻기」 상자와 따로 된 AI 화면은 만들지 않는다. 홈 상자는 로그인 메인(F2)을 만들 때 넣는다 (D-92, D-84 6번의 입구를 바꿈, 지은 확인 필요).
2. 창은 560×560이고 좁은 화면에서는 화면에 맞춘다.
3. 서버가 대상 없는 질문을 받지 않아, 공고·사전규격 상세의 「AI와 분석하기」로 대상을 연결해야 질문할 수 있다.
4. 「답변 중지」는 서버 취소가 없어 화면이 기다림만 그만두고, 늦게 온 답은 버린다. 429는 안내만 하고 앞 질문을 이어받지 않는다.

### FR-AI-01.13 오른쪽 아래 AI 챗봇 창
- 1. 화면 오른쪽 아래에 「AI에게 묻기」 버튼이 있고, 누르면 창(「AI에게 묻기」, 「대화 종료」, 닫기)이 열린다. Esc·닫기로 닫아도 대화는 남는다.
- 2. 비로그인이면 「로그인하면 AI에게 질문할 수 있습니다」와 「로그인」이다.
- 3. 대상이 없으면 「공고 상세나 사전규격 상세에서 「AI와 분석하기」를 누르면 그 문서에 대해 질문할 수 있습니다」이고, 상세 화면에 있으면 「지금 보는 문서 연결」이 있다. 연결되면 「이 공고에 묻는 중」·「이 사전규격에 묻는 중」과 「연결 끊기」다.
- 4. 추천 질문(공고 5개·사전규격 4개)을 누르거나 500자까지 써서 보내면(Enter, 한글 조합 중 Enter는 무시) `POST /api/ai/questions` `{targetType, targetNo, question}` 202 뒤 2초마다 `GET /api/ai/questions/{questionId}`를 부른다 (최대 3분).
- 5. 기다리는 동안 「답변을 준비하고 있습니다」, 입력이 막히고(「답변이 끝나면 입력할 수 있습니다」) 「답변 중지」가 있다. 중지하면 「답변을 중지했습니다」다.
- 6. 답 아래에 「근거 · …」, 취소 공고면 「취소된 공고입니다」, 기준 시각이 있다. 맨 아래에 「AI가 찾은 내용입니다 · 공고문 원문을 확인해 주십시오」(사전규격은 「공고문」 대신 「규격서」)가 있다 (12/08 #965).
- 7. 실패는 서버 `errorMessage`(없으면 「답변하지 못했습니다. 잠시 후 다시 시도해 주십시오」), 429 `AI_QUESTION_IN_PROGRESS`는 「이전 질문의 답변을 아직 만드는 중입니다. 잠시 후 다시 시도해 주십시오」다. 실패는 답 말풍선이 아닌 실패 안내(`role="alert"`)와 「다시 시도」이고, 누르면 같은 질문을 다시 보낸다 (12/08 #965).
- 8. 「대화 종료」나 로그아웃하면 대화와 연결을 비운다.

#### 프론트 정한 것 (로그인 메인, 2026-12-08, 예진)
5. 홈 「AI에게 묻기」 상자는 로그인 메인(FR-BID-01.12) 첫 화면 오른쪽에 둔다. 찜한 공고·사전규격을 골라 질문하면 오른쪽 아래 챗봇 창(01.13)이 그 대상으로 열리고 질문이 접수된다. 답은 창에서 한다 (D-92). 상자 안에는 답을 그리지 않는다.
6. 제안 질문은 고른 사업 하나에 답할 수 있는 것 3개이고, 누르면 바로 접수한다. 피그마의 「오늘 맞춤 공고 요약해 줘」·「마감 임박 공고 준비물 알려 줘」는 대상이 여럿이라 서버가 받지 않아 뺀다.
7. 「크게 보기」는 챗봇 창을 연다. 고른 사업이 있으면 그 대상으로 연다 (따로 된 AI 화면은 없다, D-92).

### FR-AI-01.14 로그인 메인 「AI에게 묻기」 상자
- 1. 로그인 회원의 로그인 메인 첫 화면에 「입찰떡 AI」 상자가 있고, 「물어볼 사업」 고르기에 찜한 공고·사전규격(`GET /api/watches?size=20`, 서버 정렬인 마감순 그대로, 최대 20개)이 「[공고] 제목」·「[사전규격] 제목」으로 나온다.
- 2. 찜이 없으면 「찜한 사업이 없습니다. 공고를 찜하면 여기서 바로 물어볼 수 있습니다」와 「공고 검색」(`/bids`)이고, 입력·제안 질문은 막힌다.
- 3. 사업을 고르고 질문을 쓰거나(Enter·보내기, 한글 조합 중 Enter는 무시, 500자까지) 제안 질문 3개(「사업 내용을 요약해 주십시오」·「참가 자격 조건이 있습니까」·「준비할 서류가 무엇입니까」) 중 하나를 누르면, 챗봇 창이 그 대상(`{type, no, title}`)으로 열리고 질문이 접수된다. 홈 상자 안에는 답을 그리지 않는다.
- 4. 사업을 고르지 않고 보내면 「물어볼 사업을 골라 주십시오」이고 요청이 가지 않는다.
- 5. 앞 질문이 진행 중이라 서버가 429 `AI_QUESTION_IN_PROGRESS`를 주면 창에 기존 문구 「이전 질문의 답변을 아직 만드는 중입니다. 잠시 후 다시 시도해 주십시오」가 보인다 (01.13 그대로).
- 6. 찜 목록을 못 부르면 상자 안에 「찜한 사업을 불러오지 못했습니다」와 「다시 시도」이고, 상자 밖 화면은 그대로다.
- 7. 360px에서 상자는 한 줄 폭이고, 고르기·제안 질문·입력·보내기가 세로로 쌓여 가로 스크롤이 없다.
