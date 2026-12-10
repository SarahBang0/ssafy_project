# 범위 밖 발견 목록 (backlog)

작업 중에 발견했지만 **지금 작업(현재 브랜치의 ID) 범위가 아니라서 손대지 않은 것**을 적는다. CLAUDE.md 「작업 범위 규칙」 2번.

- Claude와 사람 모두 여기에 **한 줄씩 추가만** 한다. 지금 작업 중에 이 목록의 일을 처리하지 않는다.
- 팀이 주기적으로 보고 처리 결과를 새 줄로 남긴다: 새 FR로 올림(`docs/features.md`) · 버그 이슈로 올림(`/fix`) · 버림.
- **D-43 머지 뒤부터는 맨 아래 사람별 절(「김예진」·「방지은」) 중 내 절의 표 맨 아래에만 쓴다** (D-43). 절이 다르면 두 사람 PR이 동시에 열려도 충돌하지 않는다.
  GitHub는 `.gitattributes`의 `merge=union`을 무시해서, 표 하나의 맨 끝에 같이 쓰면 충돌한다 (`docs/log/troubleshooting.md` 11/24).
- **기존 줄은 고치지 말고 새 줄만 추가**한다. 처리 결과도 새 줄로, **처리한 사람의 절**에 쓴다 (예: 「(처리) 지은 11/25 "…" → …」).
- 내 절은 git 사용자 이름으로 정한다: `.claude/people/<GitHub ID>.md` 첫 줄 이름 목록(D-17)에서 GitHub ID를 찾고, `yejinina` → 「김예진」, `SarahBang0` → 「방지은」. 못 찾으면 쓰기 전에 묻는다.

## D-43 전까지 (함께 쓴 표)

