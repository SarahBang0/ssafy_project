# 인계 메모 (2026-11-24, 방지은 · Claude)

다른 PC나 새 Claude 세션에서 이어서 작업하기 위한 요약이다. **새 세션은 이 파일부터 읽는다.**
기능 범위의 원본은 `docs/features.md`, 결정 이유는 `docs/decisions.md`다. 이 파일은 그 사이의 흐름과 할 일만 담는다.

## 1. 이어서 시작하는 법

```bash
git clone https://github.com/SarahBang0/ssafy_project.git   # 처음이면
git fetch --prune
git switch chore/decisions-d08          # 이 파일이 있는 브랜치 (PR #7). 머지됐으면 develop
git config user.name "SarahBang0"; git config user.email "<GitHub 이메일>"
git config core.hooksPath .githooks; git config commit.template .gitmessage
gh auth status                          # 없으면 README 클론 안내대로 설치·로그인
```
- Claude Code에서 `/doctor`를 먼저 실행한다 (PR #5 머지 후 사용 가능).
- `.env`(조달청 키)는 커밋되지 않는다. 새 PC에서 직접 만든다.

## 2. 지금 상태 (11/24 저녁)

| PR | 브랜치 → 대상 | 내용 | 상태 |
|---|---|---|---|
| #4 | `chore/harness-stage2` → develop | backend/frontend `CLAUDE.md` 분리, `/ui`, `/tdd --fast`, 에이전트 모델 지정, 기록을 `docs/log/`로 | 머지 가능. 예진 리뷰 2~5·7번 반영됨 |
| #5 | `chore/skills-now-decide-doctor` → #4 | `/now`·`/decide`·`/doctor` 스킬 | 머지 가능 (#4 머지 후 대상이 develop으로 바뀜) |
| #6 | (머지됨) | 예진: `docs/features.md`·`docs/decisions.md` (노션 → 레포) | 완료 |
| #7 | `chore/decisions-d08` → develop | D-08 회사 합류·권한·리뷰 규칙, D-09 사전규격 연결 2차, 이 인계 문서 | 리뷰 대기 |

- **머지 순서: #4 → #5 → #7.** 머지는 **지은이 직접** 한다 (아래 3장).
- #4 충돌 원인: develop과 #4가 `docs/backlog.md` 같은 자리에 줄을 추가했다. `.gitattributes`의 `merge=union`은 로컬에서만 동작하고 GitHub 버튼은 무시한다. 로컬에서 develop을 머지하면 자동으로 풀린다.
- 이 PC에 커밋되지 않은 `AGENTS.md`·`.codex/`·`.agents/`(Codex용 하네스 사본)가 있다. 출처를 모르므로 그대로 두기로 했다.

## 3. 일하는 방식 (사용자가 정한 것)

- **머지는 절대 Claude가 하지 않는다** (`gh pr merge`, develop·main 머지 금지). 충돌 해결은 작업 브랜치에서만, push는 매번 승인.
- 답변 끝:
  - 기획·설계 단계는 "🧭 내가 정해야 할 것" 표.
  - 구현 단계(`feature/`·`fix/`)는 "▶ 다음 추천: …" 한 줄.
- 결정은 대안 3개 이상, 장단점, 추천과 이유. 질문 창에서는 추천을 첫 번째에 "(추천)"으로 둔다. 여러 개면 **하나씩** 묻는다.
- 문서는 간결하게. 지침 파일은 200줄 이하, `CLAUDE.md`는 한 줄 100자 안팎.
- 구현 기록은 `docs/log/`(PR #4 이후), 결정은 `docs/decisions.md`(추가만).

## 4. 오늘 정한 것 (자세한 내용은 `docs/decisions.md`)

- **D-01 노션 대신 레포 docs.** 노션은 입구와 보관함만 맡는다. 예진이 게스트라 Claude로 노션에 연결할 수 없고, 새 워크스페이스는 11/27부터 블록 제한에 걸린다.
- **기능 (팀이 정한 13개 + 알림 + 메인 기능)**
  - 메인: 회사가 지원할 수 있는 맞춤 공고를 제안하고, 사전규격을 먼저 보여 준 뒤 본공고까지 연결한다.
  - 메인: 입찰 과정을 관리한다.
- 차수: 1차는 11/30~12/4, 2차는 12/7~12/11, 여유는 12/14~17이다.
  - 1차는 메인 흐름만 한다 (D-06). 커뮤니티·댓글·팔로우·기관 리뷰는 2차 앞쪽으로 옮겼다.
- 사전규격: 1차는 수집과 맞춤 표시, 본공고 연결은 2차 Must (D-09. 예진의 D-02 "연결도 1차"와 다르니 회의에서 확인한다).
- 지원 가능 판정: 1차는 조건 매칭, 2차는 자격 판정(지역·면허) Must (D-03).
- 입찰 과정 보드(필수 12)는 사전규격 → 공고 → 준비 → 투찰 → 결과의 단계형이다 (D-04).
- AI: RAG만 Must, 카드 요약은 Should, 나머지는 제외 (D-05).
- **회사 1 : 직원 N (D-08)**
  - 1차에 회사 코드로 바로 합류한다. 역할은 대표·구성원이고, 회사 정보 수정과 코드 재발급은 대표만 한다.
  - 회사 소유: 프로필·조건·찜·메모·보드. 개인 소유: 글·댓글·리뷰·팔로우.
  - 리뷰는 회원당 1개, 평균은 회사 단위로 낸다.

## 5. 할 일 (순서대로)

1. **회의 (지은 + 예진)**
   - #4·#5·#7 리뷰와 머지
   - D-09와 D-02 차이 확인
   - 360px 규칙을 1차부터 적용할지
   - 강사님 확인: 1차 끝에 필수가 모두 있어야 하는지, 알림이 필수 번호인지
2. **docs 이전 PR (머지 후, develop에서 `chore/` 브랜치)**
   - 하네스가 노션 대신 docs를 읽게 바꾼다:
     - `CLAUDE.md`의 「노션 연결」 표 → docs 표
     - `/req` → `features.md`
     - `/now` → `features.md` + 이슈
     - `/decide` → `decisions.md`
     - `/doctor` → 노션 점검을 뺀다
     - `requirements-analyst`의 노션 도구, 이슈 템플릿 링크도 바꾼다
   - 노션에만 있는 유효 문서를 옮긴다: 지침·컨텍스트 → `docs/context.md`, 기획서 v4 → `docs/plan.md`, 일정 → `docs/schedule.md`, API 확인 기록 → `docs/api-notes.md`.
   - 노션 메인에는 "원본은 GitHub docs" 안내만 남긴다. 옛 문서는 보관함으로 옮기고 삭제하지 않는다.
   - 같이 넣을 것:
     - `CLAUDE.md`에 "Claude는 PR·develop·main 머지를 하지 않는다"
     - `conventions.md`에 "backlog·log 충돌은 로컬에서 develop을 머지하면 union으로 풀린다"
     - backlog `OPS` 영역 코드 처리
3. **아직 정하지 않은 것**
   - 레포 설정에서 squash·rebase 머지 끄기 (추천: 끄기)
   - `features.md` 8장: 사전규격 세부, 보드 단계, 일정, ERD·API 명세 고치기
4. **셋업 (11/28~29)**
   - Spring Boot·Vue 프로젝트를 만든다.
   - backend·frontend `CLAUDE.md` 「테스트」 경로와 명령을 채운다.
   - CI, 테스트·린트 자동 훅, Red 보호 훅을 붙인다.
   - 첫 FR 하나를 `/req` → `/pr`까지 시범 운행한다.
5. 보류: `/sample-api`로 조달청 샘플 저장 (`.env` 키 필요). 사전규격 필드 확인에 필요하다.
