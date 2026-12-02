# D-64 회사 프로필·조건 API는 새 company 패키지에 둔다 (2026-12-02)
영역: 구조

FR-USER-04.1(회사 조건 조회) `/tdd`(지은, 12/02)에서 정했다. `/api/companies/me`·`/api/companies/me/conditions`(USER-03·04)를 처음 만드는데, 지금 패키지는 `bid`·`global`·`member`·`prespec`·`watch`뿐이라 둘 곳을 정해야 했다. 결정: 방지은.

## 결정
- 대안: **A. 새 `company` 패키지** (`company/controller`·`service`·`mapper`·`dto`). ACTIVE 회원 확인은 `member`의 `MemberMapper.findActiveInfoById`를 그대로 쓴다 / B. `member` 패키지 안에 둔다 / C. `company` 패키지 + 회원 확인 쿼리도 `company` 매퍼에 새로 둔다
- 선택: **A** (방지은, 12/02).
- 이유: URL(`/api/companies`)·테이블(`company`·`company_keyword`·`company_category`·`company_license`)과 이름이 맞고, USER-03 회사 프로필도 같은 자리에 들어간다. B는 회원 일과 회사 일이 한 패키지에 섞여 `member`가 커진다. C는 ACTIVE 확인 쿼리가 두 곳에 생겨 USER-05 규칙(정한 것 9번)을 고칠 때 둘 다 고쳐야 한다.
- 대가: `company` 서비스가 `member` 매퍼에 기댄다 (패키지 간 의존 하나).

## 영향
새 `com.ssafy.bidalarm.company` 패키지, `resources/mapper/company/`. FR-USER-03·04 전부. `backend/CLAUDE.md` 패키지 규칙(controller·service·mapper·dto)은 그대로 따른다.
