// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import PostDetailView from '@/views/posts/PostDetailView.vue'

// FR-BOARD-01.11 글 보기 화면의 지우기 (체크리스트 1~8, 11은 사람 확인)
// http 모듈만 목이다: api/posts.js·ConfirmDialog·화면을 함께 거쳐 DELETE /posts/{postId} 요청을 본다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), delete: vi.fn() } }))

const get = vi.mocked(http.get)
const del = vi.mocked(http.delete)

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function post(overrides = {}) {
  return {
    postId: 7,
    category: 'FREE',
    title: '제목',
    content: '본문',
    author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
    mine: true,
    createdAt: '2026-12-04T14:20:00+09:00',
    updatedAt: '2026-12-04T14:20:00+09:00',
    ...overrides,
  }
}

const apiError = (status, code = 'X') => new ApiError({ code, message: '개발자용', status })
const FAILED_TEXT = '지우지 못했습니다. 잠시 후 다시 시도해 주십시오'

let router
let wrapper

async function mountAt(path = '/posts/7') {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: PostDetailView },
      { path: '/posts/:postId(\\d+)/edit', name: 'post-edit', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, {
    attachTo: document.body,
    global: { plugins: [router], stubs: { transition: false, PostComments: true } },
  })
  await flushPromises()
}

const openerButton = () => wrapper.findAll('.v-btn').find((b) => b.text() === '삭제')
const dialog = () => document.body.querySelector('[role="dialog"]')
const isOpen = () => Boolean(dialog()?.classList.contains('v-overlay--active'))
const dialogButton = (label) =>
  [...(dialog()?.querySelectorAll('button') ?? [])].find((b) => b.textContent.trim() === label)
const alertText = () => dialog()?.querySelector('[role="alert"]')?.textContent.trim()

// 「삭제」에 포커스를 둔 채(브라우저에서 누르면 그렇다) 눌러 확인 창을 열고, 창이 열려 포커스가 들어올 때까지 기다린다
async function openDialog() {
  openerButton().element.focus()
  await openerButton().trigger('click')
  await vi.waitFor(() => expect(isOpen()).toBe(true))
  await vi.waitFor(() => expect(dialog().contains(document.activeElement)).toBe(true))
  await flushPromises()
}
const confirm = async () => {
  dialogButton('삭제').click()
  await flushPromises()
}
const pressEscape = async () => {
  dialog()
    .querySelector('.v-overlay__content')
    .dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
  await flushPromises()
}

