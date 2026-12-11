// FR-USER-07.11 개인 회원 메뉴 이름 (순수 함수)
// 「우리 회사」 묶음(헤더 · LNB)의 제목과 첫 항목 이름. 개인 회원은 「내 조건」 · 「내 프로필」이고, 기업 회원과 비로그인은 그대로다.
// 회원 종류를 받기 전(복원 중이거나, 로그인했는데 memberType이 아직 null)에는 pending이다. 화면은 기업 이름으로 자리만 잡고
// 글자를 가려(visibility: hidden) 「우리 회사」가 보였다가 「내 조건」으로 바뀌는 깜빡임과 메뉴 밀림을 막는다.
const COMPANY_NAMES = Object.freeze({ title: '우리 회사', profile: '회사 프로필', pending: false })
const PERSONAL_NAMES = Object.freeze({ title: '내 조건', profile: '내 프로필', pending: false })
const PENDING_NAMES = Object.freeze({ ...COMPANY_NAMES, pending: true })

/**
 * @param {{ isRestoring: boolean, isLoggedIn: boolean, memberType: 'PERSONAL'|'COMPANY'|null }} auth 인증 스토어
 * @returns {{ title: string, profile: string, pending: boolean }} 묶음 제목 · 첫 항목 이름 · 받기 전인지
 */
export function companyMenuNames({ isRestoring, isLoggedIn, memberType }) {
  if (isRestoring || (isLoggedIn && memberType === null)) return PENDING_NAMES
  return isLoggedIn && memberType === 'PERSONAL' ? PERSONAL_NAMES : COMPANY_NAMES
}

// FR-USER-07.17 개인 회원이 확정됐을 때만 true (받기 전 · 기업 · 비로그인은 false). 사업자번호 숨김과 저장 본문에 쓴다.
export function isPersonalMenu(auth) {
  return companyMenuNames(auth) === PERSONAL_NAMES
}

// FR-USER-07.17 「우리 회사」 머리띠 설명. 개인 회원이면 개인 글자, 그 밖은 넘겨 받은 기업 글자 그대로다.
const PERSONAL_DESCRIPTION = '내 프로필과 맞춤 조건, 관심 기업을 관리합니다'
export function companyDescription(auth, companyText) {
  return isPersonalMenu(auth) ? PERSONAL_DESCRIPTION : companyText
}

// FR-USER-07.22 「회사 구성원」 항목을 보일지. 기업 회원(대표 · 구성원)으로 확정됐을 때만 true다.
// 이름이 바뀌는 항목(07.11)과 달리 이 항목은 회원 종류를 받기 전에는 자리도 잡지 않고 아예 없다 (USER.md 정한 것 9번).
export const COMPANY_MEMBERS_ITEM = Object.freeze({ title: '회사 구성원', to: '/company/members' })
export function showCompanyMembers({ isRestoring, isLoggedIn, memberType }) {
  return !isRestoring && isLoggedIn && memberType === 'COMPANY'
}
