# 07. REST API 명세서

- 출처: 노션 「기능명세서 v2」 1차·2차 API 표 · 「설계」 API 규칙 (2026-11-24 사본). 차수는 `docs/features.md` 기준으로 다시 나눴다.
- 최종 기준: 2026-12-21 develop. 아래 두 표의 주소는 컨트롤러(`backend/src/main/java/**/controller`)와 맞췄다.
- **설계 단계**에는 이 표로 백·프론트 약속을 맞춘다. **구현부터는 Swagger UI가 실제 명세**이고, 이 표는 처음 설계 기록으로 남긴다 (2026-11-02 결정, NFR-09).
- 작성: 방지은 · 검토: 김예진 ("이 화면에 필요한 데이터가 다 오는지").

## 규칙

- 모든 경로는 `/api/...`로 시작하고, Controller `@RequestMapping("/api/<도메인>")`에 쓴다 (D-22).
- 아래 표의 URL은 **서버 경로**다. 프론트 `api/` 모듈은 `baseURL: '/api'`라 `/bids`처럼 `/api`를 빼고 호출한다 (D-22).
- 리소스는 복수형 명사. 목록 페이징은 `page`, `size`, `sort`로 통일.
- 공통 응답 `{ success, data, error }`. 날짜는 ISO 8601 + `+09:00` (`CLAUDE.md` 백·프론트 약속).
- 인증: JWT. Access는 메모리, Refresh는 HttpOnly·SameSite=Lax 쿠키, 배포에서는 Secure도 (D-13, D-82).
- 실시간이 아닌 데이터는 수집 기준 시각을 함께 내려 준다: 공공데이터 응답(홈·검색·상세·맞춤)의 `data`에 `collectedAt` (마지막 성공 수집 끝 시각, D-24 2번).
- 목록 응답은 `data: { items, page, size, totalCount }` (D-24 1번). 공공데이터 목록이면 `collectedAt`도 함께.
- `page`는 **1부터** 센다 (D-28 1번). `size` 기본 20.
- 표의 인증 `—`는 비로그인도 된다는 뜻이다. 홈·검색·상세는 **선택 인증**이다 (D-28 2번). 로그인했으면 홈·검색 카드의 `watched`와 상세의 `watched`·`memo`를 그 회사의 찜으로 채운다 (FR-WATCH-01.3·01.4). 비로그인이면 `false`·`null`이다. 공개로 열린 목록·상세는 `/api/pre-specs`(목록)·`/api/bids/{bidNo}`·`/api/agencies/{agencyCode}`·`/api/pre-specs/{preSpecNo}`다 (맞춤 `/recommended`는 로그인 필요).
- Refresh 쿠키 Path는 `/api/auth` (재발급·로그아웃 둘 다 쿠키가 가야 한다, D-24 3번).
- `{bidNo}`는 공고번호만 받고 최신 차수로 응답한다. 응답에 차수 `bidNoticeOrd`를 넣는다 (D-24 4번).

```json
{ "success": true, "data": { }, "error": null }
{ "success": false, "data": null, "error": { "code": "BID_NOT_FOUND", "message": "..." } }
```

- 오류 `error`에는 선택 칸 `details`(객체)가 올 수 있다 (D-88 2번). 값이 필요한 오류만 내리고, 없는 오류에는 `details` 키 자체가 없다. 지금 쓰는 곳: 리뷰 쓰기 409 `details.reviewId`.

## 1차 API

✏️ = 11/24 결정(D-02~D-10)으로 노션 v2와 달라질 행. (정할 것)은 `features.md` 8장 결정 뒤에 채운다.

| 기능 | Method | URL | 인증 | FR |
|---|---|---|---|---|
| 가입 (새 회사 + 대표) ✏️ | POST | `/api/auth/signup` | — | USER-01 |
| 이메일 중복 확인 | GET | `/api/auth/email-check?email=` | — | USER-01 |
| 로그인 | POST | `/api/auth/login` | — | USER-02 |
| 토큰 재발급 | POST | `/api/auth/refresh` | Refresh | USER-02 |
| 로그아웃 | POST | `/api/auth/logout` | Refresh | USER-02 |
| 비밀번호 재설정 메일 요청 | POST | `/api/auth/password-reset/request` | — | USER-08 |
| 새 비밀번호 저장 | POST | `/api/auth/password-reset/confirm` | — | USER-08 |
| 구글 로그인 | POST | `/api/auth/google` | — | USER-10 |
| 구글로 가입 | POST | `/api/auth/google/signup` | — | USER-10 |
| 구글 잇기 | POST | `/api/auth/google/link` | — | USER-10 |
| 네이버 로그인 | POST | `/api/auth/naver` | — | USER-10 |
| 네이버로 가입 | POST | `/api/auth/naver/signup` | — | USER-10 |
| 네이버 잇기 | POST | `/api/auth/naver/link` | — | USER-10 |
| 내 정보 조회·수정 | GET / PATCH | `/api/members/me` | ✅ | USER-05 |
| 비밀번호 변경 | PATCH | `/api/members/me/password` | ✅ | USER-05 |
| 탈퇴 | DELETE | `/api/members/me` | ✅ | USER-05 |
| 탈퇴 창용 다시 가입 날짜 조회 | GET | `/api/members/me/rejoin-date` | ✅ | USER-09 |
| 홈 | GET | `/api/home` | — | BID-01 |
| 공고 검색 | GET | `/api/bids?keyword=&agency=&agencyCode=&minPrice=&maxPrice=&closeFrom=&closeTo=&category=&negotiation=&includeClosed=&page=&size=&sort=` | — | BID-02 |
| 분류 목록 | GET | `/api/bids/categories` | 검색 조건 | BID-02 |
| 공고 상세 | GET | `/api/bids/{bidNo}` | — | BID-03 |
| 회사 프로필 ✏️ | GET / PUT | `/api/companies/me` | ✅ (수정은 대표) | USER-03 |
| 지역 목록 ✏️ | GET | `/api/regions` | ✅ | USER-03 |
| 면허 검색 ✏️ | GET | `/api/licenses?keyword=` | ✅ | USER-03 |
| 회사 조건 ✏️ | GET / PUT | `/api/companies/me/conditions` | ✅ (수정은 대표) | USER-04 |
| 초대 코드 조회·재발급 (「초대 코드」 절) | GET / POST | `/api/companies/me/invite-code` | ✅ (기업 대표) | USER-07 |
| 우리 회사 구성원 목록 (「우리 회사 구성원 목록」 절) | GET | `/api/companies/me/members` | ✅ (기업 회원) | USER-07 |
| 맞춤 목록 ✏️ | GET | `/api/bids/recommended?sort=&page=&size=` → `data: { items, page, size, totalCount, collectedAt }` | ✅ | MATCH-01 |
| 사전규격 검색 | GET | `/api/pre-specs?keyword=&agency=&minPrice=&maxPrice=&closeFrom=&closeTo=&includeClosed=&page=&size=&sort=` | — | BID-02 |
| 맞춤 사전규격 ✏️ | GET | `/api/pre-specs/recommended?sort=&page=&size=` → `data: { items(PreSpecSummary), page, size, totalCount, collectedAt }` | ✅ | MATCH-01 |
| 공고 찜 / 해제 ✏️ | POST / DELETE | `/api/watches/{bidNo}` | ✅ | WATCH-01 |
| 사전규격 찜 / 해제 ✏️ | POST / DELETE | `/api/watches/pre-specs/{preSpecNo}` (D-30 2번, D-37 1번) | ✅ | WATCH-01 |
| 메모 | PATCH | `/api/watches/{bidNo}/memo` · `/api/watches/pre-specs/{preSpecNo}/memo` (D-37 1번) | ✅ | WATCH-02 |
| 찜에 체크리스트 항목 여러 개 담기 (「찜·보드」 절) | POST | `/api/watches/{bidNo}/checklist` · `/api/watches/pre-specs/{preSpecNo}/checklist` | ✅ | PLAN-06 |
| 내 찜 목록 ✏️ | GET | `/api/watches?sort=closeAt&page=&size=&status=&type=` (공고·사전규격 찜을 한 목록, D-37 2번. status: ACTIVE·CLOSED·STOPPED, type: BID·PRE_SPEC, 빈 값은 전체) | ✅ | WATCH-03 |
| 보드 ✏️ | GET | `/api/plans` (페이지 없음, D-37 4번) | ✅ | PLAN-01 |
| 단계 변경 ✏️ | PATCH | `/api/plans/{watchId}/stage` | ✅ | PLAN-01 |
| 포기 / 되돌리기 ✏️ | POST / DELETE | `/api/plans/{watchId}/give-up` (D-30 5번, D-37 3번) | ✅ | PLAN-01 |
| 체크리스트 | GET / POST | `/api/plans/{watchId}/checklist` | ✅ | PLAN-02 |
| 체크 항목 수정·삭제 | PATCH / DELETE | `/api/checklist-items/{itemId}` | ✅ | PLAN-02 |
| 수집 이력 (Should) | GET | `/api/admin/collect-logs` | 관리자 | ADMIN-01 |

수집은 API가 아니라 스케줄러(배치)로 돈다.

## 1차 응답 필드

화면 목 데이터의 기준이다 (D-26 2번: 회사·조건·맞춤 화면은 이 필드로 12/2 전에 목을 만든다). 정한 이유는 D-28.
금액은 원 단위 정수(`number`), 날짜·시각은 ISO 8601 + `+09:00`, 값이 없으면 `null`.
찜·보드 필드는 예진이 채운다 (D-26) → 아래 「찜·보드」 (D-37).

### 공고 카드 `BidSummary` (홈·검색·맞춤·찜 목록 공통, D-28 2번)

| 필드 | 타입 | 뜻 |
|---|---|---|
| `bidNoticeNo` | string | 공고번호 (`/bids/:bidNo`) |
| `bidNoticeOrd` | string | 최신 차수 (`"000"`, `"001"` …) |
| `title` | string | 공고명 |
| `demandAgencyName` | string | 수요기관명 |
| `estimatedPrice` | number \| null | 추정가격 |
| `budgetAmount` | number \| null | 배정예산 |
| `closeAt` | string \| null | 입찰마감. 입찰마감이 비면 개찰일시 (FR-DATA-04). 취소공고에도 대체할지는 FR-DATA-02·04 `/req` |
| `noticeKind` | string | 공고종류 `ntceKindNm` 그대로 (등록공고·변경공고·취소공고 등). 재공고는 이 값이 아니라 `reNtceYn`으로 판별하므로(`api-notes.md` 6장) 카드에 재공고 표시가 필요하면 FR-DATA-02 `/req`에서 필드를 정한다 |
| `isNegotiation` | boolean | 협상에 의한 계약 여부 (낙찰방법코드로 판별) |
| `watched` | boolean | 우리 회사가 찜했는지. 비로그인이면 `false` (공개 API는 선택 인증) |
| `score` | number | **맞춤 목록에만**. 맞은 항목 수(정수): 관심 키워드마다 +1 · 관심 분류 +1. 예산은 세지 않는다 (D-74). 관심 키워드·분류를 둘 다 저장하지 않은 회사는 0 (`docs/requirements/MATCH.md` 정한 것 3번) |
| `matchedKeywords` | string[] | **맞춤 공고 목록에만**. 맞은 관심 키워드, 저장한 글자 그대로·저장 순서. 맞은 것이 없어도 키는 늘 있고 `[]` (FR-MATCH-02.2) |
| `matchedCategory` | string \| null | **맞춤 공고 목록에만**. 맞은 관심 분류(공고의 중분류 이름 그대로). 안 맞거나 관심 분류가 없으면 `null`. `matchedKeywords` 개수 + (`matchedCategory`가 `null`이 아니면 1) = `score` |

### 홈 `GET /api/home` (BID-01, D-51)

비로그인 공개 (선택 인증). 목록 모양(D-24 2번)의 예외: 구역이 둘이고 `page`·`size`가 없다.

| 필드 | 타입 | 뜻 |
|---|---|---|
| `collectedAt` | string \| null | 마지막 성공 수집 끝 시각 (D-24 2번). 성공 수집이 없으면 `null`, 나머지는 정상 |
| `closingSoon.totalCount` | number | 마감 임박(KST 날짜 D-day~D-3, 마감 정각까지) 전체 건수. 상한과 무관 |
| `closingSoon.items` | `BidSummary[]` | 마감 가까운 순 최대 6개 |
| `today.totalCount` | number | 오늘(KST) 처음 올라온 공고(첫 차수 공고일시 기준) 전체 건수. 화면 「오늘 올라온 공고 N건」 |
| `today.items` | `BidSummary[]` | 최신순 최대 6개 |
| `today.fields` | `{name, count, items}[]` | 오늘 올라온 공고 건수가 많은 중분류 최대 3개 (같으면 이름순, 중분류가 빈 공고는 제외). `name`은 중분류 이름, `count`는 그 분야 오늘 건수, `items`는 분야마다 오늘 최신순 `BidSummary` 최대 5개. 최신 차수 행의 중분류 기준. 오늘 0건이면 `[]` |

- 두 구역 모두 최신 차수가 취소공고인 것과 이미 마감된 것은 뺀다. 마감이 없는 공고(`closeAt: null`)는 `today`에만 들어간다. 한 공고가 두 구역에 모두 들어갈 수 있다. 자세한 경계는 `docs/requirements/BID.md` FR-BID-01.
- `items[].watched`·`today.fields[].items[].watched`는 로그인했으면 그 회사의 찜 여부(같은 회사 다른 사람이 찜한 것·포기한 찜도 `true`), 비로그인이면 `false` (FR-WATCH-01.3). `score`는 없다.

### 공고 검색 `GET /api/bids` (BID-02)

비로그인 공개. 조건은 모두 선택이고 서로 AND다. 아는 조건만 읽고 모르는 파라미터는 무시한다.

| 파라미터 | 타입 | 기본값 | 뜻 |
|---|---|---|---|
| `keyword` | string | — | 공고명 검색어. 공백으로 나눈 낱말을 모두 포함 (대소문자 무시). 앞뒤 공백을 지운 뒤 100자 이하 |
| `agency` | string | — | 수요기관명 일부 (공고기관은 보지 않음, 대소문자 무시). 앞뒤 공백을 지운 뒤 100자 이하 |
| `agencyCode` | string | — | 수요기관 코드. 정확히 일치 (대소문자·뒤 공백까지 글자 그대로, 기관 상세와 같음). `agency`와 함께 오면 둘 다 맞아야 한다. 앞뒤 공백을 지운 뒤 20자 이하, 넘으면 400 |
| `minPrice`·`maxPrice` | number | — | **표시 금액** 범위(원, 0 이상, 양 끝 포함). 표시 금액 = 추정가격이 1 초과면 추정가격, 아니면 배정예산이 1 초과면 배정예산, 둘 다 아니면 없음 (BID.md FR-BID-02 정한 것 6번). 금액이 없는 공고는 이 조건이 있으면 빠진다. `minPrice` ≤ `maxPrice` |
| `closeFrom`·`closeTo` | string | — | 마감일 범위 `yyyy-MM-dd` (KST, 양 끝 포함: `closeFrom` 00:00 이상 ~ `closeTo` 다음 날 00:00 미만). 마감일이 없는 공고는 이 조건이 있으면 빠진다. `closeFrom` ≤ `closeTo` |
| `category` | string | — | 공공조달 **중분류 이름**. 정확히 일치 (대소문자 무시). 앞뒤 공백을 지운 뒤 100자 이하 |
| `negotiation` | boolean | — | `true`면 협상에 의한 계약만 (`true`/`false`) |
| `includeClosed` | boolean | `false` | `true`면 마감된 공고도 포함 (`true`/`false`) |
| `sort` | string | `latest` | `latest`(최신순) \| `closeAt`(마감 임박순) \| `price`(표시 금액 높은순, 금액 없음은 맨 끝). 대소문자 정확히 |
| `page` | number | `1` | 쪽 번호 (1부터) |
| `size` | number | `20` | 쪽 크기 (1~100) |

응답 `data`: `{ items: BidSummary[], page, size, totalCount, collectedAt }`

- 400 `INVALID_INPUT`: `page` < 1, `size`가 1~100 밖, 금액이 음수이거나 `minPrice` > `maxPrice`, `closeFrom` > `closeTo`, 날짜가 `yyyy-MM-dd`가 아님(`2026-12-03T00:00` 포함), 숫자·불리언 형식 오류, `sort`가 위 세 값이 아님, 텍스트 조건이 정리 후 100자 초과.
- 빈 값(`sort=`, `includeClosed=`)은 기본값으로 본다. 자세한 경계는 `docs/requirements/BID.md` FR-BID-02.

### 분류 목록 `GET /api/bids/categories` (BID-02, D-61)

비로그인 공개. 검색 화면의 분류 선택지를 대분류로 묶어 돌려준다. 건수는 공고 검색과 **같은 조건**으로 센다 (BUG-1306). 조건은 모두 선택이고 서로 AND다.

| 파라미터 | 뜻 |
|---|---|
| `keyword`·`agency`·`agencyCode`·`minPrice`·`maxPrice`·`closeFrom`·`closeTo`·`negotiation`·`includeClosed` | 공고 검색과 같다 (위 「공고 검색」 표) |
| `category`·`page`·`size`·`sort` | 무시한다 (다른 분류 건수가 그대로 보이게) |

- 조건이 없으면 마감 전 전체 공고 건수다. 조건에 맞는 공고가 없는 분류는 목록에 없고, 맞는 공고가 모두 마감된 분류(`includeClosed` 아님)는 건수 0으로 남는다.
- 400 `INVALID_INPUT`: 금액이 음수이거나 `minPrice` > `maxPrice`, `closeFrom` > `closeTo`, 날짜·숫자·불리언 형식 오류, `keyword`·`agency`가 정리 후 100자 초과 (검색과 같은 규칙).

응답 `data`: `{ groups: [{ largeName, count, categories: [{ name, count }] }], collectedAt }`

| 필드 | 타입 | 뜻 |
|---|---|---|
| `groups[].largeName` | string \| null | 대분류 이름. 대분류가 없는 묶음은 `null` (화면 「기타」) |
| `groups[].count` | number | 묶음 안 건수 합 |
| `groups[].categories[].name` | string | 중분류 이름. 검색 `category`에 그대로 쓴다 |
| `groups[].categories[].count` | number | 마감 전 공고 수 (마감 시각이 지금 이후이거나 없음, 최신 차수·취소 제외) |
| `collectedAt` | string \| null | 마지막 성공 수집 끝 (+09:00) |

- 정렬: 묶음은 건수 많은 순 (같으면 이름순, `null`은 맨 끝). 묶음 안은 건수 많은 순 (같으면 이름순).
- 같은 중분류가 여러 대분류에 있으면 건수가 많은 대분류 한 곳에 합쳐 둔다. 대소문자만 다른 이름은 한 줄로 합친다.
- 근거: `docs/requirements/BID.md` 정한 것 50~58번.

### 공고 상세 `GET /api/bids/{bidNo}` (BID-03, D-54)

비로그인 공개 (선택 인증). 공고번호의 **최신 차수 한 행**이다. 최신 차수가 취소공고여도, 마감이 지나도 나온다 (`status`로 알림).

- 경로 값: 서버가 앞뒤 공백(전각 포함)을 지우고 **대문자로 바꿔** 찾는다. 형식(`R26BK…`)은 검사하지 않는다. 응답 `bidNoticeNo`는 DB 값이다.
- 오류: 비었거나 정리 후 20자를 넘으면 400 `INVALID_INPUT`, 없는 공고번호면 404 `BID_NOT_FOUND` (D-52).

| 필드 | 타입 | 뜻 |
|---|---|---|
| `bidNoticeNo` | string | 공고번호 |
| `bidNoticeOrd` | string | 최신 차수 (`000`·`001`…) |
| `title` | string | 공고명 |
| `status` | string | `"ACTIVE"` / `"CANCELED"`(취소됨) |
| `noticeKind` | string \| null | 공고 종류 (등록공고·변경공고·취소공고 등) |
| `demandAgencyCode` | string \| null | 수요기관 코드 (최신 차수). 기관 상세 `/api/agencies/{agencyCode}`로 가는 값. 없거나 빈 값이면 null이고 화면은 기관명을 링크로 만들지 않는다 (REVIEW-01.6) |
| `demandAgencyName` | string \| null | 수요기관 |
| `noticeAgencyName` | string \| null | 공고기관 |
| `estimatedPrice` | number \| null | 추정가격(원). 원본 그대로 (1원·0원 포함, 어떻게 보일지는 화면) |
| `budgetAmount` | number \| null | 배정예산(원). 원본 그대로 |
| `closeAt` | string \| null | 입찰 마감. 마감이 비어 있으면 개찰일시로 채운 값 (FR-DATA-04) |
| `openAt` | string \| null | 개찰일시 |
| `noticedAt` | string \| null | 공고일. 최신 차수 기준, `+09:00`, 없으면 `null` (FR-BID-03.17) |
| `contractMethod` | string \| null | 계약방법 |
| `awardMethodName` | string \| null | 낙찰방법 |
| `isNegotiation` | boolean | 협상에 의한 계약(낙찰방법 코드 `낙030005`)이면 `true` |
| `detailUrl` | string \| null | 나라장터 원문 링크 (API `bidNtceDtlUrl` 그대로) |
| `attachments` | `{ fileName: string \| null, url: string }[]` | 첨부 목록. 늘 배열이다 (없으면 `[]`) |
| `collectedAt` | string \| null | 마지막 성공 수집 끝 시각 (D-24 2번). 없으면 `null` |
| `watched` | boolean | 우리 회사가 찜했는지 (포기한 찜도 `true`). 비로그인이면 `false` |
| `memo` | string \| null | 우리 회사 찜의 메모. 찜하지 않았거나 메모가 없거나 비로그인이면 `null` |
| `watchId` | number \| null | 우리 회사 찜의 번호 (포기한 찜도 나온다). `/api/plans/{watchId}/…`에 쓴다. 찜하지 않았거나 비로그인이면 `null` (FR-WATCH-01.9, D-109) |
| `preSpecNo` | string \| null | 이 공고가 나오기 전의 사전규격 번호 (최초 차수 원문 `bfSpecRgstNo`가 `pre_spec`에 있을 때). 없으면 `null` (FR-DATA-10.1) |
| `preSpecLeadDays` | number \| null | 사전규격 등록일 → 최초 공고일의 KST 날짜 차이(일). 같은 날이면 `0`, 계산할 수 없거나 음수면 `null`. 공고가 정정돼도 그대로 |

- 시각은 모두 `2026-11-11T10:00:00+09:00` 모양. 값이 `null`이어도 키는 늘 있다.
- D-day 글자는 주지 않는다 (화면이 `closeAt`으로 계산). 자세한 경계는 `docs/requirements/BID.md` FR-BID-03.

### 변경 내역 `GET /api/bids/{bidNo}/changes` (BID-05)

비로그인 공개. 공고번호 하나의 **차수별 변경 타임라인**이다. 경로 값은 공고 상세와 같이 앞뒤 공백을 지우고 대문자로 바꿔 찾는다. 근거: `docs/requirements/BID.md` FR-BID-05 정한 것 6~15번.

- 오류: 비었거나 정리 후 20자를 넘으면 400 `INVALID_INPUT`, 없는 공고번호면 404 `BID_NOT_FOUND`.

