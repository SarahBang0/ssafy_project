// 테스트·컴포넌트 확인용 목, 화면 코드는 쓰지 않는다 (BID.md FR-BID-03 정한 것 31번).
// 값 출처: docs/samples/bid/getBidPblancListInfoServc__R26BK01736987.json 의 차수 001 항목. 키는 07 「공고 상세」 순서.
export const BID_DETAIL_MOCK = {
  bidNoticeNo: 'R26BK01736987',
  bidNoticeOrd: '001',
  title: '국세청 AI 시스템 구축 ISMP 수립',
  status: 'ACTIVE',
  noticeKind: '변경공고',
  demandAgencyName: '국세청',
  noticeAgencyName: '조달청',
  estimatedPrice: 1401818182,
  budgetAmount: 1553562760,
  closeAt: '2026-11-11T10:00:00+09:00',
  openAt: '2026-11-11T11:00:00+09:00',
  contractMethod: '일반경쟁',
  awardMethodName: '협상에의한계약-협상에 의한 낙찰자 결정(SW사업)',
  isNegotiation: true,
  detailUrl:
    'https://www.g2b.go.kr/link/PNPE027_01/single/?bidPbancNo=R26BK01736987&bidPbancOrd=001',
  // 샘플의 ntceSpecFileNm1~4·ntceSpecDocUrl1~4 그대로다 (03.5가 이 공고에 돌려줄 첨부).
  attachments: [
    {
      fileName: '네트워크 장비 구축·운영사업 추가특수조건(조달청지침)(제8258호)(20210615).hwpx',
      url: 'https://www.g2b.go.kr/pn/pnp/pnpe/UntyAtchFile/downloadFile.do?bidPbancNo=R26BK01736987&bidPbancOrd=001&fileType=&fileSeq=7&prcmBsneSeCd=03',
    },
    {
      fileName: '(계약예규) 용역계약일반조건(재정경제부계약예규)(제149호)(20260430).hwpx',
      url: 'https://www.g2b.go.kr/pn/pnp/pnpe/UntyAtchFile/downloadFile.do?bidPbancNo=R26BK01736987&bidPbancOrd=001&fileType=&fileSeq=8&prcmBsneSeCd=03',
    },
    {
      fileName: '일반용역계약특수조건(조달청지침)(제16호)(20260112).hwpx',
      url: 'https://www.g2b.go.kr/pn/pnp/pnpe/UntyAtchFile/downloadFile.do?bidPbancNo=R26BK01736987&bidPbancOrd=001&fileType=&fileSeq=9&prcmBsneSeCd=03',
    },
    {
      fileName:
        '정정공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.pdf',
      url: 'https://www.g2b.go.kr/pn/pnp/pnpe/UntyAtchFile/downloadFile.do?bidPbancNo=R26BK01736987&bidPbancOrd=001&fileType=&fileSeq=10&prcmBsneSeCd=03',
    },
  ],
  // 수집 로그 값이라 샘플에 없어 지어낸 값이다.
  collectedAt: '2026-12-03T10:00:00+09:00',
  watched: false,
  memo: null,
}
