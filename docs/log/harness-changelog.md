# 하네스 변경 이력

하네스(`CLAUDE.md`, `.claude/`, `docs/conventions.md`, 훅)를 바꿀 때 한 행. **왜**(어떤 실수를 막으려고)를 쓴다.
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
| 2026-11-24 | `CLAUDE.md` 「의사결정 규칙」: 모든 답변 끝에 `## 정할 것` 섹션 | 결정할 것이 답변 중간에 흩어져 사용자가 놓침 (지은 요청) | 방지은 (Claude) |
| 2026-11-24 | 「정할 것」 섹션도 항목마다 대안 3개 + 장단점 + 추천·이유 | 선택지·추천만 한 줄로 쓰면 비교해서 고르기 어려움 (지은 요청) | 방지은 (Claude) |
| 2026-11-24 | 하네스의 노션 참조 정리: `/now`·`/decide`·`/req`·`/issue`·`/doctor`·`/ui`·`/sample-api`, analyst·github-manager, 이슈 템플릿, conventions 1·8장, README를 `docs/features.md`·`decisions.md` 기준으로. `features.md` 1차 목표의 "사전규격 연결"(D-09와 충돌) 수정 | D-01 뒤에도 스킬이 노션에 쓰려다 실패, `/now`가 지운 「노션 연결」 표를 참조 | 방지은 (Claude) |
| 2026-11-24 | 노션 API 확인 기록·지침을 `docs/api-notes.md`·`docs/project-guide.md`로 옮기고, `CLAUDE.md` 「문서 지도」 + "노션은 보지 않는다". 에이전트·스킬 근거를 레포 md로 (D-11) | 예진 PC에서는 노션을 못 읽어 `/sample-api` 등이 근거를 못 찾음 | 방지은 (Claude) |
