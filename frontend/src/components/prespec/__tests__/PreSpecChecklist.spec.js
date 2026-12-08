import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import PreSpecChecklist from '@/components/prespec/PreSpecChecklist.vue'
import { useAuthStore } from '@/stores/auth'

// FR-PRESPEC-02 준비할 것 미리보기
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

const get = vi.mocked(http.get)
const post = vi.mocked(http.post)

const saved = {
  preSpecNo: 'PS1',
  checklist: {
    sections: [
      { name: '제출 서류', items: ['제안서 [근거 1]'] },
      { name: '투입 인력', items: [] },
      { name: '수행 실적', items: ['유사 실적 1건'] },
    ],
    citations: [{ n: 1, title: '규격서.pdf', location: '12쪽', url: null }],
    notice: null,
    madeAt: '2026-12-07T10:00:00+09:00',
  },
}

let router
let wrapper
async function mountChecklist(props = {}, { loggedIn = true } = {}) {
  if (loggedIn) useAuthStore().setLogin({ accessToken: 'a', member: { companyId: 1 } })
  const stub = { template: '<div />' }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: stub },
      { path: '/login', component: stub },
    ],
  })
  await router.push('/')
  wrapper = mount(PreSpecChecklist, {
    props: { preSpecNo: 'PS1', ...props },
    global: { plugins: [router] },
  })
  await flushPromises()
}
const click = async (selector) => {
  await wrapper.find(selector).trigger('click')
  await flushPromises()
}

describe('FR-PRESPEC-02 준비할 것 미리보기', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('저장본이 있으면 개수와 표를 보이고 근거는 쪽수로 바꾼다', async () => {
    get.mockResolvedValue(saved)
    await mountChecklist()

    const cells = wrapper.findAll('tbody tr').map((tr) => tr.findAll('td').map((td) => td.text()))
    expect(cells).toEqual([
      ['제출 서류', '제안서', '12쪽'],
      ['수행 실적', '유사 실적 1건', '-'],
    ])
    expect(wrapper.text()).toContain('1개')
  })

  it('저장본이 없으면 만들기를 누른 뒤 2초마다 조회해 결과를 보인다', async () => {
    get.mockResolvedValueOnce({ preSpecNo: 'PS1', checklist: null })
    get.mockResolvedValueOnce({ status: 'DONE' })
    get.mockResolvedValueOnce(saved)
    post.mockResolvedValue({ questionId: 12, status: 'PENDING' })
    await mountChecklist()
    vi.useFakeTimers()
    await wrapper.find('.prep__make').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)

    expect(post).toHaveBeenCalledWith('/pre-specs/PS1/checklist')
    expect(get).toHaveBeenCalledWith('/ai/questions/12')
    expect(wrapper.findAll('tbody tr')).toHaveLength(2)
  })

  it('만든 시각을 KST로 보인다 (정한 것 6·11번)', async () => {
    get.mockResolvedValue(saved)
    await mountChecklist()

    expect(wrapper.find('.prep__made').text()).toBe('2026.12.07 10:00에 만든 내용입니다')
  })

  it('읽을 수 있는 규격서가 없으면 저장본 대신 질문 결과의 안내를 보인다 (정한 것 7번)', async () => {
    get.mockResolvedValueOnce({ preSpecNo: 'PS1', checklist: null })
    get.mockResolvedValueOnce({ status: 'DONE', docNotice: '읽을 수 있는 규격서가 없습니다' })
    post.mockResolvedValue({ questionId: 12, status: 'PENDING' })
    await mountChecklist()
    vi.useFakeTimers()
    await wrapper.find('.prep__make').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)

    expect(get).toHaveBeenCalledTimes(2)
    expect(wrapper.find('.prep__doc-notice').text()).toBe('읽을 수 있는 규격서가 없습니다')
    expect(wrapper.text()).not.toContain('만들지 못했습니다')
  })

  it('2차 기본값: 체크박스와 「체크리스트에 담기」를 숨긴다 (FR-PLAN-06 미정)', async () => {
    get.mockResolvedValue(saved)
    await mountChecklist({ watched: true })

    expect(wrapper.findAll('tbody tr')).toHaveLength(2)
    expect(wrapper.find('input[type="checkbox"]').exists()).toBe(false)
    expect(wrapper.find('.prep__add').exists()).toBe(false)
  })

  it('찜한 사전규격이면 고른 항목을 보드 카드 체크리스트에 담는다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(
        url === '/plans'
          ? { items: [{ watchId: 7, targetType: 'PRE_SPEC', preSpecNo: 'PS1' }] }
          : saved,
      ),
    )
    post.mockResolvedValue({})
    await mountChecklist({ watched: true, canAddToChecklist: true })
    await wrapper.find('input[type="checkbox"]').setValue(true)
    await click('.prep__add')

    expect(post).toHaveBeenCalledTimes(1)
    expect(post).toHaveBeenCalledWith('/plans/7/checklist', { title: '제안서' })
    expect(wrapper.text()).toContain('1개를 체크리스트에 담았습니다')
  })

  it('찜하지 않았으면 담지 않고 안내를 보인다', async () => {
    get.mockResolvedValue(saved)
    await mountChecklist({ canAddToChecklist: true })
    await wrapper.find('input[type="checkbox"]').setValue(true)
    await click('.prep__add')

    expect(post).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('먼저 찜하면')
  })

  it('비로그인이 만들기를 누르면 로그인 화면으로 간다', async () => {
    get.mockResolvedValue({ preSpecNo: 'PS1', checklist: null })
    await mountChecklist({}, { loggedIn: false })
    await click('.prep__make')

    expect(post).not.toHaveBeenCalled()
    expect(router.currentRoute.value.path).toBe('/login')
  })
})
