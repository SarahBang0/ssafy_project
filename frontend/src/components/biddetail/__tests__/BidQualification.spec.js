import { afterEach, describe, expect, it } from 'vitest'
import { RouterLinkStub, flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidQualification from '@/components/biddetail/BidQualification.vue'
import { useAuthStore } from '@/stores/auth'

// FR-BID-06 자격 검사 구역 (데이터는 api/qualification.js의 목)
let wrapper
async function mountSection(loggedIn) {
  if (loggedIn) {
    useAuthStore().setLogin({ accessToken: 'a', member: { companyName: '(주)한빛소프트' } })
  }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/bids/R1')
  wrapper = mount(BidQualification, {
    props: { bidNo: 'R1' },
    global: { plugins: [router], stubs: { RouterLink: RouterLinkStub } },
  })
  await flushPromises()
}

describe('FR-BID-06 우리 회사 자격 검사', () => {
  afterEach(() => wrapper?.unmount())

  it('비로그인이면 검사하지 않고 로그인 안내를 보인다', async () => {
    await mountSection(false)

    expect(wrapper.text()).toContain('로그인하면')
    expect(wrapper.find('table').exists()).toBe(false)
  })

  it('판정별로 줄 색이 다르고 목 데이터 표시가 있다', async () => {
    await mountSection(true)

    const rows = wrapper.findAll('tbody tr')
    expect(rows.map((row) => row.classes()[0])).toEqual([
      'qualification__row--ok',
      'qualification__row--mute',
      'qualification__row--mute',
      'qualification__row--warn',
    ])
    expect(wrapper.find('.qualification__overall').text()).toBe('확인 필요')
    expect(wrapper.text()).toContain('4개 항목 중 충족 1 · 확인 필요 2 · 미충족 1')
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(true)
  })
})
