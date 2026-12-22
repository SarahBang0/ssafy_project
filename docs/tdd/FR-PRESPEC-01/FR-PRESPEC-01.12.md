# FR-PRESPEC-01.12 사전규격 상세 응답에 수요기관 코드 `agencyCode`

이슈 #1748 · PR #1753 · 수용 기준 [PRESPEC.md 「FR-PRESPEC-01.12」](../../requirements/PRESPEC.md) · 커밋 Red b40eb352 / Green 505e45aa

## 빈틈 질문

배포 검수 12/22 예진 요청(사전규격 상세에도 「기관 정보 펼치기」·기관 상세 이동). `/tdd --fast`.

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 어느 이름으로 기관을 찾나 | ① 실수요기관만 ② 실수요기관, 없으면 발주기관 ③ 두 이름 각각 코드 두 칸 | ① | 기관 테이블이 수요기관 코드 기준이고, 발주기관은 조달청인 경우가 많아 엉뚱한 기관으로 이어질 수 있다 |
| 이름 비교를 얼마나 엄격하게 | ① 앞뒤 공백만 떼고 정확히 같을 때 ② 글자 그대로 ③ 공백을 모두 지우고 | ① | 잘못된 기관으로 이어질 일이 없고 테스트가 쉽다. 띄어쓰기가 다른 이름은 `null` |

- 모양 (작은 선택): `AgencyMapper.findSoleCodeByName(name)`이 이름이 같은 기관이 하나일 때만 코드를 준다 (0~1행). `PreSpecDetail`의 `demandAgencyName` 바로 뒤에 `agencyCode` 칸.

## 테스트 케이스 표 (2026-12-22 승인)

`AgencySoleCodeByNameTest`(H2) + `PreSpecDetailServiceTest` + `PreSpecDetailControllerTest`.

| # | 분류 | 상황 (Given) | 동작 | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | `agency`에 「서울특별시 강남구」 1개(코드 `A1`) | 그 이름으로 코드 찾기 | `A1` |
| 2 | 경계 | 같은 이름의 기관이 2개 | 코드 찾기 | 비어 있음 |
| 3 | 경계 | 그 이름의 기관이 없음 | 코드 찾기 | 비어 있음 |
| 4 | 경계 | 기관 이름 끝에 공백(「강남구 」), 찾는 이름은 「강남구」 | 코드 찾기 | 그 기관의 코드 |
| 5 | 경계 | 띄어쓰기만 다른 이름(「서울특별시강남구」) | 코드 찾기 | 비어 있음 |
| 6 | 정상 | 실수요기관 「 강남구 」, 발주기관은 다른 이름, 매퍼는 `A1` | 상세 조회 (서비스) | `agencyCode = A1`, 매퍼에는 「강남구」만 넘어감 |
| 7 | 경계 | 실수요기관이 `null` 또는 공백뿐 | 상세 조회 (서비스) | `agencyCode = null`, 매퍼를 부르지 않음 |
| 8 | 정상 | 서비스가 `agencyCode`가 든 상세를 줌 | `GET /api/pre-specs/{번호}` 비로그인 | 200, `data.agencyCode` 값 그대로 |

## 결과

백엔드 전체 4158개 통과 · spotlessCheck 통과 · reviewer ✅ 승인 (반려 0회) · 리팩터링 제안 적용 안 함 · 범위 밖 없음.
- Red는 3건(케이스 1·4·6)이 기능 미구현으로 실패했다. 케이스 2·3·5·7은 「비어 있다」를 보는 경계라 빈 껍데기에서도 통과했고, 8은 record에 칸이 생기면 그대로 나가서 통과했다. 구현 뒤에는 「기관이 둘이면 비어 있음」을 지키는 역할이다.
- 기존 테스트: `PreSpecDetail` 생성자·`from` 인자 하나 추가, 컨트롤러 「키 14개」를 15개(+`agencyCode`)로 (수용 기준 1·6번, 요구사항 변경).
- SQL은 `SELECT MIN(code) FROM agency WHERE TRIM(name) = #{name} HAVING COUNT(*) = 1`. H2 테스트로만 확인했고 MySQL 8.4에서는 돌려 보지 않았다 (표준 문법, 배포 뒤 상세 화면에서 확인).
- 리뷰 참고(반려 아님): Java `strip()`은 전각 공백도 떼지만 SQL `TRIM`은 스페이스만 뗀다. 어긋나면 `null` 쪽으로 틀어져 안전하다. `agency.name`에 인덱스가 없어 전체 스캔이지만 기관 수가 적어 그대로 둔다.
- 막힌 것: 이 PC 기본 JDK가 25라 `spotlessApply`가 `NoSuchMethodError`로 깨졌다. [트러블슈팅 11/28 기록](../../log/troubleshooting.md)대로 JDK 17 + `--rerun-tasks`로 해결.
