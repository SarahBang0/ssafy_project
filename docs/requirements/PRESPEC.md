# PRESPEC 요구사항 (세부)

상위 원본은 `docs/features.md`. 여기에는 세부 요구사항과 수용 기준만 둔다.

## FR-PRESPEC-01 사전규격 상세 (#760)

상위: `features.md` 4-B (Must, 백·프론트, 2차). `/req` 2026-12-05 방지은. 범위: **사전규격 상세 화면이 부를 서버 API `GET /api/pre-specs/{preSpecNo}`.** 화면은 예진 님 그림(12/7 오전)이 온 뒤 따로 `/req`를 한다. 근거: D-84 4번(사전규격 상세를 새로 만들고, 맞춤 공고 상세와 같은 구성, 찜·메모 자리), `api-notes.md` 4장 「사전규격 상세에 쓸 값」, `schema.sql` `pre_spec`·`watch`, 공고 상세 FR-BID-03(정한 것 1~33번)과 FR-WATCH-01.4. 점검: requirements-analyst (12/05).

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-PRESPEC-01.1 | 상세 조회: 번호 정리·검사(400) → `pre_spec` 한 행, 없으면 404 | 백 | FR-DATA-09 | S | #761 |
| FR-PRESPEC-01.2 | 상세 객체 `PreSpecDetail`: 칼럼 값, 빈 값 → `null`, 연결된 본공고 번호 목록 | 백 | 01.1 | M | #762 |
| FR-PRESPEC-01.3 | `raw_json`에서 읽기: 첨부 1~5번, 사업 기간 (납품 일수·납품 기한) | 백 | 01.4 | M | #763 |
| FR-PRESPEC-01.4 | 응답 조립: 기준 시각 `collectedAt`, `watched`·`memo` 자리, 01.3 읽기의 이음새 | 백 | 01.1·01.2 | S | #764 |
| FR-PRESPEC-01.5 | `GET /api/pre-specs/{preSpecNo}` API·선택 인증·400/404 + 07 명세 한 절 | 백 | 01.4 | M | #765 |
| FR-PRESPEC-01.6 | 로그인했으면 `watched`·`memo` 채우기 | 백 | 01.5 | S | #766 |

구현 순서: 01.1 → 01.2 → 01.4 → 01.5 → 01.3 → 01.6. 공고 상세(FR-BID-03)와 같게 API를 먼저 열고 `raw_json` 읽기를 뒤에 채운다. 01.4에서 읽기를 빈 몸체로 만들고 01.3은 그 몸체만 채워서, 앞 세부의 테스트를 고치지 않는다. 01.3과 01.6은 서로 기대지 않아 순서를 바꿔도 된다.

