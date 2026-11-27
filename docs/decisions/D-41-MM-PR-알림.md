# D-41 PR 상황을 Mattermost 팀 채널로 알린다: GitHub Actions · 열림·리뷰 결과·머지 (2026-11-27)

리뷰 부탁·승인·머지를 매번 말로 전했다 (11/27 하루 PR 7개). 지은이 MM 수신 웹훅을 만들어 두었다. 결정: 방지은 (11/27, 둘 다 추천안). 예진 확인은 이 PR 리뷰로 받는다 (팀원 확인 대기).

## 1. 보내는 방식
- 대안: **A. GitHub Actions 워크플로 (`.github/workflows/mm-notify.yml`)** / B. MM GitHub 플러그인 (`/github subscribe`) / C. 외부 중계 서비스 (Zapier·Make 등) / D. 1차 끝난 뒤
- 선택: **A**.
- 이유: GitHub 웹훅에 MM 주소를 바로 넣으면 형식이 달라 동작하지 않는다 (MM은 `{"text": …}`만 받는다). A는 레포 안에서 관리되고, 메시지 모양·이벤트를 우리가 정한다. CI와 같은 방식이다. B는 SSAFY MM 관리자가 플러그인을 켜야 한다 (확인 필요). C는 웹훅 URL과 레포 권한을 외부에 준다.
- 정한 것: 웹훅 URL은 저장소 Secret `MM_WEBHOOK_URL`에만 둔다 (커밋·대화창 금지). Secret이 없으면 알림 없이 성공으로 끝난다. PR 제목 같은 값은 환경변수로 넘겨 스크립트로 실행되지 않게 한다. 워크플로 토큰 권한은 없음(`permissions: {}`).

## 2. 알리는 이벤트
- 대안: **A. 열림·리뷰 결과·머지** / B. 머지만 / C. A + 댓글·CI 실패
- 선택: **A**. PR 열림(Draft는 해제될 때), 리뷰 승인·변경 요청(코멘트만 한 리뷰는 빼고), 머지(닫기만 한 건 빼고).
- 이유: "리뷰해 줘 → 승인 → 머지"를 말로 전할 필요가 없어진다. C는 Claude 답글까지 울려 채널이 시끄럽다.
- 메시지 예: `🆕 리뷰 요청 · [#56 제목](링크) · SarahBang0 → 리뷰어 yejinina` / `✅ 승인 · … · yejinina` / `✏️ 변경 요청 · …` / `🔀 머지 → develop · … · yejinina`

## 영향
`.github/workflows/mm-notify.yml` 새 파일, 루트 `CLAUDE.md` 「코드 규칙」 CI 줄 아래 한 줄. 레포 관리자(지은)가 Secret을 넣어야 동작한다.
