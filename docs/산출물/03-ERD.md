# 03. ER Diagram

- 출처: 노션 「설계」 ERD 규칙 · 「DB 설계 (5회차)」 DDL·결정 기록 · 「기획·설계 산출물 가이드」 ⑦ · 「기능명세서 v2」 테이블 목록 (2026-11-24 사본).
- 제출물: ERD 이미지(ERDCloud) + `Schema.sql`. DDL은 `Schema.sql`이 원본이고, 이 파일은 구조와 결정만 적는다.
- `docs/features.md` 7장: 노션 v2의 테이블 표는 11/24 결정 **전** 기준이라 이 파일에서 다시 맞춘다.

> ⚠ **기준 DDL은 설계 때 정한다** (04-WBS 3.2 ERD 확장, 11/25~26): 5회차 DDL(10개 테이블)과 노션 v2 테이블 목록의 이름·구조가 다르다. 아래 「다른 점」 참고.

## ERD 규칙

- 테이블 3종: **공공데이터**(원천 ID 그대로, upsert 키 명시, 수집 시각) · **계산·집계**(계산 시각, 다시 계산 가능) · **사용자 파생**(생성·수정 시각, 작성자 FK)
- 금액은 정수(BIGINT, 원). 실수형 금지. 날짜·시각은 DATETIME(KST). 빈 값은 NULL.
- 시계열은 (대상 ID, 날짜) 인덱스. 이름은 snake_case. DB `bid_alarm`, utf8mb4.
- 모든 FK는 `CREATE TABLE` 안에 둔다 (순환 참조·ALTER 없음 → ERD 도구 임포트 결과가 SQL과 같다).

## 5회차 DDL (MVP 10개, 2026-10-29)

| 구분 | 테이블 | 역할 | 키 |
|---|---|---|---|
| 공공데이터 | `agency` | 수요기관·공고기관 | UK name, agency_code(확인 필요) |
| 공공데이터 | `bid_category` | 공공조달분류 3단계 | UK (대, 중, 세부) |
| 공공데이터 | `bid` | 공고번호 단위. 사용자 데이터가 붙는 기준 | PK bid_no |
| 공공데이터 | `bid_notice` | 공고 차수 (정정·재공고·취소마다 한 행), `raw_json` 보관 | UK (bid_no, bid_ord) |
| 공공데이터 | `bid_attachment` | 첨부 1~10 | UK (notice_id, seq) |
| 사용자 파생 | `company` | 회사, 예산 범위 | |
| 사용자 파생 | `member` | 회원 (role OWNER/MEMBER, status ACTIVE/INACTIVE) | UK login_id, email |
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
| 보드 체크리스트 | `plan_checklist_item` | 사용자 파생 | 1 |
| 게시판·댓글 | `post`, `comment`, (Should) `post_bid_tag` | 사용자 파생 | 2 |
| 팔로우 | `follow` (회원→회원), (Should) `agency_follow` | 사용자 파생 | 2 |
| 기관 리뷰 | `agency_review` (회원당 기관 1개, D-08) | 사용자 파생 | 2 |
| 지역·면허 제한 | `bid_region_limit`, `bid_license_limit` | 공공데이터 | 2 |
| 변경 추적 | `bid_change` | 계산 | 2 |
| 알림 | `notification` (UK 회원·대상·종류) | 계산 | 2 |
| AI 요약 | (Should) `ai_summary` | 계산 | 2 |

## 다른 점 (결정 대기)

| 항목 | 5회차 DDL | 노션 v2 · 레포 |
|---|---|---|
| 공고 | `bid` + `bid_notice` | `bid_notice`만 |
| 분류 | `bid_category` | `procurement_class` |
| 찜·보드 | `bid_prep` (status INTERESTED…DROPPED) | `watch` (status = 보드 단계). 보드 단계는 사전규격 → 공고 → 준비 → 투찰 → 결과 (D-04) |
| 찜 대상 | 공고번호만 | 공고번호 또는 사전규격번호 (D-04) |
| 로그인 ID | `login_id` + `email` | 이메일 (FR-USER-01) |