### 정한 것 (2026-12-05)
1. 범위는 서버 상세 API다. 화면, 「준비할 것 미리 보기」(FR-PRESPEC-02, AI), 본공고 연결 테이블과 공고 상세의 「사전규격 ○일 먼저 공개」(FR-DATA-10)는 넣지 않는다 (지은).
2. 응답 `data`의 키는 14개다: `preSpecNo`, `title`, `orderAgencyName`(발주기관), `demandAgencyName`(실수요기관, 카드와 같은 이름), `budgetAmount`, `opinionCloseAt`, `registeredAt`, `bidNoticeNos`, `attachments`, `deliveryDays`, `deliveryDeadline`, `collectedAt`, `watched`, `memo`. 품목(`prdctDtlList`)·SW사업 여부·담당자 이름과 전화·참조번호·변경일은 넣지 않는다. 그림에 자리가 생기면 한 칸씩 더한다 (지은).
3. 선택 인증이다: 로그인하지 않아도 200이고, 로그인하면 `watched`·`memo`가 그 회사의 찜이다 (공고 상세와 같음, D-28 2번) (지은).
4. `watched`·`memo`는 이 FR이 채운다 (01.6). 공고 상세의 FR-WATCH-01.4와 같은 규칙이다 (지은).
5. 첨부는 공고 상세와 같은 모양 `[{ "fileName": null, "url": "…" }]`이다. 조달청 응답에 파일 이름이 없어서 `fileName`은 늘 `null`이고, 화면이 순번을 붙인다 (BID 정한 것 25번) (지은).
6. 사업 기간은 두 값을 따로 준다: `deliveryDays`(정수, 납품 일수 `dlvrDaynum`)와 `deliveryDeadline`(날짜·시각, 납품 기한 `dlvrTmlmtDt`). 글자는 화면이 만든다 (BID 정한 것 10번) (지은). 샘플 244건 중 납품 기한은 127건에 `yyyy-MM-dd HH:mm:ss` 한 가지 모양으로 있고, 두 값이 함께 있는 건은 없었다.
7. 연결된 본공고는 번호 목록 `bidNoticeNos`만 준다. `bid` 테이블에서 찾거나 공고명·마감을 붙이지 않는다 (FR-DATA-10) (지은).
8. 번호만 맞으면 모두 보인다: 본공고가 연결된 것, 의견 마감이 지난 것, 키워드가 안 맞는 것도 나온다. 맞춤 목록의 숨김(D-27 2번)은 목록 규칙이지 접근 규칙이 아니다. 서비스는 현재 시각(`Clock`)을 쓰지 않는다 (지은).
9. 주소는 `GET /api/pre-specs/{preSpecNo}`, 없는 번호는 404 `PRE_SPEC_NOT_FOUND`다. 이 코드는 `ErrorCode`와 07 에러 코드 목록에 이미 있다 (D-37) (지은).
10. 기준 시각 `collectedAt`은 마지막 사전규격 수집 성공의 구간 끝(`CollectLogMapper.findLastPreSpecSuccessEnd()`)이다. 공고 상세와 같은 방식(D-24 2번)이다 (지은).
11. 변경일(`chgDt`)은 넣지 않는다. 본공고가 나와도 거의 바뀌지 않아(241건 중 200건이 등록 당일) 믿을 수 없다 (`api-notes.md` 94행) (지은).
12. 관례를 따른 것: 번호 정리는 BID 정한 것 3번과 같다 (앞뒤 공백 `strip()` → 빈 값 400 → 20자 초과 400 → 대문자). 번호 형식(`R26BD…`)은 검사하지 않는다. 빈 문자열은 `null`, 금액은 원본 그대로(0·1원 포함), 날짜는 `+09:00` ISO 8601이고 D-day·「마감 지남」 글자는 서버가 만들지 않는다. 새 라이브러리는 쓰지 않는다.
13. 상세 객체는 `PreSpecDetail.from(행, 읽은 값, 기준 시각, watched, memo)` 한 가지로 처음부터 만든다. 01.4는 `false`·`null`을 넘기고 01.6은 서비스만 고친다 (`from` 모양은 바뀌지 않는다). 읽기 이음새는 `PreSpecRawReader.read(행)` → `PreSpecRawValues(attachments, deliveryDays, deliveryDeadline)` 하나다 (지은이 정하지 않은 이름이라 `/tdd`에서 바꿀 수 있다).
14. (→ 12/05 01.6 `/tdd`, 13번의 「01.6은 서비스만 고친다」를 바꿈) 찜·메모는 공고 상세(FR-WATCH-01.4)와 같게 새 클래스 `WatchedPreSpecMarker`가 채운다. 컨트롤러가 `marker.mark(member, service.getDetail(번호))`를 부르고, `PreSpecDetail.withWatch(watched, memo)`로 두 칸만 바꾼다. 서비스와 `from` 모양은 그대로다. 대안: 서비스가 회원을 받음(01.4·01.5 테스트 12개 수정) / 서비스가 보안 컨텍스트에서 읽음(숨은 의존) (지은).

### FR-PRESPEC-01.1 상세 조회·번호 정리·404
- 1. 번호로 `pre_spec` 한 행을 `raw_json`까지 읽는다. 기존 매퍼 메서드(`findCleanedByNo` 등)와 그 테스트는 고치지 않고, 필요한 조회는 추가만 한다.
- 2. 없는 번호(`R26BD00000000`)는 404 `PRE_SPEC_NOT_FOUND`다.
- 3. 소문자(`r26bd00271675`)는 대문자로 바꿔 찾고, 돌려주는 번호는 DB 값이다.
- 4. 앞뒤 공백(일반·전각)은 지운 뒤 찾는다 (`" R26BD00271675 "` → 찾음). 번호 가운데 공백은 그대로 찾아 404다.
- 5. `null`·`""`·공백뿐이면 400 `INVALID_INPUT`이고 매퍼를 부르지 않는다. 정리한 뒤 20자는 찾고 21자는 400이다. 앞뒤 공백을 합쳐 22자여도 정리한 뒤 20자면 찾는다.
- 6. 본공고가 연결된 것(`bid_notice_nos` 있음)과 의견 마감이 지난 것도 나온다 (정한 것 8번).

