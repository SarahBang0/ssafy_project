import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'

// FR-BID-01.10 체크리스트 9: 공통 BidCardSkeleton (홈 두 구역·검색 결과가 쓴다)

describe('BidCardSkeleton', () => {
  it('[9] 카드 모양 안에 스켈레톤 조각이 있고 글자·버튼은 없다', () => {
    const w = mount(BidCardSkeleton)

    expect(w.find('.v-card').exists()).toBe(true)
    expect(w.find('.v-skeleton-loader').exists()).toBe(true)
    expect(w.text()).toBe('')
    expect(w.find('button').exists()).toBe(false)
    expect(w.find('a').exists()).toBe(false)
  })

  it('[9] 읽기 프로그램에는 감춘다: aria-hidden이고 role="alert"·aria-live 조각이 없다', () => {
    const w = mount(BidCardSkeleton)

    expect(w.attributes('aria-hidden')).toBe('true')
    expect(w.findAll('[role="alert"]')).toHaveLength(0)
    expect(w.findAll('[aria-live]')).toHaveLength(0)
    expect(w.findAll('[role="status"]')).toHaveLength(0)
  })
})
