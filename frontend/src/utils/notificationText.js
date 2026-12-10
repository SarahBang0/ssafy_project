// 알림 종류 → 칩 글자·문구·이동할 곳 (FR-NOTI-02, 07 「알림」). title이 없으면 따옴표 부분을 뺀다.
// FR-NOTI-02.8 문구 말투: 「관계 「제목」 대상 …습니다」 틀, 「…되었습니다」, 마감은 「3일 안으로 다가왔습니다」(FR-NOTI-02.9).
const quoted = (title) => (title ? ` 「${title}」` : '')

const TYPES = {
  WATCH_DEADLINE: {
    chip: '찜',
    group: 'bid',
    text: (title) => `찜한${quoted(title)} 공고 마감이 3일 안으로 다가왔습니다`,
  },
  WATCH_CHANGED: {
    chip: '변경',
    group: 'bid',
    text: (title) => `찜한${quoted(title)} 공고 내용이 변경되었습니다`,
  },
  WATCH_CANCELED: {
    chip: '취소',
    group: 'bid',
    text: (title) => `찜한${quoted(title)} 공고가 취소되었습니다`,
  },
  PRE_SPEC_BID_OPENED: {
    chip: '사전규격',
    group: 'bid',
    text: (title) => `찜한${quoted(title)} 사전규격의 본공고가 올라왔습니다`,
  },
  MATCH_NEW: {
    chip: '맞춤',
    group: 'bid',
    text: (title) => `맞춤 조건에 맞는${quoted(title)} 공고가 올라왔습니다`,
  },
  AGENCY_NEW: {
    chip: '관심 기관',
    group: 'bid',
    text: (title) => `팔로우한 기관에${quoted(title)} 공고가 올라왔습니다`,
  },
  COMMENT_NEW: {
    chip: '댓글',
    group: 'community',
    text: (title) => `내 글${quoted(title)}에 새 댓글이 달렸습니다`,
  },
}

export function notificationChip(item) {
  return TYPES[item.type]?.chip ?? '알림'
}

export function notificationMessage(item) {
  return TYPES[item.type]?.text(item.title) ?? item.title ?? '새 알림이 있습니다'
}

/** 'bid'(공고) | 'community'(커뮤니티) | null */
export function notificationGroup(item) {
  return TYPES[item.type]?.group ?? null
}

/** 누르면 갈 주소. 갈 곳이 없으면 null. */
export function notificationTarget(item) {
  // MATCH_NEW의 linkId는 공고번호다. 없을 때만 맞춤 공고 목록으로 간다 (BUG-920)
  if (!item.linkId) return item.type === 'MATCH_NEW' ? '/recommended' : null
  if (item.type === 'COMMENT_NEW') return `/posts/${encodeURIComponent(item.linkId)}`
  return TYPES[item.type] ? `/bids/${encodeURIComponent(item.linkId)}` : null
}
