---
description: 이 PC의 개발 환경(git·커밋 훅·gh·.env·브랜치)을 점검하고 고치는 방법을 알려 준다
argument-hint: (없음)
---
**점검만 한다.** 고치는 명령은 보여 주고, 사용자가 원하면 실행한다.
로그인처럼 입력이 필요한 명령은 `! <명령>`으로 직접 실행하게 안내한다. 키·토큰 값은 절대 출력하지 않는다.

## 1. 점검 (서로 관계없으면 한 번에 병렬로)
| 항목 | 확인 | 정상 |
|---|---|---|
| git 사용자 | `git config user.name`, `git config user.email` | 둘 다 있음 |
| 커밋 훅 | `git config core.hooksPath` | `.githooks` |
| 커밋 양식 | `git config commit.template` | `.gitmessage` |
| sh (Git Bash) | `sh --version` | 실행됨 (훅이 sh로 돈다) |
| union 머지 | `git config --show-origin --get merge.union.driver` | 아무것도 안 나옴. 값이 있으면 develop을 받을 때 기록 파일에서 남의 줄이 사라진다 (`docs/log/troubleshooting.md` 12/02) |
| gh | `gh --version`, `gh auth status` | 설치·로그인됨. Windows에서 PATH에 없으면 `C:\Program Files\GitHub CLI\gh.exe` |
| `.env` | `test -f .env` (내용은 읽지 않는다) | 파일 있음. 키가 맞는지는 `/sample-api` 첫 호출에서 확인 |
| 브랜치 | `git fetch -q`, 현재 브랜치, `git rev-list --count develop..origin/develop` | 로컬 develop이 최신 |
| 남은 브랜치 | `git branch --merged develop` (main·develop 제외) | 없음 (있으면 `git branch -d`) |
| 원격 기본 | `git symbolic-ref refs/remotes/origin/HEAD` | `origin/develop` (아니면 `git remote set-head origin -a`) |
| Gradle JDK | (backend 폴더가 있을 때만) ① `~/.gradle/gradle.properties`의 `org.gradle.java.home` 값 → 있으면 `"<값>/bin/java" -version` ② 없으면 `JAVA_HOME`이 비지 않았을 때만 `"$JAVA_HOME/bin/java" -version` ③ 둘 다 없으면 `java -version`. Gradle도 이 순서로 JDK를 고른다 | 고른 JDK가 17~24 (권장 17). `JAVA_HOME`이 비면 실패로 보지 않고 다음 순서로 넘어간다. 25 이상이면 ⚠️ + `backend/CLAUDE.md` 「테스트」의 JDK 17 지정 방법 |
| Node | `node -v` (frontend 폴더가 있을 때만) | Node LTS |

## 2. 보고
- 위 표를 `✅ / ❌ / ⚠️` 결과로 보여 준다. ❌·⚠️ 행에는 고치는 명령을 한 줄씩 붙인다. 예:
  - 커밋 훅 꺼짐 → `git config core.hooksPath .githooks`
  - union 머지에 값이 있음 → `git config --unset merge.union.driver` (worktree가 모두 같이 쓰는 설정이라 한 번만). 시험 머지는 설정을 안 바꾸는 `/merge-check`로 한다
  - gh 없음 → `winget install --id GitHub.cli -e`(Windows) 또는 `brew install gh`(Mac) 후 새 터미널에서 `gh auth login -h github.com -p https -w`
  - Gradle JDK가 25 이상 → JDK 17 경로를 찾아 `~/.gradle/gradle.properties`에 `org.gradle.java.home=<JDK 17 경로>` 한 줄 (사람 PC 설정이라 묻고 쓴다).
    찾기: macOS `/usr/libexec/java_home -v 17` (Homebrew `openjdk@17`은 안 잡힐 수 있어 `/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home`도 본다), Windows `C:\Program Files\Eclipse Adoptium\jdk-17*`
- 마지막 줄: `▶ 다음 추천: <가장 먼저 고칠 것>` (커밋 훅 > git 사용자 > gh > 나머지 순).
- 로컬 git 설정(`git config ...`, `git branch -d`)은 사용자가 "고쳐 줘"라고 하면 바로 실행해도 된다. 그 밖의 것은 묻는다.
