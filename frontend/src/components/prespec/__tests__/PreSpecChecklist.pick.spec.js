import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import PreSpecChecklist from '@/components/prespec/PreSpecChecklist.vue'
import { useAuthStore } from '@/stores/auth'

// FR-PLAN-06.6 준비할 것 미리보기 「고른 항목 체크리스트에 담기」 (PLAN.md FR-PLAN-06 정한 것 3 · 5 · 6 · 7 · 10번,
// 지시 6 추가 ① 「같은 규칙」, 프론트 정한 것 2026-12-09). 담기 응답은 07 621행 모양의 가짜 값이다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

const get = vi.mocked(http.get)
const post = vi.mocked(http.post)

const saved = (sections) => ({
  preSpecNo: 'PS1',
  checklist: {
    sections,
    citations: [{ n: 1, title: '규격서.pdf', location: '12쪽', url: null }],
    notice: null,
    madeAt: '2026-12-07T10:00:00+09:00',
  },
})
const THREE = saved([
  { name: '제출 서류', items: ['제안서 — 30쪽 이내 [근거 1]', '정보보호 서약서'] },
  { name: '투입 인력', items: [] },
  { name: '수행 실적', items: ['유사 실적 1건 [근거 1]'] },
])

function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
}

let wrapper
async function mountChecklist({ watched = true, loggedIn = true, width = 1280 } = {}) {
  setWidth(width)
  if (loggedIn) useAuthStore().setLogin({ accessToken: 'a', member: { companyId: 1 } })
  const stub = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: stub },
      { path: '/:pathMatch(.*)*', component: stub },
    ],
  })
  await router.push('/')
  wrapper = mount(PreSpecChecklist, {
    props: { preSpecNo: 'PS1', watched },
    global: { plugins: [router] },
  })
  await flushPromises()
}

const checks = () => wrapper.findAll('tbody input[type="checkbox"]')
const button = () => wrapper.find('[data-testid="checklist-pick-button"]')
const note = () => wrapper.find('[data-testid="checklist-watch-note"]')
async function tick(index) {
  await checks()[index].setValue(true)
}
async function pickSubmit() {
  await button().trigger('click')
  await flushPromises()
}

