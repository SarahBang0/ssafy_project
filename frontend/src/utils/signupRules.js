// 가입 폼 칸 검사 (순수 함수, FR-USER-01.6). 경계·문구는 백엔드 01.1과 같다.
// 칸마다 통과면 null, 틀리면 칸 아래에 보일 문구를 돌려준다.
import { validateEmail } from '@/utils/emailRule'

// FR-MYPAGE-01.17: 화면 글은 하십시오체
export const EMAIL_MESSAGE = '이메일 형식이 올바르지 않습니다'
export const PASSWORD_MESSAGE = '비밀번호는 8~64자, 영문과 숫자를 포함해야 합니다'
export const PASSWORD_CONFIRM_MESSAGE = '비밀번호가 서로 달라요'
export const NAME_MESSAGE = '이름은 1~50자로 입력해 주세요'
export const COMPANY_NAME_MESSAGE = '회사명은 1~100자로 입력해 주세요'
// FR-USER-07.12: 초대 코드 갈래. 형식 검사는 하지 않고(서버가 대문자·공백을 정리한다) 비었는지만 본다
export const INVITE_CODE_EMPTY_MESSAGE = '초대 코드를 입력해 주십시오'
export const INVITE_CODE_INVALID_MESSAGE = '초대 코드가 올바르지 않습니다'
export const COMPANY_OR_CODE_MESSAGE = '회사명이나 초대 코드 중 하나만 입력해 주십시오'
export const PERSONAL_INVITE_MESSAGE = '개인 회원은 초대 코드를 쓸 수 없습니다'
// FR-USER-07.13: 개인 갈래의 상호(선택). 서버 400 회사명 길이 문구가 개인 갈래에서는 상호 칸 문구가 된다
export const TRADE_NAME_MESSAGE = '상호는 100자까지 입력할 수 있습니다'
export const TRADE_NAME_HELP = '비워 두면 이름이 게시판 글쓴이로 보입니다'

// 가입 400 서버 원문(백엔드 MemberInputValidator). 화면 글과 다르며 서버 문구와 글자로 비교할 때만 쓴다.
// 서버 문구를 바꿀 때 함께 고친다 (USER.md FR-USER-01 정한 것 18번, FR-MYPAGE-01.17)
export const SERVER_EMAIL_MESSAGE = '이메일 형식이 올바르지 않아요'
export const SERVER_PASSWORD_MESSAGE = '비밀번호는 8~64자, 영문과 숫자를 포함해야 해요'

// FR-USER-07.12: 갈래 조합 400 서버 원문(서버 07.4). 서버 문구를 바꿀 때 함께 고친다
export const SERVER_COMPANY_OR_CODE_MESSAGE = '회사명이나 초대 코드 중 하나만 입력해 주세요'
export const SERVER_PERSONAL_INVITE_MESSAGE = '개인 회원은 초대 코드를 쓸 수 없어요'

export const NAME_MAX_LENGTH = 50
export const COMPANY_NAME_MAX_LENGTH = 100

// 0x20~0x7E(ASCII 인쇄 문자)만 8~64자, 영문·숫자 각 하나 이상. 앞뒤 공백도 그대로 센다.
const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)[\x20-\x7E]{8,64}$/

// 앞뒤 공백을 뺀 뒤 글자(코드포인트) 수가 1~max이면 통과
function validateTrimmedLength(value, max, message) {
  const length = typeof value === 'string' ? [...value.trim()].length : 0
  return length >= 1 && length <= max ? null : message
}

/** 이메일. 형식 규칙은 로그인과 같고, 가입에서는 빈 값도 형식 문구 하나다. */
export function validateSignupEmail(value) {
  return validateEmail(value) === null ? null : EMAIL_MESSAGE
}

export function validateSignupPassword(value) {
  return typeof value === 'string' && PASSWORD_PATTERN.test(value) ? null : PASSWORD_MESSAGE
}

// FR-MYPAGE-01.29: 새 비밀번호를 정하는 칸(내 정보 · 가입 · 재설정)의 조건 바로 알림. current는 지금 칸 오류다.

/** 칸에서 나올 때. 값이 있고 조건에 안 맞으면 조건 문구, 비었거나 맞으면 지금 오류 그대로. */
export function passwordErrorOnBlur(value, current) {
  return value !== '' && validateSignupPassword(value) !== null ? PASSWORD_MESSAGE : current
}

/** 고칠 때. 조건 오류는 아직 안 맞으면 남고 맞거나 비면 사라진다. 다른 오류는 바로 사라진다. */
export function passwordErrorOnInput(value, current) {
  return current === PASSWORD_MESSAGE ? passwordErrorOnBlur(value, '') : ''
}

/** 비밀번호와 앞뒤 공백까지 그대로 비교한다. 확인 칸이 비어 있어도 비밀번호가 있으면 다르다. */
export function validateSignupPasswordConfirm(password, confirm) {
  return password === confirm ? null : PASSWORD_CONFIRM_MESSAGE
}

export function validateSignupName(value) {
  return validateTrimmedLength(value, NAME_MAX_LENGTH, NAME_MESSAGE)
}

export function validateSignupCompanyName(value) {
  return validateTrimmedLength(value, COMPANY_NAME_MAX_LENGTH, COMPANY_NAME_MESSAGE)
}

/** 초대 코드. 앞뒤 공백을 뺀 값이 비면 틀린 것이고, 그 밖 형식은 서버가 본다 (FR-USER-07.12). */
export function validateSignupInviteCode(value) {
  return typeof value === 'string' && value.trim() !== '' ? null : INVITE_CODE_EMPTY_MESSAGE
}

/** 개인 갈래의 상호(선택, FR-USER-07.13). 앞뒤 공백을 뺀 값이 비면 통과, 있으면 100자까지. */
export function validateSignupTradeName(value) {
  if (typeof value !== 'string' || value.trim() === '') return null
  return validateTrimmedLength(value, COMPANY_NAME_MAX_LENGTH, TRADE_NAME_MESSAGE)
}
