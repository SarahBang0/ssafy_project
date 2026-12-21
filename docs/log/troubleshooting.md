# 트러블슈팅 기록

`/troubleshoot`가 해결한 문제를 아래 형식으로 **맨 아래에 추가**한다. 사실만 쓰고, 없는 수치를 만들지 않는다.
포트폴리오·발표·면접의 핵심 재료다. 기존 기록은 고치지 않는다 (`merge=union`).

```
## [제목: 결과가 드러나게] (YYYY-MM-DD, 작성자, ID)
- 문제 상황: 언제, 무엇이, 어떤 영향
- 원인: 근거와 함께 (코드, API 응답 특성 등)
- 시도한 방법: 안 된 것도 이유와 함께
- 해결: 무엇을 어떻게 바꿨는지 (커밋·PR 링크)
- 배운 점 / 수치 변화: Before → After (측정 없으면 "측정 없음")
```

---

## GitHub가 `merge=union`을 무시해 backlog 줄 추가가 충돌한 문제 → 작업 브랜치에서 develop을 로컬 머지해 해결 (2026-11-24, 김예진, -)
- 문제 상황: 2026-11-24 17:38에 PR #6(`docs/backlog.md`에 1줄 추가)을 develop에 머지하자,
  같은 파일 표 맨 아래에 2줄을 추가한 PR #4가 GitHub에서 충돌(CONFLICTING)로 바뀌어 머지 버튼이 막혔다.
  두 사람이 줄을 "추가만" 하는 파일이라 충돌하지 않을 거라고 여긴 곳이었다.
- 원인: `.gitattributes`의 `docs/backlog.md merge=union`은 로컬 git이 머지할 때만 쓰는 설정이다.
  GitHub의 머지 판정과 머지 버튼은 이 설정을 적용하지 않아, 양쪽이 같은 위치(표 마지막 줄 뒤)에 줄을 넣으면 일반 충돌로 본다.
  근거: 같은 두 커밋을 로컬 `git merge-tree --write-tree origin/develop origin/chore/harness-stage2`로 시험 머지하면 충돌 없음,
  GitHub `gh pr view 4 --json mergeable`은 `CONFLICTING`.
- 시도한 방법: 로컬 시험 머지(`git merge-tree`)로 먼저 확인했지만 union 설정 때문에 "충돌 없음"으로 나와 GitHub 상태와 달랐다.
  로컬 시험 머지로는 GitHub 충돌을 미리 알 수 없다. union 설정이 GitHub에서도 동작하는지는 확인하지 않은 상태였다.
- 해결: PR #4 작업 브랜치에서 develop을 로컬로 머지(`git merge origin/develop`, 커밋 f0a4328, 방지은)하고 push했다.
  로컬 git이 union으로 양쪽 줄을 모두 남겨 충돌 없이 머지됐고, PR #4는 `MERGEABLE`로 바뀌어 18:06에 merge commit(2f88689)으로 머지됐다.
