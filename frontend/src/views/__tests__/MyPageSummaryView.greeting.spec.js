import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { useAuthStore } from '@/stores/auth'

import { freezeNow, mockSummaryApis, mountSummary } from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.23 (배포 검수 12/10 R8) 입찰 현황 인사 문장: 개인 회원은 「{이름} 님이 찜한 공고의 진행 상황입니다」,
// 기업 회원은 「{회사명}에서 …」 그대로, 회원 종류를 받기 전에는 자리만 잡고 가린다 (FR-USER-07.11 · 07.17 방식).
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

let wrapper

beforeEach(() => {
  freezeNow()
  mockSummaryApis()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

// 로그인 상태 + 회원 종류(받기 전이면 null)
function login(memberType, member = {}) {
  const auth = useAuthStore()
  auth.setLogin({
    accessToken: 'a',
    member: { id: 1, name: '김예진', email: 'a@b.com', role: 'OWNER', companyId: 10, ...member },
  })
  auth.memberType = memberType
}
const desc = () => wrapper.find('.summary__desc')

describe('FR-MYPAGE-01.23 입찰 현황 인사 문장 (개인 · 기업)', () => {
  it('[1] 개인 회원은 「김예진 님이 찜한 공고의 진행 상황입니다」이고 「김예진 님」만 청록 글자다', async () => {
    login('PERSONAL', { companyName: '김예진' })

    wrapper = await mountSummary()

    expect(desc().text()).toBe('김예진 님이 찜한 공고의 진행 상황입니다')
    expect(desc().find('.summary__company').text()).toBe('김예진 님')
    expect(desc().classes()).not.toContain('summary__desc--pending')
  })

  it('[1] 개인 회원은 상호(companyName)가 이름과 달라도 이름을 쓴다', async () => {
    login('PERSONAL', { companyName: '예진디자인' })

    wrapper = await mountSummary()

    expect(desc().text()).toBe('김예진 님이 찜한 공고의 진행 상황입니다')
    expect(wrapper.text()).not.toContain('예진디자인에서')
  })

  it('[2] 기업 회원은 「{회사명}에서 찜한 공고의 진행 상황입니다」 그대로다', async () => {
    login('COMPANY', { companyName: '테스트(주)' })

    wrapper = await mountSummary()

    expect(desc().text()).toBe('테스트(주)에서 찜한 공고의 진행 상황입니다')
    expect(desc().find('.summary__company').text()).toBe('테스트(주)')
    expect(desc().classes()).not.toContain('summary__desc--pending')
  })

  it('[3] 회원 종류를 받기 전에는 문장 자리는 있지만 가려져 있고, 개인으로 정해지면 개인 문장이 보인다', async () => {
    login(null, { companyName: '김예진' })

    wrapper = await mountSummary()

    expect(desc().exists()).toBe(true)
    expect(desc().classes()).toContain('summary__desc--pending')

    useAuthStore().memberType = 'PERSONAL'
    await wrapper.vm.$nextTick()

    expect(desc().text()).toBe('김예진 님이 찜한 공고의 진행 상황입니다')
    expect(desc().classes()).not.toContain('summary__desc--pending')
  })

  it('[4] 개인 회원인데 이름이 없거나, 기업 회원인데 회사명이 없으면 문장이 없다', async () => {
    login('PERSONAL', { name: null, companyName: '김예진' })
    wrapper = await mountSummary()
    expect(desc().exists()).toBe(false)
    wrapper.unmount()

    login('COMPANY', { companyName: null })
    wrapper = await mountSummary()
    expect(desc().exists()).toBe(false)
  })

  it('[4] 받기 전인데 회사명(상호)이 없으면 자리도 없다 (드문 경우, 리뷰 제안으로 지금 동작을 고정)', async () => {
    login(null, { companyName: null })

    wrapper = await mountSummary()

    expect(desc().exists()).toBe(false)
  })
})