| 필드 | 타입 | 뜻 |
|---|---|---|
| `bidNoticeNo` | string | 공고번호 (DB 값) |
| `steps` | array | 차수별 변경. 오래된 변경부터 |
| `steps[].bidNoticeOrd` | string | 이 변경이 일어난 차수 |
| `steps[].prevBidOrd` | string | 비교한 바로 앞 차수 |
| `steps[].changedAt` | string | 이 차수(뒤 차수)를 나라장터에 올린 시각 (`registered_at`), 없으면 `null` |
| `steps[].changes[].type` | string | 바뀐 항목 (아래 표) |
| `steps[].changes[].oldValue` | string \| null | 앞 값 |
| `steps[].changes[].newValue` | string \| null | 뒤 값 |
| `steps[].explanation` | object \| null | 이 차수의 변경 해설 `{ text, madeAt }`. 키는 항상 있고, `madeAt`은 `2026-12-09T12:00:00+09:00` 모양 (FR-AI-06.5) |
| `collectedAt` | string \| null | 마지막 성공 수집 끝 시각. 없으면 `null` |

| `type` | 뜻 | 앞 값 → 뒤 값 |
|---|---|---|
| `CLOSE_AT` | 마감일시 | 일시 → 일시 |
| `OPEN_AT` | 개찰일시 | 일시 → 일시 |
| `ESTIMATED_PRICE` | 추정가격 | 금액 → 금액 |
| `BUDGET_AMOUNT` | 배정예산 | 금액 → 금액 |
| `TITLE` | 공고명 | 글자 → 글자 |
| `ATTACHMENT_REMOVED` | 첨부 빠짐 | 파일 이름 → `null` |
| `ATTACHMENT_ADDED` | 첨부 더해짐 | `null` → 파일 이름 |

- 값 형식: 일시(`CLOSE_AT`·`OPEN_AT`)만 `2026-11-11T10:00:00+09:00` 모양이다. 금액은 정수 문자열(예 `"1401818182"`)이다. 값이 없으면 `null`이다.
- `steps: []`: 차수가 하나뿐이거나 첫 차수와 취소만 있는 공고. 화면은 「변화 없음」을 보인다.
- 비교하는 항목이 그대로인 정정 차수는 `changes: []`로 나온다.
- 같은 이름인데 내용만 바뀐 첨부는 알 수 없어 변경으로 나오지 않는다.
- 변경 계산이 실패한 공고는 06.5 재실행 전까지 「변화 없음」(`steps: []`)으로 나온다.
- `explanation: null`은 「아직 만드는 중」과 「만들 수 없음」을 가르지 않는다. 해설이 없거나 읽기에 실패해도 나머지 응답은 그대로 나온다.
- 기존 07 표(변경 내역 줄)와 같은 주소이며, 응답 모양은 이 절이 기준이다.

### AI 3줄 요약 `GET /api/bids/{bidNo}/summary` (AI-02.5)

비로그인 공개. 공고번호 하나의 **최신 차수** AI 3줄 요약을 돌려준다. 경로 값은 공고 상세와 같이 앞뒤 공백을 지우고 대문자로 바꿔 찾는다. 근거: `docs/requirements/AI.md` FR-AI-02 정한 것 10·12, 02.5.

- 오류: 비었거나 정리 후 20자를 넘으면 400 `INVALID_INPUT`, 없는 공고번호면 404 `BID_NOT_FOUND`.

| 필드 | 타입 | 뜻 |
|---|---|---|
| `bidNoticeNo` | string | 공고번호 (DB 값) |
| `bidNoticeOrd` | string | 최신 차수 |
| `summary` | object \| null | 요약. 없으면 `null` (키는 늘 있다) |
| `summary.lines` | string[3] | 1줄 자격, 2줄 금액·평가방식, 3줄 일정 |
| `summary.madeAt` | string | 요약을 만든 시각 (`2026-12-08T12:00:00+09:00` 모양) |

- `summary: null`은 「만드는 중」과 「만들 수 없음」을 가르지 않는다. 저장된 줄이 3개가 아니거나 읽기 오류가 나도 `null`이다 (서버는 WARN만 남긴다).
- 앞 차수의 요약은 쓰지 않는다. 최신 차수에 요약이 없으면 `null`이다.
- 요약은 스케줄러가 미리 만들어 둔다. 이 API는 만들지 않고 읽기만 한다.
- 공고 상세 응답(`GET /api/bids/{bidNo}`)은 그대로다.

### AI 3줄 요약 만들기 `POST /api/bids/{bidNo}/summary` (AI-02.7)

비로그인 공개, 요청 본문 없음. 상세를 열었는데 최신 차수 요약이 없을 때 만들기를 접수한다. 응답 모양은 위 GET과 같다 (`bidNoticeNo`·`bidNoticeOrd`·`summary`). 근거: `docs/requirements/AI.md` FR-AI-02 정한 것 1~10, 02.7.

확인 순서와 응답:

| 순서 | 상황 | 응답 |
|---|---|---|
| 1 | 번호가 비었거나 정리 후 20자 초과 | 400 `INVALID_INPUT` |
| 2 | 없는 공고번호 | 404 `BID_NOT_FOUND` |
| 3 | 최신 차수 요약이 이미 있음 | 200, `summary`에 3줄 (대기열 안 부름) |
| 4 | 요약 기능이 꺼져 있음 (`ai.summary.enabled=false`) | 200, `summary: null` |
| 5 | 최신 차수가 취소, 또는 마감(없으면 개찰)이 없거나 지금과 같거나 지남 | 409 `SUMMARY_NOT_AVAILABLE` |
| 6 | 대기열이 가득 참 | 429 `TOO_MANY_REQUESTS` |
| 7 | 대기열에 넣음 (이미 대기·진행 중이어도 같음) | 202, `summary: null` |

- 앞 차수 요약은 쓰지 않는다. 만든 요약은 `GET /api/bids/{bidNo}/summary`로 나중에 읽는다.
- 시각 기준은 KST 서버 시각이다.

### 「변경됨」 따로 묻기 `GET /api/bids/changed?bidNos=` (BID-05.4)

비로그인 공개. 공고번호 여러 개 중 **변경 내역이 있는 번호만** 돌려준다. 근거: `docs/requirements/BID.md` FR-BID-05 정한 것 16번.

- 요청: `bidNos`는 쉼표로 구분한다 (예 `?bidNos=R26BK0001,R26BK0002`). 앞뒤 공백을 지우고 대문자로 바꾼다. 빈 조각과 20자를 넘는 조각은 버리고, 같은 번호는 한 번만 센다.
- 오류: 정리한 뒤 서로 다른 번호가 100개를 넘으면 400 `INVALID_INPUT`. `bidNos`가 없거나 비었거나 남은 번호가 없으면 오류 없이 `[]`이다.

| 필드 | 타입 | 뜻 |
|---|---|---|
| `changedBidNos` | string[] | 변경 행이 있는 공고번호. 요청 순서 |

- 정정 차수가 있어도 비교하는 항목이 그대로면(변경 행이 없으면) 들어가지 않는다. 취소된 공고도 변경 행이 있으면 들어간다.
- 화면 사용법: 홈·검색·기관 상세·맞춤·찜 목록을 받은 뒤, 그 쪽 카드의 공고번호를 모아 한 번 묻고 「변경됨」 배지를 단다.

### 자격 검사 `GET /api/bids/{bidNo}/qualification` (BID-06.4)

로그인 필요. 공고 하나가 **내 회사의 지역·면허 조건에 맞는지** 서버가 판정한다. 경로 값은 공고 상세와 같이 앞뒤 공백을 지우고 대문자로 바꿔 최신 차수로 찾는다. 근거: `docs/requirements/BID.md` FR-BID-06.4.

- 오류: 비었거나 정리 후 20자를 넘으면 400 `INVALID_INPUT`, 없는 공고번호면 404 `BID_NOT_FOUND`, 토큰이 없거나 만료됐거나 탈퇴한 회원이면 401 `UNAUTHORIZED`.
- 값이 `null`이어도 키는 늘 있다.

| 필드 | 타입 | 뜻 |
|---|---|---|
| `bidNoticeNo` | string | 공고번호 (DB 값) |
| `bidNoticeOrd` | string | 판정에 쓴 최신 차수 |
| `canceled` | boolean | 최신 차수가 취소공고면 `true` (200으로 내려주고 판정은 그대로 계산) |
| `status` | string | 종합 판정 (3값) |
| `region.status` | string | 지역 판정 (3값) |
| `region.limits` | string[] | 공고의 지역 제한 이름. 제한이 없거나 아직 못 받았으면 `[]` |
| `region.reasons` | array | 판정 이유 (아래 표). 충족이면 `[]` |
| `license.status` | string | 면허 판정 (3값) |
| `license.groups` | array | 면허 제한 묶음. 묶음 안은 모두 필요, 묶음끼리는 하나만 맞으면 된다 |
| `license.groups[].groupNo` | number | 묶음 번호 |
| `license.groups[].licenses[]` | array | `{ code, name }` 면허 |
| `license.reasons` | array | 판정 이유 (아래 표). 충족이면 `[]` |
| `collectedAt` | string \| null | 제한 정보를 마지막으로 성공 수집한 끝 시각 (`2026-12-07T10:00:00+09:00`). 없으면 `null` |

- 3값: `MET` 충족, `NOT_MET` 미충족, `UNKNOWN` 확인 필요(회사 정보가 비었거나 공고 값이 모호하거나 제한을 아직 못 받음).
- 종합 규칙: 지역·면허 중 나쁜 쪽을 따른다 (`NOT_MET` > `UNKNOWN` > `MET`). 예) 지역 충족 + 면허 확인 필요 → 확인 필요, 지역 미충족 + 면허 확인 필요 → 미충족, 둘 다 제한 없음 → 충족(회사 지역·면허가 비어 있어도).
- 이유 하나는 `{ code, groupNo, required, missing, limits, companyRegion }` 모양이고, 그 코드에 쓰는 칸만 값이 있으며 나머지는 `null`이다.

| `code` | 뜻 | 쓰는 칸 |
|---|---|---|
| `REGION_MISMATCH` | 회사 지역이 공고 제한 어디에도 안 맞음 | `limits`, `companyRegion` |
| `REGION_DETAIL_UNKNOWN` | 시·군·구까지 맞는지 알 수 없음 | `limits`(알 수 없는 제한), `companyRegion` |
| `REGION_NAME_EMPTY` | 공고 지역 제한 이름이 비어 있음 | 없음 |
| `COMPANY_REGION_EMPTY` | 회사 지역이 비어 있음 | 없음 |
| `LICENSE_MISSING` | 그 묶음에서 회사에 없는 면허가 있음 | `groupNo`, `required`, `missing` |
| `LICENSE_CODE_EMPTY` | 그 묶음에 면허 코드가 없는 행이 있어 비교 못 함 | `groupNo` |
| `COMPANY_LICENSE_EMPTY` | 회사 면허가 비어 있음 | 없음 |
| `LIMIT_NOT_COLLECTED` | 이 공고의 제한 정보를 아직 받지 못함 (지역·면허 각각 `UNKNOWN`) | 없음 |

- `collectedAt`은 공고 목록의 기준 시각과 달리 **제한(지역·면허) 수집**의 마지막 성공 끝 시각이다. 화면은 이 시각 기준이라고 표시한다.

### 자격 설명 만들기 `POST /api/bids/{bidNo}/qualification/explain` (BID-06.7)

로그인 필요(Access 토큰). 요청 본문은 없다. 이 공고의 참가 자격을 내 회사 정보와 비교해 근거와 함께 설명하는 AI 질문(`task=QUALIFICATION`)을 접수하고 202를 돌려준다. 처리 결과는 작업자(06.8)가 채운다. 저장본 확인은 없다.

확인 순서: 401 → 400 → 404 → 진행 중 질문 있으면 429 → 접수 202.

| 상태 | 언제 | `data` |
|---|---|---|
| 202 | 새로 접수함 | `{ questionId: number, status: "PENDING" }` |
| 400 `INVALID_INPUT` | 번호가 비었거나 정리 후 20자 초과 | - |
| 401 `UNAUTHORIZED` | 토큰 없음·탈퇴 회원 | - |
| 404 `BID_NOT_FOUND` | 없는 공고번호 | - |
| 429 `AI_QUESTION_IN_PROGRESS` | 이 회원의 AI 질문이 진행 중 | `error.details.questionId` |

- 결과는 내 질문 조회(`GET /api/ai/questions/{questionId}`, AI-01.9)로 본다.
- 경로 값은 GET 자격 검사와 같이 앞뒤 공백을 지우고 대문자로 바꿔 최신 차수로 찾고, 질문 행의 `target_no`에는 DB 번호를 저장한다.
- 질문 문구는 고정: "이 공고의 참가 자격을 우리 회사 정보와 비교해 근거와 함께 설명해 줘."

```json
{ "success": true, "data": { "questionId": 12, "status": "PENDING" }, "error": null }
```

### 사전규격 카드 `PreSpecSummary` (맞춤 사전규격 `items`, D-27)

| 필드 | 타입 | 뜻 (원천 필드) |
|---|---|---|
| `preSpecNo` | string | 사전규격등록번호 (`bfSpecRgstNo`) |
| `title` | string | 사업명 (`prdctClsfcNoNm`) |
| `demandAgencyName` | string | 수요기관명 (`rlDminsttNm`) |
| `budgetAmount` | number \| null | 배정예산 (`asignBdgtAmt`) |
| `opinionCloseAt` | string \| null | 의견 등록 마감 (`opninRgstClseDt`) |
| `registeredAt` | string | 등록일시 (`rgstDt`) |
| `attachmentUrl` | string \| null | 사전규격서 내려받기 (`specDocFileUrl1`). 없으면 `null` → 버튼 없음 |
| `watched` | boolean | 우리 회사가 찜했는지 |

### 로그인·재발급·로그아웃 `POST /api/auth/login·refresh·logout` (USER-02)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-02.

- 로그인 요청 `{ email, password }`. 이메일은 앞뒤 공백을 빼고 소문자로 비교한다 (가입 USER-01도 같은 규칙으로 저장).
- 로그인·재발급 성공 응답 `data`는 같은 모양이다.

| 필드 | 타입 | 뜻 |
|---|---|---|
| `accessToken` | string | Access JWT, 30분. 프론트는 메모리(Pinia)에만 둔다 (D-13) |
| `member.id` | number | 회원 id |
| `member.name` | string | 이름 |
| `member.email` | string | 이메일 (소문자) |
| `member.role` | `OWNER` \| `MEMBER` | 대표·구성원 (D-08) |
| `member.companyId` | number | 회사 id |
| `member.companyName` | string | 회사명 (헤더 표시) |
| `member.admin` | boolean | 서비스 관리자인지. 메뉴 표시용이고, 막는 것은 서버 403이다 (FR-ADMIN-01) |

- Refresh(로그인 때 2시간, D-108)는 본문에 없고 HttpOnly 쿠키로만 오간다 (Path `/api/auth`, `SameSite=Lax`, 배포에서는 `Secure`도, D-82). 로그인 때 붙고, 재발급은 같은 토큰 값으로 만료를 지금부터 2시간 뒤(로그인 시각부터 24시간까지만)로 미루고 쿠키를 다시 쓰며(실패 401이면 쿠키 없음), 로그아웃은 Max-Age 0으로 지운다.
- 로그아웃은 Refresh 쿠키만으로 된다 (Access 필요 없음). 쿠키가 없거나 이미 지워졌어도 200, `data: null`.
- 에러: 로그인 실패(없는 이메일·틀린 비밀번호·탈퇴) 401 `INVALID_CREDENTIALS` · 빈 값·이메일 형식 400 입력 오류 (코드 이름은 5.1.3a) · 재발급 실패와 보호 API 인증 실패 401 `UNAUTHORIZED`.

### 가입·이메일 중복 확인 `POST /api/auth/signup` · `GET /api/auth/email-check?email=` (USER-01)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-01. 둘 다 Access 없이 부른다.

- 가입 요청 `{ email, password, name, memberType?, companyName?, inviteCode? }` (USER-07.4). 세 갈래 중 하나다.
  - 새 회사(`memberType` 없음 또는 `COMPANY`, `companyName`만): 새 회사를 만들고 가입자가 대표(OWNER)가 된다 (D-10).
  - 개인(`memberType: PERSONAL`): 회사명이 없으면 이름으로 회사를 만들고 대표(OWNER)가 된다. 초대 코드는 함께 못 보낸다.
  - 기존 회사 합류(`COMPANY` + `inviteCode`만, `companyName` 없이): 회사를 새로 만들지 않고 그 회사의 일반 회원(`role: MEMBER`)이 된다. 응답 `member.role`은 `MEMBER`, `companyId`·`companyName`은 그 회사.
  - 이메일: 앞뒤 공백을 빼고 `@Email` 규칙, 소문자로 저장 (로그인과 같음). 100자까지.
  - 비밀번호: 8~64자, 영문·숫자 각 1자 이상, ASCII 인쇄 문자(공백 포함)만. 앞뒤 공백도 그대로 저장.
  - 이름 1~50자 · 회사명 1~100자 (앞뒤 공백·전각 공백을 빼고 글자 수로 센다).
  - 요청에 `admin`을 넣어도 무시한다. 가입한 회원의 `admin`은 늘 `false`다 (ADMIN-01.1).
- 가입 성공: **201** + 로그인과 같은 `data: { accessToken, member: { … } }` + 로그인과 같은 Refresh 쿠키 (가입하면 바로 로그인).
- 이메일 중복 확인 성공: 200 `data: { available: true | false }`. 탈퇴(INACTIVE)한 회원의 이메일도 `false`.
- 에러: 입력 오류 400 `INVALID_INPUT` (메시지는 틀린 칸 하나: 이메일 → 비밀번호 → 이름 → 회원 종류 「회원 종류가 올바르지 않아요」 → 갈래 조합 → 회사명 순서의 첫 칸. 조합: 기업인데 회사명·코드 둘 다 없거나 둘 다 있으면 「회사명이나 초대 코드 중 하나만 입력해 주세요」, 개인 + 코드 「개인 회원은 초대 코드를 쓸 수 없어요」. 단, 기업에 코드가 없고 회사명 칸을 보냈는데 비어 있으면 「회사명은 1~100자로 입력해 주세요」) · 없거나 바뀐 코드·대표가 탈퇴한 회사의 코드 400 `INVITE_CODE_INVALID` 「초대 코드가 올바르지 않아요」 · 이미 가입된 이메일 409 `EMAIL_ALREADY_EXISTS` 「이미 가입된 이메일이에요」 (탈퇴한 이메일 포함).

### 비밀번호 재설정 요청 `POST /api/auth/password-reset/request` (USER-08.3)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-08. Access 없이 부른다.

