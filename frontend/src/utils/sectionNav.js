import { COMPANY_MEMBERS_ITEM } from '@/utils/memberMenu'

// 헤더 묶음별 LNB 항목 (FR-MYPAGE-01.7, 확정 시안 244:3811 · D-94 2절). 라우트 meta.section이 이 키를 가리킨다.
// 커뮤니티는 분류가 있어 CommunityLayout이 따로 그린다.
export const SECTIONS = {
  bids: {
    title: '공고',
    description: '나라장터에 올라온 입찰 공고와 사전규격을 모아 보여 드립니다',
    items: [
      { key: 'bids', label: '전체 공고', to: '/bids' },
      { key: 'recommended', label: '맞춤 공고', to: '/recommended' },
    ],
  },
  manage: {
    title: '입찰 관리',
    description: '찜한 공고와 입찰 준비 과정을 한곳에서 관리합니다',
    items: [
      { key: 'summary', label: '입찰 현황', to: '/me' },
      { key: 'watches', label: '찜한 공고', to: '/me/watches' },
      { key: 'plans', label: '입찰 진행 보드', to: '/plans' },
    ],
  },
  company: {
    title: '우리 회사',
    description: '회사 프로필과 맞춤 조건, 관심 기업을 관리합니다',
    items: [
      { key: 'profile', label: '회사 프로필', to: '/company' },
      { key: 'conditions', label: '맞춤 조건', to: '/company/conditions' },
      { key: 'follows', label: '관심 기업', to: '/me/follows' },
    ],
  },
  // 디자인 시안 v2 E1 377:8604 (FR-USER-03.16): 마이페이지 묶음. 시안의 「내 활동(내 글 · 댓글 · 내 리뷰)」은 서버가 없어 뺀다 (12/08 예진)
  mypage: {
    title: '마이페이지',
    description: '알림과 내 정보를 확인합니다',
    items: [
      { key: 'notifications', label: '알림', to: '/me/notifications' },
      // FR-NOTI-04.7: 알림 설정 화면 탭. 가장 긴 주소만 켜지므로 설정 화면에서 「알림」은 꺼진다
      { key: 'notification-settings', label: '알림 설정', to: '/me/notifications/settings' },
      { key: 'account', label: '내 정보', to: '/me/account' },
    ],
  },
}

const isUnder = (path, base) => path === base || path.startsWith(`${base}/`)

/**
 * 묶음의 항목에 지금 화면 표시(active)를 붙여 돌려준다. 주소가 맞는 항목 중 가장 긴 주소 하나만 켠다
 * (/me/watches에서 「입찰 현황」(/me)은 꺼진다). 모르는 묶음이면 빈 배열. 순수 함수다.
 *
 * @param {string} section SECTIONS의 키
 * @param {string} path 지금 주소의 path (쿼리 없음)
 * @param {{ companyMembers?: boolean }} [options] companyMembers: 「우리 회사」에 「회사 구성원」을 더할지
 * @returns {{ key: string, label: string, to: string, active: boolean }[]}
 */
export function sectionItems(section, path, { companyMembers = false } = {}) {
  const items = [...(SECTIONS[section]?.items ?? [])]
  // FR-USER-07.22: 기업 회원에게만 「관심 기업」 다음에 「회사 구성원」을 끼운다 (SECTIONS 개요에는 넣지 않는다)
  if (section === 'company' && companyMembers) {
    items.push({ key: 'members', label: COMPANY_MEMBERS_ITEM.title, to: COMPANY_MEMBERS_ITEM.to })
  }
  const best = items
    .filter((item) => isUnder(path, item.to))
    .sort((a, b) => b.to.length - a.to.length)[0]
  return items.map((item) => ({ ...item, active: item === best }))
}
