# 세부 요구사항: ADMIN (관리자)

상위 FR은 `docs/features.md`가 원본이다. 여기에는 `/req`로 정한 세부 요구사항·수용 기준만 둔다. 진행 상태는 GitHub 이슈.

## FR-ADMIN-01 수집 이력 화면 (#525)

상위: `features.md` 5장 (Should, 백·프론트, 필수 7). `/req` 2026-12-03 방지은. 범위: **관리자만 공고·사전규격 수집의 회차별 결과(구간·신규·변경·실패 건수·소요 시간·오류)를 최신순으로 본다.** 이력은 FR-DATA-05가 `collect_log`에 이미 쌓고 있고, 여기서는 읽기만 한다. 지금은 백엔드만 쪼갰다. 화면은 프론트 담당(김예진)이 따로 `/req`한다 (D-77).

| ID | 세부 요구사항 | 담당 | 의존 | 크기 | 이슈 |
|---|---|---|---|---|---|
| FR-ADMIN-01.1 | 관리자 구분: `member`에 관리자 칸, 로그인·재발급·내 정보 응답에 `admin` | 백 | - | M | #526 |
| FR-ADMIN-01.2 | 수집 이력 꺼내기 (서비스·매퍼): 최신순·쪽 나눔·종류/상태 거르기·소요 시간·오류 앞 200자 | 백 | - | M | #527 |
| FR-ADMIN-01.3 | `GET /api/admin/collect-logs`: 관리자 검사·잘못된 값 400·응답 계약 | 백 | 01.1 · 01.2 | M | #528 |

구현 순서: 01.1 → 01.2 → 01.3. 01.3이 있어야 쓸 수 있다.

### 정한 것 (2026-12-03, 방지은)
1. 관리자는 `member.admin` 칸으로 구분한다. 회사 안 역할(`role` OWNER·MEMBER)과 별개다. 지정·해제는 DB에서 SQL로 하고 화면·API는 만들지 않는다 (D-77).
2. 관리자 여부는 관리자 API를 부를 때마다 DB에서 읽는다. 토큰에는 담지 않는다. 그래서 해제하면 다음 요청부터 막힌다 (D-77).
3. 응답의 `admin`은 화면이 관리자 메뉴를 보일지 정하는 데만 쓴다. 막는 것은 서버의 403이다.
4. 목록은 최신순 20줄씩(`size` 기본 20, 1~100, 다른 목록과 같음), 거르기는 종류·상태 두 개만.
5. 오류 내용은 앞 200자만 준다. 전체(최대 1,000자)는 DB에서 본다.
6. 소요 시간은 칼럼을 더하지 않고 `finished_at − started_at`(초)으로 계산한다 (DATA.md FR-DATA-05 정한 것 9번).
7. 인덱스는 더하지 않는다. 하루 24행 안팎이라 1년에 9천 행쯤이다.
8. 더미 데이터에 관리자 회원을 넣지 않는다. 더미 비밀번호가 공개 레포에 있어서, 배포 서버에 더미를 넣으면 누구나 관리자가 된다. 로컬에서는 기존 더미 회원을 SQL로 관리자로 바꿔 쓴다.
9. 응답에 `collectedAt`은 넣지 않는다. 공고 내용이 아니라 수집 기록이고 행마다 시각이 있다.

### FR-ADMIN-01.1 관리자 구분
- 1. `member`에 `admin BOOLEAN NOT NULL DEFAULT FALSE` 칸이 있다. `role`의 값과 CHECK는 그대로다.
- 2. 가입한 회원은 `admin`이 false이고, 가입 직후 로그인 응답의 `member.admin`도 false다. 가입 요청에 `admin: true`를 넣어 보내도 false다.
- 3. DB에서 `admin`을 TRUE로 바꾼 회원은 로그인·재발급·`GET /api/members/me` 응답의 회원 정보에 `admin: true`가 나온다. 다시 FALSE로 바꾸면 다음 응답부터 false다.
- 4. 이름 수정 응답에도 지금 값이 나오고, 이름 수정 요청에 `admin`을 넣어 보내도 DB 값은 그대로다.
- 5. 응답의 다른 필드(`id`·`name`·`email`·`role`·`companyId`·`companyName`)와 토큰 내용은 그대로다.
- 기존 테스트: 회원 정보 응답에 칸이 늘어, 생성자를 직접 쓰는 테스트(`MemberUpdateNameRaceTest`)는 인자 하나만 더한다. 내 정보 응답의 칸이 정확히 6개인지 보는 `MemberMeTest`는 `admin`을 더해 7개로 고친다 (12/03 `/tdd`). 요구사항 변경이라 Red 커밋에서 고치고 다른 확인 값은 그대로 둔다.
- 함께 고침: 07 명세(가입·로그인·재발급·내 정보·이름 수정 응답), `03-ERD`(member), `docs/runbook/로컬-실행-초기-적재.md`(이미 만든 MySQL에 칸을 더하는 `ALTER TABLE`, 관리자 지정 `UPDATE`. 이미 만든 배포 DB도 새 앱을 띄우기 전에 `ALTER TABLE`을 먼저 돌린다).