describe('FR-PLAN-06.6 준비할 것 미리보기 담기', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    setWidth(1024)
  })

  it('찜했으면 모든 줄 맨 왼쪽에 체크 칸, 제목 줄에 담기 버튼(0개면 꺼짐)이 있다', async () => {
    get.mockResolvedValue(THREE)
    await mountChecklist()

    expect(checks()).toHaveLength(3)
    // FR-PRESPEC-02.13: 넓은 표에 분류 머리줄(체크 칸 없음)이 생겨 항목 줄(.prep__row)만 본다
    wrapper.findAll('tbody tr.prep__row').forEach((tr) => {
      expect(tr.element.firstElementChild.querySelector('input[type="checkbox"]')).not.toBeNull()
    })
    expect(button().attributes('disabled')).toBeDefined()
    expect(button().element.closest('.prep__table')).toBeNull()
    expect(note().exists()).toBe(false)
  })

  it('체크 칸마다 [근거 n]을 뺀 항목 이름이 든 aria-label이 있다', async () => {
    get.mockResolvedValue(THREE)
    await mountChecklist()
    expect(checks().map((c) => c.attributes('aria-label'))).toEqual([
      '제안서 — 30쪽 이내 고르기',
      '정보보호 서약서 고르기',
      '유사 실적 1건 고르기',
    ])
  })

  it('고르면 버튼에 개수가 보이고, 누르면 고른 순서대로 본문을 담는다', async () => {
    get.mockResolvedValue(THREE)
    post.mockResolvedValue({ added: 2, skipped: 0, items: [] })
    await mountChecklist()
    await tick(2)
    await tick(0)
    expect(button().text().replace(/\s+/g, ' ')).toBe('고른 항목 체크리스트에 담기 (2)')
    expect(button().attributes('disabled')).toBeUndefined()

    await pickSubmit()
    expect(post).toHaveBeenCalledWith('/watches/pre-specs/PS1/checklist', {
      titles: ['유사 실적 1건', '제안서 — 30쪽 이내'],
    })
  })

  it('성공하면 「n개를 담았습니다」 + 「보드에서 보기」, 고른 것은 풀린다', async () => {
    get.mockResolvedValue(THREE)
    post.mockResolvedValue({ added: 1, skipped: 1, items: [] })
    await mountChecklist()
    await tick(0)
    await tick(1)
    await pickSubmit()

    const result = wrapper.get('[data-testid="checklist-pick-result"]')
    expect(result.text()).toContain('1개를 담았습니다 · 1개는 이미 있습니다')
    expect(result.get('a').attributes('href')).toBe('/plans')
    expect(checks().every((c) => !c.element.checked)).toBe(true)
    expect(button().attributes('disabled')).toBeDefined()
  })

  it('모두 이미 있으면 「이미 모두 담겨 있습니다」', async () => {
    get.mockResolvedValue(THREE)
    post.mockResolvedValue({ added: 0, skipped: 1, items: [] })
    await mountChecklist()
    await tick(0)
    await pickSubmit()
    expect(wrapper.get('[data-testid="checklist-pick-result"]').text()).toContain(
      '이미 모두 담겨 있습니다',
    )
  })

  it('요청 중에는 버튼이 꺼져 다시 누를 수 없다', async () => {
    get.mockResolvedValue(THREE)
    post.mockReturnValue(new Promise(() => {}))
    await mountChecklist()
    await tick(0)
    await button().trigger('click')
    await flushPromises()
    expect(button().attributes('disabled')).toBeDefined()
    await button().trigger('click')
    expect(post).toHaveBeenCalledTimes(1)
  })

  it('실패하면 구역 안에 문구와 「다시 시도」, 고른 것은 그대로이고 다시 시도하면 같은 제목으로 담는다', async () => {
    get.mockResolvedValue(THREE)
    post
      .mockRejectedValueOnce(new ApiError({ code: 'NETWORK_ERROR', message: 'x' }))
      .mockResolvedValueOnce({ added: 1, skipped: 0, items: [] })
    await mountChecklist()
    await tick(1)
    await pickSubmit()

    expect(wrapper.get('[role="alert"]').text()).toBe('체크리스트에 담지 못했습니다')
    expect(checks()[1].element.checked).toBe(true)
    expect(wrapper.findAll('tbody tr.prep__row')).toHaveLength(3) // FR-PRESPEC-02.13: 머리줄은 빼고 센다

    await wrapper.get('.retry-notice__button').trigger('click')
    await flushPromises()
    expect(post).toHaveBeenLastCalledWith('/watches/pre-specs/PS1/checklist', {
      titles: ['정보보호 서약서'],
    })
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('404 WATCH_NOT_FOUND면 찜 안내로 바꾸고 unwatched를 올린다', async () => {
    get.mockResolvedValue(THREE)
    post.mockRejectedValue(new ApiError({ code: 'WATCH_NOT_FOUND', message: 'x', status: 404 }))
    await mountChecklist()
    await tick(0)
    await pickSubmit()

    expect(note().text()).toBe('찜하면 체크리스트에 담을 수 있습니다')
    expect(checks()).toHaveLength(0)
    expect(button().exists()).toBe(false)
    expect(wrapper.emitted('unwatched')).toHaveLength(1)
  })

  it('찜하지 않았으면 체크 칸 · 버튼 대신 안내, 하트로 찜하면(watched) 바로 체크 칸이 생긴다', async () => {
    get.mockResolvedValue(THREE)
    await mountChecklist({ watched: false })
    expect(note().text()).toBe('찜하면 체크리스트에 담을 수 있습니다')
    expect(checks()).toHaveLength(0)
    expect(button().exists()).toBe(false)

    await wrapper.setProps({ watched: true })
    expect(note().exists()).toBe(false)
    expect(checks()).toHaveLength(3)
  })

  it('찜을 풀면 고른 것이 풀리고 안내로 바뀐다', async () => {
    get.mockResolvedValue(THREE)
    await mountChecklist()
    await tick(0)
    await wrapper.setProps({ watched: false })
    await wrapper.setProps({ watched: true })
    expect(checks().every((c) => !c.element.checked)).toBe(true)
  })

  it('비로그인은 체크 칸 · 버튼 · 찜 안내가 없다 (지금 안내 그대로)', async () => {
    get.mockResolvedValue(THREE)
    await mountChecklist({ watched: false, loggedIn: false })
    expect(checks()).toHaveLength(0)
    expect(button().exists()).toBe(false)
    expect(note().exists()).toBe(false)
  })

  it('분류 박스로 걸러도 고른 것은 남고 함께 담긴다', async () => {
    get.mockResolvedValue(THREE)
    post.mockResolvedValue({ added: 2, skipped: 0, items: [] })
    await mountChecklist()
    await tick(2) // 수행 실적
    await wrapper.findAll('.prep__box')[0].trigger('click') // 제출 서류만
    expect(checks()).toHaveLength(2)
    await tick(0)
    expect(button().text()).toContain('(2)')
    await pickSubmit()
    expect(post).toHaveBeenCalledWith('/watches/pre-specs/PS1/checklist', {
      titles: ['유사 실적 1건', '제안서 — 30쪽 이내'],
    })
  })

  it('20개를 고르면 나머지 체크 칸을 막고 「한 번에 20개까지 담을 수 있습니다」, 하나 풀면 다시 열린다', async () => {
    const items = Array.from({ length: 22 }, (_, i) => `항목 ${i + 1}`)
    get.mockResolvedValue(saved([{ name: '제출 서류', items }]))
    await mountChecklist()
    for (let i = 0; i < 20; i += 1) await tick(i)

    expect(wrapper.get('[data-testid="checklist-pick-limit"]').text()).toBe(
      '한 번에 20개까지 담을 수 있습니다',
    )
    expect(checks()[20].attributes('disabled')).toBeDefined()
    expect(checks()[21].attributes('disabled')).toBeDefined()
    expect(checks()[0].attributes('disabled')).toBeUndefined()

    await checks()[0].setValue(false)
    expect(wrapper.find('[data-testid="checklist-pick-limit"]').exists()).toBe(false)
    expect(checks()[20].attributes('disabled')).toBeUndefined()
  })

  it('100자를 넘는 줄은 99자 + 「…」로 담는다', async () => {
    const long = '가'.repeat(120)
    get.mockResolvedValue(saved([{ name: '제출 서류', items: [`${long} [근거 1]`] }]))
    post.mockResolvedValue({ added: 1, skipped: 0, items: [] })
    await mountChecklist()
    await tick(0)
    await pickSubmit()
    expect(post).toHaveBeenCalledWith('/watches/pre-specs/PS1/checklist', {
      titles: [`${'가'.repeat(99)}…`],
    })
  })

  it('960 미만 묶음 목록도 줄마다 체크 칸이 있다', async () => {
    get.mockResolvedValue(THREE)
    await mountChecklist({ width: 700 })
    expect(wrapper.find('.prep__boxes').exists()).toBe(false)
    expect(checks()).toHaveLength(3)
    expect(button().exists()).toBe(true)
  })

  it('360(600 미만)에서는 버튼이 목록 아래 전체 폭이다', async () => {
    get.mockResolvedValue(THREE)
    await mountChecklist({ width: 360 })
    const btn = button()
    expect(btn.classes()).toContain('v-btn--block')
    const tables = wrapper.findAll('.prep__table')
    const last = tables.at(-1).element
    expect(
      last.compareDocumentPosition(btn.element) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
  })
})
