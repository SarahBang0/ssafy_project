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
  // 샘플에 첨부 정보가 없어 지어낸 값이다. 실제 파일이 아니다.
  attachments: [
    {
      fileName: '국세청 AI 시스템 구축 ISMP 수립 제안요청서.hwpx',
      url: 'https://www.g2b.go.kr/files/R26BK01736987-001-rfp.hwpx',
    },
    {
      fileName: '입찰공고문.pdf',
      url: 'https://www.g2b.go.kr/files/R26BK01736987-001-notice.pdf',
    },
  ],
  // 샘플에 없어 지어낸 값이다.
  collectedAt: '2026-12-03T10:00:00+09:00',
  watched: false,
  memo: null,
}
