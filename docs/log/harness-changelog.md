# 하네스 변경 이력

하네스(`CLAUDE.md`, `.claude/`, `docs/conventions.md`, 훅)를 바꿀 때 한 행. **왜**(어떤 실수를 막으려고)를 쓴다. 하네스는 두 사람 다 고치고 상대가 리뷰한다 (D-60, 11/27~12/01은 예진 담당 D-43).
행 추가만 한다 (`merge=union`). 2026-11-24 이전 기록은 노션 「AI 개발 기록」에서 옮겨 왔다.

| 날짜 | 무엇을 | 왜 (어떤 실수를 막으려고) | 담당 |
|---|---|---|---|
| 2026-10-20 | TDD 단계별 에이전트 분리, Red 커밋 + 리뷰어 변조 검사, `.env`·보호 브랜치 차단 | AI가 테스트를 고쳐 통과시키는 것, 비밀값 유출 | 방지은 (Claude) |
| 2026-10-20 | `/req`(팀이 정한 FR 쪼개기), `/issue`·`/pr` + github-manager, `.github` 템플릿 | AI가 요구사항을 지어내는 것. 이슈·PR은 초안 승인 후에만 | 방지은 (Claude) |
| 2026-10-20 | 의사결정 규칙 (대안 3개 + 장단점 + 추천) | AI가 혼자 정하거나 선택지를 하나만 내미는 것 | 방지은 (Claude) |
| 2026-10-20 | `/fix` + bug-investigator, `/sample-api`, `/troubleshoot` | 샘플이 없어 멈춤, 버그를 추측으로 고침, 트러블슈팅 누락 | 방지은 (Claude) |
| 2026-10-20 | 경량화: spec-planner 삭제, refactorer 선택, AI 작업 로그는 `/pr`에서만 | 2인·MVP 규모에 비해 무겁고 사용량이 큼 (`/tdd` 호출 5→3회) | 방지은 (Claude) |
| 2026-10-20 | `docs/conventions.md` + 커밋 형식 훅, 모든 push 확인 창 | 기록 형식이 사람마다 다름, Claude가 혼자 push | 방지은 (Claude) |
| 2026-11-06 | push 차단 훅 `guard-push.sh` | deny 패턴이 `-u origin main`·`HEAD:main`·인자 없는 push를 못 잡음 | 방지은 (Claude) |
| 2026-11-06 | 커밋 훅 실행 권한, 제목 길이를 글자 수로 | Mac·Linux에서 훅이 꺼져 있음, 한글을 바이트로 셈 | 방지은 (Claude) |
| 2026-11-06 | 영역 라벨 제거 | 영역이 6→12개로 늘어 라벨과 어긋나 `/issue`가 멈춤 | 방지은 (Claude) |
| 2026-11-06 | 작업 범위 장치 (규칙 + backlog, 작업 알림 훅, 커밋 ID 검사, reviewer 범위 검사) | Claude가 이슈 밖 코드를 고치거나 확장 설계를 함 | 방지은 (Claude) |
| 2026-11-24 | 지침 200줄·`CLAUDE.md` 한 줄 100자, 결정 반영(스택·develop·merge commit), 상위 FR 원본 = 작업 현황 | 지침이 길어져 놓치는 것, 문서끼리 어긋난 원본 표기 (PR #3) | 방지은 (Claude) |
| 2026-11-24 | 에이전트별 모델 지정, Red 커밋 = 테스트 + 빈 껍데기, 구현 기록을 노션 → `docs/log/` | 비싼 모델로만 돌아 사용량 과다, Red 커밋만 받으면 빌드 안 됨, 팀원이 노션에 못 써서 기록 누락 | 방지은 (Claude) |
| 2026-11-24 | `/tdd --fast`(케이스 표만 승인), `/ui` 화면 스킬 + implementer·reviewer 프론트 모드, 머지 후 브랜치 자동 삭제 | 1차 5일 일정에 승인 대기가 많음, 프론트 작업이 하네스 밖, 머지된 브랜치가 쌓임 | 방지은 (Claude) |
| 2026-11-24 | `backend/CLAUDE.md`·`frontend/CLAUDE.md` 분리 (루트는 공통·백프론트 약속만) | 루트가 200줄에 닿아 스택 규칙을 더 넣을 수 없음, 백엔드 규칙이 프론트 작업에 섞임 | 방지은 (Claude) |
| 2026-11-24 | `/now`(할 일 요약)·`/decide`(결정 일괄 처리)·`/doctor`(환경 점검) 스킬 | "지금 할 일"·결정 질문을 매번 손으로 요청, 클론한 PC에서 훅·gh·git 사용자 설정이 빠짐 | 방지은 (Claude) |
| 2026-11-24 | PR #4 리뷰 반영: 새로고침 토큰 복구·CORS 약속, `/ui` 목 데이터 기준, reviewer 기록 파일 예외, `/troubleshoot` 커밋 브랜치, Mac gh 설치, 작업 로그 ID 생략 | F5 시 로그아웃, 목 규칙 모순, 스킬끼리 반려, develop에 커밋 갇힘 (예진 리뷰) | 방지은 (Claude) |
| 2026-11-24 | PR #5 리뷰 반영: 「노션 연결」 표에 WBS·일정 링크, `/doctor` Mac gh 설치 | `/now`가 WBS를 검색으로 찾아야 함, Mac 설치 안내 없음 (예진 리뷰) | 방지은 (Claude) |
| 2026-11-24 | `CLAUDE.md` 노션 참조 정리: 노션은 읽기 전용 보관함, 기록·결정·FR 원본은 레포 `docs/` (D-01·D-07 반영) | CLAUDE.md가 D-01 뒤에도 노션에 쓰라고 안내해 기록 위치가 어긋남. 스킬·에이전트·템플릿은 backlog대로 따로 정리 | 방지은 (Claude) |
| 2026-11-24 | 하네스의 노션 참조 정리: `/now`·`/decide`·`/req`·`/issue`·`/doctor`·`/ui`·`/sample-api`, analyst·github-manager, 이슈 템플릿, conventions 1·8장, README를 `docs/features.md`·`decisions.md` 기준으로. `features.md` 1차 목표의 "사전규격 연결"(D-09와 충돌) 수정 | D-01 뒤에도 스킬이 노션에 쓰려다 실패, `/now`가 지운 「노션 연결」 표를 참조 | 방지은 (Claude) |
| 2026-11-24 | 노션 API 확인 기록·지침을 `docs/api-notes.md`·`docs/project-guide.md`로 옮기고, `CLAUDE.md` 「문서 지도」 + "노션은 보지 않는다". 에이전트·스킬 근거를 레포 md로 (D-12) | 예진 PC에서는 노션을 못 읽어 `/sample-api` 등이 근거를 못 찾음 | 방지은 (Claude) |
| 2026-11-24 | `CLAUDE.md` 한 줄 100자 제한 삭제 (지침 파일 200줄 제한만 유지) | 줄 길이까지 맞추느라 문장이 어색하게 쪼개짐 (지은 요청) | 방지은 (Claude) |
| 2026-11-24 | PR #9 리뷰 반영: 「정할 것」 답변 규칙을 팀 지침에서 뺌(개인 설정으로), `/ui`·`frontend/CLAUDE.md`의 노션 읽기 → 사람에게 받기, 기록 규칙 "기존 기록(표의 행·결정 항목)", D-11 번호 겹침 → D-12, JWT D-13 | 답변 끝 정리가 사람마다 달라 두 번 붙음. "노션 보지 않기"와 "노션 읽기"가 함께 있었음 (예진 리뷰) | 방지은 (Claude) |
| 2026-11-24 | 작업 로그: PR당 한 행 → 작업자마다 하루 한 행 (그날 마지막 PR에, `/pr` 7단계) | PR마다 기록 커밋이 번거롭고, 두 PR이 같은 표에 동시에 줄을 넣으면 GitHub에서 충돌한다 (`merge=union` 무시, 트러블슈팅 11/24). 하루 한 행은 충돌을 줄인다 (없애지는 못함). D-11 | 김예진 (Claude) |
| 2026-11-24 | develop(PR #8) 머지 충돌 해결, D-14 반응형 결정 반영 (`features.md` NFR-02, `frontend/CLAUDE.md`) | PR #8·#9가 같은 줄과 D-11 번호를 함께 써 충돌. 리뷰 4번(PC 웹만)과 팀 결정(반응형)이 달라 결정으로 남김 | 방지은 (Claude) |
| 2026-11-24 | 공용 `docs/status.md`·날짜별 공용 일지는 두지 않는다. 지금 상황은 `/now`, 그날 한 일은 `work-log.md` 한 행 (D-15). `status.md`의 결정 대기·할 일은 backlog로 옮김 | 둘이 같은 파일을 통째로 다시 쓰면 충돌·덮어쓰기, 진행 상태 원본이 GitHub와 둘 (PR #7 handoff 지적과 같음) | 방지은 (Claude) |
| 2026-11-25 | `docs/decisions.md` → `docs/decisions/D-xx.md`(결정 하나당 파일) + 목록 `README.md`. `/decide` 3장과 문서 경로 수정, 목록은 `merge=union` (D-16) | 한 파일이 하루 만에 113줄, 둘이 끝에 추가하면 충돌·번호 겹침 | 방지은 (Claude) |
| 2026-11-25 | 백엔드 Gradle 셋업에 맞춰 `backend/CLAUDE.md` 빈칸(빌드 도구·mapper 위치·테스트 명령·Spotless·Lombok 규칙) 채움 (D-18). 의사결정 표를 오래 가는 결정에만 (D-19) | 셋업 전이라 테스트 명령이 비어 `/tdd`를 못 돌림. 작은 선택까지 표로 물어 결정 대기가 쌓임 | 방지은 (Claude) |
| 2026-11-25 | 세션 시작 훅 `personal.sh` + 사람별 설정 `.claude/people/<GitHub ID>.md`. 첫 줄 이름 목록에 `git config user.name`이 있는 파일만 Claude에게 넣고, 없으면 그 이름을 알려 준다. 예진 파일(답변 끝 할 일 표, 리뷰 코멘트 초안 먼저) (D-17) | 개인 취향이 팀 `CLAUDE.md`에 있으면 상대 Claude에도 적용돼 끝 정리가 두 번 붙음(PR #9), PC 메모리에만 두면 다른 PC에서 빠짐. 같은 사람도 PC마다 git 이름이 달라 파일 이름만으로는 못 찾음 | 김예진 (Claude) |
| 2026-11-25 | 프론트 Vite 셋업에 맞춰 `frontend/CLAUDE.md` 빈칸(스택·실행 명령·구조·테스트 위치·실행 명령·Vuetify 등록·포맷) 채움 (D-20) | 셋업 전이라 테스트 명령이 비어 `/ui`가 컴포넌트 테스트를 못 돌림 | 김예진 (Claude) |
| 2026-11-25 | `backend/CLAUDE.md` 「구조」에 API 경로 규칙(`/api/...`, Controller `@RequestMapping`) 추가 (D-22, #17) | 프론트 Vite 프록시가 `/api`만 백엔드로 넘겨, 첫 API 전에 경로를 맞춰야 함 | 방지은 (Claude) |
| 2026-11-25 | CI `.github/workflows/ci.yml` (PR·develop push마다 백 `test spotlessCheck` + 프론트 `npm ci`·`check`·`test`·`build`), 프론트 `npm run check`(검사만), 루트 `.editorconfig`, chore 이슈 규칙 (`conventions.md` 4장, D-21) (#16) | 리뷰어가 PR마다 직접 빌드해야 했고, PC마다 JDK·에디터 설정이 달라 사람이 실패를 찾음(#13 JDK 26). 할 일이 한 사람의 대화에만 있어 `/now`에 안 보임 | 김예진 (Claude) |
| 2026-11-25 | PR #21 리뷰 반영 (#16): 프론트 `check`는 lint 경고도 실패, CI develop push는 실행마다 그룹을 달리해 머지 커밋마다 끝까지 검사, `/now`가 chore 이슈 제목 끝 `(~MM/DD)`를 기한으로 읽음 (D-21 추가), chore 이슈 `차수:` 라벨은 해당할 때만 | 경고만 있으면 CI가 통과했고, develop 머지가 연달아 일어나면 대기 중인 검사가 취소됨. D-21이 말한 제목 기한 읽기가 `now.md`에 없었음 | 김예진 (Claude) |
| 2026-11-25 | `docs/산출물/` 추가(명세서 1.6 산출물 01~10, 노션 WBS·설계·기획서·발표 내용 옮김). 화면 설계·API 명세 위치를 06·07로 정해 `CLAUDE.md` 문서 지도·`/ui` 0단계를 고침 (D-23) | 개발할 때 WBS·화면·API를 참고할 곳이 없고, `/ui`가 설계 문서 위치를 기다림 | 방지은 (Claude) |
| 2026-11-25 | 방지은 개인 설정 `.claude/people/SarahBang0.md` 추가 (답변 끝 「정하거나 할 일」 표, 정할 것은 AskUserQuestion으로 하나씩) (D-17) | 이 PC 메모리에만 있어 다른 PC·클라우드 세션에서 빠졌다 (11/25 지적) | 방지은 (Claude) |
| 2026-11-25 | 같은 주제의 결정은 `D-xx.md` 하나에 `## 1.` 항목으로 묶는다 (D-25, D-16을 바꿈). `/decide` 3장·`decisions/README.md` 규칙·`CLAUDE.md` 문서 지도·`conventions.md` 8장 문구 수정. 첫 묶음 D-24(API 응답 약속 4개) | 결정 하나당 파일이면 한 주제가 번호 4개·파일 4개로 흩어져 숫자만 보고는 무엇인지 알 수 없다 (지은 지적) | 방지은 (Claude) |
| 2026-11-26 | 결정 파일 이름을 `D-xx-짧은-제목.md`로 (D-01~D-30 이름 변경, README 링크 한 번만 수정), 새 번호는 목록과 열린 PR 번호 중 가장 큰 것 + 1. `/decide`·`conventions.md` 8장·README 규칙 문구 (D-34) | 폴더에 번호만 보여 무슨 결정인지 알 수 없었고, 11/26 하루에 결정 번호가 세 번 겹쳤다 (지은) | 방지은 (Claude) |
| 2026-11-26 | WBS 3·5.1·5.2·7 표에 상태 칸, `/pr` 6a에서 그 PR이 끝내는 행을 `진행 n/m`·`완료 MM/DD`로 고침, `/now`가 기간 지난 미완료 행을 기한 지남으로 보여 줌. `CLAUDE.md`·`conventions.md` 8장에 위치 한 줄 (D-29) | WBS가 손으로만 고쳐져 진행 상황이 반영되지 않고 제출용 WBS가 낡았다 (11/26 요청) | 방지은 (Claude) |
| 2026-11-26 | `/merge-check` 추가: 열린 PR을 develop·서로와 GitHub 방식(`--attr-source`로 union 끔)으로 시험 머지해 충돌 파일·결정 번호 겹침·다음 빈 번호·추천 머지 순서를 보여 줌 (읽기 전용). `CLAUDE.md` 「관리」 줄·스킬 표 (D-35) | 11/25 union 충돌 10번(트러블슈팅 PR #38)과 11/26 결정 번호 겹침 3번(D-29·D-32·D-33, D-31은 PR 전에 알아챔)을 매번 손으로 시험 머지해 확인했고, #36·#37은 서로 동시에 번호를 바꿔 두 번 엇갈렸다 | 김예진 (Claude) |
| 2026-11-26 | `/pr` 6b: PR 만들기 직전에 이 브랜치의 결정 번호를 열린 PR·develop과 다시 비교하고, 겹치면 바꾼 뒤 올림. README 규칙 한 줄 (D-38) | D-34는 고를 때만 확인해 PR을 열 때까지 틈이 있었다. #41(07:24)과 #42(07:27)가 D-36으로 겹침 | 방지은 (Claude) |
| 2026-11-27 | 세부 요구사항 경로 `docs/requirements.md` → 영역별 `docs/requirements/<영역>.md` (`CLAUDE.md`, `/req`·`/issue`·`/pr`·`/tdd`·`/ui`, `requirements-analyst`, `task-reminder.sh`가 ID에서 영역을 읽어 `DATA.md`처럼 알림, 이슈 템플릿, `conventions.md`, README·features·산출물 링크) | 첫 `/req FR-DATA-01`이 `DATA.md`를 만들었는데 하네스는 없는 `docs/requirements.md`를 가리켜 `/tdd`·`/issue`·작업 범위 훅이 수용 기준을 못 찾았다 (PR 초안 때 발견, 11/25 backlog 결정) | 방지은 (Claude) |
| 2026-11-26 | `/ui` 0단계에 "그 화면의 와이어프레임 PNG(`docs/산출물/06-와이어프레임/`)가 있으면 열어서 배치를 본다" 한 줄 (D-31, #19) | `/ui`가 06 표의 글만 읽고 와이어프레임 이미지는 보지 않아, 배치가 그림과 다르게 구현되고 360px 확인(👀)에서야 드러난다 | 김예진 (Claude) |
| 2026-11-27 | `.github/workflows/mm-notify.yml`: PR 열림(Draft 해제 포함)·리뷰 승인·변경 요청·머지, 작성자가 아닌 사람의 댓글·코멘트 리뷰, develop 머지 직후 충돌 PR을 MM 팀 채널로 한 줄씩. 웹훅 URL은 Secret `MM_WEBHOOK_URL`. `CLAUDE.md` 한 줄 (D-41) | 리뷰 부탁·승인·머지·충돌을 매번 말로 전했다 (11/27 하루 PR 7개, 머지 직후 충돌 4번) | 방지은 (Claude) |
| 2026-11-27 | `task-reminder.sh`: BUG 브랜치는 "이슈 #n의 수용 기준까지"로 알림 (FR 브랜치는 그대로 `docs/requirements/<영역>.md`) | 버그의 수용 기준은 요구사항 파일이 아니라 이슈에 있는데 `docs/requirements/<영역>.md`를 가리켰다 (#52 예진 리뷰 5번) | 방지은 (Claude) |
| 2026-11-27 | `mm-notify.yml`: 이벤트를 일으킨 사람의 웹훅으로 보냄 (SarahBang0 → `JIEUN_MM_WEBHOOK_URL`, yejinina → `YEJIN_MM_WEBHOOK_URL`, 없으면 `MM_WEBHOOK_URL`). 충돌 알림은 머지한 사람의 웹훅. `CLAUDE.md` 한 줄 (D-42) | 채널 하나에서 각자가 한 일은 그 사람 이름으로 올라가게 (지은 요청). D-41은 웹훅 하나라 모두 한 사람 이름으로 올라갔다 | 방지은 (Claude) |
| 2026-11-27 | `guard-push.sh`: 올릴 브랜치를 적은 push는 3번 규칙(세션 폴더 브랜치가 main/develop이면 차단)을 건너뜀. `git`과 `push` 사이 전역 옵션(`-C`·`-c`·`--no-pager`·`--work-tree 경로` 등) 뒤의 push도 push로 봄. 명령을 `&&`·`;`·줄바꿈 등으로 나눠 push마다, 따옴표를 푼 인자로 검사. `CLAUDE.md` 「Git 규칙」 한 줄 (D-40) | 메인 폴더가 develop이면 worktree의 chore 브랜치 push가 막혀 사람이 `!`로 push했고(11/26), `git -C 폴더 push origin develop`은 훅을 그대로 통과했다. 3번 규칙을 건너뛰자 따옴표 대상·push 여러 개도 통과해 같이 고침 (#58 예진 리뷰, 시험 49개로 확인) | 방지은 (Claude) |
| 2026-11-28 | `/tdd` 1·5단계·`/pr` 6단계·`CLAUDE.md` 문서 지도·`conventions.md` 8장: 세부마다 TDD 기록 `docs/tdd/<상위 FR>/<세부 ID>.md` (빈틈 질문·케이스 표·결과 한 줄, D-46) | 승인한 케이스 표와 빈틈 질문의 대안·이유가 대화·GitHub PR에만 있어 GitLab 제출물에 빠지는 것 | 방지은 (Claude) |
| 2026-11-28 | `/pr` 9단계·`/issue` 5단계: 승인 뒤 push·PR·이슈 생성은 지휘자가 직접 (D-45), github-manager는 초안만. `backend/CLAUDE.md` 「테스트」: 기본 JDK 25면 `JAVA_HOME` 17 지정·spotless `--rerun-tasks`. `/doctor`: `JAVA_HOME` JDK 버전 점검 | 에이전트의 PR 생성이 자동 권한 검사에 막힌 것, JDK 25에서 spotless가 모든 파일 `NoSuchMethodError`로 깨져 에이전트마다 경로를 알려 줘야 했던 것 | 방지은 (Claude) |
| 2026-11-28 | `/req` 3장·`/tdd` 1단계·`CLAUDE.md`: 빈틈(경계·빈 값·시간대·형식·실패)을 사람에게 질문하며 구체화, 정할 것은 AskUserQuestion으로 바로 고름, 정한 것은 수용 기준에 반영 (D-44) | 케이스 표를 한 번에 승인받아 빈틈이 구현 뒤에 드러나는 것 (FR-DATA-01.1에서 Clock 시간대 빈틈 발견) | 방지은 (Claude) |
| 2026-11-30 | `/doctor` Gradle JDK 점검: `org.gradle.java.home` → `JAVA_HOME`(비면 건너뜀) → `java` 순으로 보고, 25 이상이면 `~/.gradle/gradle.properties` 한 줄 안내. `backend/CLAUDE.md` 「테스트」: `org.gradle.java.home` 권장, macOS·Windows JDK 17 경로 예시 (D-45) | `JAVA_HOME`이 비면 `/doctor`가 `/bin/java`를 찾다 실패했고, macOS 경로 예시가 없었다. `org.gradle.java.home`이면 에이전트가 돌리는 Gradle도 따로 알려 주지 않아도 17을 쓴다 (#72 예진 리뷰) | 방지은 (Claude) |
| 2026-11-27 | 결정 목록 `README.md`를 D-43 줄에서 멈추고 번호는 폴더 파일 이름으로 (`/decide`·`/pr` 6b·`/merge-check`·`/req`·requirements-analyst). backlog를 한 파일 안 사람별 절로 (`/tdd`·`/fix`·`/ui`·`/now`·`/decide`·implementer·reviewer·`task-reminder.sh`). 하네스 담당 예진. `CLAUDE.md`·`README.md`·`conventions.md`·`.gitattributes` 설명 (D-43) | GitHub가 `merge=union`을 무시해 맨 끝에 줄을 붙이는 기록 파일이 동시에 열린 PR끼리 충돌했다 (11/24~27 61번: 결정 목록 26·변경 이력 19·backlog 9). 11/27 하루 develop 머지 15번 | 김예진 (Claude) |
| 2026-11-30 | conventions 8장에 「조사 자료」 행 (`docs/research/`, D-50) | 결정 전 조사(시장·레퍼런스)를 둘 곳이 없어 채팅에만 남거나 산출물에 섞임 | 김예진 (Claude) |
| 2026-11-30 | `frontend/CLAUDE.md` 「규칙」: 응답 처리는 인터셉터 한 곳(`ApiError` 던짐), 안내 문구는 각 화면, 토스트 없음 (`BID.md` 정한 것 30번) | 「에러 안내는 인터셉터 한 곳」 문장을 따라 `/ui`가 공통 토스트를 만들면 화면 안내(「공고를 불러오지 못했어요」)와 겹침 (#97 리뷰 지적) | 김예진 (Claude) |
| 2026-11-30 | `/pr` 6c: 닫는 이슈의 `담당`·`차수` 라벨을 PR에도 붙인다 | PR 라벨이 사람 습관에 따라 달라(지은 PR만 붙음) PR 목록에서 담당·차수로 거를 수 없음 | 김예진 (Claude) |
| 2026-11-30 | `conventions.md` 3장: 이슈가 있는 chore는 `chore/<이슈번호>-<짧은-설명>`, 커밋 `chore: … (#번호)` (D-53) | FR 없는 공통 코드 이슈(#90·#100)의 브랜치 이름이 규칙에 없어 사람마다 다르게 짓는 것 | 김예진 (Claude) |
| 2026-11-30 | `task-reminder.sh`: `chore/<이슈번호>-…`이면 「이슈 #n 작업 브랜치, 범위는 #n의 끝난 기준까지」, 그 밖의 `chore/*`는 그대로 「하네스·설정, 기능 코드는 고치지 않는다」 (D-53 영향). 기능 브랜치 알림의 `$scope까지`·`$id가`를 `${…}`로 (한글 앞에서 변수 이름이 이어 읽혀 「범위는 ��지」로 깨짐) | D-53으로 이슈 있는 chore가 공통 코드를 짜는데, 메시지마다 「기능 코드는 고치지 않는다」가 떠서 규칙과 어긋남 (#113 리뷰 1번, #90 작업 중 실제로 뜸) | 김예진 (Claude) |
| 2026-11-30 | `/pr` 9a: PR을 만든 뒤 **이 브랜치 ID의** TDD 기록 머리말 `PR (미정…)`을 `PR #번호`로 채워 커밋·push (다른 ID 기록은 안 고침. 쌓은 브랜치는 `PR #번호 (#n 위에 쌓음)`, chore 기록 `docs/tdd/chore/…`도 포함, #145 리뷰). `/tdd` 결과 단계: PR 칸은 `(미정)`으로 두고 `/pr` 9a가 채운다 | PR 번호는 `/pr` 9단계에서야 생기는데 채우는 단계가 없어, 11/30 하루에 다섯 번 빠지거나(#118·#143·#144) 다음 브랜치에서 앞 PR 기록을 고침(#120·#123). 리뷰마다 지적·커밋 하나 더 | 김예진 (Claude) |
| 2026-12-01 | `/pr` 6a: WBS 상태 칸은 숫자 없이 `진행 중`(빈칸일 때)·`완료 MM/DD`(그 행 세부 이슈가 모두 닫힐 때)만, 이미 `진행 중`이면 안 고침. `/now`: 📅 행 진행률을 세부 이슈 닫힌 수 / 전체로 계산. `CLAUDE.md`·`conventions.md`·WBS 머리말 맞춤 (D-59) | WBS `진행 n/m` 한 칸을 병렬 PR이 모두 고쳐 매번 충돌 (12/01 #173·#175·#180·#188). 같은 숫자로 고치면 충돌로 안 잡혀 틀린 값이 남음 (#154·#167·#170·#173) | 방지은 (Claude, D-43 예외) |
| 2026-12-01 | D-60: 하네스는 두 사람 다 고치고 상대가 리뷰 (D-43 2번 바꿈). `CLAUDE.md` 작업 방식 3·`conventions.md` 8장·이 파일 머리말 | 지은 세션 둘이 하네스 개선거리를 찾아도 예진에게 넘겨야 해서 반영이 늦음. 예진과 하네스를 같이 맡기로 | 방지은 (Claude) |
| 2026-12-01 | `conventions.md` 5장: 리뷰 판정 기준 (머지하면 잘못된 동작·데이터 → 변경 요청, 취향·나중 일 → 승인+참고, 참고는 이 PR·다음 PR에서 고치거나 backlog+답글, `/tdd`·`/fix` 리뷰 반영 테스트는 새 `test:` 커밋) | #212 데이터 결함(이메일 전각 공백)이 「참고」로 승인됨. 같은 날 다른 리뷰는 어사이니 하나로 변경 요청 → 기준이 사람마다 다름 | 방지은 (Claude) |
| 2026-12-01 | `/tdd`: 예시 값 숫자는 실제로 세기, 「회귀 보호」 케이스는 처음부터 통과 허용 | 01.1 수용 기준 `" abc1234 "` 10자 오타를 Red에서야 찾음. 01.1·01.4에 일부러 넣은 회귀 보호 테스트가 빠른 모드 「처음부터 통과면 멈춤」에 걸림 | 방지은 (Claude) |
| 2026-12-01 | reviewer: 테스트는 `--rerun-tasks`, 쌓은 브랜치는 앞 브랜치 기준으로 범위 검사 | Gradle UP-TO-DATE로 옛 결과를 볼 뻔함, 쌓은 브랜치를 develop과 비교해 남의 변경이 섞여 보임 | 방지은 (Claude) |
| 2026-12-01 | `/pr` 11: 쌓은 브랜치는 앞 PR의 리뷰 반영을 바로 받고, 앞 PR 머지 뒤 develop 대상으로 | #212 리뷰 반영 뒤 그 위 01.2가 develop과 `AuthController` 충돌 | 방지은 (Claude) |
| 2026-12-01 | `/tdd`·`/fix`·`/pr` 테스트 실행 횟수: test-writer·implementer는 이번 테스트 클래스만, 전체는 reviewer 한 번(`--rerun-tasks` 빼기), `/pr`은 그 뒤 코드가 안 바뀌었으면 다시 안 돌림 | TDD 한 번에 전체 600여 개를 implementer·reviewer·지휘자가 3번 돌려 한 사이클이 2~3분 늘었다 (12/01 USER-05.1·05.2). `--rerun-tasks`는 컴파일·포맷까지 다시 하고, UP-TO-DATE는 코드가 같을 때만 떠서 강제 재실행이 필요 없었다 (D-60 reviewer 줄을 바꿈) | 방지은 (Claude) |
| 2026-12-02 | `/sample-api`·`fetch-api-sample.ps1`에 `industry`(나라장터 업종 및 근거법규서비스) 추가 | 회사 프로필의 면허 목록(FR-USER-03.6)을 공식 업종 목록에서 받기 위해 (D-68) | 방지은 (Claude) |
| 2026-12-02 | 영역 라벨을 제목 보고 자동으로 (`area-label.yml`), 손으로 달거나 만들지 않기 (D-67 1번) | 이슈·PR이 430개를 넘어 기능별로 거르기 어려웠다. 11/06에 막았던 이유(두 곳 관리, 라벨 없어 `/issue` 멈춤)는 자동이면 안 생김 | 방지은 (Claude) |
| 2026-12-02 | 리뷰 의견에 작성자 답글이 없으면 PR에 ❌ (`review-reply.yml`), `/now`·`/merge-check`는 ❌면 「답글 필요」로 (D-67 2번) | #422를 승인·CI만 보고 「머지해도 된다」고 했는데 참고 하나가 남아 있었다. 최근 지은 PR 40개 중 20개가 답글 없이 머지됨 | 방지은 (Claude) |
| 2026-12-02 | 리뷰 글에 근거 표(기준 · 코드 위치 · 테스트 · 확인 방법), 테스트는 내용을 읽고 돌리기 (D-67 3번) | #421 리뷰에 「테스트와 맞춰 봤다」고 썼지만 이름만 보고 돌리지 않았다 | 방지은 (Claude) |
| 2026-12-02 | `/doctor`에 「union 머지」 확인: `merge.union.driver`가 저장돼 있으면 ❌와 지우는 명령 | 시험 머지 때 저장된 설정이 33시간 넘게 남아 develop을 받을 때마다 backlog에서 남의 줄이 사라졌다 (트러블슈팅 12/02). 충돌 표시가 없어 사람이 알아채기 어렵다 | 방지은 (Claude) |
| 2026-12-02 | `reviewer` 출력에 근거 표(기준 · 코드 위치 · 테스트 · 확인 방법) | D-67 3번은 PR 리뷰 글에만 있어 `/tdd` 리뷰와 모양이 달랐다 (#435 리뷰 참고 5번) | 방지은 (Claude) |
| 2026-12-02 | `/review-pr` 새로 만듦: 상대 PR 리뷰 절차. 위험한 PR만 직접 돌리고 나머지는 읽기 + CI (D-70 1번) | 상대 PR 리뷰 스킬이 없어 하루 15번 요청마다 방식과 깊이가 달랐고, CI가 돌린 테스트를 또 돌려 하나에 12분쯤 걸렸다 | 방지은 (Claude) |
| 2026-12-02 | `/merge-check`에 내 PR의 리뷰 의견별 처리 표 | 「내 PR 리뷰 확인, 머지해도 돼?」를 하루 10번 물었다. 승인과 CI만 보고 답해 다시 물어야 했다 (#422) | 방지은 (Claude) |
| 2026-12-02 | `/now`에 백·프론트별 진행 표 (끝난 세부/전체 · 마감) | 「진행 상황 표로」를 하루 8번 요청했고, 백·프론트 구분과 마감이 빠져 세 번 다시 만들었다 | 방지은 (Claude) |
| 2026-12-02 | `/tdd`·`/ui` 케이스 양을 위험도로 (D-70 2번) | 테스트 코드가 실제 코드의 3배를 넘어 만들고 리뷰하는 시간이 커졌다 | 방지은 (Claude) |
| 2026-12-03 | `area-label.yml`·`review-reply.yml`을 `pull_request_target`에서 `pull_request`로. 라벨은 새로 push할 때도 확인 | GitHub가 12/02부터 공개 레포에서 앞의 것을 막아 새 PR에 라벨과 답글 검사가 안 떴다 (BUG-575). 충돌 난 채 연 PR은 충돌을 푼 push에서 라벨이 붙게 | 방지은 (Claude) |
| 2026-12-03 | 리뷰 변경 요청은 사용자가 겪는 문제·데이터·권한 등으로 좁히고 작은 의견은 승인 + 참고로, 조회·화면 새 테스트는 세부마다 10개까지, 크롬은 새 화면과 입력·저장이 바뀐 화면만 (D-83) | 문서의 작은 차이와 애매한 것도 변경 요청이 기준이라 수정·답글·재리뷰가 한 번씩 더 돌 수 있었고, D-70에 숫자가 없어 새 테스트가 여전히 코드의 3배를 넘었다 | 방지은 (Claude) |
| 2026-12-03 | PR 제목 규칙에 `[chore] 한 일 한 줄` | 둘 다 써 왔지만 `conventions.md`에 없어 #596을 `[chore]` 없이 올렸다 | 방지은 (Claude) |
| 2026-12-03 | `conventions.md` 3·5장, `CLAUDE.md`, `github-manager`: 배포한 사이트를 고쳐야 할 때도 `develop → main` PR (D-82 4번) | 차수 끝에만 올리면 12/5 배포 뒤에 고친 버그가 2차 끝까지 사이트에 올라가지 않는다 (#584 예진 리뷰) | 방지은 (Claude) |
| 2026-12-03 | `.claude/people/yejinina.md`: 답변·보고·질문은 늘 한국어, 서브에이전트 결과가 영어여도 옮겨 보고 (D-17) | 12/03 밤 대화가 요약된 뒤와 영어로 온 서브에이전트 결과를 옮길 때 예진에게 영어로 답했다. 이 PC 전역 설정에만 있던 규칙이라 다른 PC에서는 빠지고, 개인 설정은 요약 뒤에도 훅이 다시 넣어 준다 | 김예진 (Claude) |
| 2026-12-04 | `CLAUDE.md` 문서 지도의 로컬 실행 줄에 배포 절차 `docs/runbook/배포.md` | 지도에 없으면 배포 질문에 문서를 안 보고 명령을 새로 지어낸다 | 방지은 (Claude) |
| 2026-12-04 | `conventions.md` 8장: 회의록 위치 `docs/meetings/YYYY-MM-DD-주제.md` (추가만), 첫 파일 12/03 저녁 회의. `CLAUDE.md` 문서 지도 「결정」 줄에 회의록 폴더를 덧붙임 (줄 수 그대로, #603 지은 참고 2) | 회의 결과가 레포에 없어 한 사람의 Claude 메모리와 대화에만 남았다. 다른 세션·상대 Claude는 정한 것을 모르고, 12/4 회의 준비 때 12/03 합의 문장(「배포 뒤로」)을 원문 없이 기억으로 옮겨 날짜까지 정한 것처럼 썼다 | 김예진 (Claude) |
| 2026-12-04 | `mm-re-review.yml`·`re_review.py`: 변경 요청을 받은 PR에 고친 커밋을 push하면 그 리뷰어에게 MM으로 「다시 승인 요청」. develop을 받기만 한 push는 뺀다. `CLAUDE.md` PR 알림 줄 (줄 수 그대로, D-41 5번) | MM은 변경 요청까지만 알려서, 고친 뒤 다시 봐 달라는 말은 직접 전해야 했다 | 방지은 (Claude) |
| 2026-12-04 | `conventions.md` 1장 영역 목록과 `area_label.py`에 새 영역 `PRESPEC`(라벨 「영역: 사전규격」) | 12/04 회의에서 사전규격 상세를 만들기로 했다 (D-84 4번). ID가 있어야 `/req`를 하고, 짝이 없으면 라벨이 「영역: PRESPEC」으로 달린다 | 방지은 (Claude) |
| 2026-12-04 | `mm-re-review.yml`·`re_review.py`: `pull_request` 대신 브랜치 `push` 때 돌고, 열린 PR은 브랜치 이름으로 찾는다 (D-41 5번) | 충돌 난 PR에서는 `pull_request`가 돌지 않아, 변경 요청을 반영한 #646의 「다시 승인 요청」이 안 왔다 | 방지은 (Claude) |
| 2026-12-07 | `backend/CLAUDE.md` 「AI 기능」: AI 서버(Python) 프롬프트는 `ai/server` 안에 둔다는 한 줄 (AI.md 정한 것 46) | AI-01은 RAG·프롬프트가 FastAPI 서버에 있어 「`resources/prompts/`」 규칙과 맞지 않았다. 리뷰어가 이 규칙으로 잘못 반려하지 않게 | 방지은 (Claude) |
| 2026-12-11 | `conventions.md` 2장 「브랜치 보호」: `main`만 GitHub 보호 규칙(PR + 승인 1명, 관리자도 같음, 강제 push·삭제 금지)을 켜고 `develop`은 그대로 훅·약속 (D-103) | 자동 배포(OPS-01.4)로 `main`에 들어간 코드가 바로 서버에서 실행된다. 훅은 Claude가 도는 PC만 막아 GitHub 웹·다른 PC·털린 계정의 직접 push를 못 막았다 | 방지은 (Claude) |
| 2026-12-23 | `backend/CLAUDE.md` 틀린 안내 3곳: 「Spring Security·JWT는 아직 넣지 않았다」→ 이미 들어 있고 `global/auth`를 쓴다, 패키지 예시 `user/` → `member/`(`prespec/`·`plan/` 더함), 프롬프트 폴더 `resources/prompts/` → 백엔드에는 없고 `ai/client/AiClient`로 AI 서버만 부른다 | 외부 코드 리뷰 24번. 에이전트가 이 파일을 사실로 읽고 인증 라이브러리를 다시 넣거나 `user/` 패키지·`resources/prompts/` 폴더를 새로 만들 수 있었다 | 방지은 (Claude) |
