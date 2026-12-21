# 03. ER Diagram

- 출처: 노션 「설계」 ERD 규칙 · 「DB 설계 (5회차)」 DDL·결정 기록 · 「기획·설계 산출물 가이드」 ⑦ · 「기능명세서 v2」 테이블 목록 (2026-11-24 사본).
- 제출물: ERD 이미지 [`03-ERD.png`](03-ERD.png) + `Schema.sql`. DDL은 `Schema.sql`이 원본이고, 이 파일은 구조와 결정만 적는다.
- ERD 이미지는 2026-12-21 기준 2종이다. 전체 `03-ERD.png`는 `schema.sql`을 ERDCloud에 가져와(Import, MySQL) 내보낸 그림이다(가져올 때 CHECK 제약·콜레이션·`IF NOT EXISTS`만 뺐다). 테이블이 34개라 선이 겹치므로, 연결은 영역별 4장(모든 칼럼, 다른 영역 테이블은 점선 상자, 선 위에 FK 칼럼)으로 본다. 영역별 그림 원본은 `03-ERD-src/`의 draw.io 파일. FK 없는 관계(저장본·제한 테이블)는 아래 표의 설명을 본다.
- `docs/features.md` 7장: 노션 v2의 테이블 표는 11/24 결정 **전** 기준이라 이 파일에서 다시 맞춘다.

> **DDL: [`backend/src/main/resources/schema.sql`](../../backend/src/main/resources/schema.sql)** (D-32). 1차·2차와 여유 기간 테이블이 모두 들어 있다(2026-12-21 develop 기준). 아래 「지금 있는 테이블」이 그 요약이고, 「다른 점」은 D-32·D-30으로 정했다.

![입찰떡 ERD 전체](03-ERD.png)

영역별 (모든 칼럼과 FK 선):

| 영역 | 그림 |
|---|---|
| 1. 회원·회사 | [03-ERD-1-회원회사.png](03-ERD-1-회원회사.png) |
| 2. 찜·게시판·리뷰·최근 본 공고 | [03-ERD-2-찜게시판리뷰.png](03-ERD-2-찜게시판리뷰.png) |
| 3. 공고·사전규격·기관 (공공데이터) | [03-ERD-3-공고사전규격기관.png](03-ERD-3-공고사전규격기관.png) |
| 4. AI·알림·운영 | [03-ERD-4-AI알림운영.png](03-ERD-4-AI알림운영.png) |

## ERD 규칙

- 테이블 3종: **공공데이터**(원천 ID 그대로, upsert 키 명시, 수집 시각) · **계산·집계**(계산 시각, 다시 계산 가능) · **사용자 파생**(생성·수정 시각, 작성자 FK)
- 금액은 정수(BIGINT, 원). 실수형 금지. 날짜·시각은 DATETIME(KST). 빈 값은 NULL.
- 시계열은 (대상 ID, 날짜) 인덱스. 이름은 snake_case. DB `bidalarm`(`application.yml`), utf8mb4.
- 모든 FK는 `CREATE TABLE` 안에 둔다 (순환 참조·ALTER 없음 → ERD 도구 임포트 결과가 SQL과 같다).

## 지금 있는 테이블 (schema.sql, 34개)