### FR-PRESPEC-01.2 상세 객체 `PreSpecDetail`
- 1. 칼럼 값을 담는다: 예) `R26BD00271675` → 사업명 「스케일업그라운드 건립 설계 용역」, 발주기관 「포항공과대학교」, 배정예산 3170000000, 의견 마감 2026-09-12 23:59:00, 등록일 2026-09-07 07:05:58 (값은 `/tdd` 때 샘플로 다시 맞춘다).
- 2. 비어 있는 칼럼(기관·배정예산·의견 마감 등)은 값만 `null`이고 키는 남는다.
- 3. 배정예산 0·1원은 원본 그대로다.
- 4. `bid_notice_nos`를 쉼표로 나누고 앞뒤 공백을 지워 받은 순서대로 `bidNoticeNos` 목록을 만든다. 빈 조각은 건너뛰고, 중복은 처음 나온 자리만 남긴다 (`"A, B,,A"` → `["A","B"]`). 대소문자는 바꾸지 않는다. `NULL`·빈 문자열이면 `[]`다.
- 5. 읽은 값(첨부·사업 기간)·기준 시각·`watched`·`memo`는 `from`이 받은 그대로 담는다 (정한 것 13번).
- 범위 밖: 사전규격 상태(취소 등) 칸. 사전규격에는 취소가 없다 (WATCH 정한 것 24번).

### FR-PRESPEC-01.3 `raw_json`에서 첨부·사업 기간 읽기
- 1. 첨부: `specDocFileUrl1`~`5`를 번호 순서로 읽어 `[{ fileName: null, url }]`을 만든다. 모두 비면 `[]`다. `specDocFileUrl6`이 있어도 읽지 않는다 (샘플에 없어 만든 JSON으로 본다).
- 2. 주소가 빈 칸이거나 공백뿐이면 건너뛰고, 앞뒤 공백은 지운다. 1번이 비고 2번만 있으면 2번 하나만 나온다. 주소가 `http(s)://`로 시작하는지는 서버가 거르지 않는다 (BID-03.5와 같음). 값이 문자열이 아니면(숫자·객체) 그 칸은 건너뛴다.
- 3. 납품 일수: `dlvrDaynum`이 0보다 큰 정수 글자면 `deliveryDays`(Integer)다 (`"570"` → 570). 빈 값·`"0"`·`"-3"`·`"12.5"`·`"1,000"`·Integer를 넘는 값은 `null`이다.
- 4. 납품 기한: `dlvrTmlmtDt`가 `yyyy-MM-dd HH:mm:ss`면 그 KST 시각을 `deliveryDeadline`(`LocalDateTime`)으로 주고, 응답에서는 `2026-12-18T00:00:00+09:00` 모양이다. 비었거나, 모양이 다르거나(`2026-12-18`만), 없는 날짜(`2026-02-30 00:00:00`)면 `null`이고 로그는 남기지 않는다.
- 5. 두 값이 모두 있으면 둘 다 준다 (샘플에 없어 만든 JSON으로 본다).
- 6. `raw_json`이 깨졌거나 객체가 아니면(배열·문자열·`null`) 첨부 `[]`, 사업 기간 둘 다 `null`이고 사전규격번호가 든 WARN 로그를 남긴다 (`OutputCaptureExtension`). 상세는 200이다.
- 테스트는 실제 샘플 한 건을 `raw_json`에 넣는다. H2에서 JSON이 문자열로 두 번 감싸져 읽히면 멈추고 묻는다.

### FR-PRESPEC-01.4 응답 조립
- 1. 서비스가 받은 번호를 정리하지 않고 01.1에 넘긴다.
- 2. `collectedAt`은 마지막 사전규격 수집 성공의 구간 끝이다 (정한 것 10번). 성공한 수집이 없으면 `collectedAt`만 `null`이고 나머지는 그대로다.
- 3. 가짜 읽기가 준 첨부·사업 기간을 순서대로 담는다. 실제 읽기는 이 세부에서 빈 몸체(`[]`, `null`)이고, **빈 몸체는 테스트하지 않는다** (01.3이 몸체를 채울 때 이 세부의 테스트가 깨지지 않게, BID-03.3과 같음).
- 4. `watched`는 `false`, `memo`는 `null`을 넘긴다 (채우기는 01.6).
- 5. 01.1의 400·404는 감싸지 않고 그대로 올라가고, 그때는 읽기와 수집 이력을 부르지 않는다.

