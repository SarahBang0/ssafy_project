// FR-BOARD-01.6 커뮤니티 틀(CommunityLayout)이 안쪽 화면에 내려 주는 값의 키.
// 틀이 provide하는 값은 「지금 글의 분류」를 정하는 함수 (category) => void 이다 (D-86 2절).
// 글 보기(01.7)가 글을 불러온 뒤 inject(CURRENT_POST_CATEGORY_KEY)로 받아 부른다.
// 값이 POST_CATEGORIES(QUESTION|INFO|BID_REVIEW|FREE)가 아니면 표시를 지운다. 틀은 글(postId)·화면이 바뀌면 값을 지운다.
export const CURRENT_POST_CATEGORY_KEY = Symbol('currentPostCategory')

// 「글쓰기」 버튼을 보일 화면 (목록·글 보기). LNB 버튼(md 이상)과 제목 줄 버튼(md 미만)이 같이 쓴다.
const WRITE_BUTTON_ROUTE_NAMES = ['posts', 'post-detail']
export function showsWriteButton(routeName) {
  return WRITE_BUTTON_ROUTE_NAMES.includes(routeName)
}