| 구분 | 테이블 | 역할 | 키 |
|---|---|---|---|
| 사용자 파생 | `company` | 회사 프로필(이름·사업자번호·소재 지역 D-68·업종, 자격 검사용 기업 규모 scale `SMALL`·`SME`·`MIDDLE`·`LARGE`·직접생산 여부·직접생산 품목, 모두 NULL 가능, FR-BID-06.5) + 회사 조건(예산 범위·협상만), invite_code 초대 코드(VARCHAR(8), NULL 가능, UK, FR-USER-07.1). 남은 회원이 없으면 name은 「탈퇴한 회사」·business_no는 NULL로 지움(FR-USER-09.4) | |
| 사용자 파생 | `member` | 회원. 로그인 ID = 이메일, role OWNER/MEMBER, status ACTIVE/INACTIVE, admin 서비스 관리자 여부(기본 false), member_type PERSONAL 개인/COMPANY 기업(VARCHAR(10), 기본 COMPANY, FR-USER-07.1, D-101), withdrawn_on 탈퇴한 날짜 KST(DATE, 탈퇴 전 NULL, D-78), password_hash는 NULL 허용(NULL이면 비밀번호 없음, 구글로 가입, FR-USER-10.3, D-79), 탈퇴 30일 뒤 email은 `withdrawn-<id>`·name은 「탈퇴한 회원」·password_hash는 빈 문자열로 지움(FR-USER-09.3) | UK email |
| 사용자 파생 | `refresh_token` | Refresh 토큰 해시·만료 (D-13). 로그아웃하면 삭제 | UK token_hash |
| 사용자 파생 | `password_reset_token` | 비밀번호 재설정 토큰 해시·만료 (D-75). 회원당 1행, 다시 발급하면 덮어씀 | UK member_id, UK token_hash |
| 사용자 파생 | `member_oauth` | 회원에 이어진 구글·네이버 계정 (D-79·D-100). `provider`는 `GOOGLE`·`NAVER`. 탈퇴 30일 뒤 회원 정보를 지울 때 이 행도 지움(FR-USER-10.3). 회원 행을 삭제하면 따라서 삭제됨(CASCADE). `provider_user_id`는 구글 계정 번호(`sub`)나 네이버 회원 id(`id`), 대소문자 구분 `ascii_bin`. 받은 토큰은 저장하지 않음 | UK (provider, provider_user_id), UK (member_id, provider) |
| 사용자 파생 | `company_license` · `company_keyword` · `company_category` | 보유 면허 `{code,name}` · 포함/제외 키워드 · 관심 중분류 이름 (D-28) | UK (company, …) |
| 공공데이터 | `bid` | 공고번호. 찜이 붙는 기준 | PK bid_no |
| 공공데이터 | `bid_notice` | 차수마다 한 행. 기관 코드·이름, 분류번호·대·중분류명은 칼럼 (D-32 3·6번), `raw_json` | UK (bid_no, bid_ord) |
| 공공데이터 | `bid_attachment` | 첨부 1~10. **1차 상세는 쓰지 않는다** (첨부는 최신 차수 `raw_json`에서 읽음, D-54·FR-BID-03.5) | UK (notice_id, seq) |
| 계산 | `bid_change` | 같은 공고번호의 앞뒤 차수에서 달라진 항목. 항목 하나(첨부는 파일 하나)에 한 행 (FR-DATA-06.2). bid_no FK(`ON DELETE CASCADE`), bid_ord 뒤 차수, prev_bid_ord 앞 차수, change_type 7개(CHECK), old_value·new_value(없으면 NULL), changed_at 뒤 차수의 등록 시각. **계산 시각 칸이 없다**: 결과가 달라졌을 때만 행을 바꾸므로 쓸 곳이 없다. **금액도 문자열이다**: 한 칸에 일시·금액·이름이 모두 들어간다 (`2026-10-20T10:00:00`, `1401818182`) | 인덱스 (bid_no, bid_ord) |
| 공공데이터 | `bid_region_limit` | 공고 차수의 참가 가능 지역 한 곳에 한 행 (FR-DATA-07.4). bid_no·bid_ord·limit_no(순번), region_name(NULL 가능), registered_at, collected_at. **FK 없음**: `bid_notice`에 없는 공고도 저장한다. 같은 공고 차수의 지역을 받은 목록과 비교해 같으면 그대로 두고, 다르면 그 차수의 행을 지우고 다시 넣는다 | UK (bid_no, bid_ord, limit_no) |
| 공공데이터 | `bid_license_limit` | 공고 차수의 면허 제한 한 행 (FR-DATA-07.4). group_no(묶음)·limit_no(순번), license_code(`0036`처럼 앞 0이 있어 문자열)·license_name·permitted_industries(대신 인정 업종, TEXT) 모두 NULL 가능, registered_at, collected_at. FK 없음, 저장 방식은 `bid_region_limit`과 같다 | UK (bid_no, bid_ord, group_no, limit_no) |
| 공공데이터 | `agency` | 수요기관 (FR-REVIEW-01.1, D-88 1번). 공고를 받을 때 새 코드만 넣고 이미 있는 코드는 이름도 바꾸지 않음(처음 이름). 이름이 없으면 코드로 채움. code는 `utf8mb4_bin`(대소문자를 구분), 기관 저장이 실패해도 공고 저장은 성공 | UK code |
| 공공데이터 | `pre_spec` | 사전규격. `bid_notice_nos`가 있으면 맞춤에서 숨김 (D-27), `raw_json` | PK pre_spec_no |
| 계산 | `pre_spec_checklist` | 사전규격 체크리스트 저장본 (FR-PRESPEC-02.3). pre_spec_no가 PK, result_json(JSON, sections·citations·notice), made_at(KST). **FK 없음**: pre_spec_no는 `utf8mb4_bin`(대소문자를 구분)이라 기본 콜레이션인 `pre_spec`과 달라 FK를 걸 수 없다. 만들기(02.4)는 사전규격 404를 확인한 뒤에만 접수하고, 작업자(02.5)가 저장한다 | PK pre_spec_no |
| 계산 | `bid_summary` | 공고 3줄 요약 저장본 (FR-AI-02.3). (bid_no, bid_ord)가 PK, lines_json(TEXT, 문자열 3개 배열), made_at(KST). 한 번 저장하면 다시 만들지 않는다. **FK 없음**: bid_no·bid_ord는 `utf8mb4_bin`이라 `bid_notice`와 콜레이션이 달라 FK를 걸 수 없다. 만들기는 공고가 있는 걸 확인한 뒤에만 저장한다 | PK (bid_no, bid_ord) |
| 계산 | `bid_change_note` | 공고 변경 해설 저장본 (FR-AI-06.3). (bid_no, bid_ord)가 PK, note_text(TEXT, 해설 글), made_at(KST). 한 번 저장하면 다시 만들지 않는다. **FK 없음**: bid_no·bid_ord는 `utf8mb4_bin`이라 `bid_notice`와 콜레이션이 달라 FK를 걸 수 없다. 만들기는 변경 행이 있는 차수만 저장한다 | PK (bid_no, bid_ord) |
| 계산 | `bid_opening_result` | 개찰 결과 저장본 머리 (FR-BID-07.2). id(PK), bid_no(VARCHAR(20), `utf8mb4_bin`, UNIQUE), status(`OK`·`EMPTY`), fetched_at(KST). 공고 하나에 한 행이고 다시 받으면 지우고 새로 넣는다. **FK 없음**: `bid_summary`와 같은 이유(콜레이션) | PK id, UK bid_no |
| 계산 | `bid_opening_row` | 개찰 결과 줄 (FR-BID-07.2). result_id(FK → `bid_opening_result`, 지우면 함께 지움), seq(순서), opening_rank, company_name, business_no(VARCHAR(10), 응답에 내지 않음), bid_amount(BIGINT), bid_rate(DECIMAL(9,3)), remark. 순위·금액·투찰률·비고는 NULL 가능 | PK id, FK result_id |
| 사용자 파생 | `watch` | 찜 = 보드 카드. bid_no·pre_spec_no 중 하나 이상 (CHECK), status 5칸 + 포기 시각 `gave_up_at` (D-30, PR #37 리뷰) | UK (company, bid_no), (company, pre_spec_no) |
| 사용자 파생 | `plan_checklist_item` | 준비 체크리스트 (FR-PLAN-02) | FK watch |
| 사용자 파생 | `post` | 게시판 글 (FR-BOARD-01.1). member_id FK(쓴 회원), bid_no NULL 가능(붙은 공고, FK `bid`), category `QUESTION`·`INFO`·`BID_REVIEW`·`FREE`(CHECK), title 100자, content TEXT. created_at·updated_at은 DEFAULT·ON UPDATE 없이 서버가 주입한 KST 시각(초 미만 자름). 지우면 행을 완전히 지우고 댓글은 `post_id` FK `ON DELETE CASCADE`로 함께 지움(BOARD-04). 글쓴이의 회사명은 읽을 때 member→company로 따라가고 저장하지 않음. 목록 정렬 인덱스 `idx_post_created_at (created_at, id)`(BOARD-02.1), 본문 검색용 인덱스는 두지 않음(BOARD-02 정한 것 8번) | FK member |
| 사용자 파생 | `comment` | 게시판 댓글·답글 (FR-BOARD-04.1). post_id FK(`ON DELETE CASCADE`), parent_id NULL이면 최상위·아니면 `comment.id` FK(`ON DELETE CASCADE`, 답글은 한 단계), member_id FK(쓴 회원), content TEXT, deleted_at NULL(지운 자리 표시, 04.6). created_at·updated_at은 `post`처럼 DEFAULT·ON UPDATE 없이 서버가 주입한 KST 시각. 인덱스 `idx_comment_post_parent (post_id, parent_id, created_at, id)`·`idx_comment_parent (parent_id, created_at, id)`. 글쓴이의 회사명은 읽을 때 member→company로 따라가고 저장하지 않음 | FK post, comment(parent), member |
| 사용자 파생 | `follow` | 회원이 회사를 팔로우한 한 건 (FR-FOLLOW-01.1, D-80 5번). member_id FK(팔로우한 회원), company_id FK(받는 회사), created_at은 서버가 주입한 KST 시각. `ON DELETE` 없음: 회원·회사는 탈퇴해도 행을 지우지 않고(FR-USER-09.3·09.4) 팔로우 행도 남긴다. 팔로워 수는 ACTIVE 회원의 행만 센다. 인덱스 `idx_follow_company (company_id)` | UK (member_id, company_id), FK member, company |
| 사용자 파생 | `agency_follow` | 회원이 기관을 팔로우한 한 건 (FR-FOLLOW-03.1). member_id FK(팔로우한 회원, `ON DELETE CASCADE`), agency_id FK(받는 기관), created_at은 서버가 주입한 KST 시각. 인덱스 `idx_agency_follow_agency (agency_id)` | UK (member_id, agency_id), FK member, agency |
| 사용자 파생 | `recent_bid` | 회원이 최근 본 공고 한 줄 (FR-BID-08.1). member_id FK(`ON DELETE CASCADE`), bid_no는 FK 없음(BID.md FR-BID-08 정한 것 11번). `bid`와 콜레이션이 같아 `watch`처럼 걸 수는 있지만 걸지 않았고, 대신 기록 API가 공고가 있는지 확인한 뒤에만 넣는다(없으면 404, FR-BID-08.1). 공고 행이 없는 줄은 목록에서 그 줄만 뺀다(정한 것 13번), viewed_at은 서버가 주입한 KST 시각. 회원당 3줄만 남김. 인덱스 `idx_recent_bid_member_viewed (member_id, viewed_at, id)` | UK (member_id, bid_no), FK member |
| 사용자 파생 | `agency_review` | 회원이 기관에 쓴 리뷰 (FR-REVIEW-02.1, D-88). agency_id FK, member_id FK(쓴 회원), 별점 rating_change·rating_payment·rating_communication TINYINT CHECK 1~5, content TEXT(앞뒤 공백을 뺀 1~1,000자). created_at·updated_at은 `post`처럼 DEFAULT·ON UPDATE 없이 서버가 주입한 KST 시각. 회원이 탈퇴해도 행을 남김. 글쓴이의 회사명은 읽을 때 member→company로 따라감 | UK (member_id, agency_id), FK agency, member |
| 사용자 파생 | `company_bid_participation` | 회사의 입찰 참가 이력 (FR-REVIEW-04.3, D-106). 조달청 개찰결과의 투찰 업체 사업자번호로 확인한 (company_id, bid_no) 한 행. agency_code는 확인할 때 공고 최신 차수의 수요기관 코드를 저장하고 바꾸지 않는다. verified_at은 확인 시각(KST). 리뷰 배지와 기관 점수(확인된 회사만)에 쓴다. 회사 번호를 바꾸거나 비우면 그 회사 행을 지운다(04.1) | UK (company_id, bid_no), FK company `ON DELETE CASCADE` |
| 사용자 파생 | `ai_question` | 회원이 공고·사전규격에 한 AI 질문과 그 처리 결과 (FR-AI-01.7). member_id FK(`ON DELETE CASCADE`), target_type `BID`·`PRE_SPEC`(CHECK), target_no VARCHAR(40), task VARCHAR(20) NOT NULL DEFAULT `CHAT`(`CHAT`·`CHECKLIST`·`QUALIFICATION`, CHECK, FR-PRESPEC-02.4·FR-BID-06.7), question VARCHAR(1000)(서비스가 앞뒤 공백을 뺀 코드포인트 1~500자를 검사하고, H2가 UTF-16으로 세므로 칼럼은 여유), status `PENDING`·`RUNNING`·`DONE`·`FAILED`(CHECK). answer_json MEDIUMTEXT·error_code·canceled·collected_at·started_at·finished_at은 NULL(처리 뒤 채움). created_at은 서버가 주입한 KST 시각. 인덱스 `idx_ai_question_member_status (member_id, status)`·`idx_ai_question_status_created (status, created_at)` | FK member |
| 계산 | `notification` | 알림 한 건 (FR-NOTI-01.1). member_id FK(`ON DELETE CASCADE`, 회원을 지우면 알림도 지움), type VARCHAR(30) 8종(CHECK: PRE_SPEC_BID_OPENED·WATCH_DEADLINE·WATCH_CHANGED·WATCH_CANCELED·COMMENT_NEW·MATCH_NEW·AGENCY_NEW·MEMBER_JOINED), target_key VARCHAR(60)(중복 방지용 대상 키), link_id VARCHAR(40)(눌렀을 때 이동할 번호), read_at NULL(안 읽음), created_at은 서버가 주입한 KST 시각. 같은 (회원, 종류, 대상)은 NOT EXISTS + UK로 한 번만 저장 | UK (member_id, type, target_key), FK member, KEY (member_id, created_at, id) 내 알림 목록(NOTI-02.1) |
| 계산 | `notification_mute` | 회원이 끈 알림 종류 (FR-NOTI-04.1). 행이 있으면 그 종류는 끈 것. PK (member_id, type), member_id FK(`ON DELETE CASCADE`), type VARCHAR(30) 8종(CHECK, notification.type과 같은 목록), created_at은 서버가 주입한 KST 시각. 다시 끄면 행을 늘리지 않는다(`ON DUPLICATE KEY UPDATE`) | PK (member_id, type), FK member |
| 운영 | `collect_log` | 수집 이력. job_type BID/PRE_SPEC/BID_LIMIT, 다음 구간 = 마지막 SUCCESS range_end | |

## 5회차 DDL (MVP 10개, 2026-10-29)

| 구분 | 테이블 | 역할 | 키 |
|---|---|---|---|
| 공공데이터 | `agency` | 수요기관·공고기관 | UK name, agency_code(확인 필요) |
| 공공데이터 | `bid_category` | 공공조달분류 3단계 | UK (대, 중, 세부) |
| 공공데이터 | `bid` | 공고번호 단위. 사용자 데이터가 붙는 기준 | PK bid_no |
| 공공데이터 | `bid_notice` | 공고 차수 (정정·재공고·취소마다 한 행), `raw_json` 보관 | UK (bid_no, bid_ord) |
| 공공데이터 | `bid_attachment` | 첨부 1~10 | UK (notice_id, seq) |
| 사용자 파생 | `company` | 회사, 예산 범위 | |
| 사용자 파생 | `member` | 회원 (role OWNER/MEMBER, status ACTIVE/INACTIVE, admin) | UK login_id, email |
| 사용자 파생 | `company_keyword` | 포함/제외 키워드 | UK (company, type, keyword) |
| 사용자 파생 | `bid_prep` | 찜·메모·준비 상태 (회사 소유, created_by·updated_by) | UK (company_id, bid_no) |
| 운영 | `collect_log` | 수집 이력 (다음 수집은 마지막 성공 range_end부터) | |

5회차 결정 (지금도 유효)
- 공고와 공고 차수를 나누고, 찜·메모는 **공고번호**에 붙인다 (정정마다 찜이 끊기지 않게).
- 회원과 회사를 나눈다 (회사 1 : 회원 N). D-08과 같다.
- 현재 공고 = 공고번호별 MAX(차수). 현재 차수 컬럼은 두지 않는다.
- 맞춤 점수는 저장하지 않고 조회할 때 계산한다 (FR-MATCH-01).

## 더할 테이블 (기능에서 나옴)

| 기능 | 테이블 안 | 구분 | 차수 |
|---|---|---|---|
| 사전규격 (D-02, D-09) | 사전규격 테이블 + 본공고 연결 | 공공데이터 | 1 (연결 2) |
| 회사 프로필 | company에 사업자번호·지역·업종, `company_license` | 사용자 파생 | 1 |
| 로그인 | `refresh_token` (D-13) | 사용자 파생 | 1 |
| 비밀번호 찾기 | `password_reset_token` (D-75) | 사용자 파생 | 1 |
| 구글 로그인 | `member_oauth` (D-79) | 사용자 파생 | 2 |
| 보드 체크리스트 | `plan_checklist_item` | 사용자 파생 | 1 |
| 게시판·댓글 | `post`, `comment`, (Should) `post_bid_tag` | 사용자 파생 | 2 |
| 팔로우 | `follow` (회원→회사, D-80), `agency_follow` (FR-FOLLOW-03.1) | 사용자 파생 | 2 |
| 기관 리뷰 | `agency`(D-88), `agency_review` (회원당 기관 1개, D-08) | 사용자 파생 | 2 |
| 지역·면허 제한 | `bid_region_limit`, `bid_license_limit` | 공공데이터 | 2 |
| 변경 추적 | `bid_change` | 계산 | 2 |
| 알림 | `notification` (UK 회원·대상·종류) | 계산 | 2 |
| 알림 끈 종류 | `notification_mute` (FR-NOTI-04.1, PK 회원·종류) | 사용자 파생 | 2 |
| AI 질문 | `ai_question` (FR-AI-01.7) | 사용자 파생 | 2 |
| AI 요약 | `bid_summary` (FR-AI-02.3) | 계산 | 2 |
| AI 변경 해설 | `bid_change_note` (FR-AI-06.3) | 계산 | 2 |
| 개찰 결과 | `bid_opening_result`, `bid_opening_row` (FR-BID-07.2) | 계산 | 2 |
| 사전규격 준비할 것 | `pre_spec_checklist` (FR-PRESPEC-02.3) | 계산 | 2 |

## 다른 점 → 정함

| 항목 | 5회차 DDL | 노션 v2 · 레포 | 정한 것 |
|---|---|---|---|
| 공고 | `bid` + `bid_notice` | `bid_notice`만 | `bid` + `bid_notice` (D-32 2번) |
| 분류 | `bid_category` | `procurement_class` | 테이블 없이 `bid_notice` 칼럼 (D-32 3번) |
| 기관 | `agency` | - | 1차는 `bid_notice` 코드·이름 칼럼, 테이블은 2차 기관 리뷰 때 (D-32 6번) |
| 찜·보드 | `bid_prep` (status INTERESTED…DROPPED) | `watch` (status = 보드 단계) | `watch` (D-30) |
| 찜 대상 | 공고번호만 | 공고번호 또는 사전규격번호 (D-04) | 두 FK 칼럼 중 하나 이상 (D-30) |
| 로그인 ID | `login_id` + `email` | 이메일 (FR-USER-01) | 이메일만 (D-32 5번) |
