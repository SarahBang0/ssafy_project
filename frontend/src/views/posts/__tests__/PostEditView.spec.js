// FR-BOARD-03.4: 요청에 늘 bidNo(관련 공고, 없으면 null)를 담게 되어 기대 본문에 bidNo: null을 더함. 「다른 칸을 섞지 않는다」 확인은 그대로다.
// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { refresh } from '@/api/auth'
import ApiError from '@/api/ApiError'
import http from '@/api/http'
import realRouter from '@/router'
import PostEditView from '@/views/posts/PostEditView.vue'

// FR-BOARD-01.10 `/posts/:postId/edit` 고치기 화면 (체크리스트 1~10, 11은 사람 확인)
// http 모듈만 목이다: api/posts.js·PostForm·화면을 함께 거쳐 GET /posts/7, PUT /posts/7 요청을 본다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), put: vi.fn() } }))
vi.mock('@/api/auth')

const get = vi.mocked(http.get)
const put = vi.mocked(http.put)

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function apiError(status, code = 'X', message = '개발자용') {
  return new ApiError({ code, message, status })
}

function post(overrides = {}) {
  return {
    postId: 7,
    category: 'QUESTION',
    title: '원래 제목',
    content: '원래 본문\n두 줄',
    author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
    mine: true,
    createdAt: '2026-12-04T14:20:00+09:00',
    updatedAt: '2026-12-04T14:20:00+09:00',
    ...overrides,
  }
}

let router
let wrapper

async function mountPage() {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: { template: '<p>글</p>' } },
      { path: '/posts/:postId(\\d+)/edit', name: 'post-edit', component: PostEditView },
    ],
  })
  await router.push('/posts/7/edit')
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const text = (selector) => wrapper.find(selector).text()
const submitButton = () => wrapper.find('button[type="submit"]')
const cancelButton = () => wrapper.findAll('button').find((b) => b.text() === '취소')
const button = (label) => wrapper.findAll('.v-btn').find((b) => b.text() === label)
const errorText = (id) => wrapper.find(`#${id}-error`).text()
const chooseCategory = async (value) => {
  wrapper.findComponent({ name: 'VSelect' }).vm.$emit('update:modelValue', value)
  await flushPromises()
}
const type = async (id, value) => {
  await wrapper.find(`#${id}`).setValue(value)
  await flushPromises()
}
const submit = async () => {
  await submitButton().trigger('click')
  await flushPromises()
}
const dialog = () => document.body.querySelector('[role="dialog"]')
const isOpen = () => Boolean(dialog()?.classList.contains('v-overlay--active'))
const dialogButton = (label) =>
  [...(dialog()?.querySelectorAll('button') ?? [])].find((b) => b.textContent.trim() === label)

