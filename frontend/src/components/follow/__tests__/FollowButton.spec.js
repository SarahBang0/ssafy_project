import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import FollowButton from '@/components/follow/FollowButton.vue'
import { useAuthStore } from '@/stores/auth'

// FR-FOLLOW-01 팔로우 버튼
vi.mock('@/api/http', () => ({ default: { post: vi.fn(), delete: vi.fn() } }))

const post = vi.mocked(http.post)
const del = vi.mocked(http.delete)

let router
let wrapper
async function mountButton(props = {}, { loggedIn = true, myCompanyId = 1 } = {}) {
  if (loggedIn) {
    useAuthStore().setLogin({ accessToken: 'a', member: { companyId: myCompanyId } })
  }
  const stub = { template: '<div />' }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: stub },
      { path: '/login', component: stub },
    ],
  })
  await router.push('/')
  wrapper = mount(FollowButton, {
    props: { companyId: 3, companyName: '다온시스템', ...props },
    attachTo: document.body,
    global: { plugins: [router] },
  })
}
const button = () => wrapper.find('.follow__button')

describe('FR-FOLLOW-01 팔로우 버튼', () => {
  beforeEach(() => {
    post.mockReset()
    del.mockReset()
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener: () => {},
      removeEventListener: () => {},
    })
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('누르면 팔로우를 보내고 「팔로잉」이 되며 팔로워 수를 올려 준다', async () => {
    post.mockResolvedValue({ following: true, alreadyFollowing: false, followerCount: 4 })
    await mountButton()
    await button().trigger('click')
    await flushPromises()

    expect(post).toHaveBeenCalledWith('/companies/3/follow')
    expect(button().text()).toBe('팔로잉')
    expect(wrapper.emitted('change')).toEqual([[{ following: true, followerCount: 4 }]])
  })

  it('확인을 켜면 「팔로잉」을 눌러도 확인 전에는 취소를 보내지 않는다', async () => {
    del.mockResolvedValue({ following: false, followerCount: 2 })
    await mountButton({ following: true, confirmUnfollow: true })
    await button().trigger('click')
    await flushPromises()
    expect(del).not.toHaveBeenCalled()

    const dialog = new DOMWrapper(document.body).find('[role="dialog"]')
    expect(dialog.text()).toContain('팔로우를 취소하시겠습니까?')
    await dialog
      .findAll('.v-btn')
      .find((b) => b.text() === '팔로우 취소')
      .trigger('click')
    await flushPromises()

    expect(del).toHaveBeenCalledWith('/companies/3/follow')
    expect(button().text()).toBe('팔로우')
  })

  it('실패하면 그대로 두고 문구를 보인다', async () => {
    post.mockRejectedValue(new ApiError({ code: 'UNKNOWN_ERROR', message: 'x', status: 500 }))
    await mountButton()
    await button().trigger('click')
    await flushPromises()

    expect(button().text()).toBe('팔로우')
    expect(wrapper.text()).toContain('처리하지 못했습니다')
  })

  it('비로그인이면 보내지 않고 로그인 화면으로 간다', async () => {
    await mountButton({}, { loggedIn: false })
    await button().trigger('click')
    await flushPromises()

    expect(post).not.toHaveBeenCalled()
    expect(router.currentRoute.value.path).toBe('/login')
  })

  it('「팔로우」 · 「팔로잉」은 공용 클래스와 더하기 · 체크로 갈리고, 글 보기(soft)에는 붙이지 않는다 (FR-REVIEW-06.6 6)', async () => {
    await mountButton()
    expect(button().classes()).toContain('ui-follow-btn')
    expect(button().classes()).not.toContain('ui-follow-btn--on')
    expect(button().find('.lucide-plus').exists()).toBe(true)

    await wrapper.setProps({ following: true })
    expect(button().classes()).toContain('ui-follow-btn--on')
    expect(button().find('.lucide-check').exists()).toBe(true)

    await wrapper.setProps({ soft: true })
    expect(button().classes()).not.toContain('ui-follow-btn')
    expect(button().classes()).toContain('ui-btn--line')
  })

  it('내 회사면 버튼이 없다', async () => {
    await mountButton({}, { myCompanyId: 3 })

    expect(button().exists()).toBe(false)
  })
})