### FR-PRESPEC-01.5 `GET /api/pre-specs/{preSpecNo}`
- 1. `SecurityConfig`의 선택 인증 목록에 `GET /api/pre-specs/*`를 더한다. Authorization 헤더 없이 부른 요청이 보안 필터를 지나 200이다 (보안 설정을 포함한 테스트). `POST /api/pre-specs/x`, `GET /api/pre-specs`, `GET /api/pre-specs/x/y` 같은 다른 주소는 열지 않는다 (헤더 없으면 401). `GET /api/pre-specs/recommended`도 `/api/pre-specs/*`에 걸리지만 계속 로그인 필수다 (헤더 없으면 401, 선택 인증 목록보다 앞에서 막는다).
- 2. 200 `{ success: true, data, error: null }`. 경로 값을 고치지 않고 서비스에 넘긴다 (`/api/pre-specs/%20r26bd00271675%20` → `" r26bd00271675 "`).
- 3. `data`의 키가 정확히 정한 것 2번의 14개이고 `null`도 키가 남는다. `attachments`·`bidNoticeNos`는 늘 배열이다. 날짜는 `2026-09-12T23:59:00+09:00` 모양이다.
- 4. 404 `PRE_SPEC_NOT_FOUND`·400 `INVALID_INPUT`은 `success: false`, `data: null`이다. 그 밖의 예외는 500 `INTERNAL_ERROR`다.
- 5. Access가 만료·잘못됐으면 401이다. 공고 상세에 같은 테스트가 있으면 한 건을 같은 모양으로 옮기고, 없으면 리뷰에서 확인한다.
- 6. Swagger에 요약·설명·200/400/404 예시가 있다. 07 명세의 2차 API 표의 사전규격 줄과 선택 인증 설명에 이 주소를 더하고, 「사전규격 상세」 절(필드 표·오류)을 쓴다 (리뷰로 확인).
- 범위 밖: 화면, 1차 카드의 「사전규격서 내려받기」 버튼과 상세의 관계.

### FR-PRESPEC-01.6 `watched`·`memo` 채우기
- 1. 로그인 회원의 회사가 그 사전규격을 찜했으면(같은 회사의 다른 구성원이 찜했어도) `watched: true`, `memo`는 저장된 메모(없으면 `null`)다.
- 2. 찜하지 않았거나 다른 회사만 찜했거나 로그인하지 않았으면 `watched: false`, `memo: null`이다. 로그인하지 않았으면 `watch`를 조회하지 않는다.
- 3. 포기한 찜도 `watched: true`, `memo` 그대로다 (FR-WATCH-01.4 4번과 같음).
- 4. `pre_spec_no`가 같은 찜 행이면 그 행의 `bid_no` 값과 상관없이 `watched: true`다.
- 5. 소문자·공백이 든 주소로 찾아도 `watched`가 맞다 (DB의 사전규격번호로 찜을 찾는다).
- 6. 400·404이면 `watch`를 조회하지 않는다. 다른 필드는 01.5와 같다.
- 7. 사전규격용 조회는 매퍼에 사전규격 번호로 찾는 메서드를 추가만 하고, 찜을 채우는 일은 새 클래스나 이 FR의 서비스에서 한다. 공고 쪽 `findMemoByCompanyAndBidNo`·`WatchedBidMarker`는 고치지 않는다. 조회는 H2에 `company`·`pre_spec`·`watch`를 넣어 확인한다.
- 범위 밖: `watchId`를 응답에 넣기 (D-37 1번).

### 범위 밖 (다른 FR)
- 연결된 본공고의 공고명·마감, 본공고 상세의 「사전규격 ○일 먼저 공개」, 연결 테이블, 보드 자동 이동 → FR-DATA-10
- 준비할 것 미리 보기 → FR-PRESPEC-02
- 사전규격 상세 화면 → 예진 님 그림(12/7) 뒤 `/req`
- `pre_spec.spec_doc_url`을 1~5번 칸으로 넓히기 (지금은 `raw_json`에서 읽는다)

### 확인 필요
- 사전규격 첨부 파일 이름을 얻을 방법이 있는지 (조달청 응답에 없음).
- 연결 테이블이 생기면(FR-DATA-10) `bidNoticeNos`를 어디서 읽을지는 DATA-10 `/req`에서 정한다.

