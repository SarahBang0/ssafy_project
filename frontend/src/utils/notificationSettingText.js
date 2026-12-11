// 알림 설정 화면의 종류별 이름·설명 (FR-NOTI-04.5, 하십시오체). 모르는 종류는 「기타 알림」이고 설명은 없다.
// FR-FOLLOW-03.11: AGENCY_NEW(관심 기관 새 공고)를 더했다.
// FR-USER-07.24: MEMBER_JOINED(구성원 합류)를 더했다. 이 줄은 기업 대표에게만 보인다 (memberJoinedSetting).
import { companyMenuNames } from '@/utils/memberMenu'

const TEXT = {
  PRE_SPEC_BID_OPENED: {
    name: '사전규격 → 본공고 공개',
    description: '찜한 사전규격이 본공고로 올라오면 알려 드립니다',
  },
  WATCH_DEADLINE: {
    name: '찜한 공고 마감 임박',
    description: '찜한 공고 마감 3일 전에 알려 드립니다',
  },
  WATCH_CHANGED: { name: '찜한 공고 변경', description: '찜한 공고가 정정되면 알려 드립니다' },
  WATCH_CANCELED: { name: '찜한 공고 취소', description: '찜한 공고가 취소되면 알려 드립니다' },
  COMMENT_NEW: { name: '내 글의 새 댓글', description: '내가 쓴 글에 댓글이 달리면 알려 드립니다' },
  MATCH_NEW: {
    name: '맞춤 새 공고',
    description: '맞춤 조건에 맞는 새 공고가 나오면 알려 드립니다',
  },
  AGENCY_NEW: {
    name: '관심 기관 새 공고',
    description: '팔로우한 기관에 새 공고가 올라오면 알려 드립니다',
  },
  MEMBER_JOINED: {
    name: '구성원 합류',
    description: '초대 코드로 새 구성원이 우리 회사에 합류하면 알려 드립니다',
  },
}

export function notificationSettingText(type) {
  return TEXT[type] ?? { name: '기타 알림', description: '' }
}

/**
 * 알림 설정의 「구성원 합류」 줄을 어떻게 그릴지 (FR-USER-07.24). 알림은 대표에게만 생기므로 대표에게만 보인다.
 * 회원 종류를 받기 전에는 07.11처럼 자리만 잡고 가린다(pending). 줄이 목록 맨 끝이라 가렸다 빼도 다른 줄은 밀리지 않는다.
 * @param {{ isRestoring: boolean, isLoggedIn: boolean, memberType: 'PERSONAL'|'COMPANY'|null, member: { role?: string } | null }} auth
 * @returns {'show'|'pending'|'hide'}
 */
export function memberJoinedSetting(auth) {
  if (companyMenuNames(auth).pending) return 'pending'
  return auth.memberType === 'COMPANY' && auth.member?.role === 'OWNER' ? 'show' : 'hide'
}