- 배운 점 / 수치 변화:
  - GitHub 상태 CONFLICTING → MERGEABLE. backlog 3줄(#4의 2줄 + #6의 1줄) 모두 보존, 충돌 표시 0개.
    충돌 발생(17:38)부터 해결 커밋(17:46)까지 약 8분.
  - `merge=union`은 GitHub에서 충돌을 막지 못하고, 로컬에서 풀 때만 손을 덜어 준다.
    같은 설정을 쓰는 `docs/log/*.md`(작업 로그·트러블슈팅)도 두 PR이 동시에 줄을 추가하면 똑같이 충돌한다.
  - 충돌 여부는 로컬 시험 머지가 아니라 GitHub PR 상태(`gh pr view --json mergeable`)로 확인한다.
  - 같은 이유로 작업 로그를 PR당 한 행 → 작업자마다 하루 한 행으로 바꿔 충돌을 줄였다.
    같은 날 둘이 각자 마지막 PR에 행을 넣으면 여전히 날 수 있어, 없앤 것은 아니다.
- 면접 꼬리 질문:
  - union 머지가 뭐고 왜 GitHub에서는 안 됐나? → 충돌 나는 줄을 양쪽 다 남기는 git 내장 머지 방식이다.
    `.gitattributes`를 읽는 로컬 git 머지에서만 적용되고, GitHub 서버의 머지 판정은 일반 3-way 머지를 한다.
  - 같은 파일에 둘이 줄을 추가하는 구조를 피할 수는 없었나? → 사람별·PR별로 파일을 나누는 대안이 있다.
    모아 보기 쉬운 것과 충돌 사이의 균형이고, 해결 절차(로컬 머지)가 짧아서 유지했다.
  - 충돌을 미리 알 방법은? → PR이 열려 있는 동안 GitHub mergeable 상태를 보고, 오래 열린 PR에는 develop을 주기적으로 머지한다.

## GitHub가 `merge=union`을 무시해 하루 10번 충돌·결정 목록 순서가 뒤집힌 문제 → GitHub식 시험 머지로 미리 찾고 머지 순서를 정해 줄임 (2026-11-25, 김예진, -)
- 문제 상황: 11/25 하루에 PR 17개(#10~#14, #20~#25, #27~#32)를 develop에 머지했다.
  먼저 머지된 PR과 같은 기록 파일(`docs/backlog.md`·`docs/log/harness-changelog.md`·`docs/decisions/README.md`) 끝에 줄을 넣은 PR은 GitHub에서 CONFLICTING이 됐다.
  작업 브랜치에서 develop을 받아 충돌을 푼 커밋이 10개다 (b3a7d2f·1902043·417330d·b853f70·34412be·6c3e210·c98cf40·8bb47b2·5f923bb·ff3ab8e). develop 받기 11개 중 0c92874(CI 실행용)만 충돌이 없었다. 그때마다 CI와 리뷰를 다시 했다.
  여기에 두 가지가 더 생겼다. ① 로컬에서 풀면 결정 목록 줄 순서가 뒤집혔다 (PR #14: D-20 줄이 D-18 위로, 417330d에서 손으로 옮김).
  ② union이 아닌 `docs/features.md`는 손으로 풀어야 했다 (PR #29: #31의 FR-MATCH-01 행과 #29의 WATCH·PLAN 5행).
- 원인: union은 로컬 git만 쓰고 GitHub 머지 판정은 쓰지 않는다 (11/24 기록과 같다).
  순서 뒤집힘은 union이 겹친 자리에 "내 쪽 줄 → 상대 쪽 줄" 순서로 둘 다 남기기 때문이다.
  작업 브랜치에서 develop을 받으면 내 PR 줄이 develop에 먼저 들어간 줄보다 위에 온다. 번호순 정렬은 하지 않는다.
- 시도한 방법:
  - 11/24에는 로컬 시험 머지(`git merge-tree`)에 union이 적용돼 "충돌 없음"이 나왔다. 그래서 GitHub 상태를 미리 알 수 없었다.
  - 충돌이 날 때마다 나중 PR에서 develop을 받아 풀었다. PR 여러 개가 함께 열려 있으면, 머지 순서에 따라 develop 받기가 늘었다.
- 해결:
  - `.gitattributes`를 빈 트리에서 읽게 해서, GitHub와 같은 결과를 로컬에서 냈다:
    `E=$(git hash-object -t tree /dev/null); git --attr-source=$E merge-tree --write-tree --name-only A B`.
    결과 트리를 `git commit-tree`로 커밋으로 만들어 이어 붙이면, "A → B → C" 순서별 충돌도 확인할 수 있다.
  - 예측이 맞았다: 13:44에 시험 머지로 "#22 다음 #24 충돌"을 찾았고, #22 머지(13:55) 뒤 GitHub도 #24를 CONFLICTING으로 표시했다(13:56).
  - 머지 순서를 미리 정했다: #20·#23·#24는 #23을 먼저 머지하면 #24와 #20이 develop을 한 번씩 받아야 했다.
    그래서 #20 → #24 → #23 순서로 머지했고, #23만 develop을 한 번 받았다 (c98cf40).
  - develop을 받은 뒤에는 결정 목록이 번호순인지 확인한다 (417330d, #29의 D-26 → D-27).
- 배운 점 / 수치 변화:
  - 충돌 자체는 없어지지 않았다 (11/25 develop 받기 10번). 바뀐 것은 GitHub 상태를 기다리지 않고 머지 전에 어느 PR이 충돌할지 아는 것이다.
  - PR 3개(#20·#23·#24) 기준 develop 받기: 순서를 정하지 않으면 최대 2번 → 정해서 1번.
  - union이 덜어 주는 수고는 "로컬에서 풀 때 양쪽 줄을 남기는 것"뿐이다. 줄 순서는 사람이 확인해야 한다.
  - 남은 대안(정하지 않음): 결정 목록을 파일 목록에서 만들기, 기록을 사람·PR별 파일로 나누기.
- 면접 꼬리 질문:
  - union이 왜 줄 순서를 뒤집나? → 충돌한 자리에 내 쪽 줄 다음 상대 쪽 줄을 그대로 붙일 뿐 내용(번호)은 모른다. 정렬은 사람이 본다.
  - `--attr-source`로 무엇을 확인했나? → `.gitattributes`가 없는 상태로 머지하게 해 GitHub 서버와 같은 3-way 결과를 로컬에서 재현했고,
    실제 GitHub 상태(#24 CONFLICTING)와 비교해 예측이 맞는 것을 확인했다.

## develop 첫 CI가 Gradle 다운로드 시간 초과로 실패한 문제 → 캐시가 브랜치마다 따로라는 것을 확인하고 실패한 작업만 다시 실행 (2026-11-25, 김예진, -)
- 문제 상황: 11/25 11:40에 CI 워크플로 PR #21(#16)을 develop에 머지했다. 직후 develop의 첫 CI에서 백엔드 작업이 22초 만에 실패했다.
  같은 내용이 PR 브랜치에서는 통과했고, 프론트 작업도 통과했다.
  오류: `Downloading from https://services.gradle.org/distributions/gradle-8.14.3-bin.zip failed: timeout (10000ms)`.
- 원인: GitHub Actions 캐시는 만든 브랜치마다 따로 보인다. PR 실행은 기준 브랜치(develop)의 캐시를 쓸 수 있지만, develop은 PR 브랜치에서 만든 캐시를 쓰지 못한다.
  develop 첫 실행이라 `gradle/actions/setup-gradle` 캐시가 비어 있었고, Gradle 배포본을 새로 받아야 했다.
  그 다운로드가 `backend/gradle/wrapper/gradle-wrapper.properties`의 `networkTimeout=10000`(10초)을 넘겼다. 코드가 아니라 다운로드 문제다.
- 시도한 방법: 코드·설정은 바꾸지 않고 "Re-run failed jobs"로 백엔드 작업만 다시 돌렸다 (실행 45534667899의 2회차).
  `networkTimeout`을 늘리는 방법은 백엔드 파일이라 지은 판단으로 남겼고, 바꾸지 않았다.
- 해결: 2회차에서 백엔드 ✅. 이 실행으로 develop에 캐시가 생겨, 이후 develop 실행은 캐시를 쓴다.
- 배운 점 / 수치 변화:
  - 백엔드 작업: 1회차 22초 실패 → 2회차 1분 12초 성공 (캐시 없이 다 받음) → 이후 11/25 develop 실행 11건 중 10건 28~44초, 1건(13:55) 79초 (캐시 사용).
  - 캐시는 "어느 브랜치에서 만들었나"에 따라 보이는 범위가 다르다. 새 장기 브랜치(develop·main)의 첫 실행은 캐시가 없어 느리고, 네트워크 실패에 약하다.
  - 다운로드·연결 오류(`timeout`, `Downloading … failed`)면 코드를 고치지 말고 실패한 작업 재실행부터 한다.
- 면접 꼬리 질문:
  - 캐시가 왜 브랜치마다 따로인가? → 한 PR의 캐시가 다른 브랜치를 오염시키지 않게 하는 격리다.
    그래서 기준 브랜치(develop)에서 캐시를 먼저 만들어 두면 PR들이 같이 쓴다.

## 기본 JDK 25에서 포맷 검사(spotless)가 모든 파일 `NoSuchMethodError`로 깨진 문제 → JDK 17 지정 + `--rerun-tasks`로 캐시를 버려 해결 (2026-11-28, 방지은, FR-DATA-01.1)
- 문제 상황: FR-DATA-01.1 Red 단계에서 `./gradlew spotlessApply`가 새 파일뿐 아니라 원래 있던 `BidAlarmApplication.java`까지 5개 파일 모두 `google-java-format(java.lang.NoSuchMethodError) 'java.util.Queue com.sun.tools.javac.util.Log$DeferredDiagnosticHandler.getDiagnostics()'`로 실패했다. 포맷을 못 맞춰 CI `spotlessCheck`를 통과할 수 없는 상태였다. 테스트(`./gradlew test`)는 돌았다.
- 원인: PC의 `JAVA_HOME`이 JDK 25(`jdk-25.0.5.8-hotspot`)였다. 프로젝트 기준과 CI는 JDK 17이다. Spotless는 처음 실행할 때 돌고 있는 JDK에 맞는 google-java-format 버전을 고르는데, 그때 JDK 25용 버전이 골라져 Gradle 캐시에 "준비됨(UP-TO-DATE)"으로 남았다. 그 뒤 JDK를 바꿔도 캐시된 버전을 그대로 써서 같은 오류가 났다.
- 시도한 방법: `JAVA_HOME`을 JDK 17로 바꿔 `spotlessApply` → 같은 오류 (`spotlessInternalRegisterDependencies UP-TO-DATE`). JDK 21로 → 같은 오류. `./gradlew --stop`으로 데몬만 끄기 → 같은 오류.
- 해결: JDK 17을 지정하고 `./gradlew spotlessApply --rerun-tasks --no-daemon`으로 캐시를 무시하고 한 번 다시 준비하자 `BUILD SUCCESSFUL`. 이후에는 JDK 17로만 돌리면 된다. 명령은 `backend/CLAUDE.md` 「테스트」, 점검은 `/doctor`에 넣었다 (D-45 PR).
- 배운 점 / 수치 변화: 포맷 검사 실패 파일 5개 → 0개. "도구 버전이 실행 환경에 따라 처음 한 번 정해져 캐시된다"는 것과, 에러가 모든 파일에서 같으면 코드보다 환경을 먼저 의심해야 한다는 것. 예진 님 PC도 기본 JDK가 25면 처음에 같은 증상이 난다.

## Mockito 테스트가 끝나지 않고 멈추던 문제 → JVM attach 고장으로 확인하고 Mockito를 `-javaagent`로 미리 띄워 우회 (2026-11-30, 방지은, FR-DATA-01.6)
- 문제 상황: FR-DATA-01.6 Red를 다시 확인하려고 `./gradlew test`를 돌리자 600초가 넘어도 끝나지 않았다. 테스트 파일 하나만 돌려도 480초·300초 제한에 걸렸고 결과 XML도 새로 생기지 않아, Red 확인·커밋이 1시간 넘게 막혔다. 남은 메모리가 1.7GB여서 처음에는 메모리 부족으로 보았다.
- 원인: Mockito(5.17, inline mock maker)는 테스트 시작 때 ByteBuddy 보조 프로세스(`net.bytebuddy.agent.Attacher`)로 자기 JVM에 agent를 붙인다(attach). 이 PC에서 attach가 멈춰 있었다. 근거: 실행마다 Attacher 프로세스가 새로 떠서 멈춰 있었고(17:58에 뜬 것이 계속 남음), 같은 attach를 쓰는 `jstack`도 테스트 프로세스에 붙지 못하고 멈췄으며, 남은 메모리가 2.7GB로 늘어도 똑같이 멈췄다. attach가 왜 멈췄는지는 확인 필요 (재부팅 뒤 다시 볼 것).
- 시도한 방법: ① `./gradlew --stop`으로 데몬 정리 후 다시 실행 → 멈춤 ② `--no-daemon` → 데몬이 사라졌다는 오류 ③ 멈춘 Attacher 프로세스 종료 → 다음 실행에서 새 Attacher가 떠서 또 멈춤 ④ `-Djdk.attach.allowAttachSelf=true`(보조 프로세스 없이 직접 attach) → attach 자체가 고장이라 멈춤.
- 해결: `JAVA_TOOL_OPTIONS=-javaagent:<mockito-core-5.17.0.jar>`로 Mockito를 JVM 시작 때 agent로 함께 띄워 attach가 필요 없게 했다. 레포는 바꾸지 않았고, 팀 빌드(`build.gradle` test `jvmArgs`, Mockito 5 권장 방식)에 넣을지는 backlog에 남겼다. Red bd36c29, Green 4b88dea (#50).
- 배운 점 / 수치 변화: 테스트 파일 하나 실행 300초 넘게 안 끝남 → 11초, 전체 600초 넘게 안 끝남 → 235개 통과. "멈춤 = 메모리 부족"으로 단정하지 말고 어디서 기다리는지(남은 프로세스·스레드)를 먼저 본다. 같은 방식을 쓰는 진단 도구(`jstack`)까지 멈추면 공통 기능(attach)이 원인이다.

## 사람별 절로 나눠도 backlog 충돌이 하루 5번 난 문제 → 원인이 「같은 사람의 세션 둘」임을 찾고 복구 절차를 정함 (2026-12-01, 방지은, -)
- 문제 상황: 12/01 지은이 BID·USER 세션 두 개로 PR을 병렬로 올리자 `docs/backlog.md`가 #177·#194·#198·#207·#211에서 충돌했다. 충돌을 풀 때 GitHub 웹이나 로컬 union 머지 결과를 그대로 받으면 develop 쪽 줄이 빠지는 일도 있었다 (#177 등, diff로 발견해 되살림).
- 원인: D-43은 사람별 절(「김예진」·「방지은」)로 두 사람 PR 사이 충돌을 막는다. 그런데 이날은 **같은 사람(지은)의 PR 여러 개가 같은 「방지은」 절 맨 끝**에 줄을 더해 절 나누기가 효과가 없었다. GitHub는 `merge=union`을 쓰지 않아 같은 자리 추가를 충돌로 본다 (11/24 기록).
- 시도한 방법: 웹 충돌 편집기·union 머지 결과를 받기 → 다른 PR이 넣은 줄이 빠진 채 남는 경우가 있어 매번 diff를 봐야 했다.
- 해결: 복구 절차를 고정했다. `git merge origin/develop` → `git show origin/develop:docs/backlog.md > docs/backlog.md` → 이 PR의 줄만 맨 끝에 다시 붙임 → `git diff origin/develop -- docs/backlog.md`가 이 PR 줄만 보여 주는지 확인 (#211 1e8bf2d, #207 c4002e6). 구조(PR별 파일)는 바꾸지 않기로 했다 (12/01 지은).
- 배운 점 / 수치 변화: 12/01 충돌 5번, 각각 2~5분. 절을 나눠도 「한 사람이 PR을 여러 개 동시에 여는」 경우는 막지 못한다. union 결과를 믿지 말고 develop 원본 + 내 줄로 다시 만드는 편이 빠르고 안전하다.

## Spring Security를 넣자 기존 `@WebMvcTest` 27개가 전부 401로 깨진 문제 → 테스트 파일은 그대로 두고 슬라이스가 우리 보안 설정을 불러오게 해 해결 (2026-12-01, 방지은, FR-USER-02.3)
- 문제 상황: FR-USER-02.3(보호 API 인증) Red에서 `spring-boot-starter-security`를 넣자, 이미 머지된 BID·공통 응답 컨트롤러 테스트(`@WebMvcTest`) 27개가 모두 401로 실패했다. 다른 ID의 테스트라 고칠 수 없었다 (작업 범위 규칙, 테스트 수정 금지).
- 원인: `@WebMvcTest` 슬라이스는 우리 `SecurityConfig`(`@Configuration`)를 불러오지 않고 Spring Boot 기본 보안(모든 요청 인증 필요)만 켠다. 그래서 공개여야 할 `GET /api/home`·`/api/bids`도 401이었다.
- 시도한 방법: 테스트마다 `@Import(SecurityConfig.class)`를 붙이기 → 다른 ID의 테스트 파일 27개를 고쳐야 해서 버림. `@AutoConfigureMockMvc(addFilters = false)` → 같은 이유 + 보안 검사가 아예 꺼짐.
- 해결: 테스트 자원 `src/test/resources/META-INF/spring/org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureWebMvc.imports`에 `SecurityConfig`·`AuthConfig`·`ClockConfig`를 적어, 모든 `@WebMvcTest`가 자동으로 우리 설정을 불러오게 했다 (#198, 사용자 승인). 테스트 파일은 하나도 고치지 않았다.
- 배운 점 / 수치 변화: 실패 27 → 0, 전체 418 통과 (#198 당시). 앞으로 만드는 `@WebMvcTest`도 같은 보안 규칙으로 돈다. 공통 설정이 슬라이스 테스트에 빠지는 문제는 「테스트를 고치지 않고 슬라이스가 읽는 import 목록을 늘리는」 방법이 있다.

## 11/30에 환경변수로만 우회한 Mockito attach 멈춤이 재발 → `build.gradle`에 Mockito `-javaagent`를 넣어 팀 설정으로 고정 (2026-12-02, 방지은, FR-DATA-09.5)
- 문제 상황: FR-DATA-09.5 Red를 확인하려고 `./gradlew test`를 돌리자 테스트 결과가 한 줄도 나오지 않고 멈췄다. 같은 날 네 번 멈췄고, 9분 제한(540초)과 10분 감시에 걸렸다. 멈춘 프로세스가 결과 파일(`build/test-results/test/binary/output.bin`)을 잡고 있어 다음 실행이 "Unable to delete directory"로 실패했다. Red 확인·커밋이 그동안 막혔다.
- 원인: 11/30 기록(「Mockito 테스트가 끝나지 않고 멈추던 문제」)과 같다. Mockito(5.17, inline)가 ByteBuddy 보조 프로세스(`net.bytebuddy.agent.Attacher`)로 테스트 JVM에 붙는(attach) 단계가 끝나지 않았다. 근거: 멈춘 동안 Attacher가 테스트 JVM PID를 잡고 있었고, 같은 JVM에 `jstack`을 붙여도 120초 넘게 멈췄다. 11/30에는 셸 환경변수 `JAVA_TOOL_OPTIONS`로만 우회하고 레포는 바꾸지 않았는데, 12/02 실행에는 그 변수가 없었다 (로그에 `Picked up JAVA_TOOL_OPTIONS` 0번). attach가 왜 멈추는지(백신·OS)는 여전히 확인 필요. CI(리눅스)에서는 생기지 않았다.
- 시도한 방법: ① 멈춘 Java 프로세스(테스트 워커·Gradle·Attacher)를 사용자 승인 뒤 끄고 다시 실행 → 결과 파일 잠금은 풀렸지만 다시 멈춤 ② `--no-daemon` → 테스트 클래스 하나(구간 서비스)는 34초에 끝났지만 스케줄러 테스트는 다시 멈춤 ③ 브라우저·편집기를 닫아 남은 메모리 2.4GB → 3.4GB → 그래도 멈춤 (메모리 부족이 원인이 아님).
- 해결: PR #377 `backend/build.gradle`에 `mockitoAgent` 설정을 두고 test `jvmArgs "-javaagent:${configurations.mockitoAgent.asPath}"`로 mockito-core를 JVM 시작 때 함께 띄웠다 (Mockito 5 공식 권장, 새 라이브러리 아님). 11/30 backlog 줄(FR-DATA-01.6 「`build.gradle` test에 mockito-core를 `-javaagent`로」)을 처리한 것이다. 09.5 브랜치는 #377을 받아 Red 확인을 이어 갔다.
- 배운 점 / 수치 변화: 스케줄러 테스트 클래스 9분 넘게 안 끝남 → 공고 스케줄러 테스트 10개 27초, 09.5 세 클래스 18개 31초, 전체 1081 통과(2분). Attacher 프로세스는 한 번도 뜨지 않았다. 환경변수 같은 로컬 우회는 셸·세션이 바뀌면 사라지니, 재발할 수 있는 우회는 레포 설정으로 옮긴다. 멈추면 먼저 지난 트러블슈팅 기록을 찾아본다 (이번에는 찾기 전에 메모리·프로세스부터 봤다).

## develop을 받을 때 backlog에서 남의 줄이 조용히 사라진 문제 → 시험 머지 때 저장된 git 설정이 원인임을 찾아 지움 (2026-12-02, 방지은, -)
- 문제 상황: 12/01부터 작업 브랜치에 develop을 받으면 `docs/backlog.md`에서 상대나 다른 세션이 넣은 줄이 사라졌다. 충돌 표시(`<<<<<<<`)가 없고 `git status`에만 충돌로 나와서, diff를 안 보면 남의 기록을 지운 채 커밋할 수 있었다. 기록으로 확인되는 것만 여섯 번이다 (12/01 #245, #256 두 번, FR-BID-02.19 브랜치, #300을 만들 때 `stash pop`, 12/02 #434).
- 원인: `.gitattributes`의 `merge=union`은 git에 들어 있는 「양쪽 줄을 모두 남기는」 방식이다. 그런데 레포 `.git/config`에 `merge.union.driver = false`가 저장돼 있으면 같은 이름이 「`false` 명령을 실행하라」로 바뀐다. `false`는 항상 실패하므로 git은 충돌로 보고 내 쪽 파일을 그대로 둔다. 이 설정은 12/01 09:05 Claude 세션이 PR 6개를 GitHub 방식으로 시험 머지하면서 `git config merge.union.driver false`로 저장했다. 바로 뒤 명령에 한 번만 쓰는 `git -c merge.union.driver=false`도 있어서 저장할 필요가 없었다. 시험용 worktree 안에서 실행했지만 worktree는 `.git/config`를 같이 써서 모든 작업 폴더에 남았다. 12/02 저녁 예진 PC의 `.git/config`에서도 같은 설정이 나왔다. #446에 develop을 받을 때 5줄이 빠질 뻔했고 손으로 합쳐 살렸다 (7badade). 언제 저장됐는지는 확정하지 못했다.
- 시도한 방법: 12/01에는 「develop 원본 + 내 줄」로 다시 만들고 diff로 확인하는 절차를 정했다 (12/01 「사람별 절로 나눠도」 기록). 줄은 지켰지만, union이 같은 자리 추가를 잘못 합치는 것으로 짐작하고 설정은 보지 않아 12/02 #434에서 또 생겼다.
- 해결: 12/02 18:47 `git config --unset merge.union.driver`로 지웠다 (다른 세션도 쓰는 설정이라 사용자 승인 뒤). #434는 `git merge-file --union`으로 양쪽 줄을 합치고 빠진 줄이 0개인지 확인했다 (c7e4349). 다시 생기면 찾도록 `/doctor`에 확인 한 줄을 넣었다.
- 배운 점 / 수치 변화: #434와 develop의 같은 두 커밋(d774ca0, eb07959)을 시험 머지하면 빠지는 develop 줄이 1개(설정 있음) → 0개(없음)다. 설정은 33시간 40분쯤 남아 있었다. develop의 모든 머지 커밋에서 부모에 있던 backlog 줄이 빠진 것은 0개라, 실제로 잃은 기록은 없다. 시험용 설정은 저장하지 않고 `git -c`로 한 번만 쓰고, 시험 머지는 설정을 안 바꾸는 `/merge-check`(`--attr-source`)로 한다. 우회 절차가 생겨도 원인 찾기를 끝내지 않는다.

## 배포 서버에서 분류 목록이 4초 걸린 문제 → MySQL 메모리가 공고 테이블보다 작은 것을 찾아 설정 한 줄로 0.25초 (2026-12-04, 방지은, OPS-02)
- 문제 상황: 12/04 연습 배포를 점검하다(#580) 조회 두 개가 로컬보다 훨씬 느린 것을 찾았다. 분류 목록(`GET /api/bids/categories`)은 3.4~4.1초(로컬 약 1초)라 맞춤 조건 화면에서 그동안 분류를 고를 수 없었다. 마감 지난 공고 포함 검색(39,740건)은 8.3~8.8초(로컬 2~3초)였다. 홈과 기본 검색은 0.1~0.2초로 빨랐다.
- 원인: MySQL이 데이터를 올려 두는 메모리(`innodb_buffer_pool_size`)가 기본값 128MB인데 `bid_notice`는 270MB였다(서버에서 확인). 느린 두 조회는 테이블 전체를 읽는다. 한 행에 조달청 응답 원문(`raw_json`, 약 4KB)이 같이 있어 작은 칸만 필요해도 큰 테이블을 다 읽고, 메모리에 다 들어가지 않아 부를 때마다 디스크에서 다시 읽었다.
- 시도한 방법: 서버와 같은 48,226행을 시험용 MySQL에 넣고 한 가지씩 바꿔 쟀다. `EXPLAIN ANALYZE`에서 테이블 전체 읽기가 1.19초 중 0.75초였다. ① 메모리만 512MB → 분류 목록 1.2~3.0초가 약 0.3초, 검색도 빨라짐 ② 메모리는 그대로 두고 분류 인덱스만 추가 → 분류 목록은 0.2~0.9초로 줄었지만 검색의 목록 조회는 0.9~1.8초로 거의 그대로였고 테이블도 바꿔야 해서 버림.
- 해결: 서버에서 `SET GLOBAL`로 먼저 늘려 효과를 확인한 뒤, `deploy/compose.yml`의 db `command`에 `--innodb-buffer-pool-size=512M`을 넣었다. 서버 메모리 3.7GB 중 쓸 수 있는 것이 2.3GB라 384MB를 더 써도 된다.
- 배운 점 / 수치 변화: 배포 서버에서 분류 목록 3.4~4.1초 → 약 0.25초(늘린 직후 첫 번째만 2.3초), 마감 지난 공고 포함 검색 8.3~8.8초 → 0.5~0.7초. 코드와 테이블은 바꾸지 않았다. 같은 코드가 서버에서만 느리면 쿼리를 고치기 전에 데이터 크기와 DB 메모리 설정부터 비교한다.

## 배포 서버에서 AI 질문·자격 설명이 모두 「답을 만들지 못했어요」인 문제 → GMS 키 만료와 앱의 HTTP/2 업그레이드 두 원인을 로그로 나눠 찾음 (2026-12-08, 방지은, BUG-1027)
- 문제 상황: 12/08 v1.0 뒤 처음 develop을 서버에 올리고(AI 서버 첫 배포) 사이트에서 AI 질문 2번·자격 설명 3번을 했더니 모두 「답을 만들지 못했어요」였다. `ai_question` 5건이 모두 `FAILED`·`AI_FAILED`였다. 로컬 테스트는 모두 통과한 상태였다.
- 원인: 두 가지가 겹쳤다. ① 앱의 `AiClientConfig`가 JDK `HttpClient`를 기본값(HTTP/2)으로 만들어, 평문 `http://ai:8000` 요청에 `Upgrade: h2c`·`Connection: Upgrade, HTTP2-Settings`를 붙였다. AI 서버 uvicorn(h11)은 `Unsupported upgrade request.`를 남기고 본문을 읽지 못해 400 `INVALID_INPUT`(`targetNo=-`)을 돌려줬다 (앱 로그 `AI 서버 요청 거절: status=400`). ② 서버 `.env`에 넣은 GMS 키가 만료돼 있었다 (`AuthenticationError`, GMS 응답 `Invalid or expired GMS key`).
- 시도한 방법: AI 서버 안에서 HTTP/1.1로 직접 `/ask`를 불러 ①을 건너뛰고 안쪽만 봤다 → 500, 로그 `ask failed: AuthenticationError`. GMS `/chat/completions`를 서버와 PC에서 같은 키로 직접 불러 둘 다 401 → AWS 접근 차단이 아니라 키 문제로 좁혔다.
- 해결: ② GMS 웹에서 새 키를 받아 서버 `.env`를 고치고 `docker compose up -d --no-build ai` → 직접 호출 200, 직접 `/ask`가 공고서 근거와 함께 답함. ① `AiClientConfig`만 `.version(HttpClient.Version.HTTP_1_1)`로 고정하고, 가짜 서버가 받은 헤더에 `Upgrade`가 없는지 보는 재현 테스트를 더함 (#1029, Red `af72e3b6`).
- 배운 점 / 수치 변화: 재현 테스트 3개 `expected: null but was: "h2c"` → 통과, 백엔드 3,058 통과. 기존 `AiClientTest`도 진짜 HTTP 서버를 띄웠지만 JDK `HttpServer`는 Upgrade 헤더를 무시해 버그를 못 잡았다. runbook의 `curl` 확인도 HTTP/1.1이라 통과했다. 서로 다른 서버를 잇는 부분은 「받는 쪽과 같은 서버」로 한 번은 끝까지 돌려 본다. 실패가 겹치면 바깥(앱→AI 서버)과 안쪽(AI 서버→GMS)을 따로 불러 나눈다.

## 첫 develop 배포에서 AI 서버 이미지가 안 만들어진 문제 → 실행 중인 옛 `deploy.sh`가 새 줄을 모르는 것이 원인, 두 번 돌려 해결 (2026-12-08, 방지은, -)
- 문제 상황: 12/08 서버에서 `./deploy.sh develop`을 돌리자 빌드 뒤 `No such image: bidalarm-ai:latest`로 멈췄다. 앱 컨테이너는 바꾸는 중에 멈춰 사이트가 잠깐 꺼졌다.
- 원인: `deploy.sh`는 1/4에서 `git checkout`으로 코드를 바꾸는데, 그때 실행 중인 것은 서버에 있던 v1.0 `deploy.sh`였다. v1.0에는 `docker compose build ai` 줄이 없어 AI 서버 이미지를 만들지 않은 채 `up --no-build`가 그 이미지를 찾았다.
- 시도한 방법: 없음 (출력으로 바로 짐작하고 `git diff`로 v1.0과 develop의 `deploy.sh` 차이를 확인).
- 해결: 이미 만든 앱부터 켜고(`docker compose up -d --no-build app nginx`) `./deploy.sh develop`을 한 번 더 돌렸다. 두 번째는 새 `deploy.sh`라 AI 서버를 빌드했고, 앱 이미지가 같아 앱은 다시 켜지지 않았다. runbook 10단계에 「`deploy.sh`가 바뀐 배포는 두 번」을 적었다.
- 배운 점 / 수치 변화: 사이트가 꺼진 시간 약 2분. 스스로 코드를 바꾸는 스크립트는 바뀐 자기 자신을 그 실행에서 쓰지 않는다. 배포 스크립트가 바뀌는 릴리스는 미리 `git diff HEAD FETCH_HEAD -- deploy.sh`로 본다.

## 공고 AI 질문의 LLM 실패가 「정상 답」으로 저장된 문제 → 예외를 삼키던 한 줄을 다시 올려 실패로, 그 버그에 가려 통과하던 테스트 5개도 찾음 (2026-12-08, 방지은, BUG-989)
- 문제 상황: 12/08 예진 님 보고. 공고(BID) AI 질문에서 LLM 호출이 실패해도 결과 조회가 `status: DONE`이고 답 칸에 「답변을 만들지 못했습니다. 잠시 후 다시 시도하세요」가 들어 있었다. 화면은 DONE이라 실패 안내(「공고문 원문을 확인해 주십시오」)를 보여 주지 못했다.
- 원인: AI 서버 `ai/server/bid_rag/graph.py`의 `generate`가 LLM 호출 예외를 잡아 고정 문구를 정상 답으로 돌려줬다 (200). 백엔드 작업자는 200이면 DONE으로 저장한다. 사전규격 질문·준비할 것·자격 설명은 예외를 올려 500이 되므로 공고 질문만의 문제였다. 기존 테스트 `test_llm_failure_hidden`이 이 동작을 정답으로 두고 있었다.
- 시도한 방법: 없음 (이슈 #989에 원인 줄까지 적고 바로 재현 테스트).
- 해결: 로그는 남기고 예외를 다시 올려(`raise`) `main.py`의 기존 처리로 500 `{"code":"AI_FAILED"}` → 작업자가 FAILED로 저장 (#990). 백엔드·화면 코드는 바꾸지 않았다. 고친 뒤 `test_bid_adapter.py`의 5개 케이스가 깨졌는데, 기본 가짜 LLM이 공고서 없는 상황에서 스스로 `KeyError`를 내던 것을 이 버그가 삼켜 통과하던 것이었다. 지은 님 승인을 받아 그 케이스에 `llm=FakeLLM()`만 넘기고 단언은 그대로 뒀다.
- 배운 점 / 수치 변화: AI 서버 테스트 193 통과. 실패를 그럴듯한 답으로 바꾸면 사용자뿐 아니라 **테스트도 속는다**. 실패는 경계(HTTP 상태·작업 상태)까지 실패로 올리고, 「실패를 감추는 동작」을 정답으로 둔 테스트가 있는지 같이 본다.

## 같은 폴더를 두 세션이 함께 쓰다 브랜치가 바뀐 문제 → 세션마다 git worktree 폴더를 따로 둠 (2026-12-08, 방지은, -)
- 문제 상황: 12/08 18:55~19:40 사이 배포·AI-02 세션(f3)이 메인 폴더 `ssafy_project`에서 브랜치를 세 번 바꿨다 (`fix/1027` → `docs/deploy-1208-runbook` → `feature/994`). 그 폴더는 다른 세션(ff)이 `feature/993-fr-ai-02-2` 작업에 쓰던 곳이었다. 다행히 그 사이 ff의 커밋되지 않은 변경은 없었다.
- 원인: Claude 세션은 각자 브랜치를 바꾸지만 폴더(작업 트리)는 하나라, 한 세션의 `git switch`가 다른 세션의 작업 중인 브랜치를 바꾼다. 세션끼리 「어느 폴더를 쓰는지」를 정해 두지 않았다.
- 시도한 방법: 없음.
- 해결: 메인 폴더를 `feature/993-fr-ai-02-2`로 되돌리고, f3은 `git worktree add ../ssafy_project-ai023`로 만든 폴더에서만 작업하게 했다. ff 세션에 바꾼 시간·브랜치를 메시지로 알렸다. 그 뒤 다른 PR 충돌을 풀 때도 PR마다 worktree(`ssafy_project-rb1208` 등)를 따로 만들었다.
- 배운 점 / 수치 변화: 측정 없음. 세션을 둘 이상 띄우면 **메인 폴더는 한 세션만** 쓰고, 나머지는 worktree에서 시작한다. 남의 브랜치를 바꾸기 전에 `git worktree list`와 세션 목록을 먼저 본다.

## 서버 GMS 키를 바꿨는데 401 「not Active」가 계속된 문제 → 해시 지문으로 서버에 옛 키가 남은 것을 찾고, ssh로 키를 보내 해결 (2026-12-11, 방지은, -)
- 문제 상황: 12/11 오전 SSAFY GMS 키가 바뀌었다. 내 PC 레포 루트 `.env`만 고친 상태라 서버 AI(챗봇·3줄 요약)는 옛 키를 쓰고 있었다. runbook 5단계 방식(PC에서 키를 클립보드에 담고, 서버에서 `read -rs K` + 붙여넣기 → `sed`로 `.env`에 넣기)으로 서버 `deploy/.env`를 고치고 `docker compose up -d --no-build ai`를 했다. 그런데 AI 상자 안에서 GMS를 직접 부르면 여전히 `401 This GMS key is not Active`가 나왔다.
- 원인: 서버 `.env`에 새 키가 들어가지 않고 옛 키가 남아 있었다. 근거는 SHA-256 앞 8글자(지문) 비교다. PC `.env` `ae76180b`, 서버 `.env` `8fdcbe35`, AI 상자 `8fdcbe35`. 세 곳 모두 47자, `GMS_KEY` 줄 1개, 앞 3글자도 같았다. 붙여넣기 단계에서 왜 옛 값이 들어갔는지는 확인하지 못했다.
- 시도한 방법: ① runbook대로 글자 수(`awk`)만 비교했다 → 옛 키와 새 키가 모두 47자라 구분하지 못했다. ② 줄 수와 앞 3글자를 비교했다 → GMS 키는 앞부분 모양이 같아 역시 구분하지 못했다. ③ 지문을 비교했다 → 서버 `.env`와 AI 상자는 같고 PC만 달라서 「다시 만들기」가 아니라 「값 넣기」 문제로 좁혔다. ④ 같은 붙여넣기 방식을 다시 했다 → 지문이 그대로 달랐다.
- 해결: 클립보드를 거치지 않고 [PC] `$k | ssh … 'umask 077; cat > ~/gmskey'`로 키를 서버 임시 파일에 보냈다. [서버] `tr -d '\r\n'`으로 줄바꿈을 지우고 `sed`로 `.env`에 넣은 뒤 임시 파일을 지웠다. 서버 `.env` 지문이 `ae76180b`(PC와 같음)가 된 것을 보고 `up -d --no-build ai`를 했다. runbook 17단계에 「GMS 키를 바꿀 때」(ssh로 보내기 + 지문 세 개 확인)를, 5단계와 16단계에 그 절을 가리키는 줄을 더했다 (브랜치 `chore/gms-key-rotation-1211`).
- 배운 점 / 수치 변화: GMS 직접 호출 401 → 200. 지문 일치 1/3곳 → 3/3곳. 글자 수가 같다고 같은 키는 아니다. 비밀값은 화면에 내지 않고 해시 지문으로 「어디까지 들어갔나」(PC → `.env` → 실행 중인 상자)를 칸마다 비교한다. 다운타임은 측정하지 않았다.

## 아무도 안 여는 공고까지 AI로 요약하다 크레딧이 바닥난 문제 → DB 건수로 자동 호출이 97%임을 찾고 미리 만들기를 멈춤 (2026-12-17, 방지은, D-110)
- 문제 상황: 12/17 배포 사이트의 공고 상세에서 「요약을 만들지 못했습니다」와 「AI 설명을 불러오지 못했습니다」가 함께 나왔다. 서버 로그에서는 확인한 공고 12개의 요약·해설이 모두 실패했다. 저장된 요약은 12/12가 마지막이라, 며칠 동안 실패를 몰랐을 수 있다.
- 원인: GMS 크레딧을 다 썼다 (GMS에서 확인). 스케줄러 두 개가 아무도 열지 않은 공고까지 5분마다 5건씩 요약·해설을 만들었다. DB에 남은 결과 3,088건 중 요약 2,702건(상세를 열 때 만든 것도 섞임), 해설 305건으로 97%였고, 회원이 부른 것은 81건(최근 7일 것만 남음)이었다.
- 시도한 방법: ① 로그의 `AuthenticationError`를 보고 키 문제로 생각해 키를 다시 넣었다 → 지문이 12/11에 넣은 키와 같은 `ae76180b`라 같은 키임을 알았다. 그 키로 GMS에 직접 물으니 401 `This GMS key has no token left`가 와서 크레딧 소진으로 확정했다. AI 서버 로그에는 예외 이름만 남아 키 문제와 구분되지 않는다. ② `ai.summary.enabled`를 끄는 방법 → 상세를 열 때 만들기까지 꺼져서 버렸다. ③ 해설은 하루 수십 건으로 보고 남겨 두려 했다 → DB를 세어 보니 하루 260건인 날(12/11)이 있어 함께 멈췄다.
- 해결: `deploy/compose.yml`에서 두 스케줄러의 회차당 건수를 0으로 했다 (#1615, `a51ded1e`·`c34c1d6d`). 요약은 상세를 열 때만 만들고, 해설은 새로 만들지 않는다. 앱 코드는 고치지 않았다. 서버에는 `compose.override.yml`로 먼저 적용했다. 크레딧은 팀에 하나라 되살리지 못했다. AI 서버를 꺼 두었고, 발표 시연에서 AI 질문을 빼고 저장된 요약·해설만 보여 주기로 했다 (12/17 지은).
- 배운 점 / 수치 변화: 서버가 혼자 부르는 AI 회차당 최대 10건 → 0건 (12/17 16:16 서버 로그: 요약·해설 회차 모두 저장 0건, 실패 0건). 크레딧 사용량은 측정하지 않았다. 12/11에 「하루 약 1,400건」을 D-105에 적고도 크레딧 한도와 비교하지 않아 막을 기회를 놓쳤다. 돈이 드는 호출은 「미리 만들기」 전에 하루 건수와 한도를 먼저 계산하고, 연속 실패를 알려 주는 장치를 둔다.

## 창 폭을 넓혀도 홈 히어로 3D·빛 층이 처음 폭에 머물던 문제 → ResizeObserver가 보는 상자(content-box)와 재는 상자(border-box)를 맞춰 해결 (2026-12-20, 김예진, BUG-1694)
- 문제 상황: 12/20 BUG-1692를 확인하다 발견했다. 홈을 연 뒤 창 폭을 넓히면(1567 → 2216) 3D 캔버스와 빛 층(`.hero-visual__stage`·`__glow`)이 처음 폭에 머물렀다. 그래서 히어로 안에 네모난 경계(좌우 세로선, 아래 가로선)가 보였고, 3D 그림자도 잘렸다. 새로 고치면 사라졌다. 로그인 전(`HomeHero`)과 로그인 후(`HomeMain`, 추천 카드가 없을 때) 모두 같은 컴포넌트라 둘 다 생겼다.
- 원인: `HomeHeroVisual.vue` `watchArea`는 `ResizeObserver`로 section을 옵션 없이 감시했다. 기본값은 content-box라 여백을 뺀 안쪽 크기만 본다. 그런데 section 좌우 여백은 `--page-pad: max(150px, (100% - 1176px) / 2)`라서, 창 폭이 약 1476px을 넘으면 여백만 늘고 콘텐츠 폭은 1176px으로 고정된다. 그러니 감시자 입장에서는 크기 변화가 없어 콜백이 오지 않았다. 반면 `measureArea`는 `getBoundingClientRect`(border-box)로 잰다. 헤드리스 Chrome에서 감시 콜백 호출을 기록해 보니, 1567 → 2216으로 늘리는 동안 측정 콜백은 0번이었다. 또 감시자가 있으면 `window` `resize`는 듣지 않는 구조였다. stage 크기가 그대로라 `heroScene.js`의 `renderer.setSize`·카메라 갱신도 불리지 않았다. 줄이는 방향(1920 → 1280)은 콘텐츠 폭도 바뀌어 정상이었다.
- 시도한 방법:
  - ① "`measureArea`가 다시 불리지 않는다"는 단서만으로는 이유를 알 수 없었다. 감시자가 분명히 붙어 있었기 때문이다. 콜백 호출을 기록하고 나서야 "콘텐츠 상자가 안 바뀐다"는 것을 확인했다.
  - ② 3D 캔버스 디바운스 테스트로 `startHeroScene`을 통째로 돌리려 했다. 그러려면 three·GLTF 로더·렌더러를 수십 줄 넘게 모킹해야 해서 버렸다. 대신 디바운스 함수를 `heroScene.js`에서 export해 가짜 타이머로 테스트했다.
  - ③ 수정 뒤 비교 이미지를 찍을 때 0.8초만 기다렸더니 캔버스 버퍼가 중간 폭에 남아 있었다(2560에서 2347px). 시간별로 재 보니 헤드리스(소프트웨어 렌더링)에서는 프레임이 느려 약 0.4초 뒤에 맞춰졌다. 그래서 정착 시간을 2초로 두고 다시 찍었다.
- 해결 (#1694):
  - `HomeHeroVisual.vue`: section을 `{ box: 'border-box' }`로 감시하고, 감시자가 있어도 `window` `resize`를 함께 듣는다. 측정은 `requestAnimationFrame` 하나로 묶어 한 프레임에 한 번만 한다. 언마운트 때 감시·리스너·예약된 프레임을 정리한다.
  - `heroScene.js`: 크기 조절 중 `resize`(`renderer.setSize`가 버퍼를 다시 만듦)를 120ms 디바운스한다(`debounceResize`). 처음 맞춤은 바로 하고, 렌더 루프는 건드리지 않았다.
  - 커밋: 재현 테스트 `4e59955d` → 수정 `670da02a`.
- 배운 점 / 수치 변화:
  - 헤드리스 Chrome으로 로그인 전·후 × (1280 → 1920 → 2560, 1920 → 1280)를 찍어 비교했다.
  - before는 늘린 뒤 stage 폭이 section 폭과 달랐다: 1920에서 section 1920px, stage 1493px(214..1707). 2560에서 section 2560px, stage 1493px(534..2027).
  - after는 20개 장면 모두 stage·빛 층·캔버스 버퍼 폭이 section 폭과 같았다.
  - 재현 테스트 6개: 실패 → 통과.
  - 크기 조절 중 `setSize` 호출 횟수는 측정하지 않았다.
  - `ResizeObserver`는 기본으로 content-box를 본다. 여백이 늘어나는 레이아웃에서 바깥 크기를 재려면 감시하는 상자와 재는 상자를 같게 맞춰야 한다.
## 홈 히어로 빛이 구역 끝에서 칼같이 잘려 가로 경계가 보이던 문제 → 빛을 그리는 두 곳(CSS 층 · 3D 셰이더)에 같은 바닥 페이드 곡선을 넣어 해결 (2026-12-20, 김예진, BUG-1690)
- 문제 상황: PC 1700px 근처 로그인 전 홈에서, 첫 구역(히어로)의 보라·하늘 번짐 빛이 둘째 구역(마감 임박)과 만나는 곳에서 가로선처럼 끊겨 보였다. 오른쪽에는 밝은 세로 띠도 함께 보여, 처음에는 하나의 문제로 보였다.
- 원인: 빛이 히어로 아래 끝에서 다 투명해지지 않은 채 `.home-hero { overflow: hidden }`에 잘렸다. 보라 빛 덩어리 중심이 구역 높이 78%에 있어 바닥 밖까지 닿는다. 빛은 두 곳에서 그린다.
  - 3D가 뜨는 화면(960px 이상, 대부분의 사용자): 캔버스 셰이더 `heroScene.js` `GLOW_FRAGMENT`.
  - 3D가 안 뜨는 화면: CSS `.hero-visual__glow`.
  두 곳 모두 바닥 페이드가 없었다. 히어로에는 이미 바닥 240px 페이드(`.home-hero::before` mask)가 있었지만 배경 막 층에만 걸리고, 그 위(z-index 1)에 그려지는 빛 층에는 걸리지 않았다. 근거: 크롬에서 층을 하나씩 끄며 바닥 위아래 밝기를 비교했다. 빛 층을 끄거나 `overflow: visible`로 하면 단차가 사라졌다. 세로 띠는 공통 배경 `SiteBackdrop.vue` 양옆 mask(FR-MYPAGE-01.27)를 끄면 사라져, 별개 원인임을 확인하고 backlog로 나눴다.
- 시도한 방법:
  ① 기본 캡처로 비교 → 단차가 0~255 중 1~2단계라 눈으로는 판단이 흔들렸다. 3D는 움직여 캡처마다 픽셀이 달랐다. 그래서 BUG-1671 방법대로 동작 줄이기로 3D를 멈추고 대비를 키운 이미지를 만들고, 히어로 바닥 위아래 행 평균을 숫자로 비교했다.
  ② `overflow: visible`로 풀기 → 단차는 사라지지만 3D 캔버스가 구역 크기라 3D 화면은 그대로 잘리고, 가로 스크롤 위험이 있어 버렸다.
  ③ CSS 빛 층에만 mask → 3D가 뜨면 이 층이 숨어(`opacity: 0`) 실제 사용자 대부분에게 효과가 없어 셰이더도 함께 고쳤다.
  ④ CSS mask는 예전에 "움직일 때마다 층 전체를 다시 합성해 GPU를 많이 쓴다"는 이유로 일부러 빼 둔 것이었다. 3D가 뜨면 숨는 층이라 비용은 3D를 못 쓰는 넓은 화면에서만 든다고 보고 다시 넣었다. 3D 쪽은 셰이더 곱셈이라 추가 합성이 없다.
- 해결:
  - CSS: 960px 이상 `.hero-visual__glow`에 `.home-hero::before`와 같은 9정지점(smoothstep) 바닥 240px mask를 넣었다.
  - 3D: `GLOW_FRAGMENT` 최종 색에 `1.0 - smoothstep(uView.y - 240.0, uView.y, p.y)`를 곱했다.
  - 두 곡선이 같은 값(0.957, 0.844 … 0.043)인지 리뷰에서 확인했다.
  - 960px 미만, 3D 캔버스, z-index(BUG-1671), 찰떡, 글자, 버튼은 그대로 두었다.
  - 재현 테스트 `heroGlowBottomFade.spec.js` 5개 (Red `39c4f2fc`, 수정 `9b547b93`, 이슈 #1690).
- 배운 점 / 수치 변화: 히어로 바닥 위아래 밝기 단차(0~255, 빛 쪽 열 평균, 1700·1920·1280)
  - 3D를 멈춘 화면: 0.42 → 0
  - 3D가 뜬 화면(로그인 전 · 로그인 후 추천 없음): 1.1~2.5 → 0 ± 0.17
  - 바뀌면 안 되는 곳: 로그인 후(추천 있음) · 360은 0픽셀 차이, 검색 버튼 계산색 `rgb(11,111,126)` 그대로.
  - 바닥 240px 위는 최대 2/255 차이가 있다. 같은 코드를 두 번 찍으면 0이라 mask 합성에서 생기는 차이다.
  - 같은 모양을 두 곳(CSS · 셰이더)이 나눠 그리면, 한쪽만 고쳐서는 실제 화면이 고쳐지지 않는다. 경계 문제는 눈 대신 층 끄기와 행 평균 숫자로 원인 층을 좁힌다.
