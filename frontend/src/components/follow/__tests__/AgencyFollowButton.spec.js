import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import AgencyFollowButton from '@/components/follow/AgencyFollowButton.vue'
import { useAuthStore } from '@/stores/auth'

// FR-FOLLOW-03.9 기관 팔로우 버튼
vi.mock('@/api/http', () => ({ default: { post: vi.fn(), delete: vi.fn() } }))

const post = vi.mocked(http.post)
const del = vi.mocked(http.delete)

let router
let wrapper
async function mountButton(props = {}, { loggedIn = true, path = '/agencies/7010000' } = {}) {
  if (loggedIn) {
    useAuthStore().setLogin({ accessToken: 'a', member: { companyId: 1 } })
  }
  const stub = { template: '<div />' }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/agencies/:agencyCode', component: stub },
      { path: '/login', component: stub },
    ],
  })
  await router.push(path)
  wrapper = mount(AgencyFollowButton, {
    props: { agencyCode: '7010000', agencyName: '서울특별시교육청', ...props },
    global: { plugins: [router] },
  })
}
const button = () => wrapper.find('.agency-follow__button')
const alert = () => wrapper.find('[role="alert"]')

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

describe('FR-FOLLOW-03.9 기관 팔로우 버튼', () => {
  beforeEach(() => {
    post.mockReset()
    del.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
  })

  it.each([
    [true, '팔로잉', 'true'],
    [false, '팔로우', 'false'],
  ])('처음 following=%s면 「%s」이고 aria-pressed=%s다', async (following, text, pressed) => {
    await mountButton({ following })

    expect(button().text()).toBe(text)
    expect(button().attributes('aria-pressed')).toBe(pressed)
  })

  it('following을 안 넘기면 「팔로우」다', async () => {
    await mountButton()

    expect(button().text()).toBe('팔로우')
  })

  it('두 상태 모두 테두리 버튼이고 아이콘은 +/체크다', async () => {
    await mountButton()
    expect(button().classes()).toContain('ui-btn--line')
    expect(button().find('.lucide-plus').exists()).toBe(true)

    await wrapper.setProps({ following: true })
    expect(button().classes()).toContain('ui-btn--line')
    expect(button().find('.lucide-check').exists()).toBe(true)
  })

  it('회사 버튼과 같은 공용 클래스를 쓰고 「팔로잉」만 --on이다 (FR-REVIEW-06.6 6)', async () => {
    await mountButton()
    expect(button().classes()).toContain('ui-follow-btn')
    expect(button().classes()).not.toContain('ui-follow-btn--on')

    await wrapper.setProps({ following: true })
    expect(button().classes()).toContain('ui-follow-btn--on')
  })

  it('「팔로우」를 누르면 followAgency를 한 번 부르고 「팔로잉」이 되며 change를 올린다', async () => {
    post.mockResolvedValue({ following: true, alreadyFollowing: false })
    await mountButton()
    await button().trigger('click')
    await flushPromises()

    expect(post).toHaveBeenCalledTimes(1)
    expect(post).toHaveBeenCalledWith('/agencies/7010000/follow')
    expect(button().text()).toBe('팔로잉')
    expect(wrapper.emitted('change')).toEqual([[{ following: true }]])
  })

  it('「팔로잉」을 누르면 확인 창 없이 unfollowAgency를 부르고 「팔로우」가 된다', async () => {
    del.mockResolvedValue({ following: false })
    await mountButton({ following: true })
    await button().trigger('click')
    await flushPromises()

    expect(document.body.querySelector('[role="dialog"]')).toBeNull()
    expect(del).toHaveBeenCalledTimes(1)
    expect(del).toHaveBeenCalledWith('/agencies/7010000/follow')
    expect(button().text()).toBe('팔로우')
    expect(wrapper.emitted('change')).toEqual([[{ following: false }]])
  })

  it('요청 중에는 aria-busy="true"이고 다시 눌러도 요청은 한 번이다', async () => {
    const d = deferred()
    post.mockReturnValue(d.promise)
    await mountButton()
    await button().trigger('click')
    await button().trigger('click')

    expect(button().attributes('aria-busy')).toBe('true')
    expect(post).toHaveBeenCalledTimes(1)

    d.resolve({ following: true })
    await flushPromises()
    expect(button().attributes('aria-busy')).toBeUndefined()
  })

  it.each([
    ['500', new ApiError({ code: 'UNKNOWN_ERROR', message: 'x', status: 500 })],
    ['404', new ApiError({ code: 'AGENCY_NOT_FOUND', message: 'x', status: 404 })],
    ['401', new ApiError({ code: 'UNAUTHORIZED', message: 'x', status: 401 })],
  ])('실패 %s이면 상태를 그대로 두고 「처리하지 못했습니다」를 보인다', async (_, error) => {
    post.mockRejectedValue(error)
    await mountButton()
    await button().trigger('click')
    await flushPromises()

    expect(button().text()).toBe('팔로우')
    expect(button().attributes('aria-pressed')).toBe('false')
    expect(alert().text()).toBe('처리하지 못했습니다')
    expect(wrapper.emitted('change')).toBeUndefined()
  })

  it('실패 문구는 다시 누르면 사라진다', async () => {
    const d = deferred()
    post.mockRejectedValueOnce(new Error('x')).mockReturnValueOnce(d.promise)
    await mountButton()
    await button().trigger('click')
    await flushPromises()
    expect(alert().exists()).toBe(true)

    await button().trigger('click')
    expect(alert().exists()).toBe(false)
  })

  it('비로그인이면 요청 없이 /login?redirect=<fullPath>로 간다', async () => {
    await mountButton({ agencyCode: 'A 1' }, { loggedIn: false, path: '/agencies/A%201' })
    await button().trigger('click')
    await flushPromises()

    expect(post).not.toHaveBeenCalled()
    expect(router.currentRoute.value.path).toBe('/login')
    expect(router.currentRoute.value.query.redirect).toBe('/agencies/A%201')
  })

  it('로그인 복원 중에는 눌러도 요청도 이동도 없다', async () => {
    await mountButton({}, { loggedIn: false })
    useAuthStore().isRestoring = true
    await button().trigger('click')
    await flushPromises()

    expect(post).not.toHaveBeenCalled()
    expect(router.currentRoute.value.path).toBe('/agencies/7010000')
  })

  it('agencyCode가 바뀌면 상태·실패 문구가 새 값으로 바뀐다', async () => {
    post.mockRejectedValue(new Error('x'))
    await mountButton({ following: false })
    await button().trigger('click')
    await flushPromises()
    expect(alert().exists()).toBe(true)

    await wrapper.setProps({ agencyCode: '1230000', following: true })

    expect(button().text()).toBe('팔로잉')
    expect(alert().exists()).toBe(false)
  })

  it('요청 중에 agencyCode가 바뀌면 늦게 온 응답은 새 버튼에 반영하지 않는다', async () => {
    const d = deferred()
    post.mockReturnValue(d.promise)
    await mountButton({ following: false })
    await button().trigger('click')
    await wrapper.setProps({ agencyCode: '1230000', following: false })
    expect(button().attributes('aria-busy')).toBeUndefined()

    d.resolve({ following: true })
    await flushPromises()

    expect(button().text()).toBe('팔로우')
    expect(wrapper.emitted('change')).toBeUndefined()
  })

  it('접근 이름은 「<기관> 팔로우/팔로잉」이고 이름이 비면 앞 공백이 없다', async () => {
    await mountButton()
    expect(button().attributes('aria-label')).toBe('서울특별시교육청 팔로우')

    await wrapper.setProps({ following: true })
    expect(button().attributes('aria-label')).toBe('서울특별시교육청 팔로잉')

    await wrapper.setProps({ agencyName: '' })
    expect(button().attributes('aria-label')).toBe('팔로잉')

    await wrapper.setProps({ following: false })
    expect(button().attributes('aria-label')).toBe('팔로우')
  })
})
