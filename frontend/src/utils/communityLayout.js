// FR-BOARD-01.6 커뮤니티 틀(CommunityLayout)이 안쪽 화면에 내려 주는 값의 키.
// 틀이 provide하는 값은 「지금 글의 분류」를 정하는 함수 (category) => void 이다 (D-86 2절).
// 글 보기(01.7)가 글을 불러온 뒤 inject(CURRENT_POST_CATEGORY_KEY)로 받아 부른다.
// 값이 POST_CATEGORIES(QUESTION|INFO|BID_REVIEW|FREE)가 아니면 표시를 지운다. 틀은 글(postId)·화면이 바뀌면 값을 지운다.
export const CURRENT_POST_CATEGORY_KEY = Symbol('currentPostCategory')

// FR-MYPAGE-01.32 [2] md 미만 분류 칩: 틀이 만든 링크 목록(computed [{ key, label, to, active }])을 게시판 목록이 받아 제목 아래에 그린다.
export const CATEGORY_CHIPS_KEY = Symbol('categoryChips')
