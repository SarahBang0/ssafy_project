// FR-BOARD-01.9 글쓰기 입력 검사 (순수 함수). 경계·문구는 백엔드 BOARD-01.2와 같다 (BOARD.md 정한 것 7번).
// 서버가 마지막에 다시 검사하므로, 화면은 같은 순서(분류 → 제목 → 본문)·같은 세기(코드포인트)로 먼저 거른다.
import { POST_CATEGORIES } from '@/utils/postCategories'

export const TITLE_MAX_LENGTH = 100
export const CONTENT_MAX_LENGTH = 2000

export const CATEGORY_MESSAGE = '분류를 선택해 주십시오'
export const TITLE_LENGTH_MESSAGE = '제목은 1~100자로 입력해 주십시오'
export const TITLE_ONE_LINE_MESSAGE = '제목은 한 줄로 입력해 주십시오'
export const CONTENT_EMPTY_MESSAGE = '내용을 입력해 주십시오'
export const CONTENT_TOO_LONG_MESSAGE = '내용은 2,000자까지 쓸 수 있습니다'
export const TRY_LATER_MESSAGE = '잠시 후 다시 시도해 주십시오'

// 서버 400 message → 칸. 서버 문구는 「카테고리」이고 화면 칸 이름은 「분류」라 화면 문구로 바꿔 보인다 (정한 것 10번).
// 키는 서버(PostInputValidator)가 보내는 글자 그대로다. 화면 문구(하십시오체, FR-BOARD-02.7)와 달라도 키는 바꾸지 않는다.
// 서버 문구를 바꿀 때는 함께 고친다. 여기에 없는 400 문구는 폼 위에 그대로 보인다.
const SERVER_FIELD_BY_MESSAGE = {
  '카테고리를 골라 주세요': { field: 'category', text: CATEGORY_MESSAGE },
  '제목은 1~100자로 입력해 주세요': { field: 'title', text: TITLE_LENGTH_MESSAGE },
  '제목은 한 줄로 입력해 주세요': { field: 'title', text: TITLE_ONE_LINE_MESSAGE },
  '내용을 입력해 주세요': { field: 'content', text: CONTENT_EMPTY_MESSAGE },
  '내용은 2,000자까지 쓸 수 있어요': { field: 'content', text: CONTENT_TOO_LONG_MESSAGE },
}

// 화면 순서. 첫 틀린 칸 포커스도 이 순서다
export const FIELD_ORDER = ['category', 'title', 'content']

// 서버(Java String.strip·isBlank)가 공백으로 보는 글자. JS trim()과 달리 U+00A0·U+2007·U+202F·U+FEFF는 공백이 아니다.
const WHITESPACE =
  '[\\t\\n\\u000B\\f\\r\\u001C-\\u001F \\u1680\\u2000-\\u2006\\u2008-\\u200A\\u2028\\u2029\\u205F\\u3000]'
const EDGE_WHITESPACE = new RegExp(`^${WHITESPACE}+|${WHITESPACE}+$`, 'g')
const BLANK = new RegExp(`^${WHITESPACE}*$`)

/** 글자(코드포인트) 수. 이모지는 1자, `\r\n`은 2자다. */
export function countChars(value) {
  return [...value].length
}

/** 서버(isBlank) 기준으로 비었거나 공백·줄바꿈뿐인지 (FR-BOARD-04.10 댓글 쓰기가 같은 기준을 쓴다). */
export function isBlankText(value) {
  return BLANK.test(value)
}

/** 칸마다 검사한다. 통과한 칸은 키가 없고, 틀린 칸은 칸 아래에 보일 문구가 있다. */
export function validatePost({ category, title, content }) {
  const errors = {}
  if (!POST_CATEGORIES.some((item) => item.value === category)) {
    errors.category = CATEGORY_MESSAGE
  }

  const stripped = title.replace(EDGE_WHITESPACE, '')
  const titleLength = countChars(stripped)
  if (titleLength < 1 || titleLength > TITLE_MAX_LENGTH) {
    errors.title = TITLE_LENGTH_MESSAGE
  } else if (/[\n\r]/.test(stripped)) {
    errors.title = TITLE_ONE_LINE_MESSAGE
  }

  if (BLANK.test(content)) {
    errors.content = CONTENT_EMPTY_MESSAGE
  } else if (countChars(content) > CONTENT_MAX_LENGTH) {
    errors.content = CONTENT_TOO_LONG_MESSAGE
  }
  return errors
}

/** 틀린 칸 중 화면에서 가장 앞선 칸. 없으면 null. */
export function firstInvalidField(errors) {
  return FIELD_ORDER.find((field) => errors[field]) ?? null
}

/** 서버 400 오류가 어느 칸의 문구인지. 맞는 칸이 없으면 null. 돌려주는 값은 `{ field, text }`. */
export function fieldErrorFromServer(error) {
  if (error?.status !== 400 || error?.code !== 'INVALID_INPUT') return null
  return SERVER_FIELD_BY_MESSAGE[error.message] ?? null
}
