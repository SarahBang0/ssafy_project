---
description: 조달청 나라장터 API를 실제로 호출해 응답 샘플을 docs/samples/에 저장한다 (인증키는 가려서 저장)
argument-hint: 필요한 샘플 설명 (예: "10/16 용역 공고 목록", "R26BK01736987 개찰순위")
---
요청: $ARGUMENTS

에이전트들(analyst, test-writer, implementer, reviewer)은 공공 API 필드를 `docs/samples/`의 실제 응답만 근거로 쓴다.
이 스킬은 그 샘플을 만든다.

## 규칙
- **인증키는 절대 보지도, 출력하지도, 저장하지도 않는다.** `.env`를 읽지 않는다. 키는 `scripts/fetch-api-sample.ps1`만 사용한다.
- 호출 정보(엔드포인트·오퍼레이션·파라미터)는 `docs/api-notes.md` 4장을 근거로 한다. 추측하지 않는다.
- 개발계정 하루 한도는 **오퍼레이션별 1,000건**이다. 샘플은 기본 `numOfRows=10`으로 받는다. 100행을 넘거나 3번 넘게 호출해야 하면 먼저 묻는다.

## 1. 무엇을 받을지 정하기
- 요청을 API(`bid` 입찰공고 · `scsbid` 낙찰 · `prespec` 사전규격), 오퍼레이션, 파라미터로 바꿔 보여 준다.
  - 예: 용역 공고 목록 → `bid` / `getBidPblancListInfoServc` / `inqryDiv=1, inqryBgnDt=202610160000, inqryEndDt=202610162359`
  - 시연·테스트에 쓰기 좋은 공고는 `docs/api-notes.md`에 있는 것을 우선 제안한다 (예: R26BK01736987 국세청 AI ISMP, 변경공고 있음)
- 테스트용이면 **경계 사례**가 들어간 샘플도 함께 제안한다: 변경공고(차수 001), 취소공고, 입찰마감(`bidClseDt`) 빈 값, 금액 빈 문자열, 단가계약.
- 어떤 샘플을 받을지 정할 게 있으면 「의사결정 규칙」대로 대안 3개 이상과 추천을 보여 준다.
- ✋ 호출 계획(호출 수, 행 수, 저장 파일명)을 보여 주고 승인받는다.

## 2. 호출
- `.env`에 `DATA_GO_KR_SERVICE_KEY`가 없다고 나오면 멈추고 안내한다:
  "레포 루트 `.env`에 `DATA_GO_KR_SERVICE_KEY=<본인 Decoding 키>`를 추가해 주세요 (data.go.kr 마이페이지 → 활용신청 현황)."
- 실행 (PowerShell):
  ```
  ./scripts/fetch-api-sample.ps1 -Api <bid|scsbid|prespec|industry> -Operation <오퍼레이션> -Label <YYYYMMDD-설명> -Params @{ ... } -NumOfRows 10
  ```
- 결과코드가 `00`이 아니면 `docs/api-notes.md` 4장 에러코드(20 미승인, 22 한도 초과, 30 키 미등록, 07 범위 초과)로 원인을 설명하고 멈춘다.

## 3. 확인·정리
- 저장된 파일에 `ServiceKey` 값이나 키 문자열이 없는지 확인한다.
- 응답에서 `docs/api-notes.md`와 **다른 점**을 찾으면 표시한다 (필드명 대소문자, 빈 문자열, 날짜 형식 등). 다르면 `docs/api-notes.md` 6장 「실제 응답에서 확인한 함정」 끝에 `(YYYY-MM-DD 실측)`과 함께 한 줄 추가한다.
- `docs/samples/README.md`에 한 줄 추가한다 (없으면 만든다):
  `| 파일 | API·오퍼레이션 | 파라미터 | 호출일 | 건수 | 들어 있는 경계 사례 |`
- 보고: 저장 파일, 건수, 눈에 띈 필드·경계 사례.

## 참고
- 지은 님 PC `C:\관통 플젝\api-samples\`에 이전에 받은 샘플(키 없음)이 있다. 새로 호출하기 전에 그 파일을 복사해 쓸 수 있는지 먼저 물어본다.
