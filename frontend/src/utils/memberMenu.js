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
