// 검색창 입력 → 결과 표 (FR-BID-01.9 홈 · FR-BID-02.11 검색). 두 컴포넌트 테스트가 같은 표를 쓴다 (정한 것 34번).
// keyword는 앞뒤 공백을 지운 검색어이고, 비면 undefined(검색어 없음)다. 결과를 어떻게 받는지는 쓰는 쪽이 바꾼다
// (홈: router.push 인자, 검색 화면: update:keyword 값).

export const SEARCH_CASES = [
  { label: '앞뒤 공백을 지운다', input: '  시스템 구축  ', keyword: '시스템 구축' },
  { label: '빈 칸은 검색어 없음', input: '', keyword: undefined },
  { label: '공백뿐이면 검색어 없음', input: '   ', keyword: undefined },
]

// 한글 조합 중 Enter는 검색이 아니고, 그 뒤 일반 Enter는 검색이다.
export const COMPOSING_CASE = { input: '시스템', keyword: '시스템' }

export async function typeText(wrapper, value) {
  await wrapper.find('input').setValue(value)
}

export async function pressEnter(wrapper, { composing = false } = {}) {
  await wrapper.find('input').trigger('keydown', { key: 'Enter', isComposing: composing })
}

export async function clickSearch(wrapper) {
  const button = wrapper.findAll('button').find((b) => b.text() === '검색')
  await button.trigger('click')
}