## FR-PRESPEC-02 준비할 것 미리 보기 (서버) (#795)

상위: `features.md` 4-C (Must). `/req` 2026-12-05 방지은. 범위: **서버 몫만**이다. 화면은 예진이 프론트 `/req`로 나눠 이 표에 더한다. 보드에 담기(FR-PLAN-06)와 공고 자격 검사(FR-BID-06)는 범위 밖.
기대는 것: FR-AI-01(AI 서버, 질문 줄 `ai_question`, 작업자, 결과 조회)과 FR-PRESPEC-01(사전규격 상세, 번호 정리·404).
원본 코드: 예진 사전규격 RAG `ai/prespec-rag/briefing.py`의 `TASKS["checklist"]` (질문 문구·검색어 4개·칸 3개 고정). 원본은 결과를 `chroma_db/briefing_cache.json`에 저장하지만 여기서는 쓰지 않는다.

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-PRESPEC-02.1 | 결과 모양 만들기: RAG 답(마크다운) → 세 칸 × 항목 + 근거 | 백(Python) | - | S | #796 |
| FR-PRESPEC-02.2 | AI 서버 `POST /checklist`: 검색어 뽑기 없이, 저장 없이 | 백(Python) | 02.1, AI-01.5 | M | #797 |
| FR-PRESPEC-02.3 | 저장 테이블 `pre_spec_checklist` + 조회 `GET /api/pre-specs/{preSpecNo}/checklist` | 백 | PRESPEC-01.1 | S | #798 |
| FR-PRESPEC-02.4 | 만들기 `POST /api/pre-specs/{preSpecNo}/checklist` (`ai_question.task` 칸 추가) | 백 | 02.3, AI-01.7 | M | #799 |
| FR-PRESPEC-02.5 | 작업자가 준비할 것 작업을 처리하고 저장, 내 질문 조회에 세 칸 | 백 | 02.2, 02.4, AI-01.6, AI-01.8, AI-01.9 | M | #800 |

구현 순서: 02.1 → 02.2 → 02.3 → 02.4 → 02.5. 02.1은 바로, 02.2는 AI-01.5 뒤, 02.4부터는 AI-01.7 뒤에 시작할 수 있다.

### 정한 것 (2026-12-05)
1. 처음 만들기는 AI-01 질문 줄(`ai_question`)을 다시 쓴다. 버튼 → 202 질문 번호 → 화면이 `GET /api/ai/questions/{questionId}`를 2초마다 본다. 제한 시간·실패 코드·켤 때 복구·7일 정리·동시 3개·회원당 1개(429)는 AI-01 그대로다 (지은).
2. 결과는 Spring DB 테이블에 사전규격 번호당 한 행 저장한다. AI 서버는 저장하지 않는다 (지은).
3. 저장본 보기는 누구나(비로그인 포함), 만들기는 로그인 회원이 버튼으로 한다. 상세를 열 때 자동으로 만들지 않는다 (지은).
4. 응답은 세 칸(제출 서류·투입 인력·수행 실적, 이 순서 고정) × 항목 목록 + 근거 `{n, title, location, url}` (AI-01 정한 것 9번과 같은 근거 모양) (지은).
5. 검색어 뽑기 LLM 호출(프롬프트1, 2.3~14.5초)을 건너뛰고 고정 검색어 4개로 수집·선별·검색한다. 규격서 후보는 원래 검색어와 상관없이 첨부 전부라 결과는 거의 같다 (지은).
6. 한 번 저장한 결과는 다시 만들지 않는다. 규격서가 바뀌어도 그대로 두고 화면은 만든 시각을 보여 준다. 저장본이 있으면 만들기 요청도 저장본을 준다 (지은, 12/05 설계를 줄이며).
7. 읽을 수 있는 규격서가 없어 `docNotice`가 채워진 결과는 만들되 저장하지 않는다. 요청한 사람은 자기 질문 결과로 본다 (지은).
8. 같은 사전규격을 두 회원이 동시에 만들면 각자 만들고, 나중에 끝난 결과로 덮어쓴다. 드문 경우라 막지 않는다 (지은, 12/05 설계를 줄이며).
9. `ai_question`의 종류 칸(`task`)은 AI-01이 아니라 02.4에서 더한다. 남의 질문 조회는 AI-01.9 그대로 404다 (지은).
10. 규격서에서 찾지 못한 칸은 원본 문구(「규격서에서 확인되지 않음」) 대신 빈 목록 `[]`이다. 보드에 담을 때 그 문구가 항목이 되지 않게 (작은 선택).
11. 기준 시각은 만든 시각 `madeAt`(+09:00)이다 (작은 선택, 실시간이 아닌 데이터 원칙).

