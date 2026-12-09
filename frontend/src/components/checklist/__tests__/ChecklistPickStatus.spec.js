import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { reactive } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'

import ChecklistPickStatus from '@/components/checklist/ChecklistPickStatus.vue'

// FR-PLAN-06 담기 결과 · 실패 · 20개 안내 (06.5 · 06.6 공용)
const router = createRouter({
  history: createMemoryHistory(),
  routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
})

const pickOf = (over = {}) =>
  reactive({ full: false, failed: false, result: null, sending: false, submit: vi.fn(), ...over })
const mountStatus = (pick) =>
  mount(ChecklistPickStatus, { props: { pick }, global: { plugins: [router] } })

describe('ChecklistPickStatus', () => {
  it('아무 일도 없으면 글자가 없다', () => {
    expect(mountStatus(pickOf()).text()).toBe('')
  })

  it('20개면 「한 번에 20개까지 담을 수 있습니다」', () => {
    expect(mountStatus(pickOf({ full: true })).text()).toBe('한 번에 20개까지 담을 수 있습니다')
  })

  it('성공 문구와 「보드에서 보기」(/plans)', () => {
    const wrapper = mountStatus(pickOf({ result: { added: 3, skipped: 2 } }))
    expect(wrapper.text()).toContain('3개를 담았습니다 · 2개는 이미 있습니다')
    expect(wrapper.get('a').text()).toBe('보드에서 보기')
    expect(wrapper.get('a').attributes('href')).toBe('/plans')
  })

  it('실패면 문구와 「다시 시도」, 누르면 다시 담는다', async () => {
    const pick = pickOf({ failed: true })
    const wrapper = mountStatus(pick)
    expect(wrapper.get('[role="alert"]').text()).toBe('체크리스트에 담지 못했습니다')
    await wrapper.get('button').trigger('click')
    expect(pick.submit).toHaveBeenCalledTimes(1)
  })
})
