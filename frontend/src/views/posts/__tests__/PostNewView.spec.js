// FR-BOARD-03.4: 요청에 늘 bidNo(관련 공고, 없으면 null)를 담게 되어 기대 본문에 bidNo: null을 더함. 「다른 칸을 섞지 않는다」 확인은 그대로다.
// FR-BOARD-03.4: 제목과 내용 사이에 「관련 공고」 줄이 생겨 이름 칸 목록 기대값에 넣음 (자리까지 확인한다).
// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import PostNewView from '@/views/posts/PostNewView.vue'

// FR-BOARD-01.9 `/posts/new` 글쓰기 화면 (체크리스트 2~9·11, 1은 CommunityLayout.spec [6]이 실제 router로 본다, 12는 사람 확인)
// http 모듈만 목이다: api/posts.js·PostForm·화면을 함께 거쳐 POST /posts 요청을 본다.
vi.mock('@/api/http', () => ({ default: { post: vi.fn() } }))

const post = vi.mocked(http.post)

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function apiError(status, code, message = '개발자용') {
  return new ApiError({ code, message, status })
}

let router
let wrapper

async function mountPage(path = '/posts/new') {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: { template: '<p>글</p>' } },
      { path: '/posts/new', name: 'post-new', component: PostNewView },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const text = (selector) => wrapper.find(selector).text()
const submitButton = () => wrapper.find('button[type="submit"]')
const cancelButton = () => wrapper.findAll('button').find((b) => b.text() === '취소')
const errorText = (id) => wrapper.find(`#${id}-error`).text()
const hasError = (id) => wrapper.find(`#${id}-error`).exists()
const chooseCategory = async (value) => {
  wrapper.findComponent({ name: 'VSelect' }).vm.$emit('update:modelValue', value)
  await flushPromises()
}
const type = async (id, value) => {
  await wrapper.find(`#${id}`).setValue(value)
  await flushPromises()
}
const fill = async ({ category = 'FREE', title = '제목', content = '본문' } = {}) => {
  if (category) await chooseCategory(category)
  await type('post-title', title)
  await type('post-content', content)
}
const submit = async () => {
  await submitButton().trigger('click')
  await flushPromises()
}
const dialog = () => document.body.querySelector('[role="dialog"]')
const isOpen = () => Boolean(dialog()?.classList.contains('v-overlay--active'))
const dialogButton = (label) =>
  [...(dialog()?.querySelectorAll('button') ?? [])].find((b) => b.textContent.trim() === label)

