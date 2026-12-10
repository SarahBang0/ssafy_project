import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { nextTick, ref } from 'vue'

import { useSectionCollectedAt } from '@/composables/useSectionCollectedAt'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

// FR-MYPAGE-01.11: 안쪽 화면이 응답 collectedAt을 묶음 틀(SectionShell)로 넘긴다. 틀 밖이면 아무것도 하지 않는다.
function mountWith(source, provide) {
  return mount(
    {
      setup() {
        useSectionCollectedAt(() => source.value)
        return () => null
      },
    },
    { global: provide ? { provide } : {} },
  )
}

describe('useSectionCollectedAt (FR-MYPAGE-01.11)', () => {
  it('값이 있으면 바로 넘기고, 바뀌면 새 값을 넘긴다', async () => {
    const seen = []
    const source = ref('2026-12-03T10:00:00+09:00')
    mountWith(source, { [SECTION_COLLECTED_KEY]: (value) => seen.push(value) })
    expect(seen).toEqual(['2026-12-03T10:00:00+09:00'])

    source.value = '2026-12-03T12:00:00+09:00'
    await nextTick()
    expect(seen).toEqual(['2026-12-03T10:00:00+09:00', '2026-12-03T12:00:00+09:00'])
  })

  it('null · 빈 값은 넘기지 않는다 (틀은 마지막 값을 그대로 둔다)', async () => {
    const seen = []
    const source = ref(null)
    mountWith(source, { [SECTION_COLLECTED_KEY]: (value) => seen.push(value) })
    source.value = ''
    await nextTick()
    expect(seen).toEqual([])
  })

  it('묶음 틀 밖에서 그리면 오류 없이 아무것도 하지 않는다', () => {
    expect(() => mountWith(ref('2026-12-03T10:00:00+09:00'))).not.toThrow()
  })
})
