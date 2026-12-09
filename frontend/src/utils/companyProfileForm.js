// FR-USER-03.10 사업자번호·지역·업종 함수 (순수 함수).
// 회사 프로필 폼(03.12·03.13)이 칸 글자 ↔ 보낼 값을 바꾸는 데 쓴다. Vue·API를 부르지 않는다.

const BUSINESS_NO_ERROR = '사업자번호는 숫자 10자리로 입력해 주십시오'
const INDUSTRY_LENGTH_ERROR = '업종은 100자까지 입력할 수 있습니다'
const INDUSTRY_MAX_LENGTH = 100

// 서버(Java Character.isWhitespace)가 공백으로 보는 글자인지 코드포인트로 판정한다.
// conditionForm.js·planChecklistTitle.js·WatchMemoLine.vue와 같은 범위, 합치기는 backlog(FR-USER-04 2026-12-02 줄).
// NBSP(0xA0)·0x2007·0x202F·0x85·0xFEFF는 글자다. JS trim()·\s와 범위가 달라 쓰지 않는다.
function isServerBlank(code) {
  return (
    (code >= 0x9 && code <= 0xd) ||
    (code >= 0x1c && code <= 0x20) ||
    code === 0x1680 ||
    (code >= 0x2000 && code <= 0x2006) ||
    (code >= 0x2008 && code <= 0x200a) ||
    code === 0x2028 ||
    code === 0x2029 ||
    code === 0x205f ||
    code === 0x3000
  )
}

/**
 * 앞뒤 서버 공백을 지운다 (안쪽 공백은 그대로). 정한 것 21·22번.
 * @param {string|null|undefined} value 칸에 적힌 글자 (null·undefined는 빈 글자)
 * @returns {string} 앞뒤 서버 공백을 뺀 글자
 */
function strip(value) {
  const chars = [...String(value ?? '')]
  let start = 0
  let end = chars.length
  while (start < end && isServerBlank(chars[start].codePointAt(0))) start++
  while (end > start && isServerBlank(chars[end - 1].codePointAt(0))) end--
  return chars.slice(start, end).join('')
}

/**
 * 사업자번호를 칸에 보일 모양으로 바꾼다 (정한 것 21번, 수용 기준 1).
 * @param {string|null|undefined} value 서버가 준 사업자번호
 * @returns {string} 숫자 10자리면 `123-45-67890`, null·undefined면 빈 글자, 그 밖은 받은 그대로
 */
export function formatBusinessNo(value) {
  if (value == null) return ''
  if (/^[0-9]{10}$/.test(value))
    return `${value.slice(0, 3)}-${value.slice(3, 5)}-${value.slice(5)}`
  return value
}

/**
 * 사업자번호 칸을 읽어 보낼 값을 만든다 (정한 것 21번, 수용 기준 2).
 * @param {string|null|undefined} text 칸에 적힌 글자
 * @returns {{ value: string|null, error: string|null }} 비면 value null, 숫자 10자리면 숫자만, 그 밖은 오류 문구
 */
export function readBusinessNo(text) {
  const digits = strip(text).replaceAll('-', '')
  if (digits === '') return { value: null, error: null }
  if (/^[0-9]{10}$/.test(digits)) return { value: digits, error: null }
  return { value: null, error: BUSINESS_NO_ERROR }
}

/**
 * 업종 칸을 읽어 보낼 값을 만든다 (정한 것 22번, 수용 기준 3).
 * @param {string|null|undefined} text 칸에 적힌 글자
 * @returns {{ value: string|null, error: string|null }} 비면 value null, 100자(코드포인트) 이하면 정리한 글자, 넘으면 오류 문구
 */
export function readIndustry(text) {
  const industry = strip(text)
  if (industry === '') return { value: null, error: null }
  if ([...industry].length > INDUSTRY_MAX_LENGTH)
    return { value: null, error: INDUSTRY_LENGTH_ERROR }
  return { value: industry, error: null }
}

/**
 * 서버가 준 지역 글자를 시·도와 시·군·구 두 칸으로 나눈다 (정한 것 24번, 수용 기준 4).
 * 시·군·구는 고른 시·도의 districts 안에서만 찾는다.
 * @param {string|null|undefined} region 서버가 준 지역 (`"경기도 수원시"`·`"경기도"`)
 * @param {{ name: string, districts: string[] }[]} regions 지역 목록
 * @returns {{ province: string|null, district: string|null, missing: boolean }} 목록에 없으면 둘 다 null에 missing true
 */
export function splitRegion(region, regions) {
  if (region == null || region === '') return { province: null, district: null, missing: false }
  const gap = region.indexOf(' ')
  const province = gap === -1 ? region : region.slice(0, gap)
  const district = gap === -1 ? null : region.slice(gap + 1)
  const found = regions.find((item) => item.name === province)
  if (found && (district === null || found.districts.includes(district))) {
    return { province, district, missing: false }
  }
  return { province: null, district: null, missing: true }
}

/**
 * 두 칸 값을 서버에 보낼 지역 글자로 합친다 (정한 것 23번, 수용 기준 5).
 * @param {string|null} province 시·도 (없으면 null)
 * @param {string|null} district 시·군·구 (없으면 null)
 * @returns {string|null} 시·도 없음 null, 시·도만 `"경기도"`, 둘 다 `"경기도 수원시"` (공백 한 칸)
 */
export function joinRegion(province, district) {
  if (!province) return null
  if (!district) return province
  return `${province} ${district}`
}