describe('FR-BOARD-01.9 글쓰기 화면', () => {
  beforeEach(() => {
    post.mockReset()
    post.mockResolvedValue({ postId: 31 })
    // jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 쓰므로 빈 구현으로 채운다 (ConfirmDialog.spec.js와 같다).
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

  it('[2][3][11] 입력 표: h1 「글쓰기」, 이름 칸 셋, 자리표시, 안내·「0 / 2,000」, 「취소」·「등록」이 보이고, 글자 수는 코드포인트로 세며 2,000을 넘으면 빨간색이고 입력은 잘리지 않는다', async () => {
    await mountPage()

    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['글쓰기'])
    expect(wrapper.findAll('label').map((l) => l.text())).toEqual([
      '* 분류',
      '* 제목',
      '관련 공고',
      '* 내용',
    ])
    expect(wrapper.find('#post-title').attributes('placeholder')).toBe('제목을 입력해 주십시오')
    expect(wrapper.find('#post-content').element.tagName).toBe('TEXTAREA')
    expect(wrapper.find('#post-content').attributes('placeholder')).toBe('내용을 입력해 주십시오')
    expect(wrapper.find('#post-category').attributes('placeholder')).toBe('분류를 선택해 주십시오')
    const select = wrapper.findComponent({ name: 'VSelect' })
    expect(select.props('items').map((item) => item.value)).toEqual([
      'QUESTION',
      'INFO',
      'BID_REVIEW',
      'FREE',
    ])
    expect(select.props('items').map((item) => item.label)).toEqual([
      '질문',
      '정보 공유',
      '입찰 후기',
      '자유',
    ])
    expect(wrapper.text()).toContain('글에는 회사명이 함께 보입니다')
    expect(wrapper.find('#post-content').attributes('maxlength')).toBeUndefined()
    expect(wrapper.find('.v-counter').exists()).toBe(false)
    expect(text('[data-testid="post-content-count"]')).toBe('0 / 2,000')
    expect(cancelButton().exists()).toBe(true)
    expect(submitButton().text()).toBe('등록')

    // textarea는 줄바꿈을 \n 하나로 맞춘다 (\r\n 2자는 utils/postForm 테스트가 본다)
    await type('post-content', '😀\n가')
    expect(text('[data-testid="post-content-count"]')).toBe('3 / 2,000')

    const longText = '가'.repeat(2001)
    await type('post-content', longText)
    expect(text('[data-testid="post-content-count"]')).toBe('2,001 / 2,000')
    expect(wrapper.find('[data-testid="post-content-count"] .text-error').text()).toBe('2,001')
    expect(wrapper.find('#post-content').element.value).toBe(longText)
  })

  it('[4] 틀리면 요청 없이 틀린 칸 아래에 빨간 글을 보이고 첫 틀린 칸에 포커스하며, 칸을 고치면 그 칸 오류만 지운다', async () => {
    await mountPage()

    await submit()
    expect(post).not.toHaveBeenCalled()
    expect(errorText('post-category')).toBe('분류를 선택해 주십시오')
    expect(errorText('post-title')).toBe('제목은 1~100자로 입력해 주십시오')
    expect(errorText('post-content')).toBe('내용을 입력해 주십시오')
    expect(wrapper.find('#post-category-error').classes()).toContain('text-error')
    expect(document.activeElement.id).toBe('post-category')

    await chooseCategory('FREE')
    expect(hasError('post-category')).toBe(false)
    expect(hasError('post-title')).toBe(true)
    expect(hasError('post-content')).toBe(true)

    await type('post-title', '\u3000 ') // 공백뿐 (input은 줄바꿈을 받지 않으므로 한 줄 검사는 utils가 본다)
    await type('post-content', '가'.repeat(2001))
    await submit()
    expect(errorText('post-title')).toBe('제목은 1~100자로 입력해 주십시오')
    expect(errorText('post-content')).toBe('내용은 2,000자까지 쓸 수 있습니다')
    expect(document.activeElement.id).toBe('post-title')

    await type('post-title', '제목')
    expect(hasError('post-title')).toBe(false)
    expect(hasError('post-content')).toBe(true)
    expect(post).not.toHaveBeenCalled()
  })

  it('[5][8] 경계(제목 100자·본문 2,000자 이모지)는 요청이 가고, 요청 본문은 세 칸뿐이며 제목은 그대로이고, 201이면 router.replace로 그 글로 간다', async () => {
    await mountPage()
    const replace = vi.spyOn(router, 'replace')
    const title = ` ${'😀'.repeat(100)} `.replace(' ', '　')
    const content = '😀'.repeat(2000)

    await fill({ category: 'BID_REVIEW', title, content })
    await submit()

    expect(post).toHaveBeenCalledTimes(1)
    expect(post).toHaveBeenCalledWith('/posts', {
      category: 'BID_REVIEW',
      title,
      content,
      bidNo: null,
    })
    expect(replace).toHaveBeenCalledWith('/posts/31')
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts/31'))
  })

  it('[6] 보내는 동안 「등록」이 막히고 두 번 눌러도 요청은 한 번이다', async () => {
    const pending = deferred()
    post.mockReturnValue(pending.promise)
    await mountPage()
    await fill()

    await submitButton().trigger('click')
    await submitButton().trigger('click')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(submitButton().attributes('disabled')).toBeDefined()
    expect(post).toHaveBeenCalledTimes(1)

    pending.resolve({ postId: 31 })
    await flushPromises()
    expect(post).toHaveBeenCalledTimes(1)
  })

  it('[8] 보내는 동안 다른 화면으로 떠나면 응답이 와도 그 글로 가지 않는다 (#699 리뷰)', async () => {
    const pending = deferred()
    post.mockReturnValue(pending.promise)
    await mountPage()
    await fill()
    await submit()
    await router.push('/posts')
    await flushPromises()
    const replace = vi.spyOn(router, 'replace')

    pending.resolve({ postId: 31 })
    await flushPromises()

    expect(post).toHaveBeenCalledTimes(1)
    expect(replace).not.toHaveBeenCalled()
    expect(router.currentRoute.value.path).toBe('/posts')
  })

  it('[7] 5xx·네트워크 실패는 입력이 남고 버튼이 풀리며 폼 위에 「잠시 후 다시 시도해 주십시오」가 보인다', async () => {
    post.mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR'))
    await mountPage()
    await fill({ title: '남을 제목', content: '남을 본문' })

    await submit()

    expect(wrapper.find('[role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')
    expect(wrapper.find('#post-title').element.value).toBe('남을 제목')
    expect(wrapper.find('#post-content').element.value).toBe('남을 본문')
    expect(submitButton().attributes('disabled')).toBeUndefined()
    expect(router.currentRoute.value.path).toBe('/posts/new')

    // 다시 눌러 네트워크 오류가 나도 같은 문구고, 성공하면 이동한다
    post.mockRejectedValueOnce(apiError(undefined, 'NETWORK_ERROR'))
    await submit()
    expect(wrapper.find('[role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')
    await submit()
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts/31'))
  })

  it('[7] 서버 400은 맞는 칸 아래에(「카테고리」는 「분류」 문구로), 맞는 칸이 없으면 폼 위에 서버 문구 그대로 보인다', async () => {
    await mountPage()
    await fill()

    post.mockRejectedValueOnce(apiError(400, 'INVALID_INPUT', '카테고리를 골라 주세요'))
    await submit()
    expect(errorText('post-category')).toBe('분류를 선택해 주십시오')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(document.activeElement.id).toBe('post-category')

    post.mockRejectedValueOnce(apiError(400, 'INVALID_INPUT', '제목은 한 줄로 입력해 주세요'))
    await submit()
    expect(errorText('post-title')).toBe('제목은 한 줄로 입력해 주십시오')

    post.mockRejectedValueOnce(apiError(400, 'INVALID_INPUT', '내용은 2,000자까지 쓸 수 있어요'))
    await submit()
    expect(errorText('post-content')).toBe('내용은 2,000자까지 쓸 수 있습니다')

    post.mockRejectedValueOnce(apiError(400, 'INVALID_INPUT', '맞는 칸이 없는 문구'))
    await submit()
    expect(wrapper.find('[role="alert"]').text()).toBe('맞는 칸이 없는 문구')
    expect(wrapper.find('#post-title').element.value).toBe('제목')
  })

  it('[9] 취소: 세 칸이 모두 비었으면 바로 /posts로 가고, 하나라도 채웠으면 확인 창이 떠서 확인은 /posts로, 취소는 화면 그대로다', async () => {
    await mountPage()
    await cancelButton().trigger('click')
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts'))
    expect(isOpen()).toBe(false)

    wrapper.unmount()
    await mountPage()
    await type('post-title', ' ') // 공백만 쳐도 채운 것이다
    await cancelButton().trigger('click')
    await vi.waitFor(() => expect(isOpen()).toBe(true))
    // FR-MYPAGE-01.17: 하십시오체로 바뀌어 기대 글자를 고침
    expect(dialog().textContent).toContain('쓰던 내용이 사라집니다')

    dialogButton('취소').click()
    await flushPromises()
    expect(isOpen()).toBe(false)
    expect(router.currentRoute.value.path).toBe('/posts/new')
    expect(wrapper.find('#post-title').element.value).toBe(' ')

    await cancelButton().trigger('click')
    await vi.waitFor(() => expect(isOpen()).toBe(true))
    dialogButton('확인').click()
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts'))
  })
})

// FR-BOARD-01.16 (지은 리뷰 #1558 약속): 목록에서 「글쓰기」로 넘긴 주소의 분류를 폼 분류 칸 처음 값으로
describe('FR-BOARD-01.16 글쓰기 분류 칸 처음 값', () => {
  beforeEach(() => {
    post.mockReset()
    post.mockResolvedValue({ postId: 7 })
    // v-dialog가 열릴 때 쓰는 visualViewport (위 묶음과 같다)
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

  const categoryValue = () => wrapper.findComponent({ name: 'VSelect' }).props('modelValue')

  it('[1] /posts/new?category=INFO면 분류 칸이 INFO로 차 있고, 그대로 등록하면 INFO로 보낸다', async () => {
    await mountPage('/posts/new?category=INFO')
    expect(categoryValue()).toBe('INFO')

    await fill({ category: null, title: '제목', content: '내용' })
    await submit()
    expect(post).toHaveBeenCalledWith('/posts', {
      category: 'INFO',
      title: '제목',
      content: '내용',
      bidNo: null,
    })
  })

  it('[2] 분류가 없거나 틀리면(소문자 · 옛 값 · 반복 값) 분류 칸은 비어 있다', async () => {
    for (const path of [
      '/posts/new',
      '/posts/new?category=info',
      '/posts/new?category=BID_TALK',
      '/posts/new?category=INFO&category=FREE',
    ]) {
      await mountPage(path)
      expect(categoryValue()).toBeNull()
      wrapper.unmount()
    }
    wrapper = undefined
  })

  it('[3] 주소에서 넣은 분류만 있으면 취소는 확인 창 없이 목록으로, 분류를 바꾸면 확인 창이 뜬다', async () => {
    await mountPage('/posts/new?category=FREE')
    await cancelButton().trigger('click')
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts'))
    expect(isOpen()).toBe(false)

    wrapper.unmount()
    await mountPage('/posts/new?category=FREE')
    await chooseCategory('QUESTION')
    await cancelButton().trigger('click')
    await vi.waitFor(() => expect(isOpen()).toBe(true))
  })
})