describe('FR-BOARD-01.11 글 지우기', () => {
  beforeEach(() => {
    get.mockReset()
    del.mockReset()
    get.mockResolvedValue(post())
    del.mockResolvedValue(null)
    window.history.replaceState(null, '')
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

  it('[1] 내 글의 「삭제」를 누르면 확인 창이 열리고(글 삭제·문구·「취소」·「삭제」) 요청은 아직 없다', async () => {
    await mountAt()
    expect(isOpen()).toBe(false)

    await openDialog()

    expect(dialog().querySelector('h2').textContent).toBe('글 삭제')
    expect(dialog().textContent).toContain('지우면 되돌릴 수 없습니다. 댓글도 함께 지워집니다')
    expect(dialogButton('취소')).toBeTruthy()
    expect(dialogButton('삭제')).toBeTruthy()
    expect(alertText()).toBeUndefined()
    expect(del).not.toHaveBeenCalled()
  })

  it('[1] 남의 글에는 「삭제」도 확인 창도 없다', async () => {
    get.mockResolvedValue(post({ mine: false }))
    await mountAt()

    expect(openerButton()).toBeUndefined()
    expect(document.body.querySelector('[role="dialog"]')).toBeNull()
  })

  it.each([
    ['「취소」', async () => dialogButton('취소').click()],
    ['Esc', pressEscape],
  ])(
    '[2] %s을 누르면 닫히고 요청이 없으며 포커스가 「삭제」 버튼으로 돌아온다',
    async (_label, dismiss) => {
      await mountAt()
      await openDialog()

      await dismiss()
      await vi.waitFor(() => expect(isOpen()).toBe(false))
      await flushPromises()

      expect(del).not.toHaveBeenCalled()
      expect(document.activeElement).toBe(openerButton().element)
    },
  )

  it('[3] 「삭제」를 확인하면 DELETE /posts/7을 보내고, 보내는 동안 확인·「취소」·Esc가 막히며 두 번 눌러도 한 번이다', async () => {
    const pending = deferred()
    del.mockReturnValue(pending.promise)
    await mountAt()
    await openDialog()

    await confirm()
    await confirm()

    expect(del).toHaveBeenCalledTimes(1)
    expect(del).toHaveBeenCalledWith('/posts/7')
    expect(dialogButton('삭제').disabled).toBe(true)
    expect(dialogButton('취소').disabled).toBe(true)
    await pressEscape()
    expect(isOpen()).toBe(true)

    pending.resolve(null)
    await flushPromises()
  })

  it('[4] 200이면 router.replace(/posts)로 간다', async () => {
    await mountAt()
    const replace = vi.spyOn(router, 'replace')
    await openDialog()

    await confirm()

    expect(replace).toHaveBeenCalledTimes(1)
    expect(replace).toHaveBeenCalledWith('/posts')
    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/posts'))
  })

  it('[5] 404(이미 지워짐)도 router.replace(/posts)로 가고 오류 문구는 없다', async () => {
    del.mockRejectedValue(apiError(404, 'POST_NOT_FOUND'))
    await mountAt()
    const replace = vi.spyOn(router, 'replace')
    await openDialog()

    await confirm()

    expect(replace).toHaveBeenCalledTimes(1)
    expect(replace).toHaveBeenCalledWith('/posts')
    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/posts'))
  })

  it('[6] 403이면 창 안에 「내가 쓴 글만 지울 수 있습니다」가 보이고 창은 열려 있으며 이동하지 않는다', async () => {
    del.mockRejectedValue(apiError(403, 'FORBIDDEN'))
    await mountAt()
    const replace = vi.spyOn(router, 'replace')
    await openDialog()

    await confirm()

    expect(alertText()).toBe('내가 쓴 글만 지울 수 있습니다')
    expect(isOpen()).toBe(true)
    expect(dialogButton('삭제').disabled).toBe(false)
    expect(replace).not.toHaveBeenCalled()
    expect(router.currentRoute.value.fullPath).toBe('/posts/7')
  })

  it.each([
    ['5xx', apiError(500, 'INTERNAL_ERROR')],
    ['네트워크', Object.assign(new Error('Network Error'), { status: undefined })],
    ['400', apiError(400, 'INVALID_INPUT')],
    ['401', apiError(401, 'UNAUTHORIZED')],
  ])(
    '[7] %s 실패면 창 안에 실패 문구가 보이고 창은 열려 있으며 이동하지 않는다',
    async (_label, failure) => {
      del.mockRejectedValue(failure)
      await mountAt()
      const replace = vi.spyOn(router, 'replace')
      await openDialog()

      await confirm()

      expect(alertText()).toBe(FAILED_TEXT)
      expect(isOpen()).toBe(true)
      expect(replace).not.toHaveBeenCalled()
    },
  )

  it('[7] 실패 뒤 다시 누르면 문구를 지우고 다시 보내며, 성공하면 /posts로 간다', async () => {
    const second = deferred()
    del.mockRejectedValueOnce(apiError(500)).mockReturnValueOnce(second.promise)
    await mountAt()
    await openDialog()
    await confirm()
    expect(alertText()).toBe(FAILED_TEXT)

    await confirm()

    expect(del).toHaveBeenCalledTimes(2)
    expect(alertText()).toBeUndefined()
    expect(dialogButton('삭제').disabled).toBe(true)

    second.resolve(null)
    await flushPromises()
    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/posts'))
  })

  it('[7] 실패 문구가 있는 채로 「취소」하면 문구가 지워져, 다시 열면 보이지 않는다', async () => {
    del.mockRejectedValue(apiError(500))
    await mountAt()
    await openDialog()
    await confirm()
    expect(alertText()).toBe(FAILED_TEXT)

    dialogButton('취소').click()
    await vi.waitFor(() => expect(isOpen()).toBe(false))
    await openDialog()

    expect(alertText()).toBeUndefined()
  })

  it('[8] 보내는 중 화면을 떠나면 응답(성공·실패)이 와도 replace하지 않는다', async () => {
    const pending = deferred()
    del.mockReturnValue(pending.promise)
    await mountAt()
    const replace = vi.spyOn(router, 'replace')
    await openDialog()
    await confirm()

    wrapper.unmount()
    wrapper = undefined
    pending.resolve(null)
    await flushPromises()

    expect(replace).not.toHaveBeenCalled()

    // 실패 응답도 마찬가지다
    const failing = deferred()
    del.mockReturnValue(failing.promise)
    await mountAt()
    const replace2 = vi.spyOn(router, 'replace')
    await openDialog()
    await confirm()
    wrapper.unmount()
    wrapper = undefined
    failing.reject(apiError(404, 'POST_NOT_FOUND'))
    await flushPromises()

    expect(replace2).not.toHaveBeenCalled()
  })
})