- 요청 `{ email }`. 이메일 규칙은 가입과 같다 (앞뒤 공백 제거, 소문자로 찾는다).
- 성공: 200 `data: null` (쿠키·토큰 없음). 가입된(ACTIVE) 이메일이면 재설정 링크 메일을 한 번 보낸다. 탈퇴(INACTIVE)한 이메일도 200이지만 메일은 보내지 않는다. 같은 회원이 다시 요청하면 새 링크만 유효하다.
- 비밀번호 없이 구글로 가입한 ACTIVE 회원(password_hash 없음)이면 재설정 링크 대신 「구글로 가입한 계정이에요」 안내 메일(로그인 화면 링크, 토큰 없음)을 보낸다. 응답 200, 60초 제한·503 처리는 같다. 안내 메일은 연결된 쪽(구글·네이버) 이름으로 간다 (USER-10.6·10.15).
- 에러: 이메일이 없거나 형식 오류·101자 400 `INVALID_INPUT` 「이메일 형식이 올바르지 않아요」 (본문이 없거나 JSON이 깨지면 같은 코드에 공통 문구) · 가입되지 않은 이메일 404 `EMAIL_NOT_REGISTERED` 「가입되지 않은 이메일이에요」. 검증 순서는 입력 400 → 가입 여부 404 → 반복 429 → 발급·발송.
  - 429 `TOO_MANY_REQUESTS` 「잠시 후 다시 요청해 주세요」: 같은 회원이 마지막 발급 뒤 60초 안에 다시 요청 (탈퇴 회원 포함, 메일 없음). 동시에 여러 번 와도 하나만 발급·발송한다.
  - 503 `MAIL_SEND_FAILED` 「메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요」: 메일 발송 실패. 그 요청의 토큰은 지워지므로 바로 다시 요청할 수 있다. 이전에 받은 링크가 있었다면 그것도 쓸 수 없다 (#531 리뷰).

### 새 비밀번호 저장 `POST /api/auth/password-reset/confirm` (USER-08.5)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-08. Access 없이 부른다.

- 요청 `{ token, newPassword }`. `token`은 메일 링크의 토큰 원문, 비밀번호 규칙은 가입과 같다 (8~64자, 영문·숫자 포함).
- 성공: 200 `data: null` (새 토큰·쿠키 없음). 비밀번호를 바꾸고 그 회원의 모든 기기의 Refresh Token을 지운다 (다시 로그인해야 한다). 다른 기기에서 이미 받은 Access Token은 만료(최대 30분)까지 유효하다. 쓴 토큰은 지워져 다시 못 쓴다.
- 에러와 검증 순서: ① 비밀번호 형식 오류 400 `INVALID_INPUT` 「비밀번호는 8~64자, 영문과 숫자를 포함해야 해요」 (토큰이 틀려도 이 400이 먼저, 본문이 없거나 JSON이 깨지면 같은 코드에 공통 문구) → ② 토큰이 없거나(null·빈 값·모르는 값) 만료·이미 사용·새 요청으로 무효이거나 탈퇴한 회원의 것 400 `INVALID_RESET_TOKEN` 「링크가 만료되었거나 이미 사용됐어요」 → ③ 새 비밀번호가 지금 비밀번호와 같음 400 `INVALID_INPUT` 「이전과 다른 비밀번호를 입력해 주세요」 (토큰은 남아 다른 비밀번호로 다시 저장할 수 있다).
  - 토큰 삭제·비밀번호 변경·Refresh 삭제는 한 트랜잭션이다. 동시에 같은 토큰으로 여러 번 보내면 하나만 200, 나머지는 400 `INVALID_RESET_TOKEN`.

### 구글 로그인 `POST /api/auth/google` (USER-10.2)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-10. Access 없이 부른다.

- 요청 `{ code, nonce }`. `code`는 구글이 `/auth/google/callback`으로 돌려준 값(한 번만 쓸 수 있다), `nonce`는 구글로 보낼 때 화면이 만든 무작위 값. 돌아올 주소는 보내지 않는다 (서버 설정값을 쓴다).
- 성공은 모두 200이고 `data.status`로 나뉜다. 표에 없는 키는 응답에 들어가지 않는다.

| `status` | 언제 | 다른 키 | 화면이 할 일 |
|---|---|---|---|
| `LOGGED_IN` | 구글 계정이 이어진 회원 | `accessToken`, `member` (로그인 응답과 같음) + Refresh 쿠키 | 로그인과 같은 처리 |
| `SIGNUP_REQUIRED` | 처음 온 사람 | `ticket`, `email`, `name` (없으면 `""`) | 이름·회사명을 받아 가입 (10.3) |
| `PASSWORD_REQUIRED` | 같은 이메일로 이미 가입한 회원 | `ticket`, `email` | 비밀번호를 한 번 받아 잇기 (10.4) |
| `WITHDRAWN` | 탈퇴한 회원 (구글이 이어졌던 회원, 이메일만 같은 회원) | `rejoinableOn` (`yyyy-MM-dd`, 탈퇴한 날짜 + 30일) | 다시 가입할 수 있는 날짜 안내 |
| `OTHER_PROVIDER` | 같은 이메일 회원이 비밀번호 없이 다른 방법(예: `NAVER`)으로만 가입함 (FR-USER-10.11) | `provider` (쿠키 없음) | 그 방법으로 로그인하라고 안내 |

- `ticket`(확인표)은 서버가 서명한 10분짜리 값이다. 주소·로그·저장소에 쓰지 않고 화면 메모리에만 둔다. Access 토큰으로는 쓸 수 없다.
- `rejoinableOn`은 탈퇴한 날짜를 모르는 회원이면 없다. 이때는 날짜 없이 탈퇴한 계정이라고만 안내한다. 30일이 지났지만 아직 지워지지 않았으면 지난 날짜가 올 수 있다.
- 회원은 이메일이 아니라 구글 계정 번호로 먼저 찾는다. 이어진 뒤에는 구글 이메일이 바뀌어도 같은 회원이고 `member.email`은 그대로다.
- `LOGGED_IN`이 아니면 쿠키가 없고 저장되는 것도 없다.
- 에러 (순서대로 본다)
  - 400 `INVALID_INPUT`: `code`나 `nonce`가 없거나 빈 값·공백, 본문 없음·JSON 깨짐
  - 400 `GOOGLE_AUTH_FAILED` 「구글 로그인에 실패했어요. 다시 시도해 주세요」: 코드가 만료됐거나 이미 씀, 토큰 검사 실패
  - 400 `GOOGLE_EMAIL_NOT_VERIFIED` 「구글 계정의 이메일을 확인할 수 없어요」
  - 503 `GOOGLE_UNAVAILABLE` 「구글에 연결하지 못했어요. 잠시 후 다시 시도해 주세요」: 구글 장애·시간 초과, 서버의 구글 값이 비었거나 틀림. 구글이 답하지 않으면 5초쯤 뒤에 온다
  - 409 `GOOGLE_ACCOUNT_CONFLICT` 「이미 연결된 구글 계정이 있어요」: 같은 이메일의 회원이 다른 구글 계정과 이어져 있음

### 네이버 로그인 `POST /api/auth/naver` (USER-10.12)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-10. Access 없이 부른다.

- 요청 `{ code, state }`. `code`는 네이버가 `/auth/naver/callback`으로 돌려준 값(한 번만 쓸 수 있다), `state`는 네이버로 보낼 때 화면이 만든 무작위 값. 돌아올 주소는 보내지 않는다 (서버 설정값을 쓴다).
- 성공은 모두 200이고 `data.status`로 나뉜다. 표에 없는 키는 응답에 들어가지 않는다.

| `status` | 언제 | 다른 키 | 화면이 할 일 |
|---|---|---|---|
| `LOGGED_IN` | 네이버 계정이 이어진 회원 | `accessToken`, `member` (로그인 응답과 같음) + Refresh 쿠키 | 로그인과 같은 처리 |
| `SIGNUP_REQUIRED` | 처음 온 사람 | `ticket`, `email`, `name` (없으면 `""`) | 이름·회사명을 받아 가입 |
| `PASSWORD_REQUIRED` | 같은 이메일로 이미 가입한 회원 | `ticket`, `email` | 비밀번호를 한 번 받아 잇기 |
| `WITHDRAWN` | 탈퇴한 회원 (네이버가 이어졌던 회원, 이메일만 같은 회원) | `rejoinableOn` (`yyyy-MM-dd`, 탈퇴한 날짜 + 30일) | 다시 가입할 수 있는 날짜 안내 |
| `OTHER_PROVIDER` | 같은 이메일 회원이 비밀번호 없이 다른 방법(예: `GOOGLE`)으로만 가입함 | `provider` (쿠키 없음) | 그 방법으로 로그인하라고 안내 |

- `ticket`(확인표)은 서버가 서명한 10분짜리 값이다. 주소·로그·저장소에 쓰지 않고 화면 메모리에만 둔다. Access 토큰으로는 쓸 수 없고, 구글 확인표로도 쓸 수 없다.
- `rejoinableOn`은 탈퇴한 날짜를 모르는 회원이면 없다.
- 회원은 이메일이 아니라 네이버 계정 번호(`id`)로 먼저 찾는다. 이어진 뒤에는 네이버 이메일이 바뀌어도 같은 회원이고 `member.email`은 그대로다.
- `LOGGED_IN`이 아니면 쿠키가 없고 저장되는 것도 없다.
- 에러 (순서대로 본다)
  - 400 `INVALID_INPUT`: `code`나 `state`가 없거나 빈 값·공백, 본문 없음·JSON 깨짐
  - 400 `NAVER_AUTH_FAILED` 「네이버 로그인에 실패했어요. 다시 시도해 주세요」: 코드가 만료됐거나 이미 씀, 정보 확인 실패
  - 400 `NAVER_EMAIL_NOT_PROVIDED` 「네이버 계정의 이메일을 받지 못했어요. 이메일 제공에 동의해 주세요」
  - 503 `NAVER_UNAVAILABLE` 「네이버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요」: 네이버 장애·시간 초과, 서버의 네이버 값이 비었거나 틀림
  - 409 `NAVER_ACCOUNT_CONFLICT` 「이미 연결된 네이버 계정이 있어요」: 같은 이메일의 회원이 다른 네이버 계정과 이어져 있음

### 구글로 가입 `POST /api/auth/google/signup` (USER-10.3)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-10. Access 없이 부른다. 구글 로그인이 `SIGNUP_REQUIRED`로 준 확인표(`ticket`)를 쓴다.

- 요청 `{ ticket, name, memberType?, companyName?, inviteCode? }` (USER-07.6). 이메일은 보내지 않고 확인표에 든 구글 이메일로 가입한다. 이름은 1~50자, 회사명은 1~100자(앞뒤 공백 제거 뒤). `memberType`·`companyName`·`inviteCode`의 세 갈래(새 회사·개인·초대 코드 합류)와 오류 메시지는 위 이메일 가입 절과 같다.
- 성공 201 `data: { accessToken, member }` (로그인 응답과 같음) + Refresh 쿠키. 대표(OWNER)로 가입하고 비밀번호는 없다 (`member.password_hash` NULL). 회사·회원·구글 연결은 한 트랜잭션으로 저장하고, 토큰은 커밋 뒤에 발급한다.
- 에러 (순서대로 본다)
  - 400 `INVALID_INPUT`: 이름 → 회사명 순서의 첫 틀린 칸 (메시지는 가입과 같음). 확인표가 틀려도 이 400이 먼저
  - 400 `INVALID_GOOGLE_TICKET` 「시간이 지났어요. 구글 로그인을 다시 해 주세요」: 확인표가 없거나 만료·변조·용도가 다름
  - 409 `EMAIL_ALREADY_EXISTS`: 같은 이메일의 회원이 있음 (탈퇴한 회원 포함)
  - 409 `GOOGLE_ACCOUNT_CONFLICT` 「이미 연결된 구글 계정이 있어요」: 그 구글 계정이 이미 이어져 있음
  - 동시에 같은 가입이 겹쳐 저장 단계에서 UNIQUE에 걸려도 같은 409이고, 아무것도 남지 않는다.

### 네이버로 가입 `POST /api/auth/naver/signup` (USER-10.13)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-10. Access 없이 부른다. 네이버 로그인이 `SIGNUP_REQUIRED`로 준 확인표(`ticket`)를 쓴다.

- 요청 `{ ticket, name, memberType?, companyName?, inviteCode? }` (USER-07.7). 이메일은 보내지 않고 확인표에 든 네이버 이메일로 가입한다. 이름은 1~50자, 회사명은 1~100자(앞뒤 공백 제거 뒤). `memberType`·`companyName`·`inviteCode`의 세 갈래(새 회사·개인·초대 코드 합류)와 오류 메시지는 위 이메일 가입 절과 같다.
- 성공 201 `data: { accessToken, member }` (로그인 응답과 같음) + Refresh 쿠키. 대표(OWNER)로 가입하고 비밀번호는 없다 (`member.password_hash` NULL). 회사·회원·네이버 연결(`member_oauth.provider='NAVER'`)은 한 트랜잭션으로 저장하고, 토큰은 커밋 뒤에 발급한다.
- 에러 (순서대로 본다)
  - 400 `INVALID_INPUT`: 이름 → 회사명 순서의 첫 틀린 칸 (메시지는 가입과 같음). 확인표가 틀려도 이 400이 먼저
  - 400 `INVALID_NAVER_TICKET` 「시간이 지났어요. 네이버 로그인을 다시 해 주세요」: 확인표가 없거나 만료·변조·용도가 다름
  - 409 `EMAIL_ALREADY_EXISTS`: 같은 이메일의 회원이 있음 (탈퇴한 회원 포함)
  - 409 `NAVER_ACCOUNT_CONFLICT` 「이미 연결된 네이버 계정이 있어요」: 그 네이버 계정이 이미 이어져 있음
  - 동시에 같은 가입이 겹쳐 저장 단계에서 UNIQUE에 걸려도 같은 409이고, 아무것도 남지 않는다.

### 구글 잇기 `POST /api/auth/google/link` (USER-10.4)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-10. Access 없이 부른다. 구글 로그인이 `PASSWORD_REQUIRED`로 준 확인표(`ticket`)를 쓴다.

- 요청 `{ ticket, password }`. 이메일은 보내지 않고 확인표에 든 구글 이메일의 회원을 비밀번호로 확인한다.
- 성공 200 `data: { accessToken, member }` (로그인 응답과 같음) + Refresh 쿠키. 회원·회사·비밀번호는 그대로 두고 `member_oauth`에 구글 연결만 한 행 더한다. 토큰은 커밋 뒤에 발급한다.
- 에러 (순서대로 본다)
  - 400 `INVALID_INPUT`: 비밀번호가 없거나 빈 문자열·공백뿐 (확인표가 틀려도 이 400이 먼저), 본문이 없거나 JSON이 깨짐
  - 400 `INVALID_GOOGLE_TICKET` 「시간이 지났어요. 구글 로그인을 다시 해 주세요」: 확인표가 없거나 만료·변조·용도가 다름
  - 401 `INVALID_CREDENTIALS`: 그 이메일의 ACTIVE 회원이 없거나(탈퇴 포함) 비밀번호가 없거나 틀림. 틀려도 확인표는 그대로 다시 쓸 수 있다
  - 409 `GOOGLE_ACCOUNT_CONFLICT` 「이미 연결된 구글 계정이 있어요」: 그 회원에 구글이 이미 이어졌거나 그 구글 계정이 다른 회원에 이어져 있음. 동시에 두 번 보내 UNIQUE에 걸려도 같은 409 (하나만 200)

### 네이버 잇기 `POST /api/auth/naver/link` (USER-10.14)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-10. Access 없이 부른다. 네이버 로그인이 `PASSWORD_REQUIRED`로 준 확인표(`ticket`)를 쓴다.

- 요청 `{ ticket, password }`. 이메일은 보내지 않고 확인표에 든 네이버 이메일의 회원을 비밀번호로 확인한다.
- 성공 200 `data: { accessToken, member }` (로그인 응답과 같음) + Refresh 쿠키. 회원·회사·비밀번호는 그대로 두고 `member_oauth`에 네이버 연결만 한 행 더한다. 토큰은 커밋 뒤에 발급한다.
- 에러 (순서대로 본다)
  - 400 `INVALID_INPUT`: 비밀번호가 없거나 빈 문자열·공백뿐 (확인표가 틀려도 이 400이 먼저), 본문이 없거나 JSON이 깨짐
  - 400 `INVALID_NAVER_TICKET` 「시간이 지났어요. 네이버 로그인을 다시 해 주세요」: 확인표가 없거나 만료·변조·용도가 다름
  - 401 `INVALID_CREDENTIALS`: 그 이메일의 ACTIVE 회원이 없거나(탈퇴 포함) 비밀번호가 없거나 틀림. 틀려도 확인표는 그대로 다시 쓸 수 있다
  - 409 `NAVER_ACCOUNT_CONFLICT` 「이미 연결된 네이버 계정이 있어요」: 그 회원에 네이버가 이미 이어졌거나 그 네이버 계정이 다른 회원에 이어져 있음. 동시에 두 번 보내 UNIQUE에 걸려도 같은 409 (하나만 200)

### 내 정보·비밀번호·탈퇴 `GET·PATCH·DELETE /api/members/me` · `PATCH /api/members/me/password` (USER-05, D-62)

세부·수용 기준은 `docs/requirements/USER.md` FR-USER-05. 모두 Access 필요. Access는 유효해도 탈퇴(INACTIVE)한 회원이면 다섯 API 모두 401 `UNAUTHORIZED`.

| 요청 | 본문 | 성공 |
|---|---|---|
| `GET /api/members/me` | - | 200 `data`: 로그인 `member`의 키에 `hasPassword`(boolean, 비밀번호가 있으면 true)를 더한 `{ id, name, email, role, companyId, companyName, admin, hasPassword, memberType }`. `memberType`은 `"PERSONAL"`(개인) 또는 `"COMPANY"`(기업, 기존 회원 기본값). 예: `"hasPassword": true, "memberType": "COMPANY"`. 로그인·가입·재발급·이름 수정 응답에는 `hasPassword`·`memberType`이 없다 (USER-10.5, USER-07.1) |
| `PATCH /api/members/me` | `{ name }` (이름만 바꾼다. 1~50자, 앞뒤 공백 제거. `admin`을 넣어도 무시한다) | 200 `data`: 위와 같은 모양 (바뀐 이름) |
| `PATCH /api/members/me/password` | `{ currentPassword, newPassword }` | 200 `data: null` + 새 Refresh 쿠키 (다른 기기의 Refresh는 모두 지워진다) |
| `DELETE /api/members/me` | `{ password }`, 비밀번호 없는 회원(구글 가입)은 `{ email }` (Axios `http.delete(url, { data })`) | 200 `data: { rejoinableOn: "2027-01-02" }` + Refresh 쿠키 지우기 (Max-Age 0). `rejoinableOn`은 시각 없는 `yyyy-MM-dd`이고 탈퇴한 날짜(KST) + 30일이다 |
| `GET /api/members/me/rejoin-date` | - | 200 `data: { rejoinableOn: "2027-01-02" }`. 지금(오늘 KST) 탈퇴하면 다시 가입할 수 있는 날짜 (오늘 + 30일). 탈퇴 창에서 미리 보여 주는 용도이고 아무것도 바꾸지 않는다 |

- 새 비밀번호 규칙은 가입과 같다 (8~64자, 영문·숫자, ASCII). 새 비밀번호 확인 칸은 프론트만 본다.
- 에러:
  - 400 `INVALID_CURRENT_PASSWORD` 「현재 비밀번호가 맞지 않아요」: 비밀번호 변경의 현재 비밀번호, 탈퇴 비밀번호가 틀리거나 빌 때
  - 400 `INVALID_INPUT`: 이름 「이름은 1~50자로 입력해 주세요」 · 새 비밀번호 규칙 「비밀번호는 8~64자, 영문과 숫자를 포함해야 해요」 · 현재와 같음 「현재 비밀번호와 다른 비밀번호를 입력해 주세요」. 비밀번호 400은 새 규칙 → 현재 비밀번호 → 같음 순서의 첫 하나
  - 400 `EMAIL_MISMATCH` 「가입한 이메일과 달라요」: 비밀번호 없는 회원의 탈퇴에서 `email`이 가입 이메일과 다르거나 비었거나 형식이 틀리거나 본문이 없을 때 (앞뒤 공백·대소문자는 무시, USER-10.5)
  - 409 `OWNER_HAS_MEMBERS` 「구성원이 있는 대표는 탈퇴할 수 없어요」: 탈퇴에서 대표(OWNER)인데 같은 회사에 다른 ACTIVE 회원이 있을 때 (비밀번호·이메일 확인 뒤에 봄, USER-07.5)
  - 비밀번호 없는 회원의 비밀번호 변경은 새 비밀번호 규칙 검사 뒤 400 `INVALID_CURRENT_PASSWORD`이고 비밀번호는 NULL 그대로다. 비밀번호 있는 회원이 `email`만 보내 탈퇴하면 `INVALID_CURRENT_PASSWORD`
  - 401 `UNAUTHORIZED`: Access 없음·만료, 탈퇴한 회원
- 탈퇴하면 회원 상태만 INACTIVE가 된다. 같은 이메일로 로그인 401, 탈퇴한 날짜(KST)부터 30일 동안 다시 가입 409. 30일이 지나면 매일 0시(KST)와 서버를 켤 때 실제로 지워지고, 그 뒤에는 같은 이메일로 다시 가입할 수 있다. 구글 연결 행도 이때 같이 지운다 (USER-10.3). 프론트는 탈퇴 성공 뒤 로그아웃 상태로 홈에 간다.

### 회사 프로필 `GET·PUT /api/companies/me` (USER-03, D-28 3번·D-68)

| 필드 | 타입 | 뜻 |
|---|---|---|
| `id` | number | 회사 id (응답에만. 요청에 넣어도 무시) |
| `name` | string | 회사명 (필수, 1~100자) |
| `businessNo` | string \| null | 사업자번호 (선택). 숫자 10자리 (예: `1234567890`). 하이픈을 넣어 보내도 빼고 저장한다. 화면이 하이픈을 붙여 보여 준다 |
| `region` | string \| null | 소재 지역 (선택). 「시·도」 또는 「시·도 시·군·구」(공백 한 칸), 조달청 참가가능지역(`prtcptPsblRgnNm`) 표기 그대로 (예: `경기도`, `경기도 수원시`). 선택지는 아래 「지역 목록」 |
| `industry` | string \| null | 업종 (선택, 화면 표시용 글, 100자까지) |
| `scale` | string \| null | 기업 규모 (선택, FR-BID-06.5). `SMALL`(소기업)·`SME`(중소기업)·`MIDDLE`(중견기업)·`LARGE`(대기업) 중 하나 (디자인 시안 v1, 12/08). 대소문자·앞뒤 공백까지 정확히 맞아야 한다. `null`은 아직 안 정함 |
| `directProduction` | boolean \| null | 직접생산확인 여부 (선택, FR-BID-06.5). `true`·`false` JSON 불리언만. `null`은 아직 안 정함 |
| `directProductionItems` | string \| null | 직접생산 품목 (선택, FR-BID-06.5, 12/08). 글 하나에 여러 품목을 적는다 (예: `소프트웨어 개발, 정보시스템 유지관리`). 앞뒤 공백을 빼고 200자까지, 빈 글은 `null`. `directProduction`과 따로 저장한다 |
| `licenses` | `{ code, name }[]` | 보유 면허 (20개까지, 저장한 순서). 조달청 면허제한(`lcnsLmtNm` "이름/코드")과 같은 숫자 4자리 코드 (예: `0036`). 선택지는 아래 「면허 검색」 |

PUT 요청은 `id`를 뺀 같은 모양. 대표만 수정할 수 있고 구성원은 403 (D-08). 수정 버튼을 보일지는 로그인·내 정보 응답의 역할로 정한다 (USER-02·05).
- PUT은 전체 교체이고 성공하면 200 + GET과 같은 모양(저장된 값). `scale`·`directProduction`·`directProductionItems`는 응답에 늘 있고(`null`일 수 있음) 요청에서 빠지거나 `null`이면 `null`로 저장된다. 빠진 칸과 빈 글은 `null`, 빠진 `licenses`는 `[]`. `name`은 꼭 있어야 한다. 면허는 `code`만 쓰고 `name`은 서버 목록의 이름으로 저장한다.
- 회사명을 바꾸면 내 정보·로그인 응답의 `companyName`도 바뀐다 (헤더 회사명은 화면이 새로 읽는다).
- 에러 (검사 순서대로 첫 하나, USER.md FR-USER-03 정한 것 9번):
  - 401 `UNAUTHORIZED`: Access 없음·만료, 탈퇴한 회원
  - 403 `FORBIDDEN` 「대표만 수정할 수 있어요」: 구성원의 PUT (값이 틀리거나 본문이 없어도 403. JSON 깨짐·형식 오류는 누구든 400)
  - 400 `INVALID_INPUT`: 「회사명은 1~100자로 입력해 주세요」 → 「사업자번호는 숫자 10자리로 입력해 주세요」 → 「소재 지역은 목록에서 골라 주세요」 → 「업종은 100자까지 입력할 수 있어요」 → 「기업 규모는 목록에서 골라 주세요」(목록 밖 값·문자열 아님) → 「직접생산 여부는 예·아니오로 골라 주세요」(불리언 아님. `"true"`·`1`도 400, JSON 깨짐 아님) → 「직접생산 품목은 200자까지 입력할 수 있어요」 → 「면허는 목록에서 골라 주세요」 → 「보유 면허는 20개까지 넣을 수 있어요」. 동시에 저장해 면허가 겹치면 「같은 면허가 들어 있어요」
  - 409 `BUSINESS_NO_DUPLICATED` 「이미 등록된 사업자번호예요」 (REVIEW-04.1, D-106): 다른 회사가 쓰는 번호 (하이픈을 뺀 값끼리 비교, 400 검사 뒤). 우리 회사가 자기 번호를 그대로 다시 저장하면 200. 번호 없는 회사는 여럿이어도 된다.
- 사업자번호를 다른 번호로 바꾸거나 비우면(전체 교체라 키를 빼도 비움) 그 회사의 입찰 참가 이력(REVIEW-04)을 모두 지운다. 같은 번호 그대로면 지우지 않는다.

### 지역 목록 `GET /api/regions` (USER-03, D-68)

로그인 필수. 파라미터 없음. 회사 프로필의 소재 지역 선택지를 시·도로 묶어 준다.

```json
{ "regions": [ { "name": "서울특별시", "districts": ["강남구", "강동구", "…"] }, { "name": "세종특별자치시", "districts": [] } ] }
```
- 시·도 16개, 시·군·구 229개. 광주·전남은 `전남광주통합특별시` 하나다 (조달청 실제 표기, 2026-10~11월 실측).
- 저장할 때 화면이 `name`과 고른 `districts` 값을 공백 한 칸으로 이어 `region`에 넣는다 (예: `경기도 수원시`). 시·군·구를 안 고르면 `name`만. 불러올 때는 첫 공백에서 나눈다 (이름 안에는 공백이 없다).

### 면허 검색 `GET /api/licenses?keyword=` (USER-03, D-68)

로그인 필수. 보유 면허를 이름의 일부로 찾는다.

```json
{ "licenses": [ { "code": "0036", "name": "정보통신공사업" } ] }
```
- 공백과 대소문자를 무시한다. 최대 20개, 검색어로 시작하는 이름이 먼저. `keyword`가 없거나 비었거나 맞는 것이 없으면 `licenses: []` (200).

### 회사 조건 `GET·PUT /api/companies/me/conditions` (USER-04, D-28 4번)

| 필드 | 타입 | 뜻 |
|---|---|---|
| `includeKeywords` | string[] | 관심 키워드 |
| `excludeKeywords` | string[] | 제외 키워드 |
| `budgetMin` | number \| null | 예산 하한 |
| `budgetMax` | number \| null | 예산 상한 |
| `categories` | string[] | 관심 분류. 공공조달 **중분류 이름** (앞뒤 공백 제거) |
| `negotiationOnly` | boolean | 협상계약만 보기 |

PUT 요청은 같은 모양. 대표만 수정 (D-08). 저장하면 같은 회사 모두의 맞춤 목록이 바로 바뀐다 (FR-USER-04).
- 저장한 적 없으면 GET은 `[]`·`[]`·`null`·`null`·`[]`·`false`. PUT은 6칸 전체 교체이고 성공하면 200 + GET과 같은 모양(저장된 값). 빠진 목록 칸은 `[]`, `negotiationOnly`는 `false`, 예산은 `null`.
- 키워드·분류는 앞뒤 공백을 지우고 안쪽 연속 공백을 한 칸으로 줄이고, 빈 값·대소문자만 다른 중복을 뺀 뒤 저장 순서대로 준다. 키워드 50자·종류마다 20개, 분류 100자·20개까지.
- 에러 (검사 순서대로 첫 하나, USER.md FR-USER-04 정한 것 8번):
  - 401 `UNAUTHORIZED`: Access 없음·만료, 탈퇴한 회원
  - 403 `FORBIDDEN` 「대표만 수정할 수 있어요」: 구성원의 PUT (값이 틀리거나 본문이 없어도 403. JSON 깨짐·형식 오류는 누구든 400)
  - 400 `INVALID_INPUT`: 키워드·분류 길이·개수 초과 (칸마다 문구 6개, 예: 「관심 키워드는 한 개에 50자까지 넣을 수 있어요」·「관심 분류는 20개까지 넣을 수 있어요」, USER.md 정한 것 14번) · 같은 키워드가 관심과 제외에 둘 다 「같은 키워드를 관심과 제외에 둘 다 넣을 수 없어요」 · 예산 음수 「예산은 0원 이상으로 넣어 주세요」 · `budgetMin` > `budgetMax` 「예산 하한이 상한보다 클 수 없어요」 · 대표가 본문 없이 PUT · 저장 중 DB 중복 충돌 「같은 키워드가 들어 있어요」

### 초대 코드 `GET·POST /api/companies/me/invite-code` (USER-07.2)

응답 `data`: `{ "inviteCode": "ABCD2345" }`. 코드는 영문 대문자+숫자 8자(0·O·1·I 제외).
- `GET`: 저장된 코드를 준다. 없으면 처음 GET 때 만들어 저장하고 준다. 두 번 불러도 같은 코드.
- `POST`: 새 코드로 바꾸고(재발급) 새 코드를 준다. 옛 코드는 더 쓸 수 없다.
- 기업 대표(`OWNER`이면서 회원 종류 `COMPANY`)만 쓸 수 있다.
- 에러:
  - 401 `UNAUTHORIZED`: Access 없음·만료, 탈퇴한 회원
  - 403 `FORBIDDEN` 「기업 대표만 초대 코드를 볼 수 있어요」: 구성원·개인 회원 (코드는 만들어지지 않는다)
  - 500 `INTERNAL_ERROR`: 뽑은 코드가 다른 회사 코드와 5번 연속 겹침 (저장된 값은 그대로)

### 우리 회사 구성원 목록 `GET /api/companies/me/members` (USER-07.19)

응답 `data`: `[{ "id": 1, "name": "대표", "role": "OWNER", "joinedAt": "2026-12-03T09:00:00+09:00" }, ...]` (페이지 없음).
- 기업 회원(`COMPANY`, 대표·구성원 모두)만 쓸 수 있다. 같은 회사의 ACTIVE 회원만 나온다.
- 정렬: 대표(`OWNER`) 먼저 → 합류 시각(`joinedAt`) 오름차순 → id 오름차순. 한 줄은 `id`·`name`·`role`·`joinedAt` 넷뿐.
- 에러:
  - 401 `UNAUTHORIZED`: Access 없음·만료, 탈퇴한 회원
  - 403 `FORBIDDEN` 「기업 회원만 구성원 목록을 볼 수 있어요」: 개인 회원

### 맞춤 목록 `GET /api/bids/recommended?sort=&page=&size=` (MATCH-01)

```json
{ "items": [BidSummary + score + matchedKeywords + matchedCategory], "page": 1, "size": 20, "totalCount": 0, "closingThisWeekCount": 0, "collectedAt": "2026-12-03T10:00:00+09:00" }
```
- `closingThisWeekCount`: 이번 주(KST 월~일) 마감 수. 목록과 같은 거르기 중 마감이 지금 이상 다음 월요일 00:00 미만인 공고 수. 마감 없는 공고 제외, 쪽·정렬과 무관, 빈 조건 0 (FR-BID-01.23).
- 사전규격은 이 응답에 없다. 아래 「맞춤 사전규격」으로 따로 받는다.
- 점수 근거: 각 `items[]`에 `matchedKeywords`(맞은 관심 키워드 글자 배열)·`matchedCategory`(맞은 분류 글자 또는 `null`)가 늘 있다. 예: `"score": 2, "matchedKeywords": ["AI"], "matchedCategory": "소프트웨어개발"`, 맞은 것이 없으면 `"score": 0, "matchedKeywords": [], "matchedCategory": null` (MATCH.md FR-MATCH-02 정한 것 2·4·5·6·7번).
- `sort`: `score`(기본, 점수 높은 순) · `closeAt`(마감 가까운 순, 마감 없음 맨 뒤) · `price`(표시 금액 높은 순, 금액 없음 맨 뒤). `closeAt`·`price`가 같으면 점수 높은 순 → 공고번호 순. 검색의 `latest`는 쓰지 않는다. 생략·빈 값은 `score`, 그 밖의 값은 400 `INVALID_INPUT`.
- 조건이 모두 비었으면 200 + `items: []`·`totalCount: 0` (`page`·`size`·`collectedAt`은 정상). 화면은 내 조건 GET으로 「조건 없음」 안내를 정한다 (06 맞춤 목록 행, MATCH.md 정한 것 8번).
- 관심 키워드·관심 분류를 저장한 회사에는 둘 중 하나라도 맞는 공고만 나온다. 둘 다 없으면 나머지 조건으로만 거른다 (D-74).
- 대시보드 「마감이 가까운 맞춤 공고」는 `sort=closeAt&size=3`으로 받고, D-3 이내 거르기는 화면이 한다.
- 로그인 필수 (Access 없음 401). 거르기·점수·정렬 규칙은 `docs/requirements/MATCH.md` FR-MATCH-01.

### 사전규격 검색 `GET /api/pre-specs` (BID-02.36)

비로그인 공개 (선택 인증). 조건은 모두 선택이고 서로 AND다. 아는 조건만 읽고 모르는 파라미터는 무시한다. 분류·협상·기관코드(`category`·`negotiation`·`agencyCode`)는 받지 않는다 (보내도 무시, 200). 본공고 번호가 붙은 사전규격은 나오지 않는다.

| 파라미터 | 타입 | 기본값 | 뜻 |
|---|---|---|---|
| `keyword` | string | — | 공고명 검색어. 공백으로 나눈 낱말을 모두 포함 (대소문자 무시). 앞뒤 공백을 지운 뒤 100자 이하 |
| `agency` | string | — | 수요기관명 한 구절 (대소문자 무시). 앞뒤 공백을 지운 뒤 100자 이하 |
| `minPrice`·`maxPrice` | number | — | **배정예산** 범위(원, 0 이상, 양 끝 포함). 배정예산이 1원 이하이거나 없는 사전규격은 이 조건이 있으면 빠진다. `minPrice` ≤ `maxPrice` |
| `closeFrom`·`closeTo` | string | — | 의견 마감일 범위 `yyyy-MM-dd` (KST, 양 끝 포함). 의견 마감일이 없으면 이 조건이 있을 때 빠진다. `closeFrom` ≤ `closeTo` |
| `includeClosed` | boolean | `false` | `true`면 의견 마감이 지난 사전규격도 포함 (`true`/`false`) |
| `sort` | string | `latest` | `latest`(최신순) \| `closeAt`(의견 마감 임박순) \| `price`(배정예산 높은순, 금액 없음은 맨 끝). 대소문자 정확히 |
| `page` | number | `1` | 쪽 번호 (1부터) |
| `size` | number | `20` | 쪽 크기 (1~100) |

응답 `data`: `{ items: PreSpecSummary[], page, size, totalCount, collectedAt }`. `items[]` 한 줄은 `preSpecNo`·`title`·`demandAgencyName`·`budgetAmount`·`opinionCloseAt`·`registeredAt`·`attachmentUrl`·`watched` 여덟 키이고 `matchedKeywords`는 없다. 날짜는 `+09:00`.

```json
{ "items": [{ "preSpecNo": "R26BD00123456", "title": "국세청 AI 시스템 구축 사전규격", "demandAgencyName": "국세청", "budgetAmount": 1553562760, "opinionCloseAt": "2026-12-10T18:00:00+09:00", "registeredAt": "2026-12-03T09:00:00+09:00", "attachmentUrl": null, "watched": false }], "page": 1, "size": 20, "totalCount": 1, "collectedAt": "2026-12-03T10:00:00+09:00" }
```

- `watched`는 로그인했으면 그 회사의 찜 여부, 비로그인이면 `false`.
- 400 `INVALID_INPUT`: `page` < 1, `size`가 1~100 밖, 금액이 음수이거나 `minPrice` > `maxPrice`, `closeFrom` > `closeTo`, 날짜가 `yyyy-MM-dd`가 아님, 숫자·불리언 형식 오류, `sort`가 위 세 값이 아님, `keyword`·`agency`가 정리 후 100자 초과.
- 빈 값(`sort=`, `includeClosed=`)은 기본값으로 본다. 자세한 경계는 `docs/requirements/BID.md` FR-BID-02.36.

### 맞춤 사전규격 `GET /api/pre-specs/recommended?sort=&page=&size=` (MATCH-01)

```json
{ "items": [PreSpecSummary + matchedKeywords], "page": 1, "size": 20, "totalCount": 0, "collectedAt": "2026-12-03T10:00:00+09:00" }
```
- 회사 조건(제외 키워드·예산)으로 거르고, 관심 키워드를 저장했으면 하나라도 맞는 것만 나온다 (D-74). 관심 키워드 점수 높은 순 → 등록일 최신 순. `score`는 없다. 대신 각 `items[]`에 `matchedKeywords`(맞은 관심 키워드, 저장한 글자 그대로·저장 순서, 맞은 것이 없어도 키는 늘 있고 `[]`)가 있다. 예: `"watched": false, "matchedKeywords": ["콘텐츠"]` (FR-MATCH-02.4). 본공고가 나온 것·의견 마감이 지난 것은 나오지 않는다.
- `collectedAt`은 마지막 사전규격 수집 시각. 조건이 모두 비었으면 200 + `items: []`·`totalCount: 0`.
- 대시보드 「곧 나올 사전규격」은 `size=3`, 「전체 보기」는 같은 API로 쪽을 넘긴다.
- `sort`는 `score`(기본, 생략·빈 값도 같다)·`latest`(등록일 최신)·`closeAt`(의견 마감 임박)·`price`(표시 금액 높은 순). 그 밖의 값은 400 `INVALID_INPUT`. 거르기·`totalCount`는 sort와 무관 (FR-MATCH-01.28).
- 로그인 필수 (Access 없음 401). 규칙은 `docs/requirements/MATCH.md` FR-MATCH-01.6~01.8·01.20·01.28.

### 수집 이력 `GET /api/admin/collect-logs?page=&size=&jobType=&status=` (ADMIN-01.3, D-77)

```json
{ "items": [{ "id": 42, "jobType": "BID", "status": "FAILED", "rangeStart": "2026-12-03T10:00:00+09:00", "rangeEnd": "2026-12-03T12:00:00+09:00", "insertedCount": 0, "updatedCount": 0, "failedCount": 0, "retryCount": 0, "errorCode": "22", "errorMessage": "(예시) 한도 초과", "startedAt": "2026-12-03T12:00:03+09:00", "finishedAt": "2026-12-03T12:00:05+09:00", "durationSeconds": 2 }], "page": 1, "size": 20, "totalCount": 1 }
```
- 관리자(`member.admin`)만 볼 수 있다. 부를 때마다 DB에서 확인하므로 해제하면 다음 요청부터 막힌다.
- 최신순(`startedAt` 내림차순, 같으면 `id` 내림차순). `errorMessage`는 앞 200자만, `durationSeconds`는 `finishedAt − startedAt`(초)이고 RUNNING이면 `finishedAt`·`durationSeconds` 모두 null.
- 응답에 `collectedAt`은 없다. 수집 기록이라 행마다 시각이 있다.
- `page`(기본 1)·`size`(기본 20, 1~100). `jobType`은 `BID`·`PRE_SPEC`·`BID_LIMIT`, `status`는 `RUNNING`·`SUCCESS`·`FAILED`만이고, 생략하거나 빈 값이면 전체다. 소문자·앞뒤 공백은 400.
- 확인 순서: Access 없음·잘못됨 401 `UNAUTHORIZED` → 탈퇴한 회원 401 → 관리자 아님 403 `FORBIDDEN` 「관리자만 볼 수 있어요」 → 값 오류 400 `INVALID_INPUT`. 관리자가 아니면 값이 틀려도 403이다. 다만 `page`·`size`가 숫자가 아니면 누구든 400이다.
- 규칙은 `docs/requirements/ADMIN.md` FR-ADMIN-01.2·01.3.

### 찜·보드 (WATCH-01~03, PLAN-01·02, D-30·D-37)

- 찜은 **회사 단위**다. 같은 회사 구성원은 누구나 찜·메모·단계 변경을 할 수 있다 (1차는 모두 대표). 다른 회사의 `watchId`·`itemId`면 404 `WATCH_NOT_FOUND` (있는지도 알리지 않는다).
- `stage`는 보드 단계 (DB `watch.status`): `PRE_SPEC` 사전규격 · `NOTICE` 공고 · `PREP` 준비 · `BID` 투찰 · `RESULT` 결과 (D-30 4번). `targetType`은 `BID` 공고 찜 · `PRE_SPEC` 사전규격 찜.
- `closeAt`은 공고 찜이면 입찰마감(`BidSummary.closeAt`), 사전규격 찜이면 의견 마감(`opinionCloseAt`)이다. `closed`(마감 지남)는 서버 시계(KST)로 계산한다 (시계 주입, D-26 TDD). D-day 글자는 프론트가 `closeAt`으로 만든다 (공고 카드와 같다).
- 공공데이터가 들어 있는 목록이라 내 찜 목록·보드 응답에도 `collectedAt`을 넣는다 (D-24 2번, NFR-04).

**찜·메모** (대상별 경로 두 벌, D-37 1번)

| 요청 | 응답 `data` | 규칙 |
|---|---|---|
| `POST /api/watches/{bidNo}` | `{ watchId, stage: "NOTICE" }` | 처음이면 201, 이미 찜했으면 200으로 같은 값 (토글을 두 번 눌러도 오류 없음). 공고가 없으면 404 `BID_NOT_FOUND`. 처음 찜할 때(201)만 기본 체크리스트 4개(서류 확인·제안서·가격 결정·투찰, `sortOrder` 1~4)를 같은 요청에서 만든다. 200(이미 찜)이면 만들지 않고, 만들다 실패하면 찜도 지우고 500이다. 사전규격 찜도 같다 (FR-PLAN /req) |
| `POST /api/watches/pre-specs/{preSpecNo}` | `{ watchId, stage: "PRE_SPEC" }` | 위와 같다. 사전규격이 없으면 404 `PRE_SPEC_NOT_FOUND` |
| `DELETE` (위 두 경로) | `null` | 체크리스트도 함께 지운다 (FK `ON DELETE CASCADE`). 찜하지 않았어도 성공 (멱등). 번호를 정리한 뒤 비었거나 20자를 넘을 때만 400 `INVALID_INPUT` (FR-WATCH /req) |
| `PATCH …/memo` (위 두 경로 + `/memo`) | `{ watchId, memo }` | 요청 `{ "memo": "…" }`. `null`이나 빈 문자열이면 메모를 지운다. 최대 2000자. 찜하지 않았으면 404 `WATCH_NOT_FOUND`. 앞뒤 공백(전각 포함)을 지운 뒤 비면 삭제이고, 2000자는 지운 뒤 글자(코드포인트) 수 기준이며 넘으면 400 `INVALID_INPUT`. `memo` 키가 없는 `{}`나 본문 없음도 400 (FR-WATCH /req) |

**내 찜 목록** `GET /api/watches?sort=closeAt&page=&size=&status=&type=` → `data: { items: [WatchItem], page, size, totalCount, collectedAt, counts }` (D-37 2번)

- 요청 `status`(ACTIVE·CLOSED·STOPPED)·`type`(BID·PRE_SPEC): 빈 값·생략은 전체, 다른 값·반복은 400 `INVALID_INPUT` (FR-WATCH-03.9).
- 응답 `counts`: `{ all, active, closed, stopped }` 탭 건수. `type`만 반영하고 `status`는 반영하지 않으며, 찜이 없으면 모두 0 (FR-WATCH-03.9).

| 필드 | 타입 | 뜻 |
|---|---|---|
| `watchId` | number | 되돌리기·보드로 가기에 쓴다 |
| `targetType` | string | `BID` / `PRE_SPEC` |
| `bid` | `BidSummary` \| null | 공고 찜이면 공고 카드 (`watched`는 늘 `true`, `score` 없음) |
| `preSpec` | `PreSpecSummary` \| null | 사전규격 찜이면 사전규격 카드 |
| `memo` | string \| null | 메모 (FR-WATCH-02) |
| `stage` | string | 보드 단계 |
| `gaveUpAt` | string \| null | 포기한 시각. 있으면 "포기" 표시 (D-30 5번). 내 찜 목록에서는 칩만 보이고, 되돌리기 버튼은 보드(PLAN-01) 몫 (WATCH 정한 것) |
| `closeAt` | string \| null | 정렬 기준 (위 공통 규칙) |
| `closed` | boolean | 마감 지남 |
| `canceled` | boolean | 취소공고 (공고 찜만. 사전규격 찜은 `false`) |
| `fromPreSpec` | boolean | 사전규격을 찜했다가 본공고로 이어진 카드면 `true` (FR-DATA-10.5) |

- 맨 앞: `fromPreSpec`이 `true`이고 `stage`가 `NOTICE`, 포기 안 함, 공고 마감 전(`closeAt` ≥ 지금), 취소 아님이면 아래 마감순보다 먼저 나오고 그 안에서는 나중에 찜한 것(`watchId` 큰 것) 먼저 (FR-DATA-10.5).
- 마감순: 마감 전(`closeAt` ≥ 지금, 정각은 마감 전) `closeAt` 오름차순 → 마감 지난 것(`closeAt` < 지금) 최근 마감 먼저 → `closeAt`이 `null`인 것. 같은 순위끼리는 나중에 찜한 것 먼저. 마감 지난 찜·포기한 찜도 숨기지 않고 표시한다 (FR-WATCH-03, D-30 5번, FR-WATCH /req).
- 페이지: `page` 기본 1, `size` 기본 20 (1~100). 범위 밖·숫자 아님은 400 `INVALID_INPUT`이고 빈 값은 기본값이다. `sort`는 `closeAt`만 허용하며 생략할 수 있고 다른 값은 400 (FR-WATCH /req, 검색 `GET /api/bids`와 같은 규칙). 자세한 경계는 `docs/requirements/WATCH.md`.
- `PreSpecSummary`는 FR-WATCH-03.4가 위 「사전규격 카드」 필드대로 먼저 만들고 MATCH-01이 재사용한다 (FR-WATCH /req).

**보드** `GET /api/plans` → `data: { items: [PlanCard], collectedAt }` (D-37 4번)

| 필드 | 타입 | 뜻 |
|---|---|---|
| `watchId` | number | 카드 열기·옮기기·포기에 쓴다 |
| `stage` | string | 놓일 칸 |
| `targetType` | string | `BID` / `PRE_SPEC` |
| `bidNoticeNo` | string \| null | 공고 찜이면 공고번호 (`/bids/:bidNo`) |
| `preSpecNo` | string \| null | 사전규격 찜이면 사전규격번호 |
| `title` | string | 공고명 또는 사업명 |
| `demandAgencyName` | string \| null | 수요기관명 |
| `closeAt` | string \| null | 입찰마감 또는 의견 마감 (카드의 "의견 D-1") |
| `closed` | boolean | 마감 지남 |
| `canceled` | boolean | 취소공고 |
| `checklistDone` | number | 완료한 항목 수 |
| `checklistTotal` | number | 전체 항목 수. 진행률 = 완료/전체 (FR-PLAN-02) |

- 포기한 카드는 빼고 전부 준다. **페이지 없음**: 보드는 한 화면에 다 보여야 해서 D-24 1번 목록 모양의 예외다. 칸 안 순서는 내 찜 목록과 같다: 마감 전(`closeAt` ≥ 지금) `closeAt` 오름차순 → 마감 지난 것 최근 마감 먼저 → `closeAt`이 `null`. 같은 순위끼리는 `watch.id` 내림차순 (FR-PLAN /req).

**단계 변경·포기** (D-37 3번)

| 요청 | 응답 `data` | 규칙 |
|---|---|---|
| `PATCH /api/plans/{watchId}/stage` | `{ watchId, stage }` | 요청 `{ "stage": "PREP" }`. 5칸 어디로든 옮길 수 있다. `stage`는 대문자 5값만 허용하고 그 외·없음은 400 `INVALID_INPUT`. 같은 칸이면 200. 포기한 카드면 409 `WATCH_GAVE_UP` (체크리스트·메모는 막지 않는다) (FR-PLAN /req) |
| `POST /api/plans/{watchId}/give-up` | `{ watchId, gaveUpAt }` | `gave_up_at`에 지금 시각. 이미 포기했으면 그대로 (멱등) |
| `DELETE /api/plans/{watchId}/give-up` | `{ watchId, stage, gaveUpAt: null }` | 되돌리기. `gave_up_at`만 NULL로 바꿔 원래 칸으로 돌아간다 (D-30 추가) |

- 공통 (FR-PLAN /req): 숫자가 아닌 `watchId`·`itemId`는 400 `INVALID_INPUT`, 포기하지 않은 카드의 `DELETE give-up`도 200이다. 검증 순서는 입력 400 → 404 → 409이고 400이면 DB를 조회하지 않는다. 수집 이력이 없으면 보드 `collectedAt`은 `null`.

**체크리스트** — 항목 `ChecklistItem`: `{ itemId, title, done, sortOrder }`

| 요청 | 응답 `data` | 규칙 |
|---|---|---|
| `GET /api/plans/{watchId}/checklist` | `{ items: [ChecklistItem] }` | `sortOrder` 순 |
| `POST /api/plans/{watchId}/checklist` | `ChecklistItem` (201) | 요청 `{ "title": "…" }`. 앞뒤 공백(전각 포함)을 지운 뒤 비면 400 `INVALID_INPUT`, 100자(코드포인트) 초과도 400. 같은 제목·개수 제한은 없고 맨 뒤에 붙는다 (FR-PLAN /req) |
| `PATCH /api/checklist-items/{itemId}` | `ChecklistItem` | 요청 `{ "title"?, "done"? }`. `title` 규칙은 추가와 같고, 둘 다 없는 `{}`는 400. 없는 `itemId`·다른 회사 항목은 404 `WATCH_NOT_FOUND` (FR-PLAN /req) |
| `DELETE /api/checklist-items/{itemId}` | `null` | 기본 항목도 지울 수 있다. 없는 `itemId`·다른 회사 항목은 404 `WATCH_NOT_FOUND` (FR-PLAN /req) |
| `POST /api/watches/{bidNo}/checklist` · `POST /api/watches/pre-specs/{preSpecNo}/checklist` | `{ added, skipped, items: [ChecklistItem] }` (200) | 요청 `{ "titles": ["…"] }`. 항목 여러 개를 한 번에 담는다. 이미 있거나 요청 안에서 겹치는 제목은 건너뛰고(`skipped`) 나머지만 순서대로 맨 뒤에 붙인다(`added`, `items`는 새로 담은 것만). `titles`가 없음·`null`·배열 아님이거나 본문이 없으면 400 `INVALID_INPUT`, 번호가 비었거나 20자를 넘어도 400 (찜 메모 경로와 같음). Access 없음·탈퇴 회원은 401. 확인 순서는 401 → 400 → 404이고 찜하지 않은 번호·다른 회사 찜은 404 `WATCH_NOT_FOUND`. 같은 회사 회원이 한 찜은 담긴다 (FR-PLAN-06.3) |

**공고 상세의 찜 필드** (아래 「할 일」 2번): `GET /api/bids/{bidNo}` 응답에 `watched` (boolean)·`memo` (string \| null)를 넣는다.
로그인하지 않았거나 찜하지 않았으면 `false`·`null`. 메모 저장은 `PATCH /api/watches/{bidNo}/memo`라 메모에는 `watchId`가 필요 없다 (D-37 1번). 체크리스트를 읽을 때 쓰도록 `watchId` (number \| null)도 함께 준다 (FR-WATCH-01.9, D-109). 상세 응답의 나머지 필드는 「공고 상세」 절. FR-WATCH-01.4가 채운다 (그 전 FR-BID-03은 로그인과 관계없이 늘 `false`·`null`이었다).

### 글 목록 `GET /api/posts` (BOARD-02.1·02.2·02.11·04.7, D-80)

비로그인 공개 (선택 인증). 기본 최신순으로 한 쪽씩 준다. 글 쓰기·고치기·지우기는 Access가 있어야 한다.

| 파라미터 | 타입 | 뜻 |
|---|---|---|
| `page` | number | 기본 1, 1 이상. 끝을 넘으면 `items`가 빈 목록이다 |
| `size` | number | 기본 20, 1~100 |
| `category` | string | `QUESTION` · `INFO` · `BID_REVIEW` · `FREE`. 생략하거나 빈 값이면 전체. 대소문자·공백을 고치지 않는다 (`free`, `FREE `, 공백뿐이면 400) |
| `keyword` | string | 앞뒤 공백을 뺀 뒤 100자까지 (이모지는 2자). 공백으로 나눈 낱말이 모두 제목이나 본문에 있는 글. 대소문자 무시, `%`·`_`·`!`·`\`는 글자 그대로. 빈 값·공백뿐이면 전체. 글쓴이 이름·회사명·이메일은 찾지 않는다 |
| `sort` | string | `oldest`면 오래된순. 생략하거나 빈 값, `latest`, 그 밖의 값이면 최신순이다 (400을 내지 않는다, FR-BOARD-02.11) |

- 응답 `data`: `{ items, page, size, totalCount }`. `totalCount`는 조건에 맞는 글 전체 수다.
- 한 줄 `items[]`: `{ postId, category, title, author, bid, createdAt, commentCount }`. `author`는 「글 보기」와 같은 모양 (`companyId`·`companyName`·`withdrawn`, 탈퇴한 글쓴이는 `{ null, null, true }`). `bid`는 붙은 공고의 최신 차수 요약 `{ bidNoticeNo, title, status }`(예: `{"bidNoticeNo": "R26BK01736987", "title": "공고 제목", "status": "ACTIVE"}`)이고, 공고를 안 붙였거나 공고 행이 없으면 키는 있고 값은 `null`이다 (FR-BOARD-03.8). 본문·글쓴이 이름·이메일은 없다. `commentCount`는 그 글의 지우지 않은 댓글과 답글 수로, 「댓글 목록」의 `commentCount`와 같은 값이다. 댓글이 없으면 0이다.
- 정렬은 `createdAt` 내림차순, 같은 초면 `postId`가 큰 글 먼저다. 글을 고쳐도 순서는 그대로다. → 12/23 바뀜 (FR-BOARD-02.11): `sort=oldest`면 `createdAt` 오름차순, 같은 초면 `postId`가 작은 글 먼저다.
- 오류: `page`·`size`가 숫자가 아니거나 범위 밖, `category`가 정해진 값이 아니거나 `keyword`가 101자 이상이면 400 `INVALID_INPUT`, Access가 만료·잘못되면 401 `UNAUTHORIZED`.

### 글 보기 `GET /api/posts/{postId}` (BOARD-01.1, D-80)

비로그인 공개 (선택 인증). 글 하나를 준다. 쓰기·고치기·지우기는 Access가 있어야 한다. 목록은 「글 목록」 절.

| 필드 | 타입 | 뜻 |
|---|---|---|
| `postId` | number | 글 번호 |
| `category` | string | `QUESTION`(질문) · `INFO`(정보 공유) · `BID_REVIEW`(입찰 후기) · `FREE`(자유). 한글 이름은 화면이 붙인다 |
| `title` | string | 제목 |
| `content` | string | 본문. 저장된 글자 그대로 (HTML을 지우거나 바꾸지 않음) |
| `author` | object | 글쓴이. `{ companyId: number \| null, companyName: string \| null, withdrawn: boolean }`. 이름·이메일·회원 번호는 없다. 회사명은 볼 때의 `company.name`. 글쓴이가 탈퇴했으면 `{ null, null, true }` |
| `mine` | boolean | 쓴 회원이 볼 때만 `true`. 비로그인·같은 회사의 다른 회원·탈퇴한 글쓴이면 `false` |
| `bid` | object \| null | 글에 붙은 공고의 최신 차수 카드 (BOARD-03.2). `{ bidNoticeNo: string, title: string, demandAgencyName: string \| null, estimatedPrice: number \| null, budgetAmount: number \| null, closeAt: string \| null, status: string }`. 금액은 정수 원, `closeAt`은 `2026-12-20T10:00:00+09:00`, 취소된 공고도 `status: "CANCELED"`로 그대로 준다. 공고를 안 붙였거나 `bid_notice` 행이 없으면 `null` (키는 있다) |
| `createdAt` | string | 쓴 시각 `2026-12-03T10:00:00+09:00` |
| `updatedAt` | string | 고친 시각 |

예시 (`bid`만): `"bid": { "bidNoticeNo": "R26BK01736987", "title": "카드 공고 제목", "demandAgencyName": "서울시청", "estimatedPrice": 1000000, "budgetAmount": 1200000, "closeAt": "2026-12-20T10:00:00+09:00", "status": "ACTIVE" }`

- 오류: 없는 글(`0`·`-1` 포함) 404 `POST_NOT_FOUND` 「글을 찾을 수 없어요」, 숫자가 아니거나 Long을 넘는 번호 400 `INVALID_INPUT`, Access가 만료·잘못되면 401 `UNAUTHORIZED`.
- 이 모양은 글 쓰기·고치기 응답도 같다 (BOARD-01.2·01.3). 키는 늘 있고 값이 없으면 `null`이다.

### 글 쓰기 `POST /api/posts` (BOARD-01.2, D-80)

Access 필요. 대표·구성원 모두 쓸 수 있다. 201과 「글 보기」와 같은 모양을 주고 `mine`은 `true`다. 글쓴이는 Access의 회원이다.

| 요청 필드 | 규칙 | 틀리면 (400 `INVALID_INPUT`) |
|---|---|---|
| `category` | `QUESTION` · `INFO` · `BID_REVIEW` · `FREE`. 대소문자·공백을 고치지 않는다 | 「카테고리를 골라 주세요」 |
| `title` | 앞뒤 공백(전각 포함)을 뺀 1~100자. 뺀 값을 저장한다 | 「제목은 1~100자로 입력해 주세요」 |
| | 가운데에 줄바꿈이 없는 한 줄 | 「제목은 한 줄로 입력해 주세요」 |
| `content` | 공백·줄바꿈뿐이면 안 된다 | 「내용을 입력해 주세요」 |
| | 2,000자까지. 앞뒤 공백·줄바꿈·HTML 글자도 받은 그대로 저장한다 | 「내용은 2,000자까지 쓸 수 있어요」 |
| `bidNo` | 붙일 공고번호 (BOARD-03.1). 생략·`null`이면 공고 없음. 앞뒤 공백을 빼고 대문자로 바꿔 찾고 DB의 공고번호로 저장한다. 마감·취소된 공고도 된다 | 비었거나 20자 초과: 「요청 값이 올바르지 않습니다.」 / 없는 공고: 404 `BID_NOT_FOUND` 「공고를 찾을 수 없습니다.」 |

- 글자는 코드포인트로 센다 (이모지 1자, `\r\n`은 2자). 여러 칸이 틀리면 카테고리 → 제목 → 본문 순서의 첫 문구만 준다.
- `memberId`·`postId`·`createdAt`·`author` 같은 다른 필드는 무시한다. `createdAt`과 `updatedAt`은 서버 시각(초 미만 자름)이고 서로 같다.
- 같은 요청을 두 번 보내면 글이 두 개 생긴다 (화면이 보내는 동안 버튼을 막는다).
- 확인 순서: Access 없음·만료 401 → 요청 본문 없음·깨진 JSON 400 → 탈퇴한 회원 401 → 입력 400(카테고리·제목·본문, 그다음 `bidNo`) → 없는 공고 404.

### 글 고치기 `PUT /api/posts/{postId}` (BOARD-01.3, D-80)

Access 필요. 글쓴이 본인만 고칠 수 있다. 200과 「글 보기」와 같은 모양을 주고 `mine`은 `true`다.

- 요청 필드와 입력 규칙은 「글 쓰기」 표와 같다 (`category`·`title`·`content` 세 칸을 모두 보낸다). 모르는 필드는 무시한다.

| 요청 필드 | 규칙 | 틀리면 |
|---|---|---|
| `bidNo` | 붙일 공고번호 (BOARD-03.3). 「글 쓰기」 `bidNo`와 같은 규칙. 생략·`null`이면 붙어 있던 공고가 빠진다 (화면은 고치기 폼의 공고를 늘 담아 보낸다) | 비었거나 20자 초과: 「요청 값이 올바르지 않습니다.」 / 없는 공고: 404 `BID_NOT_FOUND` 「공고를 찾을 수 없습니다.」 (글은 그대로) |

- 바뀌는 칸: `category`·`title`·`content`·`bidNo`·`updatedAt`(서버 시각, 초 미만 자름). 안 바뀌는 칸: 글 번호·글쓴이·`createdAt`.
- 같은 글을 동시에 고치면 나중에 저장한 내용이 남는다.
- 오류: 번호가 숫자가 아님·요청 본문 없음·깨진 JSON·입력 규칙 위반 400 `INVALID_INPUT`, Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 없는 글 404 `POST_NOT_FOUND`, 남의 글 403 `FORBIDDEN` 「내가 쓴 글만 고칠 수 있어요」, 없는 공고 404 `BID_NOT_FOUND`.
- 확인 순서: Access 없음·만료 401 → 번호가 숫자 아님·요청 본문 없음·깨진 JSON 400 → 탈퇴한 회원 401 → 없는 글 404 → 남의 글 403 → 입력 400(카테고리·제목·본문, 그다음 `bidNo`) → 없는 공고 404.

### 글 지우기 `DELETE /api/posts/{postId}` (BOARD-01.4, D-80)

Access 필요. 글쓴이 본인만 지울 수 있다. 지운 글은 되돌릴 수 없다. 200과 `data`는 `null`이다.

- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`, 없는 글·이미 지운 글 404 `POST_NOT_FOUND`, 남의 글 403 `FORBIDDEN` 「내가 쓴 글만 지울 수 있어요」.
- 확인 순서: Access 없음·만료 401 → 번호가 숫자 아님 400 → 탈퇴한 회원 401 → 없는 글·이미 지운 글 404 → 남의 글 403.
- 같은 글을 동시에 두 번 지우면 하나는 200, 하나는 404다.

### 댓글 목록 `GET /api/posts/{postId}/comments?page=` (BOARD-04.1·04.2, D-80·D-87)

비로그인 공개 (선택 인증). 글 하나의 최상위 댓글과 그 답글을 준다. 댓글 쓰기·고치기·지우기는 Access가 있어야 한다 (BOARD-04.3~04.6). 글은 「글 보기」 절.

- 응답 `data`: `{ items, page, size, totalCount, commentCount }`. `page`는 요청한 쪽(기본 1), `size`는 늘 20이다 (`size`는 받지 않고 보내도 무시한다).
- `totalCount`는 보이는 최상위 댓글 수(지운 자리 포함), `commentCount`는 그 글의 지우지 않은 댓글과 답글 수다. 두 수는 어느 쪽을 불러도 같다. 없는 쪽은 `items: []`다.
- 지운 댓글은 지우지 않은 답글이 하나라도 남아 있을 때만 자리로 나온다 (`deleted: true`, `content`·`author`·`createdAt`·`updatedAt`은 `null`, `mine`은 `false`, 키는 그대로, 남은 답글은 `replies`에). 남은 답글이 없으면 목록에서 빠지고 `commentCount`에서도 빠진다. 지운 답글은 나오지 않는다.
- `items[]`는 최상위 댓글이고, 한 줄은 `{ commentId, parentId, content, author, mine, deleted, createdAt, updatedAt, replies }`다. `replies[]`는 그 댓글의 답글이고 같은 키에서 `replies`만 없다.
- `parentId`는 최상위면 `null`, 답글이면 부모 댓글 번호다. 최상위에는 `replies`가 늘 있고 답글이 없으면 `[]`다. 답글은 한 단계뿐이다.
- `author`·`mine`은 「글 보기」와 같다 (회사명만 보이고 이름·이메일은 없다. 탈퇴한 회원은 `{ null, null, true }`, `mine`은 쓴 회원이 볼 때만 `true`). `deleted`는 지운 댓글이면 `true`다.
- `content`는 저장된 글자 그대로다. 시각은 `2026-12-04T10:00:00+09:00` 모양이다.
- 정렬은 최상위와 답글 모두 `createdAt` 오름차순, 같은 초면 `commentId`가 작은 것 먼저다. 고쳐도 순서는 그대로다.
- 오류: 없는 글 404 `POST_NOT_FOUND`, 숫자가 아니거나 Long을 넘는 글 번호와 숫자가 아니거나 1보다 작거나 int를 넘는 `page` 400 `INVALID_INPUT`(글이 있는지보다 먼저 본다. `page=`처럼 비면 1쪽), Access가 만료·잘못되면 401 `UNAUTHORIZED`.

### 댓글 쓰기 `POST /api/posts/{postId}/comments` (BOARD-04.3·04.4, D-80·D-87)

Access 필요. 대표·구성원 모두 쓸 수 있다. 201과 「댓글 목록」의 `items[]` 한 줄과 같은 모양(`replies` 없음)을 주고 `mine`은 `true`, `deleted`는 `false`이고, `parentId`는 보낸 값(없거나 `null`이면 최상위라 `null`)이다. 글쓴이는 Access의 회원이다.

| 요청 필드 | 규칙 | 틀리면 (400 `INVALID_INPUT`) |
|---|---|---|
| `content` | 공백·줄바꿈뿐이거나 없으면 안 된다 | 「댓글을 입력해 주세요」 |
| | 500자까지. 앞뒤 공백·줄바꿈·HTML 글자도 받은 그대로 저장한다 | 「댓글은 500자까지 쓸 수 있어요」 |
| `parentId` | 없거나 `null`이면 최상위 댓글, 숫자면 그 댓글의 답글이다. 부모는 같은 글의 지우지 않은 최상위 댓글이어야 한다 | 다른 글의 댓글: 400 기본 문구, 답글에 다는 답글: 400 「답글에는 답글을 달 수 없어요」, 숫자가 아니거나 Long을 넘음: 400 (Spring 기본 처리), 없는 댓글·지운 댓글: 404 `COMMENT_NOT_FOUND` 「댓글을 찾을 수 없어요」 |

- 글자는 코드포인트로 센다 (이모지 1자, `\r\n`은 2자).
- `parentId`는 JSON 숫자로 보낸다. 빈 글자(`""`, 공백)는 `null`(최상위)로, 소수는 정수로(`11.9` → 11), 숫자 글자는 숫자로(`"11"` → 11) 바뀌어 400이 아니다.
- `memberId`·`commentId`·`createdAt`·`author` 같은 다른 필드는 무시한다. `createdAt`과 `updatedAt`은 서버 시각(초 미만 자름)이고 서로 같다.
- 같은 요청을 두 번 보내면 댓글이 두 개 생긴다 (화면이 보내는 동안 버튼을 막는다).
- 오류: 글 번호가 숫자가 아님(Long을 넘음 포함)·요청 본문 없음·깨진 JSON·입력 규칙 위반 400 `INVALID_INPUT`, Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 없는 글 404 `POST_NOT_FOUND` 「글을 찾을 수 없어요」, 부모 댓글이 없거나 지웠으면 404 `COMMENT_NOT_FOUND`. 저장하는 사이 글이 지워져도 `POST_NOT_FOUND` 404다. 부모를 확인한 뒤 저장하기 전에 부모가 지워지면 잠금을 걸지 않으므로 그대로 201로 저장된다.
- 확인 순서: Access 없음·만료 401 → 글 번호가 숫자 아님·요청 본문 없음·깨진 JSON 400 → 탈퇴한 회원 401 → 없는 글 404 → 부모(`parentId`가 있을 때만: 없거나 지움 404 → 다른 글 400 → 답글에 다는 답글 400) → 본문 입력 400.

### 댓글 고치기 `PUT /api/comments/{commentId}` (BOARD-04.5, D-80·D-87)

Access 필요. 쓴 회원 본인만 고칠 수 있다. 200과 「댓글 목록」의 `items[]` 한 줄과 같은 모양(`replies` 없음)을 주고 `mine`은 `true`, `deleted`는 `false`다. 답글도 같은 주소로 고친다.

- 요청 필드는 `content` 하나이고 입력 규칙은 「댓글 쓰기」 표와 같다 (비면 안 됨, 500자까지, 받은 그대로 저장). `parentId`·`memberId` 같은 다른 필드는 무시한다.
- 바뀌는 칸: `content`·`updatedAt`(서버 시각, 초 미만 자름). 안 바뀌는 칸: 댓글 번호·글·`parentId`·쓴 회원·`createdAt`. 목록 순서도 그대로다.
- 같은 댓글을 동시에 고치면 나중에 저장한 내용이 남는다. 확인한 뒤 저장하기 전에 댓글이 지워지거나 쓴 회원이 바뀌면 404 `COMMENT_NOT_FOUND`다.
- 오류: 번호가 숫자가 아님(Long을 넘음 포함)·요청 본문 없음·깨진 JSON·입력 규칙 위반 400 `INVALID_INPUT`, Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 없는 댓글·지운 댓글 404 `COMMENT_NOT_FOUND` 「댓글을 찾을 수 없어요」, 남의 댓글 403 `FORBIDDEN` 「내가 쓴 댓글만 고칠 수 있어요」.
- 확인 순서: Access 없음·만료 401 → 번호가 숫자 아님·요청 본문 없음·깨진 JSON 400 → 탈퇴한 회원 401 → 없는 댓글·지운 댓글 404 → 남의 댓글 403 → 본문 입력 400.

### 댓글 지우기 `DELETE /api/comments/{commentId}` (BOARD-04.6, D-80·D-87)

Access 필요. 쓴 회원 본인만 지울 수 있다. 답글도 같은 주소로 지운다. 지운 댓글은 되돌릴 수 없다. 200과 `data`는 `null`이다.

- 행은 남기고 지운 시각을 적고 `content`를 비운다. `updatedAt`은 그대로다. 답글이 남아 있으면 「댓글 목록」에 삭제된 자리(`deleted: true`)로 나오고, 글의 `commentCount`는 1 줄어든다.
- 오류: 번호가 숫자가 아님(Long을 넘음 포함) 400 `INVALID_INPUT`, Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 없는 댓글·이미 지운 댓글 404 `COMMENT_NOT_FOUND` 「댓글을 찾을 수 없어요」, 남의 댓글 403 `FORBIDDEN` 「내가 쓴 댓글만 지울 수 있어요」.
- 확인 순서: Access 없음·만료 401 → 번호가 숫자 아님 400 → 탈퇴한 회원 401 → 없는 댓글·지운 댓글 404 → 남의 댓글 403.
- 같은 댓글을 동시에 두 번 지우면 하나는 200, 하나는 404다.

### 기관 상세 `GET /api/agencies/{agencyCode}` (REVIEW-01.2, D-88)

비로그인 공개 (선택 인증). 기관은 수요기관 코드(`dminsttCd`)로 구분한다. 공고 목록은 공고 검색과 같은 규칙이다: 최신 차수만 보고, 기관 코드도 최신 차수의 코드로 비교하며, 최신 차수가 취소인 공고는 뺀다. 한 공고가 두 목록에 함께 나올 수 있다. 카드는 「공고 카드」 절이고 로그인했으면 `watched`도 검색과 같다. 코드는 받은 글자 그대로 비교한다 (대소문자를 바꾸거나 앞뒤 공백을 지우지 않음).

| 필드 | 타입 | 뜻 |
|---|---|---|
| `agencyCode` | string | 수요기관 코드 |
| `agencyName` | string | 기관명. 그 코드로 처음 들어온 이름 (이름이 바뀌어도 그대로) |
| `reviewSummary` | object | 리뷰 요약 (REVIEW-01.4). 「리뷰 요약」 절의 `data`와 같은 모양·값 (리뷰가 없으면 0·null·0 분포) |
| `openBids` | object | 진행 중 공고 `{ items: BidSummary[], totalCount }` (REVIEW-01.3). 마감 전(정각 포함)이거나 마감이 없는 공고, 마감 가까운 순(마감 없음은 맨 끝). 최대 10개, `totalCount`는 개수 제한과 상관없는 전체 |
| `recentBids` | object | 최근 공고 `{ items: BidSummary[], totalCount }` (REVIEW-01.3). 마감 지난 공고도 넣고, 첫 차수 공고일시 내림차순(정정된 옛 공고가 위로 오지 않음, 없음은 맨 끝). 최대 10개 |
| `recentYearBidCount` | number | 최근 1년(지금부터 1년 전 같은 시각 이후, 미래 포함) 최신 차수 공고일 기준 공고 수. 취소·공고일 빈 것 제외. 늘 있음, 없으면 0 (REVIEW-01.10) |
| `collectedAt` | string \| null | 마지막 공고 수집 성공 끝 시각 (+09:00, 검색·상세와 같음). 성공 수집이 없으면 `null` |
| `following` | boolean | 내가 이 기관을 팔로우 중인지 (FOLLOW-03.4). 같은 회사 동료의 팔로우는 보지 않는다. 비로그인·탈퇴한 회원의 남은 Access는 `false`. 늘 있음 |

- 없는 기관 404면 `data`가 없다 (`data: null`, `error`만 있음).
- 오류: 없는 코드(대소문자만 다름·앞뒤 공백·한글·`.` 포함) 404 `AGENCY_NOT_FOUND` 「기관을 찾을 수 없어요」, Access가 만료·잘못되면 401 `UNAUTHORIZED`. 형식 검사로 400을 내지 않는다.
- `%2F`·`%5C`·`;`가 든 주소는 Spring Security가 컨트롤러 전에 400(본문 없음)으로 막는다.

### 리뷰 쓰기 `POST /api/agencies/{agencyCode}/reviews` (REVIEW-02.1, D-88)

Access 필요. 구성원(MEMBER)도 쓸 수 있다. 리뷰는 회원당 기관 1개이고, 같은 회사의 다른 회원은 같은 기관에 각자 쓸 수 있다.

- 요청: `{ "ratingChange": 4, "ratingPayment": 5, "ratingCommunication": 3, "content": "대금은 빨리 줬어요" }`. 별점은 셋 다 필수인 JSON 정수 1~5(`3.0`·`"3"`·`true`는 400). 글은 앞뒤 공백을 빼고 저장하며 뺀 뒤 1~1,000자(코드포인트, 줄바꿈도 셈), 가운데 줄바꿈은 그대로. 요청의 `reviewId`·`memberId`·`author`·`createdAt`은 무시한다.
- 응답 201 `data` (리뷰 하나, 쓰기·고치기·기관별 목록이 같은 모양, 키는 늘 있음):
  `{ "reviewId": 5, "ratingChange": 4, "ratingPayment": 5, "ratingCommunication": 3, "content": "…", "author": { "companyId": 3, "companyName": "우리정보", "withdrawn": false }, "mine": true, "participation": null, "createdAt": "2026-12-05T10:00:00+09:00", "updatedAt": "2026-12-05T10:00:00+09:00" }`. 시각은 초 미만 없이 KST, 쓸 때는 둘이 같다.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 없는 기관 404 `AGENCY_NOT_FOUND`, 이미 이 기관에 씀 409 `REVIEW_ALREADY_EXISTS` 「이 기관에는 이미 리뷰를 썼어요」(`error.details.reviewId`에 기존 리뷰 번호, 화면은 고치기로 안내), 별점이 틀림 400 `INVALID_INPUT` 「별점은 1~5로 골라 주세요」, 글이 틀림 400 `INVALID_INPUT` 「리뷰는 1~1,000자로 입력해 주세요」. 별점과 글이 함께 틀리면 별점 문구 하나.
- 확인 순서: 401 → 탈퇴한 회원 401 → 없는 기관 404 → 이미 씀 409 → 입력 400. 같은 회원의 요청이 동시에 와도 행은 하나이고 나머지는 409(기존 번호 포함)다.

### 기관별 리뷰 목록 `GET /api/agencies/{agencyCode}/reviews?sort=&page=&size=` (REVIEW-02.2, D-88)

비로그인 공개 (선택 인증). 응답 `data: { items, page, size, totalCount }`, `items`의 한 줄은 「리뷰 쓰기」 절의 리뷰 하나 모양이다.

- `sort`: `latest`(기본, 쓴 시각 내림차순) · `rating`(세 별점 합이 높은 순). 같으면 쓴 시각 내림차순 → 번호 내림차순. 없거나 빈 값이면 `latest`.
- `page` 1 이상(기본 1), `size` 1~100(기본 20, 와이어프레임 뒤 다시 정함). 범위 밖 `page`는 빈 `items`이고 `totalCount`는 그대로.
- `author`는 쓴 회원의 지금 회사다. 쓴 회원이 탈퇴했으면 `{ companyId: null, companyName: null, withdrawn: true }`이고 리뷰는 남는다. 회원 이름·이메일·회원 번호는 내리지 않는다.
- `mine`은 쓴 회원이 볼 때만 `true`다. 비로그인·같은 회사 다른 회원·탈퇴한 회원의 남은 Access는 `false`.
- `participation`(REVIEW-04.3, D-106): 쓴 회원의 지금 회사가 이 기관 공고에 입찰 참가를 확인했으면 `{ "bidNo": "R26BK01743600", "bidTitle": "…", "otherCount": 2 }`, 아니면 `null`(키는 늘 있음). 같은 회사 다른 회원의 리뷰에도 같은 값이다. 공고는 개찰 시각이 가장 늦은 것(같으면 공고번호 작은 것, 개찰 시각 없는 것은 뒤) 하나이고 `otherCount`는 나머지 수다. 탈퇴한 회원의 리뷰도 그 회원의 회사로 본다. 사업자번호는 내리지 않는다.
- 오류: `sort`가 두 값이 아니거나(`LATEST`·` latest` 포함) `page`·`size`가 범위 밖·숫자 아님 400 `INVALID_INPUT`, 없는 기관 404 `AGENCY_NOT_FOUND`, Access가 만료·잘못되면 401 `UNAUTHORIZED`. 리뷰가 없는 기관은 200과 빈 `items`.

### 리뷰 고치기 `PUT /api/reviews/{reviewId}` (REVIEW-02.3, D-88)

Access 필요. 쓴 회원만 고칠 수 있다. 별점 세 개와 글을 한꺼번에 바꾸고 기관은 바꿀 수 없다.

- 요청은 「리뷰 쓰기」와 같다(같은 입력 규칙·문구). 요청의 `agencyCode`·`memberId`는 무시한다.
- 응답 200 `data`는 고친 리뷰 하나(「리뷰 쓰기」 절 모양). `updatedAt`만 서버 시각(KST, 초 미만 없음)으로 바뀌고 `reviewId`·`createdAt`·글쓴이는 그대로다. 값이 같아도 `updatedAt`이 바뀐다.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`, 없는 리뷰(`0`·음수 포함) 404 `REVIEW_NOT_FOUND` 「리뷰를 찾을 수 없어요」, 남의 리뷰(같은 회사 다른 회원·대표 포함) 403 `FORBIDDEN` 「내가 쓴 리뷰만 고칠 수 있어요」, 입력 400.
- 확인 순서: 401 → 탈퇴한 회원 401 → 없는 리뷰 404 → 남의 리뷰 403 → 입력 400. 확인 뒤 그새 지워졌으면 404.

### 리뷰 지우기 `DELETE /api/reviews/{reviewId}` (REVIEW-02.4, D-88)

Access 필요. 쓴 회원만 지울 수 있고 DB에서 지운다. 지운 뒤 같은 회원이 같은 기관에 다시 쓸 수 있다.

- 응답 200 `data: null`. 다시 지우면 404.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 번호가 숫자가 아님 400 `INVALID_INPUT`, 없는 리뷰 404 `REVIEW_NOT_FOUND`, 남의 리뷰 403 `FORBIDDEN` 「내가 쓴 리뷰만 지울 수 있어요」.
- 확인 순서: 401 → 탈퇴한 회원 401 → 없는 리뷰 404 → 남의 리뷰 403. 같은 리뷰를 동시에 두 번 지우면 하나는 200, 하나는 404.

### 전체 리뷰 목록 `GET /api/reviews?sort=&page=&size=&q=` (REVIEW-06.1·06.3, D-88)

기관 리뷰 탭. 비로그인 공개 (선택 인증, `GET /api/reviews` 그 주소만 열린다). 응답 `data: { items, page, size, totalCount }`. 모든 기관의 리뷰가 나온다.

- 한 줄: `{ reviewId, agencyCode, agencyName, ratingChange, ratingPayment, ratingCommunication, summaryLine, author, mine, participation, createdAt, updatedAt }`. `participation`은 그 줄 기관 기준으로 「기관별 리뷰 목록」과 같다 (REVIEW-04.3). `content`는 내리지 않는다 (전문은 기관 상세의 기관별 목록에서).
- `summaryLine`: 줄바꿈·탭을 공백 하나로, 이어진 공백을 하나로 줄이고 앞뒤 공백을 뺀 글. 60자(코드포인트, 이모지 1자) 이하면 그대로, 넘으면 앞 60자에서 끝 공백을 빼고 `…`을 붙인다. 전각 공백·NBSP는 바꾸지 않는다.
- `sort`·`page`·`size`·`author`·`mine`·오류는 「기관별 리뷰 목록」과 같다 (없는 기관 404만 없음). 리뷰가 없으면 200과 빈 `items`.
- 06.3: `q`는 기관명 검색(앞뒤 공백 전각 포함 제거, 대소문자 무시, 부분 일치, `%`·`_`는 글자 그대로). 비면 거르지 않고 100자(코드포인트) 넘으면 400 `INVALID_INPUT`. `sort=rating_asc`(별점 합 낮은 순)는 이 목록에서만 허용하고 기관별 목록은 계속 400. `totalCount`는 거른 건수.
- `GET /api/reviews/{reviewId}`(한 건 조회)는 없다. 비로그인이면 401.

```json
{"success": true,
 "data": {"items": [
   {"reviewId": 7, "agencyCode": "1234567", "agencyName": "조달청",
    "ratingChange": 4, "ratingPayment": 5, "ratingCommunication": 3,
    "summaryLine": "대금은 빨리 줬어요. 과업 변경은 미리 알려 줬고 회의록도 바로 보내 줬어요. 다만 담당자가 두 번…",
    "author": {"companyId": 3, "companyName": "우리정보", "withdrawn": false},
    "mine": false,
    "participation": {"bidNo": "R26BK01743600", "bidTitle": "청사 청소 용역", "otherCount": 0},
    "createdAt": "2026-12-05T10:00:00+09:00", "updatedAt": "2026-12-05T10:00:00+09:00"}],
  "page": 1, "size": 20, "totalCount": 1},
 "error": null}
```

### 참가 확인할 공고 목록 `GET /api/agencies/{agencyCode}/participation-candidates` (REVIEW-04.4, D-106)

Access 필요. 내 리뷰 카드의 「참가 확인」에서 고를 공고다. 조달청을 부르지 않는다.

- 응답 200 `data: { items }`, 한 줄 `{ "bidNo": "R26BK01743600", "bidTitle": "…", "openAt": "2026-10-01T10:00:00+09:00", "verified": false }`.
- 이 기관(최신 차수 `demandAgencyCode`)의 개찰 끝난 공고만: 최신 차수가 취소가 아니고 개찰 시각이 있으며 지금(KST, 정각 포함) 이전. 개찰 시각 내림차순(같으면 공고번호 오름차순) 최대 20개. 없으면 빈 `items`.
- `verified`: 우리 회사가 이미 참가를 확인한 공고면 `true`.
- 회사에 사업자번호가 없어도 목록은 준다 (안내는 화면이 회사 프로필 `businessNo`로 판단).
- 오류: Access 없음·탈퇴한 회원 401 `UNAUTHORIZED`, 없는 기관 404 `AGENCY_NOT_FOUND`.

### 입찰 참가 확인 `POST /api/agencies/{agencyCode}/participations` (REVIEW-04.5, D-106)

Access 필요. 고른 공고의 조달청 개찰결과(`getOpengResultListInfoOpengCompt`) 투찰 업체 사업자번호에 우리 회사 번호가 있으면 회사 참가 이력을 저장한다. 그 뒤 우리 회사 회원이 이 기관에 쓴 리뷰에 `participation`이 붙고 점수에 들어간다 (REVIEW-04.3·04.6).

- 요청 `{ "bidNo": "R26BK01743600" }`. 응답 200 `data: { "verified": true }` (찾음, 이력 저장) 또는 `{ "verified": false }` (목록에 없음·개찰결과가 아직 없음, 저장 안 함, 다른 공고의 이력은 그대로).
- 이미 확인한 공고는 조달청을 부르지 않고 `true`. 같은 공고를 동시에 두 번 보내도 이력은 하나이고 둘 다 `true`.
- 오류 (확인 순서대로): Access 없음·탈퇴한 회원 401 `UNAUTHORIZED` → 없는 기관 404 `AGENCY_NOT_FOUND` → `bidNo` 없음·`null`·빈 글·공백뿐·21자 이상 400 `INVALID_INPUT` → 고를 수 없는 공고(다른 기관·개찰 전·취소·없는 공고, 앞뒤 공백 포함 그대로 비교) 400 `INVALID_INPUT` 「참가를 확인할 수 없는 공고예요」 → 회사에 사업자번호 없음 409 `BUSINESS_NO_REQUIRED` 「회사 프로필에 사업자번호를 넣어 주세요」 → 조달청 실패 503 `G2B_UNAVAILABLE` 「조달청에 연결하지 못했어요. 잠시 후 다시 시도해 주세요」 (재시도 없음, 저장 안 함).
- 응답·로그에 사업자번호를 남기지 않는다. 국세청 진위확인은 하지 않는다 (D-106 한계).

### 리뷰 요약 `GET /api/agencies/{agencyCode}/reviews/summary` (REVIEW-03.1·03.2, D-08·D-88)

비로그인 공개 (선택 인증). 부를 때마다 계산한다(캐시 없음). 같은 요약이 기관 상세에도 들어간다(REVIEW-01.4).

- 응답 200 `data`: `{ "reviewCount": 3, "verifiedCount": 3, "companyCount": 2, "averages": { "change": 4.0, "payment": 3.0, "communication": 3.0, "overall": 3.3 }, "distributions": { "change": {"1":1,"2":0,"3":0,"4":0,"5":2}, "payment": {"1":0,"2":0,"3":3,"4":0,"5":0}, "communication": {"1":0,"2":0,"3":3,"4":0,"5":0} } }`.
- **평균은 회사 단위다** (D-08): 항목마다 같은 회사(읽는 때 회원의 회사) 리뷰를 먼저 평균 내 그 회사의 한 표로 보고, 회사 표들을 평균 낸다. 마지막에 한 번만 소수 첫째 자리로 반올림(HALF_UP)하고 늘 소수 한 자리로 내린다(`4.0`). 예: 회사 A 회원 둘이 5·1, 회사 B 회원 하나가 5 → 4.0 (리뷰 단위였다면 3.7).
- `averages.overall`(FR-REVIEW-03.4): 세 항목 회사 평균(반올림 전)의 평균. 마지막에 한 번 소수 한 자리 HALF_UP, 리뷰가 없으면 `null`. 위 예시는 (4.0+3.0+3.0)/3 = 3.3.
- **평균·분포·`overall`·`companyCount`는 입찰 참가가 확인된 회사의 리뷰만 센다** (REVIEW-04.6, D-106): 쓴 회원의 지금 회사에 이 기관의 참가 이력이 하나라도 있는 리뷰. `reviewCount`는 전체 리뷰 수, `verifiedCount`는 확인된 리뷰 수다.
- 탈퇴한 회원의 리뷰도 들어간다. `companyCount`는 평균에 들어간 (확인된) 회사 수다.
- `distributions`(REVIEW-03.2): `{ "change": {"1":1,"2":0,"3":0,"4":0,"5":2}, "payment": {…}, "communication": {…} }`. **분포는 리뷰 개수다** (평균은 회사 단위, 분포는 리뷰 단위로 기준이 다르다). 키는 늘 `"1"`~`"5"` 다섯 개이고 없는 별점은 0, 항목마다 합이 `verifiedCount`다 (12/11 REVIEW-04.6 전에는 `reviewCount`).
- 확인된 리뷰가 없으면 `verifiedCount`·`companyCount` 0, 평균 세 칸과 `overall` `null`(키는 있음), 분포는 다섯 칸 모두 0. `reviewCount`는 전체 리뷰 수 그대로다.
- 오류: 없는 기관 404 `AGENCY_NOT_FOUND`, Access가 만료·잘못되면 401 `UNAUTHORIZED`.

### 사전규격 상세 `GET /api/pre-specs/{preSpecNo}` (PRESPEC-01.5)

비로그인 공개 (선택 인증). 번호만 맞으면 본공고가 연결된 것, 의견 마감이 지난 것도 나온다 (맞춤 목록의 숨김은 목록 규칙이다). 근거: `docs/requirements/PRESPEC.md` 정한 것 2~12번.

- 경로 값: 서버가 앞뒤 공백(전각 포함)을 지우고 **대문자로 바꿔** 찾는다. 형식은 검사하지 않는다.
- 오류: 비었거나 정리 후 20자를 넘으면 400 `INVALID_INPUT`, 없는 번호면 404 `PRE_SPEC_NOT_FOUND`.

| 필드 | 타입 | 뜻 | null 가능 |
|---|---|---|---|
| `preSpecNo` | string | 사전규격등록번호 | 아니오 |
| `title` | string | 사업명 | 아니오 |
| `orderAgencyName` | string \| null | 발주기관 | 예 |
| `demandAgencyName` | string \| null | 실수요기관 (카드와 같은 이름) | 예 |
| `agencyCode` | string \| null | 실수요기관 이름과 정확히 같은 기관이 하나일 때 그 기관 코드, 아니면 null (PRESPEC-01.12) | 예 |
| `budgetAmount` | number \| null | 배정예산(원). 원본 그대로 (0·1원 포함) | 예 |
| `opinionCloseAt` | string \| null | 의견 등록 마감 (+09:00) | 예 |
| `registeredAt` | string \| null | 등록일시 (+09:00). `pre_spec.registered_at`이 NULL 허용이라 없을 수 있다 | 예 |
| `bidNoticeNos` | string[] | 연결된 본공고 번호. 늘 배열 (없으면 `[]`). 공고명·마감은 붙이지 않는다 | 아니오 |
| `attachments` | `{ fileName: null, url: string }[]` | 첨부. 늘 배열. 조달청 응답에 파일 이름이 없어 `fileName`은 늘 `null`이고 화면이 순번을 붙인다 | 아니오 |
| `deliveryDays` | number \| null | 납품 일수 (`dlvrDaynum`) | 예 |
| `deliveryDeadline` | string \| null | 납품 기한 (`dlvrTmlmtDt`, +09:00). `deliveryDays`와 함께 있는 건은 없었다 | 예 |
| `collectedAt` | string \| null | 마지막 사전규격 수집 성공 시각. 성공한 수집이 없으면 `null` | 예 |
| `watched` | boolean | 우리 회사가 찜했는지. 로그인하면 그 회사의 찜 여부 (포기한 찜도 `true`), 비로그인이면 `false` (FR-PRESPEC-01.6) | 아니오 |
| `memo` | string \| null | 우리 회사 찜의 메모. 비로그인·찜 없음·메모 없음이면 `null` (FR-PRESPEC-01.6) | 예 |

- 값이 `null`이어도 키는 늘 있다. 빈 문자열은 `null`이다. D-day·「마감 지남」 글자는 주지 않는다.

```json
{
  "success": true,
  "data": {
    "preSpecNo": "9000000001",
    "title": "AI 민원 분석 시스템 구축",
    "orderAgencyName": "행정안전부",
    "demandAgencyName": "행정안전부",
    "agencyCode": "1100000",
    "budgetAmount": 1553562760,
    "opinionCloseAt": "2026-12-10T18:00:00+09:00",
    "registeredAt": "2026-12-01T09:00:00+09:00",
    "bidNoticeNos": ["R26BK01736987"],
    "attachments": [{ "fileName": null, "url": "https://..." }],
    "deliveryDays": 120,
    "deliveryDeadline": null,
    "collectedAt": "2026-12-05T09:00:00+09:00",
    "watched": false,
    "memo": null
  },
  "error": null
}
```

### 사전규격 체크리스트 조회 `GET /api/pre-specs/{preSpecNo}/checklist` (PRESPEC-02.3)

비로그인 공개. 저장된 체크리스트를 읽기만 한다 (만들기는 PRESPEC-02.4). 근거: `docs/tdd/FR-PRESPEC-02/FR-PRESPEC-02.3.md`.

- 경로 값: 사전규격 상세와 같이 앞뒤 공백을 지우고 대문자로 바꿔 찾는다.
- 오류: 비었거나 정리 후 20자를 넘으면 400 `INVALID_INPUT`, 없는 사전규격이면 404 `PRE_SPEC_NOT_FOUND`.
- 저장본이 아직 없으면 200에 `checklist: null`이다.

| 필드 | 타입 | 뜻 | null 가능 |
|---|---|---|---|
| `preSpecNo` | string | DB의 사전규격등록번호 | 아니오 |
| `checklist` | object \| null | 저장된 체크리스트. 없으면 `null` | 예 |
| `checklist.sections` | `{ name: string, items: string[] }[]` | 제출 서류·투입 인력·수행 실적 세 칸. 항목이 없으면 `items: []` | 아니오 |
| `checklist.citations` | `{ n: number, title: string, location: string, url: string \| null }[]` | 근거 목록 | 아니오 |
| `checklist.notice` | string \| null | 안내 문구 | 예 |
| `checklist.madeAt` | string | 만든 시각 (+09:00) | 아니오 |

```json
{
  "success": true,
  "data": {
    "preSpecNo": "R26BD00271675",
    "checklist": {
      "sections": [
        {"name": "제출 서류", "items": ["사업자등록증 [근거 1]"]},
        {"name": "투입 인력", "items": []},
        {"name": "수행 실적", "items": ["유사 실적 3건"]}
      ],
      "citations": [{"n": 1, "title": "규격서.pdf", "location": "3쪽", "url": null}],
      "notice": null,
      "madeAt": "2026-12-07T10:00:00+09:00"
    }
  },
  "error": null
}
```

### 사전규격 체크리스트 만들기 `POST /api/pre-specs/{preSpecNo}/checklist` (PRESPEC-02.4)

로그인 필요(Access 토큰). 요청 본문은 없다. 저장본이 없으면 AI 질문(`task=CHECKLIST`)을 접수해 202를 돌려주고, 처리 결과는 02.5가 저장한다. 근거: `docs/tdd/FR-PRESPEC-02/FR-PRESPEC-02.4.md`.

확인 순서: 401 → 400 → 404 → 저장본 있으면 200 → 진행 중 질문 있으면 429 → 접수 202.

| 상태 | 언제 | `data` |
|---|---|---|
| 200 | 이미 저장본이 있음 (진행 중 질문이 있어도 200) | GET과 같은 `{ preSpecNo, checklist }` |
| 202 | 새로 접수함 | `{ questionId: number, status: "PENDING" }` |
| 400 `INVALID_INPUT` | 번호가 비었거나 정리 후 20자 초과 | - |
| 401 `UNAUTHORIZED` | 토큰 없음·탈퇴 회원 | - |
| 404 `PRE_SPEC_NOT_FOUND` | 없는 사전규격 | - |
| 429 `AI_QUESTION_IN_PROGRESS` | 저장본이 없고 이 회원의 AI 질문이 진행 중 | `error.details.questionId` |

- 경로 값은 GET과 같이 앞뒤 공백을 지우고 대문자로 바꿔 찾고, 질문 행의 `target_no`에는 DB 번호를 저장한다.
- 질문 문구는 고정: "이 사업 제안 준비에 필요한 제출 서류, 투입 인력, 수행 실적을 체크리스트로 정리해 줘."

```json
{ "success": true, "data": { "questionId": 12, "status": "PENDING" }, "error": null }
```

## 2차 API

| 기능 | Method | URL | 인증 | FR |
|---|---|---|---|---|
| 게시글 목록 (응답은 「글 목록」 절, `keyword` 포함) | GET | `/api/posts?category=&keyword=&sort=&page=&size=` | — | BOARD-02 |
| 게시글 작성 (「글 쓰기」 절) | POST | `/api/posts` | ✅ | BOARD-01 |
| 게시글 상세·수정·삭제 | GET / PUT / DELETE | `/api/posts/{postId}` (상세 응답은 「글 보기」 절, 수정은 「글 고치기」 절, 삭제는 「글 지우기」 절) | 수정·삭제 ✅ | BOARD-01 |
| 댓글 목록·작성 (목록 응답은 「댓글 목록」 절, 작성은 「댓글 쓰기」 절) | GET / POST | `/api/posts/{postId}/comments` | 작성 ✅ | BOARD-04 |
| 댓글 수정(「댓글 고치기」 절)·삭제(「댓글 지우기」 절) | PUT / DELETE | `/api/comments/{commentId}` | ✅ | BOARD-04 |
| 공고 관련 글 (Should, 「공고별 관련 글」 절) | GET | `/api/bids/{bidNo}/posts?page=&size=` | ✅ | BID-04 |
| 팔로우 (「회사 팔로우」 절) / 취소 (「회사 팔로우 취소」 절) | POST / DELETE | `/api/companies/{companyId}/follow` | ✅ | FOLLOW-01 |
| 기관 팔로우 (「기관 팔로우」 절) / 취소 (「기관 팔로우 취소」 절) | POST / DELETE | `/api/agencies/{agencyCode}/follow` | ✅ | FOLLOW-03 |
| 회사 팔로워 (「회사 팔로워 목록」 절) | GET | `/api/companies/{companyId}/followers?page=&size=&sort=` | — | FOLLOW-01 |
| 내 팔로잉 (「내 팔로잉 목록」 절) | GET | `/api/me/following?page=&size=&sort=` | ✅ | FOLLOW-01 |
| 내 회사 팔로워 (「내 회사 팔로워 목록」 절) | GET | `/api/me/followers?page=&size=&sort=` | ✅ | FOLLOW-01 |
| 내가 팔로우한 기관 (「내가 팔로우한 기관 목록」 절) | GET | `/api/me/following-agencies?page=&size=` | ✅ | FOLLOW-03 |
| 회사 카드 | GET | `/api/companies/{companyId}` | — | FOLLOW-01 |
| 회사 작성 글 (「회사 작성 글」 절) | GET | `/api/companies/{companyId}/posts?page=&size=` | — | FOLLOW-01 |
| 회사 작성 리뷰 (「회사 작성 리뷰」 절) | GET | `/api/companies/{companyId}/reviews?page=&size=` | — | FOLLOW-01 |
| 기관 상세 (「기관 상세」 절) | GET | `/api/agencies/{agencyCode}` | — | REVIEW-01 |
| 사전규격 검색 (「사전규격 검색」 절) | GET | `/api/pre-specs` | — | BID-02 |
| 사전규격 상세 (「사전규격 상세」 절) | GET | `/api/pre-specs/{preSpecNo}` | — | PRESPEC-01 |
| 사전규격 체크리스트 조회 (「사전규격 체크리스트 조회」 절) | GET | `/api/pre-specs/{preSpecNo}/checklist` | — | PRESPEC-02 |
| 사전규격 체크리스트 만들기 (「사전규격 체크리스트 만들기」 절) | POST | `/api/pre-specs/{preSpecNo}/checklist` | ✅ | PRESPEC-02 |
| 리뷰 목록·작성 | GET / POST | `/api/agencies/{agencyCode}/reviews` | 작성 ✅ | REVIEW-02 |
| 리뷰 수정·삭제 | PUT / DELETE | `/api/reviews/{reviewId}` | ✅ | REVIEW-02 |
| 전체 리뷰 목록 (「전체 리뷰 목록」 절, 기관 리뷰 탭) | GET | `/api/reviews` | ✅ | REVIEW-06 |
| 내가 쓴 글·댓글·리뷰 (「내가 쓴 글·댓글·리뷰 목록」 절) | GET | `/api/members/me/posts`, `/api/members/me/comments`, `/api/members/me/reviews` (`?page=&size=`) | ✅ | MYPAGE-02 |
| 최근 본 공고 기록·목록 (「최근 본 공고」 절) | POST / GET | `/api/members/me/recent-bids/{bidNo}`, `/api/members/me/recent-bids` | ✅ | BID-08 |
| 리뷰 요약 (회사 단위 평균) ✏️ | GET | `/api/agencies/{agencyCode}/reviews/summary` | — | REVIEW-03 |
| 참가 확인할 공고 목록 (「참가 확인할 공고 목록」 절) | GET | `/api/agencies/{agencyCode}/participation-candidates` | ✅ | REVIEW-04 |
| 입찰 참가 확인 (「입찰 참가 확인」 절) | POST | `/api/agencies/{agencyCode}/participations` | ✅ | REVIEW-04 |
| 변경 내역 | GET | `/api/bids/{bidNo}/changes` | — | BID-05 |
| AI 3줄 요약 (「AI 3줄 요약」 절) | GET | `/api/bids/{bidNo}/summary` | — | AI-02.5 |
| AI 3줄 요약 만들기 (「AI 3줄 요약 만들기」 절) | POST | `/api/bids/{bidNo}/summary` | — | AI-02.7 |
| 개찰 결과 (「개찰 결과」 절) | GET | `/api/bids/{bidNo}/opening-result` | — (선택 인증) | BID-07 |
| 「변경됨」 따로 묻기 | GET | `/api/bids/changed?bidNos=` | — | BID-05 |
| 자격 검사 | GET | `/api/bids/{bidNo}/qualification` | ✅ | BID-06 |
| 자격 설명 만들기 (「자격 설명 만들기」 절) | POST | `/api/bids/{bidNo}/qualification/explain` | ✅ | BID-06 |
| 알림 목록 | GET | `/api/notifications?page=&size=&group=` | ✅ | NOTI-02 |
| 안 읽은 수 | GET | `/api/notifications/unread-count` | ✅ | NOTI-02 |
| 알림 설정 보기 | GET | `/api/notifications/settings` | ✅ | NOTI-04 |
| 알림 종류 켜기·끄기 | PUT | `/api/notifications/settings/{type}` | ✅ | NOTI-04 |
| 읽음 처리 | PATCH | `/api/notifications/{id}/read`, `/api/notifications/read-all` | ✅ | NOTI-02 |
| AI 질문 접수 (「AI 질문 접수」 절) | POST | `/api/ai/questions` | ✅ | AI-01 |
| AI 질문 결과 조회 (「AI 질문 결과 조회」 절) | GET | `/api/ai/questions/{questionId}` | ✅ | AI-01 |

노션 v2에 있던 `/api/bids/{bidNo}/match-reason`(AI-03), `/api/ai/search-filters`(AI-04)는 기능이 제외돼 뺐다 (D-05).

### 공고별 관련 글 `GET /api/bids/{bidNo}/posts` (BID-04.1)

로그인 없이 부른다. 이 공고에 붙은 글(`post.bid_no`가 같은 글)만 최신순(`created_at` 내림, 같으면 `id` 내림)으로 준다.

- 요청: `page`(기본 1)·`size`(기본 20, 1~100)만 받는다. `category`·`keyword`는 받지 않는다. 경로 공고번호는 앞뒤 공백을 지우고 대문자로 바꿔 찾는다.
- 응답 `data`: 「글 목록」과 같은 `{ items, page, size, totalCount }`, `items`의 한 줄도 같다 (`postId`·`category`·`title`·`author`·`bid`·`createdAt`·`commentCount`, `bid`는 `{ bidNoticeNo, title, status }`). 붙은 글이 없으면 빈 `items`와 `totalCount` 0. 탈퇴한 회원의 글도 나오고 `author.withdrawn`이 true다.
- 오류: 400 `INVALID_INPUT` (공고번호가 비었거나 20자 초과, `page`<1, `size`<1 또는 >100), 404 `BID_NOT_FOUND` (없는 공고).
- 확인 순서: 입력 400(공고번호 형식·page·size) 먼저, 그다음 공고 존재 404. 그래서 없는 공고번호에 `page=0`이 같이 오면 400이다.

### 개찰 결과 `GET /api/bids/{bidNo}/opening-result` (BID-07.4·07.5, D-107)

비로그인 공개(선택 인증). 개찰이 끝난 공고의 개찰 순위 표를 돌려준다. 처음 열 때 조달청 개찰결과(`getOpengResultListInfoOpengCompt`)를 한 번 불러 정리해 저장하고, 그다음부터는 저장분으로 응답한다. 근거: `docs/requirements/BID.md` FR-BID-07 정한 것 2~13, 07.4·07.5.

- 응답 200 `data`:
```json
{
  "bidNo": "R26BK01743600",
  "status": "OK",
  "fetchedAt": "2026-12-14T11:20:00+09:00",
  "totalCount": 6,
  "firstPlace": { "companyName": "동우바이오(주)", "bidAmount": 154100, "bidRate": 88.201, "mine": false },
  "rows": [
    { "rank": 1, "companyName": "동우바이오(주)", "bidAmount": 154100, "bidRate": 88.201, "remark": "정상", "mine": false },
    { "rank": null, "companyName": "주식회사 그린웨이", "bidAmount": 153530, "bidRate": 87.874, "remark": "낙찰하한선 미달", "mine": false }
  ]
}
```

| 필드 | 타입 | 뜻 |
|---|---|---|
| `bidNo` | string | 공고번호 (DB 값) |
| `status` | string | `OK`(결과 있음) · `EMPTY`(조달청 0건) · `NOT_OPENED`(개찰 전: 개찰일시 없음 또는 지금보다 뒤) · `CANCELED`(최신 차수 취소) |
| `fetchedAt` | string \| null | 조달청에서 가져온 시각 `+09:00`. `NOT_OPENED`·`CANCELED`면 `null` |
| `totalCount` | number | `rows` 길이 (순위가 빈 줄 포함) |
| `firstPlace` | object \| null | 순위가 1인 첫 줄. 없으면 `null` (비고로 짐작하지 않는다) |
| `rows[]` | object[] | 순위 오름차순, 순위가 빈 줄은 맨 뒤. 페이지 없이 전부 |
| `rank` | number \| null | 1 이상 정수. 빈 값이면 `null` |
| `bidAmount` | number \| null | 투찰금액(원, 정수) |
| `bidRate` | number \| null | 투찰률(반올림 없음). 협상 공고는 모두 `null` |
| `remark` | string \| null | 비고 (예 「정상」·「낙찰하한선 미달」) |
| `mine` | boolean | 로그인 회원 회사 사업자번호와 같은 줄이면 `true` (07.5). 비로그인·번호 없음이면 모두 `false` |

- `OK`가 아니면 `totalCount: 0`, `firstPlace: null`, `rows: []`다.
- 다시 부르기: `OK` 저장분은 다시 부르지 않는다. `EMPTY`는 가져온 지 1시간이 지나면(정각 포함) 다시 부르고, 또 0건이면 `fetchedAt`만 바뀐다. 취소·개찰 전 판단은 저장분보다 먼저 한다.
- 사업자번호·대표자명은 응답에 없다 (저장은 「우리 회사」 비교용으로만).
- 개찰 전·취소가 400이 아니라 200 + `status`인 이유: 공고 상세 카드가 상태를 보고 숨길지 정하는 조회라서다 (REVIEW-04.5 참가 확인은 고를 수 없는 공고를 고른 요청이라 400). 기준 시각 이름이 `collectedAt`이 아니라 `fetchedAt`인 이유: 수집 회차가 아니라 이 공고의 개찰결과를 조달청에서 가져온 시각이라서다.
- 오류: 400 `INVALID_INPUT`(공고번호가 비었거나 정리 후 20자 초과), 404 `BID_NOT_FOUND`, 503 `G2B_UNAVAILABLE`(조달청 실패, 저장분은 그대로). 400·404면 조달청을 부르지 않는다. Access가 만료됐거나 잘못되면 401 (07.5, 선택 인증 D-58).

### 회사 팔로우 `POST /api/companies/{companyId}/follow` (FOLLOW-01.2)

Access 필요. 로그인한 회원이 다른 회사를 팔로우한다. 이미 팔로우 중이어도 200이다 (여러 번 눌러도 같은 결과).

- 응답 200 `data` 예시: `{ "following": true, "alreadyFollowing": false, "followerCount": 3 }`. `alreadyFollowing`은 이미 팔로우 중이었으면 `true`, `followerCount`는 그 회사를 팔로우한 회사 수(탈퇴한 회원 제외, 같은 회사 회원 여럿은 1)다.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`, 내 회사 400 `CANNOT_FOLLOW_OWN_COMPANY` 「내 회사는 팔로우할 수 없어요」, 없는 회사·활성 회원이 없는 회사 404 `COMPANY_NOT_FOUND` 「회사를 찾을 수 없어요」.
- 확인 순서: Access 없음·만료 401 → 번호가 숫자 아님 400 → 탈퇴한 회원 401 → 내 회사 400 → 이미 팔로우 중이면 200 → 없는 회사 404 → 저장.

### 기관 팔로우 `POST /api/agencies/{agencyCode}/follow` (FOLLOW-03.2)

Access 필요. 로그인한 회원이 기관을 팔로우한다. 이미 팔로우 중이어도 200이다 (여러 번 눌러도 같은 결과). 요청 본문은 없다. `agencyCode`는 받은 그대로 기관 코드와 맞춘다.

- 응답 200 `data` 예시: `{ "following": true, "alreadyFollowing": false }`. `alreadyFollowing`은 이미 팔로우 중이었으면 `true`다.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 없는 기관 404 `AGENCY_NOT_FOUND` 「기관을 찾을 수 없어요」.
- 확인 순서: Access 없음·만료 401 → 탈퇴한 회원 401 → 없는 기관 404 → 이미 팔로우 중이면 200 → 저장.

### 기관 팔로우 취소 `DELETE /api/agencies/{agencyCode}/follow` (FOLLOW-03.3)

Access 필요. 로그인한 회원이 기관 팔로우를 취소한다. 팔로우 안 한 기관·없는 기관 코드도 200이다 (여러 번 눌러도 같은 결과, 기관을 확인하지 않는다). 지우는 것은 내 팔로우뿐이다.

- 응답 200 `data` 예시: `{ "following": false }`.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`.
- 확인 순서: Access 없음·만료 401 → 탈퇴한 회원 401 → 삭제 → 200.

### 회사 팔로우 취소 `DELETE /api/companies/{companyId}/follow` (FOLLOW-01.3)

Access 필요. 로그인한 회원이 팔로우를 취소한다. 없는 회사·자기 회사·팔로우 안 한 회사도 200이다 (여러 번 눌러도 같은 결과).

- 응답 200 `data` 예시: `{ "following": false, "followerCount": 2 }`. `followerCount`는 그 회사를 팔로우한 회사 수(탈퇴한 회원 제외, 같은 회사 회원 여럿은 1)다.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`.
- 확인 순서: Access 없음·만료 401 → 번호가 숫자 아님 400 → 탈퇴한 회원 401 → 삭제 → 200.

### 회사 카드 `GET /api/companies/{companyId}` (FOLLOW-01.9)

로그인 없이 볼 수 있다 (Access가 있으면 `following`을 채운다). `/api/companies/me`는 그대로 회사 프로필(Access 필요)이다.

- 응답 200 `data` 예시: `{ "companyId": 20, "companyName": "라마바설비", "industry": "설비 공사", "regionName": "부산광역시", "scale": "SME", "directProduction": true, "licenses": ["기계설비공사업", "철강구조물공사업"], "joinedAt": "2026-11-03T10:00:00+09:00", "followerCount": 2, "followingCount": 1, "following": false }`. 키는 항상 11개다.
- `industry`·`regionName`·`scale`·`directProduction`이 비어 있으면 키는 있고 값은 `null`, 면허가 없으면 `licenses`는 `[]`(회사 면허 등록 순서)다. 사업자번호·회원 이름·이메일은 주지 않는다.
- `followerCount`·`followingCount`는 회사 단위 수(탈퇴한 회원 제외, 같은 회사 회원 여럿은 1)다. `following`은 내가 이 회사를 팔로우 중인지(동료만 팔로우 중이면 `false`)이고, 비로그인·탈퇴한 회원의 남은 Access·내 회사는 `false`다.
- 오류: 만료·잘못된 Access 401 `UNAUTHORIZED`, 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`, 없는 회사·활성 회원이 없는 회사 404 `COMPANY_NOT_FOUND`.

### 회사 작성 글 `GET /api/companies/{companyId}/posts` (FOLLOW-01.10)

로그인 없이 볼 수 있다. 그 회사의 활성(ACTIVE) 회원이 쓴 글만 최신순(같은 시각이면 id 큰 것 먼저)으로 돌려준다. 탈퇴한 회원의 글은 빠진다. `sort` 같은 다른 파라미터는 무시한다.

- 요청: `page` 기본 1(1 이상), `size` 기본 20(1~100). 빈 값은 기본값. 숫자가 아니거나 범위를 벗어나거나 int를 넘으면 400 `INVALID_INPUT`. 쪽이 범위를 넘으면 200과 빈 `items`.
- 응답 `data: { items, page, size, totalCount }`. 한 줄은 `{ postId, category, title, createdAt, commentCount }` 5개 키다. `commentCount`는 지운 댓글을 뺀 수(게시판 글 목록과 같다). `createdAt`은 ISO 8601 `+09:00`.
- 오류: 만료·잘못된 Access 401 `UNAUTHORIZED`, `page`·`size`가 잘못되었거나 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`, 없는 회사·활성 회원이 없는 회사 404 `COMPANY_NOT_FOUND`.
- 확인 순서: 입력 400 → 404 (없는 회사 + `page=0`은 400).

```json
{"success": true,
 "data": {"items": [
   {"postId": 12, "category": "FREE", "title": "첫 입찰 후기",
    "createdAt": "2026-12-03T10:00:00+09:00", "commentCount": 2}],
  "page": 1, "size": 20, "totalCount": 1},
 "error": null}
```

### 회사 작성 리뷰 `GET /api/companies/{companyId}/reviews` (FOLLOW-01.11)

로그인 없이 볼 수 있다. 그 회사의 활성(ACTIVE) 회원이 쓴 기관 리뷰만 최신순(같은 시각이면 id 큰 것 먼저)으로 돌려준다. 탈퇴한 회원의 리뷰는 빠진다.

- 요청: `page` 기본 1(1 이상), `size` 기본 20(1~100). 빈 값은 기본값. 숫자가 아니거나 범위를 벗어나거나 int를 넘으면 400 `INVALID_INPUT`. 쪽이 범위를 넘으면 200과 빈 `items`.
- 응답 `data: { items, page, size, totalCount }`. 한 줄은 `{ reviewId, agencyCode, agencyName, ratingChange, ratingPayment, ratingCommunication, summaryLine, createdAt }` 8개 키다. `summaryLine`은 기관 리뷰 목록과 같은 한 줄 요약(60자 초과면 `…`). `createdAt`은 ISO 8601 `+09:00`.
- 오류: 만료·잘못된 Access 401 `UNAUTHORIZED`, `page`·`size`가 잘못되었거나 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`, 없는 회사·활성 회원이 없는 회사 404 `COMPANY_NOT_FOUND`.
- 확인 순서: 입력 400 → 404 (없는 회사 + `page=0`은 400).

```json
{"success": true,
 "data": {"items": [
   {"reviewId": 7, "agencyCode": "B552468", "agencyName": "OO시청",
    "ratingChange": 2, "ratingPayment": 3, "ratingCommunication": 4,
    "summaryLine": "설계 변경이 잦았다",
    "createdAt": "2026-12-03T10:00:00+09:00"}],
  "page": 1, "size": 20, "totalCount": 1},
 "error": null}
```

### 회사 팔로워 목록 `GET /api/companies/{companyId}/followers` (FOLLOW-01.12)

로그인 없이 볼 수 있다. 그 회사를 팔로우한 활성(ACTIVE) 회원들을 **회사 단위 한 줄**로 묶어 돌려준다. 탈퇴한 회원의 팔로우는 빠진다(그 회원의 더 이른 팔로우도 `followedAt`에 쓰지 않는다).

- 요청: `page` 기본 1(1 이상), `size` 기본 20(1~100), `sort` 기본 `recent`. 빈 값은 기본값. 쪽이 범위를 넘으면 200과 빈 `items`.
  - `recent`: `followedAt` 내림차순, 같으면 회사 번호 큰 것 먼저. `oldest`: `followedAt` 오름차순, 같으면 회사 번호 작은 것 먼저. `name`: 회사명 오름차순, 같으면 회사 번호 작은 것 먼저.
- 응답 `data: { items, page, size, totalCount }`. 한 줄은 `{ companyId, companyName, industry, regionName, following, followedAt, latestPostTitle }` 7개 키다. `latestPostTitle`은 그 회사 활성 회원이 쓴 가장 최근 글(작성 시각 내림차순, 같으면 글 id 큰 것)의 제목이고 자르지 않는다. 글이 없으면 키는 있고 값은 `null`. `followedAt`은 그 회사 활성 회원들의 팔로우 중 가장 이른 시각(ISO 8601 `+09:00`). `industry`·`regionName`이 비어 있으면 키는 있고 값은 `null`. `totalCount`는 회사 카드의 `followerCount`와 같다.
- `following`: 보는 사람이 그 줄의 회사를 개인으로 팔로우 중인지. 비로그인·탈퇴한 회원의 Access는 모두 `false`. 같은 회사 동료의 팔로우는 보지 않는다.
- 오류: 만료·잘못된 Access 401 `UNAUTHORIZED`, `page`·`size`·`sort`가 잘못되었거나 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`, 없는 회사·활성 회원이 없는 회사 404 `COMPANY_NOT_FOUND`.
- 확인 순서: 입력 400(`page`·`size`·`sort`) → 404 (없는 회사 + `sort=foo`는 400).

```json
{"success": true,
 "data": {"items": [
   {"companyId": 30, "companyName": "가전기", "industry": "전기 공사",
    "regionName": "대전광역시", "following": true,
    "followedAt": "2026-12-03T11:00:00+09:00",
    "latestPostTitle": "전기 공사 입찰 후기"}],
  "page": 1, "size": 20, "totalCount": 1},
 "error": null}
```

### 내 팔로잉 목록 `GET /api/me/following` (FOLLOW-01.13)

Access 필요. 내가 한 팔로우만(취소할 수 있는 것만) 회사 한 줄씩 돌려준다. 같은 회사 동료가 한 팔로우는 없다.

- 요청: `page` 기본 1(1 이상), `size` 기본 20(1~100), `sort` 기본 `recent`(`recent`·`oldest`·`name`). 정렬은 회사 팔로워 목록과 같고 `followedAt`은 내 팔로우 시각이다. `name`은 아래 표시 이름 기준이다.
- 응답 `data: { items, page, size, totalCount }`. 한 줄은 `{ companyId, companyName, industry, regionName, following, followedAt, latestPostTitle }`, `following`은 항상 `true`. `latestPostTitle`은 회사 팔로워 목록과 같고(없으면 `null`, 자르지 않음) 「탈퇴한 회사」 줄은 항상 `null`. `totalCount`는 내 팔로우 행 수.
- 그 회사의 활성(ACTIVE) 회원이 없으면 줄은 남고 `companyName`은 `"탈퇴한 회사"`, `industry`·`regionName`은 `null`이다. 팔로우 취소(`DELETE /api/companies/{companyId}/follow`)를 하면 다음 목록에서 사라진다.
- 회사 카드의 `followingCount`는 회사 단위(그 회사 활성 회원들이 팔로우한 서로 다른 회사 수)이고 이 목록의 `totalCount`는 내 팔로우만이라 다를 수 있다(지금은 회사당 회원 1명이라 같음).
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, `page`·`size`·`sort` 400 `INVALID_INPUT`. 확인 순서: 401 → 400.

```json
{"success": true,
 "data": {"items": [
   {"companyId": 30, "companyName": "가전기", "industry": "전기 공사",
    "regionName": "대전광역시", "following": true,
    "followedAt": "2026-12-03T10:00:00+09:00",
    "latestPostTitle": null}],
  "page": 1, "size": 20, "totalCount": 1},
 "error": null}
```

### 내 회사 팔로워 목록 `GET /api/me/followers` (FOLLOW-01.14)

Access 필요. 내 회사 번호로 「회사 팔로워 목록」(`GET /api/companies/{companyId}/followers`)을 부른 것과 같은 응답을 돌려준다. 요청(`page`·`size`·`sort`)과 응답 모양(`latestPostTitle` 포함)·`following`(보는 사람은 나)도 그대로다.

- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, `page`·`size`·`sort` 400 `INVALID_INPUT`. 확인 순서: 401 → 400.

### 내가 팔로우한 기관 목록 `GET /api/me/following-agencies` (FOLLOW-03.5)

Access 필요. 내가 팔로우한 기관만 팔로우한 최신순(같은 시각이면 나중에 한 것 먼저)으로 돌려준다. 동료가 한 팔로우는 없다.

- 요청: `page` 기본 1(1 이상), `size` 기본 20(1~100). 쪽이 범위를 넘으면 200과 빈 `items`.
- 응답 `data: { items, page, size, totalCount }`. 한 줄은 `{ agencyCode, agencyName, followedAt }` 3개 키(`followedAt`은 ISO 8601 `+09:00`). 팔로우가 없으면 200과 빈 `items`, `totalCount` 0.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, `page`·`size` 400 `INVALID_INPUT`. 확인 순서: 401 → 400.

```json
{"success": true,
 "data": {"items": [
   {"agencyCode": "A1", "agencyName": "기관1",
    "followedAt": "2026-12-03T10:00:00+09:00"}],
  "page": 1, "size": 20, "totalCount": 1},
 "error": null}
```

### 내가 쓴 글·댓글·리뷰 목록 `GET /api/members/me/posts` · `/comments` · `/reviews` (MYPAGE-02.1~02.3, D-114)

Access 필요. 로그인한 회원 본인이 쓴 것만 쓴 시각 최신순으로 준다. 같은 회사 동료가 쓴 것은 없다.

- 요청: `page` 기본 1(1 이상), `size` 기본 20(1~100). 쪽이 범위를 넘으면 200과 빈 `items`. 다른 파라미터는 없다.
- 응답 `data: { items, page, size, totalCount }`. 없으면 200과 빈 `items`, `totalCount` 0.
- `/posts` 한 줄: 「글 목록」의 `items[]`와 같다.
- `/comments` 한 줄: `{ commentId, postId, postTitle, summaryLine, createdAt, updatedAt }`. 답글도 나오고 지운 댓글은 빠진다. `summaryLine`은 「전체 리뷰 목록」과 같은 규칙(60자 한 줄)이다.
- `/reviews` 한 줄: 「전체 리뷰 목록」의 `items[]`와 같다. `mine`은 모두 `true`.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, `page`·`size` 400 `INVALID_INPUT`. 확인 순서: 401 → 400.

```json
{"success": true,
 "data": {"items": [
   {"commentId": 31, "postId": 12, "postTitle": "협상 계약 제안서 분량 질문",
    "summaryLine": "저희는 50쪽 안쪽으로 냈습니다",
    "createdAt": "2026-12-18T10:00:00+09:00", "updatedAt": "2026-12-18T10:00:00+09:00"}],
  "page": 1, "size": 20, "totalCount": 1},
 "error": null}
```

### 최근 본 공고 기록 `POST /api/members/me/recent-bids/{bidNo}` · 목록 `GET /api/members/me/recent-bids` (BID-08.1·08.2, D-115)

Access 필요. 로그인한 회원 본인이 본 공고만 다룬다(회사 단위가 아니다). 비로그인은 저장도 목록도 없다.

- 기록 `POST`: 처음 보는 공고면 줄이 생기고, 이미 본 공고면 본 시각만 바뀐다. 한 회원의 줄이 3개를 넘으면 가장 오래된 줄부터 지워 3개만 남긴다. 처음·다시 모두 200 `data: null`. 공고번호는 정리한 뒤 쓴다(공고 상세와 같음).
- 기록 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 공고번호 형식 오류 400 `INVALID_INPUT`, 없는 공고 404 `BID_NOT_FOUND`. 마감 지난 공고·취소된 공고도 기록된다.
- 목록 `GET`: 요청 파라미터 없음(쪽·정렬 없음). 응답 `data: { items, collectedAt }`. `items`는 최근 본 순서(같은 시각이면 나중에 기록한 것 먼저)로 최대 3개, 없으면 200과 빈 `items`.
- 한 줄: `{ bid, closed, canceled }`. `bid`는 「공고 카드」와 같은 칸(최신 차수 값, `watched`는 내 회사의 찜 여부)이고, `closed`·`canceled`는 「내 찜 목록」 항목과 같은 뜻이다. 본 시각은 내리지 않는다.
- `collectedAt`: 마지막 성공 수집 끝 시각(없으면 `null`). 공고 행이 없는 비정상 줄은 목록에서 빠진다.
- 목록 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`.

```json
{"success": true,
 "data": {"items": [
   {"bid": {"bidNoticeNo": "R26BK01736987", "bidNoticeOrd": "000", "title": "OO시 도로 보수 공사",
            "demandAgencyName": "OO시", "estimatedPrice": 50000000, "budgetAmount": null,
            "closeAt": "2026-12-24T18:00:00+09:00", "noticeKind": "일반공고",
            "isNegotiation": false, "watched": false},
    "closed": false, "canceled": false}],
  "collectedAt": "2026-12-21T09:00:00+09:00"},
 "error": null}
```

### 내 알림 목록 `GET /api/notifications?page=&size=&group=` (NOTI-02.1·02.7)

Access 필요. 내 알림만 최신순(같은 시각이면 id 큰 것 먼저)으로 돌려준다. 응답 `data: { items, page, size, totalCount }`.

- 요청: `page` 기본 1(1 이상), `size` 기본 20(1~100). 숫자가 아니거나 범위를 벗어나면 400 `INVALID_INPUT`. 쪽이 범위를 넘으면 200과 빈 `items`.
- `group`(02.7): `BID`(공고 알림 6종)·`COMMUNITY`(`COMMENT_NEW`·`MEMBER_JOINED`). 없으면 전체. 그 밖의 값(소문자·빈 값·여러 번·쉼표·공백 포함)은 400 `INVALID_INPUT`. `totalCount`는 거른 결과의 건수.
- 한 줄: `{ id, type, linkId, title, read, createdAt }`. `read`는 읽었으면 `true`. `createdAt`은 ISO 8601 `+09:00`. `targetKey`는 내리지 않는다.
- `type`: `PRE_SPEC_BID_OPENED`·`WATCH_DEADLINE`·`WATCH_CHANGED`·`WATCH_CANCELED`·`COMMENT_NEW`·`MATCH_NEW`·`AGENCY_NEW`(관심 기관 새 공고, BID 묶음)·`MEMBER_JOINED`(회사에 새 회원 합류, COMMUNITY 묶음, FR-USER-07.20). `MEMBER_JOINED`의 `linkId`는 새 회원 id, `title`은 새 회원 이름이고 INACTIVE면 `null`.
- `linkId`: 공고 알림 종류는 공고번호(bidNo), `COMMENT_NEW`는 글 id.
- `title`: 조회 때 붙인다. `COMMENT_NEW`는 글 제목, 나머지는 그 공고번호의 최신 차수 공고명. 대상이 없으면 `null`.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, `page`·`size` 400 `INVALID_INPUT`.

```json
{"success": true,
 "data": {"items": [
   {"id": 31, "type": "WATCH_DEADLINE", "linkId": "R26BK00000001",
    "title": "OO시 도로 보수 공사", "read": false,
    "createdAt": "2026-12-07T10:00:00+09:00"}],
  "page": 1, "size": 20, "totalCount": 1},
 "error": null}
```

### 안 읽은 수 `GET /api/notifications/unread-count` (NOTI-02.2)

Access 필요. 내 알림 중 아직 읽지 않은(`read_at`이 비어 있는) 건수. 응답 `data: { unreadCount, commentUnreadCount }`.

- `commentUnreadCount`: 안 읽은 「새 댓글」(`COMMENT_NEW`) 알림 수 (FR-BID-01.22).
- 같은 회사의 다른 회원 알림은 세지 않는다. 캐시 없이 호출마다 센다. 0건이면 0.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`.

```json
{"success": true, "data": {"unreadCount": 3, "commentUnreadCount": 1}, "error": null}
```

### 한 건 읽음 `PATCH /api/notifications/{id}/read` (NOTI-02.3)

Access 필요. 내 알림 한 건을 읽음으로 바꾼다. 요청 본문은 없다. 응답 200 `data: null`.

- 안 읽은 알림이면 `read_at`을 지금 시각(KST)으로 저장한다. 이미 읽은 알림이면 처음 시각을 그대로 두고 200이다 (여러 번 눌러도 같은 결과).
- 없는 번호(`0`·`-1` 포함)와 같은 회사 다른 회원의 알림은 모두 404 `NOTIFICATION_NOT_FOUND` 「알림을 찾을 수 없어요」다. 남의 알림이라고 403으로 알리지 않는다 (알림 존재 여부를 숨김). 남의 알림은 읽음 처리되지 않는다.
- 오류: 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`, Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 없는·남의 알림 404 `NOTIFICATION_NOT_FOUND`.

```json
{"success": true, "data": null, "error": null}
```

### 모두 읽음 `PATCH /api/notifications/read-all` (NOTI-02.4)

Access 필요. 내 안 읽은 알림을 모두 읽음으로 바꾼다. 요청 본문은 없다.

- 응답 200 `data: { "updatedCount": 3 }`. 이번에 바뀐 건수다. 안 읽은 알림이 없으면 0이다.
- 안 읽은 알림의 `read_at`을 지금 시각(KST)으로 저장한다. 이미 읽은 알림은 처음 시각을 그대로 둔다. 같은 회사 다른 회원의 알림은 바뀌지 않는다.
- `/read-all`은 `{id}` 자리로 해석되지 않는다 (한 건 읽음과 다른 경로).
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`.

```json
{"success": true, "data": {"updatedCount": 3}, "error": null}
```

### 알림 설정 보기 `GET /api/notifications/settings` (NOTI-04.3)

Access 필요. 내가 받는 알림 종류 8개와 켜짐 여부. 요청 본문은 없다. 응답 200 `data: { items: [{ type, enabled }] }`.

- `items`는 항상 8개이고 순서가 고정이다: `PRE_SPEC_BID_OPENED`, `WATCH_DEADLINE`, `WATCH_CHANGED`, `WATCH_CANCELED`, `COMMENT_NEW`, `MATCH_NEW`, `AGENCY_NEW`(관심 기관 새 공고, BID 묶음), `MEMBER_JOINED`(회사 합류, COMMUNITY 묶음, FR-USER-07.20).
- 끈 종류만 `enabled: false`, 나머지는 `true`다. 끈 것이 없으면 모두 `true`다. 다른 회원이 끈 것은 영향이 없다.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`.

```json
{"success": true,
 "data": {"items": [
   {"type": "PRE_SPEC_BID_OPENED", "enabled": true},
   {"type": "WATCH_DEADLINE", "enabled": true},
   {"type": "WATCH_CHANGED", "enabled": true},
   {"type": "WATCH_CANCELED", "enabled": true},
   {"type": "COMMENT_NEW", "enabled": true},
   {"type": "MATCH_NEW", "enabled": false},
   {"type": "AGENCY_NEW", "enabled": true},
   {"type": "MEMBER_JOINED", "enabled": true}]},
 "error": null}
```

### 알림 종류 켜기·끄기 `PUT /api/notifications/settings/{type}` (NOTI-04.4)

Access 필요. 알림 종류 하나를 켜거나 끈다. 요청 `{ "enabled": false }`. `enabled`는 JSON `true`·`false`만 받는다(문자열 `"false"`·숫자·`null`·빈 값은 400). 응답 200 `data: { "type", "enabled" }`.

- `{type}`은 8개 이름과 정확히 같아야 한다(대소문자·공백 구분). 아니면 400.
- 끄면 끈 행을 저장하고(이미 꺼져 있어도 200, 행은 1개), 켜면 끈 행을 지운다(끈 적 없어도 200).
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 주소 종류·본문이 틀림 400 `INVALID_INPUT`(본문 없음·깨진 JSON 포함, 둘 다 틀려도 400 하나).
- 확인 순서: 401 → 주소 400 → 본문 400.

```json
{"success": true, "data": {"type": "WATCH_CHANGED", "enabled": false}, "error": null}
```

### AI 질문 접수 `POST /api/ai/questions` (AI-01.7)

Access 필요. 공고나 사전규격에 대한 질문을 접수한다. 답은 바로 오지 않고, 접수 뒤 결과 조회로 받는다.

- 요청: `{ "targetType": "BID", "targetNo": "R26BK001", "question": "참가 자격이 어떻게 되나요?" }`. `targetType`은 `BID`·`PRE_SPEC` 두 값만(대소문자 그대로). `targetNo`는 받은 그대로 1~40자(공백도 그대로). `question`은 앞뒤 공백을 빼고 저장하며 뺀 뒤 1~500자(코드포인트).
- 응답 202 `data`: `{ "questionId": 12, "status": "PENDING" }`.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 입력이 틀림 400 `INVALID_INPUT`(「질문은 1~500자로 써 주세요」·「대상 종류가 올바르지 않아요」·「대상 번호가 올바르지 않아요」), 없는 공고 404 `BID_NOT_FOUND`, 없는 사전규격 404 `PRE_SPEC_NOT_FOUND`(번호는 대소문자까지 그대로 비교), 답을 기다리는 질문이 있음 429 `AI_QUESTION_IN_PROGRESS` 「답을 기다리는 질문이 있어요. 답이 나온 뒤 다시 물어봐 주세요」(`error.details.questionId`에 기다리는 질문 번호).
- 접수 5분이 지나면 기다리던 질문은 `FAILED` `AI_TIMEOUT`으로 풀려 다시 물을 수 있다 (FR-AI-01.20).
- 확인 순서: 401 → 400 → 404 → 429. 같은 회원이 동시에 보내도 행은 하나이고 나머지는 429다.
- 폴링: 202를 받으면 `GET /api/ai/questions/{questionId}`를 **2초마다** 불러 `status`가 `DONE`이나 `FAILED`가 될 때까지 기다린다.

### AI 질문 결과 조회 `GET /api/ai/questions/{questionId}` (AI-01.9)

Access 필요 (FR-AI-01.9).

- 응답 200 `data`: `{ "questionId", "targetType", "targetNo", "question", "status", "answer", "citations", "notice", "docNotice", "canceled", "errorCode", "errorMessage", "collectedAt", "createdAt", "answeredAt" }`. 시각은 ISO 8601 `+09:00`.
- `status`가 `DONE`이 아니면 `answer`·`citations`·`notice`·`docNotice`·`canceled`·`collectedAt`·`answeredAt`은 `null`이다. `FAILED`면 `errorCode`와 화면에 보일 `errorMessage`가 있다.
- `canceled`는 공고(`BID`)일 때만 `true`/`false`, 사전규격이면 `null`이다.
- 오류: Access 없음·만료·탈퇴한 회원 401 `UNAUTHORIZED`, 남의 질문·없는 번호(`0`·`-1` 포함)·접수 뒤 168시간 이상 지난 질문 404 `AI_QUESTION_NOT_FOUND`(행이 남아 있어도 시간으로 판정), 번호가 숫자가 아니거나 Long을 넘음 400 `INVALID_INPUT`.
- `items`(FR-BID-06.8): `task=QUALIFICATION`이고 `DONE`이면 요건 배열 `[{ name, requirement, companyValue, status, citations }]`(`citations`는 근거 번호 배열), 그 밖에는 `null`이다. 이때 `answer`·`sections`는 `null`이고 `citations`·`notice`·`docNotice`는 다른 task와 같은 모양이다.
- 폴링은 2초마다 한다 (접수 절).

## 할 일

- [x] 1차 행마다 요청·응답 필드 채우기 (화면 설계서와 함께). 회사·조건·맞춤·공고 카드는 「1차 응답 필드」에 채움 (D-28). 찜·보드는 「찜·보드」에 채움 (예진, D-37). 인증은 「로그인·재발급·로그아웃」에 채움 (USER-02). 남은 것: 회원·검색 (홈은 D-51, 상세는 FR-BID-03.4)
  - → 구현 뒤 본문 절·Swagger(`/swagger-ui.html`)로 대체 (2026-12-21)
- [x] 공고 상세(`GET /api/bids/{bidNo}`) 응답에 로그인했으면 찜 여부·메모 포함 (선택 인증, PR #32 리뷰). 목록은 공고 카드 `watched`로 해결 → `watched`·`memo` 두 필드 (「찜·보드」, D-37)
- [x] 관심 분류(중분류)·면허 코드 선택지를 어디서 줄지 (목록 API 또는 고정 목록, D-28)
  - → 관심 분류(중분류)는 D-61: `GET /api/bids/categories` (FR-BID-02.18). 면허 코드는 D-68: `GET /api/licenses` (FR-USER-03.6).
- [x] 에러 코드 목록 (예: `BID_NOT_FOUND`, `UNAUTHORIZED`). 상세가 쓰는 것: `BID_NOT_FOUND`(404)·`INVALID_INPUT`(400) (FR-BID-03, D-54). 찜·보드가 쓰는 것: `PRE_SPEC_NOT_FOUND`·`WATCH_NOT_FOUND`·`WATCH_GAVE_UP` (D-37). 인증이 쓰는 것: `INVALID_CREDENTIALS`·`UNAUTHORIZED` (USER-02). 가입이 쓰는 것: `EMAIL_ALREADY_EXISTS`(409)·`INVALID_INPUT`(400) (USER-01). 내 정보·탈퇴가 쓰는 것: `INVALID_CURRENT_PASSWORD`(400)·`INVALID_INPUT`(400)·`UNAUTHORIZED`(401) (USER-05, D-62). 새 비밀번호 저장이 쓰는 것: `INVALID_RESET_TOKEN`(400)·`INVALID_INPUT`(400) (USER-08.5). 재설정 요청이 쓰는 것: `EMAIL_NOT_REGISTERED`(404)·`INVALID_INPUT`(400) (USER-08.3)·`TOO_MANY_REQUESTS`(429)·`MAIL_SEND_FAILED`(503) (USER-08.4). 회사 조건·프로필이 쓰는 것: `FORBIDDEN`(403)·`INVALID_INPUT`(400)·`UNAUTHORIZED`(401) (USER-03·04). 글 보기가 쓰는 것: `POST_NOT_FOUND`(404)·`INVALID_INPUT`(400)·`UNAUTHORIZED`(401) (BOARD-01.1). 글 쓰기가 쓰는 것: `INVALID_INPUT`(400)·`UNAUTHORIZED`(401) (BOARD-01.2)·`BID_NOT_FOUND`(404) (BOARD-03.1). 글 고치기가 쓰는 것: `INVALID_INPUT`(400)·`UNAUTHORIZED`(401)·`FORBIDDEN`(403)·`POST_NOT_FOUND`(404) (BOARD-01.3). 글 지우기가 쓰는 것: `INVALID_INPUT`(400)·`UNAUTHORIZED`(401)·`FORBIDDEN`(403)·`POST_NOT_FOUND`(404) (BOARD-01.4). 회사 팔로우가 쓰는 것: `CANNOT_FOLLOW_OWN_COMPANY`(400)·`COMPANY_NOT_FOUND`(404)·`INVALID_INPUT`(400)·`UNAUTHORIZED`(401) (FOLLOW-01.2). 기관 상세가 쓰는 것: `AGENCY_NOT_FOUND`(404)·`UNAUTHORIZED`(401) (REVIEW-01.2). 리뷰 쓰기가 쓰는 것: `INVALID_INPUT`(400)·`UNAUTHORIZED`(401)·`AGENCY_NOT_FOUND`(404)·`REVIEW_ALREADY_EXISTS`(409, `details.reviewId`) (REVIEW-02.1). 리뷰 목록이 쓰는 것: `INVALID_INPUT`(400)·`UNAUTHORIZED`(401)·`AGENCY_NOT_FOUND`(404) (REVIEW-02.2). 리뷰 고치기가 쓰는 것: `INVALID_INPUT`(400)·`UNAUTHORIZED`(401)·`FORBIDDEN`(403)·`REVIEW_NOT_FOUND`(404) (REVIEW-02.3). 리뷰 지우기가 쓰는 것: `INVALID_INPUT`(400)·`UNAUTHORIZED`(401)·`FORBIDDEN`(403)·`REVIEW_NOT_FOUND`(404) (REVIEW-02.4). 리뷰 요약이 쓰는 것: `UNAUTHORIZED`(401)·`AGENCY_NOT_FOUND`(404) (REVIEW-03.1). 알림 읽음이 쓰는 것: `INVALID_INPUT`(400)·`UNAUTHORIZED`(401)·`NOTIFICATION_NOT_FOUND`(404) (NOTI-02.3)
  - → 구현 뒤 본문 절·Swagger(`/swagger-ui.html`)로 대체 (2026-12-21)
- [x] `agencyCode`가 API에 있는지 확인 (없으면 내부 id) — 5회차 DDL의 "(확인 필요)"
  - → 있다 (`dminsttCd`, 샘플 100건 모두 값이 있음). 기관 주소는 `/api/agencies/{agencyCode}` (D-88 1번, REVIEW-01.2)
- [x] 목록 응답 모양 → D-24 1번 (안: `data: { items, page, size, totalCount }`, 예진 제안) — 검색·맞춤·찜·게시판·알림 목록이 같은 페이지 컴포넌트를 쓴다
- [x] 수집 기준 시각 필드 이름 → D-24 2번 (안: `collectedAt`, 예진 제안) — 공공데이터 화면의 "○시 기준" (NFR-04)
- [x] Refresh 쿠키 Path → D-24 3번 (안: `/api/auth`, 예진 제안) — `/api/auth/refresh`로 좁히면 로그아웃 요청에 쿠키가 안 가서 토큰을 못 지운다 (`CLAUDE.md` 백·프론트 약속)
- [x] `{bidNo}` 경로 → D-24 4번 (안: 공고번호만 받고 응답은 최신 차수, 예진 제안) — 03-ERD "현재 공고 = MAX(차수)", 화면 주소 `/bids/:bidNo`