describe('FR-BOARD-01.10 고치기 화면', () => {
  beforeEach(() => {
    get.mockReset()
    put.mockReset()
    get.mockResolvedValue(post())
    put.mockResolvedValue(post({ title: '고친 제목' }))
    // jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 쓰므로 빈 구현으로 채운다 (PostNewView.spec.js와 같다).
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('[1] 비로그인으로 /posts/7/edit에 가면 /login?redirect=/posts/7/edit로 간다 (실제 router)', async () => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))

    await realRouter.push('/posts/7/edit')

    expect(realRouter.currentRoute.value.path).toBe('/login')
    expect(realRouter.currentRoute.value.query.redirect).toBe('/posts/7/edit')
    expect(get).not.toHaveBeenCalled()
  })

  it('[2] GET /posts/7을 한 번 보내고, 받는 동안 입력 표 대신 자리 표시가 보이며, 받으면 분류·제목·본문이 채워진다', async () => {
    const pending = deferred()
    get.mockReturnValue(pending.promise)

    await mountPage()

    expect(get).toHaveBeenCalledTimes(1)
    expect(get).toHaveBeenCalledWith('/posts/7')
    expect(wrapper.find('[role="status"]').text()).toBe('글을 불러오는 중입니다')
    expect(wrapper.find('form').exists()).toBe(false)

    pending.resolve(post())
    await flushPromises()

    expect(wrapper.find('[role="status"]').exists()).toBe(false)
    expect(wrapper.findComponent({ name: 'VSelect' }).props('modelValue')).toBe('QUESTION')
    expect(wrapper.find('#post-title').element.value).toBe('원래 제목')
    expect(wrapper.find('#post-content').element.value).toBe('원래 본문\n두 줄')
    expect(get).toHaveBeenCalledTimes(1)
  })

  it('[3] 404·400이면 「글을 찾을 수 없습니다」와 /posts로 가는 「목록」 버튼이 보이고 입력 표는 없다', async () => {
    get.mockRejectedValueOnce(apiError(404, 'POST_NOT_FOUND'))
    await mountPage()

    expect(wrapper.text()).toContain('글을 찾을 수 없습니다')
    expect(button('목록').attributes('href')).toBe('/posts')
    expect(wrapper.find('form').exists()).toBe(false)

    wrapper.unmount()
    get.mockRejectedValueOnce(apiError(400, 'INVALID_INPUT'))
    await mountPage()
    expect(wrapper.text()).toContain('글을 찾을 수 없습니다')
  })

  it('[3] 5xx·네트워크 실패면 「글을 불러오지 못했습니다」와 「다시 시도」가 보이고, 누르는 동안 막히며, 성공하면 채워진다', async () => {
    get.mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR'))
    await mountPage()

    expect(wrapper.find('[role="alert"]').text()).toBe('글을 불러오지 못했습니다')
    expect(wrapper.find('form').exists()).toBe(false)

    const retry = deferred()
    get.mockReturnValueOnce(retry.promise)
    await button('다시 시도').trigger('click')
    await flushPromises()
    expect(button('다시 시도').attributes('disabled')).toBeDefined()
    expect(get).toHaveBeenCalledTimes(2)

    retry.resolve(post())
    await flushPromises()
    expect(wrapper.find('#post-title').element.value).toBe('원래 제목')
  })

  it('[4] mine이 false면 입력 표 대신 「내가 쓴 글만 고칠 수 있습니다」와 「글로 돌아가기」(/posts/7)가 보인다', async () => {
    get.mockResolvedValue(post({ mine: false }))

    await mountPage()

    expect(wrapper.find('form').exists()).toBe(false)
    expect(wrapper.text()).toContain('내가 쓴 글만 고칠 수 있습니다')
    expect(button('글로 돌아가기').attributes('href')).toBe('/posts/7')

    await button('글로 돌아가기').trigger('click')
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts/7'))
  })

  it('[5] h1 「글 수정」, 버튼 「저장」·「취소」가 보이고, 제목을 비우고 저장하면 01.9와 같은 문구가 칸 아래에 뜨며 요청이 없다', async () => {
    await mountPage()

    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['글 수정'])
    expect(submitButton().text()).toBe('저장')
    expect(cancelButton().exists()).toBe(true)
    expect(text('[data-testid="post-content-count"]')).toBe('9 / 2,000')

    await type('post-title', '')
    await submit()

    expect(put).not.toHaveBeenCalled()
    expect(errorText('post-title')).toBe('제목은 1~100자로 입력해 주십시오')
    expect(document.activeElement.id).toBe('post-title')
  })

  it('[5][6] 값이 그대로여도 PUT /posts/7에 {category,title,content} 세 칸만 보낸다', async () => {
    await mountPage()

    await submit()

    expect(put).toHaveBeenCalledTimes(1)
    expect(put).toHaveBeenCalledWith('/posts/7', {
      category: 'QUESTION',
      title: '원래 제목',
      content: '원래 본문\n두 줄',
      bidNo: null,
    })
  })

  it('[6] 보내는 동안 「저장」·「취소」가 막히고 두 번 눌러도 요청은 한 번이다', async () => {
    const pending = deferred()
    put.mockReturnValue(pending.promise)
    await mountPage()

    await submitButton().trigger('click')
    await submitButton().trigger('click')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(submitButton().attributes('disabled')).toBeDefined()
    expect(cancelButton().attributes('disabled')).toBeDefined()
    expect(put).toHaveBeenCalledTimes(1)

    pending.resolve(post())
    await flushPromises()
    expect(put).toHaveBeenCalledTimes(1)
  })

  it('[7] 200이면 고친 값을 보내고 router.replace로 /posts/7로 간다', async () => {
    await mountPage()
    const replace = vi.spyOn(router, 'replace')

    await chooseCategory('FREE')
    await type('post-title', '고친 제목')
    await submit()

    expect(put).toHaveBeenCalledWith('/posts/7', {
      category: 'FREE',
      title: '고친 제목',
      content: '원래 본문\n두 줄',
      bidNo: null,
    })
    expect(replace).toHaveBeenCalledWith('/posts/7')
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts/7'))
  })

  it('[8] 저장이 403이면 입력이 남고 폼 위에 「내가 쓴 글만 고칠 수 있습니다」와 「글로 돌아가기」가 보이며 「잠시 후 다시 시도」는 없다', async () => {
    put.mockRejectedValueOnce(apiError(403, 'FORBIDDEN'))
    await mountPage()
    await type('post-title', '남을 제목')

    await submit()

    expect(wrapper.findAll('[role="alert"]').map((a) => a.text())).toEqual([
      '내가 쓴 글만 고칠 수 있습니다글로 돌아가기',
    ])
    expect(wrapper.text()).not.toContain('잠시 후 다시 시도해 주십시오')
    expect(button('글로 돌아가기').attributes('href')).toBe('/posts/7')
    expect(wrapper.find('#post-title').element.value).toBe('남을 제목')
    expect(submitButton().attributes('disabled')).toBeUndefined()
    expect(router.currentRoute.value.path).toBe('/posts/7/edit')
  })

  it('[8] 저장이 404면 입력이 남고 폼 위에 「이미 지워진 글입니다」와 /posts로 가는 「목록으로」가 보인다', async () => {
    put.mockRejectedValueOnce(apiError(404, 'POST_NOT_FOUND'))
    await mountPage()
    await type('post-content', '남을 본문')

    await submit()

    expect(wrapper.findAll('[role="alert"]').map((a) => a.text())).toEqual([
      '이미 지워진 글입니다목록으로',
    ])
    expect(wrapper.text()).not.toContain('잠시 후 다시 시도해 주십시오')
    expect(button('목록으로').attributes('href')).toBe('/posts')
    expect(wrapper.find('#post-content').element.value).toBe('남을 본문')
    expect(submitButton().attributes('disabled')).toBeUndefined()
  })

  it('[8] 5xx·네트워크는 입력이 남고 「잠시 후 다시 시도해 주십시오」가 보이며, 400은 맞는 칸 아래에 보이고, 다시 눌러 성공하면 이동한다', async () => {
    put.mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR'))
    await mountPage()
    await type('post-title', '남을 제목')

    await submit()
    expect(wrapper.find('[role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')
    expect(wrapper.find('#post-title').element.value).toBe('남을 제목')
    expect(submitButton().attributes('disabled')).toBeUndefined()
    expect(router.currentRoute.value.path).toBe('/posts/7/edit')

    put.mockRejectedValueOnce(apiError(undefined, 'NETWORK_ERROR'))
    await submit()
    expect(wrapper.find('[role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')

    put.mockRejectedValueOnce(apiError(400, 'INVALID_INPUT', '제목은 한 줄로 입력해 주세요'))
    await submit()
    expect(errorText('post-title')).toBe('제목은 한 줄로 입력해 주십시오')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)

    await submit()
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts/7'))
  })

  it('[9] 취소: 불러온 값과 같으면 확인 창 없이 바로 router.replace(/posts/7)다 (고쳤다 되돌려도 같다)', async () => {
    await mountPage()
    const replace = vi.spyOn(router, 'replace')

    await type('post-title', '바뀐 제목')
    await type('post-title', '원래 제목')
    await cancelButton().trigger('click')

    expect(isOpen()).toBe(false)
    expect(replace).toHaveBeenCalledWith('/posts/7')
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts/7'))
  })

  it('[9] 취소: 하나라도 다르면 「쓰던 내용이 사라집니다」 확인 창이 떠서 취소는 화면 그대로, 확인은 router.replace(/posts/7)다', async () => {
    await mountPage()
    const replace = vi.spyOn(router, 'replace')

    await chooseCategory('BID_REVIEW')
    await cancelButton().trigger('click')
    await vi.waitFor(() => expect(isOpen()).toBe(true))
    // FR-MYPAGE-01.17: 하십시오체로 바뀌어 기대 글자를 고침
    expect(dialog().textContent).toContain('쓰던 내용이 사라집니다')
    expect(replace).not.toHaveBeenCalled()

    dialogButton('취소').click()
    await flushPromises()
    expect(isOpen()).toBe(false)
    expect(router.currentRoute.value.path).toBe('/posts/7/edit')
    expect(wrapper.findComponent({ name: 'VSelect' }).props('modelValue')).toBe('BID_REVIEW')

    await cancelButton().trigger('click')
    await vi.waitFor(() => expect(isOpen()).toBe(true))
    dialogButton('확인').click()
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts/7'))
    expect(replace).toHaveBeenCalledWith('/posts/7')
  })

  it('[10] 보내는 동안 다른 화면으로 떠나면 응답이 와도 /posts/7로 가지 않는다', async () => {
    const pending = deferred()
    put.mockReturnValue(pending.promise)
    await mountPage()
    await submit()
    await router.push('/posts')
    await flushPromises()
    const replace = vi.spyOn(router, 'replace')

    pending.resolve(post())
    await flushPromises()

    expect(put).toHaveBeenCalledTimes(1)
    expect(replace).not.toHaveBeenCalled()
    expect(router.currentRoute.value.path).toBe('/posts')
  })
})