| 날짜 | 발견한 작업 ID | 내용 | 종류 (버그/개선/기능/설계) | 처리 |
|---|---|---|---|---|
| 2026-11-24 | chore/harness-stage2 | 노션 원본 워크스페이스·Claude 연결 결정 (예진은 게스트라 옛 워크스페이스 연결 불가, 새 워크스페이스는 11/27 14:51부터 블록 생성 불가). 정해지면 레포 노션 링크·`requirements-analyst` 도구 목록·README 노션 안내를 맞춘다 (PR #4 리뷰 1번) | 설계 | |
| 2026-11-24 | chore/harness-stage2 | `frontend/CLAUDE.md` "360px 폭 가로 스크롤 없음" 규칙을 1차부터 지킬지 회의에서 결정 (PR #4 리뷰 7번) | 설계 | |
| 2026-11-24 | chore/skills-now-decide-doctor | `/doctor`의 노션 해결 안내(claude.ai 커넥터)가 게스트(예진)에게 통하지 않음. 노션 원본 결정 후 맞춘다 (PR #5 리뷰 2번) | 개선 | |
| 2026-11-24 | - (chore/features-doc) | `docs/features.md`의 `OPS-01·02`(배포·통합 테스트) 영역 코드 `OPS`가 `docs/conventions.md` 영역 코드 목록에 없다 (노션 v2에서 옮겨 온 ID) | 설계 | |
| 2026-11-24 | - (chore/decisions-d08) | 노션 → 레포 docs 이전 PR: 하네스의 노션 참조(`CLAUDE.md` 노션 표, `/req`·`/now`·`/decide`·`/doctor`, `requirements-analyst`, 이슈 템플릿)를 `docs/features.md`·`decisions.md`로 바꾸고, 노션에만 있는 유효 문서(지침·컨텍스트, 기획서 v4, 일정, API 확인 기록)를 옮긴다. 같이: `CLAUDE.md`에 "Claude는 PR·develop·main 머지를 하지 않는다", `conventions.md`에 "backlog·log 충돌은 로컬에서 develop을 머지하면 union으로 풀린다" (PR #7 리뷰 4번) | 설계 | |
| 2026-11-24 | chore/claude-md-notion-cleanup | (처리) 위 "노션 → 레포 docs 이전 PR" 중 하네스의 노션 참조 정리 완료. 노션에만 있는 문서(지침·기획서 v4·일정·API 확인 기록) 옮기기와 머지 규칙 2줄은 남음 | 설계 | 일부 처리 |
| 2026-11-24 | chore/claude-md-notion-cleanup | `CLAUDE.md` "JWT 필수 여부 확인 대기"와 `backend/CLAUDE.md`·`features.md` FR-USER-02(JWT로 확정)가 어긋남. 강사님 확인 항목인지 정할 것 | 설계 | |
| 2026-11-24 | chore/claude-md-notion-cleanup | (처리) 노션 유효 문서 옮기기: API 확인 기록 → `docs/api-notes.md`, 지침·컨텍스트 → `docs/project-guide.md` (D-12). 기획서는 `features.md`가 대신. 설계·API 명세는 위치 결정 대기 | 설계 | 처리 |
| 2026-11-24 | chore/claude-md-notion-cleanup | (처리) "JWT 필수 여부 확인 대기" 문구 삭제. JWT는 FR-USER-02로 확정 (지은 결정) | 설계 | 처리 |
| 2026-11-24 | chore/claude-md-notion-cleanup | (처리) "노션 원본 워크스페이스·Claude 연결 결정" → 노션을 쓰지 않고 레포 md로 옮김 (D-01, D-12) | 설계 | 처리 |
| 2026-11-24 | chore/claude-md-notion-cleanup | (처리) "`/doctor`의 노션 해결 안내" → `/doctor`에서 노션 점검 삭제 | 개선 | 처리 |
| 2026-11-24 | chore/claude-md-notion-cleanup | (처리) JWT 결정을 `decisions.md` D-13으로 기록 (PR #9 리뷰 5번) | 설계 | 처리 |
| 2026-11-24 | chore/claude-md-notion-cleanup | (처리) "360px 규칙을 1차부터 지킬지" → 반응형으로 결정 (D-14) | 설계 | 처리 |
| 2026-11-24 | chore/claude-md-notion-cleanup | **결정 대기**: Orca로 Claude·Codex를 함께 쓸지 (대안: 단계적 전환[AGENTS.md 원본·push 차단 git 훅·Codex는 구현만] / 한 번에 전부 / 1차 뒤 검토). 지은이 "정해야 하는 일로 남겨 둠" | 설계 | |
| 2026-11-25 | chore/daily-log | **결정 대기**: backlog에서 처리된 줄을 어떻게 알아볼지. 지금은 `(처리) "…"` 줄만 붙고 원래 줄 `처리` 칸은 비어 `/now`·`/decide`가 끝난 항목도 대기로 보여 준다 (대안: `(처리)` 줄과 짝 맞추기[추천, 추가만 유지] / 원래 줄 칸만 고치기 허용[충돌] / 처리된 줄을 가끔 `docs/log/`로 옮기는 정리 PR) | 설계 | |
| 2026-11-25 | chore/daily-log | 머지 규칙 PR에 같이: 두 PR이 같은 결정 번호(D-xx)를 쓰면 먼저 머지된 쪽이 번호를 갖고 나중 PR이 다음 번호로 바꾼다 (11/24 D-11 겹침) | 개선 | |
| 2026-11-25 | chore/daily-log | `/pr` 7단계 빠진 날 찾기(`git log --all --author=<git user.name>`)가 클라우드 세션 커밋(작성자 `Claude`, UTC)을 못 찾는다. "내가 올린 PR이 있는 날"(`gh pr list --author @me --state all --json createdAt` → KST 날짜)로 바꾼다 (PR #8 리뷰) | 개선 | |
| 2026-11-25 | chore/daily-log | 사람별 설정 파일 `.claude/people/<GitHub ID>.md` + 세션 시작 훅이 자기 파일만 넣어 줌 (답변 형식 같은 개인 취향, 예진 담당) | 기능 | |
| 2026-11-25 | chore/decisions-split | (처리) "결정 번호(D-xx)가 겹치면 먼저 머지된 쪽이 번호를 갖는다" → `docs/decisions/README.md` 규칙에 넣음 (D-16) | 개선 | 처리 |
| 2026-11-25 | chore/daily-log | 머지 규칙 PR에 같이: D-15 "대가" — `status.md`에 두던 자유 메모(함정·다른 PC에서 이어 가는 법)를 `troubleshooting.md`·`conventions.md`·README로 옮긴다. 다른 PC에서 이어 가기는 `git fetch` → `/now` 한 줄로 안내 (PR #10 리뷰 2번) | 개선 | |
| 2026-11-25 | chore/decisions-split | **하네스 동결** (방지은): #10·#11 머지 뒤 하네스·문서 PR은 멈추고 1차 준비(빌드 도구 → 셋업 → `/sample-api` → `/req FR-DATA-01`)로 간다. 새 규칙은 여기에 한 줄만 적고, 첫 FR을 `/req` → `/pr`까지 돌린 뒤 막힌 단계를 근거로 줄인다 | 설계 | |
| 2026-11-25 | chore/decisions-split | 첫 `/req` 때: 세부 요구사항을 한 파일 대신 영역별 파일 `docs/requirements/<영역>.md`(예: `DATA.md`)로 만든다. `/req`·`/tdd`·`/ui`·reviewer·`CLAUDE.md` 문서 지도의 `docs/requirements.md` 경로를 함께 바꾼다. `features.md`는 전체 표라 한 파일 유지 (방지은) | 설계 | |
| 2026-11-25 | chore/personal-settings | (처리) 사람별 설정 파일 + 세션 시작 훅 → `.claude/people/` + `.claude/hooks/personal.sh` (D-17). PC마다 다른 git 이름은 파일 첫 줄 이름 목록으로 맞춘다. 지은 파일은 지은이 만든다 | 기능 | 처리 |
| 2026-11-25 | chore/frontend-setup | 백·프론트 셋업(#13·프론트 PR) 머지 뒤: CI(GitHub Actions)로 PR마다 백 `./gradlew test spotlessCheck` + 프론트 `npm test`·`npm run build`·린트 확인. 루트 `.editorconfig`도 같이 (루트 `CLAUDE.md` 「코드 규칙」 "셋업 때 추가"). 프론트 `npm run lint`는 자동 수정이라 CI용 검사 명령이 따로 필요 | 기능 | |
| 2026-11-25 | chore/frontend-setup | 루트 `CLAUDE.md` 「아직 정해지지 않은 것」의 "테스트 경로·실행 명령(backend·frontend)" 줄을 두 셋업 머지 뒤 정리 (#13도 같은 줄을 고쳐서 이 PR에서는 건드리지 않음) | 개선 | |
| 2026-11-25 | chore/ci | (처리) CI + 루트 `.editorconfig` → `.github/workflows/ci.yml`, 프론트 검사 전용 `npm run check` (#16) | 기능 | 처리 |
| 2026-11-25 | chore/ci | (처리) 루트 `CLAUDE.md` 「아직 정해지지 않은 것」 테스트 명령 줄 정리 → 셋업 끝남, 자동 훅만 남김 (#16) | 개선 | 처리 |
| 2026-11-25 | chore/ci | CI가 ❌이면 머지 버튼을 막는 브랜치 보호(필수 검사)는 레포 관리자(지은)만 켤 수 있다. CI가 몇 번 안정적으로 돈 뒤 켤지 정한다 | 설계 | |
| 2026-11-25 | chore/ci | 위 브랜치 보호 줄 보충: 11/24 결정 "GitHub 보호 규칙은 쓰지 않는다"(`conventions.md` 3장)와 부딪히므로, 켜려면 새 D-xx로 바꾼다 (PR #21 리뷰 5번) | 설계 | |
| 2026-11-25 | chore/api-samples | 루트 `CLAUDE.md`·`/sample-api` 안내는 "`.env`에 Decoding 키"인데, "일반 인증키" 하나만 보이는 계정도 있다 (`api-notes.md` 6장). 문구를 "Decoding 키 (하나만 보이면 그 일반 인증키)"로 맞출지 (PR #20 리뷰) | 개선 | |
| 2026-11-25 | chore/screen-list | 배포(OPS-01): 프론트 라우터가 history 모드(`createWebHistory`)라 `/bids/123` 같은 주소에서 새로고침하면 서버가 `index.html`을 돌려줘야 한다 (안 하면 404). 배포 서버 설정에 넣을 것 | 설계 | |
| 2026-11-26 | chore/schema-sql | `member.email`이 UK라 탈퇴(INACTIVE)한 이메일로 다시 가입할 수 없다. 허용할지는 FR-USER-01·05 `/req` | 설계 | |
| 2026-11-26 | chore/schema-sql | `schema.sql`이 H2(테스트)에서 도는지 이 PC에서 확인 못 함 (JDK 17 없음). PR CI로 확인하고, 실패하면 H2 MySQL 모드 문법 차이를 고친다 | 개선 | |
| 2026-11-26 | chore/schema-sql | 공고 목록·검색에서 `bid_no`별 MAX(`bid_ord`)로 최신 차수를 거르는 쿼리를 단순하게 할지 (`bid.latest_notice_id` 또는 `bid_notice.is_latest`, PR #37 예진 제안). 5회차 결정("현재 차수 칼럼은 두지 않는다")·FK 순환 금지와 부딪혀 DATA-02 `/req` 때 실제 쿼리를 보고 정한다 | 설계 | |
| 2026-11-26 | chore/dummy-data | (처리) 위 "`schema.sql`이 H2에서 도는지 확인 못 함" → PR #37 CI 백엔드 테스트(`BidAlarmApplicationTests`가 H2에 schema.sql 실행) 통과로 확인 | 개선 | 처리 |
| 2026-11-26 | chore/pr-decision-recheck | `.claude/hooks/guard-push.sh`가 명령 안 `cd`·`git -C`가 아니라 세션 작업 폴더의 브랜치로 판단한다. 메인 폴더가 develop이면 git worktree의 chore 브랜치 push도 막혀 사람이 `!`로 push해야 했다 (11/26). 대상 브랜치를 명령에서 읽도록 고칠지 정한다 | 개선 | |
| 2026-11-26 | chore/pr-decision-recheck | 07 `BidSummary.demandAgencyName`을 `string \| null`로 (수요기관이 빈 공고가 있을 수 있음), 공고 상세 응답에 `watched`·`memo` (PR #41 리뷰에서 지은이 맡음, BID-03 상세 때) | 설계 | |
| 2026-11-26 | chore/pr-decision-recheck | 제출용 ERD 이미지(ERDCloud)가 아직 없다. WBS 3.2는 `schema.sql`·03-ERD로 완료 표시했고 이미지는 마무리(7.x) 때 만든다 | 개선 | |
| 2026-11-26 | chore/pr-decision-recheck | (선택) Windows mysql 기본 cp949로 한글 INSERT가 ERROR 1366 → `--default-character-set=utf8mb4`로 해결한 일을 `/troubleshoot`로 기록할지 (D-36) | 개선 | |
| 2026-11-26 | chore/req-fr-data-01 | 수집 스케줄러 겹침 실행 방지(이전 회차가 2시간 넘게 돌 때). 지금은 Spring 기본 단일 스레드 스케줄러가 막아 FR-DATA-01.6 수용 기준에서 뺌 | 개선 | |
| 2026-11-26 | chore/req-fr-data-01 | 첨부 `bid_attachment` 저장을 어느 FR에서 할지 `features.md`에 없다 (테이블은 `schema.sql`에 있음). 예진과 정한다 | 설계 | |
| 2026-11-27 | chore/req-fr-data-01 | (처리) 위 11/25 "세부 요구사항을 영역별 파일 `docs/requirements/<영역>.md`로" → `DATA.md` 첫 파일, 하네스·문서 14개 파일(23곳)의 `docs/requirements.md` 경로를 `docs/requirements/<영역>.md`로 바꿈. `task-reminder.sh`는 브랜치 ID에서 영역을 읽음 | 설계 | 처리 |
| 2026-11-27 | chore/decide-features-8 | (처리) 위 11/25 "배포(OPS-01): history 모드 새로고침 404" → EC2 한 대 + Nginx `try_files`로 (D-39 1번). 설정은 OPS-01 `/req` | 설계 | 처리 |
| 2026-11-27 | chore/guard-push-explicit-branch | (처리) 11/26 "`guard-push.sh`가 worktree의 chore 브랜치 push도 막는다"(PR #53 줄) → 브랜치를 적은 push는 3번 규칙 제외, `git -C` 우회도 막음 (D-40) | 개선 | 처리 |
| 2026-11-27 | - (chore/work-log-1127) | 프론트 `npm ci` 때 moderate 취약점 5개 (`npm audit`): 모두 devDependency `@vue/test-utils` → `js-beautify` → `editorconfig`·`glob` → `minimatch` 경로 (glob AbortSignal 우회, minimatch DoS). 테스트 도구라 배포 화면에는 안 들어간다. 고치려면 `npm audit fix --force`(@vue/test-utils 버전 변경). 고칠지·언제 할지 정한다 | 개선 | |
| 2026-11-27 | - (PR #58 D-40) | push 차단 훅이 명령 전체 글자를 보므로, `gh pr comment` heredoc 본문이나 `printf`로 쓰는 글자에 `git push origin heads/develop` 같은 예시가 있으면 push가 아닌데도 막는다 (11/27 #58 답글·이 backlog 줄이 막힘, 내용을 파일로 빼서 우회). 막는 쪽 오탐이라 위험은 없음. 고칠지(따옴표·heredoc 안은 보지 않기) 정한다 | 개선 | |
| 2026-11-28 | - (chore/tdd-records) | TDD 기록(D-46) 형식을 `/ui`(화면 체크리스트·컴포넌트 테스트)·`/fix`(증상·원인·재현 테스트)에도 넓힐지는 각 스킬을 처음 쓸 때 정할 것 | 개선 | |
| 2026-11-28 | FR-DATA-04 | 금액 `"1"`(추정가격·배정예산 모두 1원, R26BK01774739 미공개로 보임)·`"0"`은 정제에서 그대로 저장한다. 예산 필터·통계에서 거를지 FR-BID-02·FR-MATCH-01 때 정할 것 | 설계 | |
| 2026-11-28 | FR-DATA-04 | 입찰마감·개찰일시가 모두 없는 공고는 `close_at` NULL로 저장된다 (실측 0건). 목록·D-day·마감 임박에서 어떻게 보일지 FR-BID-01·02 때 정할 것 | 설계 | |
| 2026-11-28 | FR-DATA-04 | 정제는 칼럼 길이(`title` 300자, 기관명 100자 등)를 넘어도 자르지 않는다 (실측 0건). 넘으면 01.4 저장이 DB 오류로 회차 실패 → 실제로 생기면 정할 것 | 개선 | |
| 2026-11-28 | FR-DATA-01.2 | `G2bClientConfig`가 타임아웃(연결 5초·응답 30초)을 실제 HTTP 연결에 적용하는지 테스트가 없다 (케이스 11은 `defaults()` 값만 확인). FR-DATA-01.5 통합 테스트에서 다룰지 | 개선 | |
| 2026-11-28 | FR-DATA-01.2 | 컴파일 때 deprecated API 경고: `G2bBidClient`의 `JsonNode.fields()`, 테스트의 `MockRestServiceServer` 사용. 동작 영향 없음 | 개선 | |
| 2026-11-28 | FR-DATA-01.2 | 조달청 기본 주소·타임아웃이 `application.yml`·`G2bClientConfig` `@Value`·`G2bClientProperties.defaults()` 세 곳에 중복 (테스트 리소스 yml이 main yml을 가려서). `@ConfigurationProperties` 등으로 한 곳에 모을지 (reviewer 제안) | 설계 | |
| 2026-11-28 | FR-DATA-01.3 | 끝 페이지까지 받기에 쪽 수 상한이 없다. `totalCount`가 비정상적으로 크면 일일 한도(1,000건)를 다 쓸 수 있다 (31일 상한으로 실측 12,438건 = 13쪽이라 지금은 두지 않음). FR-DATA-05 한도 처리 때 같이 볼지 | 개선 | |
| 2026-11-28 | FR-DATA-02 | 재공고(새 공고번호 + `befBidBbancNo`)와 이전 공고의 연결·"재공고" 표시가 어느 FR에도 없다. 목록·상세 화면(BID-01~03)이나 API 응답(07 `noticeKind`)에서 다룰지 정할 것 | 기능 | |
| 2026-11-28 | FR-DATA-02 | (처리) 11/26 "최신 차수 쿼리를 칼럼(`latest_notice_id`/`is_latest`)으로 단순하게 할지" → 칼럼 없이 `MAX(bid_ord)` 서브쿼리 조각 하나로 (DATA.md FR-DATA-02 「정한 것」 3번). 느리면 측정 뒤 다시 | 설계 | 처리 |
| 2026-11-28 | - (chore/work-log-1128) | (처리) 11/24 "Orca로 Claude·Codex를 함께 쓸지" → 전환하지 않음 (D-47, 지은 "이번 프로젝트에는 규모가 작다") | 설계 | 처리 |
| 2026-11-28 | FR-DATA-01.2 | 포털이 한도 초과(22)를 HTTP 200이 아닌 상태 코드와 XML로 주면, 지금 Client는 상태 코드에서 먼저 코드 없는 호출 예외로 가서 22를 구분하지 못한다 (확인 필요: 실제 22 응답의 상태 코드). FR-DATA-05 `/req` 때 다룰 것 | 버그 | |
| 2026-11-30 | FR-DATA-01.2 | 인증키 검사가 `isEmpty()`라 공백뿐인 키(`" "`)는 통과해 조달청 에러로 돌아온다 (`G2bBidClient` 39줄). `isBlank()`면 설정 예외로 바로 알 수 있다 (#66 예진 리뷰, 선택 제안). 바꿀 때 테스트 한 개 추가 | 개선 | |

## 김예진

| 날짜 | 발견한 작업 ID | 내용 | 종류 (버그/개선/기능/설계) | 처리 |
|---|---|---|---|---|
| 2026-11-30 | #100 공통 레이아웃 | axios 요청 취소(`CanceledError`)도 응답이 없어 `ApiError` `NETWORK_ERROR`로 분류된다. 요청 취소를 쓰는 화면(검색어 입력 등)이 생기면 구분할지 정한다 (#100 implementer 발견) | 개선 | |
| 2026-11-30 | FR-USER-02.6 | `auth.restore()`는 처음 한 번만 재발급하고 `clear()` 뒤에 다시 불러도 재발급하지 않는다 (`restoring`을 비우지 않음). 로그아웃(02.10)·로그인(02.9)이 `restore()`를 다시 부르지 않고 `setLogin`·`clear`만 쓰는 것으로 정할지 (#101 reviewer 확인 필요 1) | 설계 | |
| 2026-11-30 | FR-USER-02.6 | 시작 복구(최대 5초) 중에 로그인해 `setLogin`이 불리면, 늦게 온 복구 실패의 `clear()`가 그 로그인을 지울 수 있다 (성공이면 덮어씀). 첫 이동이 복구를 기다려 실제로는 드묾. 02.9 로그인 화면에서 확인 (#101 reviewer 확인 필요 2) | 버그 | |
| 2026-11-30 | FR-USER-02.8 | 로그인한 사람이 `/login/`(끝 슬래시)·`/LOGIN`·`/signup/`을 직접 치면 가드의 주소 비교(`GUEST_ONLY_PATHS.includes(to.path)`)에 안 걸려 로그인·가입 화면이 그대로 뜬다 (Vue Router는 기본으로 끝 슬래시·대소문자를 같은 라우트에 매치). 02.9에서 `/login` 라우트를 만들 때 `strict`·`sensitive` 옵션이나 이름 비교로 막을지 정한다 (#102 reviewer 확인 필요) | 개선 | |
| 2026-11-30 | FR-BID-02 | (처리) 11/28 "금액 `"1"`·`"0"`은 정제에서 그대로 저장한다. 예산 필터·통계에서 거를지 FR-BID-02·FR-MATCH-01 때 정할 것" (FR-DATA-04 줄) → 검색 예산 필터·금액순은 표시 금액(추정가격 > 1 → 배정예산 > 1 → 없음)으로 판정하고, 금액이 없는 공고는 예산 조건이 있으면 나오지 않는다 (BID.md FR-BID-02 「정한 것」 6·28번). 화면 금액 줄도 같은 규칙 (FR-BID-01 정한 것 19번). 통계·맞춤 점수는 FR-MATCH-01 때 | 설계 | 처리 |
| 2026-11-30 | FR-BID-02 | (처리) 11/30 "공고 검색에서 최신 차수가 취소인 공고를 숨길지 「취소됨」으로 보여 줄지" (FR-DATA-02.1 줄, 방지은 절) → 검색에서 항상 뺀다 (홈과 같음, BID.md FR-BID-02 「정한 것」 2번). 카드 「취소됨」은 만들지 않는다 (같은 절 21번) | 설계 | 처리 |
| 2026-11-30 | FR-BID-02 | (처리) 11/30 "`close_at` NULL 공고가 목록·D-day·마감 임박에서 어떻게 보일지" (FR-BID-01 처리 줄의 남은 「검색·D-day 글자」) → 검색은 기본에서도 보여 주고(마감일 조건이 있으면 안 보임) 카드는 「마감일 미정」 (BID.md FR-BID-02 「정한 것」 3·10·29번). 마감 지난 카드는 「마감」 배지만 (같은 절 36번). D-day 글자는 FR-BID-01.6 | 설계 | 처리 |
| 2026-12-01 | FR-BID-03 | 공고 카드(01.8 `BidCard.vue`의 `ddayStyle`·`URGENT_DAYS`)가 03.6의 마감 강조 함수(D-3 이내 빨강·마감 회색)를 쓰게 바꾼다. 같은 규칙이 두 곳에 있다 (BID.md FR-BID-03 정한 것 20번) | 개선 | |
| 2026-12-01 | FR-BID-03 | 상세 경로 줄은 「공고 검색 > 공고 상세」 고정이다 (정한 것 27번). 맞춤·찜 목록(MATCH·WATCH)이 생기면 들어온 화면에 맞출지(「← 목록으로」 등) 그때 정한다 | 개선 | |
| 2026-12-01 | FR-BID-03 | 브라우저 탭 제목을 화면마다 바꾸는 일(예: 「<공고명> \| 공공입찰 알리미」)이 어느 화면에도 없다. 공통 레이아웃에서 한 번에 할지 정한다 (정한 것 32번) | 개선 | |
| 2026-12-01 | FR-BID-03.7 | 공통 http 인스턴스(`api/http.js`)에 제한 시간이 없어 서버가 응답하지 않으면 로딩이 끝나지 않는다 (재발급만 5초). 모든 API에 기본 제한 시간을 둘지·몇 초로 할지 공통 레이아웃에서 한 번에 정한다 (03.7 `/tdd` 빈틈 질문) | 개선 | |
| 2026-12-01 | FR-BID-03.8 | 원문 버튼이 비활성일 때 「원문 링크가 없어요」 글자를 버튼과 `aria-describedby`로 잇지 않아 스크린리더가 이유를 읽지 않는다. 03.10 첨부 줄(내려받기 없음)과 같이 접근성 기준을 정할지 (03.8 reviewer 리팩터링 제안) | 개선 | |
| 2026-12-01 | FR-BID-03.12 | 내용이 짧은 화면(오류·찾을 수 없음 등)에서 꼬리말이 남은 높이를 다 채워 검은 영역이 크게 보인다. Vuetify `v-footer` 기본이 `flex: 1 1 auto`라서다 (`AppFooter.vue`, #100). 꼬리말이 자기 높이만 갖게 할지 공통 레이아웃에서 정한다 (03.12 미리보기 발견) | 개선 | |
| 2026-12-01 | FR-BID-03.12 | 주소에 인코딩된 `/`가 든 공고번호(`/bids/a%2Fb`)는 Tomcat이 Spring 전에 HTML 400으로 막아 `ApiError.code`가 `UNKNOWN_ERROR`가 되고, 화면은 「찾을 수 없음」 대신 오류·「다시 시도」를 보인다. status 400도 찾을 수 없음으로 볼지, 서버가 이 경우에도 JSON `INVALID_INPUT`을 줄지 정한다 (03.12 실제 API 확인 때 발견) | 개선 | |
| 2026-12-01 | FR-USER-01.8 | 가입·로그인 성공 뒤 `router.replace`가 거부되면(가드가 오류를 던지는 경우) 이미 `setLogin`을 한 채 catch로 가서 「잠시 후 다시 시도해 주세요」가 뜨고 막힘이 풀린다. 가입은 다시 누르면 409가 된다. `SignupView`·`LoginView` 둘 다 이동 실패는 무시(`.catch(() => {})`, 인터셉터의 로그인 이동과 같게)할지 함께 정한다 (01.8 리뷰 제안) | 개선 | |
| 2026-12-01 | FR-BID-01.9 | (디자인) 360에서 홈 제목이 낱말 중간에서 줄이 바뀐다(「공 / 고를」). 한글 줄바꿈(`word-break: keep-all` 등)을 디자인 확정 때 화면 전체에 한 번에 정한다 | 개선 | |
| 2026-12-01 | FR-BID-01.9 | (디자인) 공통 검색창 `SearchBox`의 「검색」 버튼이 알약 모양이다. 와이어프레임 01은 원형 버튼·더 둥근 입력 테두리라 디자인 확정 때 맞춘다 | 개선 | |
| 2026-12-01 | FR-BID-02.8 | (#231 리뷰 참고) JS `trim()`은 NBSP(U+00A0)·BOM(U+FEFF)도 지우지만 서버 `BlankText`는 안 지운다. 주소를 손으로 만든 NBSP 붙은 101자 검색어는 프론트 통과·서버 400이 될 수 있다 | 개선 | |
| 2026-12-01 | FR-BID-01.10 | (#236 리뷰 참고) 로딩 알림 `role="status"`가 글자와 함께 `v-if`로 생겨 일부 읽기 프로그램이 안 읽는다. 03.11 `BidDetailState`와 함께 「영역은 늘 두고 글자만 바꾸기」로 접근성 정리 때 바꾼다 | 개선 | |
| 2026-12-01 | FR-BID-01.9 | (#235 리뷰 참고) 홈 알약 건수 「48건」은 쉼표가 없다. 1,000건 넘는 날이 생기면 02.11 「1,284건」 표기로 맞춘다 | 개선 | |
| 2026-12-01 | FR-BID-02.10 | (#237 리뷰 참고) Tomcat은 쿼리의 날 `[`·`]`를 400으로 막는다. Axios 1.21.1은 `%5B`·`%5D`로 인코딩해 문제없음(12/1 실제 요청 확인). Axios를 바꿀 때 깨지지 않게 `http.spec.js`에 인코딩 테스트를 하나 더한다 | 개선 | |
| 2026-12-01 | FR-BID-02.13 | (#253 구현 메모) 디자인: 필터 「초기화」·「적용」을 와이어프레임처럼 알약 모양(`rounded="pill"`)으로 할지, 360 「필터」 접기 버튼 모양(지금은 테두리 한 줄 버튼)을 디자인 확정 때 정한다 | 개선 | |
| 2026-12-01 | FR-BID-02.17 | (#254 지은 리뷰 참고 · #259 리뷰에서 약속) `/bids` 필터 분류 선택지를 `getCategories()` 목 대신 `GET /api/bids/categories`(#257~#259 머지 뒤)로 바꾼다: 대분류 제목이 있는 묶음 목록(`largeName: null`은 「기타」), 0건 분류를 보일지 정하기, `categories.spec.js` 같이 바꾸기, 적재 뒤 실제 목록으로 화면 확인 | 기능 | |
| 2026-12-01 | #260 하네스 | (#260 리뷰 참고) `reviewer.md` 2번 전체 테스트에 프론트 명령(`cd frontend && npm test`)을 넣고, `/ui`·프론트 `/tdd`의 테스트 실행 횟수를 `/tdd`(test-writer·implementer는 이번 파일만, 전체는 reviewer 한 번)와 맞출지 정한다 | 개선 | |
| 2026-12-01 | FR-USER-02.10 | (#261 리뷰 참고) 다른 API의 401로 재발급이 나가 있는 사이 로그아웃하면, 서버가 재발급을 먼저 처리했을 때 늦게 온 재발급 응답이 `setLogin`으로 다시 로그인된 것처럼 보일 수 있다 (Refresh 쿠키는 지워져 Access 30분 뒤 풀림). `logout()`이 진행 중 재발급을 기다리거나, 로그아웃 뒤 온 재발급 결과를 버린다 | 개선 | |
| 2026-12-01 | FR-BID-02.21 | 분류 선택지에서 대분류 없는 묶음의 제목 「기타」가 실제 중분류 이름 「기타」와 겹친다. 묶음 제목 문구를 바꿀지 검토 (#266 리뷰 참고 1) | 개선 | |
| 2026-12-01 | FR-USER-05.10 | 가입 화면의 비밀번호 칸 마크업(라벨·칸·안내/오류 한 자리)이 05.10의 `components/mypage/PasswordField.vue`와 같은 모양이다. 가입 화면도 `PasswordField`로 합칠지 정한다 (#301 리뷰 에이전트 제안) | 개선 | |
| 2026-12-01 | FR-USER-05.11 | 탈퇴 확인 창을 닫으면 포커스가 「탈퇴하기」 버튼으로 돌아가지 않는다 (`v-dialog`에 activator 없음). 접근성 보완 (05.11 리뷰 에이전트 발견) | 개선 | |
| 2026-12-01 | FR-USER-05.11 | 다이얼로그 테스트의 `visualViewport` 스텁·창 찾기 헬퍼가 spec 3곳에 같은 코드로 있다 → `vitest.setup.js`나 공용 테스트 헬퍼로 모은다 (05.11 리뷰 에이전트 제안) | 개선 | |
| 2026-12-01 | FR-WATCH-01.1 | 공고번호 정리 규칙(`strip()` → 빈 값·20자 초과 400 → 대문자)이 `bid/service/BidNoticeFinder`와 `watch` 쪽에 따로 있다. 공용 자리(예: `global/parse`)로 모을지 지은과 정한다 (#302 implementer 발견) | 설계 | |
| 2026-12-02 | FR-WATCH-01.6 | TDD 기록에 `PR (미정)`·`커밋 … (미정)`이 남은 채 머지되지 않게 CI나 `/pr` 단계에서 검사한다 (#307 리뷰 답글에서 약속) | 개선 | |
| 2026-12-02 | FR-WATCH-03.6 | 07 「내 찜 목록」 필드 표의 `WatchItem.closeAt` 뜻이 「정렬 기준」뿐이다. 표에도 「공고 찜 = 입찰마감, 사전규격 찜 = 의견 마감」을 적는다 (#317 리뷰 에이전트 참고) | 개선 | |
| 2026-12-02 | FR-WATCH-03.6 | 와이어프레임 10의 「취소됨」 카드에 D-day 칩(D-1)이 그려져 있다. 구현은 WATCH 정한 것 29번(취소되면 D-day 칩 없음)을 따르므로 Figma를 고칠 때 칩을 뺀다 (#317 리뷰 에이전트 참고) | 개선 | |
| 2026-12-02 | FR-WATCH-03.8 | 내 찜에서 「해제」에 성공하면 포커스가 body로 떨어진다 (돌려줄 「♥ 찜 해제」가 잠기고 카드가 다시 그려짐). 목록 제목 등으로 옮긴다 (#320 리뷰 에이전트 참고) | 개선 | |
| 2026-12-02 | FR-WATCH-03.8 | 내 찜에서 해제 실패 안내(`unwatchErrors`)가 다른 쪽에 갔다 돌아와도 남을 수 있다. 쪽이 바뀌면 비운다 (#320 리뷰 에이전트 참고) | 개선 | |
| 2026-12-02 | FR-WATCH-03.8 | 내 찜에서 「해제」 성공 뒤 `load`만 부르고 카드 마감 계산 기준 시각(`now`)은 그대로라, 화면을 오래 열어 두면 마감 지남·D-day가 처음 연 시각 기준으로 남는다. 다시 부를 때 `now`도 새로 잡는다 (#320 지은 리뷰 참고) | 개선 | |
| 2026-12-02 | FR-PLAN-02.7 | 프론트 `npm run build`가 `index-*.js` 519kB로 Vite 청크 500kB 경고를 낸다 (원래 있던 경고, 02.7과 무관). 라우트별 지연 로딩(`() => import(...)`)이나 `manualChunks`로 나눌지 정한다 (#345 implementer 발견) | 개선 | |
| 2026-12-02 | FR-PLAN-01.10 | 보드 옮기기 실패 문구(`usePlanBoard`의 `messages`)가 `load()`로 보드를 다시 불러도 남는다. 지금은 다시 부르는 길이 오류 뒤 「다시 시도」뿐이라 드물지만, 다시 불러올 때 문구를 비울지 정한다 (01.10 implementer 발견) | 개선 | |
| 2026-12-02 | FR-PLAN-01.10 | 보드 칸 `dragleave`에서 자식 요소로 옮겨 갈 때(`relatedTarget`가 칸 안) 테두리를 지우지 않는 분기를 직접 확인하는 테스트가 없다. `PlanBoardView.move.spec`에 한 줄 더한다 (01.10 리뷰 에이전트 제안) | 개선 | |
| 2026-12-02 | FR-PLAN-01.10 | 보드 옮기기가 404(다른 구성원이 찜을 지운 카드)면 카드가 원래 자리로 돌아와 「찾을 수 없는 카드예요」가 남고, 다시 옮겨도 계속 404인 「유령 카드」가 보드를 다시 불러오기 전까지 남는다. 404면 카드를 빼거나 「다시 불러오기」를 둘지 정한다 (#404 지은 참고. 카드 대화상자 불러오기 404는 02.8에서 다시 시도 없이 문구만 보이게 했다) | 개선 | |
| 2026-12-02 | FR-PLAN-02.8 | 카드 대화상자에서 체크 요청이 진행 중일 때 같은 카드를 닫았다 다시 열면, 다시 연 불러오기가 체크 반영 전 값을 읽어 보드 카드 n/m이 1 어긋날 수 있다 (다음에 열면 서버값으로 맞춰짐). 실패 쪽 이중 되돌림은 02.8에서 막았다 (02.8 리뷰 에이전트 발견) | 개선 | |
| 2026-12-02 | FR-PLAN-02.9 | 서버 `strip()`과 같은 공백 범위로 글자 수를 세는 함수가 `WatchMemoLine.vue`(비공개)와 02.9 체크리스트 제목 검사 두 곳에 따로 있다. 02.9는 다른 ID 파일을 고치지 않으려고 따로 만들었다. 공통 유틸 하나로 합친다 | 개선 | |
| 2026-12-02 | FR-PLAN-02.9 | 추가 요청 중에 카드 대화상자를 닫고 같은 카드를 바로 다시 열면, 다시 연 불러오기가 추가 저장 전 값을 읽어 새 항목이 목록과 보드 n/m에서 빠져 보일 수 있다 (다음에 열면 맞음). 그 사이 또 추가하면 같은 항목이 두 개가 된다. 02.8의 체크 건과 같은 종류 (#421 지은 참고) | 개선 | |
| 2026-12-02 | FR-USER-04 | 구성원(`MEMBER`)이 내 조건 화면을 열면 지금은 대표와 같은 폼이 보이고 저장할 때 403 「대표만 수정할 수 있어요」로만 알린다. 구성원이 생기는 2차(USER-07)에 칸을 막은 읽기 전용 화면으로 바꾼다 (USER.md 프론트 정한 것 35번) | 기능 | |
| 2026-12-02 | FR-USER-04 | 서버 `strip()`·`BlankText` 공백 범위로 글자를 다루는 함수가 `WatchMemoLine.vue`(비공개)·`utils/planChecklistTitle.js`(02.9)·USER-04.7 검사 함수 세 곳에 따로 생긴다. 공통 유틸 하나로 합친다 (USER.md 프론트 정한 것 19번) | 개선 | |
| 2026-12-02 | (화면 공통) | 메뉴로 화면을 옮길 때 로딩 뼈대가 0.1초 번쩍인다. 로컬 API가 15ms 안팎으로 답해 뼈대가 한두 프레임만 보이는 것이다 (전환 효과·지연 로딩 없음, 「빈 목록」이 먼저 뜨는 버그 아님). 디자인 기간(12/12~17)에 「로딩이 300ms를 넘을 때만 뼈대 보이기」를 홈·검색·내 찜·보드·마이페이지에 같이 넣는다 (12/02 예진 확인) | 개선 | |
| 2026-12-02 | (화면 공통) | 앱 글꼴을 정한 곳이 없어 Vuetify 기본 `"Roboto", sans-serif`를 쓰는데 Roboto를 불러오지 않는다. 그래서 영문·숫자는 Helvetica, 한글은 Apple SD Gothic Neo로 섞여 보인다 (예: 「키워드 입력 후 Enter」, FR-USER-04.9 미리보기 발견). Figma·와이어프레임은 Pretendard다. Pretendard를 넣고 Vuetify 글꼴 변수를 바꾸는 작은 chore PR로 따로 한다 (D-31 「글꼴은 구현 때 정한다」, 12/02 예진 결정) | 개선 | |
| 2026-12-02 | FR-MATCH-01 | 맞춤 목록(프론트 01.13·01.14·01.16)은 검색과 같은 일을 하는 목록 상태·정렬 바·하트 묶음을 따로 둔다 (검색 `useBidSearch`·`SearchResultBar`·`SearchResultList`는 정렬 값·「검색 결과 N건」·패널 조건이 박혀 있고 다른 ID 코드라 고치지 않음, MATCH 정한 것 21·31번). 공통 컴포저블·컴포넌트 하나로 합친다 | 개선 | |
| 2026-12-02 | (화면 공통) | 내 조건(`/company/conditions`)·마이페이지(`/me`) 폼이 PC에서 왼쪽 정렬 한 열(`v-col md=8 lg=6`)이라 넓은 화면에서 오른쪽이 비어 왼쪽으로 쏠려 보인다. 와이어프레임 08·USER-04 정한 것 29번대로 만든 것이다. 로그인·가입은 가운데 카드(`max-width 420`, `mx-auto`)라 폼 화면 배치가 둘로 나뉜다. 디자인 기간(12/12~17)에 회사 프로필(USER-03)까지 폼 화면 배치를 한 번에 정한다 (FR-USER-04.10 미리보기, 12/02 예진 결정) | 개선 | |
| 2026-12-02 | FR-USER-04.11 | 키워드 칸에 낱자만 있는 값(예: 「ㅇㄴ」·「아ㅣ」)도 칩이 된다. 04.7 판정(`judgeKeyword`)은 1~50자 글자면 무엇이든 받는다. 낱자 칩은 공고 제목과 맞을 일이 없어 관심이면 점수에 영향이 없고 제외면 아무것도 빼지 않는다 (해는 없지만 쓸모없는 칩이 조용히 남음). 「완성된 글자로 입력해 주세요」 같은 거절을 더할지, 영문·숫자와 섞인 값과 서버 검사는 어떻게 맞출지 정한다 (04.11 👀, 12/02 예진 결정) | 개선 | |
| 2026-12-02 | #468 리뷰 (FR-BID-02.21) | 공고 검색 분류 필터(`SearchFilterPanel.vue` `filter-category`)에 초점을 두고 글자 키(예: `i`)를 누르면 v-select가 그 글자로 시작하는 묶음 제목(대분류, 예: 「ICT 서비스」)까지 골라 제목을 분류 값으로 쓴다. 내 조건 분류 칸(04.10)은 선택지에 있는 항목 값만 받게 고쳤다. 검색 필터도 같은 방식으로 막을지 정한다 (#468 지은 참고) | 버그 | |
| 2026-12-03 | FR-BID-01.10 | PC 홈 「마감 임박」이 1~2장이면 카드가 왼쪽 칸에 붙고 오른쪽이 빈다 (`HomeSections.vue` 마감 임박 `v-row`에 `justify="center"` 없음, 구역 제목은 가운데라 더 기울어 보임). 와이어프레임 01은 3장. 마감 임박 줄을 가운데로 둘지, 오늘 올라온 공고 1~2장도 같이 할지 정한다 (12/03 1차 점검) | 버그 | |
| 2026-12-03 | FR-BID-03.8 | 상세 배지·표의 차수가 「차수 000 (최신)」·「000 (최신)」으로 보여 첫 공고라는 뜻이 안 읽힌다 (BID.md 정한 것 23번대로 원본 값 그대로). 첫 차수(`000`)는 배지를 빼고 표를 「000 (첫 공고)」로 할지, 변경 차수만 배지를 둘지 정한다 (12/03 1차 점검) | 개선 | |
| 2026-12-03 | FR-BID-03.10 | 상세 공고 정보 표 라벨(`BidDetailInfo.vue` th)과 4칸 라벨(`BidDetailSummary.vue`)이 `text-caption`(12px)이라 값(14px)보다 작고 흐리다. 와이어프레임 03은 라벨·값이 같은 크기다. 라벨을 `text-body-2` 회색으로 맞출지 정한다 (12/03 1차 점검) | 개선 | |
| 2026-12-03 | FR-WATCH-02.3 | 상세 메모가 와이어프레임 03(첨부 아래 「내 메모」 구역)과 달리 찜 버튼 바로 아래 한 줄이다. WATCH-02.3 수용 기준에 자리가 없어 생긴 차이다. 지금 자리로 둘지 와이어프레임을 고칠지 정한다 (12/03 1차 점검) | 개선 | |
| 2026-12-03 | FR-MYPAGE-01 | 06 대시보드 호출은 `GET /api/pre-specs/recommended?size=3`·`GET /api/bids/recommended?sort=closeAt&size=3`인데, `api/recommended.js`는 「size는 보내지 않는다」(MATCH 정한 것 16번대)라 그대로는 3건만 받을 수 없다. MYPAGE-01 `/req`에서 함수에 `size`를 더할지, 첫 쪽을 받아 앞 3건만 쓸지 정한다 (12/03 1차 점검) | 설계 | 처리: `size`를 더한다 (MYPAGE.md 정한 것 5번, #546) |
| 2026-12-03 | FR-USER-03.10 | 서버 공백 범위(`Character.isWhitespace`)로 앞뒤를 지우는 함수가 `utils/companyProfileForm.js`에도 생겨 네 곳(`WatchMemoLine.vue`·`utils/planChecklistTitle.js`·`utils/conditionForm.js`·이 파일)이 됐다. 2026-12-02 FR-USER-04 줄(공통 유틸로 합치기)에 이 파일도 넣는다 (TDD 기록 빈틈 질문 A) | 개선 | |
| 2026-12-03 | FR-USER-03 | 위 2026-12-02 FR-USER-04 「구성원 읽기 전용 화면」 줄에 회사 프로필(`/company`)도 넣는다. 지금은 구성원도 대표와 같은 폼을 보고 저장할 때 403 「대표만 수정할 수 있어요」로만 알린다 (USER.md 회사 프로필 프론트 정한 것 34번, #500 지은 리뷰 참고) | 기능 | |
| 2026-12-03 | FR-MYPAGE-01 | 공고 검색(02)·맞춤 공고(09)·찜한 공고(10)·입찰 관리 요약의 찜한 공고(12)를 와이어프레임대로 줄 목록으로 바꾼다 (06 「목록 모양」, 12/03 오후 예진). 12/4 뒤 네 화면을 한 번에 하고 360px은 카드 그대로다. 그 전까지는 그림은 줄, 화면은 카드다. (Figma 10 「○시 기준」은 #550에서 반영) (#535 지은 리뷰 참고 1·2). 06 내 정보 전체 폭(내 정보 2열 · 비밀번호 칸 세 개 한 줄 · 탈퇴 한 줄)도 이때 같이 바꾼다 (12/03 예진, MYPAGE-01.1 `/ui`) | 기능 | |
| 2026-12-04 | (12/04 2차 와이어프레임 회의, D-84 5번) | 검사한 공고만 목록에 판정 배지 표시 (3차 후보). 2차는 「우리 회사 자격 검사」 결과를 공고 상세에만 보인다. 한 번 검사한 공고는 목록 카드에도 충족·미충족·확인 필요 배지를 붙일지 정한다 | 기능 | |
| 2026-12-04 | #605 | (처리) 12/03 FR-BID-01.10 「마감 임박 1~2장이면 왼쪽에 붙음」 → 마감 임박 줄만 가운데 (#605) | 버그 | 처리 |
| 2026-12-04 | FR-MATCH-01.23 | 맞춤 조건 박스(`ConditionsBar`)와 맞춤 조건 화면(`CompanyConditionsView`)이 분류 선택지를 각자 불러온다 (요청 순번·실패·다시 시도가 두 벌). 박스가 머지되고 나서 컴포저블 하나로 합친다 (MATCH 프론트 정한 것 46번) | 개선 | |
| 2026-12-04 | BUG-602 | 같은 모양(클릭·이동 뒤 `flushPromises()` 한 번만 기다리고 바로 확인)이 `BidCard.spec.js`·`BidDetailHeader.spec.js`·`BidDetailState.spec.js`·`signupRoute.spec.js`·`loginRoute.spec.js`의 `router.currentRoute` 확인과 `PlanCard.actions.spec.js`·`CompanyConditionsView.categories.spec.js`·`CompanyProfileView.licenses.spec.js`의 「…」 메뉴 항목 찾기에 있을 수 있다 (`vi.waitFor` 없는 파일, 후보일 뿐 실패 확인 안 함). CI에서 같은 실패가 또 나오면 그 파일을 BUG-602 방식으로 고친다 | 개선 | |
| 2026-12-04 | FR-BOARD-01.6 | 글 보기(`/posts/:postId`)의 경로 줄은 지금 「홈 > 커뮤니티 > 게시판」이고 「게시판」이 글자(`aria-current="page"`)다. 01 프론트 정한 것 7번에 글 보기 처리가 따로 없다 (리뷰 참고). 01.7에서 「게시판」을 링크로 하고 글 제목을 붙일지 정한다 | 설계 | |
| 2026-12-04 | BUG-661 | 전체 프론트 테스트를 Date만 2027-01-15 10:00 KST로 옮겨 돌리면 `components/conditions/__tests__/ConditionsBar.spec.js`에서 2개가 실패한다 (spec 안에 시계 고정 없음, `collectedAt` 12/02 09:00). 지금 시각으로는 통과한다. 진짜 날짜 의존인지 Date를 옮긴 탓인지 확인하지 않았다 (bug-investigator 발견). 날짜 의존이면 BUG-661처럼 시계를 고정한다 | 버그 | |
| 2026-12-04 | BUG-661 | `MyPageSummaryView.vue:31`이 `new Date()`를 직접 써서 시계를 주입받지 않는다 (CLAUDE.md 「시계를 주입받아 고정 시각으로 테스트」). 이번에는 테스트에서 `vi.setSystemTime`으로 고정했다. 다른 화면과 같은 방식인지 보고 주입으로 바꿀지 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-02.3 | `utils/dateText.js`의 새 도우미 `kstDayMs`(02.3)와 `formatDday` 안의 `toDayMs`(FR-BID-01.6)가 같은 코드다 (리뷰 리팩터링 제안). `formatDday`가 `kstDayMs`를 쓰게 합친다 | 개선 | |
| 2026-12-04 | BUG-615 | 헤더 검색창 아래 「전체 공고 보기 →」(`components/layout/HeaderSearch.vue:57` router-link, `text-body-2`만)에도 색·밑줄 처리가 없어 파란 밑줄로 보일 수 있다 (BUG-615 리뷰). 글자 링크로 둘지 검정·밑줄 없이 맞출지 화면 보고 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-02.4 | 게시판 목록 검색창이 와이어프레임 21(네모 칸 + 따로 있는 「검색」 버튼)과 달리 공고 검색과 같은 둥근 칸(`SearchBox`)이다. 줄 간격도 그림(약 70px)보다 조금 넓다(약 83px). 예진 12/04: 지금 모양으로 두고 디자인 기간(D-85)에 사이트 검색창 모양을 한 번에 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-01.7 | `PostsPlaceholderView.vue`의 제목 맵에 `'post-detail': '글 보기'`가 남아 있다. 01.7이 글 보기를 `PostDetailView`로 바꿔 이제 쓰이지 않는다. 01.9·01.10이 임시 화면을 정리할 때 같이 지운다 | 개선 | |
| 2026-12-04 | FR-BOARD-01.8 | 본문 링크: `httpx://a.com/https://b.com`처럼 링크가 아닌 글자 안에 `https://`가 들어 있으면 안쪽 `https://b.com`이 링크가 된다 (앞 글자가 `/`라 「영문·숫자가 붙으면 링크 아님」을 피한다, 리뷰 발견). 보안 문제는 아니고 드물다. 앞 글자 검사를 공백·괄호 등 경계 글자 목록으로 바꿀지 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-01.9 | 글쓰기 화면은 BOARD.md 프론트 정한 것 10번대로 맞는 칸이 없는 서버 400 문구를 폼 위에 그대로 보인다. `frontend/CLAUDE.md` 「규칙」의 「서버 `message`는 개발자용, 사용자 문구는 각 화면이 정한다」에는 가입 화면 예외만 적혀 있다. 게시판 글쓰기·고치기 예외를 한 줄 적을지 지은과 정한다 (팀 규칙 파일) | 규칙 | |
| 2026-12-04 | FR-BOARD-02.4 | 공고 검색(`/bids`)도 쪽을 바꾸면 스크롤이 그대로라 새 쪽을 맨 아래부터 보게 된다 (PC·360px, #693 지은 리뷰). 게시판 목록은 02.4에서 `window.scrollTo({ top: 0 })`로 고쳤다. 공고 검색도 같게 맞춘다 | 개선 | |
| 2026-12-04 | FR-BOARD-01.10 | 고치기 화면도 보내는 동안 다른 화면으로 떠나면 응답 뒤 그 글로 끌고 가지 않게 한다. 01.9 글쓰기는 `onBeforeUnmount`에서 표시하고 떠난 뒤에는 이동하지 않게 고쳤다 (#699 지은 리뷰, `CompanyProfileForm.vue`와 같다) | 할 일 | |
| 2026-12-04 | FR-BOARD-02.5 | 공고 검색(`/bids`) 검색창(`SearchTopBar.vue`)도 검색어가 바뀔 때만 글자를 맞춰서, 치다 만 글자가 필터를 바꾸거나 뒤로 가도 남는다. 게시판 목록은 02.5에서 주소 조건이 바뀔 때마다 맞추게 고쳤다 (#702 지은 리뷰). 공고 검색도 같게 맞출지 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-01.10 | (처리됨) 149행 `PostsPlaceholderView.vue` 정리: 01.10이 고치기 화면을 `PostEditView`로 바꾸며 임시 화면 파일을 지웠다. 153행(보내는 중 떠나면 이동 안 함)도 01.10에 넣었다 | 개선 | |
| 2026-12-04 | FR-BOARD-01.5 | 헤더 테스트 `AppHeaderPlan.spec.js`·`AppHeaderProfile.spec.js`·`AppHeaderRecommended.spec.js`에 「PC 글자 메뉴(로고 옆 왼쪽)」 주석이 남아 있다. 01.5가 메뉴를 가운데로 옮겼으니 주석을 고친다 | 개선 | |
| 2026-12-04 | FR-BOARD-01.5 | PC 헤더 메뉴는 로고와 오른쪽 묶음(돋보기·계정 또는 로그인·회원가입) **사이** 가운데라, 두 쪽 폭이 다르면 화면 정중앙과 조금 어긋난다 (수용 기준 1번 그대로). 디자인 기간(12/12~17)에 화면 정중앙으로 맞출지 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-01.11 | 글 보기에서 지우기 확인 창을 띄운 채 뒤로 가기 등으로 주소의 글 번호만 바뀌면, 보내던 삭제의 응답이 새 글 화면에서 `/posts`로 끌고 갈 수 있다 (`unmounted`는 같은 화면이 다시 쓰일 때를 막지 못한다). 창이 모달이라 드물어 01.11에서는 두었다. 글 번호가 바뀌면 보내던 삭제 결과를 버릴지 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-04.8 | 댓글 줄마다 「답글」·「수정」·「삭제」 글자 버튼이 같은 이름이라 화면 읽기 프로그램에서 어느 댓글의 버튼인지 구분되지 않는다. 04.8은 보이기만 해서 두었다. 버튼 동작을 붙이는 04.11~04.13에서 `aria-label`(예: 「다온시스템 댓글에 답글」)을 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-04.9 | 댓글 쪽을 누르면 「댓글 N」 머리로 스크롤하는데, 부르는 동안 목록이 자리 표시로 줄어 페이지가 짧아지면(본문이 짧은 글) 머리가 잠깐 아래로 밀렸다가 응답 뒤 제자리로 온다. 응답 뒤 위치는 맞아서 두었다. 부르는 동안 목록 자리 높이를 앞 쪽 높이로 잡아 둘지 디자인 기간에 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-04.9 | (처리됨) 위 04.9 줄(댓글 쪽 바꿀 때 머리 흔들림): 큰 창에서는 응답 뒤에도 머리가 맨 위로 가서(#717 지은 리뷰) 04.9에서 부르는 동안 자리 표시가 앞 목록 높이(`min-height`)를 지키게 고쳤다 | 개선 | |
| 2026-12-04 | FR-BOARD-04.10 | 댓글 등록이 실패하면 보내는 동안 막혔던 입력칸이 풀리면서 포커스가 화면 밖(body)으로 빠져, 키보드 사용자는 입력칸을 다시 찾아야 한다. 수용 기준에 없는 새 동작이라 두었다. 같은 입력 부품을 쓰는 04.11~04.13에서 실패 뒤 포커스를 입력칸에 둘지 함께 정한다 | 개선 | |
| 2026-12-04 | FR-BOARD-04.10 | 댓글 등록 응답이 오기 전에 글 보기 화면을 떠나면(언마운트) 응답 뒤 목록을 한 번 더 부른다. 오류는 없고 헛요청 하나다. 04.9의 요청 번호처럼 보낸 때 번호를 기억해 떠난 뒤 응답은 버릴지 04.11~04.13에서 같이 본다 | 개선 | |
| 2026-12-04 | FR-BOARD-04.11 | 답글을 보내는 중에 쪽을 바꿨다가(상자 닫힘) 같은 댓글의 상자를 다시 열면, 앞 요청의 실패 응답이 새 상자에 안내로 붙을 수 있다 (응답을 부모 번호로만 가르고 요청 번호를 쓰지 않음). 겪기 매우 어려워 두었다. 보낸 때 번호를 기억해 닫힌 상자의 응답은 버릴지 04.12와 함께 본다 | 개선 | |
| 2026-12-04 | FR-BOARD-04.11 | (처리됨) 04.8 줄의 「답글」 버튼 이름: 04.11에서 aria-label 「(회사명) 댓글에 답글」을 달았다. 「수정」·「삭제」 이름은 04.12·04.13에서 정한다 | 개선 | |
| 2026-12-05 | FR-BOARD-04.8 | 답글이 있는 댓글이면 답글 줄 왼쪽 바깥에 동그라미(○)가 보인다 (#722 지은 리뷰 참고 1, 1280px·360px·빌드 화면). `.post-comments__list`의 `list-style: none`이 안쪽 답글 `<ul>`에 닿지 않아 브라우저 기본값이 남는다. 04.8(#716)부터 있던 것이라 04.11에서는 두었다. 안쪽 `<ul>`에도 `list-style: none`을 주는 것으로 따로 고친다 | 버그 | |
| 2026-12-08 | FR-REVIEW-02.5 | 리뷰를 고치는 중에 그 리뷰가 지워지면(404 `REVIEW_NOT_FOUND`) 「이미 지워진 리뷰입니다」 뒤에도 창이 고치기 상태로 남아 「저장」이 계속 404다 (#883 지은 리뷰). 404면 창을 닫거나 새 리뷰 쓰기로 돌린다 → 후속 PR | 버그 | |
| 2026-12-08 | FR-NOTI-02.5 | `MATCH_NEW` 알림을 누르면 맞춤 목록 `/recommended`로 간다. 알림의 `linkId`(공고 번호)로 `/bids/{linkId}`에 가게 바꾼다 (#892 지은 리뷰) → 후속 PR | 개선 | |
| 2026-12-08 | FR-PRESPEC-02.8 | 2차에서 숨긴 「체크리스트에 담기」·고르기 칸 코드(`canAddToChecklist`, 담기 처리)가 `PreSpecChecklist.vue`에 남아 있다. 쓰지 않는 코드라 뺀다 (#888 지은 리뷰). 담기(FR-PLAN-06)를 하게 되면 그때 다시 만든다 → 후속 PR | 개선 | |
| 2026-12-08 | FR-REVIEW-06.2 | 기관 리뷰 탭의 기관명 검색·별점 낮은순을 화면이 100개씩 최대 1,000개 받아 처리한다. 리뷰가 1,000개를 넘으면 뒤는 검색·정렬에서 빠진다. 서버 `GET /api/reviews`에 `q`·`sort=rating_low`를 더해 서버에서 처리하게 지은과 정한다 (#885) | 설계 | |
| 2026-12-08 | FR-BID-01.12 | 로그인 메인(F2) 스크롤 2(숫자 4칸·관심 키워드별 맞춤 공고 넘김)·스크롤 3(서비스 3가지)·푸터 기준 시각, 할 일 카드의 「오늘 새 맞춤 공고 수」·「새 댓글 수」(API 없음)는 이번에 하지 않았다. API를 지은과 정한 뒤 세부로 나눈다 | 기능 | |
- (2026-12-08, FR-FOLLOW-01.5 중 발견) 회사 화면 팔로잉 버튼은 취소 확인 창 없이 바로 취소된다 (01.4-4는 회사 화면 버튼이 확인 창을 띄운다고 함). `CompanyView`의 `FollowButton`에 `confirm-unfollow` 한 줄.
- (2026-12-08, FR-FOLLOW-01.6 중 발견) 팔로우 화면이 실제 API로 바뀌어 `utils/mockMode.js`·`UiMockNote`·`UiNotReady`·`FollowButton`의 `mock` 속성을 쓰는 곳이 없다. 목 구역 규칙(`frontend/CLAUDE.md`)을 남길지 정한 뒤 지운다.
- (2026-12-08, FR-FOLLOW-01.6 중 발견) `/me/follows`에 LNB가 두 번 나온다: 묶음 틀(SectionShell, `meta.section: 'company'`)의 LNB와 `FollowingView`의 `#side` `CompanySideNav`. 360에서도 위쪽 탭 아래에 LNB 상자가 또 보인다. 캡처 /private/tmp/claude-501/s/966515265222/scratchpad/shots/c16/. `FollowingView`의 `#side`를 빼면 된다 (FR-MYPAGE-01.7 틀 정리).
- (2026-12-08) 처리됨: 회사 화면 팔로잉 버튼의 취소 확인 창 → FR-FOLLOW-01.5 브랜치(`feature/903-fr-follow-01-5`)에서 `confirm-unfollow`를 켜고 테스트를 더함.
- (2026-12-08) 처리됨: `/me/follows` LNB 두 번 → FR-FOLLOW-01.6 브랜치(`feature/904-fr-follow-01-6`)에서 `FollowingView`의 `#side`·`PageBody`를 빼 틀의 공통 LNB 하나만 남기고 `CompanySideNav`를 지움 (1280·360 캡처로 확인).
- (2026-12-09, FR-BOARD-03.4 중 발견) 글 속 공고 카드(`PostBidCard`, 03.5)와 관련 공고 고르기(`utils/bidPickText.js`, 03.4)가 「수요기관 · 금액 · 마감」 칸 고르기를 따로 갖고 있다. 카드가 `bidLineParts` · `isClosedBid`를 쓰게 합치면 된다 (동작 같음, 리팩터링).
- (2026-12-09, FR-MYPAGE-01.17 중 발견) 지시 목록 밖에 남은 해요체 화면 문구: `utils/signupRules.js` 「비밀번호가 서로 달라요」(7번째 줄) · 「이름은 1~50자로 입력해 주세요」 · 「회사명은 1~100자로 입력해 주세요」(8 · 9번째 줄, 서버 원문과 같아 비교에도 쓰임), `api/http.js` 「네트워크 연결을 확인해 주세요.」. 바꾸려면 8 · 9번째 줄은 01.17처럼 서버 원문 상수를 따로 둔다.
- (2026-12-09, FR-AI-01.18 중 발견) 로그인 메인 「입찰떡 AI」 상자(FR-AI-01.14)의 제안 질문 3개(「사업 내용을 요약해 주십시오」 · 「참가 자격 조건이 있습니까」 · 「준비할 서류가 무엇입니까」)는 아직 하십시오체다. 01.14 화면을 만들 때 01.18처럼 사용자 말투로 쓸지 정한다 (지금 `frontend/src`에는 그 화면 코드가 없음).
- (2026-12-09, FR-BID-01.26 중 발견) `heroScene.js`의 셰이더 치환(`#include <...>` → 코드)은 three에 그 include가 없으면 조용히 넘어가 효과(잡아당기기 · 껍질 무지갯빛)가 말없이 사라진다. three를 올릴 때 화면으로 확인하거나, 버전을 `~0.187.0`으로 묶을지 정한다 (3D 리뷰 권장).
  - → 12/09 D-98에서 `three` 0.187.0 고정으로 정함 (올릴 때는 질감 확인 후, #1217 커밋 13b2b83).
- (2026-12-10, FR-NOTI-04.5 중 발견) 로컬에서 `SignupView.spec.js` 「[5] 카드 안 폼 아래에 「이미 계정이 있으십니까?」…」(FR-USER-01.9)가 실패한다 (폼 다음 형제가 구글 로그인 블록). develop CI는 통과하므로 `frontend/.env.local`의 구글 설정 값에 따라 갈리는 듯하다. 테스트가 환경 값을 고정(`vi.stubEnv`)하게 할지 정한다.

- (2026-12-10, FR-BID-02.26 중 발견) 쪽 넘김(`ListPagination`)이 `v-pagination`을 쓰지 않게 되어, `plugins/vuetify.js`의 `VPagination` 기본값과 `styles/vuetify-theme.css`의 `.v-pagination*` 규칙은 쓰는 곳이 없다. 지울지 정리 작업으로 정해야 한다.
  - → 12/10 예진 결정(지운다): #1340(FR-BID-02.26)에서 `VPagination` 기본값 · `.v-pagination*` 규칙을 지움. 숫자 폭 맞춤(tabular-nums)은 `.list-pagination`으로 옮김.
- (2026-12-10, FR-BID-03.19 중 발견) `BidRelatedPosts.vue`는 다 불러오면 `loaded(totalCount)`를 올리지만, 03.19에서 상세 탭 줄 숫자를 없애 듣는 곳이 없다. 지우려면 `BidRelatedPosts.spec.js` 「loaded로 전체 건수를 올리고…」 검사도 함께 정리한다.
- (2026-12-10, FR-BID-01.33 중 발견) 홈 「오늘 올라온 공고」 분야 카드(배포 검수 7번, 시안 377:10569)는 시안이 「오늘 올라온 공고의 분야별 건수」(용역 86 · 물품 31 · 공사 11)인데, 서버가 오늘 공고의 분야별 건수를 주지 않고 물품 · 공사는 수집하지 않아 분류 목록(`GET /api/bids/categories`)의 마감 전 건수 상위 중분류 3개로 대신했다. 홈 응답(`today`)에 분야별 건수를 더할지 백과 정한다.
- (2026-12-10, FR-BID-01.34 중 발견) 「✦ AI 분석」 `UiAiButton`은 `--accent-strong` 바탕에 흰 12px 굵은 글자라 대비가 약 4.1:1로 4.5:1에 못 미친다. 홈 가입 버튼은 01.34에서 `--accent-deep`(5.9:1)으로 맞췄다. AI 버튼 바탕을 바꿀지(베벨 · 01.32 모양과 함께) 정해야 한다.
- (2026-12-10, FR-MATCH-02.5 중 발견) 맞춤 공고 탭(`/recommended`)은 1920×1080에서 한 쪽 8줄 + 쪽 넘김이 한 화면에 들지 않는다 (쪽 넘김 아래 끝 1420px, 1280은 1386px). 바꾸기 전 develop도 같다 — 조건 상자·탭·건수 줄이 목록 위 자리를 차지한다. FR-BID-02.25 「8줄 한 화면」이 맞춤 탭에도 해당하는지 정하고, 해당하면 조건 상자를 접거나 줄 높이를 다시 본다.
  - → 12/10 예진 결정(바꾼다): #1342(FR-BID-03.19)에서 바탕을 `--accent-deep`(5.9:1), 마우스 올림을 새 토큰 `--accent-deeper`(7.7:1)로. 베벨 그림자는 그대로.
- (2026-12-10, FR-FOLLOW-03 `/req` 중 정함) 기관 팔로우 버튼은 회사 `FollowButton`을 넓히지 않고 새 `AgencyFollowButton`으로 만든다 (03.9). 로그인 복원 중 · 늦은 응답 버리기 · 로그인 이동 주소가 두 곳에 같은 규칙으로 있으니, 둘을 합칠지 나중에 정한다.
- (2026-12-10, FR-FOLLOW-03 `/req` 중 발견) 관심 기업 「팔로잉」 탭(FOLLOW-01.6)에서 취소한 뒤 다른 탭에 갔다 오면 줄이 목록 처음 값으로 다시 그려져 「팔로잉」으로 보인다 (서버는 취소됨). 03.10 「관심 기관」 탭은 목록 값도 바꾸기로 했으니 회사 탭도 맞출지 정한다.
- (2026-12-10, FR-FOLLOW-03.10 `/req` 중 정함) 「MM/DD 팔로우」는 늘 월·일만 쓴다. 해가 바뀌면 작년 날짜와 올해 날짜가 같아 보이니, 그때 연도를 붙일지 정한다.

## 방지은

| 날짜 | 발견한 작업 ID | 내용 | 종류 (버그/개선/기능/설계) | 처리 |
|---|---|---|---|---|
| 2026-11-30 | FR-DATA-02.1 | 공고 검색(FR-BID-02)에서 최신 차수가 취소인 공고를 숨길지 「취소됨」으로 보여 줄지 정해지지 않았다 (`features.md`·06·와이어프레임에 없음). 조각은 둘 다 된다. FR-BID-02 `/req` 때 정한다 (#81 예진 리뷰) | 설계 | |
| 2026-11-30 | FR-DATA-02.1 | MySQL `utf8mb4` 기본 정렬은 대소문자를 구분하지 않아 소문자 공고번호(`r26bk…`)도 행이 나오지만 H2 테스트에서는 안 나온다. 공고번호 입력 검사(FR-BID-03)에서 정할 때 참고 (#81 예진 리뷰) | 설계 | |
| 2026-11-30 | FR-DATA-04.2 | `CleanedBidNotice`의 `Boolean isRenotice` 칸 이름이 01.4 저장(MyBatis `#{isRenotice}`·`is_renotice`)에서 제대로 매핑되는지 01.4 케이스에서 확인 (#70 reviewer 제안) | 개선 | |
| 2026-11-30 | FR-DATA-01.4 | upsert의 `VALUES(칼럼)`은 MySQL 8.0.20부터 deprecated (동작·경고만). `INSERT … AS new … UPDATE col = new.col` 문법으로 옮길지는 H2 MySQL 모드 지원을 확인한 뒤 정한다 (#48 reviewer 제안) | 개선 | |
| 2026-11-30 | FR-DATA-01.4 | (처리) 11/30 "`CleanedBidNotice`의 `Boolean isRenotice` 칸 이름이 01.4 저장에서 제대로 매핑되는지" (FR-DATA-04.2 줄) → 01.4 케이스 1이 `is_renotice` true 저장을 확인해 풀림 (#84 예진 리뷰) | 개선 | 처리 |
| 2026-11-30 | #90 | FR ID가 없는 백엔드 공통 코드(공통 응답·예외, `global/`)를 만들 브랜치 종류가 `conventions.md` 3장에 없다. `chore/`는 「설정·하네스」라 훅이 「기능 코드는 고치지 않는다」고 알리고, `feature/`는 커밋 훅이 FR ID를 요구한다. 이번에는 `chore/90-common-response` + `chore: … (#90)`로 했다. 규칙을 정할지는 하네스 담당(김예진, D-43) | 설계 | |
| 2026-11-30 | #90 | `GlobalExceptionHandler`가 Spring 상태 오류를 `HttpStatus.valueOf(…)`로 바꾸는데, 표준에 없는 상태 코드가 오면 `IllegalArgumentException`이 난다 (현실적으로 드묾). `HttpStatus.resolve` 폴백으로 바꿀지 (#90 reviewer 제안) | 개선 | |
| 2026-11-30 | FR-BID-01 | (처리) 11/28 "`close_at` NULL 공고가 목록·D-day·마감 임박에서 어떻게 보일지" → 홈은 마감 임박에서 빼고 오늘 올라온 공고에는 `closeAt: null`로 넣는다 (BID.md FR-BID-01 「정한 것」 7번). 검색·D-day 글자는 FR-BID-02·예진 화면 `/req` | 설계 | 처리 |
| 2026-11-30 | FR-BID-01 | 홈·검색·상세는 07에서 선택 인증인데, 로그인했을 때 카드 `watched`를 채우는 일이 어느 FR에도 없다. 홈은 일단 항상 `false` (BID.md 「정한 것」 10번). FR-USER-02(JWT)·FR-WATCH-01 뒤 어느 FR 몫인지 정할 것 | 기능 | |
| 2026-11-30 | #90 | 입력 오류 목록의 `MissingRequestValueException`에 자식 `MissingPathVariableException`(Spring 기본 500, 서버 매핑 실수)도 들어가 400 `INVALID_INPUT`이 된다. 지금은 경로 변수를 쓰는 곳이 없음. 경로 변수 API가 생기면 500으로 둘지 다시 본다 (#96 리뷰 세션 참고) | 개선 | |
| 2026-11-30 | FR-DATA-03 | `db/dummy-data.sql`의 `collect_log` id 9001(BID·SUCCESS·`range_end=NOW()`, D-36 화면 기준 시각용)이 있으면 초기 적재(03)가 건너뛴다. 시연 DB를 실데이터로 채울 때 9001을 지우는 절차를 OPS-01(배포)에 넣거나, 더미에서 이 행을 뺄지 정한다 (#119 예진 리뷰 1번) | 설계 | |
| 2026-11-30 | FR-DATA-01.5 | `BidCollectRound`에서 SUCCESS 행 INSERT(`insertBidSuccess`)는 try 밖이라, 이것만 실패하면 구간을 담은 ERROR 로그 없이 예외만 나간다 (데이터는 저장됐고 다음 회차가 같은 구간을 다시 받아 upsert로 안전). 운영 추적용으로 INSERT 실패도 구간 로그를 남길지 FR-DATA-05에서 본다 (#49 reviewer 제안) | 개선 | |
| 2026-11-30 | FR-BID-01.4 | 카드 변환 `BidSummary.from(BidNotice)`가 dto에서 domain을 import한다 (#120 리뷰 선택 제안). 변환이 하나뿐이라 두었다. FR-BID-02에서 변환이 늘면 서비스나 별도 매퍼로 옮길지 정할 것 | 설계 | |
| 2026-11-30 | FR-BID-03 | (처리) 11/26 "첨부 `bid_attachment` 저장을 어느 FR에서 할지" → 1차는 저장하지 않고 공고 상세가 최신 차수 `raw_json`에서 읽는다 (FR-BID-03.5, D-54). `bid_attachment`는 1차에서 쓰지 않는다 | 설계 | 처리 |
| 2026-11-30 | FR-BID-03 | (유지) 11/28 "재공고 연결·표시가 어느 FR에도 없다" → 상세(FR-BID-03)에서도 넣지 않는다 (BID.md FR-BID-03 「정한 것」 7번). 화면 요구가 생기면 `isRenotice`·`prevBidNo` 필드 추가로 한다 | 설계 | |
| 2026-11-30 | FR-BID-03 | (처리) 11/30 "소문자 공고번호(`r26bk…`)가 MySQL·H2에서 다르다" → 상세는 서버가 대문자로 바꿔 찾는다 (FR-BID-03.1, D-54 2번). 찜 `POST /api/watches/{bidNo}`(WATCH-01)도 같은 기준이 필요해 예진에게 알린다 | 설계 | 처리 |
| 2026-11-30 | FR-BID-03 | 11/30 "로그인했을 때 `watched` 채우기" 줄에 상세도 더한다: 상세 `watched`는 항상 `false`, `memo`는 항상 `null` (BID.md FR-BID-03 「정한 것」 12번). 채우는 FR은 아직 없다 | 기능 | |
| 2026-11-30 | FR-BID-03 | `bid_attachment` 테이블·03-ERD·`db/dummy-data.sql`의 첨부 행이 1차에서 쓰이지 않는다. 03-ERD·`schema.sql` 한 줄 정리는 FR-BID-03.5에서, 테이블을 지울지는 2차 전에 정한다 | 설계 | |
| 2026-11-30 | FR-DATA-01.6 | `BidCollectSchedulerTest` 1번이 cron 문자열을 리터럴로 비교하고 2~4번은 테스트 안 `CRON` 상수를 쓴다. 같은 값이 두 번 있어 상수 하나로 합칠 것 (#50 reviewer 제안, Red 뒤라 이번엔 안 고침) | 개선 | |
| 2026-11-30 | FR-DATA-01.6 | 이 PC에서 JVM attach가 멈추면 Mockito(inline) 자기 attach에서 테스트가 끝없이 기다린다. `build.gradle` test에 mockito-core를 `-javaagent`로 넣으면 attach 없이 돈다 (Mockito 5 권장 방식). 팀 빌드 설정이라 넣을지 정할 것 | 설계 | |
| 2026-11-30 | FR-DATA-03.1 | `InitialLoadRangeCalculator`와 01.1 `CollectRangeCalculator`가 `KST` 상수(`ZoneId.of("Asia/Seoul")`)와 「KST 지금, 초 버림」 계산을 각각 둔다. 시각 계산이 더 늘면 한곳(예: 공통 시각 도우미)으로 모을지 정할 것 (#115 reviewer 제안) | 개선 | |
| 2026-11-30 | FR-DATA-03.2 | `InitialBidLoader`는 `started_at`과 03.1 구간 계산이 시계를 따로 읽어, 실제 시계가 분 경계를 넘는 순간이면 `started_at`(14:00:59)과 `range_end`(14:01)가 1분 어긋날 수 있다 (수용 기준 「같은 시각에서 정한다」, 테스트는 고정 시계라 통과). 정기 수집은 `range_end`만 써서 데이터 빈틈은 없음. 계산기가 기준 시각을 받게 할지 FR-DATA-05에서 본다 (#116 reviewer 제안, 지은 11/30 안 바꿈) | 개선 | |
| 2026-11-30 | FR-DATA-03.3 | 배포에서 켤 플래그 두 개(`collect.schedule.enabled`=`COLLECT_SCHEDULE_ENABLED`, `collect.initial-load.enabled`=`COLLECT_INITIALLOAD_ENABLED`)와 「더미 `collect_log` 9001 행을 지운 뒤 초기 적재 켜기」 순서를 OPS-01(배포) `/req` 체크리스트에 넣는다. 처음 켤 때는 「초기 적재 완료」 로그를 본 뒤 시연한다 (적재 중에도 포트는 열려 있고 기준 시각은 비어 있음, #155 예진 리뷰) | 설계 | |
| 2026-11-30 | FR-BID-02.1 | 공고 칸 목록(SELECT 칼럼)이 `BidNoticeMapper.findLatestByBidNo`·`HomeBidMapper.noticeColumns`·`BidSearchMapper.find` 세 곳에 중복이고, `BidSearchReader`가 `TodayBidReader.KST`를 가져다 쓴다 (02.1 리뷰 리팩터링 제안). 공용 `<sql>` 조각·KST 상수 위치로 합칠지 FR-BID-02·03이 끝난 뒤 정한다 | 개선 | |
| 2026-11-30 | FR-BID-02.2 | `BidSearchCondition.sort`가 null이면 `BidSearchMapper.xml`의 `sort.name()`에서 NPE. 빈 값·생략 → `LATEST` 바인딩은 FR-BID-02.7에서 보장할 것 (02.2 리뷰 범위 밖) | 버그 | |
| 2026-11-30 | FR-BID-02.2 | 표시 금액 조각 `displayPrice`가 금액순 정렬식에서 두 번 펼쳐진다 (02.2 리뷰 리팩터링 제안). FR-BID-02.4 예산 필터에서 같은 조각을 쓸 때 한 번 더 볼 것 | 개선 | |
| 2026-11-30 | BUG-169 | 사전규격 Client(FR-DATA-09)를 만들 때 조달청 JSON 오류 응답의 맨 바깥이 `response`가 아닌 `nkoneps.com.response.ResponseError`로 오는 모양(07 실측)을 `G2bBidClient`와 같이 처리한다. 같은 포털이라 같을 가능성이 크다 (#169 bug-investigator) | 개선 | |
| 2026-12-01 | BUG-172 | 사전규격 API(`getPublicPrcureThngInfoServc`, FR-DATA-09)도 조회 기간 한도(입찰공고는 7일 미만, 11/30 실측)가 있는지 `/req FR-DATA-09` 때 실측한다. 있으면 `BidListCollector`의 6일 창 나누기를 같이 쓴다 (#172 bug-investigator) | 설계 | |
| 2026-12-01 | FR-BID-03.2 | test-writer가 Red 테스트를 넘기기 전에 `spotlessApply`를 돌리지 않아, Green 때 서식만 바뀌어 「Red 이후 테스트 변경」 커밋이 따로 생긴다 (02.2 d3d0c0b·03.2 e75c8b0). test-writer 지침에 「Red 전 spotlessApply」 한 줄을 넣을지 하네스 담당(예진)과 정할 것 | 개선 | |
| 2026-12-01 | FR-USER-02.1 | `JWT_SECRET`(UTF-8 32바이트 이상)이 없으면 앱이 시작되지 않는다 (수용 기준대로). 그런데 설정 안내가 D-55·USER.md뿐이고 `.env.example`이 없다. 예진 님 로컬 실행·OPS-01 배포 때 넣을 곳(안내 문서·`.env.example`)을 정할 것 (02.1 리뷰 범위 밖) | 개선 | |
| 2026-12-01 | FR-USER-01 | 11/26 「탈퇴 이메일 재가입」(설계) → FR-USER-01 `/req`에서 1차는 **허용 안 함**(중복 409)으로 정함. 허용(탈퇴 때 이메일을 `deleted_{id}@…`로 바꾸기 등)은 USER-05 `/req`에서 다시 정한다 | 설계 | |
| 2026-12-01 | FR-USER-01 | 이메일 중복 확인 API에 호출 제한이 없어 가입 여부를 대량 조회할 수 있다 (가입 409로도 드러나는 구조). 호출 제한(IP별 등)은 1차 범위 밖 | 개선 | |
| 2026-12-01 | FR-USER-01 | 가입 때 회사·회원은 저장됐는데 그 뒤 Refresh 행 저장이 실패하면 5xx지만 회원은 남는다 (로그인으로 들어갈 수 있음). 안내 문구·재시도는 1차 범위 밖 | 개선 | |
| 2026-12-01 | FR-BID-02.4 | `BidSearchMapper` `count`·`find` 파라미터가 8개로 늘었다 (02.5에서 분류·협상이 더해지면 10개). 조건 객체(서비스가 계산한 값을 담은 record)를 통째로 넘길지 02.5 때 다시 본다 (02.4 리뷰 제안) | 개선 | |
| 2026-12-01 | FR-USER-02.3 | 공개 규칙 `GET /api/bids/*`(공고 상세)가 07의 보호 API `GET /api/bids/recommended`(MATCH-01, 인증 ✅)까지 열어 준다. MATCH-01 구현 때 `SecurityConfig`에서 `/api/bids/recommended`를 `/api/bids/*`보다 앞에 `authenticated()`로 둘 것 (02.3 리뷰 범위 밖) | 버그 | |
| 2026-12-01 | FR-USER-02.3 | 지금 CORS 설정이 없다 (개발은 Vite 프록시). 배포(OPS-01)에서 CORS를 켜면 preflight(OPTIONS)가 `/api/**` 기본 차단에 걸려 401이 되지 않게 Security `cors()`·OPTIONS 허용을 같이 넣을 것 | 개선 | |
| 2026-12-01 | FR-USER-02.4 | `refresh_token`의 만료 행·탈퇴(INACTIVE) 회원 행은 재발급이 지우지 않아 쌓인다 (재발급은 읽기만, 02.4 빈틈 질문). 만료 행 정리(주기 삭제 등)는 1차 범위 밖, 탈퇴 회원 행 삭제는 USER-05 탈퇴 때 | 개선 | |
| 2026-12-01 | FR-BID-02.7 | `BidSearchCondition`(FR-BID-02.1)이 Lombok `@Setter`를 써서 `backend/CLAUDE.md` 「`@Setter`는 쓰지 않는다」와 어긋난다. 테스트가 setter로 조건을 만들어 바꾸려면 02.1~02.5 테스트까지 고쳐야 한다. 생성자·빌더로 바꿀지 정한다 (02.7 test-writer 발견) | 개선 | |
| 2026-12-01 | FR-USER-02.3 | 앱 시작 로그에 `Using generated security password` 경고가 나온다 (Spring Security 기본 `UserDetailsService`가 메모리 계정을 만든다). JWT만 쓰니 쓰이지 않지만 로그 소음·오해 거리라, 빈 `UserDetailsService` 등록이나 자동 설정 제외로 끌 것 (12/01 초기 적재 리허설에서 발견) | 개선 | |
| 2026-12-01 | FR-USER-01.4 | Refresh 쿠키(`refresh_token`)에 `Secure`·`SameSite`가 없다. 로그인(02.2)·가입(01.4)이 같은 `AuthController.loginResponse`를 쓰고 로그아웃 지우기 쿠키도 같다. 지금은 Vite 프록시로 같은 출처라 문제없지만, 배포(OPS-01, HTTPS·CORS) 전에 세 곳을 같이 정할 것 (#226 예진 리뷰 참고) | 개선 | |
| 2026-12-01 | FR-USER-05 | 탈퇴 회원의 이메일·이름을 INACTIVE 행에 그대로 두어 같은 이메일로 재가입이 막힌다 (USER-01 정한 것 5번, D-62 5번). 개인정보보호법의 파기 의무와 실제 서비스(탈퇴 때 익명화 → 재가입 허용, 또는 일정 기간 뒤 파기)에 맞춰 파기·재가입 허용을 배포(OPS-01) 전에 정한다. 남은 Access 즉시 차단·비밀번호 틀림 횟수 제한도 같이 본다 | 개선 | |
| 2026-12-01 | FR-BID-02.10 | (확인 필요) Axios 1.x 기본 직렬화가 쿼리 값의 `[`·`]`를 인코딩하지 않고, 내장 Tomcat은 기본 설정에서 쿼리의 `[`·`]`를 400으로 막을 수 있다. 「[긴급]」처럼 대괄호가 든 검색어가 공통 응답이 아닌 400이 될 수 있음. 로컬에서 `curl -i 'http://localhost:8080/api/bids?keyword=[a]'`로 확인 뒤, 맞으면 `http.js` `paramsSerializer` 또는 Tomcat `relaxedQueryChars` 중 어디서 고칠지 정해 fix 이슈로 (#237 리뷰) | 버그 | |
| 2026-12-01 | FR-BID-02.19 | `ZoneId.of("Asia/Seoul")`이 `ClockConfig`·`CollectRangeCalculator`·`InitialLoadRangeCalculator`·`TodayBidReader`·`BidCategoryService`에 따로 있다. 공용 KST 상수(예: `global/`)로 모을지 정한다 (02.19 refactorer 발견) | 개선 | |
| 2026-12-01 | FR-BID-02.10 | (처리) 위 「Axios `[`·`]` → Tomcat 400 확인 필요」 줄 → 문제 없음: Axios 1.21.1은 쿼리 값의 `[`·`]`를 `%5B`·`%5D`로 인코딩한다 (예진 12/1 실제 요청 확인, #248 backlog 줄). fix 이슈 만들지 않음 | 버그 | 처리 |
| 2026-12-01 | FR-BID-02.19 | (#258 예진 리뷰 참고) `BidCategoryServiceTest` 1·3번은 건수 많은 쪽이 이름도 앞서(`SW`<`sw`, X<Y) 「건수 많은 표기·대분류」 규칙을 이름순만 쓰는 코드로 바꿔도 통과한다. 「sw 2 · SW 1 → sw」, 「Y 3 · X 1 → Y」 케이스를 더하면 규칙이 고정된다 | 개선 | |
| 2026-12-01 | FR-MATCH-01 | `SecurityConfig`의 `GET /api/bids/*` 공개 규칙이 앞으로 만들 `GET /api/bids/recommended`(로그인 필요)까지 공개로 연다. MATCH-01에서 `recommended`를 공개 규칙보다 앞에 `authenticated()`로 둔다 (`/api/bids/categories`가 이 규칙에 기대니 규칙은 남긴다. #295 예진 지적, 지은 확인) | 버그 | |
| 2026-12-01 | FR-BID-02.18 | BID.md FR-BID-02 「범위 밖」 첫 줄(「분류 선택지 목록 API (정한 것 18번), 금액순 방향 선택, …」) 중 분류 선택지 목록 API는 02.18~02.20으로 만들었다. 그 줄 바로 아래에 「- → 분류 선택지 목록 API는 02.18~02.20에서 만듦 (D-61)」 한 줄을 덧붙인다. 줄을 지우거나 취소선을 긋지 않는다 (같은 줄의 나머지 항목은 아직 범위 밖) (#266 리뷰) | 개선 | |
| 2026-12-01 | FR-USER-02.2 | `member/dto/MemberRow`(회원 DB 행, 비밀번호 해시 포함)가 bid의 「DB 행은 `domain/`」 선례(`BidNotice`·`CleanedBidNotice`)와 어긋난다. `backend/CLAUDE.md` 패키지 규칙(controller·service·mapper·dto)에 `domain/` 자리가 없어 TDD 사이클마다 따로 정한 탓 (02.2 implementer가 선례를 확인하지 않음, reviewer도 못 짚음). 규칙에 「DB 행·도메인 값은 `domain/`」을 넣을지 예진과 정하고, 정하면 USER-05 PR(#263·#265) 머지 뒤 `MemberRow`를 옮긴다 (지은 12/01) | 설계 | |
| 2026-12-02 | FR-DATA-09.1 | `G2bPreSpecClient`·`G2bPreSpecClientConfig`가 공고 `G2bBidClient`·`G2bClientConfig`의 복사본이다 (파싱·XML 오류·키 가리기·타임아웃 조립, 정한 것 5번으로 일부러 복사). DATA-09가 끝나면 공통 파서·요청 조립으로 합치고, 같이 `CollectLogMapper` BID·PRE_SPEC 메서드도 `jobType` 하나로 합친다. 리뷰 제안: `DEFAULT_BASE_URL` 상수를 클래스 맨 위로 | 개선 | |
| 2026-12-02 | FR-MATCH-01 | `WATCH.md` 66행(정한 것 27번) 「백엔드에 `PreSpecSummary`·사전규격 조회 코드는 아직 없다」가 지금과 다르다 (`prespec/dto/PreSpecSummary`가 있음). 기록 파일이라 고치지 않고 적어 둔다 (`/req FR-MATCH-01` 점검). | 개선 | |
| 2026-12-02 | FR-MATCH-01.2 | `match/service/RecommendedBidReader`의 LIKE 특수 글자 처리(`escapeLike`, `!` 이스케이프)와 키워드 단어 나누기가 검색 `bid/service/BidSearchReader`의 private 함수와 같은 규칙의 복사본이다. 둘 다 쓰는 공통 함수로 뺄지 정한다 (#381 reviewer 제안, BID 코드를 건드려 미적용) | 개선 | |
| 2026-12-02 | FR-DATA-09.5 | `PreSpecCollectRound`·`PreSpecRangeIngestor`·`PreSpecCollectScheduler`가 공고 `BidCollectRound`·`BidRangeIngestor`·`BidCollectScheduler`와 거의 같다 (7일 보정·`PRE_SPEC` 쿼리만 다름, `KST`·`LOOKBACK_DAYS` 상수도 겹침). 사전규격 쿼리가 `bid/mapper/CollectLogMapper`(`resources/mapper/bid/`)에 같이 있다. 09.1 줄의 공통화 때 함께 합치고 매퍼 위치를 정한다 (09.5 구현·리뷰 제안) | 개선 | |
| 2026-12-02 | FR-DATA-09.6 | `InitialPreSpecLoader`·`InitialPreSpecLoadRunner`도 공고 `InitialBidLoader`·`InitialLoadRunner`와 같은 모양이다 (이력 판정 메서드·결과 타입·플래그만 다름). 바로 위 09.5 줄의 공통화 때 같이 합친다 (09.6 구현 보고) | 개선 | |
| 2026-12-02 | FR-DATA-09.5 | (처리) 위 11/30 FR-DATA-01.6 「`build.gradle` test에 mockito-core를 `-javaagent`로」 → #377로 넣음 (12/02 같은 멈춤이 네 번 재발, 트러블슈팅 12/02 기록) | 개선 | 처리 |
| 2026-12-02 | FR-DATA-05.5 | (처리) 위 11/30 FR-DATA-01.5 「SUCCESS 행 INSERT만 실패하면 구간을 담은 ERROR 로그가 없다」 → 05.5에서 SUCCESS 기록 실패도 구간을 담은 ERROR 로그를 남긴다 (행은 RUNNING으로 남음, 정리는 05.8) | 개선 | 처리 |
| 2026-12-02 | FR-DATA-05.7 | `PreSpecCollectRound`의 이력 기록 부분(RUNNING → SUCCESS·FAILED, 기록이 실패할 때의 ERROR 로그·suppressed)이 공고 `BidCollectRound`와 줄 단위로 같다. 05.9(초기 적재 이력)까지 끝난 뒤 위 09.5 줄의 공통화 때 같이 합칠지 정한다 (05.7 리뷰 제안) | 개선 | |
| 2026-12-02 | FR-DATA-05.6 | 결과 타입의 옛 인자 수 생성자(새 칸을 0으로 채움: `SaveResult`·`IngestResult`·`PreSpecSaveResult`·`PreSpecIngestResult`)를 초기 적재와 기존 테스트만 쓴다. 05.9 뒤 쓰지 않는 것을 공고·사전규격 같이 정리한다. 기존 테스트 줄도 고쳐야 한다 (#423 예진 리뷰) | 개선 | |
| 2026-12-02 | FR-MATCH-01.6 | 맞춤 사전규격 조회 테스트에 관심 키워드의 `%`·`_` 글자와 제외 키워드의 대소문자 무시가 없다 (`RecommendedPreSpecReaderTest`는 제외 `%`·관심 대소문자만). 공고와 같은 `KeywordWords`·같은 SQL 모양이라 급하지 않다. 한 건씩 더한다 (#422 예진 참고) | 개선 | |
| 2026-12-02 | FR-MATCH-01.2 | (#392 예진 리뷰 참고) 위 「`RecommendedBidReader`의 LIKE 특수 글자 처리·키워드 단어 나누기가 검색과 같은 규칙의 복사본」 줄은 나누는 기준이 다르다: 검색은 `BlankText.isBlank`(전각 공백 포함), 맞춤 `KeywordWords`는 일반 공백 한 칸이다. 저장할 때 정리돼 지금은 결과가 같다. 공통 함수로 합칠 때는 검색 쪽 기준을 쓴다 | 개선 | |
| 2026-12-02 | FR-MATCH-01.4 | (#405 예진 리뷰 참고) `RecommendedBidSummary.from`이 `BidSummary.from`과 같은 매핑(협상 여부 판정 포함)을 한 번 더 가지고 있다. 검색 카드에 칸이 늘거나 판정이 바뀌면 맞춤 카드도 같이 고친다. 그때 검색 카드를 감싸는 모양으로 바꿀지 정한다 | 개선 | |
| 2026-12-02 | FR-MATCH-01.5 | (처리) 위 12/01 FR-USER-02.3·FR-MATCH-01 두 줄 「`GET /api/bids/*` 공개 규칙이 `/api/bids/recommended`까지 연다」 → 01.5에서 `recommended`를 공개 규칙보다 앞에 인증 필요로 두었다 (#408) | 개선 | 처리 |
| 2026-12-02 | FR-DATA-05.9 | 이력 기록 부분(RUNNING → SUCCESS·FAILED, 기록이 실패할 때의 ERROR 로그·suppressed)이 `BidCollectRound`·`PreSpecCollectRound`·`InitialBidLoader`·`InitialPreSpecLoader` 네 곳에서 같은 모양이다. DATA-05 구현이 끝났으니 위 05.7 줄과 함께 따로 작은 PR로 합칠지 정한다. 그때 호출·저장·건너뜀·신규·변경 합산도 결과 타입의 메서드로 옮길지 본다 (05.9 리뷰 제안 2건) | 개선 | |
| 2026-12-02 | FR-DATA-05.9 | `CollectLogMapper`의 `insertBidSuccess`·`insertPreSpecSuccess`(XML 포함)를 쓰는 곳이 없어졌다. 위 줄과 함께 지운다 (DATA-05 「범위 밖」) | 개선 | |
| 2026-12-02 | chore #451 | (처리) 위 12/02 FR-DATA-05.7 줄과 FR-DATA-05.9 두 줄(이력 기록 네 곳 합치기·결과 합산 메서드, 안 쓰는 매퍼 메서드 삭제) → #451 | 개선 | 처리 |
| 2026-12-02 | chore | PR 체크 목록이 길다: 「MM 알림」·「리뷰 의견 답글」이 PR을 열 때와 리뷰가 달릴 때 한 줄씩 생기고, 「MM 알림 / conflicts」는 건너뛴 줄로 남는다. 속도·비용 문제는 없지만 진짜 실패가 묻힌다. 1차가 끝난 뒤 라벨과 답글 확인을 합치고 건너뛴 줄을 따로 뺀다 (12/02 결정, D-67 장치는 그대로) | 개선 | |
| 2026-12-02 | NFR-03 | 실제 데이터(`bid_notice` 47,326행, 로컬 MySQL 8.4, 앱과 같은 PC)로 잰 응답 시간: 기본 검색(마감 전 7,190건) 0.2~0.4초, **마감 지난 공고 포함 검색(38,943건) 2.0~3.0초**(정렬 3가지 모두, 5번씩), 분류 목록 `GET /api/bids/categories` 약 1.0초, 홈 0.1초, 맞춤 공고 0.2~0.3초, 맞춤 사전규격 0.1초. 목표치를 정하고(NFR-03) 느린 둘은 `EXPLAIN`부터 본다. 원인은 아직 보지 않았다 | 개선 | |
| 2026-12-03 | FR-USER-03.5 | 대표 확인(`!"OWNER".equals(role)` → 403 「대표만 수정할 수 있어요」)이 `CompanyConditionService`와 `CompanyProfileService`에 똑같이 있다. 역할 상수나 공통 확인으로 묶을지 (구성원이 생기는 2차 USER-07에서 같이 보면 좋다) | 개선 |  |
| 2026-12-03 | FR-USER-03.6 | Swagger 요약·예시가 없는 API가 있다 (`backend/CLAUDE.md` 「모든 API는 Swagger에 요약·예시를 단다」): `RegionController` 1개, `CompanyController` 3개(프로필 조회, 조건 조회·저장), `MemberController` 4개, `PlanController` 2개(#489 전 develop 기준). 발표·시연 전에 한 번에 채울지 | 개선 |  |
| 2026-12-03 | FR-USER-08.4 | `PasswordResetTokenService.findLastIssuedAt`(08.1)과 매퍼의 `findCreatedAtByMemberId`는 쓰는 곳이 없다. 60초 확인을 SQL 하나로 해서 필요 없어졌다. 08.1 수용 기준·테스트 5번과 함께 지울지 | 개선 |  |
| 2026-12-03 | FR-USER-08.4 | 재설정 메일 발송에 실패한 뒤 토큰 지우기까지 DB 오류로 실패하면 503이 아니라 500이 나가고, 토큰 행이 남아 60초 동안 429가 난다 (수용 기준에 없는 경우, 리뷰 발견). 지우기 실패는 로그만 남기고 503을 유지할지 | 개선 |  |
| 2026-12-03 | FR-USER-08.5 | 비밀번호를 바꾸는 순간(05.4·08.5) 옛 비밀번호로 로그인하던 요청이 있으면, 비밀번호 확인은 통과한 뒤라 Refresh 행이 삭제보다 늦게 저장돼 그 기기의 로그인이 남을 수 있다 (리뷰 발견, 코드로만 봄). 로그인에서 저장 직전에 비밀번호 해시를 다시 확인할지 | 개선 |  |
| 2026-12-03 | FR-USER-09.5 | 개발용 더미(`dummy-data.sql`)의 탈퇴 회원 9004에 `withdrawn_on`이 없다 (#565 리뷰). 비어 있으면 지우지 않아 문제는 없지만 탈퇴한 회원의 실제 모양과 다르다. 앱을 켤 때 지워지지 않게 실행한 날의 하루 전(KST)을 넣는다 | 개선 |  |
| 2026-12-03 | OPS-01.1 | (처리) 지은 12/03 「Refresh 쿠키(`refresh_token`)에 `Secure`·`SameSite`가 없다」(12/01 FR-USER-01.4) → 늘 `SameSite=Lax`, 배포에서는 `Secure`도 (#590, D-82 3번). CORS는 화면과 API가 같은 주소라 켜지 않는다 | 개선 | |
| 2026-12-04 | NFR-03 | (처리) 지은 12/02 「마감 지난 공고 포함 검색 2.0~3.0초, 분류 목록 약 1.0초」 → 배포 서버에서는 8.3~8.8초, 3.4~4.1초였다. 원인은 MySQL 메모리 기본값 128MB였고, 512MB로 늘려 0.5~0.7초, 약 0.25초가 됐다 (#580). 로컬 MySQL 설정은 바꾸지 않았다 | 개선 | 처리 |
| 2026-12-04 | FR-BOARD-01.2 | 제목·본문에 NBSP(U+00A0)나 제로폭 공백(U+200B)만 넣어도 201이라 빈 제목처럼 보이는 글이 생길 수 있다. 줄 구분 문자(U+2028)와 세로 탭도 「한 줄」 검사를 통과한다 (#634 리뷰). BOARD.md 정한 것 7번대로 지금은 막지 않는다. 실제로 생기면 `PostInputValidator` 한 곳에서 막는다 (쓰기·고치기가 같이 씀) | 개선 |  |
| 2026-12-04 | FR-BOARD-01.2 | 제목 이모지 100개 **저장**은 H2가 UTF-16으로 세어 자동 테스트가 없다 (#634 리뷰). 12/04 MySQL 8.4.11에서 확인했다 (TDD 기록 「결과」). 제목 길이 검사나 `post.title` 칸을 바꾸면 MySQL에서 다시 확인한다 | 개선 |  |
| 2026-12-04 | FR-BOARD-02.2 | 검색어를 낱말로 나누고 `%`·`_`·`!`를 바꾸는 코드가 공고 검색(`BidSearchReader`)과 글 목록(`PostListService`)에 거의 같게 있다. 한쪽만 고치면 검색 규칙이 달라진다. 검색 규칙을 바꿀 때 한 곳으로 묶는다 | 리팩터링 |  |
| 2026-12-04 | FR-DATA-07.1 | `G2bLimitClient`·`G2bLimitClientConfig`도 공고 `G2bBidClient`·`G2bClientConfig`와 같은 읽는 코드·타임아웃 조립을 가진다 (정한 것 15번으로 일부러 복사). 위 12/02 FR-DATA-09.1 줄의 공통화 때 셋을 같이 합친다 (07.1 리뷰 제안) | 개선 | |
| 2026-12-04 | FR-DATA-07.1 | 공고 `G2bBidClient`와 사전규격 `G2bPreSpecClient`도 ① 서비스키가 공백뿐이면 부르기 전에 막지 못하고(`isEmpty()`) ② 키를 가리는 `mask`를 지워도 통과하는 테스트만 있다. 지금 키가 새는 곳은 없다. 제한 Client는 #662에서 고쳤으니 같은 방식(`isBlank()`, 메시지에 키가 든 `IOException` 케이스)으로 고친다. 위 12/04 FR-DATA-07.1 공통화 때 같이 해도 된다 (예진 #662 리뷰 참고 1·2) | 개선 | |
| 2026-12-04 | FR-BOARD-04.3 | 댓글도 NBSP(U+00A0)만 보내면 201이라 빈 댓글처럼 보인다 (#688 리뷰). 위 FR-BOARD-01.2 줄과 같은 원인(`strip()`이 공백으로 보지 않음)이니 글과 댓글(`PostInputValidator`·`CommentInputValidator`)을 함께 고친다 | 개선 |  |
| 2026-12-05 | FR-DATA-07.6 | `배포.md`의 「제한 수집을 올리기 전에」 절은 아직 해 보지 않은 절차다. 배포 서버에서 테이블 만들기·CHECK `ALTER`·초기 적재를 실제로 한 뒤 걸린 시간·호출 수·행 수를 채우고 「아직 안 해 봄」을 지운다. 함께 볼 것: `BID_LIMIT` SUCCESS 뒤 지역·면허 행이 **둘 다 0이 아닌지**(면허 6일 창은 실측 없음, 한쪽이 `00` 0건이면 SUCCESS로 남아 정한 것 16번으로는 「제한 없음」이 된다), 지역·면허 이름 최대 길이. compose에서 기본으로 켜지니 가능하면 `main`에 올리기 전에 로컬에서 한 번 돌린다(배포하는 날은 피함) (07.6 리뷰, 예진 #726 리뷰 참고 3) | 문서 |  |
| 2026-12-05 | FR-DATA-07.4 | `LimitSaver.saveKind`가 지역·면허를 한 메서드로 다루려고 인자 8개(람다 포함)를 받아 읽기 어렵다. 종류별 두 메서드로 나누고, 건수 묶음(`Counts`)과 필수값 없는 행 WARN의 「목록 순번」 문구도 함께 정리한다 (07.4 리뷰 제안, 지은 님이 PR 뒤로 미룸) | 리팩터링 |  |
| 2026-12-05 | FR-DATA-07.4 | 순번이 빈 행이 섞여 통째로 건너뛴 공고 차수(8-1)가 **처음 온 차수**면 행이 0개라, 회차가 SUCCESS일 때 정한 것 16번으로는 「제한 없음」과 구별되지 않고 DB에는 어느 공고였는지 남지 않는다 (WARN 로그뿐). 처음 오는 차수는 온 행만 저장하는 방법도 있다. FR-BID-06 `/req` 때 정한다 (예진 #724 리뷰 참고 1) | 설계 |  |
| 2026-12-05 | FR-DATA-07.4 | **차수만 빈 행**은 8-1에 걸리지 않고 필수값 없는 행으로 건너뛰어, `A/000`에 서울·경기가 있을 때 `[A/000 순번1 서울, A/차수 없음 순번2 경기]`가 오면 `A/000`이 서울 1행으로 줄어든다. 샘플에는 이런 행이 없다. 8-1처럼 그 공고번호의 차수를 모두 안 바꿀지 정한다 (예진 #724 리뷰 참고 2) | 설계 |  |
| 2026-12-05 | FR-DATA-07.5 | 칸 길이를 넘는 제한 행(지역 이름 101자, 면허 이름 301자 등)이 하나라도 오면 그 회차가 FAILED이고 다음 회차도 같은 시작부터 받아 계속 FAILED다 (40일 뒤에는 구간 끝이 「시작 + 31일」에 고정). 초기 적재(07.6)에서 오면 같은 구간에서 매번 FAILED라 성공 이력이 생기지 않아 2시간 회차도 건너뛴다. 공고·사전규격 수집에는 영향 없음, 실측 최대 20자·36자. 생기면 로그의 칸을 `ALTER TABLE`로 늘리고 `docker compose restart app`으로 푼다. 07.6 리허설에서 최대 길이를 확인하고, 행 단위로 건너뛸지는 그때 정한다 (예진 #725 리뷰 참고 1, #726 참고 2) | 설계 |  |
| 2026-12-05 | FR-REVIEW-01.3 | 공고 검색 `BidSearchMapper.find`가 홈의 카드 칸 조각 `HomeBidMapper.noticeColumns`와 같은 27칸을 따로 풀어 써서, 카드 칸을 더하면 두 곳을 함께 고쳐야 한다 (기관 상세는 조각을 include함). 검색이 조각을 쓰게 바꿀지 (01.3 리뷰 범위 밖 발견) | 리팩터링 |  |
| 2026-12-05 | FR-REVIEW-02.1 | 본문 JSON이 깨지면 Spring이 서비스보다 먼저 400을 내서, 탈퇴한 회원의 남은 Access로 깨진 본문을 보내면 401이 아니라 400이다. 정한 것 21번 「입력이 틀려도 401」은 칸 값 오류에만 맞는다. 게시판 쓰기도 같을 것 (확인 필요) | 설계 |  |
| 2026-12-05 | FR-REVIEW-02.1 | 별점 `2147483648`(int 넘음)·`-1`·`[]`는 코드로 400 별점 문구임을 확인했지만 테스트가 없다. 고치기(02.3) 테스트에 함께 넣을지 | 테스트 |  |
| 2026-12-05 | FR-REVIEW-06.1 | 리뷰 글 저장(02.1)의 `strip()`은 NBSP(U+00A0)를 공백으로 보지 않아, NBSP만 든 글이 빈 글로 거절되지 않고 저장될 수 있다. 06.1 `summaryLine`도 NBSP·전각 공백은 줄이지 않는다 (정한 것 7번 문구대로). 둘 다 `\p{Z}`까지 공백으로 볼지 (06.1 리뷰 범위 밖 발견, 확인 필요) | 설계 |  |
| 2026-12-05 | FR-PRESPEC-01.5 | 07 명세 1차 API 표에 「사전규격 목록·상세 ✏️ (정할 것) DATA-09」 행이 남아, 2차 표의 `GET /api/pre-specs/{preSpecNo}` 행·「사전규격 상세」 절과 안내가 겹친다. 1차 행을 「목록은 맞춤 사전규격, 상세는 2차 표」로 고칠지 정한다 (01.5 Green 범위 밖 발견) | 문서 |  |
| 2026-12-05 | FR-PRESPEC-01.3 | `@MybatisTest`는 `MyBatisConfig`(databaseId)를 불러오지 않아, 매퍼 XML의 `_databaseId == 'h2'` 분기(`FORMAT JSON` 등)가 꺼진 채 돈다. 매퍼로 `raw_json`을 저장하는 다른 H2 매퍼 테스트도 JSON이 문자열로 두 번 감싸질 수 있다. 공통 설정(테스트용 메타 애너테이션 등)으로 켤지 정한다 (01.3 Green에서 발견) | 테스트 |  |
| 2026-12-05 | FR-PRESPEC-01.1 | `PreSpecFinderMapperTest`가 `rawJson().contains(번호)`만 확인해 `raw_json`이 두 번 감싸져 저장돼도 통과한다. 객체로 읽히는지(`startsWith("{")` 등) 확인을 더할지 (01.3 Green에서 발견) | 테스트 |  |
| 2026-12-05 | FR-AI-01.1 | AI 서버 테스트에서 Starlette가 「TestClient에 httpx 대신 httpx2를 설치하라」는 지원 중단 경고를 낸다. 지금은 동작에 문제없음. FastAPI·Starlette 버전을 올릴 때 개발용 라이브러리를 바꿀지 | 설계 | |
| 2026-12-05 | FR-AI-01.1 | 내부 키 `AI_INTERNAL_KEY`에 영문·숫자 밖 글자가 있으면 헤더 디코딩(latin-1) 차이로 늘 401이 된다. 01.11 runbook에 「키는 영문·숫자로 만든다」 한 줄 | 작업 | |
| 2026-12-05 | FR-AI-01.5 | 옮긴 사전규격 RAG `prespec_rag/providers.py`의 오류 안내가 아직 「.env에 GMS_KEY」라고 말한다. AI 서버는 환경변수(compose)로 받으니 문구를 고칠지 | 작업 | |
| 2026-12-05 | FR-AI-01.5 | `prespec_rag/docs/설계문서.md`에 뺀 `index_meta.py`·`prespec_items.json`·재공개 계산 설명이 남아 있다. 예진 원본 설계 기록이라 그대로 둘지, 「AI 서버로 옮기며 뺌」 한 줄을 붙일지 (예진과) | 설계 | |
| 2026-12-05 | FR-AI-01.5 | 어댑터 테스트는 원본 `rag_graph.ask`를 가짜로 바꿔, 실제 LangGraph 노드 안에서도 `ContextVar`의 사업 정보가 보이는지는 테스트가 안 본다 (리뷰 에이전트가 동시 30개로 손으로 확인만 함). 가짜 LLM·검색으로 그래프를 한 번 도는 테스트를 더할지 (#806 리뷰 참고 1) | 테스트 |  |
| 2026-12-07 | FR-AI-01.4 | 공고 흐름의 「공통 규정」(전체 공고의 계약예규 PDF 모음)을 뺐다(정한 것 37). 지체상금·계약보증금 같은 일반 예규 질문이 약하면 DB에서 최근 공고 전체 첨부를 읽어 공통 규정 풀을 되살린다. | 기능 | |
| 2026-12-07 | FR-AI-01.4 | 공고 흐름은 HWP 공고서를 읽지 않는다(정한 것 39). 두 흐름 공통 모듈(정한 것 2번 backlog)을 만들 때 `prespec_rag/doc_loader.py`의 HWP·HWPX 읽기와 제목 위치를 함께 쓴다. | 기능 | |
| 2026-12-07 | FR-AI-01.4 | `bid_rag/prompts/p3_answer.txt` 규칙 7과 `retriever.Evidence.label()`에 「공통 규정」 문구·분기가 남아 있다(옮긴 원본 테스트 `tests/bid_rag/test_answer.py`가 써서 01.4에서는 못 지움). 프롬프트 결과를 한 번 보고 함께 정리. | 개선 | |
| 2026-12-07 | FR-AI-01.4 | 다른 공고 두 질문이 동시에 색인될 때(Chroma 공유 컬렉션 동시 add·delete)를 검증하는 테스트가 없다. 01.8 작업자 3개 동시 처리 때 한 번 본다. | 개선 | |
| 2026-12-07 | FR-AI-01.4 | 공고 흐름 색인 기록 `collect_log.json`은 프로세스 메모리에 올려 저장한다. uvicorn 워커를 여러 개 띄우면 경합하므로 01.11 배포에서 워커 1개로 두고 문서에 적는다. | 설계 | |
| 2026-12-07 | FR-AI-01.4 | 공고 첨부 내려받기가 DB의 첨부 URL 호스트를 제한하지 않는다. 나라장터 도메인만 허용하면 SSRF를 막는다 (수용 기준에 없음). | 개선 | |
| 2026-12-07 | FR-AI-01.6 | `AiClient`의 응답 120초 제한(`JdkClientHttpRequestFactory.setReadTimeout`)은 응답 헤더까지만 걸린다. AI 서버가 헤더 뒤 본문을 보내다 멈추면 끝없이 기다릴 수 있다. 지금 AI 서버는 한 번에 보내 가능성은 낮다. 01.8 작업자 자리가 새지 않게 하려면 본문 읽기에도 제한을 둔다. | 개선 | |
| 2026-12-07 | FR-AI-01.11 | (#812 예진 리뷰 참고, PRESPEC 세션이 넘김) pytest CI 잡에 테스트 시간 제한을 건다. 금액 정규식 수정(BUG-811)을 되돌리면 `tests/prespec_rag/test_amounts.py`가 실패하지 않고 멈춘다. `pytest-timeout`은 새 라이브러리라 01.11 때 결정한다. | 설계 | |
| 2026-12-07 | FR-AI-01.11 | (#812 예진 리뷰 참고) 금액 정규식이 원자 그룹 `(?>…)`을 써서 Python 3.11 이상이 필요하다. 01.11 Dockerfile·CI의 Python을 README 기준 3.12로 맞춘다. 3.10 이하면 `re.error`로 서버가 안 켜진다. | 설계 | |
| 2026-12-07 | FR-AI-01.8 | 작업자가 질문을 `RUNNING`으로 가져간 직후 일꾼 풀이 거절하면(앱 종료 중 등) 그 질문이 `RUNNING`에 남아, 그 회원은 서버를 다시 켤 때까지(01.12 복구) 새 질문에 429를 받는다. 대기 줄 제한이 없어 거의 없다. 거절 시 `FAILED`로 바꾸면 막힌다. | 개선 | |
| 2026-12-07 | FR-PRESPEC-02.1 | 끝 공백 없는 `- [ ]` 줄은 `- ` 표시로 잡혀 항목 `"[ ]"`이 된다 (`- [ ] `는 버림). LLM이 드물게 내는 모양이라 그대로 두고, 화면에서 보이면 케이스를 더할지 (#796 리뷰 참고 2) | 테스트 | |
| 2026-12-07 | FR-NOTI-01.6 | 맞춤 새 공고 알림이 2시간마다 회사마다 맞춤 결과를 100개씩 끝까지 읽는다 (정한 것 19). 회사·맞춤 건수가 많아져 느려지면 맞춤 매퍼에 「이 공고 번호들 안에서만」 조건을 더한다 (맞춤 코드 변경이라 수용 기준도 바꿔야 함). | 개선 | |
| 2026-12-08 | FR-BID-06.6 | 자격 설명의 재시도 루프가 LLM 호출 오류(네트워크·시간 초과)도 2번 한도에 넣어, `make_llm` 자체 재시도(`LLM_RETRIES`)와 곱해지면 최악엔 호출이 늘어난다. 실패 로그(`log.exception`·`log.warning`)도 `call_json`과 달리 없다. 운영 로그를 보고 필요하면 고친다 (06.6 ② 리뷰). | 개선 | |
| 2026-12-08 | FR-BID-06 | 지역제한이 「공고서참조」인 공고(R26BK01771591, 12/08 나라장터 확인)는 지역 제한 행이 안 올 수 있어 서버 판정이 「제한 없음 → 충족」으로 나올 수 있다. 실데이터에서 얼마나 되는지 세어 보고, 많으면 「확인 필요」로 바꿀지 정한다. | 설계 | |
| 2026-12-08 | FR-BOARD-01.12 | `docs/산출물/02-유스케이스-다이어그램.md` 46행 S-12 「카테고리(자유·질문·공고 이야기)」가 옛 분류 그대로다. 01.12 수용 5번 대상(schema·07·ERD·Swagger) 밖이라 이번에 안 고침. 산출물 정리 때 「질문·정보 공유·입찰 후기·자유」로 (01.12 리뷰) | 개선 | |
| 2026-12-08 | FR-USER-10.4 | 더미 해시 상수(`DUMMY_HASH`)가 `AuthService`와 `GoogleLinkService`에 같은 값으로 두 번 있다 (10.5 `PasswordlessMemberTest`도 문자열을 복사함). #966(10.5)·10.4 PR이 모두 머지된 뒤 `AuthService`의 패키지 공개 상수 하나로 모은다 (10.4 리뷰 제안 1, AuthService 충돌 피하려고 미룸) | 개선 | |
| 2026-12-08 | FR-USER-10.4 | 위 더미 해시 상수 모으기를 할 때 `GoogleLinkService`가 회원 없음·비밀번호 없음에서 `passwordEncoder.matches(…, DUMMY_HASH)`를 한 번 부르는지 보는 테스트도 더한다 (10.5 `PasswordlessMemberTest`의 스파이 방식). 지금은 401 결과만 봐서 그 줄이 지워져도 통과한다 (#977 예진 리뷰 참고 1) | 개선 | |
| 2026-12-08 | BUG-989 | 사전규격 질문(`prespec_rag/rag_graph.py` 81행)은 LLM이 빈 답을 주면 「사전규격 문서에서 확인되지 않습니다」로 DONE이 된다. 빈 답을 실패(FAILED)로 볼지 AI.md에서 먼저 정한다 (BUG-989 조사). | 설계 | |
| 2026-12-08 | BUG-989 | 준비할 것(`app/checklist.py` `to_checklist`)은 LLM 답이 `##` 섹션 모양이 아니어도 항목이 모두 빈 200이 나가 DONE이 된다. 모양이 깨지면 실패로 볼지 PRESPEC-02에서 정한다 (BUG-989 조사). | 설계 | |
| 2026-12-08 | BUG-989 | 공고 질문(`bid_rag/graph.py` 39~40행)은 근거가 없으면 「근거 없음」 답으로 DONE이 된다. 지금은 「없음」 정책으로 보이지만 실패와 구분되는지 AI.md에 한 줄 적는다 (BUG-989 조사). | 개선 | |
| 2026-12-08 | BUG-989 | `bid_rag/graph.py`의 `ANSWER_FAILED` 상수는 이제 코드에서 안 쓰이고 `tests/bid_rag/test_answer.py` import·주석만 쓴다. 다음에 그 테스트를 손댈 때 같이 지운다 (BUG-989 리뷰). | 리팩터링 | |
| 2026-12-08 | FR-FOLLOW-01.10 | 게시판 글 목록(`PostListService`)의 page·size 검사가 새 `follow/service/PageParams`와 같다. 나중에 `PageParams`로 합칠 수 있다 (동작 같음). | 리팩터링 | |
| 2026-12-08 | FR-FOLLOW-01.9 | 회사 카드 Swagger 예시 JSON이 컨트롤러 `@Operation`과 07에 두 번 적혀 있다. 하나를 고치면 다른 쪽도 같이 고쳐야 한다 (01.9 리뷰 제안, 지은 님이 이번엔 안 하기로). | 리팩터링 | |
| 2026-12-08 | FR-FOLLOW-01.9 | `CompanyCardService`의 「보는 사람이 팔로우 중인지」 판단을 작은 private 메서드로 빼면 읽기 쉽다 (01.9 리뷰 제안, 동작 같음). | 리팩터링 | |
| 2026-12-08 | FR-FOLLOW-01.9 | 회사 카드가 카드 줄과 면허 이름을 쿼리 두 번으로 읽는다. 느려지면 하나로 합친다 (01.9 리뷰 제안). | 개선 | |
| 2026-12-08 | FR-FOLLOW-01.10 | 회사 글·리뷰·팔로워 서비스의 「ACTIVE 회원이 있는 회사인지 → 아니면 404」 확인이 01.9 카드와 같다. 공통 메서드 하나로 합칠 수 있다 (01.10 리뷰 제안). | 리팩터링 | |
| 2026-12-08 | FR-PRESPEC-02.9 | 「이번 답 근거엔 규격서가 없지만 DB에 그 사업 규격서 청크가 있음」에서 m≥1이면 「일부만 반영」 문구가 나오는 경로는 테스트가 없다 (`vs.count`를 0으로 가짜 처리, 리뷰어가 코드로만 확인). `unreadable_notice`가 청크 있음으로 `""`을 돌려주는 경우를 넣은 테스트 하나 (리뷰 제안) |
| 2026-12-08 | FR-PRESPEC-02.10 | `PrespecAdapter.checklist`가 「읽힌 규격서 있음」을 `"일부만 반영" in docNotice` 글자로 판정하고, 테스트도 02.9 문구를 복사해 써서 `PARTIAL_NOTICE`가 바뀌면 500 대신 조용히 200이 된다. 판정을 `rag_graph.PARTIAL_NOTICE` 기반 함수로 모으고 테스트는 상수를 쓰게, 같이 「실패 문서」 판정(`rag_graph`·`doc_index` 두 곳)도 한 함수로 (리뷰 제안) |
| 2026-12-08 | BUG-1027 | 조달청(`G2bClientConfig`·`G2bLimitClientConfig`·`G2bPreSpecClientConfig`)·구글(`GoogleClientConfig`) 클라이언트도 `HttpClient.newBuilder()` 기본값(HTTP/2)이라, 주소를 평문 `http://`(가짜 서버·로컬 설정 등)로 바꾸면 같은 h2c 업그레이드 문제가 생길 수 있다. 지금은 모두 https라 영향 없음 | 작업 | |
| 2026-12-08 | FR-AI-02.1 | AI 서버 프롬프트 `render`는 넣는 값(`fields`·자격 입력)에 `{{x}}` 모양 글자가 있으면 `KeyError`로 500 `AI_FAILED`가 된다 (`summarize`·`qualify` 같은 한계, 정보는 안 샘). 값 안의 `{{`를 그대로 두게 고치기 (리뷰 제안) | 버그 | - |
| 2026-12-08 | FR-AI-02.4 | 요약 스케줄러는 `AI_SUMMARY_ENABLED` 기본 켜짐이라 앱을 올리면 1분 뒤부터 AI 서버 `/summary`를 부른다. 12/11 릴리스 때 runbook(`docs/runbook/배포.md`)에 「AI 서버(02.1) → `bid_summary` 테이블(02.3) → 앱」 순서를 한 줄 적는다 (순서가 틀려도 앱은 죽지 않고 WARN만) | 개선 | |
| 2026-12-08 | - | `deploy/deploy.sh`가 1/4에서 `git checkout`으로 자기 자신을 바꿔도 그 실행은 옛 내용으로 돈다 (12/08 `build ai` 빠짐). checkout 뒤 바뀌었으면 새 `deploy.sh`로 다시 실행(`exec`)하게 할지. 지금은 runbook 10단계 「두 번 돌린다」로 우회 | 작업 | |
| 2026-12-08 | FR-AI-01 · FR-PRESPEC-02 | 배포 화면 가시성 2건을 예진 님께 전달함 (12/08): ① AI 답변이 마크다운 글자(`**`·`-`)째로 보임 (`ChatPanel.vue` `pre-wrap`) ② 준비할 것 항목이 「무엇·어떻게」가 섞인 긴 문장. 추천은 ① 화면이 굵게·목록·제목만 직접 그리기 ② 프롬프트로 「무엇 — 어떻게」 한 줄 + 화면이 ` — ` 앞을 굵게. ②에서 프롬프트 안을 고르면 서버 세부 하나(지은) | 개선 | |
| 2026-12-08 | FR-PLAN-06.3 | 기존 찜 API(찜·해제·메모·목록)와 체크리스트 API(02.1~02.5)는 탈퇴 회원의 남은 Access를 막지 않는다 (06.3 탈퇴 401 테스트가 주소 생기기 전 404였음, 서비스에 `findActiveInfoById` 검사 없음). 06.3 담기만 `WatchChecklistService`에서 401. 맞추려면 각 서비스에 검사를 넣거나 필터에서 거르는 결정 필요. |
| 2026-12-09 | FR-BOARD-03 · FR-BID-04 | `/req`에서 범위 밖으로 둔 것: ① 글 목록에 붙인 공고 표시·`bidNo`로 거르기 (BOARD-02 응답·목록 화면이 바뀜) ② 사전규격도 글에 붙이기 ③ 재공고(새 번호)로 연결 따라가기 ④ 글 하나에 공고 여러 개 ⑤ 공고 상세 관련 글 더 보기·쪽 넘기기. 3차 후보 | 기능 | |
| 2026-12-09 | FR-BOARD-03.2 | 글 하나 읽기(`PostMapper.findById`)에 공고 LEFT JOIN을 붙여 글 삭제·고치기·댓글 쓰기·댓글 목록도 JOIN을 한 번 더 탐 (동작 같음). 느려지면 카드 조회를 따로 떼기 | 리팩터링 | |
| 2026-12-09 | FR-AI-06.1 | AI 서버 중복 3곳(기존 함수를 고치지 않는 규칙 5a 때문에 둠): `TargetReader._to_target`이 `read_bid`의 첨부 만드는 코드를 복사, `BidAdapter._setup_fetcher`가 `_setup`의 `DocFetcher(...)` 생성과 같음, `/change-note` 핸들러가 `/summary` 등의 `finish`·`invalid` 틀과 같음. 합치는 리팩터링 | 리팩터링 | |
| 2026-12-09 | FR-AI-06.1 | 06.1 수용 기준 「실제 모델은 `/tdd` 중 한 번 돌려 본다」를 못 함 (GMS 키는 `.env`에만 있어 Claude가 읽지 않음). 06.3 연결 뒤 지은 님 PC에서 한 번 돌려 보기 | 확인 | |
| 2026-12-09 | FR-AI-06.4 | `BidChangeNoteRound`와 `BidSummaryRound`(AI-02.4)가 같은 틀(쉬는 차수 맵·쪽 반복·결과 분기)이다. 둘이 안정된 뒤 공통으로 묶기 | 리팩터링 | |
| 2026-12-09 | BUG-1183 | 조달청 호출 클라이언트 3개(`G2bClientConfig`·`G2bLimitClientConfig`·`G2bPreSpecClientConfig`)도 JDK `HttpClient` 버전을 정하지 않아 기본 HTTP/2다. 구글처럼 닫힌 h2 연결 재사용으로 시간 초과가 나는지는 확인 안 함 (서버 로그에서 수집 `HttpTimeoutException`을 먼저 볼 것) | 설계 | |
| 2026-12-09 | BUG-1183 | `GoogleClient`의 「구글 호출 실패」 로그가 예외 클래스 이름만 남겨 연결·읽기 시간 초과를 가리지 못함 (메시지도 남기면 원인 찾기가 쉬움) | 개선 | |
| 2026-12-09 | FR-BID-01.22 | 배포 서버 바뀐 공고 해설(FR-AI-06) 5건을 보니 날짜 쓰는 형식이 섞인다(`2026-12-09 18:00` · `2026년 12월 16일 19:00` · `12월 10일 17시`). AI 서버 해설 프롬프트에 날짜 형식 한 줄을 넣으면 맞출 수 있다 | 개선 | |
| 2026-12-10 | FR-NOTI-04.4 | 알림 API(`NotificationController` 목록·안 읽은 수·읽음·설정 보기·켜기·끄기)에 Swagger 설명이 하나도 없다. 켜기·끄기는 본문을 원문 글자로 받아 문서에 `string`으로만 보인다. 다른 컨트롤러(`WatchController` 등)처럼 `@Operation`·본문 예시를 알림 API 전체에 한 번에 다는 것 (07 명세에는 예시 있음) | 개선 | |
| 2026-12-10 | FR-NOTI-04.4 | 켜기·끄기 본문 `{"enabled":true} xx`처럼 JSON 뒤에 글자가 붙어도 Jackson 기본 설정이라 통과한다 (요구사항에 없는 경계) | 개선 | |
| 2026-12-10 | FR-NOTI-04 | 맞춤 새 공고(`MATCH_NEW`)를 끈 회원도 맞춤 조회(01.6)는 돈다. 저장 때 걸러져 결과는 맞지만 조회가 낭비다 | 개선 | |
| 2026-12-10 | FR-USER-10.13 | 구글(10.3)·네이버(10.13) 가입 응답 `member.role`을 `MEMBER`로 바꿔도 테스트가 통과한다 (DB 역할만 봄). 두 가입 테스트에 「응답 `member.role`이 `OWNER`」 한 줄씩 더하기 (#1330 예진 참고) | 테스트 | |
| 2026-12-10 | FR-USER-07 | 대표가 탈퇴하는 순간 같은 회사 초대 코드로 가입이 겹치면 「대표는 INACTIVE, 구성원은 ACTIVE」인 회사가 생길 수 있다 (가입 끝에 대표 ACTIVE 다시 확인하거나 대표 행 잠금). 대표 넘기기도 없어 손으로 고쳐야 한다 | 설계 | |
| 2026-12-10 | FR-USER-07 | 초대 코드 막 넣기 횟수 제한이 없다 (32^8이라 맞히기는 어렵지만 가입 API로 계속 시도 가능) | 개선 | |
| 2026-12-10 | FR-USER-07.1 | 07 명세 `PATCH /api/members/me` 행이 「위와 같은 모양」이라고 적었지만 바로 위 `GET` 행은 이름 수정 응답에 `hasPassword`·`memberType`이 없다고 해 서로 어긋난다 (USER-10.5 때부터) | 문서 | |
| 2026-12-10 | FR-FOLLOW-03.7 | 기관 새 공고 알림 SQL은 `bid.created_at` 인덱스가 없고 기관 코드를 `CAST(… AS BINARY(80))`로 비교해 코드 인덱스를 못 쓴다. 지금은 4시간분 공고·팔로우 수가 작아 괜찮지만, 커지면 `bid(created_at)` 인덱스나 `bid_notice.demand_agency_code`를 `utf8mb4_bin`으로 바꾸는 것을 검토 | 개선 | |
| 2026-12-10 | BUG-1306 | 분류 건수 서비스가 조건이 없으면 `countByCategory`, 있으면 `countByFilter`로 가른다(기존 목 테스트 호환용, SQL은 하나). 갈래를 없애려면 `BidCategoryServiceTest` 목 설정을 바꿔야 한다. 검색(`BidSearchRequest`)·분류(`BidCategoryFilterRequest`) 요청의 금액·마감일 범위·길이 `@AssertTrue` 3개가 겹친다. 둘 다 동작은 같다 (BUG-1306 리뷰 제안, 지은: 지금은 안 함) | 개선 | |
| 2026-12-10 | FR-USER-10.14 | 네이버·구글 잇기의 「ACTIVE 회원만」이 상태 검사와 저장 SQL(`insertNaverIfActive`·구글 같은 구조) 두 겹이라 한 겹을 지워도 테스트가 통과한다. 「저장 SQL만으로 탈퇴 회원에 행이 안 생긴다」·「앞 검사 없이 UNIQUE만으로 409」 테스트를 한 줄씩 더하기 (#1331 리뷰 참고) | 테스트 | |
