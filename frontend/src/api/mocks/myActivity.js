// FR-MYPAGE-02.4 「내 활동」 예시 데이터. 07 「내가 쓴 글·댓글·리뷰 목록」·「글 목록」·「전체 리뷰 목록」 예시 모양 그대로다.
// 최신순(createdAt 내림차순)으로 적어 두었고, api/myActivity.js가 page·size로 잘라 돌려준다.
// 서버(FR-MYPAGE-02.1~02.3)가 생기면 이 파일과 api/myActivity.js의 mock 표시를 지운다.
const AUTHOR = { companyId: 10, companyName: '우리정보', withdrawn: false }
// 07 모양 「YYYY-MM-DDTHH:mm:ss+09:00」: 일·시 모두 두 자리 (시가 한 자리면 날짜로 읽히지 않는다)
const at = (day, hour) =>
  `2026-12-${String(day).padStart(2, '0')}T${String(hour).padStart(2, '0')}:00:00+09:00`

// 글 한 줄: 「글 목록」 items[]와 같다 (postId, category, title, author, bid, createdAt, commentCount)
const POST_ROWS = [
  [18, 'QUESTION', '협상 계약 제안서 분량 질문', 3, 'R26BK01736987', '서울시 청사 청소 용역'],
  [17, 'INFO', '입찰 참가 자격 서류 한 번에 챙기는 순서', 5, null, null],
  [15, 'BID_REVIEW', '지난주 개찰 결과 후기', 0, 'R26BK01743600', '청사 청소 용역'],
  [14, 'FREE', '첫 입찰 준비 중입니다', 2, null, null],
  [12, 'QUESTION', '공동수급 협정서는 언제 내나요', 1, null, null],
  [10, 'INFO', '적격심사 점수 계산 정리', 7, null, null],
  [9, 'BID_REVIEW', '제안서 평가 후기', 0, null, null],
  [7, 'FREE', '입찰 알림을 이렇게 쓰고 있어요', 4, null, null],
  [5, 'QUESTION', '사전규격 의견은 어디에 내나요', 2, null, null],
  [3, 'INFO', '나라장터 로그인 인증서 갱신 방법', 6, null, null],
]
const POSTS = POST_ROWS.map(([postId, category, title, commentCount, bidNo, bidTitle], index) => ({
  postId,
  category,
  title,
  author: AUTHOR,
  bid: bidNo ? { bidNoticeNo: bidNo, title: bidTitle, status: 'ACTIVE' } : null,
  createdAt: at(18 - index, 10),
  commentCount,
}))

// 댓글 한 줄: { commentId, postId, postTitle, summaryLine, createdAt, updatedAt }
const COMMENT_ROWS = [
  [31, 12, '협상 계약 제안서 분량 질문', '저희는 50쪽 안쪽으로 냈습니다'],
  [30, 10, '적격심사 점수 계산 정리', '정리 감사합니다. 신인도 가점은 따로 계산해야 하나요?'],
  [28, 7, '입찰 알림을 이렇게 쓰고 있어요', '저도 마감 임박 알림부터 켜 두었습니다'],
  [25, 5, '사전규격 의견은 어디에 내나요', '사전규격 상세 화면 아래쪽에 의견 등록 안내가 있습니다'],
  [
    22,
    3,
    '나라장터 로그인 인증서 갱신 방법',
    '갱신은 발급 기관 사이트에서 하고, 나라장터에 다시 등록하면 됩니다',
  ],
  [19, 14, '첫 입찰 준비 중입니다', '준비 잘 되시길 바랍니다'],
  [17, 9, '제안서 평가 후기', '평가 항목별 배점을 알려 주셔서 도움이 됐습니다'],
  [14, 17, '입찰 참가 자격 서류 한 번에 챙기는 순서', '사업자등록증 사본도 같이 챙기면 좋습니다'],
  [11, 15, '지난주 개찰 결과 후기', '고생 많으셨습니다'],
]
const COMMENTS = COMMENT_ROWS.map(([commentId, postId, postTitle, summaryLine], index) => ({
  commentId,
  postId,
  postTitle,
  summaryLine,
  createdAt: at(18 - index, 14),
  updatedAt: at(18 - index, 14),
}))

// 리뷰 한 줄: 「전체 리뷰 목록」 items[]와 같고 mine은 모두 true다
const REVIEW_ROWS = [
  [
    7,
    '1234567',
    '조달청',
    [4, 5, 3],
    '대금은 빨리 줬어요. 과업 변경은 미리 알려 줬어요',
    'R26BK01743600',
    '청사 청소 용역',
  ],
  [
    5,
    '7654321',
    '서울특별시청',
    [3, 4, 4],
    '회의록을 바로 보내 줘서 소통이 편했습니다',
    null,
    null,
  ],
  [
    2,
    '2345678',
    '한국도로공사',
    [2, 3, 3],
    '과업 변경이 잦았지만 대금은 제때 받았습니다',
    null,
    null,
  ],
]
const REVIEWS = REVIEW_ROWS.map(
  (
    [
      reviewId,
      agencyCode,
      agencyName,
      [change, payment, communication],
      summaryLine,
      bidNo,
      bidTitle,
    ],
    index,
  ) => ({
    reviewId,
    agencyCode,
    agencyName,
    ratingChange: change,
    ratingPayment: payment,
    ratingCommunication: communication,
    summaryLine,
    author: AUTHOR,
    mine: true,
    participation: bidNo ? { bidNo, bidTitle, otherCount: 0 } : null,
    createdAt: at(16 - index * 4, 9),
    updatedAt: at(16 - index * 4, 9),
  }),
)

export const MOCK_MY_POSTS = POSTS
export const MOCK_MY_COMMENTS = COMMENTS
export const MOCK_MY_REVIEWS = REVIEWS
