# 세부 요구사항: DATA (수집·정제)

상위 FR은 `docs/features.md`가 원본이다. 여기에는 `/req`로 정한 세부 요구사항·수용 기준만 둔다. 진행 상태는 GitHub 이슈.

## FR-DATA-01 용역 공고 정기 수집 (#44)

상위: `features.md` 3-A (Must, 백, 필수 7). `/req` 2026-11-26 방지은. 질문 15개 모두 추천안 (아래 「정한 것」). 2026-11-27 #52 예진 리뷰 1~5번 반영 (9번·14번, 01.2·01.4·01.5·범위 밖).

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-DATA-01.1 | 수집 구간 계산 | 백 | - | S | #45 |
| FR-DATA-01.2 | 조달청 Client: 요청 만들기 + 응답 파싱 | 백 | - | M | #46 |
| FR-DATA-01.3 | 한 구간을 999건씩 끝 페이지까지 받기 | 백 | 01.2 | M | #47 |
| FR-DATA-01.4 | 받은 공고를 (공고번호, 차수)로 중복 없이 저장 (upsert) | 백 | FR-DATA-04 | M | #48 |
| FR-DATA-01.5 | 한 회차 실행: 마지막 성공 읽기 → 구간 계산 → 받기 → 저장 → 성공 기록 | 백 | 01.1·01.3·01.4 | M | #49 |
| FR-DATA-01.6 | 2시간마다 자동 실행 (스케줄러) | 백 | 01.5 | S | #50 |

구현 순서: 01.1 · 01.2 → 01.3 → FR-DATA-04 → 01.4 → 01.5 → 01.6

