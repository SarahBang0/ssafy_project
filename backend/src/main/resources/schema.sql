-- 공공입찰 알리미 1차 스키마 (D-32). 구조·결정은 docs/산출물/03-ERD.md, 이 파일이 DDL 원본이다.
-- MySQL 8.4 (DB bidalarm = application.yml, utf8mb4) + 테스트 H2 MySQL 모드가 같이 읽는다. 2차 테이블은 그 차수 때 추가한다.
-- 규칙: 금액 BIGINT(원) · 시각 DATETIME(KST) · 빈 값 NULL · 모든 FK는 CREATE TABLE 안 · 상태값은 VARCHAR + CHECK.
-- 운영 DB는 이 파일을 직접 실행한다 (Spring은 내장 DB(H2)에만 자동 실행). 기존 테이블은 지우지 않는다.

-- ───────── 사용자 파생: 회사·회원 ─────────

CREATE TABLE IF NOT EXISTS company (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    name             VARCHAR(100) NOT NULL,
    business_no      VARCHAR(20)  NULL COMMENT '사업자번호 (선택)',
    region           VARCHAR(30)  NULL COMMENT '소재 지역 시·도 또는 "시·도 시·군·구", 조달청 참가가능지역 표기 (D-68)',
    industry         VARCHAR(100) NULL COMMENT '업종 (표시용 글)',
    scale            VARCHAR(10) NULL COMMENT '기업 규모 SMALL/SME/MIDDLE/LARGE (FR-BID-06.5)',
    direct_production BOOLEAN NULL COMMENT '직접생산 확인 여부 (FR-BID-06.5)',
    direct_production_items VARCHAR(200) NULL COMMENT '직접생산 품목 (글, FR-BID-06.5)',
    budget_min       BIGINT       NULL COMMENT '회사 조건: 예산 하한 (원)',
    budget_max       BIGINT       NULL COMMENT '회사 조건: 예산 상한 (원)',
    negotiation_only BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '회사 조건: 협상계약만 보기',
    invite_code      VARCHAR(8)   NULL COMMENT '초대 코드 (FR-USER-07.2)',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_company_invite_code (invite_code),
    CONSTRAINT uk_company_business_no UNIQUE (business_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS member (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    company_id    BIGINT       NOT NULL,
    email         VARCHAR(100) NOT NULL COMMENT '로그인 ID (D-32 5번)',
    password_hash VARCHAR(100) NULL COMMENT 'BCrypt. NULL이면 비밀번호 없음 (구글로 가입, FR-USER-10.3, D-79)',
    name          VARCHAR(50)  NOT NULL,
    role          VARCHAR(10)  NOT NULL COMMENT 'OWNER 대표 / MEMBER 구성원 (D-08)',
    admin         BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '관리자 여부. role과 별개 (FR-ADMIN-01.1, D-77)',
    status        VARCHAR(10)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / INACTIVE 탈퇴 (FR-USER-05)',
    withdrawn_on  DATE         NULL COMMENT '탈퇴한 날짜 KST (FR-USER-09.1, D-78)',
    member_type   VARCHAR(10)  NOT NULL DEFAULT 'COMPANY' COMMENT 'PERSONAL 개인 / COMPANY 기업 (FR-USER-07.1, D-101)',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_member_email UNIQUE (email),
    CONSTRAINT fk_member_company FOREIGN KEY (company_id) REFERENCES company (id),
    CONSTRAINT ck_member_role CHECK (role IN ('OWNER', 'MEMBER')),
    CONSTRAINT ck_member_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT ck_member_member_type CHECK (member_type IN ('PERSONAL', 'COMPANY'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS refresh_token (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    member_id  BIGINT       NOT NULL,
    token_hash VARCHAR(100) NOT NULL COMMENT '토큰 원문이 아니라 해시 (D-13)',
    expires_at DATETIME     NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS password_reset_token (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    member_id  BIGINT       NOT NULL,
    token_hash VARCHAR(100) NOT NULL COMMENT '토큰 원문이 아니라 SHA-256 해시 (D-75)',
    expires_at DATETIME     NOT NULL,
    created_at DATETIME     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_password_reset_token_member UNIQUE (member_id),
    CONSTRAINT uk_password_reset_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_token_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS member_oauth (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    member_id        BIGINT       NOT NULL,
    provider         VARCHAR(10)  NOT NULL COMMENT 'GOOGLE·NAVER (FR-USER-10)',
    provider_user_id VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '구글 sub. 대소문자를 구분한다',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_member_oauth_provider_user UNIQUE (provider, provider_user_id),
    CONSTRAINT uk_member_oauth_member UNIQUE (member_id, provider),
    CONSTRAINT fk_member_oauth_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS company_license (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    company_id   BIGINT       NOT NULL,
    license_code VARCHAR(20)  NOT NULL COMMENT '숫자 4자리 업종코드 (예: 1468)',
    license_name VARCHAR(200) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_company_license UNIQUE (company_id, license_code),
    CONSTRAINT fk_company_license_company FOREIGN KEY (company_id) REFERENCES company (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS company_keyword (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    company_id BIGINT      NOT NULL,
    type       VARCHAR(10) NOT NULL COMMENT 'INCLUDE 관심 / EXCLUDE 제외',
    keyword    VARCHAR(50) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_company_keyword UNIQUE (company_id, type, keyword),
    CONSTRAINT fk_company_keyword_company FOREIGN KEY (company_id) REFERENCES company (id) ON DELETE CASCADE,
    CONSTRAINT ck_company_keyword_type CHECK (type IN ('INCLUDE', 'EXCLUDE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS company_category (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    company_id    BIGINT       NOT NULL,
    category_name VARCHAR(100) NOT NULL COMMENT '관심 분류: 공공조달 중분류 이름, 앞뒤 공백 제거 (D-28)',
    PRIMARY KEY (id),
    CONSTRAINT uk_company_category UNIQUE (company_id, category_name),
    CONSTRAINT fk_company_category_company FOREIGN KEY (company_id) REFERENCES company (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ───────── 공공데이터: 용역 공고 (getBidPblancListInfoServc) ─────────

CREATE TABLE IF NOT EXISTS bid (
    bid_no     VARCHAR(20) NOT NULL COMMENT 'bidNtceNo. 찜·메모가 붙는 기준 (차수가 바뀌어도 유지)',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '처음 수집한 시각',
    PRIMARY KEY (bid_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 차수마다 한 행 (정정·취소). 현재 공고 = bid_no별 MAX(bid_ord). 재공고는 새 bid_no로 온다 (api-notes 6장).
CREATE TABLE IF NOT EXISTS bid_notice (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    bid_no             VARCHAR(20)  NOT NULL,
    bid_ord            VARCHAR(3)   NOT NULL COMMENT 'bidNtceOrd (000부터)',
    status             VARCHAR(10)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / CANCELED 취소공고 (FR-DATA-02)',
    notice_kind        VARCHAR(20)  NULL COMMENT 'ntceKindNm 그대로',
    is_renotice        BOOLEAN      NULL COMMENT 'reNtceYn',
    prev_bid_no        VARCHAR(20)  NULL COMMENT 'befBidBbancNo 재공고의 이전 공고번호 (수집 전일 수 있어 FK 없음)',
    title              VARCHAR(300) NOT NULL COMMENT 'bidNtceNm',
    demand_agency_code VARCHAR(20)  NULL COMMENT 'dminsttCd (기관 테이블은 2차, D-32 6번)',
    demand_agency_name VARCHAR(100) NULL COMMENT 'dminsttNm',
    notice_agency_code VARCHAR(20)  NULL COMMENT 'ntceInsttCd',
    notice_agency_name VARCHAR(100) NULL COMMENT 'ntceInsttNm',
    estimated_price    BIGINT       NULL COMMENT 'presmptPrce (원)',
    budget_amount      BIGINT       NULL COMMENT 'asignBdgtAmt (원)',
    noticed_at         DATETIME     NULL COMMENT 'bidNtceDt',
    close_at           DATETIME     NULL COMMENT '입찰마감 bidClseDt, 비면 개찰일시로 (FR-DATA-04)',
    open_at            DATETIME     NULL COMMENT 'opengDt',
    registered_at      DATETIME     NULL COMMENT 'rgstDt. 변경·취소 차수의 변경 시각',
    contract_method    VARCHAR(100) NULL COMMENT 'cntrctCnclsMthdNm',
    award_method_code  VARCHAR(10)  NULL COMMENT 'sucsfbidMthdCd. 협상계약 판별',
    award_method_name  VARCHAR(200) NULL COMMENT 'sucsfbidMthdNm',
    category_no        VARCHAR(20)  NULL COMMENT 'pubPrcrmntClsfcNo (분류 테이블 없음, D-32 3번)',
    category_name      VARCHAR(100) NULL COMMENT 'pubPrcrmntClsfcNm 세부분류',
    category_lrg_name  VARCHAR(100) NULL COMMENT 'pubPrcrmntLrgClsfcNm 대분류',
    category_mid_name  VARCHAR(100) NULL COMMENT 'pubPrcrmntMidClsfcNm 중분류. 관심 분류와 비교',
    detail_url         VARCHAR(500) NULL COMMENT 'bidNtceDtlUrl 나라장터 원문',
    raw_json           JSON         NOT NULL COMMENT '원천 응답 한 건 그대로',
    collected_at       DATETIME     NOT NULL COMMENT '이 차수를 마지막으로 수집한 시각 (화면 기준 시각)',
    PRIMARY KEY (id),
    CONSTRAINT uk_bid_notice UNIQUE (bid_no, bid_ord),
    CONSTRAINT fk_bid_notice_bid FOREIGN KEY (bid_no) REFERENCES bid (bid_no),
    CONSTRAINT ck_bid_notice_status CHECK (status IN ('ACTIVE', 'CANCELED')),
    KEY idx_bid_notice_close_at (close_at),
    KEY idx_bid_notice_noticed_at (noticed_at),
    KEY idx_bid_notice_demand_agency_code (demand_agency_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 1차 공고 상세는 이 테이블을 쓰지 않는다. 첨부는 최신 차수 raw_json의 ntceSpecDocUrlN·ntceSpecFileNmN에서 읽는다 (D-54, FR-BID-03.5).
CREATE TABLE IF NOT EXISTS bid_attachment (
    id        BIGINT        NOT NULL AUTO_INCREMENT,
    notice_id BIGINT        NOT NULL,
    seq       INT           NOT NULL COMMENT '1~10 (ntceSpecDocUrlN·ntceSpecFileNmN)',
    file_name VARCHAR(300)  NULL,
    url       VARCHAR(1000) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_bid_attachment UNIQUE (notice_id, seq),
    CONSTRAINT fk_bid_attachment_notice FOREIGN KEY (notice_id) REFERENCES bid_notice (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 같은 공고의 앞 차수와 뒤 차수 사이에서 달라진 항목 한 줄 (FR-DATA-06.2). 공고 단위로 지우고 다시 넣는다.
CREATE TABLE IF NOT EXISTS bid_change (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    bid_no       VARCHAR(20)  NOT NULL,
    bid_ord      VARCHAR(3)   NOT NULL COMMENT '뒤 차수',
    prev_bid_ord VARCHAR(3)   NOT NULL COMMENT '앞 차수',
    change_type  VARCHAR(20)  NOT NULL COMMENT 'CLOSE_AT / OPEN_AT / ESTIMATED_PRICE / BUDGET_AMOUNT / TITLE / ATTACHMENT_REMOVED / ATTACHMENT_ADDED',
    old_value    VARCHAR(500) NULL COMMENT '앞 값',
    new_value    VARCHAR(500) NULL COMMENT '뒤 값',
    changed_at   DATETIME     NULL COMMENT '뒤 차수의 registered_at',
    PRIMARY KEY (id),
    CONSTRAINT fk_bid_change_bid FOREIGN KEY (bid_no) REFERENCES bid (bid_no) ON DELETE CASCADE,
    CONSTRAINT ck_bid_change_type CHECK (change_type IN ('CLOSE_AT', 'OPEN_AT', 'ESTIMATED_PRICE', 'BUDGET_AMOUNT', 'TITLE', 'ATTACHMENT_REMOVED', 'ATTACHMENT_ADDED')),
    KEY idx_bid_change_bid (bid_no, bid_ord)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ───────── 공공데이터: 용역 사전규격 (getPublicPrcureThngInfoServc, D-27) ─────────

CREATE TABLE IF NOT EXISTS pre_spec (
    pre_spec_no        VARCHAR(20)   NOT NULL COMMENT 'bfSpecRgstNo. upsert 키 (FR-DATA-09)',
    title              VARCHAR(300)  NOT NULL COMMENT 'prdctClsfcNoNm (분류명이 아니라 사업명)',
    order_agency_name  VARCHAR(100)  NULL COMMENT 'orderInsttNm 발주기관',
    demand_agency_name VARCHAR(100)  NULL COMMENT 'rlDminsttNm 실수요기관',
    budget_amount      BIGINT        NULL COMMENT 'asignBdgtAmt (원)',
    opinion_close_at   DATETIME      NULL COMMENT 'opninRgstClseDt 의견 등록 마감',
    registered_at      DATETIME      NULL COMMENT 'rgstDt',
    changed_at         DATETIME      NULL COMMENT 'chgDt',
    bid_notice_nos     VARCHAR(1000) NULL COMMENT 'bidNtceNoList 쉼표 구분. 있으면 맞춤 목록에서 숨김 (D-27). 연결 테이블은 2차 DATA-10',
    spec_doc_url       VARCHAR(1000) NULL COMMENT 'specDocFileUrl1',
    raw_json           JSON          NOT NULL COMMENT '원천 응답 한 건 그대로',
    collected_at       DATETIME      NOT NULL,
    PRIMARY KEY (pre_spec_no),
    KEY idx_pre_spec_opinion_close_at (opinion_close_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ───────── 사용자 파생: 찜·입찰 과정 보드 (D-30). 칼럼은 예진 확인함 (PR #37 리뷰) ─────────

-- 찜 한 건 = 한 행 = 보드 카드 한 장. bid_no·pre_spec_no 중 하나 이상 (D-30 2번). 1차에 둘 다 채우는 것은 서비스 코드가 막는다.
CREATE TABLE IF NOT EXISTS watch (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    company_id  BIGINT        NOT NULL,
    bid_no      VARCHAR(20)   NULL,
    pre_spec_no VARCHAR(20)   NULL,
    status      VARCHAR(10)   NOT NULL COMMENT '보드 단계 PRE_SPEC 사전규격 / NOTICE 공고 / PREP 준비 / BID 투찰 / RESULT 결과 (D-30 4번)',
    gave_up_at  DATETIME      NULL COMMENT '포기한 시각. NULL이면 보드에 보임, 되돌리면 NULL (D-30 5번, PR #37 리뷰)',
    memo        VARCHAR(2000) NULL COMMENT 'FR-WATCH-02',
    created_by  BIGINT        NOT NULL,
    updated_by  BIGINT        NOT NULL,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_watch_bid UNIQUE (company_id, bid_no),
    CONSTRAINT uk_watch_pre_spec UNIQUE (company_id, pre_spec_no),
    CONSTRAINT fk_watch_company FOREIGN KEY (company_id) REFERENCES company (id),
    CONSTRAINT fk_watch_bid FOREIGN KEY (bid_no) REFERENCES bid (bid_no),
    CONSTRAINT fk_watch_pre_spec FOREIGN KEY (pre_spec_no) REFERENCES pre_spec (pre_spec_no),
    CONSTRAINT fk_watch_created_by FOREIGN KEY (created_by) REFERENCES member (id),
    CONSTRAINT fk_watch_updated_by FOREIGN KEY (updated_by) REFERENCES member (id),
    CONSTRAINT ck_watch_target CHECK (bid_no IS NOT NULL OR pre_spec_no IS NOT NULL),
    CONSTRAINT ck_watch_status CHECK (status IN ('PRE_SPEC', 'NOTICE', 'PREP', 'BID', 'RESULT'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS plan_checklist_item (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    watch_id   BIGINT       NOT NULL,
    title      VARCHAR(100) NOT NULL COMMENT '기본 항목(서류 확인·제안서·가격 결정·투찰) 또는 직접 추가 (FR-PLAN-02)',
    done       BOOLEAN      NOT NULL DEFAULT FALSE,
    sort_order INT          NOT NULL DEFAULT 0,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_plan_checklist_item_watch FOREIGN KEY (watch_id) REFERENCES watch (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ───────── 게시판 (FR-BOARD-01) ─────────

-- 시각 두 칸은 DEFAULT·ON UPDATE 없이 서버가 주입한 시계(KST)로 넣는다 (초 미만은 자른 값).
CREATE TABLE IF NOT EXISTS post (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    member_id  BIGINT       NOT NULL,
    category   VARCHAR(20)  NOT NULL COMMENT 'QUESTION 질문 / INFO 정보 공유 / BID_REVIEW 입찰 후기 / FREE 자유',
    title      VARCHAR(100) NOT NULL,
    content    TEXT         NOT NULL,
    bid_no     VARCHAR(20)  NULL COMMENT '붙인 공고번호 (FR-BOARD-03.1)',
    created_at DATETIME     NOT NULL,
    updated_at DATETIME     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_post_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_post_bid FOREIGN KEY (bid_no) REFERENCES bid (bid_no),
    CONSTRAINT ck_post_category CHECK (category IN ('QUESTION', 'INFO', 'BID_REVIEW', 'FREE')),
    KEY idx_post_created_at (created_at, id),
    KEY idx_post_bid (bid_no, created_at, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 댓글과 답글(1단계, FR-BOARD-04). parent_id가 NULL이면 최상위. 지우면 행을 남기고 deleted_at을 적는다.
-- 시각 두 칸은 post처럼 DEFAULT·ON UPDATE 없이 서버가 주입한 시계(KST)로 넣는다.
-- 글을 지우면 댓글도 함께 없어진다 (post_id·parent_id 모두 CASCADE).
CREATE TABLE IF NOT EXISTS comment (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    post_id    BIGINT   NOT NULL,
    parent_id  BIGINT   NULL,
    member_id  BIGINT   NOT NULL,
    content    TEXT     NOT NULL,
    deleted_at DATETIME NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_comment_post FOREIGN KEY (post_id) REFERENCES post (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_parent FOREIGN KEY (parent_id) REFERENCES comment (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_member FOREIGN KEY (member_id) REFERENCES member (id),
    KEY idx_comment_post_parent (post_id, parent_id, created_at, id),
    KEY idx_comment_parent (parent_id, created_at, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 회사 팔로우 (FR-FOLLOW-01). 회원→회사. 회원이 탈퇴해도 행을 지우지 않는다 (팔로워 수는 ACTIVE 회원만 센다).
CREATE TABLE IF NOT EXISTS follow (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    member_id  BIGINT   NOT NULL,
    company_id BIGINT   NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_follow_member_company UNIQUE (member_id, company_id),
    CONSTRAINT fk_follow_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_follow_company FOREIGN KEY (company_id) REFERENCES company (id),
    KEY idx_follow_company (company_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ───────── 운영: 수집 이력 (FR-DATA-05) ─────────

-- 다음 수집 구간은 같은 job_type의 마지막 SUCCESS range_end에서 시작한다 (FR-DATA-01).
CREATE TABLE IF NOT EXISTS collect_log (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    job_type       VARCHAR(10)   NOT NULL COMMENT 'BID 용역 공고 / PRE_SPEC 사전규격 / BID_LIMIT 지역·면허 제한',
    range_start    DATETIME      NOT NULL,
    range_end      DATETIME      NOT NULL,
    status         VARCHAR(10)   NOT NULL COMMENT 'RUNNING / SUCCESS / FAILED',
    inserted_count INT           NOT NULL DEFAULT 0,
    updated_count  INT           NOT NULL DEFAULT 0,
    failed_count   INT           NOT NULL DEFAULT 0,
    retry_count    INT           NOT NULL DEFAULT 0,
    error_code     VARCHAR(10)   NULL COMMENT '조달청 resultCode (22 = 한도 초과)',
    error_message  VARCHAR(1000) NULL,
    started_at     DATETIME      NOT NULL,
    finished_at    DATETIME      NULL COMMENT '소요 시간 = finished_at - started_at',
    PRIMARY KEY (id),
    CONSTRAINT ck_collect_log_job_type CHECK (job_type IN ('BID', 'PRE_SPEC', 'BID_LIMIT')),
    CONSTRAINT ck_collect_log_status CHECK (status IN ('RUNNING', 'SUCCESS', 'FAILED')),
    KEY idx_collect_log_job_status_end (job_type, status, range_end)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;


-- ───────── 공고 제한: 지역·면허 (FR-DATA-07.4) ─────────

CREATE TABLE IF NOT EXISTS bid_region_limit (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    bid_no        VARCHAR(20)  NOT NULL,
    bid_ord       VARCHAR(3)   NOT NULL,
    limit_no      INT          NOT NULL,
    region_name   VARCHAR(100) NULL,
    registered_at DATETIME     NULL,
    collected_at  DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_bid_region_limit (bid_no, bid_ord, limit_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS bid_license_limit (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    bid_no               VARCHAR(20)  NOT NULL,
    bid_ord              VARCHAR(3)   NOT NULL,
    group_no             INT          NOT NULL,
    limit_no             INT          NOT NULL,
    license_code         VARCHAR(20)  NULL,
    license_name         VARCHAR(300) NULL,
    permitted_industries TEXT         NULL,
    registered_at        DATETIME     NULL,
    collected_at         DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_bid_license_limit (bid_no, bid_ord, group_no, limit_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS agency (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    code       VARCHAR(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '수요기관 코드(dminsttCd). 대소문자를 구분한다',
    name       VARCHAR(100) NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_agency_code UNIQUE (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 기관 팔로우 (FR-FOLLOW-03.1). 회원→기관. 회원이 지워지면 팔로우 행도 함께 지운다.
CREATE TABLE IF NOT EXISTS agency_follow (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    member_id  BIGINT   NOT NULL,
    agency_id  BIGINT   NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_agency_follow_member_agency UNIQUE (member_id, agency_id),
    CONSTRAINT fk_agency_follow_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT fk_agency_follow_agency FOREIGN KEY (agency_id) REFERENCES agency (id),
    KEY idx_agency_follow_agency (agency_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 최근 본 공고 (FR-BID-08.1). 회원당 공고 1줄, 3개만 남김. viewed_at은 DEFAULT 없이 서버가 주입한 시계(KST)로 넣는다. bid_no는 FK 없음.
CREATE TABLE IF NOT EXISTS recent_bid (
    id        BIGINT      NOT NULL AUTO_INCREMENT,
    member_id BIGINT      NOT NULL,
    bid_no    VARCHAR(20) NOT NULL,
    viewed_at DATETIME    NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_recent_bid_member_bid UNIQUE (member_id, bid_no),
    CONSTRAINT fk_recent_bid_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    KEY idx_recent_bid_member_viewed (member_id, viewed_at, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 기관 리뷰 (FR-REVIEW-02). 회원당 기관 1개. 시각 두 칸은 post처럼 DEFAULT·ON UPDATE 없이 서버가 주입한 시계(KST)로 넣는다.
CREATE TABLE IF NOT EXISTS agency_review (
    id                    BIGINT   NOT NULL AUTO_INCREMENT,
    agency_id             BIGINT   NOT NULL,
    member_id             BIGINT   NOT NULL,
    rating_change         TINYINT  NOT NULL COMMENT '과업 변경 빈도 1~5',
    rating_payment        TINYINT  NOT NULL COMMENT '대금 지급 1~5',
    rating_communication  TINYINT  NOT NULL COMMENT '소통 1~5',
    content               TEXT     NOT NULL,
    created_at            DATETIME NOT NULL,
    updated_at            DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_agency_review_agency FOREIGN KEY (agency_id) REFERENCES agency (id),
    CONSTRAINT fk_agency_review_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT ck_agency_review_change CHECK (rating_change BETWEEN 1 AND 5),
    CONSTRAINT ck_agency_review_payment CHECK (rating_payment BETWEEN 1 AND 5),
    CONSTRAINT ck_agency_review_communication CHECK (rating_communication BETWEEN 1 AND 5),
    CONSTRAINT uk_agency_review_member_agency UNIQUE (member_id, agency_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 회사 입찰 참가 이력 (FR-REVIEW-04.3, D-106). 조달청 개찰결과로 확인한 회사·공고. 기관 코드는 확인할 때 최신 차수 값을 저장하고 바꾸지 않는다.
CREATE TABLE IF NOT EXISTS company_bid_participation (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    company_id   BIGINT      NOT NULL,
    bid_no       VARCHAR(20) NOT NULL COMMENT '공고번호',
    agency_code  VARCHAR(20) NOT NULL COMMENT '확인할 때 최신 차수 demand_agency_code',
    verified_at  DATETIME    NOT NULL COMMENT '확인 시각 (KST)',
    PRIMARY KEY (id),
    CONSTRAINT fk_company_bid_participation_company FOREIGN KEY (company_id) REFERENCES company (id) ON DELETE CASCADE,
    CONSTRAINT uk_company_bid_participation UNIQUE (company_id, bid_no),
    KEY idx_company_bid_participation_agency (agency_code, company_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- AI 질문 (FR-AI-01.7). 접수 때 PENDING으로 넣고, 답 만들기는 다른 세부가 상태를 바꾼다. 회원 삭제 때 같이 지운다.
CREATE TABLE IF NOT EXISTS ai_question (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    member_id    BIGINT       NOT NULL,
    target_type  VARCHAR(10)  NOT NULL COMMENT 'BID 공고 / PRE_SPEC 사전규격',
    target_no    VARCHAR(40)  NOT NULL COMMENT '대상 번호 (공고 bid_no 또는 사전규격 pre_spec_no)',
    task         VARCHAR(20)  NOT NULL DEFAULT 'CHAT' COMMENT 'CHAT 질문 / CHECKLIST 준비할 것 만들기 (FR-PRESPEC-02.4) / QUALIFICATION 자격 설명 (FR-BID-06.7)',
    question     VARCHAR(1000) NOT NULL COMMENT '코드포인트 500자는 서비스가 검사. H2가 UTF-16으로 세서 여유',
    status       VARCHAR(10)  NOT NULL COMMENT 'PENDING 접수 / RUNNING 처리 중 / DONE 완료 / FAILED 실패',
    answer_json  MEDIUMTEXT   NULL COMMENT '완료한 답 (JSON)',
    error_code   VARCHAR(30)  NULL COMMENT '실패 이유 코드',
    canceled     BOOLEAN      NULL COMMENT '답한 시점에 공고가 취소공고였는지. 사전규격은 NULL (정한 것 21)',
    collected_at DATETIME     NULL COMMENT '답에 쓴 자료의 기준 시각',
    created_at   DATETIME     NOT NULL COMMENT '접수 시각 (KST)',
    started_at   DATETIME     NULL COMMENT '처리 시작 시각',
    finished_at  DATETIME     NULL COMMENT '처리 끝 시각',
    PRIMARY KEY (id),
    CONSTRAINT fk_ai_question_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT ck_ai_question_type CHECK (target_type IN ('BID', 'PRE_SPEC')),
    CONSTRAINT ck_ai_question_task CHECK (task IN ('CHAT', 'CHECKLIST', 'QUALIFICATION')),
    CONSTRAINT ck_ai_question_status CHECK (status IN ('PENDING', 'RUNNING', 'DONE', 'FAILED')),
    INDEX idx_ai_question_member_status (member_id, status),
    INDEX idx_ai_question_status_created (status, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 알림 (FR-NOTI-01.1). 같은 (회원, 종류, 대상)은 한 번만 저장한다. 회원 삭제 때 같이 지운다.
CREATE TABLE IF NOT EXISTS notification (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    member_id  BIGINT      NOT NULL,
    type       VARCHAR(30) NOT NULL COMMENT '알림 종류 (PRE_SPEC_BID_OPENED·WATCH_DEADLINE·WATCH_CHANGED·WATCH_CANCELED·COMMENT_NEW·MATCH_NEW·AGENCY_NEW·MEMBER_JOINED)',
    target_key VARCHAR(60) NOT NULL COMMENT '중복 방지용 대상 키',
    link_id    VARCHAR(40) NOT NULL COMMENT '눌렀을 때 이동할 대상 번호',
    read_at    DATETIME    NULL COMMENT '읽은 시각 (KST). 안 읽었으면 NULL',
    created_at DATETIME    NOT NULL COMMENT '만든 시각 (KST)',
    PRIMARY KEY (id),
    CONSTRAINT fk_notification_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT ck_notification_type CHECK (type IN ('PRE_SPEC_BID_OPENED', 'WATCH_DEADLINE', 'WATCH_CHANGED', 'WATCH_CANCELED', 'COMMENT_NEW', 'MATCH_NEW', 'AGENCY_NEW', 'MEMBER_JOINED')),
    CONSTRAINT uk_notification_member_type_target UNIQUE (member_id, type, target_key),
    KEY idx_notification_member_created (member_id, created_at, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 회원이 끈 알림 종류 (FR-NOTI-04.1). 행이 있으면 그 종류는 끈 것이다. 회원 삭제 때 같이 지운다.
CREATE TABLE IF NOT EXISTS notification_mute (
    member_id  BIGINT      NOT NULL,
    type       VARCHAR(30) NOT NULL COMMENT '끈 알림 종류 (notification.type과 같은 6종)',
    created_at DATETIME    NOT NULL COMMENT '끈 시각 (KST)',
    PRIMARY KEY (member_id, type),
    CONSTRAINT fk_notification_mute_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT ck_notification_mute_type CHECK (type IN ('PRE_SPEC_BID_OPENED', 'WATCH_DEADLINE', 'WATCH_CHANGED', 'WATCH_CANCELED', 'COMMENT_NEW', 'MATCH_NEW', 'AGENCY_NEW', 'MEMBER_JOINED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 사전규격 체크리스트 저장본 (FR-PRESPEC-02.3). 한 사전규격에 한 행. 번호 칸은 pre_spec과 달리 utf8mb4_bin으로 대소문자를 구분한다 (콜레이션이 달라 pre_spec에 FK를 걸지 않는다).
-- FK를 두지 않는다: 만들기(02.5)는 사전규격이 있는 걸 확인한 뒤에만 저장한다.
CREATE TABLE IF NOT EXISTS pre_spec_checklist (
    pre_spec_no VARCHAR(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '사전규격번호. 대소문자를 구분한다',
    result_json JSON     NOT NULL COMMENT '체크리스트 결과(sections·citations·notice)',
    made_at     DATETIME NOT NULL COMMENT '만든 시각(KST)',
    PRIMARY KEY (pre_spec_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '사전규격 체크리스트 저장본';

-- 공고 3줄 요약 저장본 (FR-AI-02.3). 한 (공고번호, 차수)에 한 행. FK를 두지 않는다(만들기는 공고가 있는 걸 확인한 뒤에만 저장).
CREATE TABLE IF NOT EXISTS bid_summary (
    bid_no     VARCHAR(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '공고번호. 대소문자를 구분한다',
    bid_ord    VARCHAR(3) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '공고차수',
    lines_json TEXT     NOT NULL COMMENT '3줄 요약(문자열 배열 JSON)',
    made_at    DATETIME NOT NULL COMMENT '만든 시각(KST)',
    PRIMARY KEY (bid_no, bid_ord)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '공고 3줄 요약 저장본';

-- 공고 변경 해설 저장본 (FR-AI-06.3). 한 (공고번호, 차수)에 한 행. FK를 두지 않는다(만들기는 변경 행이 있는 걸 확인한 뒤에만 저장).
CREATE TABLE IF NOT EXISTS bid_change_note (
    bid_no    VARCHAR(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '공고번호. 대소문자를 구분한다',
    bid_ord   VARCHAR(3) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '공고차수',
    note_text TEXT     NOT NULL COMMENT '변경 해설 글',
    made_at   DATETIME NOT NULL COMMENT '만든 시각(KST)',
    PRIMARY KEY (bid_no, bid_ord)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '공고 변경 해설 저장본';

-- 개찰 결과 저장본 (FR-BID-07.2). 한 공고에 머리 한 행. bid_notice와 콜레이션이 달라 FK를 두지 않는다(bid_summary와 같음).
CREATE TABLE IF NOT EXISTS bid_opening_result (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    bid_no     VARCHAR(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '공고번호. 대소문자를 구분한다',
    status     VARCHAR(10) NOT NULL COMMENT 'OK 또는 EMPTY',
    fetched_at DATETIME    NOT NULL COMMENT '개찰결과를 가져온 시각(KST)',
    CONSTRAINT uk_bid_opening_result_bid_no UNIQUE (bid_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '개찰 결과 저장본(머리)';

-- 개찰 결과 줄 (FR-BID-07.2). 머리를 지우면 줄도 함께 지워진다.
CREATE TABLE IF NOT EXISTS bid_opening_row (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    result_id    BIGINT        NOT NULL COMMENT '머리 id',
    seq          INT           NOT NULL COMMENT '저장 순서(0부터)',
    opening_rank INT           NULL COMMENT '순위',
    company_name VARCHAR(200)  NULL COMMENT '업체명',
    business_no  VARCHAR(10)   NULL COMMENT '사업자번호',
    bid_amount   BIGINT        NULL COMMENT '투찰금액(원)',
    bid_rate     DECIMAL(9, 3) NULL COMMENT '투찰률',
    remark       VARCHAR(200)  NULL COMMENT '비고',
    CONSTRAINT fk_bid_opening_row_result FOREIGN KEY (result_id) REFERENCES bid_opening_result (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '개찰 결과 줄';
