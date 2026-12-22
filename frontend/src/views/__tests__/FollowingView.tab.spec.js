import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getFollowingAgencies } from '@/api/agencies'
import { getMyFollowers, getMyFollowing } from '@/api/companyCards'
import { useAuthStore } from '@/stores/auth'
import FollowingView from '@/views/FollowingView.vue'

// BUG-1738 (D-118 2번): 관심 기업 화면은 주소 ?tab=로 탭을 연다.
// ?tab=followers → 「팔로워」, ?tab=agencies → 「관심 기관」, tab 없음 → 「팔로잉」.
// 그 밖의 값(대소문자 다름·빈 값 포함)은 「팔로잉」이고 주소는 고치지 않는다.
// 탭을 누르면 router.replace로 주소를 바꾼다 (「팔로잉」은 tab 키 제거, 다른 query 키는 보존).
vi.mock('@/api/companyCards')
vi.mock('@/api/follows')
vi.mock('@/api/agencies')

const row = (companyId, extra = {}) => ({
  companyId,
  companyName: `회사${companyId}`,
  industry: 'SW',
  regionName: '서울',
  following: true,
  followedAt: '2026-12-05T10:00:00+09:00',
  latestPostTitle: null,
  ...extra,
})
const pageOf = (items, extra = {}) => ({
  items,
  page: 1,
  size: 20,
  totalCount: items.length,
  ...extra,
})
const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '우리(주)',
}

let router
let wrapper

async function openAt(path) {
  useAuthStore().setLogin({ accessToken: 'a', member })
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/me/follows', component: { template: '<div />' } },
      { path: '/:any(.*)*', component: { template: '<div />' } }, // 줄 링크(/companies/1 등) 경고 방지
    ],
  })
  await router.push(path)
  wrapper = mount(FollowingView, { global: { plugins: [router] } })
  await flushPromises()
}

const tabEl = (key) => wrapper.find(`[data-tab="${key}"]`)
const selected = () =>
  wrapper.findAll('[role="tab"]').filter((t) => t.attributes('aria-selected') === 'true')
const selectedLabels = () => selected().map((t) => t.attributes('data-tab'))
const query = () => router.currentRoute.value.query
const click = async (key) => {
  await tabEl(key).trigger('click')
  await flushPromises()
}

beforeEach(() => {
  vi.mocked(getMyFollowing)
    .mockReset()
    .mockResolvedValue(pageOf([row(1), row(2)]))
  vi.mocked(getMyFollowers)
    .mockReset()
    .mockResolvedValue(pageOf([row(3, { following: false })]))
  vi.mocked(getFollowingAgencies).mockReset().mockResolvedValue(pageOf([]))
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FollowingView 주소로 여는 탭 (BUG-1738)', () => {
  it('?tab=followers로 열면 「팔로워」 탭이 선택되고 팔로워 패널과 정렬 상자가 보인다', async () => {
    await openAt('/me/follows?tab=followers')

    expect(selected().map((t) => t.attributes('data-tab'))).toEqual(['followers'])
    expect(selected()[0].text()).toContain('팔로워')
    expect(wrapper.find('[data-testid="follows-followers"]').exists()).toBe(true)
    expect(wrapper.find('.ui-select').exists()).toBe(true)
  })

  it('?tab=agencies로 열면 「관심 기관」 탭이 선택되고 관심 기관 패널이 보이며 정렬 상자는 없다', async () => {
    await openAt('/me/follows?tab=agencies')

    expect(selected().map((t) => t.attributes('data-tab'))).toEqual(['agencies'])
    expect(selected()[0].text()).toContain('관심 기관')
    expect(wrapper.find('[data-testid="follows-agencies"]').exists()).toBe(true)
    expect(wrapper.find('.ui-select').exists()).toBe(false)
  })

  it('tab이 없으면 「팔로잉」 탭이 선택된다', async () => {
    await openAt('/me/follows')

    expect(selectedLabels()).toEqual(['following'])
    expect(selected()[0].text()).toContain('팔로잉')
    expect(wrapper.find('[data-testid="follows-following"]').exists()).toBe(true)
  })

  it.each([['foo'], ['FOLLOWERS'], ['']])(
    '모르는 값 ?tab=%s는 「팔로잉」 탭이고 주소는 그대로다',
    async (value) => {
      await openAt(`/me/follows?tab=${value}`)

      expect(selectedLabels()).toEqual(['following'])
      expect(query()).toEqual({ tab: value })
    },
  )

  it('「팔로워」 탭을 누르면 router.replace로 주소가 ?tab=followers가 되고 push는 쓰지 않는다', async () => {
    await openAt('/me/follows')
    const replace = vi.spyOn(router, 'replace')
    const push = vi.spyOn(router, 'push')

    await click('followers')

    expect(replace).toHaveBeenCalled()
    expect(push).not.toHaveBeenCalled()
    expect(query()).toEqual({ tab: 'followers' })
  })

  it('「관심 기관」 탭을 누른 뒤 다시 「팔로잉」을 누르면 tab 키가 빠진다', async () => {
    await openAt('/me/follows')

    await click('agencies')
    expect(query()).toEqual({ tab: 'agencies' })
    await click('following')

    expect('tab' in query()).toBe(false)
  })

  it('다른 query 키는 탭을 바꿔도 보존된다', async () => {
    await openAt('/me/follows?foo=1')

    await click('followers')
    expect(query()).toEqual({ foo: '1', tab: 'followers' })
    await click('following')

    expect(query()).toEqual({ foo: '1' })
  })

  it('?tab=followers로 열어도 팔로잉·팔로워·관심 기관 목록 API를 각각 부른다', async () => {
    await openAt('/me/follows?tab=followers')

    expect(getMyFollowing).toHaveBeenCalledTimes(1)
    expect(getMyFollowers).toHaveBeenCalledTimes(1)
    expect(getFollowingAgencies).toHaveBeenCalledTimes(1)
  })

  it('?tab=followers로 연 뒤 주소에서 tab이 사라지면(뒤로 가기) 「팔로잉」 탭으로 따라간다', async () => {
    await openAt('/me/follows?tab=followers')

    await router.replace({ query: {} })
    await flushPromises()

    expect(selectedLabels()).toEqual(['following'])
  })
})