### FR-PRESPEC-02.1 결과 모양 만들기
- 입력: 원본 `rag_graph.ask`의 결과(`answer`·`citations`·`notice`·`doc_notice`). 출력: `{sections: [{name, items}], citations: [{n, title, location, url}], notice, docNotice}`.
- 1. `sections`는 늘 세 개이고 순서는 제출 서류 · 투입 인력 · 수행 실적이다. 칸은 `## 제목` 단위로 나누고, 제목은 띄어쓰기를 무시하고 칸 이름을 포함하면 그 칸이다 (원본 `split_sections`와 같다). 세 칸 밖의 제목은 버린다. 한 칸에 맞는 제목이 여럿이면 처음 나온 것만 쓴다 (원본은 제목이 똑같으면 마지막 것이 이긴다, 지은 12/07).
- 2. 항목은 `- [ ] `·`- [x] `·`- [X] `·`- `·`* `로 시작하는 줄(앞 들여쓰기 무시)에서 그 표시를 뗀 문자열이다 (원본 `checklist_items`). 표시 뒤 공백이 없는 줄(`-항목`, `---`)은 항목이 아니다 (지은 12/07). 앞뒤 공백을 뗀 뒤 빈 항목과 「규격서에서 확인되지 않음」 항목은 버린다.
- 3. 답에 없는 칸, 항목이 하나도 없는 칸은 `items: []`이다 (정한 것 10번).
- 4. 항목 안 `[근거 n]`은 그대로 두고, `citations`는 원본이 다시 매긴 번호(답에 쓴 근거만, 1부터 빈틈 없이) 그대로다. `loc` → `location`, 그 밖의 근거 칸은 버린다.
- 5. `notice`·`docNotice`는 원본 값 그대로이고 빈 문자열이면 `null`이다.
- 6. 순수 함수로 두고 고정 문자열로 테스트한다 (LLM 없음).

