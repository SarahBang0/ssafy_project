import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getFollowers } from '@/api/companyCards'
import FollowerDialog from '@/components/follow/FollowerDialog.vue'

vi.mock('@/api/companyCards')

const row = (companyId, extra = {}) => ({
  companyId,
  companyName: `회사${companyId}`,
  industry: 'SW',
  regionName: '서울',
  following: false,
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

let wrapper
async function mountDialog() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { render: () => null } }],
  })
  await router.push('/companies/7')
  wrapper = mount(FollowerDialog, {
    props: { modelValue: true, companyId: 7, count: 12 },
    attachTo: document.body,
    // 창 틀(UiDialog)은 안 열어 보고 내용만 그 자리에 그린다 (목록 동작만 본다)
    global: {
      plugins: [router],
      stubs: {
        UiDialog: {
          props: ['modelValue', 'title'],
          template: '<section class="dlg"><h2>{{ title }}</h2><slot /></section>',
        },
      },
    },
  })
  await flushPromises()
}
const dialogText = () => wrapper.find('.dlg').text()

beforeEach(() => {
  vi.mocked(getFollowers).mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FollowerDialog 실제 목록 (FR-FOLLOW-01.5)', () => {
  it('열리면 GET followers 1쪽(20개)을 부르고 줄마다 회사명 링크 · 업종 · 지역 · 서버 following을 보인다', async () => {
    vi.mocked(getFollowers).mockResolvedValue(
      pageOf([row(1), row(2, { following: true, industry: null })]),
    )
    await mountDialog()

    expect(getFollowers).toHaveBeenCalledWith(7, { page: 1, size: 20 })
    const links = wrapper.findAll('.follower-list a').map((a) => a.element)
    expect(links.map((a) => a.getAttribute('href'))).toEqual(['/companies/1', '/companies/2'])
    expect(dialogText()).toContain('팔로워 12')
    expect(dialogText()).toContain('SW · 서울')
    expect(dialogText()).not.toContain('null')
    const pressed = wrapper.findAll('.follower-list button[aria-pressed]').map((b) => b.element)
    expect(pressed.map((b) => b.getAttribute('aria-pressed'))).toEqual(['false', 'true'])
  })

  it('빈 목록이면 「팔로워가 없습니다」', async () => {
    vi.mocked(getFollowers).mockResolvedValue(pageOf([]))
    await mountDialog()

    expect(dialogText()).toContain('팔로워가 없습니다')
  })

  it('실패하면 「팔로워를 불러오지 못했습니다」와 다시 시도 → 같은 쪽을 다시 부른다', async () => {
    vi.mocked(getFollowers)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
      .mockResolvedValueOnce(pageOf([row(1)]))
    await mountDialog()
    expect(dialogText()).toContain('팔로워를 불러오지 못했습니다')

    await wrapper.find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(getFollowers).toHaveBeenCalledTimes(2)
    expect(getFollowers).toHaveBeenLastCalledWith(7, { page: 1, size: 20 })
    expect(dialogText()).toContain('회사1')
  })

  it('쪽이 둘 이상이면 쪽 넘김이 있고 2쪽을 누르면 page 2를 부른다', async () => {
    vi.mocked(getFollowers).mockResolvedValue(pageOf([row(1)], { totalCount: 25 }))
    await mountDialog()

    const two = wrapper.findAll('.list-pagination button').find((b) => b.text() === '2')
    await two.trigger('click')
    await flushPromises()

    expect(getFollowers).toHaveBeenLastCalledWith(7, { page: 2, size: 20 })
  })
})
