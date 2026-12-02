# 조달청 API 응답 샘플

`/sample-api`로 받은 실제 응답이다 (`scripts/fetch-api-sample.ps1`, 인증키는 `***`로 가려 저장).
테스트는 조달청 API를 실제로 부르지 않고 이 파일을 쓴다. 필드 근거도 이 파일만 본다.
파일 이름: `<api>/<오퍼레이션>__<라벨>.json`

| 파일 | API·오퍼레이션 | 파라미터 | 호출일 | 건수 | 들어 있는 경계 사례 |
|---|---|---|---|---|---|
| `bid/getBidPblancListInfoServc__20261016-day.json` | 입찰공고 · 용역 공고 목록 | `inqryDiv=1`, 2026-10-16 00:00~23:59, 10행 1쪽 | 2026-11-25 | 10 / 전체 557 | 취소공고(R26BK01766517 차수 002), 입찰마감 빈 값(R26BK01774551·R26BK01774570·취소공고), 마감 당일 공고(R26BK01774553), 날짜 초 없음(`bidQlfctRgstDt`), 앞뒤 공백(공고명·대·중분류명), 사전규격번호 있음 3건 |
| `bid/getBidPblancListInfoServc__20261016-day-100.json` | 입찰공고 · 용역 공고 목록 | `inqryDiv=1`, 2026-10-16 00:00~23:59, 100행 1쪽 (위 10행 포함) | 2026-11-25 | 100 / 전체 557 | 등록 85·재공고 9·변경 4·취소 2 (`ntceKindNm` 기준. `reNtceYn=Y` 재공고는 10건, 이전 공고번호 `befBidBbancNo` 있음), 입찰마감 빈 값 15건, 금액 `"1"`(R26BK01774739), `VAT` `"0"`. 금액 빈 문자열은 없음 |
| `bid/getBidPblancListInfoServc__R26BK01736987.json` | 입찰공고 · 용역 공고 목록 | `inqryDiv=2`, `bidNtceNo=R26BK01736987` | 2026-11-25 | 2 / 전체 2 | 같은 공고번호의 차수 000(등록)·001(변경, 마감 10/20 → 11/11 연기). 사전규격 R26BD00271850 연결. 협상·SW (기술 90 : 가격 10) |
| `prespec/getPublicPrcureThngInfoServc__20260907-day.json` | 사전규격 · 용역 사전규격 목록 | `inqryDiv=1`, 2026-09-07 00:00~23:59, 10행 1쪽 | 2026-11-25 | 10 / 전체 241 | 본공고 여러 건(`bidNtceNoList` 쉼표 구분, 최대 6건), 본공고 없음(빈 값) 2건, 변경일시 빈 값, SW사업 대상 Y 1건, 단가계약 1건 |
| `prespec/getPublicPrcureThngInfoServc__20260907-day-999.json` | 사전규격 · 용역 사전규격 목록 | `inqryDiv=1`, 2026-09-07 00:00~23:59, 999행 1쪽 (위 10행 포함) | 2026-12-02 | 241 / 전체 241 | 본공고 연결 208 · 빈 값 33, `chgDt` 빈 값 26, 금액 `"0"`·`"1"` 5건, `bidNtceNoList` 최대 83자 |
| `prespec/getPublicPrcureThngInfoServc__range-6d.json` · `__range-7d.json` · `__range-31d.json` | 사전규격 · 용역 사전규격 목록 | `inqryDiv=1`, 11-24~11-30 / 11-23~11-30 / 10-30~11-30, 1행 | 2026-12-02 | 1 / 전체 1,887 · 2,338 · 9,280 | 조회 기간 한도 없음 (31일도 `00`) |
| `prespec/getPublicPrcureThngInfoServc__inqryDiv2-20260921-day.json` | 사전규격 · 오류 응답 | `inqryDiv=2`, 기간만 | 2026-12-02 | 오류 | `08` 필수값 입력 에러, 맨 바깥 `nkoneps.com.response.ResponseError` |
| `bid/getBidPblancListInfoPrtcptPsblRgn__20261016-day-p1.json` · `-p2.json` | 입찰공고 · 참가가능지역 | `inqryDiv=1`, 2026-10-16 00:00~23:59, 999행씩 1·2쪽 | 2026-12-02 | 999 · 722 / 전체 1,721 | 물품·공사·용역이 섞임(용역 424행), 시·도 / 시·군·구 / 읍·면·동 단위가 섞임, `전남광주통합특별시` |
| `bid/getBidPblancListInfoLicenseLimit__20261016-day-p1.json` · `-p2.json` | 입찰공고 · 면허제한 | `inqryDiv=1`, 2026-10-16 00:00~23:59, 999행씩 1·2쪽 | 2026-12-02 | 999 · 640 / 전체 1,639 | 코드 숫자 4자리(`0036` 앞 0), 이름 안의 `/`, 이름이 빈 코드 `9901`·`9902`·`9999`, 허용업종 `permsnIndstrytyList` |
| `bid/region-names__20261016-20261115.json` | **응답 원문이 아니라 뽑은 목록** (참가가능지역 `prtcptPsblRgnNm`) | 2026-10-16~11-15, 6일씩 나눠 39,667행 (11/10~15 마지막 쪽 571행은 받지 않음). 읍·면·동은 뺌 | 2026-12-02 | 시·도 16 · 시·군·구 229 | 시·도 순서는 손으로 정함, 시·군·구는 가나다순 (FR-USER-03.1 지역 목록의 출처) |
| `industry/getIndstrytyBaseLawrgltInfoList__20261202-all-p1.json` · `-p2.json` · `-p3.json` | 업종 및 근거법규 · 업종 목록 | 조건 없음(전체), 999행씩 1~3쪽 | 2026-12-02 | 999 · 999 · 918 / 전체 2,916 | 코드 숫자 4자리(앞 0), 이름 앞뒤 공백 3건, 같은 이름 다른 코드 3쌍, `9998` 「샘플업종명」, 104자 이름 (FR-USER-03.6 면허 목록의 출처) |
