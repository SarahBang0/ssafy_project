import { formatWon } from '@/utils/moneyText'

// 접힌 「상세 검색」에 보이는 적용한 조건 칩 (FR-BID-02.22, 확정 시안 312:3838). 순수 함수다.
// 칩 하나를 빼면 그 칩의 keys만 지운 필터로 다시 검색한다 (예산 · 마감일은 두 칸이 칩 하나).

/**
 * @param {{ agency?: string, minPrice?: number, maxPrice?: number, closeFrom?: string, closeTo?: string,
 *   category?: string, negotiation?: boolean, includeClosed?: boolean }} filter 지금 적용한 패널 조건 (02.8 출력의 일부)
 * @param {{ preSpec?: boolean }} options preSpec이면 사전규격 탭 문구를 쓰고 분류 · 협상 칩은 만들지 않는다 (FR-BID-02.38, 기본은 공고)
 * @returns {{ key: string, label: string, keys: string[] }[]}
 */
// 「이름: 시작 ~ 끝」. 한쪽이 없으면 그쪽 글자와 빈칸을 뺀다 (「금액: 1억원 ~」, 「마감일: ~ 12/10」)
const range = (name, from, to) => `${name}: ${[from, '~', to].filter(Boolean).join(' ')}`

export function toFilterChips(filter = {}, { preSpec = false } = {}) {
  const has = (key) => filter[key] !== undefined && filter[key] !== null && filter[key] !== ''
  const chips = []
  if (!preSpec && has('category'))
    chips.push({ key: 'category', label: `분류: ${filter.category}`, keys: ['category'] })
  if (has('agency'))
    chips.push({ key: 'agency', label: `수요기관: ${filter.agency}`, keys: ['agency'] })
  if (has('minPrice') || has('maxPrice')) {
    const min = has('minPrice') ? formatWon(filter.minPrice) : ''
    const max = has('maxPrice') ? formatWon(filter.maxPrice) : ''
    chips.push({
      key: 'price',
      label: range('금액', min, max),
      keys: ['minPrice', 'maxPrice'],
    })
  }
  if (has('closeFrom') || has('closeTo')) {
    const short = (date) => (date ? date.slice(5).replace('-', '/') : '')
    chips.push({
      key: 'close',
      label: range(
        preSpec ? '의견 마감일' : '마감일',
        short(filter.closeFrom),
        short(filter.closeTo),
      ),
      keys: ['closeFrom', 'closeTo'],
    })
  }
  if (!preSpec && filter.negotiation === true)
    chips.push({ key: 'negotiation', label: '제안서로 평가하는 공고만', keys: ['negotiation'] })
  if (filter.includeClosed === true)
    chips.push({
      key: 'includeClosed',
      label: preSpec ? '의견 마감 지난 사전규격 포함' : '마감 지난 공고 포함',
      keys: ['includeClosed'],
    })
  return chips
}