### FR-PRESPEC-02.2 AI 서버 `POST /checklist`
- 요청 `{preSpecNo}`, 헤더 `X-Internal-Key` (AI-01.1과 같음).
- 1. 200 응답은 02.1의 모양이다.
- 2. 검색어 뽑기(프롬프트1)를 부르지 않는다. 수집·선별·검색은 `TASKS["checklist"]`의 고정 검색어 4개로 한다. 가짜 LLM의 프롬프트1 호출이 0번인 것으로 확인한다. 이를 위해 원본 `doc_index.collect()`를 고치는 것은 이 세부 범위다.
- 3. 결과를 파일(`briefing_cache.json`)에 쓰지 않는다 (저장은 Spring 몫).
- 4. 이미 색인한 규격서는 다시 내려받거나 임베딩하지 않는다 (두 번째 호출에서 가짜 내려받기·임베딩 호출 0번).
- 5. 읽을 수 있는 규격서가 없으면 `docNotice`가 채워진다.
- 6. `preSpecNo`가 1~40자가 아니면 400 `{"code":"INVALID_INPUT"}`, DB에 없으면 404 `{"code":"TARGET_NOT_FOUND"}`, RAG 안의 예외는 500 `{"code":"AI_FAILED"}`이다 (AI-01.2 3·4·5번과 같은 모양, 예외 내용·키 없음).
- 7. 테스트는 가짜 LLM·임베딩·내려받기·DB 읽기로 한다 (GMS·네트워크 없음).
- 8. 근거가 없으면 `notice`는 `/ask`와 같은 고정 문구, 있으면 `null`이다 (AI-01 정한 것 28번, #808 리뷰 뒤 지은 12/07).
- 9. 색인에 실패한 문서가 있으면 그 검색어를 「수집함」으로 적지 않아, 같은 검색어로 다시 부를 때 실패한 문서만 다시 받는다 (#809 리뷰 뒤 지은 12/07).

### FR-PRESPEC-02.3 저장 테이블 + 조회 `GET /api/pre-specs/{preSpecNo}/checklist`
- 1. 테이블 `pre_spec_checklist`: `pre_spec_no`(PK, 대소문자 구분 비교), `result_json`(sections·citations·notice), `made_at`(KST). 형식·길이는 `/tdd`에서 정하고 `schema.sql`·03-ERD에 반영한다. 번호 칸은 `utf8mb4_bin`이고 `pre_spec`에 FK는 걸지 않는다(콜레이션이 달라 걸 수 없음, 만들기는 404 확인 뒤에만 저장). 저장본은 정해진 record(`sections{name, items}`·`citations{n, title, location, url}`·`notice`)로 읽는다 (지은 12/07).
- 2. 비로그인도 200 `data: {preSpecNo, checklist}`이다. `checklist`는 저장본이 있으면 `{sections, citations, notice, madeAt}`, 없으면 `null`. `madeAt`은 ISO 8601 `+09:00`.
- 3. 번호 정리·400·404 `PRE_SPEC_NOT_FOUND`는 FR-PRESPEC-01.1과 같다.
- 4. 07 명세에 절을 더한다.

### FR-PRESPEC-02.4 만들기 `POST /api/pre-specs/{preSpecNo}/checklist`
- 1. `ai_question`에 `task` 칸을 더한다: `CHAT`(기본) · `CHECKLIST` (CHECK 제약). 기존 질문 접수(AI-01.7)는 `CHAT`으로 저장된다.
- 2. 확인 순서: 401(Access 없음·만료·잘못됨·탈퇴 회원의 남은 Access) → 400(번호) → 404 `PRE_SPEC_NOT_FOUND` → 저장본이 있으면 **200** (02.3과 같은 `data`) → 그 회원의 `PENDING`·`RUNNING` 질문이 있으면 429 `AI_QUESTION_IN_PROGRESS` → 새 `ai_question`(`task=CHECKLIST`, `target_type=PRE_SPEC`, `question`은 원본 고정 문구) **202** `{questionId, status}`.
- 3. 07 명세에 200과 202의 `data`를 적고, 03-ERD에 `task` 칸을 더한다.
- 4. `target_no`에는 정리한 DB 번호(02.3과 같은 정리 규칙)를 저장한다. 만들기는 `PreSpecChecklistService`에 두고 회원 잠금·진행 중 확인·INSERT는 AI-01.7의 `AiQuestionMapper`를 쓴다 (지은 12/07).
- 5. 이미 `ai_question`이 있는 DB용 `ALTER TABLE` 한 줄을 `docs/runbook/로컬-실행-초기-적재.md`에 적는다 (지은 12/07).

### FR-PRESPEC-02.5 작업자 처리·저장, 내 질문 조회에 세 칸
- 1. `task=CHECKLIST`면 작업자가 `AiClient`로 02.2를 부른다. `CHAT`은 AI-01.8 그대로다.
- 2. 성공하면 `DONE`과 `answer_json`(02.2 결과)을 적는다. `docNotice`가 `null`이면 같은 트랜잭션에서 `pre_spec_checklist`에 덮어쓴다(`result_json`, `made_at`=주입한 시계 KST). 저장이 실패하면 질문도 `DONE`이 되지 않는다.
- 3. `docNotice`가 있거나 모든 구역(`sections`)의 항목이 비었으면 `DONE`이지만 저장하지 않는다. 결과는 그 질문 답으로만 보인다 (정한 것 7번, 12/07 지은: 빈 결과는 다시 누르면 새로 만들게).
- 4. 실패는 AI-01.8 실패 코드 그대로이고 저장하지 않는다. 있던 저장본은 남는다.
- 5. 내 질문 조회(`GET /api/ai/questions/{questionId}`, AI-01.9) 응답 `data`에 `task`를 넣는다. `CHECKLIST`가 `DONE`이면 `answer` 대신 `sections`·`citations`·`notice`·`docNotice`가 있다. 그 밖은 AI-01.9 그대로다.
- 6. 테스트는 가짜 `AiClient`와 고정 시계로 한다.

### 확인 필요
- 준비할 것이 질문(`CHAT`)보다 오래 걸려 AI-01.6의 응답 제한 120초를 넘는지 → 02.2 뒤 사람이 GMS로 한 번 재 본다.

### 범위 밖 (backlog 후보)
- 규격서가 바뀌면 「오래됨」을 알리고 다시 만들기 (12/05 설계에서 뺌).
- 같은 사전규격을 만드는 중이면 그 작업에 붙기 (12/05 설계에서 뺌).
- 규격서 없음 결과(저장 안 함)를 누를 때마다 다시 만드는 비용을 줄이기.
