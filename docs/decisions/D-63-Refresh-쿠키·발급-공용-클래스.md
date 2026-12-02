# D-63 Refresh 쿠키·발급은 공용 클래스 두 개로: RefreshCookies · RefreshTokenService (2026-12-01)
영역: 구조

FR-USER-05.4(비밀번호 변경 뒤 로그인 정리) `/tdd`(지은, 12/01)에서 정했다. 수용 기준 「쿠키를 만드는 코드는 로그인(02.2)과 같은 것을 쓴다」를 지키려는데, 쿠키 만들기·지우기는 `AuthController`, Refresh 발급·저장은 `AuthService` 안에 private로 있어 `MemberController`·`MemberService`가 쓸 수 없었다. 05.5 탈퇴도 쿠키 지우기·회원 행 모두 삭제를 쓴다. 결정: 방지은.

## 결정
- 대안: **A. 공용 클래스 두 개로 빼기** — 컨트롤러 쪽 `RefreshCookies`(Refresh 쿠키 만들기·지우기), 서비스 쪽 `RefreshTokenService`(발급 + 해시 행 저장, 회원의 행 모두 삭제). 로그인·가입·로그아웃도 이걸 쓴다 / B. `AuthService` 발급만 public, 쿠키는 상수만 공유해 `MemberController`가 직접 만듦 / C. 비밀번호 변경·탈퇴 API를 `AuthController`·`AuthService`로 옮김
- 선택: **A** (방지은, 12/01). 확인: 김예진 (#265 리뷰).
- 이유: 로그인·가입·로그아웃·비밀번호 변경·탈퇴 다섯 API가 같은 쿠키(`refresh_token`, HttpOnly, Path `/api/auth`, 14일)를 쓴다. 한 곳만 고치면 함께 바뀐다 (배포 전 `Secure`·`SameSite` backlog도 한 곳). B는 쿠키 코드가 두 곳이 돼 수용 기준과 어긋나고 `MemberService`가 `AuthService`에 기댄다. C는 07 경로(`/api/members/me/...`)와 맞지 않고 05.1·05.2와 갈린다.
- 대가: 02.2 코드(로그인·가입·로그아웃의 쿠키·발급) 20줄 남짓을 05.4에서 옮긴다. 동작은 그대로이고 기존 테스트(`AuthLoginTest`·`SignupLoginTest`·`AuthLogoutTest`·`AuthRefreshTest`)로 확인한다.

## 영향
`member/controller/AuthController`·`MemberController`, `member/service/AuthService`·`MemberService`, 새 `RefreshCookies`·`RefreshTokenService`, `MemberMapper`(회원 행 모두 삭제).
- 05.4 구현 때 비밀번호 변경의 한 트랜잭션(해시 저장 → 회원 행 모두 삭제 → 새 행)은 새 `PasswordChangeService`가 `TransactionTemplate`으로 묶는다. `MemberService` 생성자를 바꾸면 05.2·05.3 단위 테스트가 깨져서다 (테스트 수정 금지).