### FR-ADMIN-01.2 수집 이력 꺼내기 (서비스·매퍼)
- 1. `started_at` 내림차순, 같으면 `id` 내림차순.
- 2. 쪽 나눔: `items`·`page`·`size`·`totalCount`. 21건이면 1쪽 20건, 2쪽 1건이고 겹치거나 빠지는 행이 없다. 마지막 쪽을 넘으면 `items: []`이고 `totalCount`는 그대로다 (`page`가 int 최댓값이어도 같다). 0건이면 `items: []`, `totalCount: 0`.
- 3. 거르기: 종류(BID·PRE_SPEC·BID_LIMIT)와 상태(RUNNING·SUCCESS·FAILED). 없으면 전체, 둘 다 있으면 둘 다 맞는 것만. `totalCount`도 거른 뒤의 수다.
- 4. 한 행: `id`, `jobType`, `status`, `rangeStart`, `rangeEnd`, `insertedCount`, `updatedCount`, `failedCount`, `retryCount`, `errorCode`, `errorMessage`, `startedAt`, `finishedAt`, `durationSeconds`. 저장된 값 그대로다 (5·6번만 예외).
- 5. `durationSeconds`는 `finishedAt − startedAt`(초). 시작과 끝이 같으면 0, 자정을 넘겨도 맞다. `finishedAt`이 없으면(RUNNING) `finishedAt`·`durationSeconds` 모두 null.
- 6. `errorMessage`는 앞 200자만. 200자까지는 그대로, 201자부터 200자로 자르고 줄임표는 붙이지 않는다. 글자 수는 Java `length()` 기준이고(이모지는 2로 센다), 200번째에서 이모지가 잘리면 그 이모지를 통째로 빼 199자를 준다 (DATA-05.1의 1,000자와 같은 방식). 없으면 null. DB에 저장된 값은 바뀌지 않는다.

### FR-ADMIN-01.3 관리자 전용 조회 API
- 1. 관리자가 `GET /api/admin/collect-logs`를 부르면 200과 01.2의 응답이 온다. 시각은 ISO 8601 + `+09:00`.
  ```json
  {"success":true,"data":{"items":[{"id":42,"jobType":"BID","status":"FAILED","rangeStart":"2026-12-03T10:00:00+09:00","rangeEnd":"2026-12-03T12:00:00+09:00","insertedCount":0,"updatedCount":0,"failedCount":0,"retryCount":0,"errorCode":"22","errorMessage":"(예시) 한도 초과","startedAt":"2026-12-03T12:00:03+09:00","finishedAt":"2026-12-03T12:00:05+09:00","durationSeconds":2}],"page":1,"size":20,"totalCount":1},"error":null}
  ```
- 2. Access 토큰이 없거나 잘못되면 401 `UNAUTHORIZED`.
- 3. 로그인했지만 관리자가 아니면 403 `FORBIDDEN`. 대표(OWNER)여도 같다.
- 4. 관리자였다가 DB에서 해제된 회원은 같은 토큰으로 다시 불러도 403. 탈퇴한 회원의 남은 토큰은 401 `UNAUTHORIZED`.
- 5. 쿼리 `page`(기본 1)·`size`(기본 20)·`jobType`·`status`. 생략하거나 빈 값이면 기본값·전체.
- 6. `page` < 1, `size`가 1~100 밖, 숫자가 아님, `jobType`·`status`가 정해진 값이 아님(소문자 `bid`, 앞뒤 공백이 있는 값 포함) → 400 `INVALID_INPUT`. 순서는 토큰 없음·잘못됨 401 → 탈퇴 401 → 관리자 아님 403 → 잘못된 값 400이다. 관리자가 아니면 값이 틀려도 403이다 (회사 프로필·조건 PUT과 같은 순서). 다만 `page`·`size`가 숫자가 아니면 누구든 400이다.
- 7. 200 말고는 이력 내용이 응답에 들어가지 않는다.
- 함께 고침: Swagger 설명·예시, 07 명세의 수집 이력 행과 응답 필드.

### 범위 밖
- 화면 `/admin/collect-logs`·관리자 메뉴·실패 회차 색 → 프론트 `/req`
- 관리자 지정·해제 화면과 API · 수동 재수집(FR-ADMIN-02) · 글·리뷰 숨김(FR-ADMIN-03)
- 이력 삭제·보존 기간 · 날짜·글자로 찾기 · 정렬 바꾸기 · 실패 알림
- 와이어프레임 13의 요약 카드(오늘 회차·성공·실패·신규 공고) · 「마지막 성공」 시각 · 기간 거르기: 이 응답으로는 만들 수 없다. 그림에서 뺄지 API를 더할지 화면 `/req`에서 정한다 (#529 리뷰)

### 확인 필요
- 한도 초과(22) 때 실제 오류 글이 어떤 모양인지 (`docs/backlog.md` 2026-11-28 FR-DATA-01.2 줄). 위 예시의 오류 글은 지어낸 값이다.
