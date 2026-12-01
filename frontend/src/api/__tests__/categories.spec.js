import { describe, expect, it } from 'vitest'

import { getCategories } from '../categories.js'

// FR-BID-02.12 분류 목록 (API가 나올 때까지 상수 목)
describe('getCategories (FR-BID-02.12)', () => {
  it('[4] 분류 이름 배열을 Promise로 돌려주고, 이름은 샘플의 실제 값 17개이고 앞뒤 공백 없는 글자다', async () => {
    const names = await getCategories()

    expect(names).toHaveLength(17)
    expect(names).toContain('SW 및 시스템 개발')
    // 실제 값에 쉼표가 들어 있다. 쉼표에서 둘로 나누지 않는다 (PR #246 리뷰)
    expect(names).toContain('시설물관리, 청소 등')
    expect(names).not.toContain('청소 등')
    for (const name of names) {
      expect(typeof name).toBe('string')
      expect(name).toBe(name.trim())
      expect(name).not.toBe('')
    }
    expect(new Set(names).size).toBe(names.length)
  })

  it('[4] 돌려준 배열을 바꿔도 다음 호출에 영향이 없다', async () => {
    const first = await getCategories()
    first.push('바꿈')

    expect(await getCategories()).not.toContain('바꿈')
  })
})