### 정한 것 (2026-11-26)
1. 마지막 성공 끝: 01이 `collect_log`를 최소로 쓴다. `job_type`='BID'·`status`='SUCCESS' 중 `range_end` 최댓값을 읽고, 성공 회차마다 SUCCESS 한 행을 쓴다. 건수·`finished_at`·재시도·FAILED는 FR-DATA-05가 덧붙인다.
2. 다시 받은 (공고번호, 차수): upsert. 원문·정제 칼럼·`collected_at`을 갱신하고 `status`는 건드리지 않는다. 취소 상태·최신 차수는 FR-DATA-02.
3. 저장 칼럼: FR-DATA-04(정제)를 먼저 만들고 01.4는 정제된 값을 저장만 한다.
4. 첫 실행(SUCCESS 이력 없음): 수집하지 않고 애플리케이션 로그(WARN)만 남긴다. `collect_log`에는 쓰지 않는다. 첫 SUCCESS는 초기 적재(FR-DATA-03)가 만든다.
5. 구간 끝 = 현재 시각에서 초를 버린 값. 끝 포함 여부는 30분 겹침·upsert가 흡수한다.
6. 한 회차 구간은 최대 31일. 넘으면 시작부터 31일만 받고 그 끝을 성공으로 기록한다.
7. 페이지 중간 실패: 전부 받은 뒤 저장한다. 실패하면 아무것도 저장하지 않고 성공 기록도 없다.
8. 스케줄: cron, KST 짝수 정시. 기동 즉시 실행 없음. 개발·테스트 프로필에서는 기본으로 끈다.
9. 저장은 한 트랜잭션. 필수값(공고번호·차수·공고명, `schema.sql` NOT NULL)이 빈 공고(정제(FR-DATA-04) 뒤 NULL인 것. 빈 문자열은 정제에서 NULL이 된다)는 저장하지 않고 건너뛰며 공고번호와 함께 WARN 로그를 남긴다. 나머지는 저장하고 SUCCESS. DB 오류는 전체 롤백, SUCCESS 없음. 건너뛴 건수는 FR-DATA-05가 `failed_count`로 센다 (11/27 변경, #52 리뷰 1번: 빈 공고 한 건에 수집이 계속 멈추지 않게).
10. 쪽 수는 1쪽 응답의 `totalCount`로만 정한다.
11. 한 목록 안 같은 (공고번호, 차수)는 나중에 나온 항목의 값이 남는다.
12. SUCCESS 행의 `started_at`은 01이 쓰고(회차 시작 시각), `finished_at`은 FR-DATA-05.
13. 스케줄러는 예외 뒤 다음 시각 재실행만 기준에 넣는다. 겹침 실행 방지는 backlog (Spring 기본 단일 스레드).
14. 서비스키 환경변수 이름은 `DATA_GO_KR_SERVICE_KEY` (`api-notes.md`, 루트 `.env`와 같은 이름). Spring은 `.env`를 읽지 않으므로 로컬은 IDE 실행 설정이나 셸 환경변수로 넘긴다. 배포도 환경변수 (11/27, #52 리뷰 3번).

### FR-DATA-01.1 수집 구간 계산
- 입력: 마지막 성공 끝(없을 수 있음), 주입한 `Clock`. 출력: 구간(시작·끝) 또는 "수집 안 함"(이유: 이력 없음 / 빈 구간을 구분).
- 마지막 성공 끝 12:00, 현재 14:00:30(KST) → 11:30 ~ 14:00. 현재 14:00:00 → 끝 14:00.
- 마지막 성공 끝이 없으면 "수집 안 함(이력 없음)".
- 마지막 성공 끝 12:00, 현재 11:30:45 → 시작 11:30 = 끝 11:30 → "수집 안 함(빈 구간)". 시작이 끝보다 늦어도 같다.
- (끝 − 시작)이 정확히 31일이면 그대로, 31일 + 1분이면 끝 = 시작 + 31일.
- 요청 파라미터 문자열은 `YYYYMMDDHHMM`이다 (2026-11-26 11:30 → `202611261130`).
- 테스트는 KST 고정 시각. 시스템 시각을 직접 읽지 않는다.
- 주입한 `Clock`의 시간대가 KST가 아니어도(예: UTC 서버) KST로 계산한다. Clock = 2026-11-26T05:00:30Z(UTC), 마지막 성공 끝 12:00(KST) → 11:30 ~ 14:00(KST) (2026-11-28 `/tdd` 케이스 표 검토에서 추가, 방지은).

### FR-DATA-01.2 조달청 Client: 요청·응답
- 요청: 오퍼레이션 `getBidPblancListInfoServc`, `inqryDiv=1`, `type=json`, `numOfRows`, `pageNo`, `inqryBgnDt`, `inqryEndDt`, `ServiceKey` (`api-notes.md` 4장).
- 서비스키(Decoding 키)는 요청 때 한 번만 인코딩한다 (요청 URL에 `%25` 같은 이중 인코딩이 없다).
- 샘플 `docs/samples/bid/getBidPblancListInfoServc__20261016-day.json` → `resultCode`=`00`, `totalCount`=557, `pageNo`=1, `numOfRows`=10, 공고 10건.
- 공고 한 건의 원문 필드(`bidNtceNo`, `bidNtceOrd` 등)와 원문 JSON을 그대로 보존한다. 정제하지 않는다 (FR-DATA-04).
- 본문에서 `resultCode`를 읽었는데 `00`이 아니면 코드·메시지를 담은 예외. 한도 초과 `22`는 구분할 수 있다. 재시도는 하지 않는다 (FR-DATA-05).
- HTTP 2xx가 아니거나 타임아웃이거나 본문이 JSON이 아니거나 `header`·`body`가 없으면 호출 예외 (코드 구분 없음).
- `items`가 없거나 비어 있으면 빈 목록, 1건이 객체로 와도 1건 목록 (모양은 확인 필요, 가짜 JSON으로 테스트).
- 서비스키는 환경변수 `DATA_GO_KR_SERVICE_KEY`로만 읽는다 (정한 것 14번). 없거나 비어 있으면 호출 전에 설정 예외. 키 값은 로그·예외 메시지에 넣지 않는다.
- 테스트는 HTTP를 실제로 부르지 않는다 (샘플·가짜 응답).
- 2026-11-28 `/tdd` 빈틈 질문에서 정함 (방지은):
  - 호출은 Spring `RestClient`, 테스트는 spring-test 가짜 서버(`MockRestServiceServer`). 새 라이브러리 없음.
  - 입력: `inqryBgnDt`·`inqryEndDt`(`YYYYMMDDHHMM` 문자열, 01.1 `CollectRange`가 만든 값을 01.5가 넘김), `pageNo`, `numOfRows`.
  - 공고 한 건 = 모든 필드를 받은 그대로 담은 Map(문자열, `null`은 `null`) + 그 한 건의 원문 JSON 문자열(`bid_notice.raw_json`용).
  - 빈 목록으로 보는 `items`: 없음 · `[]` · `""` · `null`.
  - 포털 관문 에러가 XML(`OpenAPI_ServiceResponse`)로 오면 `returnReasonCode`를 읽어 `resultCode`와 같은 코드 있는 예외로 낸다 (22 구분). 그 밖의 JSON 아닌 본문은 호출 예외. XML 모양은 (확인 필요), 가짜 XML로 테스트.
  - 키를 넣지 않는 범위: 던지는 예외 메시지와 붙인 원인 예외(cause) 메시지 모두.
  - JSON 오류는 맨 바깥이 `response`가 아닌 `nkoneps.com.response.ResponseError`로도 온다 (07 실측, `docs/samples/bid/getBidPblancListInfoServc__error-07-range-31d.json`). `response.header`가 없으면 맨 바깥 필드 중 `header`를 가진 것의 `resultCode`를 읽어 같은 코드 있는 예외로 낸다. 22·30이 같은 모양인지는 (확인 필요) (BUG-169, 지은 2026-11-30).
  - `header.resultCode`가 `00`이 아니면 `body`가 없어도 코드 있는 예외다. `body`가 없어 호출 예외가 되는 것은 `resultCode`가 `00`일 때만이다 (Red 검토에서 정함).
  - 주소는 `application.yml` 설정값(기본 `https://apis.data.go.kr/1230000/ad/BidPublicInfoService`). 타임아웃은 연결 5초 · 응답 30초 (설정값).

### FR-DATA-01.3 끝 페이지까지 받기
- `numOfRows=999`로 1쪽을 요청한다. 쪽 수 = 1쪽 `totalCount` ÷ 999 올림. 이후 쪽의 `totalCount`는 보지 않는다.
- `totalCount` 0 → 1회, 빈 목록. 557 → 1회. 999 → 1회. 1,000 → 2회. 1,998 → 2회. 2,000 → 3회, 2,000건.
- 중간 쪽에서 예외가 나면 받은 쪽을 버리고 예외를 그대로 던진다.
- 중간 쪽이 빈 목록이어도 정한 쪽 수까지 부르고 받은 것만 합친다.
- 결과에 호출 횟수(`callCount`)가 있다 (일일 한도 1,000건).
- 조달청은 조회 기간 7일 미만만 받는다 (2026-11-30 실측, 7일 이상은 `07`). 구간이 6일보다 길면 시작부터 6일씩 창으로 나눠(앞 창 끝 = 뒤 창 시작, 마지막 창은 남은 만큼) 창마다 끝 페이지까지 받고 창·쪽 순서대로 합친다. 6일 이하는 한 번에 부른다. `callCount`는 모든 창 호출의 합, 중간 창 예외는 같은 예외 그대로 던지고 다음 창은 부르지 않는다. 구간 계산(01.1 31일 상한·03.1 1개월)은 그대로 (BUG-172, 지은 2026-12-01).
- 중간 쪽에서 예외가 나면 그다음 쪽은 부르지 않는다. 예외는 같은 객체 그대로라 한도 초과(22) 구분이 남는다. 쪽 수 상한은 두지 않는다 (31일 상한으로 실측 13쪽, backlog) (2026-11-28 `/tdd` 빈틈 질문, 방지은).

### FR-DATA-01.4 중복 없이 저장 (upsert)
- 2026-11-30 `/tdd` 빈틈 질문에서 정함 (방지은): `bid/service/BidNoticeSaver.save(List<CleanedBidNotice>)` (`@Transactional`) → 저장 건수·건너뛴 건수. SQL은 `bid` `INSERT IGNORE` + `bid_notice` `INSERT … ON DUPLICATE KEY UPDATE` (`BidNoticeMapper`). 롤백은 `@SpringBootTest`에서 일부러 DB 예외(NOT NULL 위반)를 내서 확인한다.
- Red 검토에서 정함 (2026-11-30, 방지은): 현재 시각은 `global/config/ClockConfig`의 `Clock` 빈(KST)으로 주입한다. WARN의 목록 순번은 1부터 센다.
- 새 (공고번호, 차수): `bid`에 공고번호가 없으면 먼저 만들고 `bid_notice`에 한 행을 넣는다 (D-32). 새 행의 `status`는 기본값 ACTIVE.
- 같은 (공고번호, 차수)가 있으면 행을 더 만들지 않고 원문·정제 칼럼·`collected_at`을 갱신한다. `status`는 그대로 둔다.
- 같은 공고번호의 다른 차수는 `bid_notice` 새 행이고 `bid`는 늘지 않는다.
- 차수는 문자열 그대로 저장·비교한다 (`'000'`과 `'0'`은 다르다).
- 같은 목록을 두 번 저장해도 `bid`·`bid_notice` 행 수가 같다.
- 한 목록 안에 같은 (공고번호, 차수)가 두 번 있으면 한 행이고, 나중 항목의 값이 남는다.
- 필수값(공고번호·차수·공고명)이 빈 공고(정제 뒤 NULL)는 저장하지 않고 건너뛴다. 공고번호(없으면 목록 순번)와 함께 WARN 로그를 남기고 예외를 던지지 않는다. 예: 정상 2건 + 공고명 빈 1건 → 2건 저장 (정한 것 9번).
- 한 트랜잭션이다. DB 예외면 이번 저장으로 바뀐 행이 없다.
- `collected_at`은 주입한 시계의 시각이다. 첨부(`bid_attachment`)는 저장하지 않는다.

### FR-DATA-01.5 한 회차 실행
- 마지막 성공 읽기: `collect_log`에서 `job_type`='BID'·`status`='SUCCESS' 중 `range_end` 최댓값. PRE_SPEC 행, FAILED·RUNNING 행은 무시한다.
- SUCCESS(BID) 끝 12:00, 현재 14:00(고정 시계), 가짜 Client가 샘플을 주면: Client가 11:30~14:00으로 불리고, 저장 뒤 `collect_log`에 한 행이 생긴다 — `job_type`='BID', `status`='SUCCESS', `range_start` 11:30, `range_end` 14:00, `started_at` = 회차 시작 시각, `finished_at`·`error_*` NULL. 건수 3종·`retry_count`는 01.5에서 보지 않는다 (DEFAULT 0, FR-DATA-05가 채움, #52 리뷰 2번).
- 같은 구간으로 두 번 실행해도 `bid_notice` 행 수가 같다 (팀 수용 기준).
- 「구간 하나 받기(01.3) → 정제(04.2) → 저장(01.4) → 취소 반영(02.2)」은 서비스 하나(`bid/service/BidRangeIngestor`, 구간을 받아 호출 수·저장 수·건너뛴 수를 돌려줌)로 두고 한 회차가 부른다. FR-DATA-03 초기 적재도 같은 서비스를 부른다 (2026-11-30 `/req FR-DATA-03`, 방지은).
- 마지막 성공 읽기는 `CollectLogMapper.findLastBidSuccessEnd()`(FR-BID-01.1, #98)를 쓴다. SUCCESS 행 쓰기는 `CollectLogMapper`에 INSERT 하나(입력 `range_start`·`range_end`·`started_at`, `job_type` BID·`status` SUCCESS)로 두고 FR-DATA-03도 같은 메서드를 쓴다 (같은 날).
- 트랜잭션: 저장(01.4 `BidNoticeSaver.save`)만 한 트랜잭션이고 취소 반영(02.2)은 그 뒤 따로 부른다. 취소 반영이 예외를 던지면 저장은 남고 그 회차는 실패(SUCCESS 행 없음)다. 다음 회차가 같은 끝을 읽어 다시 받는다 (`/req FR-DATA-03` 질문, 지은 11/30, #95 예진 리뷰 「따로여도 괜찮음, 실패 로그」).
- Client나 저장에서 예외가 나면 SUCCESS 행을 쓰지 않는다. 다음 회차는 같은 마지막 SUCCESS 끝을 읽는다.
- 결과 0건도 SUCCESS로 기록한다 (구간 끝이 앞으로 간다).
- 구간 계산이 "수집 안 함"이면 Client를 부르지 않고 `collect_log`에 쓰지 않는다. 이력 없음이면 WARN 로그를 남긴다.
- 저장 뒤 FR-DATA-02.2(취소공고 차수 CANCELED 반영)를 부른다 (FR-DATA-02 「정한 것」 7번, 2026-11-28 추가).
- 31일 상한에 걸리면 SUCCESS 행의 `range_end` = 시작 + 31일.
- 2026-11-30 `/tdd` 빈틈 질문에서 정함 (방지은): 구간 계산·받기·정제(01.1·01.3·04.2)는 01.5의 설정 클래스(`bid/config/BidCollectConfig`)에서 `@Bean`으로 등록한다 (그 파일들은 고치지 않음). 한 회차가 실패하면(받기·저장·취소 반영 예외) 구간을 담은 ERROR 로그를 남기고 예외를 다시 던진다. 테스트는 `@SpringBootTest` + 가짜 `G2bBidClient`(docs/samples) + H2 + 고정 시계.

### FR-DATA-01.6 2시간마다 자동 실행
- cron 표현식 `0 0 0/2 * * *`, zone `Asia/Seoul` (0·2·4…22시). 서버 시간대가 UTC여도 KST 정시에 돈다. 테스트는 설정 값·다음 실행 시각 계산으로 한다.
- 스케줄러는 01.5 한 회차를 부르기만 한다.
- 한 회차가 예외로 끝나도 다음 시각에 다시 실행된다.
- 개발·테스트 프로필에서는 기본으로 꺼져 있다.
- 2026-11-30 `/tdd` 빈틈 질문에서 정함 (방지은): 켜고 끄기는 설정 플래그 `collect.schedule.enabled`(기본 `false`, 배포에서 환경변수로 `true`)이고 꺼지면 스케줄러 빈이 없다. 한 회차 예외는 스케줄러가 잡아 WARN 한 줄(예외 메시지만)을 남기고 끝낸다 (01.5가 로그 없이 던지는 DB 쪽 예외도 남기고, 스택은 01.5 ERROR와 겹치지 않게, #143 예진 리뷰 1번). `@EnableScheduling`은 같은 설정 아래에서만 켠다.

### 범위 밖
- 새 차수·취소 상태·최신 차수 조회 → FR-DATA-02 · 3개월 초기 적재 → FR-DATA-03 · 정제 → FR-DATA-04
- 초기 적재가 끝나면 SUCCESS(BID) 한 행 → FR-DATA-03 (이 행이 없으면 01.5가 한 번도 수집하지 않는다, 정한 것 4번, #52 리뷰 4번)
- 이력 건수·`finished_at`·FAILED, 3회 재시도, 한도(22) 처리, 재기동 뒤 빈 구간 바로 채우기 → FR-DATA-05
- 사전규격(09)·지역·면허(07)·변경 비교(06)·알림(NOTI-01)·관리자 이력 화면(ADMIN-01)
- 첨부(`bid_attachment`) 저장, 스케줄러 겹침 실행 방지, 다중 서버 잠금

### 확인 필요
- `inqryEndDt`가 끝 분을 포함하는지, 31일을 넘는 조회가 되는지 (31일은 실측으로 가능, 12,438건)
- 0건·1건 응답의 `items` 모양, 에러 응답(22·30)이 JSON인지 → `/sample-api`로 받거나 가짜 JSON으로 먼저 테스트
- upsert 문법이 H2(MySQL 모드)에서 도는지 (안 되면 01.4만 Testcontainers, `backend/CLAUDE.md`)
- 첨부 `bid_attachment` 저장이 어느 FR 몫인지 (`features.md`에 없음, 팀이 정함) → 1차는 저장하지 않고 상세가 최신 차수 `raw_json`에서 읽는다 (FR-BID-03.5, D-54)
- 조달청 등록 지연이 30분을 넘으면 누락될 수 있는지 (겹침 가정)

## FR-DATA-04 데이터 정제 (#68)

상위: `features.md` 3-A (Must, 백, 필수 7). `/req` 2026-11-28 방지은. 범위: **용역 공고 한 건 → `bid_notice` 칼럼 값**. 사전규격 정제는 FR-DATA-09.
입력은 FR-DATA-01.2의 공고 한 건(필드를 받은 그대로 담은 문자열 값 Map + 원문 JSON 문자열, PR #66). 출력은 FR-DATA-01.4가 저장만 하면 되는 값 (FR-DATA-01 「정한 것」 3번).

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-DATA-04.1 | 값 변환: 문자열 정리 · 금액 → `Long`(원) · 날짜 → `LocalDateTime` | 백 | - | M | #69 |
| FR-DATA-04.2 | 공고 한 건을 `bid_notice` 칼럼 값으로 조립 (마감 대체 · 매핑 · 필수값) | 백 | 04.1, 01.2 출력 타입 | M | #70 |

구현 순서: 04.1 → 04.2 → FR-DATA-01.4

### 정한 것 (2026-11-28)
1. 칼럼 범위: `bid_notice` 칼럼만. `status`는 01.4가 기본 ACTIVE로 저장하고 취소 반영은 FR-DATA-02. `collected_at`은 01.4. 첨부(`bid_attachment`)는 맡을 FR이 없어 범위 밖 (FR-DATA-01 「확인 필요」).
2. 공백: **모든 문자열 값의 앞뒤 공백을 지우고, 비거나 공백뿐이면 NULL**. 중간 공백은 그대로. `features.md`의 "분류명 공백 제거"를 앞뒤 trim으로, 범위는 모든 문자열로 넓혀 해석한다 (실측: 대분류 끝·공고명 앞에도 공백, `api-notes.md` 132행). 원문은 `raw_json`에 남는다.
3. 변환 실패: 날짜·금액을 바꿀 수 없으면 **그 칸만 NULL**이고 정제는 성공한다 (형식이 틀린·없는 날짜, 숫자가 아니거나 소수·음수·쉼표가 있는 금액). 필수값은 공고번호·차수·공고명 3개뿐이다 (FR-DATA-01 「정한 것」 9번).
4. 금액 `"1"`(R26BK01774739, 미공개로 보임)·`"0"`은 그대로 저장한다. 걸러 낼지는 검색·맞춤 몫 (backlog).
5. 마감 대체는 공고 종류와 상관없이 한다 (취소공고 포함). `api-notes.md` 134행의 제안(취소는 대체 안 함)은 따르지 않는다: 정제가 종류를 보지 않아 FR-DATA-02와 엮이지 않고, 취소 숨김은 02의 `status`로 한다.
6. 입찰마감은 **변환한 값이 NULL이면** 개찰일시로 대체한다 (원문이 비었든 모양이 틀렸든). 둘 다 없으면 `close_at` NULL이고 공고는 저장한다. 마감 없는 공고의 화면 표시는 backlog.
7. `reNtceYn`: trim 뒤 정확히 `"Y"` → true, `"N"` → false, 그 밖(빈 값·소문자 등) → NULL.
8. 칼럼 길이(`title` 300자 등)를 넘어도 자르지 않는다. 실제로 생기면 정한다 (backlog).
9. 시간대 변환은 하지 않는다: 원문 날짜를 KST 벽시계 시각 그대로 `LocalDateTime`으로 (DB DATETIME도 KST).

### FR-DATA-04.1 값 변환
- 문자열: `""` → NULL, `"  "` → NULL, null(키 없음) → NULL, `" 폐기물 처리 "` → `"폐기물 처리"`, `"ICT 서비스"`는 그대로 (중간 공백 유지).
- 금액 (`Long`, NULL 가능): `"1401818182"` → 1401818182 (int 범위 초과), `" 77663000 "` → 77663000, `""`·null → NULL (0이 아님), `"1"` → 1, `"0"` → 0, `"abc"`·`"1000.5"`·`"-5"`·`"1,000"` → NULL.
- 날짜 (`LocalDateTime`, NULL 가능): `"2026-10-20 10:00:00"` → 2026-10-20T10:00:00, `"2026-10-21 18:00"` → 2026-10-21T18:00:00 (초 없는 형식, `api-notes.md` 124행 근거. 매핑하는 날짜 칸에는 아직 없음), `""`·null → NULL, `"20261020"`·`"abc"`·`"2026-13-40 00:00:00"` → NULL.
- 시스템 기본 시간대를 UTC로 바꿔도 결과가 같다 (테스트에서 `TimeZone.setDefault`로 확인).
- 어떤 문자열이 와도 예외를 던지지 않는다.
- 케이스 표는 같은 규칙을 묶어(파라미터 테스트) 10개 안팎으로 만든다.
- 2026-11-28 `/tdd` 빈틈 질문에서 정함 (방지은): 위치는 `global/parse` (공고·사전규격 공용). 공백은 유니코드 공백 모두(`strip`: 탭·줄바꿈·전각 공백 `　` 포함). 금액은 strip 뒤 0~9 숫자만 있을 때만 변환(`"007"` → 7), `"+100"`·Long 범위를 넘는 값은 NULL. 날짜는 달력에 없는 날(`"2026-02-30 00:00:00"`)도 NULL.

### FR-DATA-04.2 공고 한 건 조립
- 2026-11-30 `/tdd` 빈틈 질문에서 정함 (방지은): `bid/service/BidNoticeCleaner`의 `clean(G2bBidNotice)` → 새 record `bid/domain/CleanedBidNotice` (`bid_notice` 칼럼 중 `id`·`status`·`collected_at`을 뺀 값 + `raw_json`, `hasRequired()`). 입력의 `fields`·`rawJson`이 null인 경우는 01.2가 만들지 않으므로 명세에 없음.
- 매핑 (`schema.sql` 칼럼 코멘트 기준, 값은 04.1로 변환): `bid_no`←`bidNtceNo`, `bid_ord`←`bidNtceOrd`, `notice_kind`←`ntceKindNm`(분류하지 않고 그대로), `is_renotice`←`reNtceYn`(정한 것 7번), `prev_bid_no`←`befBidBbancNo`, `title`←`bidNtceNm`, `demand_agency_code`·`_name`←`dminsttCd`·`dminsttNm`, `notice_agency_code`·`_name`←`ntceInsttCd`·`ntceInsttNm`, `estimated_price`←`presmptPrce`, `budget_amount`←`asignBdgtAmt`, `noticed_at`←`bidNtceDt`, `close_at`←`bidClseDt`(정한 것 6번), `open_at`←`opengDt`, `registered_at`←`rgstDt`, `contract_method`←`cntrctCnclsMthdNm`, `award_method_code`·`_name`←`sucsfbidMthdCd`·`sucsfbidMthdNm`, `category_no`·`category_name`←`pubPrcrmntClsfcNo`·`pubPrcrmntClsfcNm`, `category_lrg_name`←`pubPrcrmntLrgClsfcNm`, `category_mid_name`←`pubPrcrmntMidClsfcNm`, `detail_url`←`bidNtceDtlUrl`. 칼럼이 없는 필드(`infoBizYn`·`VAT` 등)는 매핑하지 않는다.
- 샘플 `R26BK01736987` 차수 000: `bid_no` `R26BK01736987`, `bid_ord` `000`, `estimated_price` 1401818182, `budget_amount` 1553562760, `noticed_at` 2026-09-21T08:26:45, `close_at` 2026-10-20T10:00:00, `open_at` 2026-10-20T11:00:00, `award_method_code` `낙030005`, `is_renotice` false, `prev_bid_no` NULL. 나머지 칼럼은 샘플 JSON에서 읽어 trim한 값과 같다.
- 같은 공고 차수 001(변경공고): `close_at` 2026-11-11T10:00:00, `registered_at` 2026-10-16T11:26:20.
- 직찰 `R26BK01774551` (`bidClseDt` `""`): `close_at` = `open_at` = 2026-11-04T14:30:00. 취소공고 `R26BK01766517` 차수 002 (`bidClseDt` `""`): `close_at` = `open_at` = 2026-10-23T18:00:00.
- 합성 입력: `bidClseDt` `"abc"`, `opengDt` 있음 → `close_at` = `open_at`. 둘 다 비면 `close_at`·`open_at` NULL, 조립은 성공.
- 재공고 `R26BK01774187` (`reNtceYn` `Y`): `is_renotice` true, `prev_bid_no` `R26BK01752222`.
- 필수값(공고번호·차수·공고명) 중 하나라도 trim 뒤 NULL이면 결과의 필수값 확인 메서드(예: `hasRequired()`)가 false다. 공고명이 `""`·`"  "`인 경우 포함. 예외는 던지지 않는다 (건너뛰고 WARN은 01.4).
- 필수값 밖 칸이 NULL이거나 키가 없어도 조립은 성공하고 그 칼럼만 NULL이다.
- `raw_json`은 입력 원문 JSON 문자열과 같다 (equals, 빈 문자열·공백도 원문 그대로).
- 칼럼 길이를 넘는 값(예: 301자 공고명)도 자르지 않고 그대로 담는다.
- 샘플 100건(`getBidPblancListInfoServc__20261016-day-100.json`) 전부 예외 없이 조립되고, `bidClseDt`가 빈 15건은 `close_at`이 `open_at`과 같다.
- 케이스 표는 매핑을 필드마다 나누지 않고 예시 공고의 칼럼 전체 비교로 묶어 10개 안팎으로 만든다.

### 범위 밖
- `status`·취소 반영 → FR-DATA-02 · `collected_at`·DB 저장·필수값 없는 공고 건너뛰기와 WARN → FR-DATA-01.4 · 사전규격 정제 → FR-DATA-09 (04.1 변환을 가져다 쓴다)
- 첨부 `bid_attachment` 정제·저장 (맡을 FR 없음)
- 금액 1원·0원 공고를 예산 필터·통계에서 거르기 (BID-02·MATCH-01, backlog)
- 마감·개찰이 모두 없는 공고의 화면 표시 (backlog) · 칼럼 길이 초과 (backlog)
- 키워드 매칭용 정규화(대소문자·중간 공백) → FR-MATCH

### 확인 필요
- 초 없는 날짜 형식이 매핑하는 칸에도 오는지 (지금까지 `bidQlfctRgstDt`에서만 봄)
- 쉼표가 든 금액(`"1,000"`)이 실제로 오는지 (샘플에 없음, 오면 NULL)

## FR-DATA-02 정정·재공고·취소 반영 (#74)

상위: `features.md` 3-A (Must, 백, 필수 7). `/req` 2026-11-28 방지은. 범위: **취소 상태 + 공고번호별 최신 차수 규칙**. (공고번호, 차수) upsert와 "새 차수는 새 행"은 FR-DATA-01.4가 맡는다 (FR-DATA-01 「정한 것」 2번).

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-DATA-02.1 | 최신 차수 규칙: 공고번호로 최신 차수 한 행 · 목록용 "최신 차수만" 쿼리 조각 | 백 | - | M | #75 |
| FR-DATA-02.2 | 취소공고 차수를 CANCELED로 반영 | 백 | FR-DATA-04, FR-DATA-01.4 | S | #76 |

구현 순서: 02.1 (지금 가능) → 02.2 (04·01.4 뒤)

### 정한 것 (2026-11-28)
1. 재공고(새 공고번호 + `befBidBbancNo`)와 이전 공고의 관계는 범위 밖이다. 재공고는 새 번호의 새 공고라서 "같은 번호의 차수"를 다루는 02가 아니다. 재공고 여부·이전 번호 저장은 FR-DATA-04, 화면 표시는 backlog.
2. 최신 차수 = 같은 `bid_no`에서 `bid_ord` **문자열 최대값**. 차수는 3자리 0 채움(`'000'`~)이라 숫자 순서와 같다 (`'009'` < `'010'`). FR-DATA-01.4 "차수는 문자열 그대로 비교"와 같다.
3. 고르는 방법: `MAX(bid_ord)` 서브쿼리 하나를 MyBatis `<sql>` 조각으로 두고 목록·검색·맞춤이 가져다 쓴다. `bid_notice.is_latest`·`bid.latest_notice_id` 칼럼은 두지 않는다 (5회차 결정 "현재 차수 칼럼 없음", FK 순환 금지, backlog 44행). 느리면 측정한 뒤 다시 정하고, 그때도 조각 하나만 바꾼다.
4. 최신 차수가 취소여도 숨기지 않고 `status`와 함께 돌려준다. 거르기·표시는 쓰는 쪽이 한다 (MATCH-01은 거름, 상세·WATCH-03은 "취소됨" 표시). `features.md`의 "최신 차수만 보인다"는 이전 차수를 보이지 않는다는 뜻으로 읽는다.
5. 취소 판별: `notice_kind`(`ntceKindNm`) = `'취소공고'`. 샘플 취소 2건(R26BK01766517 002, R26BK01771003 001)은 `chgNtceRsn` `[취소공고] …`와도 일치한다. 어긋나는 실제 사례가 나오면 다시 본다.
6. 취소는 취소 공지가 온 **그 차수 행만** CANCELED. 같은 공고번호의 이전 차수는 그대로 둔다 (현재 공고 = 최신 차수라 이전 차수는 보이지 않는다).
7. 반영 시점: FR-DATA-01.4 저장 **뒤 별도 일괄 UPDATE** (한 회차 FR-DATA-01.5가 부른다). ACTIVE → CANCELED만 하고 되돌리지 않으며, 여러 번 해도 같다. 01.4("status 불변")·04("status를 만들지 않음")를 고치지 않고, 한 번 놓쳐도 다음 회차에 맞춰진다.
8. 취소 뒤 같은 공고번호에 더 큰 차수가 오면 그 차수가 최신이고 그 행의 `status`(ACTIVE)를 따른다 (규칙은 "최신 차수 = 현재 공고" 하나).

### FR-DATA-02.1 최신 차수 규칙
- 테스트는 H2에 `bid`·`bid_notice` 행을 직접 넣는다 (01.4·04 없이). SQL은 `src/main/resources/mapper/bid/`.
- 매퍼는 `bid/mapper/BidNoticeMapper` + `mapper/bid/BidNoticeMapper.xml`. 행은 `bid_notice` 칸 전부(`raw_json` 뺌)를 담고 `status`는 enum `ACTIVE`/`CANCELED` (`/tdd` 2026-11-30).
- 공고번호로 한 행 (상세용): 입력 `bidNo`, 출력 최신 차수 행(`status` 포함) 또는 없음.
  - R26BK01774687에 `'000'`·`'001'`·`'002'`가 있으면 `'002'`가 나온다 (100건 샘플에 실제로 있는 세 행).
  - 차수가 하나뿐(R26BK01773383 `'000'`)이면 그 행이 나온다. 없는 공고번호는 없음이다.
  - `'002'`를 먼저, `'001'`을 나중에 넣어도 `'002'`다 (넣은 순서·id와 무관).
  - 최신이 취소인 공고(`'000'`·`'001'`·`'002'`, 002가 CANCELED)는 `'002'` 행을 CANCELED 그대로 돌려준다.
  - `'009'`·`'010'`이 있으면 `'010'`이다. 다른 공고번호의 차수는 섞이지 않는다.
  - `'001'` CANCELED + `'002'` ACTIVE이면 최신은 `'002'`이고 ACTIVE다 (정한 것 8번).
  - `bidNo`가 null·`''`·공백뿐이면 없음이다 (예외 없음, 입력 검사는 FR-BID-03 → FR-BID-03.1이 정리·400으로 막는다).
- 목록용 쿼리 조각: 쓰는 쪽 WHERE에 AND로 붙이는 "최신 차수만" 조건. 쓰는 쪽이 `bid_notice` 별칭을 `<property name="alias">`로 넘긴다. 테스트는 조각을 붙인 테스트 전용 매퍼(`src/test/resources`)로 한다 (목록 API는 FR-BID-02).
  - 공고번호 3개 중 하나가 `'001'`·`'002'`를 가지면 결과는 3행이고 그 공고는 `'002'`뿐이다. 한 공고번호가 두 번 나오지 않는다.
  - 최신이 CANCELED인 공고도 결과에 있고 `status`가 담긴다 (조각은 `status`로 거르지 않는다).
  - 쓰는 쪽이 `status = 'ACTIVE'`를 붙여도, 최신 `'002'`가 CANCELED면 이전 `'001'`(ACTIVE)이 대신 나오지 않는다.
  - 행이 없으면 빈 목록이다.
- 케이스 표는 10개 안팎으로 만든다.

### FR-DATA-02.2 취소공고 차수를 CANCELED로 반영
- 2026-11-30 `/tdd` 빈틈 질문에서 정함 (방지은): `BidNoticeMapper.markCanceledNotices()` → 바꾼 행 수 (UPDATE 한 문장, 서비스 없음, 01.5가 부름). 테스트는 `@MybatisTest` + `BidNoticeFixture` (02.1과 같은 방식).
- 입력 없음, 출력은 바꾼 행 수. H2 통합 테스트.
- (R26BK01766517, `'002'`, `notice_kind` `'취소공고'`, ACTIVE) → CANCELED. (R26BK01771003, `'001'`, `'취소공고'`)도 같다.
- 변경공고(R26BK01774687 `'002'`)·등록공고·`notice_kind` `'재공고'`·재공고인데 종류가 `'등록공고'`인 R26BK01774266·`notice_kind` NULL 행은 ACTIVE로 남는다.
- 같은 공고번호의 다른 차수는 상태가 바뀌지 않는다.
- 두 번 실행하면 두 번째 바꾼 행 수는 0이고 상태는 같다. 이미 CANCELED인 행은 건드리지 않는다. 취소 행이 없으면 0이다.
- (01.4가 다시 저장해도 CANCELED가 유지되는 것은 01.4 수용 기준 "`status`는 그대로 둔다"가 맡는다.)

### 범위 밖
- `/api/bids`·`/api/bids/{bidNo}` 컨트롤러·응답·404, 정렬·페이지·필터 → FR-BID-01~03 · 한 회차 흐름에 02.2를 끼우는 것 → FR-DATA-01.5 (`/tdd` 때 수용 기준 한 줄) · 알림 → FR-NOTI-01
- 재공고와 이전 공고 연결·"재공고" 표시 (정한 것 1번, backlog)

### 확인 필요
- 취소 뒤 같은 공고번호에 정정 차수가 실제로 오는지 (샘플의 R26BK01766517은 취소 002 한 행뿐)
- 3자리가 아닌 차수가 오는지 (실측은 모두 3자리)
- 02.2는 FR-DATA-04가 `notice_kind`를 `ntceKindNm` 그대로(앞뒤 공백만 strip) 채운다는 것을 전제로 한다. `'취소공고'`에는 앞뒤 공백이 없어 비교가 그대로다.

## FR-DATA-03 초기 적재 (#114)

상위: `features.md` 3-A (Must, 백, 필수 7). `/req` 2026-11-30 방지은. 범위: **처음 한 번, 최근 3개월을 1개월씩 나눠 DATA-01 수집기(받기·정제·저장·취소 반영)로 적재하고, 끝나면 정기 수집(01.5)이 이어받을 SUCCESS(BID) 한 행을 남긴다** (D-26 2번 「수집기에 구간만 바꿔 실행」). 사전규격(DATA-09) 초기 적재는 뺀다.

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-DATA-03.1 | 적재 구간 계산: 지금 기준 최근 3개월을 1개월씩 나눈 구간 목록 | 백 | - | S | #115 |
| FR-DATA-03.2 | 전체 실행: 구간마다 `BidRangeIngestor`를 부르고, 모두 성공하면 SUCCESS(BID) 한 행 | 백 | 03.1, FR-DATA-01.5(`BidRangeIngestor`·SUCCESS INSERT) | M | #116 |
| FR-DATA-03.3 | 실행 방법: 설정을 켜면 앱 시작 때 한 번 | 백 | 03.2 | S | #117 |

구현 순서: 03.1 (지금 가능) → FR-DATA-01.5 → 03.2 → 03.3

### 정한 것 (2026-11-30)
1. 실행: 설정 플래그를 켜면 앱 시작 때 한 번 (`ApplicationRunner`). 기본은 꺼짐, 테스트·개발 프로필도 꺼짐. 관리자 API·별도 명령은 쓰지 않는다 (인증·응답 설계가 필요해 1차 범위 밖).
2. 기간: 끝 = 실행 시각(KST)에서 초를 버린 값, 시작 = 끝에서 달력 3개월 전 (`minusMonths(3)`, 월말은 JDK 보정). 01.1(정한 것 5번)과 같은 규칙이라 정기 수집이 `range_end`부터 빈틈 없이 이어받는다.
3. 나누기: 경계를 끝에서 거꾸로 한 달씩 잡아 3구간 — 경계 = 끝.`minusMonths(3)`·`(2)`·`(1)`·끝. 이웃 구간은 앞 끝 = 뒤 시작 (빈틈·겹침 없음), 적재는 오래된 구간부터. 이어진 두 달 사이는 언제나 31일 이하라 01 정한 것 6번을 지킨다. (처음에 고른 「시작에서 `plusMonths(1)`씩」은 5/31 실행이면 마지막 구간이 33일이 되어 `/req` 중 바꿈, 지은 11/30.)
4. 중간 구간 실패: 구간마다 저장한다(구간 = `BidRangeIngestor` 한 번. 트랜잭션은 저장만이고 취소 반영은 그 뒤 따로, 01.5와 같음). 실패하면 거기서 멈추고 다음 구간은 부르지 않으며 SUCCESS 행을 쓰지 않는다. 앞 구간 데이터는 남는다. 다시 실행하면 처음부터 받고 upsert로 중복이 없다 (약 40호출, 한도 1,000의 4%).
5. 이미 SUCCESS(BID)가 있으면 아무것도 부르지 않고 로그(INFO)만 남긴다. 강제로 다시 채우는 방법은 범위 밖.
   - 더미 데이터(`db/dummy-data.sql`, `collect_log` id 9001 SUCCESS·`range_end=NOW()`, D-36)를 넣은 DB는 SUCCESS가 있어 03이 건너뛴다. 실데이터로 채울 때는 9001 행을 지우고 켠다 (#119 예진 리뷰 1번).
6. 정기 수집과 겹침은 따로 막지 않는다: SUCCESS가 생기기 전에는 01.5가 수집하지 않고(01 정한 것 4번), 생긴 뒤에는 5번으로 03이 돌지 않는다.
7. 앱 시작 때 차례로(동기) 실행한다. 적재가 실패해도 앱은 계속 뜨고 ERROR 로그를 남긴다. 재시도는 사람이 설정을 켠 채 재기동 (자동 재시도는 FR-DATA-05).
8. 구간별 결과(호출 수·저장 수·건너뛴 수)의 합계를 03.2가 돌려주고 로그에도 남긴다. 한도 보호는 따로 두지 않는다 (22는 예외로 멈춤, 처리는 FR-DATA-05).
9. 코드: 받기·정제·저장·취소 반영은 01.5의 `BidRangeIngestor`를 그대로 부른다. SUCCESS 행은 01.5가 `CollectLogMapper`에 둔 INSERT를 쓴다.

### FR-DATA-03.1 적재 구간 계산
- 코드: 새 클래스 `bid/service/InitialLoadRangeCalculator`(시계 주입). 01.1 `CollectRangeCalculator`는 바꾸지 않는다 (`/tdd` 2026-11-30 지은).
- 입력: 주입한 `Clock`. 출력: 오래된 것부터 정렬된 `CollectRange` 목록 (3개).
- 현재 2026-11-30 14:00:30(KST) → 2026-08-30 14:00~09-30 14:00, 09-30 14:00~10-30 14:00, 10-30 14:00~11-30 14:00.
- 현재 2026-11-30 14:00:00이면 위와 같은 3구간 (초 버림 결과가 같다).
- 시계가 UTC 2026-11-30T05:00:30Z이면 첫 예시와 같은 3구간 (KST로 계산).
- 월말: 현재 2026-05-31 10:00 → 02-28 10:00~03-31 10:00, 03-31 10:00~04-30 10:00, 04-30 10:00~05-31 10:00 (31·30·31일). 현재 2026-03-31 10:00 → 2025-12-31 10:00~2026-01-31 10:00, 01-31 10:00~02-28 10:00, 02-28 10:00~03-31 10:00 (31·28·31일).
- 이웃 구간은 앞 끝 = 뒤 시작이고, 첫 시작 = 전체 시작, 마지막 끝 = 전체 끝이다.
- 어느 구간도 31일을 넘지 않는다.
- 세 구간 모두 길이가 0보다 크다 (빈 구간 없음).
- 시계가 UTC여도 KST로 계산한다 (01.1과 같음). 파라미터 문자열은 `CollectRange`가 `YYYYMMDDHHMM`으로 만든다.

### FR-DATA-03.2 전체 실행
- 코드: 새 서비스 `bid/service/InitialBidLoader`(결과는 01.5 `IngestResult`로 합계), 03.1 계산기 빈은 새 `bid/config/InitialLoadConfig`. 구간 실패는 그 구간을 담은 ERROR 로그 뒤 같은 예외를 다시 던진다 (`/tdd` 2026-11-30 지은).
- 이력 없음(`findLastBidSuccessEnd()`가 비어 있음): 03.1의 구간을 오래된 것부터 `BidRangeIngestor`로 하나씩 적재하고, 모두 성공하면 `collect_log`에 한 행 — `job_type`='BID', `status`='SUCCESS', `range_start` = 첫 구간 시작, `range_end` = 마지막 구간 끝, `started_at` = 실행 시작 시각, `finished_at`·`error_*` NULL.
- 그 뒤 `findLastBidSuccessEnd()`는 마지막 구간 끝을 돌려준다 (정기 수집의 시작점).
- 두 번째 구간에서 예외가 나면 세 번째 구간은 부르지 않고, SUCCESS 행이 없고, 첫 구간 데이터는 남는다. 예외는 밖으로 던진다.
- 실패 뒤 다시 실행하면 처음부터 같은 구간을 받고 `bid_notice` 행 수가 늘지 않는다.
- 이미 SUCCESS(BID)가 있으면 `BidRangeIngestor`를 부르지 않고 SUCCESS 행도 더 쓰지 않는다 (INFO 로그). PRE_SPEC·FAILED·RUNNING 행만 있으면 이력 없음으로 본다.
- 구간 계산(03.1)은 실행마다 한 번만 부르고, `started_at`도 같은 시각에서 정한다.
- 결과 0건 구간도 성공이다. 구간별 결과(호출 수·저장 수·건너뛴 수)의 합계를 돌려준다. 예: 세 구간이 각각 (호출 1·저장 2·건너뜀 0), (1·0·0), (1·3·1)이면 (3·5·1). 이미 SUCCESS가 있어 건너뛰면 (0·0·0) (로그 문구는 테스트하지 않는다, #119 예진 리뷰 3번).

### FR-DATA-03.3 실행 방법
- 코드: `bid/scheduler/InitialLoadRunner`(`ApplicationRunner`), 플래그 `collect.initial-load.enabled`(기본 꺼짐, 배포에서 환경변수 `COLLECT_INITIALLOAD_ENABLED=true`), 꺼지면 `@ConditionalOnProperty`로 빈이 없다 (01.6과 같은 방식). 03.2 예외는 잡아서 ERROR 한 줄(예외 메시지만, 스택은 03.2가 남김)을 남긴다 (`/tdd` 2026-11-30 지은).
- 설정 플래그(이름은 `/tdd` 때 정함)가 꺼져 있으면(기본) 앱이 시작돼도 03.2를 부르지 않는다.
- 켜져 있으면 앱 시작 때 03.2를 정확히 한 번 부른다.
- 03.2가 예외를 던져도 앱 시작은 계속되고 ERROR 로그를 남긴다.
- 테스트·개발 기본 설정에서는 꺼져 있다.

### 범위 밖
- 사전규격(DATA-09) 초기 적재 · 이력 건수·`finished_at`·FAILED·RUNNING·재시도·22 처리 → FR-DATA-05 · 관리자 API·진행 화면 → ADMIN-01
- 이미 SUCCESS가 있을 때 강제 재적재, 구간 사이 대기·한도 보호, 3개월 이전 데이터, 첨부 `bid_attachment`

### 확인 필요
- 실제 3개월 건수가 약 3.7만 건인지 (31일 실측 12,438건 × 3), 구간 하나(약 1.2만 건)를 메모리에 모아도 괜찮은지
  - → 12/01 리허설(develop d3df7b5, 로컬 MySQL 8.4, 9/1 14:25~12/1 14:25): `bid_notice` **46,073행**(공고 40,834건 + 변경 차수), 월별 9월 11,758 · 10월 13,974 · 11월 19,856 · 12/1 485. 3.7만 예상보다 많다(11월 몰림). 가장 큰 구간(11월 약 2만 건)을 메모리에 모아도 문제없었다 (앱 전체 약 0.9GB).
- `inqryEndDt`가 끝 분을 포함하는지 (01 「확인 필요」와 같음, 이웃 구간 끝=시작·upsert가 흡수한다고 가정). 첫 실호출 때 경계 분(예: 09-30 14:00)에 올라온 공고가 빠지지 않는지 한 번 확인한다 (#119 예진 리뷰 선택)
  - → 12/01 리허설: 저장 46,086번 − 행 46,073 = 13건을 두 번 받아 upsert가 덮어썼다. 이웃 창 경계에서 같은 공고가 양쪽에 오는 것(끝 분 포함)으로 보이고, 빠짐 없이 흡수됐다. 경계 분 공고를 하나씩 대조하지는 않았다 (추정).
- 설정 플래그 이름과 배포에서 켜는 방법 (환경변수)
  - → 12/01 리허설: 환경변수 `COLLECT_INITIALLOAD_ENABLED=true`로 켜져 동작했다 (`DB_URL`·`DB_USERNAME`·`DB_PASSWORD`·`DATA_GO_KR_SERVICE_KEY`·`JWT_SECRET`도 필요). 끝나면 `collect_log`에 BID SUCCESS 1행. 그 행의 건수·`finished_at`은 0·NULL (FR-DATA-05 몫).
- 앱 시작 때 동기로 약 40호출 동안 시작이 막히는 시간 (헬스체크·배포 대기에 걸리면 비동기로 다시 본다)
  - → 12/01 리허설: 호출 **54번**, **7분 10초**(14:25:24 Started → 14:32:34 완료) 동안 `main` 스레드에서 돌아 앱 준비 완료가 그만큼 늦다. 배포(OPS-01) 헬스체크 대기가 7분보다 짧으면 비동기로 다시 본다.

## FR-DATA-09 사전규격 수집 (#322)

상위: `features.md` 3-A (백). `/req` 2026-12-02 방지은. 범위: **용역 사전규격을 등록일시 기간으로 2시간마다 받아 사전규격번호로 upsert하고, 처음 한 번 최근 3개월을 적재한다.** 「맞춤 목록에 사전규격 카드로 보인다」·본공고 나온 사전규격 숨김은 FR-MATCH-01 몫이다 (D-27 2·3번). 근거 실측: `api-notes.md` 4장 「사전규격 실측 (2026-12-02)」.

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-DATA-09.1 | 사전규격 Client: 요청 만들기 + 응답 파싱 | 백 | - | M | #323 |
| FR-DATA-09.2 | 한 구간을 999건씩 끝 페이지까지 받기 | 백 | 09.1 | M | #325 |
| FR-DATA-09.3 | 한 건 정제: `pre_spec` 칼럼 값으로 조립 + 필수값 | 백 | 09.1, FR-DATA-04.1(`G2bValues`) | M | #324 |
| FR-DATA-09.4 | 사전규격번호로 중복 없이 저장 (upsert) | 백 | 09.3 | M | #326 |
| FR-DATA-09.5 | 한 회차 실행(구간 계산 → 받기 → 정제 → 저장 → 성공 기록) + 2시간마다 자동 실행 | 백 | 09.2·09.4, FR-DATA-01.1(`CollectRangeCalculator`) | M | #327 |
| FR-DATA-09.6 | 초기 적재: 최근 3개월을 구간별로 받고 성공 한 행 + 설정을 켜면 앱 시작 때 한 번 | 백 | 09.5, FR-DATA-03.1(`InitialLoadRangeCalculator`) | M | #328 |

구현 순서: 09.1 · 09.3 → 09.2 · 09.4 → 09.5 → 09.6

### 정한 것 (2026-12-02)
1. 쪼개기: 공고 수집(01·03)과 같은 흐름이되, 스케줄러는 한 회차(09.5)에, 앱 시작 실행은 초기 적재(09.6)에 합쳐 6개로 한다 (지은).
2. 조회: `getPublicPrcureThngInfoServc`, `inqryDiv=1`(등록일시), `inqryBgnDt`·`inqryEndDt` `YYYYMMDDHHMM`, `numOfRows=999`. 실측으로 31일 한 번 조회가 되므로(공고와 달리 7일 한도 없음) **구간(최대 31일)을 다시 쪼개지 않는다** (backlog BUG-172의 사전규격 부분 실측 끝).
3. 서비스키는 공고와 같은 `DATA_GO_KR_SERVICE_KEY` (실측으로 호출됨). 서비스 주소는 공고와 다른 설정값으로 둔다 (기본 `https://apis.data.go.kr/1230000/ao/HrcspSsstndrdInfoService`).
4. **다시 받기**: 본공고가 나와 `bidNtceNoList`가 채워져도 `chgDt`는 바뀌지 않는다 (실측). 그래서 회차마다 **최근 7일을 다시 받아** upsert로 덮어쓴다. 구간 시작 = min(마지막 PRE_SPEC 성공 끝 − 30분, 지금 − 7일), 끝 = 지금(초 버림), 길이는 최대 31일 (넘으면 시작 + 31일까지, 딱 31일은 그대로, 그 끝을 성공으로 기록). 계산은 공고의 `CollectRangeCalculator` 결과(끝 − 30분 ~ 지금, 31일 한도, 이력 없음·빈 구간 판정)에 사전규격 쪽이 시작만 min(시작, 지금 − 7일)로 바꿔 덧붙인다 (7일 보정이 시작을 바꾸면 구간은 딱 7일이라 한도를 다시 보지 않는다, 지은). 7일이 지나 나온 본공고는 반영되지 않는다 (「확인 필요」).
5. 코드는 공고 코드 옆에 사전규격 전용 클래스를 새로 만든다 (Client·받기·구간 적재·한 회차·초기 적재·스케줄러·러너). 공고 코드·테스트는 고치지 않는다. 그대로 재사용: `G2bValues`·`CollectRange`·`CollectRangeCalculator`·`InitialLoadRangeCalculator`·시계 설정. 공통 일반화는 backlog.
6. 수집 이력: `collect_log` 테이블은 그대로(`job_type`='PRE_SPEC'). `CollectLogMapper`에 사전규격용 메서드(마지막 PRE_SPEC 성공 끝 읽기·PRE_SPEC SUCCESS INSERT)를 따로 추가한다. BID 메서드는 고치지 않는다.
7. 켜는 방법: 정기 수집은 공고와 같은 `collect.schedule.enabled`, 초기 적재는 전용 플래그(이름은 `/tdd` 때 정함, 예: `collect.initial-load.prespec.enabled`) + 전용 러너. 둘 다 기본 꺼짐, 테스트·개발 프로필도 꺼짐.
8. 정제: FR-DATA-04.1 `G2bValues` 규칙 그대로 (앞뒤 공백 제거·빈 값 NULL, 금액은 숫자만이고 `"0"`·`"1"`도 그대로, 날짜는 `yyyy-MM-dd HH:mm[:ss]`만, 틀리면 그 칸만 NULL, 시간대 변환 없음). 실측 241건 중 금액 `"0"`·`"1"` 5건 — 거르기는 MATCH-01에서 본다.
9. `bid_notice_nos`: `bidNtceNoList` 원문 그대로 (앞뒤 공백만 제거, 빈 값 NULL). 나누기·중복 제거 없음 (실측 최대 83자, 칼럼 1000자).
10. 첫 실행(PRE_SPEC SUCCESS 없음): 정기 수집은 받지 않고 WARN만 남긴다. 첫 SUCCESS는 초기 적재(09.6)가 만든다 (01 정한 것 4번과 같음).
11. 저장은 한 트랜잭션, 필수값(`pre_spec_no`·`title`, `schema.sql` NOT NULL)이 빈 건은 건너뛰고 WARN, DB 오류는 전체 롤백·SUCCESS 없음 (01 정한 것 9번과 같음). 결과 0건도 SUCCESS.
12. 공고와 사전규격은 서로 부르지 않는다. 한쪽 회차·적재가 실패해도 다른 쪽에 영향이 없다.

### FR-DATA-09.1 사전규격 Client: 요청·응답
- 요청 URL은 사전규격 서비스 주소 + `/getPublicPrcureThngInfoServc`, 파라미터 `type=json`·`numOfRows`·`pageNo`·`inqryDiv=1`·`inqryBgnDt`·`inqryEndDt`·`ServiceKey`. 서비스키는 한 번만 인코딩되어 `%25`가 없다.
- 샘플 `prespec/getPublicPrcureThngInfoServc__20260907-day.json`을 파싱하면 `resultCode` `00`, `totalCount` 241, `pageNo` 1, `numOfRows` 10, 사전규격 10건.
- 한 건은 받은 필드 그대로(문자열, `null`은 `null`)와 그 한 건의 원문 JSON 문자열(`raw_json`용, 응답 `items` 안 그 객체를 직렬화한 것이라 파싱하면 입력 객체와 같다)이다. 정제하지 않는다.
- `header.resultCode`가 `00`이 아니면(`body`가 없어도) 코드·메시지가 든 예외. `22`는 구분할 수 있다 (사전규격 `22` 모양은 미실측이라 `08`과 같은 `ResponseError` 모양의 가짜 JSON으로 테스트한다).
- 맨 바깥이 `nkoneps.com.response.ResponseError`인 오류(실측: 사전규격 `08` 「필수값 입력 에러」, 샘플 `prespec/getPublicPrcureThngInfoServc__inqryDiv2-20260921-day.json`)는 안의 `header.resultCode`로 같은 코드 있는 예외.
- HTTP 2xx 아님·타임아웃·JSON 아님·`header`나 `body` 없음(`00`일 때)은 호출 예외. 단 포털 관문 XML 오류(`returnReasonCode`)는 그 코드가 든 예외 (공고 Client와 같음, `/tdd` 2026-12-02 지은).
- 코드: 새 클래스 `global/client/G2bPreSpecClient`, 주소는 새 설정값 `g2b.prespec-base-url`(기본 사전규격 서비스 주소)·새 설정 클래스. 타임아웃·서비스키·예외 클래스는 공고 것을 그대로 쓰고 공고 Client·설정 파일은 고치지 않는다 (`/tdd` 2026-12-02 지은).
- `items`가 없음·`[]`·`""`·`null`이면 빈 목록, 객체 1개여도 1건 목록.
- 서비스키가 없거나 비면 호출 전에 설정 예외. 예외 메시지·cause에 키 값이 없다.
- 테스트는 HTTP를 실제로 부르지 않는다 (`MockRestServiceServer`·샘플·가짜 JSON).

### FR-DATA-09.2 끝 페이지까지 받기
- `numOfRows=999`로 1쪽을 받고, 쪽 수 = 1쪽 `totalCount` ÷ 999 올림. 이후 쪽의 `totalCount`는 보지 않는다.
- `totalCount` 0 → 1회·빈 목록, 241 → 1회, 999 → 1회, 1,000 → 2회, 2,000 → 3회·2,000건.
- 중간 쪽 예외는 받은 쪽을 버리고 같은 예외를 던지며(22 구분 유지) 다음 쪽은 부르지 않는다.
- 중간 쪽이 빈 목록이어도 정한 쪽 수까지 부르고 받은 것만 합친다.
- 결과에 호출 횟수가 있다. 구간 하나는 31일이어도 `inqryBgnDt`·`inqryEndDt` 한 쌍으로 부르며 호출 횟수 = 쪽 수다 (정한 것 2번).
- 한 목록 안 같은 사전규격번호도 그대로 합친다 (중복 처리는 09.4).

### FR-DATA-09.3 정제
- 매핑: `pre_spec_no`←`bfSpecRgstNo`, `title`←`prdctClsfcNoNm`(사업명), `order_agency_name`←`orderInsttNm`, `demand_agency_name`←`rlDminsttNm`, `budget_amount`←`asignBdgtAmt`, `opinion_close_at`←`opninRgstClseDt`, `registered_at`←`rgstDt`, `changed_at`←`chgDt`, `bid_notice_nos`←`bidNtceNoList`, `spec_doc_url`←`specDocFileUrl1`, `raw_json`←원문. 칼럼 없는 필드(`rcptDt`·`swBizObjYn` 등)는 `raw_json`에만 남는다.
- 샘플 첫 건(R26BD00271675): `title` `스케일업그라운드 건립 설계 용역`, `budget_amount` 3170000000(int 초과), `opinion_close_at` 2026-09-12T23:59, `registered_at` 2026-09-07T07:05:58, `changed_at` 2026-09-07T07:06:00, `bid_notice_nos` `R26BK01727714`.
- `chgDt` `""`(R26BD00271676) → `changed_at` NULL. `specDocFileUrl1` `""` → `spec_doc_url` NULL. 여러 본공고(R26BD00271676 6건)는 쉼표 문자열 그대로.
- 문자열·금액·날짜 규칙은 정한 것 8번. 금액 `"0"`·`"1"`은 그대로, `abc`·`1000.5`·`-5`·`1,000`·빈 값은 NULL. 시스템 시간대가 UTC여도 결과가 같다.
- 필수값(`pre_spec_no`·`title`) 중 하나라도 정제 뒤 NULL이면 "필수값 없음"으로 표시되고 예외는 없다.
- `raw_json`은 입력 원문과 같다. 칼럼 길이를 넘어도 자르지 않는다 (04와 같음).
- 샘플 241건(`prespec/getPublicPrcureThngInfoServc__20260907-day-999.json`) 전부 예외 없이 조립된다.

### FR-DATA-09.4 중복 없이 저장 (upsert)
- 새 `pre_spec_no`는 한 행, `collected_at`은 주입한 시계(KST)의 시각.
- 같은 `pre_spec_no`를 다시 저장하면 행을 더 만들지 않고 원문·정제 칼럼·`collected_at`을 모두 갱신한다. 특히 `bid_notice_nos`가 NULL → 값으로 바뀐다 (정한 것 4번의 목적).
- 같은 목록을 두 번 저장해도 행 수가 같다. 한 목록 안 같은 번호는 한 행, 나중 항목의 값이 남는다.
- 필수값 없는 건은 저장하지 않고 사전규격번호(없으면 09.4가 목록 순서로 센 순번, 1부터)와 WARN. 정상 2건 + 사업명 빈 1건 → 2건 저장, 건너뜀 1건, 예외 없음.
- 한 트랜잭션: DB 예외면 이번 저장으로 바뀐 행이 없다 (`@SpringBootTest`).
- `watch` 행(FK 참조)이 있는 `pre_spec_no`를 다시 저장해도 예외가 없고 `watch` 행이 그대로다 (DELETE·REPLACE가 아니라 UPDATE).
- (/tdd 12/02) 다시 저장할 때 이번 값이 NULL이면 그 칸도 NULL로 덮는다. 단 `bid_notice_nos`는 이번 값이 NULL이면 있던 값을 유지한다 (본공고 연결이 사라지지 않게, 지은).
- (/tdd 12/02) 저장 SQL은 새 `prespec/mapper/PreSpecMapper`, 결과는 새 `PreSpecSaveResult`(저장·건너뜀 건수). 공고 `SaveResult`는 쓰지 않는다 (정한 것 5번).

### FR-DATA-09.5 한 회차 실행 + 2시간마다
- 마지막 성공 = `collect_log`의 `job_type`='PRE_SPEC'·`status`='SUCCESS' 중 `range_end` 최댓값. BID·FAILED·RUNNING 행은 무시한다.
- 구간(정한 것 4번, 고정 시계 KST): 마지막 끝 12-02 12:00·지금 12-02 14:00 → 11-25 14:00~12-02 14:00 (지금 − 7일이 더 이르다). 마지막 끝 11-20 10:00·지금 12-02 14:00 → 11-20 09:30~12-02 14:00 (끝 − 30분이 더 이르다). 마지막 끝 10-01 10:00·지금 12-02 14:00 → 10-01 09:30~11-01 09:30 (31일 한도), 그 끝을 성공으로 기록. 다음 회차(지금 그대로) → 11-01 09:00~12-02 09:00 (31일 5시간이라 잘림), 그다음 → 11-25 14:00~12-02 14:00 (7일 보정).
- 가짜 Client가 샘플을 주면 받기 → 정제 → 저장 뒤 `collect_log`에 PRE_SPEC·SUCCESS 한 행(`range_start`·`range_end` = 구간, `started_at` = 회차 시작 시각, 건수 칼럼은 기본값 0, `finished_at`·`error_*` NULL).
- 같은 구간으로 두 번 실행해도 `pre_spec` 행 수가 같다. 시계가 UTC여도 KST로 계산한다.
- PRE_SPEC 이력이 없으면 Client를 부르지 않고 `collect_log`에 쓰지 않으며 WARN (BID SUCCESS만 있어도 이력 없음).
- Client·저장에서 예외면 한 회차 서비스는 SUCCESS를 쓰지 않고, 구간을 담은 ERROR 로그 뒤 같은 예외를 던진다. 다음 회차는 같은 마지막 끝을 읽는다.
- 구간 하나를 받기 → 정제 → 저장하는 서비스를 따로 두고(호출 수·저장 수·건너뛴 수를 돌려줌), 초기 적재(09.6)도 같은 서비스를 부른다.
- 스케줄: cron `0 0 0/2 * * *`, zone `Asia/Seoul`, 플래그 `collect.schedule.enabled`(정한 것 7번). 기동 즉시 실행 없음. 스케줄러는 한 회차 예외를 잡아 WARN 한 줄(예외 메시지만)을 남기고 다음 시각에 다시 실행. 같은 시각의 공고 회차가 예외여도 사전규격 회차는 실행된다. 테스트는 설정 값·다음 실행 시각 계산으로 한다.
- `@SpringBootTest` + 가짜 사전규격 Client(샘플) + H2 + 고정 시계.

### FR-DATA-09.6 초기 적재 + 실행 방법
- PRE_SPEC SUCCESS가 없으면: `InitialLoadRangeCalculator`의 3구간을 오래된 것부터 09.5의 구간 서비스로 하나씩 적재하고, 모두 성공하면 PRE_SPEC·SUCCESS 한 행(`range_start` = 첫 구간 시작, `range_end` = 마지막 구간 끝, `started_at` = 실행 시작 시각). 그 뒤 09.5 회차는 정한 것 4번으로 구간을 계산한다 (초기 적재 직후라면 시작 = 지금 − 7일).
- 두 번째 구간에서 예외가 나면 세 번째는 부르지 않고 SUCCESS 없음, 첫 구간 데이터는 남고 예외를 던진다 (구간을 담은 ERROR 로그). 다시 실행하면 처음부터 받고 행 수가 늘지 않는다.
- 이미 PRE_SPEC SUCCESS가 있으면 아무것도 부르지 않고 INFO, 결과 (0·0·0). BID SUCCESS만 있거나 FAILED·RUNNING만 있으면 이력 없음으로 본다. BID 초기 적재와 별개로 돈다.
- 구간 계산·`started_at`은 실행마다 한 번. 구간별 결과(호출·저장·건너뜀) 합계를 돌려준다. 예: (1·2·0), (1·0·0), (1·3·1) → (3·5·1). 0건 구간도 성공.
- 전용 플래그가 꺼져 있으면(기본) 앱이 시작돼도 부르지 않는다 (꺼지면 빈이 없다). 켜져 있으면 앱 시작 때 정확히 한 번 부른다. 예외를 던져도 앱 시작은 계속되고 ERROR 한 줄(예외 메시지만).
- (/tdd 12/02) 전용 플래그 이름은 `collect.initial-load.prespec.enabled` (지은). 결과는 09.5의 `PreSpecIngestResult`. 더미 데이터(`db/dummy-data.sql`)에는 PRE_SPEC SUCCESS 행이 있어 더미를 넣은 DB에서는 건너뛴다 (INFO).

### 범위 밖
- 맞춤 목록 사전규격 카드·본공고 나온 사전규격 숨김·금액 `"0"`·`"1"` 거르기 → FR-MATCH-01
- 사전규격 ↔ 본공고 연결 테이블·7일 지나 나온 본공고 반영 → FR-DATA-10 (2차)
- 건수·`finished_at`·FAILED·재시도·22 처리·한도 보호 → FR-DATA-05 · 관리자 API·이력 화면 → ADMIN-01
- 공고·사전규격 수집 코드 일반화, `CollectLogMapper` 메서드 합치기 → backlog
- 겹침 실행 방지, 강제 재적재, 3개월 이전 데이터, `...PPSSrch` 오퍼레이션
- 초기 적재 플래그를 켜는 순서·절차 → `docs/runbook/` (플래그 없이 정기 수집만 켜면 이력 없음 WARN만 남는다)

### 확인 필요
- 7일 다시 받기로 숨김이 얼마나 맞는지: 실측(9/7 등록 241건) 중 본공고 연결 208건, 간격 중앙값 4일·최대 53일(11/25 15건). 초기 적재 리허설 뒤, 연결이 빈 사전규격 중 공고 쪽 `bfSpecRgstNo`로 이미 본공고가 있는 비율을 한 번 세어 본다.
- 3개월 건수: 31일 9,280건 실측 → 약 2.8만 건·약 30호출 (가장 큰 구간 약 1만 건을 메모리에 모아도 되는지는 리허설).
  - → 12/02 중간 점검(develop `b2ad728`, 로컬 MySQL 8.4): **22,088행**, 24호출, 건너뜀 0. 예상보다 적다. 메모리 문제 없이 끝났다.
- 회차당 호출: 7일 약 2,300건 → 3호출 × 하루 12회 = 약 36호출 (한도 1,000).
- `inqryEndDt`가 끝 분을 포함하는지 (01과 같은 가정, 겹침·upsert가 흡수).
- 사전규격 `22`·`30` 오류 응답 모양 (`08`만 실측).
- 앱 시작 때 공고 초기 적재(7분 10초)에 사전규격 적재(약 30호출)가 더해지는 시간 — 배포(OPS-01) 헬스체크와 함께 본다.
  - → 12/02 중간 점검: 공고 4분 12초(56호출, 47,326행) + 사전규격 41초 + 바로 한 회차 4초 = 약 5분. 적재하는 동안에도 앱은 요청을 받는다(홈·검색 200). 12/01의 7분 10초보다 짧은 이유는 보지 않았다 (조달청 응답 속도에 따라 다를 수 있음).
- 더미 데이터(`db/dummy-data.sql`)에 PRE_SPEC SUCCESS 행이 있으면 09.6이 건너뛰는지.

## FR-DATA-05 수집 이력·재시도 (#393)

상위: `features.md` 3-A (백, 필수 7). `/req` 2026-12-02 방지은. 범위: **공고(BID)·사전규격(PRE_SPEC)의 정기 회차와 초기 적재가 `collect_log`에 회차마다 한 행(RUNNING → SUCCESS·FAILED, 구간·신규·변경·실패 건수·재시도 수·시작·끝 시각·오류)을 남기고, API 호출 실패는 3번 다시 부르며, 한도 초과(22)면 그 회차를 끝내고 다음 회차로 간다. 앱을 다시 켜면 시작 직후 한 회차가 빈 구간을 채운다.** 앞 요구사항이 넘긴 것: DATA-01 정한 것 1·8·12번과 「범위 밖」, DATA-03 정한 것 7·8번, DATA-09 「범위 밖」. 아래 정한 것 10번은 DATA-01 정한 것 8번(기동 즉시 실행 없음)을, 16번은 DATA-01.5·03.2·09.5·09.6의 「SUCCESS 행 `finished_at` NULL·건수 0」을 바꾼다. 이력 조회 API·화면은 FR-ADMIN-01.

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-DATA-05.1 | 이력 기록기: 시작 때 RUNNING 한 행, 끝나면 같은 행을 SUCCESS·FAILED로 (공고·사전규격 공통) | 백 | - | M | #394 |
| FR-DATA-05.2 | 재시도 정책: 호출 하나를 최초 + 3번까지, 코드 없는 호출 예외만, 22는 바로 전달 | 백 | - | M | #395 |
| FR-DATA-05.3 | 공고 저장 결과에 신규·변경·건너뜀 건수 | 백 | - | M | #396 |
| FR-DATA-05.4 | 공고 받기에 호출 단위 재시도 연결 | 백 | 05.2·05.3 | M | #397 |
| FR-DATA-05.5 | 공고 정기 회차 이력: 성공 + 실패·22 | 백 | 05.1·05.3·05.4 | L | #398 |
| FR-DATA-05.6 | 사전규격 저장 건수 + 받기 재시도 연결 | 백 | 05.2·05.3, FR-DATA-09.2·09.4·09.5 | M | #399 |
| FR-DATA-05.7 | 사전규격 정기 회차 이력: 성공 + 실패·22 (공고와 독립) | 백 | 05.1·05.5·05.6, FR-DATA-09.5 | M | #400 |
| FR-DATA-05.8 | 재기동: 남은 RUNNING 정리 + 시작 직후 한 회차씩 바로 실행 | 백 | 05.1·05.5·05.7, FR-DATA-03.3·09.6 | M | #401 |
| FR-DATA-05.9 | 초기 적재 이력·재시도·22 (공고·사전규격) | 백 | 05.1·05.4·05.5·05.6, FR-DATA-03.2·09.6 | L | #402 |

구현 순서: 05.1 · 05.2 · 05.3 → 05.4 → 05.5 → 05.6 → 05.7 → 05.8 → 05.9. 밀리면 05.9 → 05.8 순으로 뺀다 (05.8이 없어도 다음 정시 회차가 빈 구간을 채운다). 사전규격 쪽(05.6·05.7·05.9)은 FR-DATA-09.5·09.6(#387·#388) 머지 뒤.

### 정한 것 (2026-12-02)
1. 범위: 공고·사전규격 둘 다. 정기 회차 먼저, 초기 적재는 마지막 세부(05.9) (지은).
2. 재시도: API 호출(쪽) 하나 단위로 최초 1번 + 재시도 3번(최대 4번), 대기 5초·15초·45초. 이미 받은 쪽은 다시 받지 않는다. `retry_count` = 회차(적재) 안 모든 호출의 재시도 합 (지은).
3. 재시도 대상: 코드 없는 호출 예외(`G2bCallException`: 타임아웃·HTTP 오류·JSON 아님·본문 없음)만. 코드 있는 예외(22·07·20·30 등)·설정 예외·DB 예외는 다시 부르지 않는다 (지은).
4. 22: 지금 Client가 알아보는 22(`G2bApiException` 한도 초과)면 재시도 없이 그 회차를 FAILED(`error_code` '22')로 끝내고, 다음 정시 회차는 평소대로 시도한다. 한도 보호(그날 남은 회차 건너뛰기)는 하지 않는다. HTTP 오류 상태로 오는 22 읽기는 응답 모양이 미실측이라 하지 않는다 (backlog 2026-11-28 FR-DATA-01.2 줄 유지, 지은).
5. 신규·변경: 저장 전에 받은 키의 기존 행을 읽어 비교한다. 키가 없으면 신규, 있고 정제 칼럼(`collected_at`·`raw_json` 제외) 값이 하나라도 다르면 변경, 같으면 어느 건수에도 넣지 않는다. MySQL affected rows(`useAffectedRows`)는 쓰지 않는다 (`collected_at`을 매번 덮어써서 내용 변경을 못 가린다) (지은).
6. 실패 건수(`failed_count`) = 필수값이 없어 건너뛴 건수 (DATA-01 정한 것 9번. 사전규격도 DATA-09 정한 것 11번의 건너뜀을 같은 방식으로 센다).
7. RUNNING: 회차(적재)를 시작할 때 RUNNING 한 행을 INSERT하고, 끝나면 같은 행을 SUCCESS·FAILED로 UPDATE한다. 앱 시작 때 남은 RUNNING은 FAILED로 정리한다. 마지막 성공 끝은 지금처럼 SUCCESS만 본다 (지은).
8. FAILED 행: `range_*` = 이번에 시도한 구간, 건수 = 저장이 끝났으면 저장된 만큼·아니면 0, `error_code` = 조달청 코드가 있으면 그 코드·없으면 NULL(종류는 `error_message`로 구분), `retry_count` = 쓴 재시도 합. `error_message`는 1,000자 이내, 서비스키 없음 (지은).
9. 소요 시간: 칼럼을 더하지 않고 `finished_at − started_at`(초). `schema.sql`은 바꾸지 않는다 (지은).
10. 재기동: 정기 수집 플래그(`collect.schedule.enabled`)가 켜져 있으면 앱 시작 직후 공고 → 사전규격 한 회차씩 바로(동기) 실행한다. 이 경우에 한해 DATA-01 정한 것 8번 「기동 즉시 실행 없음」을 바꾼다 (지은). 앱 시작 순서: RUNNING 정리 → 초기 적재(설정 시) → 바로 한 회차.
11. 초기 적재: 한 번 적재 = 한 행 (RUNNING → 3구간 모두 성공하면 SUCCESS, 실패면 FAILED). 실패 뒤에는 지금처럼 사람이 설정을 켠 채 재기동한다 (DATA-03 정한 것 7번 유지, 지은).
12. `started_at`과 구간 끝을 시계에서 따로 읽는 1분 어긋남은 고치지 않는다 (backlog 2026-11-30 FR-DATA-03.2 줄 유지, 지은).
13. 기록기는 공고·사전규격 공통 새 클래스 하나(`job_type`을 인자로). 기존 공고·사전규격 코드를 합치는 것은 아니다 (DATA-09 정한 것 5번과 별개, 지은).
14. 공고·사전규격은 서로 영향이 없다 (DATA-09 정한 것 12번). 두 스케줄러는 한 스레드에서 차례로 돌아, 공고 재시도 대기만큼 사전규격이 늦게 시작할 수 있다 (호출 하나당 최대 65초, 회차 최악은 호출 수 × 65초). 스레드는 나누지 않는다.
15. 대기는 주입한 대기 장치로 하고, 테스트는 실제로 기다리지 않는다 (시계 주입과 같은 방식).
16. 이전 수용 기준 변경: SUCCESS 행에 `finished_at`·건수·`retry_count`를 채운다. DATA-01.5·03.2·09.5·09.6의 「`finished_at` NULL·건수 기본값 0」 기준은 05.5·05.7·05.9가 대체하고, 그 단언(`BidCollectRoundTest`·`InitialBidLoaderTest`·`PreSpecCollectRoundTest`·`InitialPreSpecLoaderTest`)은 해당 세부의 Red 커밋에서 새 기준으로 고친다 (구현을 통과시키려는 수정이 아니라 요구사항 변경).
17. 결과 타입에 신규·변경·재시도를 덧붙여도 기존 호출 수(`callCount`)·저장(`saved`)·건너뜀(`skipped`)의 의미와 값은 그대로다. 기존 DATA-01~03·09 테스트는 고치지 않고 컴파일·통과한다 (16번의 단언만 예외). 신규 + 변경 ≤ 저장 (같은 값으로 다시 저장된 건은 저장에는 들고 신규·변경에는 안 든다).
18. 실패해도 건수·재시도를 남기는 방법: 회차(적재)가 기록용 누적기를 받기·저장에 넘기고, 받기는 재시도 수를, 구간 받기는 저장 직후 건수를 누적기에 쌓는다. 예외로 끝나도 FAILED 행은 누적기 값을 쓴다. 기존 인자 없는 호출은 그대로 둔다 (17번, 지은).
19. 앱 시작 순서는 순서 번호(`@Order`)로 정한다: RUNNING 정리 → 공고 초기 적재 → 사전규격 초기 적재 → 바로 한 회차. 기존 두 초기 적재 러너에는 순서 값만 더하고 동작은 그대로다. 정리는 정기 수집·공고 초기 적재·사전규격 초기 적재 플래그 중 하나라도 켜지면 실행한다 (지은).

### FR-DATA-05.1 이력 기록기 (공고·사전규격 공통)
- 시작(BID, 구간 11:30~14:00, 시작 시각 14:00:30) → `collect_log` 한 행과 그 id: RUNNING, 건수 3종·`retry_count` 0, `finished_at`·`error_*` NULL.
- 성공(id, 신규 3·변경 2·실패 1, 재시도 1, 끝 14:00:45) → 같은 행이 SUCCESS, 값·`finished_at`이 들어간다. 행 수는 그대로.
- 실패(id, 코드 '22', 메시지, 건수, 재시도 3, 끝) → 같은 행이 FAILED, `error_code`·`error_message`가 들어간다. 코드가 없으면 `error_code` NULL.
- `error_message`가 1,000자를 넘으면 1,000자로 잘라 저장하고 예외는 없다.
- 이미 SUCCESS·FAILED인 행은 다시 바뀌지 않는다 (RUNNING 행만).
- PRE_SPEC도 같고 BID 행과 섞이지 않는다.
- RUNNING·FAILED 행이 있어도(FAILED의 `range_end`가 더 늦어도) 마지막 성공 끝 읽기(BID·PRE_SPEC)는 SUCCESS의 최댓값만 돌려준다.
- 시각은 인자로 받은 값만 쓴다 (시스템 시각을 읽지 않는다).
- (/tdd 12/02) 코드는 `bid/service/CollectLogRecorder` + 기존 `bid/mapper/CollectLogMapper`에 쿼리 추가, `job_type`은 enum `CollectJobType` (BID·PRE_SPEC). RUNNING이 아닌 행·없는 id에 끝내기를 부르면 바꾸지 않고 예외 없이 WARN 한 줄. 시각의 초 미만은 기록기가 잘라 저장한다 (MySQL DATETIME 반올림과 맞춤). 1,000자는 Java 글자 수 기준이고 두 칸짜리 글자(이모지 등)는 쪼개지 않는다. 서비스키 가리기는 Client 몫 (`G2bBidClient`가 `***`로 바꿈) (지은).

### FR-DATA-05.2 재시도 정책
- 첫 호출 성공 → 결과, 재시도 0, 대기 0번.
- 호출 예외 2번 뒤 3번째 성공 → 호출 3번, 재시도 2, 대기 5초·15초.
- 계속 호출 예외 → 4번 부르고 마지막 예외를 같은 객체로 던진다. 재시도 3, 대기 5·15·45초.
- 22 → 호출 1번, 대기 0, 같은 예외.
- 22가 아닌 코드 있는 예외(예: 07)·설정 예외·그 밖 RuntimeException → 재시도 없이 그대로.
- 대기 중 인터럽트 → 재시도를 멈추고 예외 (인터럽트 상태 유지).
- 여러 호출의 재시도 수를 합칠 수 있고, 마지막 호출이 예외로 끝나도 그때까지의 합(예: 3)을 읽을 수 있다.
- 대기는 주입한 가짜 대기 장치의 기록으로 확인한다.
- (/tdd 12/02) 코드는 `global/client/G2bRetryPolicy`. 재시도 수는 호출자가 넘긴 작은 카운터 `RetryCounter`에 쌓는다. 대기 중 인터럽트면 방금 실패한 호출 예외를 같은 객체로 던지고 인터럽트 표시를 남긴다 (재시도 수는 실제로 다시 부른 만큼). 재시도마다 WARN 한 줄 (「조달청 호출 실패, 5초 뒤 다시 (1/3): 메시지」). 중간에 22가 와도 바로 멈춘다 (지은).

### FR-DATA-05.3 공고 저장 결과에 신규·변경·건너뜀
- 빈 DB에 새 (공고번호, 차수) 2건 → 신규 2·변경 0·건너뜀 0.
- 같은 목록 다시 저장 → 신규 0·변경 0 (`collected_at`만 바뀐 것은 변경 아님).
- 같은 키에서 정제 칼럼 하나(예: 입찰마감)가 바뀐 1건 → 변경 1.
- 같은 공고번호의 새 차수 → 신규 1.
- 필수값 없는 공고 → 건너뜀 1 (신규·변경 아님, 저장 안 함).
- 한 목록 안 같은 키 두 번 → 신규 1 (나중 값이 남는 규칙 그대로).
- NULL 대 NULL은 같은 값이고, 날짜·숫자·불리언 칼럼도 DB를 거친 값과 새 정제값이 같으면 변경이 아니다.
- DB 예외 → 롤백, 예외, 건수 없음.
- 구간 받기 결과(`BidRangeIngestor`)에 기존 호출 수·저장·건너뜀과 함께 신규·변경이 든다 (정한 것 17번).
- (/tdd 12/02) 정한 것 17번 예외: 결과 record에 칸을 더하면 결과 전체를 비교하는 기존 단언(`BidNoticeSaverTest`의 `SaveResult` 3곳, `BidRangeIngestorTest`의 `IngestResult` 1곳)이 깨져서, 그 4곳은 05.3 Red 커밋에서 새 값으로 고친다 (요구사항 변경, 16번과 같은 방식). 기존 생성자(`SaveResult` 2칸·`IngestResult` 3칸)는 새 칸 0으로 남겨 나머지 테스트는 그대로 컴파일·통과한다. 기존 행은 저장 직전에 공고마다 키 (공고번호, 차수)로 한 행씩 읽어 비교하고, 한 목록 안 같은 키 두 번째는 그때 DB 행과 비교한다 (내용이 다르면 신규 1·변경 1) (지은).

### FR-DATA-05.4 공고 받기에 재시도 연결
- 2쪽 호출이 호출 예외 한 번 뒤 성공 → 두 쪽을 합쳐 받는다. 재시도 1, 1쪽은 다시 부르지 않는다.
- 한 쪽이 재시도를 다 쓰고도 실패 → 받은 쪽을 버리고 마지막 예외, 다음 쪽은 안 부른다 (DATA-01.3 그대로).
- 22 → 재시도 없이 전달, 다음 쪽·창은 안 부른다.
- 구간을 창으로 나눠 받을 때 재시도 수는 창을 합친다. 받기가 예외로 끝나도 그때까지의 재시도 합을 읽을 수 있다.
- 재시도가 없으면 결과(목록·호출 수)가 지금과 같다 (DATA-01.3 테스트 그대로). 호출 수는 기존 DATA-01.3 `callCount` 정의 그대로이고 재시도는 넣지 않고 따로 센다 (실제 HTTP 호출 = 호출 수 + 재시도 수).
- (/tdd 12/02) `BidListCollector` 생성자는 `(client, G2bRetryPolicy)` 하나. 정한 것 17번 예외: 기존 `BidListCollectorTest` setUp 한 줄만 기다리지 않는 대기 장치를 쓴 정책을 넘기게 고친다 (단언은 그대로). 새 `collect(시작, 끝, RetryCounter)`가 쪽마다 재시도하고 수를 쌓으며, 기존 `collect(시작, 끝)`도 새 카운터로 위임해 재시도한다 (수는 버림. 이력 기록은 05.5·05.7) (지은).

### FR-DATA-05.5 공고 정기 회차 이력 (성공 + 실패·22)
(마지막 BID SUCCESS 끝 12:00, 시계 14:00 KST, 가짜 Client 샘플, H2)
- Client를 부를 때 이미 RUNNING 행(구간 11:30~14:00, `started_at` = 회차 시작)이 있다.
- 끝나면 같은 행이 SUCCESS, 신규·변경·실패 건수·`retry_count`·`finished_at`이 들어간다. 행은 하나. 0건도 SUCCESS.
- 같은 구간 두 번 → 이력 두 행, `bid_notice` 행 수 같음, 두 번째 신규 0.
- 이력 없음·빈 구간 → 행 없음, Client 안 부름 (지금 그대로).
- 호출 예외 4번 연속 → 같은 행 FAILED, `retry_count` 3, `error_code` NULL, SUCCESS 없음, 예외를 다시 던진다. 다음 회차는 같은 마지막 끝에서 시작.
- 22 → 호출 1번, FAILED, `error_code` '22', `error_message`에 조달청 메시지, 다른 쪽·창은 안 부르고 같은 예외를 다시 던진다.
- 저장 DB 예외 → FAILED, `bid_notice` 변화 없음, 건수 0.
- 저장 뒤 취소 반영이 DB 예외 → 저장은 남고 FAILED, 신규·변경·실패 건수 = 저장된 만큼, `error_code` NULL (정한 것 18번).
- SUCCESS 갱신이 DB 예외 → 구간을 담은 ERROR 로그 뒤 예외, 행은 RUNNING으로 남는다 (backlog 2026-11-30 FR-DATA-01.5 줄 해소).
- RUNNING INSERT가 실패하면 Client를 부르지 않고 예외.
- (/tdd 12/02) 누적기(정한 것 18번)는 공통 위치 `global/collect/CollectTally`: 재시도 카운터 하나 + 신규·변경·실패 건수. 기록기는 `bid/service`에 그대로 (지은).
- (/tdd 12/02) FAILED로 바꾸는 UPDATE가 DB 예외면 원래 예외(22 등)를 그대로 던지고, 기록 예외는 ERROR 로그로 남기고 원래 예외에 덧붙인다(suppressed). 행은 RUNNING으로 남는다 (05.8이 정리, 지은).
- (/tdd 12/02) `error_message` = 예외 메시지 그대로, 메시지가 없으면 예외 클래스 짧은 이름 (지은).
- (/tdd 12/02) 정한 것 16번을 넓힘: `BidCollectRoundTest`의 실패 테스트 3개(22·저장 실패·취소 반영 실패)가 본 「이력 1행」은 FAILED 행이 생겨 「이번 구간 SUCCESS 0행」으로 고친다 (지은).

### FR-DATA-05.6 사전규격 저장 건수 + 받기 재시도
- 05.3과 같은 정의: 새 2건 → 신규 2, 같은 목록 다시 → 변경 0, 필수값 없음 → 건너뜀 1.
- `bid_notice_nos`가 NULL이던 건이 값으로 다시 오면 변경 1 (`chgDt`가 같아도).
- 이번 값의 `bid_notice_nos`가 NULL이라 기존 값을 유지하면(09.4) 그 칸 때문에 변경으로 세지 않는다.
- 기존 `bid_notice_nos` 값이 있고 이번에 다른 값이 오면 변경 1.
- `PreSpecIngestResult`에 기존 호출 수·저장·건너뜀과 함께 신규·변경·재시도 수가 든다 (정한 것 17번). 공고 결과 타입은 쓰지 않는다.
- 받기는 05.4의 쪽 재시도·소진·22 규칙 그대로 (사전규격은 창 없음).
- DATA-09.2·09.4·09.5 기존 테스트는 그대로 통과한다.
- (/tdd 12/02) 위 「결과에 재시도 수」를 바꿈: 재시도 수는 결과가 아니라 05.5의 누적기 `CollectTally`에 쌓는다 (`ingest(구간, 누적기)`, 예외로 끝나도 남게). `PreSpecIngestResult`에는 신규·변경만 더한다 (지은).
- (/tdd 12/02) 위 「기존 테스트 그대로」를 바꿈 (정한 것 17번 예외): 결과 단언 4곳(`PreSpecSaverTest` 3, `PreSpecRangeIngestorTest` 1), `PreSpecListCollectorTest` setUp 1줄, 호출 횟수 단언 2곳(`PreSpecCollectRoundTest` 2 → 8번, `InitialPreSpecLoaderTest` 2 → 5번)만 Red에서 새 기준으로 고치고, 뒤의 두 클래스에는 기다리지 않는 대기 장치를 넣는다 (지은).
- (/tdd 12/02) 기존 행은 05.3처럼 사전규격번호로 한 행씩 읽어 비교한다. 기존 `collect(시작, 끝)`·`ingest(구간)`도 재시도한다 (05.4와 같음).

### FR-DATA-05.7 사전규격 정기 회차 이력 (성공 + 실패·22)
- 05.5와 같은 틀 (`job_type` PRE_SPEC). 마지막 끝 12-02 12:00·지금 14:00 → RUNNING 행 구간 11-25 14:00~12-02 14:00 (7일 보정한 값) → 끝나면 같은 행 SUCCESS.
- 호출 예외 소진·저장 예외·22 → FAILED (05.5 규칙), 예외를 다시 던진다.
- 이력 없음(BID SUCCESS만 있어도) → 행 없음, Client 안 부름.
- 같은 시각 공고 회차가 22·호출 예외로 FAILED여도 사전규격 회차는 실행되고 이력 행이 따로 남는다. 반대도 같다.
- (/tdd 12/02) 정한 것 16번을 넓힘: `PreSpecCollectRoundTest` 8번(호출 예외)이 본 「이력 1행」은 FAILED 행이 생겨 「이번 구간 SUCCESS 0행」으로 고친다 (05.5와 같음, 지은).
- (/tdd 12/02) 05.5의 기록 규칙(RUNNING INSERT·SUCCESS 갱신·FAILED 갱신이 실패할 때, 메시지 없는 예외)도 사전규격 회차에서 모두 다시 확인한다. 코드는 공고와 합치지 않고 따로 둔다 (DATA-09 정한 것 5번, 지은).

### FR-DATA-05.8 재기동: 남은 RUNNING 정리 + 시작 직후 한 회차
- 앱 시작 때 남은 RUNNING(BID·PRE_SPEC)을 FAILED·`error_message` 「끝나지 않은 채 앱이 다시 시작됨」·`finished_at` = 시작 시각으로 바꾼다. SUCCESS·FAILED는 그대로, 없으면 아무것도 안 한다. 정리가 DB 예외여도 앱 시작은 계속되고 ERROR 한 줄.
- 정리는 정기 수집·공고 초기 적재·사전규격 초기 적재 플래그 중 하나라도 켜지면 돈다. 셋 다 꺼져 있으면 정리 빈이 없다.
- 실행 순서(정한 것 19번): 정리 → 공고 초기 적재 → 사전규격 초기 적재 → 바로 한 회차. 테스트는 순서를 확인한다. 기존 두 초기 적재 러너는 순서 값만 더하고 기존 테스트는 그대로 통과한다.
- 정기 수집 플래그가 켜져 있으면 정리·초기 적재 뒤에 공고 → 사전규격 한 회차씩 바로 실행한다. 꺼져 있으면 실행하지 않는다.
- 마지막 BID 끝 12:00·시계 18:00 → 구간 11:30~18:00으로 받고 SUCCESS (빈 구간이 채워진다).
- 공백이 31일을 넘으면 한 회차는 31일까지, 나머지는 정시 회차가 이어받는다 (지금 그대로).
- 이력 없음 → Client 안 부름·행 없음. 한쪽 회차가 예외여도 다른 쪽은 실행되고 앱 시작은 계속된다 (ERROR 한 줄).
- runbook(`docs/runbook/로컬-실행-초기-적재.md`)에 앱 시작 순서와 사전규격 초기 적재 플래그(`collect.initial-load.prespec.enabled`)를 먼저 한 번 켜는 절차를 적는다 (#387 예진 리뷰 제안, 지은 12/02).
- (/tdd 12/02) 바로 한 회차는 공고·사전규격 러너를 하나씩 둔다: `bid/scheduler/BidStartupRunner`, `prespec/scheduler/PreSpecStartupRunner`. 정리는 `bid/scheduler/CollectLogCleanupRunner`가 기록기(`CollectLogRecorder`)를 부른다. 순서 번호: 정리 1 → 공고 초기 적재 2 → 사전규격 초기 적재 3 → 공고 회차 4 → 사전규격 회차 5 (지은).
- (/tdd 12/02) 정리는 남은 RUNNING을 모두 대상으로 하고, 정리한 행이 있으면 건수를 WARN 한 줄로 남긴다 (없으면 로그 없음).

### FR-DATA-05.9 초기 적재 이력·재시도·22 (공고·사전규격)
- 순서: 구간 계산 → RUNNING INSERT(`range_*` = 전체 구간) → 적재.
- 이력 없음 → RUNNING 한 행 → 3구간 모두 성공하면 같은 행 SUCCESS (`range_start` 첫 구간 시작, `range_end` 마지막 구간 끝, 건수·재시도 합, `finished_at`).
- 쪽 호출 일시 실패는 05.4·05.6 재시도로 이어 받는다.
- 두 번째 구간이 재시도를 다 쓰고도 실패 → 같은 행 FAILED (`range_*` = 전체 구간, 메시지에 실패한 구간), 세 번째는 안 부르고 첫 구간 데이터는 남는다. FAILED 행의 건수·재시도는 실패 전까지 누적기에 쌓인 값(첫 구간 건수 + 쓴 재시도 합). 예외 → 러너가 ERROR 한 줄, 앱은 계속.
- 22 → 재시도 없이 FAILED '22'.
- 이미 SUCCESS면 행을 만들지 않고 (0·0·0) (지금 그대로). FAILED·RUNNING만 있으면 이력 없음.
- 실패 뒤 다시 실행하면 처음부터 받고 행 수는 늘지 않는다 (지금 그대로).
- 사전규격도 같은 규칙, 공고와 서로 영향 없다. 사전규격은 공고와 다른 점(`job_type`·BID 이력과 무관·서로 독립)만 따로 확인한다.
- (/tdd 12/02) 이력을 쓰는 코드는 `InitialBidLoader`·`InitialPreSpecLoader`에 정기 회차(05.5·05.7)와 같은 모양으로 둔다 (지은). 코드가 따로라서 사전규격도 호출 예외·22·이력 기록 실패를 공고처럼 확인한다.
- (/tdd 12/02) FAILED 메시지는 실패한 구간을 맨 앞에 쓴다: `구간 202609301400~202610301400: <예외 메시지>` (메시지가 없으면 예외 클래스 짧은 이름). 1,000자로 잘려도 구간은 남는다.
- (/tdd 12/02) 이력 기록이 실패하면 정기 회차와 같다: RUNNING INSERT 실패 → 적재하지 않고 예외, SUCCESS 갱신 실패 → 구간을 담은 ERROR 로그 + 예외 (행은 RUNNING), FAILED 갱신 실패 → 원래 예외를 던지고 기록 실패를 덧붙임(suppressed).
- (/tdd 12/02) 돌려주는 결과(`IngestResult`·`PreSpecIngestResult`)에도 세 구간의 신규·변경 합을 넣는다.

### 범위 밖
- 이력 조회 API·화면·실패 색 구분·소요 시간 표시 → FR-ADMIN-01
- HTTP 오류 상태로 오는 22 읽기 (실측 뒤), 한도 보호(22 뒤 그날 건너뛰기·일일 호출 수·쪽 수 상한), 초기 적재 실패 뒤 자동 재호출, 실패 알림
- 겹침 실행 방지·스케줄러 스레드 분리, 이력 보존 기간·삭제, `schema.sql` 변경, 시각 1분 어긋남
- 구간·회차 단위 재시도, 재시도 횟수·대기 시간 설정값화, `error_code`에 조달청 코드가 아닌 종류 값(`CALL`·`DB` 등) 넣기
- 기존 `insertBidSuccess`·`insertPreSpecSuccess` 삭제 (05.5·05.7이 새 기록기로 바꾼 뒤 남는 메서드 정리는 리팩터링 거리)

### 확인 필요
- 신규·변경 비교에서 공고 한 구간(최대 약 2만 건)의 기존 행을 한 번에 읽을 때 IN 목록 크기·메모리 (리허설).
- (05.3 /tdd 12/02) 기존 행은 IN이 아니라 공고마다 키로 한 행씩 읽기로 정함. MySQL 리허설에서 같은 구간을 두 번째 받을 때 변경이 0인지(날짜·숫자·불리언 왕복), 초기 적재 시간이 얼마나 느는지 확인.
  - → 12/02 중간 점검: 사전규격은 초기 적재 뒤 최근 7일 2,310건을 다시 받아 **신규 0·변경 0**. 공고는 그 사이 새 공고가 없어(0건) 다시 받는 경우를 못 봤다. 한 행씩 읽어도 초기 적재는 4분 12초로 12/01(7분 10초)보다 늦지 않았다.
- 22 응답이 HTTP 200인지 (미실측, 공고·사전규격 모두. 사전규격 22·30은 DATA-09 확인 필요에도 있음).
- 앱 시작이 바로 한 회차·초기 적재의 재시도 대기만큼 늦어지는 시간 (OPS-01 헬스체크와 함께).
- 재시도 대기(호출 하나당 최대 65초, 회차 최악은 호출 수 × 65초) 동안 스케줄러 스레드가 막히는 영향.
- HTTP 4xx(키·권한 오류)도 호출 예외라 재시도된다 (낭비 최대 65초). Client가 상태 코드를 나누면 그때 줄인다.
- SUCCESS 갱신이 실패해 RUNNING으로 남은 행은 다음 재시작 전까지 RUNNING으로 보인다 (데이터는 저장됐고 다음 회차가 같은 구간을 다시 받는다).
- (05.8 /tdd 12/02) 앱을 짝수 정시에 딱 맞춰 켜면 막 시작한 정시 회차의 RUNNING 행까지 정리가 FAILED로 바꿀 수 있다. 데이터는 저장되고, 그 회차의 SUCCESS 기록은 무시돼(WARN) 다음 회차가 같은 구간을 다시 받는다.
- 시작 직후 회차가 짝수 정시와 겹치면 같은 구간을 두 번 받는다 (upsert라 안전, 겹침 방지는 범위 밖). 사전규격은 초기 적재 직후 바로 회차가 7일을 다시 받아 호출이 몇 번 더 든다.

## FR-DATA-07 지역·면허 제한 수집 (#638)

상위: `features.md` 4-B (Must, 백, 2차, WBS 5.2.6). `/req` 2026-12-04 방지은. 범위: **용역 공고의 참가 가능 지역과 면허 제한을 등록일시 기간으로 2시간마다 받아 공고 차수별로 저장하고, 처음 한 번 최근 3개월을 적재한다.** 화면·API에 보이는 것과 회사 프로필과 비교하는 것은 FR-BID-06 몫이다. 근거 실측: `api-notes.md` 5장 6번·6장, 10/16 하루치 샘플(`docs/samples/bid/`의 `PrtcptPsblRgn`·`LicenseLimit` 각 p1·p2).

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-DATA-07.1 | 제한 Client: 지역·면허 요청 만들기 + 응답 파싱 | 백 | - | M | #639 |
| FR-DATA-07.2 | 한 구간을 6일씩, 999행씩 끝 페이지까지 받기 + 호출 단위 재시도 | 백 | 07.1 | M | #640 |
| FR-DATA-07.3 | 정제: 용역만 고르기, 지역 행·면허 행 값 조립 (면허 이름과 코드 나누기) | 백 | 07.1 | M | #641 |
| FR-DATA-07.4 | 새 테이블 2개에 저장: 달라진 공고 차수만 통째로 바꾸기 | 백 | 07.3 | L | #642 |
| FR-DATA-07.5 | 한 회차 실행과 이력(`BID_LIMIT`), 2시간마다 + 앱 시작 직후 한 번 | 백 | 07.2·07.4 | L | #643 |
| FR-DATA-07.6 | 초기 적재: 최근 3개월 + 설정을 켜면 앱 시작 때 한 번 | 백 | 07.5 | M | #644 |

구현 순서: 07.1 → 07.2 · 07.3 → 07.4 → 07.5 → 07.6. 테이블과 배포 설정이 바뀌는 07.4~07.6은 12/5 정식 배포 뒤에 머지한다. 07.4·07.5는 커서 케이스 표가 길면 `/tdd`에서 나눌지 다시 본다.

### 정한 것 (2026-12-04)
1. 범위는 수집과 저장까지다. 공고 상세 API에 내려주기, 회사와 비교하기, 화면은 FR-BID-06 (지은).
2. 쪼개기: 사전규격 수집(DATA-09)과 같은 6개. 지역과 면허는 세부를 나누지 않는다 (지은).
3. 이미 모은 공고의 제한도 최근 3개월을 한 번 받는다. 호출은 오퍼레이션마다 120~130번으로 어림한다 (지역 30일 39,667행 실측에서 계산, 6일 창마다 쪽 올림 포함. 한도는 오퍼레이션마다 하루 1,000번) (지은).
4. 공고 수집과 따로 2시간마다 돈다. 한쪽이 실패해도 다른 쪽에 영향이 없다 (지은). 한 회차는 오퍼레이션마다 최대 474행이라 호출 1번씩이다 (10/16 샘플을 회차로 나눠 셈).
5. 이력은 `collect_log`에 `job_type`='BID_LIMIT' 한 종류다. 지역과 면허를 **둘 다 받은 뒤** 저장하고, 둘 다 되어야 SUCCESS다. 한쪽이라도 실패하면 그 회차는 FAILED이고 다음 회차가 둘 다 다시 받는다 (지은).
6. 다시 받은 공고 차수의 제한이 저장된 것과 다르면 그 공고 차수의 옛 행을 지우고 새로 넣는다. 같으면 건드리지 않는다. 비교하는 것은 `collected_at`을 뺀 저장 칸 전부이고 받은 순서는 보지 않으며 NULL끼리는 같다. 없어진 제한이 남으면 자격 검사가 틀리기 때문이다 (지은). 한 공고 차수의 행은 등록 시각이 모두 같아 한 회차에 함께 온다 (하루치 용역 504묶음 모두). 쪽을 넘기는 사이 새 공고가 등록돼 일부만 받더라도, 다음 회차가 30분 겹쳐 다시 받으면서 바로잡는다. 받은 행 수가 1쪽 `totalCount`보다 모자란 경우는 저장하기 전에 07.2의 7번이 실패로 막는다. 다음 회차가 바로잡는 것은 행 수는 맞지만 쪽 사이에 공고가 끼어든 경우다.
7. 공고가 아직 `bid_notice`에 없어도 저장한다. 외래 키를 걸지 않고 공고번호와 차수만 적는다 (`bid_notice.prev_bid_no`와 같은 방식) (지은).
8. 제한은 차수마다 따로 저장하고 앞 차수에서 복사하지 않는다. 같은 날 정정된 공고 12건 중 1건은 지역이 달라졌다 (R26BK01775758: 000 `경상남도 밀양시` → 001 `경상남도`).
9. 면허 코드가 숫자 4자리가 아니거나 없으면 `license_code`는 NULL, `license_name`은 받은 글자 그대로 두고 행은 저장한다. 제한이 있다는 사실이 사라지면 지원할 수 없는 공고를 가능으로 알릴 수 있다 (지은). 하루치 용역 722행에는 이런 행이 없었다.
10. 대신 인정하는 업종(`permsnIndstrytyList`)은 받은 글자 그대로 한 칸에 둔다. 나누기는 FR-BID-06 (지은).
11. 건수는 공고 차수마다 1건이고 지역과 면허를 따로 세어 더한다. 새로 생긴 것이 신규, 통째로 바뀐 것이 변경이다 (지은). 둘 다 새로 온 공고 차수는 신규 2건이다. `failed_count`만 행 수다: 필수값이 없어 저장하지 않은 행 하나가 1이다.
12. 앱을 켜면 공고·사전규격처럼 바로 한 회차를 받는다 (지은).
13. 원문 JSON은 저장하지 않는다. 쓰는 필드는 모두 칸이 있고, 남는 `indstrytyMfrcFldList`는 하루치 용역에서 모두 빈 값이다. 두 테이블에 `raw_json`이 없는 것이 공고·사전규격과 다르다.
14. 앞 요구사항 규칙을 그대로 쓴다: 구간 계산·30분 겹침·31일 상한·이력 없으면 WARN만(DATA-01 정한 것 4~6번, `CollectRangeCalculator`), 6일 창(DATA-01.3), 재시도 5·15·45초와 22(DATA-05 정한 것 2~4번), 이력 쓰는 규칙(DATA-05.1·05.5), 서비스키·주소·타임아웃(입찰공고 서비스와 같음).
15. 공고 수집 코드는 고치지 않고 제한 전용 클래스를 새로 만든다 (DATA-09 정한 것 5번과 같음). 예외는 이력 종류를 더하는 곳(`CollectJobType`, `CollectLogMapper`에 마지막 BID_LIMIT 성공 끝을 읽는 메서드 추가(기존 두 메서드는 그대로), `CollectLogCleanupRunner`의 조건, 관리자 이력의 종류 거르기)이다.
16. 제한 행이 없는 공고가 「제한 없음」인지 「아직 안 받음」인지는 수집 이력으로 가른다. 공고의 등록 시각(`bid_notice.registered_at`)이 `BID_LIMIT` SUCCESS 행의 구간(`range_start`~`range_end`) 안이면 받은 것이고, 밖이거나 등록 시각이 비었으면 아직 모르는 것이다. 제한 행의 등록 시각이 공고와 같아서(10/16 샘플, 「확인 필요」 참고) 새 칸을 두지 않는다. 가르는 코드와 「확인 필요」로 보이기, 필수값이 없어 저장하지 못한 행이 있는 공고는 FR-BID-06 (지은, #647 예진 리뷰 참고 4).

### FR-DATA-07.1 제한 Client: 요청·응답
- 1. 요청 주소는 입찰공고 서비스 주소 + `/getBidPblancListInfoPrtcptPsblRgn`(지역) 또는 `/getBidPblancListInfoLicenseLimit`(면허), 파라미터는 `type=json`·`numOfRows`·`pageNo`·`inqryDiv=1`·`inqryBgnDt`·`inqryEndDt`(`YYYYMMDDHHMM`)·`ServiceKey`. 서비스키는 한 번만 인코딩되어 `%25`가 없다.
- 2. 샘플 p1을 파싱하면 지역은 `totalCount` 1721·999행, 면허는 1639·999행이고 둘 다 `resultCode` `00`이다.
- 3. 한 행은 받은 필드 그대로(문자열, `null`은 `null`)다. 예: 지역 R26BK01773383 `000` `lmtSno` `1` `부산광역시`, 면허 같은 공고의 첫 행 `lmtGrpNo` `1` `lmtSno` `1` `폐기물중간처분업(지정폐기물외 폐기물-소각전문)/1257` `[폐기물종합처분업/1143]`. 거르기와 정제는 07.3.
- 4. `resultCode`가 `00`이 아니면 코드·메시지가 든 예외이고 22를 구분할 수 있다. 바깥이 `nkoneps.com.response.ResponseError`인 `07`(샘플 `getBidPblancListInfoServc__error-07-range-31d.json`)과 포털 관문 XML 오류도 그 코드가 든 예외다.
- 5. HTTP 2xx 아님·타임아웃·JSON 아님·`header`나 `body` 없음(`00`일 때)은 호출 예외다.
- 6. `items`가 없음·`[]`·`""`·`null`이면 빈 목록, 객체 1개면 1행 목록이다.
- 7. 서비스키가 없거나 비거나 공백뿐이면 부르기 전에 설정 예외다. 예외 메시지와 원인에 키 값이 없다.

### FR-DATA-07.2 끝 페이지까지 받기
- 1. 지역과 면허 각각 `numOfRows=999`로 1쪽을 받고 쪽 수 = 1쪽 `totalCount` ÷ 999 올림. 0 → 1회·빈 목록, 999 → 1회, 1,000 → 2회. 샘플로는 지역 2회 1,721행, 면허 2회 1,639행.
- 2. 구간이 6일보다 길면 6일 창으로 나눠 오래된 창부터 받아 합친다 (앞 창 끝 = 뒤 창 시작). 6일은 한 창, 12일은 두 창. 경계의 같은 행이 두 창에 오면 두 번 들어 있는 그대로 돌려준다 (중복은 07.4).
- 3. 지역을 끝까지 받은 뒤 면허를 받는다. 어느 쪽이든 실패하면 받은 것을 모두 버리고 같은 예외를 던지며 남은 쪽·창·오퍼레이션은 부르지 않는다.
- 4. 호출 예외 한 번 뒤 성공하면 재시도 1이고 받은 쪽은 다시 부르지 않는다. 4번 모두 실패하면 마지막 예외, 재시도 합 3을 읽을 수 있다. 22는 재시도 없이 그대로 던진다.
- 5. 한 공고의 행이 두 쪽에 나뉘어도(샘플 면허 R26BK01776565 `000`) 빠짐없이 합쳐진다.
- 6. 결과에 호출 횟수(지역 + 면허)가 있고 재시도는 따로 센다.
- 7. 한 창에서 끝 페이지까지 받은 행이 1쪽 `totalCount`보다 적으면 호출 예외를 던지고 3번처럼 모두 버린다. 다시 부르지 않고 다음 회차가 같은 구간을 다시 받는다. 일부만 받아 저장하면 07.4가 멀쩡한 제한을 지우기 때문이다 (12/04 지은). 많으면 그대로 둔다.

### FR-DATA-07.3 정제
- 1. `bsnsDivNm`(앞뒤 공백 제거)이 `용역`인 행만 남긴다. 샘플 지역 1,721행 → 424행, 면허 1,639행 → 722행. `물품`·`공사`와 빈 값은 버리고 건너뜀으로 세지 않는다.
- 2. 지역: 공고번호·차수·순번(`lmtSno`)·지역 이름(`prtcptPsblRgnNm`)·등록 시각(`rgstDt`). 예: R26BK01773383 · `000` · 1 · `부산광역시` · 2026-10-16T08:23:11. 지역 이름은 시·도, 시·군·구, 읍·면·동을 나누지 않고 그대로 둔다 (D-68).
- 3. 면허: 공고번호·차수·묶음(`lmtGrpNo`)·순번·코드·이름·대신 인정하는 업종·등록 시각. `lcnsLmtNm`은 마지막 `/`에서 나눈다. `공공하수도 관리대행업(공공하수도-10,000㎥/일 이상)/7437` → 코드 `7437`, 이름 `공공하수도 관리대행업(공공하수도-10,000㎥/일 이상)`. `정보통신공사업/0036` → 코드 `"0036"` (앞 0 유지).
- 4. `/9999` → 코드 `9999`, 이름 NULL (샘플 R26BK01765444 `000`).
- 5. 코드가 숫자 4자리가 아니면 코드 NULL, 이름은 받은 글자 그대로다: `가나다` → `가나다`, `가나다/` → `가나다/`, `가나다/12` → `가나다/12`, `가나다/12345` → `가나다/12345`. 코드 앞뒤 공백은 지우고 본다 (`가나다/ 0036 ` → 코드 `0036`, 이름 `가나다`). 빈 값이면 코드·이름 모두 NULL이고 행은 남는다 (정한 것 9번).
- 6. `permsnIndstrytyList`는 그대로(샘플 최대 667자), `""`는 NULL.
- 7. 어느 공고의 몇 번째 제한인지 모르면 "필수값 없음"으로 표시하고 예외는 없다: 공고번호·차수·순번 중 하나가 비거나 순번이 숫자가 아님, 면허는 묶음도 같음. 지역 이름이 빈 행은 NULL로 남긴다 (9번과 같은 이유).
- 8. 등록 시각은 `G2bValues` 날짜 규칙 그대로(틀리면 그 칸만 NULL, 시간대 변환 없음). 시스템 시간대가 UTC여도 결과가 같다.
- 9. 샘플 용역 행(지역 424, 면허 722)이 모두 예외와 필수값 없음 없이 조립된다.

### FR-DATA-07.4 저장
- 1. 새 테이블 `bid_region_limit`(유일: 공고번호·차수·순번)과 `bid_license_limit`(유일: 공고번호·차수·묶음·순번). 외래 키 없음. `collected_at`은 주입한 시계(KST)이고 새로 넣거나 바꾼 때만 적는다. 대신 인정하는 업종은 `TEXT`(667자 저장 확인), 면허 이름은 300자, 지역 이름은 100자, 면허 코드는 문자열(`VARCHAR(20)`, `company_license.license_code`와 같음)이다.
- 2. 빈 DB에 샘플 용역 행을 저장하면 지역 424행·면허 722행, 신규 504(지역 206 + 면허 298)·변경 0. 코드 `0036`인 행을 저장한 뒤 읽으면 `"0036"`이다 (앞 0 유지).
- 3. 같은 목록을 다시 저장하면 신규 0·변경 0이고 행과 `collected_at`이 그대로다. 받은 순서만 달라도 같다.
- 4. `서울특별시`·`경기도`가 저장된 공고 차수가 `서울특별시`만 오면 그 차수의 지역은 1행이 되고 변경 1. 행이 늘거나 값이 바뀌어도 변경 1. 면허도 같다 (대신 인정하는 업종만 바뀌어도 변경 1).
- 5. 지역만 바뀐 공고는 면허 행을 건드리지 않는다. 이번 목록에 없는 공고 차수의 행도 그대로다.
- 6. 같은 공고의 새 차수 001은 신규이고 000 행은 그대로다 (R26BK01775758).
- 7. `bid_notice`에 없는 공고번호도 저장된다.
- 8. 필수값 없는 행은 저장하지 않고 공고번호와 함께 WARN, 건너뜀 1. 같은 목록의 다른 행은 저장된다. 코드나 지역 이름이 NULL인 행은 저장되고 같은 목록을 다시 저장하면 변경 0이다. 한 목록 안에서 같은 순번이 두 번 오면 나중 값이 남고 신규는 그 공고 차수 1건이다.
- 8-1. 공고번호·차수는 있는데 순번(면허는 묶음도)이 빈 행이 섞인 공고 차수는 그 종류(지역이나 면허)를 이번에 바꾸지 않는다. 옛 행은 그대로이고, 처음 오는 공고 차수면 그 종류를 저장하지 않는다. 빈 행은 건너뜀으로 센다. 받은 목록이 다 온 것이 아니라서 멀쩡한 제한을 지우지 않기 위해서다 (12/05 지은, 정한 것 9번과 같은 이유). 같은 저장이 같은 공고 차수를 동시에 바꿔 한쪽이 유일 키 예외로 실패하는 것은 그대로 둔다. 그 회차는 FAILED이고 다음 회차가 다시 받는다 (12/05 지은).
- 9. 지역과 면허를 한 트랜잭션으로 저장한다. 면허 저장이 DB 예외면 지역도 바뀌지 않고, 통째로 바꾸는 중의 예외에도 옛 행이 남는다.
- 10. 03-ERD에 두 테이블을 넣는다. 이미 만든 DB는 `schema.sql`을 한 번 더 돌린다는 안내를 `로컬-실행-초기-적재.md`에 더한다.

### FR-DATA-07.5 한 회차 실행 + 2시간마다
(마지막 BID_LIMIT SUCCESS 끝 12:00, 시계 14:00 KST, 가짜 Client 샘플, H2)
- 1. Client를 부를 때 BID_LIMIT RUNNING 행(구간 11:30~14:00)이 이미 있고, 끝나면 같은 행이 SUCCESS가 되어 신규·변경·실패(건너뜀) 건수·재시도·끝 시각이 들어간다. 0건도 SUCCESS.
- 2. 마지막 끝은 BID_LIMIT SUCCESS만 본다. 시스템 시간대가 UTC여도 구간은 KST다 (UTC 05:00 = KST 14:00 → 11:30~14:00). 구간이 비면 부르지 않는다. BID·PRE_SPEC SUCCESS만 있으면 부르지 않고 이력도 쓰지 않고 WARN.
- 3. 면허 호출이 재시도를 다 쓰고 실패하면 지역을 받았어도 저장하지 않고 FAILED(`retry_count` 3, `error_code` NULL, 건수 0), 같은 예외를 던진다. 다음 회차는 같은 12:00에서 시작한다.
- 4. 22는 호출 1번, 재시도 0, FAILED `error_code` `22`. 저장 DB 예외는 FAILED·건수 0·제한 행 변화 없음. 이력 쓰기가 실패하면 DATA-05.5와 같다: RUNNING을 못 쓰면 Client를 부르지 않고 예외, SUCCESS로 못 바꾸면 구간을 담은 ERROR 로그 뒤 예외(행은 RUNNING), FAILED로 못 바꾸면 원래 예외를 던지고 기록 예외를 덧붙인다. 메시지 없는 예외는 클래스 짧은 이름을 적는다.
- 5. 같은 구간을 두 번 실행하면 이력 두 행, 제한 행 수는 같고 두 번째 신규·변경 0.
- 6. 공고·사전규격 회차가 실패해도 제한 회차는 실행된다. 반대도 같다.
- 7. 2시간마다: cron `0 0 0/2 * * *`, `Asia/Seoul`, `collect.schedule.enabled`가 꺼지면 빈이 없다. 회차 예외는 스케줄러가 잡아 WARN 한 줄을 남긴다.
- 8. 앱 시작 직후 한 회차: 같은 설정이 켜져 있으면 순서 번호 7로 돈다. 기존 번호(정리 1, 공고·사전규격 초기 적재 2·3, 공고·사전규격 바로 한 회차 4·5)는 바꾸지 않는다 (6은 07.6). 예외여도 앱 시작은 계속되고 ERROR 한 줄.
- 9. `collect_log.job_type` CHECK가 `BID`·`PRE_SPEC`·`BID_LIMIT`을 받고 다른 값(`XXX`)은 막는다 (H2). 이미 만든 DB에서 CHECK를 바꾸는 `ALTER TABLE`을 `로컬-실행-초기-적재.md`에 적고, 로컬 MySQL 8에서 한 번 돌려 본다. 안 돌리면 제한 수집만 실패하고 공고·사전규격은 그대로다. 03-ERD의 `collect_log` 설명과 `schema.sql`의 `job_type` 주석에도 `BID_LIMIT`을 더한다.
- 10. 앱을 다시 켜면 남은 BID_LIMIT RUNNING도 FAILED로 정리된다.
- 11. 관리자 수집 이력(`GET /api/admin/collect-logs`)에서 `jobType=BID_LIMIT`으로 거를 수 있고, 거르지 않으면 함께 나온다. 07·`ADMIN.md`의 종류 목록과 API 설명 문구에 더한다. 기존 관리자 테스트는 고치지 않고 새 테스트만 더한다.

### FR-DATA-07.6 초기 적재
- 1. BID_LIMIT SUCCESS가 없으면 `InitialLoadRangeCalculator`의 3구간을 오래된 것부터 하나씩 받아 저장하고, 모두 성공하면 SUCCESS 한 행(첫 구간 시작 ~ 마지막 구간 끝, 건수·재시도 합). 받기 전에 전체 구간의 RUNNING 한 행을 쓰고 같은 행을 바꾼다. 이력 쓰기가 실패할 때는 07.5의 4번과 같다.
- 2. BID·PRE_SPEC SUCCESS가 이미 있어도 BID_LIMIT SUCCESS가 없으면 받는다 (12/5 배포 서버가 이 경우).
- 3. BID_LIMIT SUCCESS가 있으면 부르지 않고 INFO, 결과는 모두 0. FAILED·RUNNING만 있으면 이력 없음으로 본다.
- 4. 두 번째 구간이 재시도를 다 쓰거나 22로 실패하면 세 번째는 부르지 않고 FAILED(메시지 맨 앞에 실패한 구간), 첫 구간 데이터는 남는다. 다시 실행하면 처음부터 받고 행 수는 늘지 않는다.
- 5. 전용 설정 `collect.initial-load.limit.enabled`가 꺼져 있으면(기본) 빈이 없다. 켜면 앱 시작 때 한 번, 순서 번호 6으로 돈다 (공고·사전규격 바로 한 회차 5 다음, 제한 바로 한 회차 7 앞). 실패해도 앱 시작은 계속되고 ERROR 한 줄.
- 6. 이 설정만 켜져 있어도 남은 RUNNING 정리가 돈다.
- 7. `deploy/compose.yml`에 공고·사전규격 초기 적재와 같은 방식으로 `COLLECT_INITIALLOAD_LIMIT_ENABLED: ${COLLECT_ENABLED:-true}`를 넣는다.
- 8. `로컬-실행-초기-적재.md`에 켜는 방법을, `배포.md`에 테이블 만들기와 CHECK 변경을 **새 앱보다 먼저** 하라는 안내를 적는다.

### 범위 밖
- 공고 상세 API에 제한 내려주기, 회사 프로필과 비교, 「제한 없음」과 「아직 안 받음」을 가르는 코드(방법은 정한 것 16번), 묶음의 뜻(묶음 안은 모두 필요, 묶음끼리는 하나만으로 보이지만 확인하지 않음), 대신 인정하는 업종 나누기, 정정 차수에 제한이 없을 때 → FR-BID-06
- 한 공고 차수의 제한이 나라장터에서 통째로 없어졌을 때 옛 행 지우기 (받은 목록에 그 공고가 없어 알 수 없다)
- 물품·공사 공고의 제한, 3개월 이전, 강제로 다시 적재하기
- 공고·사전규격·제한 수집 코드 합치기, 공고 없는 제한 행 지우기, 앱 시작을 막지 않는 초기 적재
- 관리자 이력 화면의 종류 이름 → FR-ADMIN-01 화면 (예진)

### 확인 필요
- 3개월 적재의 호출 수와 걸리는 시간, 행 수 (07.6 로컬 리허설에서 잰다). 적재하는 날은 배포 서버와 로컬이 같은 키를 쓴다.
- 면허 제한도 6일 구간으로 조회되는지 (07.6 로컬 리허설에서 본다. 기간 실측은 지역 제한뿐이다: 31일 `07`, 6일 정상, `api-notes.md` 6장).
- 3개월 전체에서도 한 공고 차수의 등록 시각이 모두 같은지, 지역 이름·면허 이름의 최대 길이 (하루치 전체 최대 20자·36자, 공식 업종 이름 최대 104자).
- 정정된 차수에 제한이 늘 다시 오는지. FR-BID-06 `/req` 전에 센다.
- 참고 (FR-BID-06이 쓸 것): 공고의 `indstrytyLmtYn`은 면허 제한 행이 있는지와 100건 모두 일치했다. 지역 판단 기준 `rgnLmtBidLocplcJdgmBssNm`은 지역 제한이 있는 45건 중 15건에서 비어 있어 제한이 있는지 알 수 없다. 제한 행의 등록 시각은 공고의 등록 시각과 같았다 (면허 58건, 지역 45건. 10/16 샘플).
- 같은 구간을 두 번 받으면 신규·변경이 0인지 (07.6 리허설, MySQL).
- 더미 DB(`db/dummy-data.sql`)에는 BID_LIMIT 이력이 없어 초기 적재 설정을 켜면 실제로 3개월을 받는다.
- 22·30 응답 모양 (DATA-01과 같음, 미실측).

## FR-DATA-06 변경 내역 계산 (#683)

상위: `features.md` 4-B (Must, 백, 2차, WBS 5.2.7). `/req` 2026-12-04 방지은. 범위: **같은 공고번호의 앞뒤 차수를 비교해(입찰마감·개찰일시·금액·공고명·첨부) 달라진 것을 `bid_change`에 저장하고, 공고번호로 꺼내는 매퍼까지.** 조회 API `GET /api/bids/{bidNo}/changes`와 「변경됨」 배지는 FR-BID-05, 알림은 FR-NOTI-01 몫이다. 근거: `api-notes.md` 5장 3번·6장, `docs/samples/bid/`의 용역 공고 샘플 (앞뒤 차수가 모두 있는 공고 3개).

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-DATA-06.1 | 두 차수 비교: 달라진 항목만 돌려주기 (DB 없음) | 백 | - | M | #684 |
| FR-DATA-06.2 | `bid_change` 테이블, 공고번호 하나의 변경을 저장하고 꺼내기 | 백 | 06.1 | M | #685 |
| FR-DATA-06.3 | 공고 하나 계산: DB의 차수를 읽어 짝을 맞추고 비교해 저장 | 백 | 06.1·06.2 | M | #686 |
| FR-DATA-06.4 | 공고를 받은 뒤 자동으로 계산 (2시간마다, 초기 적재) | 백 | 06.3 | S | #687 |
| FR-DATA-06.5 | 이미 저장된 공고 모두 계산: 설정을 켜면 앱 시작 때 한 번 | 백 | 06.3 | M | #689 |

구현 순서: 06.1 → 06.2 → 06.3 → 06.4 · 06.5. 새 테이블이 생기는 06.2부터는 12/5 정식 배포 뒤에 머지한다.

### 정한 것 (2026-12-04)
1. 범위는 저장과 매퍼 조회까지다 (지은).
2. 비교 항목이 하나도 달라지지 않은 변경공고는 `bid_change`에 행을 만들지 않는다. 샘플의 변경 4번 중 3번이 이렇다 (R26BK01774641 000→001, R26BK01774687 000→001·001→002). 변경공고가 왔다는 사실은 `bid_notice`의 차수로 안다 (지은).
3. 이미 저장된 공고도 모두 계산한다. 조달청을 부르지 않고 DB의 차수끼리 비교한다 (지은).
4. 취소 차수(`status` = CANCELED, 02.2)는 앞으로도 뒤로도 비교에 쓰지 않는다. 취소는 이미 있는 상태로 보인다. 취소공고는 마감이 비어 와서 비교하면 「마감 10/20 → 없음」이 생긴다 (지은).
5. 비교했는지를 따로 적지 않는다. 이번에 받은 공고번호는 매번 모든 차수를 다시 비교하고, 결과가 저장된 것과 다를 때만 바꾼다. 같은 차수가 값이 바뀌어 다시 와도, 앞 차수가 나중에 들어와도, 실패한 뒤 다시 해도 같은 코드로 맞춰진다 (지은).
6. 한 행은 달라진 항목 하나다: 공고번호, 뒤 차수, 앞 차수, 종류, 앞 값, 뒤 값, 변경 시각. 첨부는 파일마다 한 행이다 (지은).
7. 종류는 7개이고 이 순서로 늘어놓는다: `CLOSE_AT`·`OPEN_AT`·`ESTIMATED_PRICE`·`BUDGET_AMOUNT`·`TITLE`·`ATTACHMENT_REMOVED`·`ATTACHMENT_ADDED`.
8. 값은 문자열로 저장한다: 일시 `2026-10-20T10:00:00` (KST, 초가 0이어도 초까지 쓰고 시간대 표시는 없음), 금액은 쉼표 없는 원 단위 정수 `1401818182`, 공고명과 파일 이름은 그대로. 없는 값은 NULL이다. 화면에 보일 모양(`+09:00`, 항목 이름)은 FR-BID-05가 정한다.
9. 비교할 짝은 취소를 뺀 차수를 차수 순서로 세웠을 때 바로 앞에 있는 것이다. DB에 000·002만 있으면 002를 000과, 000 → 001(취소) → 002면 002를 000과 비교한다. 앞이 없으면 행이 없다. 빠진 차수에서 바뀐 것은 다음 차수의 변경에 합쳐 보인다 (지은).
10. 금액은 추정가격과 배정예산을 따로, 저장된 값 그대로 비교한다. 빈 값 → 금액, 1원 → 5천만 원도 변경이다. 1원을 어떻게 보일지는 여기서 정하지 않는다 (지은).
11. 앞뒤 차수 모두 `close_at`과 `open_at`이 같으면(둘 다 NULL인 것도 같다) `CLOSE_AT` 행은 만들지 않고 `OPEN_AT`만 만든다. 입찰마감이 비면 개찰일시를 `close_at`에 넣으므로(04) 같은 변경이 두 줄이 되기 때문이다. 마감이 빈 공고는 샘플 100건 중 15건이다 (취소 2건 포함) (지은). 마감 알림은 `OPEN_AT`도 같이 봐야 한다 (FR-NOTI-01).
12. 첨부는 파일 이름으로만 비교한다. 순서와 주소는 보지 않는다. 주소에는 차수 번호가 들어 있어 같은 파일도 늘 다르다. 주소가 있는 첨부만 세고(03.5와 같음) 이름이 빈 것은 뺀다. 앞뒤 공백은 지우고 대소문자는 구분한다. 한 차수에 같은 이름이 두 번 있으면 하나로 본다.
13. 변경 시각은 뒤 차수의 `registered_at`이다 (`api-notes.md` 6장). 비어 있으면 NULL이다.
14. 공고 하나의 계산이 실패하면 그 공고만 건너뛰고 공고번호가 든 ERROR 로그를 남긴다. 나머지 공고는 계속하고 수집은 성공이다. 실패한 공고는 조달청 목록에 다시 올 때 계산되고, 안 오면 06.5를 다시 돌려 채운다 (지은). 취소 반영(02.2)이 실패하면 수집이 실패하는 것은 지금 그대로다.
15. 첫 계산은 설정을 켜면 앱 시작 때 한 번 돈다. 평소에는 꺼 둔다 (지은). 설정을 켜 둔 채 앱을 다시 시작하면 매번 모든 공고를 다시 계산하므로, 공고 초기 적재가 쓰는 `COLLECT_ENABLED`와 따로 둔다.
16. 이미 있는 저장 코드(`BidNoticeSaver`), `bid_notice`, 상세의 첨부 읽기(`BidAttachmentReader`)는 고치지 않는다. 상세의 첨부 읽기는 원문이 깨지면 빈 목록을 주므로(03.5) 그대로 쓰면 「첨부가 모두 빠짐」이 된다. 그래서 깨지면 예외를 내는 읽기를 새로 만든다.

### FR-DATA-06.1 두 차수 비교
입력은 앞 차수와 뒤 차수의 마감·개찰·추정가격·배정예산·공고명·첨부 파일 이름 목록, 출력은 달라진 항목(종류·앞 값·뒤 값) 목록이다.
- 1. R26BK01736987 000→001: `CLOSE_AT` `2026-10-20T10:00:00` → `2026-11-11T10:00:00`, `OPEN_AT` `2026-10-20T11:00:00` → `2026-11-11T11:00:00`. 금액과 공고명 항목은 없다.
- 2. 같은 공고의 첨부(6개 → 4개)는 `ATTACHMENT_REMOVED` 3건(앞 값 = 파일 이름, 뒤 값 NULL)과 `ATTACHMENT_ADDED` 1건(앞 값 NULL, 뒤 값 = 파일 이름)이다. 빠진 것은 앞 차수의 첨부 순서, 더해진 것은 뒤 차수의 첨부 순서다.
- 3. R26BK01774641 000→001(첨부 순서만 다름)과 R26BK01774687 000→001·001→002는 빈 목록이다.
- 4. 추정가격만 다르면 `ESTIMATED_PRICE` 한 건, 배정예산만 다르면 `BUDGET_AMOUNT` 한 건, 둘 다 다르면 두 건이다. 값은 `1401818182`처럼 쉼표가 없다.
- 5. NULL → 50,000,000, 50,000,000 → NULL, 1 → 50,000,000은 변경이고 없는 쪽은 NULL이다. NULL → NULL은 변경이 아니다. 일시도 같다.
- 6. 공고명이 다르면 `TITLE` 한 건이고 앞뒤 공고명 그대로다.
- 7. 앞뒤 모두 마감 = 개찰이고 10/20 11:00 → 11/11 11:00이면 `OPEN_AT` 한 건뿐이다. 앞은 마감 10:00·개찰 11:00이고 뒤는 둘 다 11:00이면 `CLOSE_AT` `10:00` → `11:00` 한 건이다. 앞이 둘 다 NULL이고 뒤가 둘 다 11:00이면 `OPEN_AT` NULL → `11:00` 한 건이다. 앞이 둘 다 11:00(마감이 비어 개찰일시로 채운 경우)이고 뒤가 마감 10:00·개찰 12:00이면 `CLOSE_AT` `11:00` → `10:00`과 `OPEN_AT` `11:00` → `12:00` 두 건이다. 사이트가 마감으로 보여 준 시각과 비교하는 것이라 원문의 빈 마감은 가르지 않는다.
- 8. 첨부 이름의 앞뒤 공백만 다르면 변경이 아니고 대소문자가 다르면 빠짐 1·더해짐 1이다. 이름이 빈 첨부는 세지 않는다. 같은 이름이 두 개에서 한 개가 되면 변경이 아니다.
- 9. 모든 항목이 달라지면 정한 것 7번의 순서로 나온다.

### FR-DATA-06.2 테이블과 저장
- 1. 새 테이블 `bid_change`: `id`, `bid_no`(`bid`를 가리키는 외래 키, `ON DELETE CASCADE`), `bid_ord`(뒤 차수), `prev_bid_ord`(앞 차수), `change_type`(7개만 받는 CHECK), `old_value`·`new_value`(500자, NULL 가능), `changed_at`(NULL 가능). `(bid_no, bid_ord)` 인덱스. 없는 종류(`XXX`)는 막고, `bid` 행을 지우면 그 공고의 변경 행도 없어진다 (H2).
- 2. R26BK01736987의 변경 6건(마감 1·개찰 1·빠짐 3·더해짐 1)을 저장하고 공고번호로 꺼내면 차수 `001`·앞 차수 `000`·종류·앞뒤 값·변경 시각 2026-10-16T11:26:20이 그대로 나온다.
- 3. 꺼내는 순서는 뒤 차수 오름차순, 같은 차수에서는 저장한 순서다 (`'009'` 다음 `'010'`).
- 4. 다른 목록을 다시 저장하면 옛 행이 없어지고 새 목록만 남는다. 빈 목록이면 그 공고의 행이 모두 없어진다.
- 5. 같은 목록을 다시 저장하면 행을 건드리지 않는다 (`id`가 그대로다). 같은 목록은 뒤 차수·앞 차수·종류·앞뒤 값·변경 시각이 순서까지 모두 같은 것이다. 하나라도 다르면 그 공고의 행을 모두 지우고 새로 넣는다.
- 6. 다른 공고번호의 행은 그대로다. 없는 공고번호는 빈 목록이다.
- 7. 저장은 한 트랜잭션이다. 새 행을 넣다가 DB 예외가 나면 옛 행이 그대로 남는다.
- 8. 03-ERD에 테이블을 넣고 테이블 수를 고친다. 「계산 테이블은 계산 시각을 둔다」·「금액은 BIGINT」와 다른 이유도 적는다: 달라졌을 때만 바꾸므로 계산 시각을 쓸 곳이 없고, 한 칸에 일시·금액·이름이 모두 들어가 문자열이다. 이미 만든 DB는 `schema.sql`을 한 번 더 돌린다는 안내를 `로컬-실행-초기-적재.md`에 더한다.

### FR-DATA-06.3 공고 하나 계산
(H2에 `bid_notice` 행을 넣고 공고번호 하나를 계산한다. 첨부 이름은 각 차수의 `raw_json`에서 새 읽기로 읽는다, 정한 것 12·16번)
- 1. R26BK01736987 000·001 → 06.2의 2번에 적은 6건이 저장된다.
- 2. R26BK01774641 000·001, R26BK01774687 000·001·002 → 행이 없다.
- 3. 세 차수가 모두 다르면 001은 000과, 002는 001과 비교한 행이 나온다.
- 4. 000·002만 있으면 002를 000과 비교하고 앞 차수가 `000`이다. 001만 있거나(R26BK01774291) 000만 있거나 공고가 없으면 행이 없고 예외도 없다. 차수가 하나뿐인 공고(대부분)는 잠그거나 `raw_json`을 읽기 전에 건너뛴다.
- 5. 000 → 001(CANCELED) → 002면 002를 000과 비교한 행만 있다. 000 → 001(CANCELED)이면 행이 없다.
- 6. 두 번 계산해도 행의 `id`가 그대로다. 002를 000과 비교해 저장한 뒤 001이 들어와 다시 계산하면 001 ↔ 000, 002 ↔ 001로 바뀐다.
- 7. 001의 마감이 11/11에서 11/18로 바뀌어 다시 저장된 뒤 계산하면 뒤 값이 11/18이다. 000과 같은 값이 되면 그 행이 없어진다.
- 8. `raw_json`을 읽지 못하면 예외이고 그 공고의 옛 행은 그대로다. 읽지 못한 첨부를 「모두 빠짐」으로 저장하지 않는다.
- 9. 같은 공고를 동시에 두 번 계산해도 행이 두 벌 생기지 않는다 (`bid` 행을 잠그고 차수를 읽는다. 06.4와 06.5가 겹칠 수 있다). 테스트는 잠금 → 읽기 → 저장의 호출 순서만 보고, 스레드 두 개로 겹쳐 돌리지는 않는다.

### FR-DATA-06.4 받은 뒤 자동으로 계산
(`BidRangeIngestor`에 잇는다. 2시간마다 도는 회차, 앱 시작 직후 한 회차, 공고 초기 적재가 모두 이 코드를 쓴다)
- 1. 한 구간의 저장과 취소 반영이 끝난 뒤 이번 목록의 공고번호마다 한 번씩 계산한다. 같은 공고번호가 여러 차수로 와도 한 번이다. 필수값이 없어 건너뛴 차수가 있어도 저장한 차수가 하나라도 있으면 계산하고, 모두 건너뛴 공고번호는 계산하지 않는다.
- 2. 000을 받은 회차 뒤 다른 회차에서 001을 받으면 그때 R26BK01736987의 6건이 생긴다.
- 3. 이번에 취소로 바뀐 차수는 비교에서 빠진다 (취소 반영 뒤에 계산하므로).
- 4. 공고 하나의 계산이 예외면 그 공고번호가 든 ERROR 한 줄을 남기고 나머지를 계산한다. 수집 이력은 SUCCESS이고 신규·변경·실패 건수와 결과 값은 계산이 없을 때와 같다.
- 5. 저장이나 취소 반영이 예외면 계산하지 않고 지금처럼 그 예외가 나간다.
- 6. 같은 구간을 두 번 받아도 `bid_change`가 같다.

### FR-DATA-06.5 이미 저장된 공고 모두 계산
- 1. 차수가 2개 이상인 공고번호만 골라 하나씩 계산한다. 취소 차수도 센다 (비교에서 빼는 것은 06.3). 조달청 Client는 부르지 않는다.
- 2. 샘플 102행을 저장한 DB에서 돌리면 대상은 3개 공고이고, 행은 R26BK01736987의 6건뿐이다. 다시 돌려도 같다.
- 3. 하나가 예외여도 나머지를 계산하고, 실패한 공고번호를 ERROR로 남긴다. 끝나면 대상·실패 공고 수를 INFO 한 줄로 남긴다.
- 4. 설정 `collect.bid-change.backfill.enabled`가 꺼져 있으면(기본) 빈이 없다. 켜면 앱 시작 때 한 번, 순서 번호 8로 돈다 (지금 있는 0~5와 FR-DATA-07의 6·7 다음). `collect.schedule.enabled`와 `COLLECT_ENABLED`는 보지 않는다. 실패해도 앱 시작은 계속된다.
- 5. `deploy/compose.yml`에 `COLLECT_BIDCHANGE_BACKFILL_ENABLED: ${BID_CHANGE_BACKFILL:-false}`를 넣는다.
- 6. `배포.md`와 `로컬-실행-초기-적재.md`에 순서를 적는다: 테이블 먼저 만들기 → 새 앱 → 설정 켜고 다시 시작 → INFO 줄 확인 → 설정 끄기.

### 범위 밖
- 조회 API·응답 모양·항목의 한글 이름·1원 표시·「변경됨」 배지·변경 없는 변경공고를 보이는 방법 → FR-BID-05
- 변경·취소 알림 → FR-NOTI-01
- 입찰 시작 시각, 계약 방법, 기관처럼 다섯 항목 밖의 비교
- 같은 이름으로 내용만 바꾼 첨부 (조달청 응답으로 알 수 없다), 이름이 빈 첨부가 늘거나 준 것
- 재공고(새 공고번호)와 이전 공고의 비교 (FR-DATA-02 정한 것 1번)
- 지역·면허 제한의 변경. FR-DATA-07도 차수마다 따로 저장할 뿐 앞뒤를 비교하지 않아, 제한만 바뀐 정정공고는 변경 행이 없다. 보여 줄지는 FR-BID-05 `/req`에서 정한다

### 확인 필요
- 배포 DB에서 차수가 2개 이상인 공고 수와 06.5에 걸리는 시간 (06.5 로컬 리허설에서 잰다).
- 파일 이름의 최대 길이 (500자 칸, 06.5 리허설에서 본다. 넘으면 그 공고만 실패로 남는다).
- 변경공고 중 `bid_change`에 행이 없는 비율 (샘플은 4번 중 3번). FR-BID-05 `/req` 전에 센다.

## FR-DATA-10 사전규격 → 본공고 연결 (#838)

상위: `features.md` 4-B (Must, 백·프론트, 2차). `/req` 2026-12-07 방지은. 범위: **백엔드 몫 — 본공고 상세의 「사전규격 ○일 먼저 공개」 값, 찜한 사전규격에 본공고가 나오면 같은 찜으로 이어 붙이고 보드를 옮기기, 찜 목록·보드에서 카드 한 장으로, 찜 목록 「사전규격에서 넘어옴」 표시와 맨 앞 정렬.** 화면 문구(「찜해둔 사전규격이 본공고로 나왔습니다」)·배치·「○일 먼저」 글자는 예진 몫(화면 세부 FR-DATA-10.6·10.7, 2026-12-08), 연결 알림은 FR-NOTI-01. 근거: D-09, D-27 2번, D-30 2·7번, DATA-09 정한 것 4·9번, `api-notes.md` 사전규격 실측(1:N, 간격 중앙값 4일·최대 53일), 샘플 R26BK01736987·R26BD00271850·R26BD00271676.

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-DATA-10.1 | 본공고 상세에 「사전규격 ○일 먼저 공개」 값 | 백 | - | S | #839 |
| FR-DATA-10.2 | 연결 서비스: 찜한 사전규격 행에 본공고 `bid_no` 채우기 + 보드 '사전규격' → '공고' | 백 | - | M | #840 |
| FR-DATA-10.3 | 연결 서비스 정기 실행 (2시간마다, 수집 뒤) | 백 | 10.2 | S | #841 |
| FR-DATA-10.4 | 찜 목록·보드·건수에서 연결된 행은 공고 카드 한 장 | 백 | 10.2 | M | #842 |
| FR-DATA-10.5 | 찜 목록 「사전규격에서 넘어옴」 값 + 맨 앞 정렬 | 백 | 10.4 | M | #843 |
| FR-DATA-10.6 | 공고 상세 「사전규격 ○일 먼저 공개」 칩 | 프론트 | 10.1, PRESPEC-01.7 | S | #908 |
| FR-DATA-10.7 | 찜 목록 「본공고가 올라왔습니다」 줄과 「사전규격에서 넘어옴」 칩 | 프론트 | 10.5 | S | #909 |

구현 순서: 10.1 → 10.2 → 10.4 → 10.5 → 10.3. 밀리면 10.5부터 뺀다 (연결·보드 이동은 동작한다).

### 정한 것 (2026-12-07)
1. 찜했거나 맞춤에 뜬 사전규격에 본공고가 나오면 사전규격 목록(찜의 사전규격 카드·맞춤 사전규격·대시보드 「곧 나올 사전규격」)에서는 빠지고, 찜 목록에는 그 본공고가 맨 앞에 「사전규격에서 넘어옴」 표시와 함께 나온다. 서버는 같은 `watch` 행에 `bid_no`를 채우고(D-30 2번) 표시 값을 준다. 문구·배치는 화면 (지은).
2. 테이블·칼럼을 새로 만들지 않는다. 찜 연결은 `pre_spec.bid_notice_nos`(DATA-09가 저장·7일 다시 받기)로, 「○일 먼저」는 공고 `raw_json`의 `bfSpecRgstNo`로 찾는다 (지은).
3. 후보가 여럿이면(1:N) `bid`에 수집된 것 중 최초 차수(`000`) 공고일시가 가장 이른 공고 하나를 붙인다. 한 번 붙인 행은 다시 고르지 않는다 (지은).
4. 같은 회사가 그 본공고를 이미 따로 찜했으면(UK `(company_id, bid_no)`) 건너뛴다. 두 찜은 그대로라 그 경우만 카드가 두 장이다 (지은).
5. 보드는 `status`가 `PRE_SPEC`일 때만 `NOTICE`로 옮긴다. 이미 다른 칸이면 그대로 (지은).
6. 맨 앞 조건: 넘어온 찜(`bid_no`·`pre_spec_no` 둘 다 있음)이고 `status`가 `NOTICE`이고 포기하지 않았고 마감 전. 카드를 옮기거나 포기하거나 마감이 지나면 일반 정렬로 내려간다. 새 칼럼은 없다 (지은).
7. 찜하지 않은 사전규격의 본공고는 맞춤 공고 목록에서 따로 다루지 않는다 (지은).
8. 「○일 먼저」 = KST 날짜 차이(사전규격 `registered_at` 날짜 → 본공고 최초 차수 `noticed_at` 날짜). 정정돼도 바뀌지 않는다. 같은 날은 0, 음수·값 없음은 `null` (지은).
9. 7일 다시 받기 창이 지나 나온 본공고는 이번에 반영하지 않는다. 비율은 「확인 필요」 SQL로 센다 (지은).
10. 연결 알림은 FR-NOTI-01이 만든다. 연결 서비스는 새로 연결한 행 목록(`watchId`·`companyId`·`bidNo`·`preSpecNo`)만 돌려준다 (지은).
11. 연결된 찜을 해제하면 지금처럼 행 하나가 지워진다(카드 한 장, 해제 한 번) (지은).
12. 연결은 수집 회차와 따로 도는 작업이다. 공고·사전규격 수집 코드는 고치지 않는다 (DATA-09 정한 것 12번과 같음).
13. 찜할 때 이미 본공고가 나와 있던 사전규격도 다음 회차에 연결하고 「넘어옴」·맨 앞도 붙인다 (시연 예 R26BD00271850). 「찜 이후 나온 것만」 알림은 NOTI-01에서 거른다 (지은).
14. 상세 응답은 키 둘 `preSpecNo`·`preSpecLeadDays`. 번호는 `pre_spec`에 있으면 채우고, 일수는 계산 불가·음수면 `null` (번호만 남을 수 있음) (지은).
15. 후보의 000 공고일시가 같으면 공고번호 사전순 앞, 000 행이 없는 후보는 뺀다 (지은).
16. 보드의 연결 카드는 `targetType` BID에 `bidNoticeNo`·`preSpecNo` 둘 다 채운다 (PLAN-01.3 「공고 카드 `preSpecNo` null」의 예외, 정한 것: 다르게 하려면 말해 주세요).
17. 연결 알림(NOTI-01.2)은 10번의 반환 목록을 쓰지 않고 연결된 찜 행을 매번 훑는다 (NOTI-01 정한 것 11번). 반환 목록은 그대로 둔다 (지은 12/07).
- 정한 것 1번의 「빠진다·맨 앞」은 4번(충돌이면 두 장)·6번(조건부 맨 앞)을 따른다.

### FR-DATA-10.1 「사전규격 ○일 먼저 공개」 값
- 1. R26BK01736987(000 공고일시 2026-09-21, `bfSpecRgstNo` R26BD00271850, 사전규격 등록 2026-09-07) → 14. 001 정정(2026-10-16)이 있어도 14.
- 2. 23:59 등록 → 다음 날 00:01 공고는 1, 같은 날은 0 (KST 날짜).
- 3. `bfSpecRgstNo`는 000 행의 `raw_json`에서 읽는다. 각각 따로: 000 행 없음 → 둘 다 `null` / `bfSpecRgstNo` 없음·`""` → 둘 다 `null` / `pre_spec`에 없음 → 둘 다 `null` / `registered_at`·`noticed_at` `null` → 번호만, 일수 `null` / 일수 음수 → 번호만, 일수 `null`. 모두 200, 예외 없음.
- 4. `GET /api/bids/{bidNo}` 응답에 `preSpecNo`·`preSpecLeadDays` (정한 것 14번), 07에 적는다.
- 5. 기존 테스트 처리: 키가 20 → 22개가 되어 `BidDetailControllerTest`(키 개수·`new BidDetail(...)`)·`BidDetailTest`·`BidDetailServiceTest`(생성자)를 고친다. 요구사항 변경이라 **Red 커밋에서만**, 다른 확인 값은 그대로 (ADMIN.md 선례). 프론트 목 상수는 예진 몫.

### FR-DATA-10.2 연결 서비스
- 대상: `pre_spec_no`가 있고 `bid_no`가 NULL인 찜 행(모든 회사). 후보: 그 사전규격 `bid_notice_nos`를 쉼표로 나눈 번호(앞뒤 공백·빈 조각 건너뜀) 중 `bid`에 있는 것.
- 1. 후보 하나 → 그 행 `bid_no`를 채우고 `pre_spec_no`는 그대로.
- 2. 후보 여럿 → 정한 것 3·15번의 하나만. 예: R26BD00271676 6건 중 `bid`에 3건, 000 일시 A<B<C → A / A=B → 번호 앞 / 000 없는 후보는 제외.
- 3. `bid_notice_nos` NULL이거나 후보가 모두 `bid`에 없음 → 바꾸지 않음.
- 4. 같은 회사가 고른 `bid_no`를 이미 찜함 → 그 행은 건너뛰고 다른 후보로 가지 않는다. UPDATE 중 UK 예외가 나도 그 행만 건너뛴다(행마다 트랜잭션, 전체를 한 트랜잭션으로 묶지 않음). 건너뛴 행은 다음 회차에 다시 대상이다.
- 5. `status` `PRE_SPEC` → `NOTICE`, 다른 칸은 그대로. 포기한 행도 연결·이동한다. 메모·포기·체크리스트·`updated_by`는 그대로 (`updated_at`은 DB가 갱신).
- 6. 두 번 돌려도 결과가 같다(이미 `bid_no`가 있는 행은 대상이 아님).
- 7. 새로 연결한 행 목록(`watchId`·`companyId`·`bidNo`·`preSpecNo`)을 돌려준다. 건너뜀·실패 행은 없다. 쉼표 나누기는 Java에서 한다(H2·MySQL 같게).

### FR-DATA-10.3 정기 실행
- 1. 2시간마다 수집 회차 뒤(예: 매 짝수 시 20분, KST), `collect.schedule.enabled`가 켜져 있을 때만. 기동 즉시 실행 없음 (배포 직후 첫 연결은 최대 2시간 뒤).
- 2. 한 회차 예외는 WARN 한 줄 남기고 다음 시각에 다시 돈다. 수집 회차에 영향이 없다.

### FR-DATA-10.4 한 카드로
- 1. `bid_no`·`pre_spec_no`가 모두 있는 행은 찜 목록에 공고 카드 한 건, `totalCount`도 한 건.
- 2. 보드에도 공고 카드 한 장 (`targetType` BID, `bidNoticeNo`·`preSpecNo` 둘 다, 마감·제목·취소는 공고 값). 사전규격 칸에는 안 나온다.
- 3. 사전규격만 있는 행·공고만 있는 행은 지금 그대로.
- 4. 연결 행의 마감·정렬은 공고 값으로. 공고 행이 없는 연결 행은 지금 「공고 행 없는 찜」 규칙대로 빠지고 사전규격 카드로 다시 나오지 않는다.
- 5. 예: 연결 2 + 공고만 1 + 사전규격만 1 → `totalCount` 4, `size=2`면 2+2. 회귀: 본공고 번호가 있는 사전규격은 맞춤 사전규격에 여전히 안 나온다.

### FR-DATA-10.5 넘어옴 표시 + 맨 앞
- 1. 찜 목록 공고 카드에 불리언 값(이름은 07, 예: `fromPreSpec`): 두 칸 모두 있으면 `true`, 아니면 `false`.
- 2. 정한 것 6번 조건인 카드가 마감순보다 먼저, 여럿이면 찜 id 내림차순. 「마감 전」은 `close_at`이 있고 지금 이후 (NULL이면 맨 앞 아님), 취소 공고는 맨 앞 아님. WATCH-03.3 6번 「세 값으로만 정렬」에 이 네 번째 값을 더한다.
- 3. '준비'로 옮김·포기·마감 지남 → 맨 앞에서 내려가고 값은 `true` 그대로.
- 4. 쪽 나누기·건수가 어긋나지 않는다 (예: 고정 시계 12/07 10:00, 맨 앞 후보 id 5·9 + 마감순 카드 1개 → 9, 5, 그다음).
- 5. 기존 테스트 처리: `WatchItem`(10인자) record에 칸이 늘어 직접 생성하는 테스트를 Red 커밋에서만 고친다 (10.1 5번과 같은 방식). 10.4 케이스 3(연결 카드는 공고 마감으로 정렬)은 연결 카드가 맨 앞 조건에 걸려 순서가 바뀌므로, 그 카드를 '준비' 칸으로 바꿔 맨 앞 밖에서 마감 기준을 계속 확인한다. 이것도 Red 커밋에서만 (지은 12/08).

### 범위 밖
- 화면 문구·배치·「○일 먼저」 글자 → 예진
- 연결 알림 → FR-NOTI-01, 맞춤 공고 목록의 사전규격 배지·정렬 (정한 것 7번)
- 7일 지나 나온 본공고 반영(공고 `raw_json` 검색·공고 칼럼 추가·다시 받기 창 늘리기) → backlog
- 사전규격 상세의 본공고 이름·마감 (PRESPEC-01 정한 것 7번)

### 확인 필요
- (먼저) 사전규격 → 최초 본공고 간격이 7일 넘는 비율: 시연 예도 14일이라 7일 창 밖이다. 시연 전에 센다.
- 같은 사전규격을 찜한 서로 다른 회사 행 수 (첫 실행 규모).
- 1:N 최대 개수, `bid_notice_nos` 번호 중 `bid`에 수집된 비율, 공백·쉼표 이상 값.
- 이미 두 칸이 다 찬 찜 행 수(0이어야 정상), 같은 회사가 사전규격과 그 본공고를 둘 다 찜한 수.
- 사전규격 → 최초 본공고 간격이 7일 넘는 비율, 공고 `bfSpecRgstNo`는 있는데 사전규격 `bid_notice_nos`에 없는 공고 수.
- 응답 필드 이름(상세 「○일」, 찜 `fromPreSpec`) — 07에서 예진과.

### 프론트 (`/req` 2026-12-08 김예진)
PR #889로 먼저 만든 화면을 기준으로 적었다. 찜 목록 표시(10.7)는 코드가 PR #889에 있지만 서버 10.5(#843)가 값을 주기 전에는 보이지 않아 따로 둔다.

### FR-DATA-10.6 공고 상세 「사전규격 ○일 먼저 공개」 칩
- 1. 공고 상세 머리에 `preSpecNo`가 있으면 칩이 보이고 사전규격 상세 링크다. 없으면 칩이 없다.
- 2. 글자는 `preSpecLeadDays`가 1 이상이면 「사전규격 N일 먼저 공개」, 0이면 「사전규격 같은 날 공개」, null이면 「사전규격 보기」다.

### FR-DATA-10.7 찜 목록 「넘어옴」 표시
- 1. 찜 카드의 `fromPreSpec`이 true면 「사전규격에서 넘어옴」 칩이 보인다.
- 2. 찜 목록 맨 위 줄: 넘어온 찜 중 보드 「공고」 칸이고 포기·취소·마감 지남이 아니며 공고 마감(`closeAt`)이 있는 것(07 「맨 앞」과 같은 조건)이 있으면 「본공고가 올라왔습니다 · {첫 공고 링크} 외 N건 공고를 사전규격에서 입찰 공고로 옮겼습니다」. 하나면 「외 N건」이 없다. 없으면 줄이 없다.
  - (2026-12-23 바뀜, FR-MYPAGE-01.35 #1814) 2건 이상이면 오른쪽 끝 「펼치기」로 넘어온 공고를 모두 펼쳐 본다.
- 3. 서버가 값을 주지 않으면 1·2 모두 보이지 않는다.
- 확인 필요: 값 이름 `fromPreSpec`은 화면이 정한 예시다. #843이 07 명세에 적을 이름과 맞춘다.
  - 정리 (2026-12-08): #964 머지로 07 `WatchItem.fromPreSpec`(늘 boolean)과 맞음을 확인. 2번에 공고 마감 없음(null) 제외를 더해 서버 맨 앞 조건과 맞췄다.
