// FR-USER-07.18 자격 검사 표의 칸 이름 개인 문구 · 회원 종류를 받기 전 자리 잡기
import { RouterLinkStub, flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidQualification from '@/components/biddetail/BidQualification.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/qualification', async () => {
  const fx = await import('./qualificationFixtures')
  return {
    getQualification: vi.fn(async (bidNo) => ({
      ...structuredClone(fx.QUALIFICATION),
      bidNoticeNo: bidNo,
    })),
    requestQualificationExplain: vi.fn(async () => structuredClone(fx.EXPLAIN_ACCEPTED)),
    getQualificationQuestion: vi.fn(async (id) => ({
      ...structuredClone(fx.EXPLAIN_DONE),
      questionId: id,
    })),
  }
})

let wrapper
async function mountSection(memberType) {
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 'a', member: { companyName: '(주)한빛소프트' } })
  auth.memberType = memberType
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

const head = () => wrapper.find('[data-testid="qualification-company-head"]')
const labels = () => wrapper.findAll('.qualification__company-label')

describe('BidQualification 칸 이름 개인 문구 (FR-USER-07.18)', () => {
  beforeEach(() => vi.useFakeTimers())
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('[4] 개인 회원이면 머리줄이 「내 정보」, 줄마다 라벨이 「내 정보: 」이다', async () => {
    await mountSection('PERSONAL')

    expect(head().text()).toBe('내 정보')
    expect(labels().length).toBeGreaterThan(0)
    labels().forEach((label) => expect(label.text()).toBe('내 정보:'))
    expect(head().classes()).not.toContain('qualification__who--pending')
  })

  it('[6] 기업 회원은 그대로 「우리 회사」 · 「우리 회사: 」이다', async () => {
    await mountSection('COMPANY')

    expect(head().text()).toBe('우리 회사')
    labels().forEach((label) => expect(label.text()).toBe('우리 회사:'))
    expect(head().classes()).not.toContain('qualification__who--pending')
  })

  it('[5] 회원 종류를 받기 전에는 기업 글자로 가려져 있다가, 개인으로 받으면 바뀐다', async () => {
    await mountSection(null)

    expect(head().text()).toBe('우리 회사')
    expect(head().classes()).toContain('qualification__who--pending')
    labels().forEach((label) => expect(label.classes()).toContain('qualification__who--pending'))

    useAuthStore().memberType = 'PERSONAL'
    await flushPromises()
    expect(head().text()).toBe('내 정보')
    expect(labels()[0].text()).toBe('내 정보:')
    expect(head().classes()).not.toContain('qualification__who--pending')
  })
})
