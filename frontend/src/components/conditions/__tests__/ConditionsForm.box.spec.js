// FR-USER-03.15(12/08): 회사 프로필 · 맞춤 조건 입력 화면 문구를 하십시오체로 바꿔(「~어요」→「~습니다」) 기대 글자만 고쳤다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { saveConditions } from '@/api/companies'
import ConditionsForm from '@/components/conditions/ConditionsForm.vue'

vi.mock('@/api/companies')

// FR-MATCH-01.22 박스 모드 (수용 기준 1·2·4·6·7). 폼을 직접 마운트하고, 라우터는 push만 감시한다.
const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}
const SAVED = { ...EMPTY, includeKeywords: ['챗봇'], budgetMin: 50000000 }

function deferred() {
  let resolve
  const promise = new Promise((res) => {
    resolve = res
  })
  return { promise, resolve }
}

let router
let push

function mountForm(conditions = SAVED, props = {}) {
  return mount(ConditionsForm, {
    attachTo: document.body,
    props: { conditions, inBox: true, ...props },
    global: { plugins: [router] },
  })
}

const buttonByText = (w, text) => w.findAll('button').find((b) => b.text() === text)
const saveButton = (w) => buttonByText(w, '저장하고 다시 보기')
const cancelButton = (w) => buttonByText(w, '취소')

describe('ConditionsForm 박스 모드 (FR-MATCH-01.22)', () => {
  beforeEach(() => {
    vi.mocked(saveConditions).mockReset()
    vi.mocked(saveConditions).mockResolvedValue(undefined)
    router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { render: () => null } }],
    })
    push = vi.spyOn(router, 'push').mockResolvedValue(undefined)
  })

  afterEach(() => {
    document.body.innerHTML = ''
    vi.restoreAllMocks()
  })

  it('[1] 버튼이 「취소」·「저장하고 다시 보기」 두 개이고 「저장하고 맞춤 공고 보기」는 없다', () => {
    const w = mountForm()

    expect(w.findAll('button').map((b) => b.text())).toEqual(
      expect.arrayContaining(['취소', '저장하고 다시 보기']),
    )
    expect(cancelButton(w).exists()).toBe(true)
    expect(saveButton(w).exists()).toBe(true)
    expect(buttonByText(w, '저장하고 맞춤 공고 보기')).toBeUndefined()
    w.unmount()
  })

  it('[9] 네 칸이 실제 Vuetify 두 칸 배치(v-row 안 v-col md=6)로 관심 · 제외 · 예산 · 분류 순서다', () => {
    const w = mountForm()

    const cols = w.findAll('.v-row > .v-col-md-6')
    expect(cols).toHaveLength(4)
    expect(cols[0].find('#conditions-include-keyword').exists()).toBe(true)
    expect(cols[1].find('#conditions-exclude-keyword').exists()).toBe(true)
    expect(cols[3].find('#conditions-category').exists()).toBe(true)
    w.unmount()
  })

  it('[2] 저장 성공이면 saveConditions 한 번, saved 한 번(보낸 6키)이고 router.push는 없다', async () => {
    const w = mountForm()

    await saveButton(w).trigger('click')
    await flushPromises()

    const sent = {
      includeKeywords: ['챗봇'],
      excludeKeywords: [],
      budgetMin: 50000000,
      budgetMax: null,
      categories: [],
      negotiationOnly: false,
    }
    expect(saveConditions).toHaveBeenCalledTimes(1)
    expect(saveConditions).toHaveBeenCalledWith(sent)
    expect(w.emitted('saved')).toHaveLength(1)
    expect(w.emitted('saved')[0]).toEqual([sent])
    expect(push).not.toHaveBeenCalled()
    w.unmount()
  })

  it('[3] 「저장하고 다시 보기」를 두 번 눌러도 요청 한 번, saved 한 번이다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    const w = mountForm()

    await saveButton(w).trigger('click')
    await saveButton(w).trigger('click')
    pending.resolve()
    await flushPromises()

    expect(saveConditions).toHaveBeenCalledTimes(1)
    expect(w.emitted('saved')).toHaveLength(1)
    w.unmount()
  })

  it('[4] 「취소」를 누르면 cancel 한 번이고 요청은 없다. 저장 중에는 「취소」가 비활성이다', async () => {
    const w = mountForm()

    await cancelButton(w).trigger('click')

    expect(w.emitted('cancel')).toHaveLength(1)
    expect(saveConditions).not.toHaveBeenCalled()

    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    await saveButton(w).trigger('click')
    await flushPromises()
    expect(cancelButton(w).attributes('disabled')).toBeDefined()

    pending.resolve()
    await flushPromises()
    w.unmount()
  })

  it('[5] 403 FORBIDDEN이면 버튼 위에 「대표만 수정할 수 있습니다」가 보이고 saved는 없다', async () => {
    vi.mocked(saveConditions).mockRejectedValue(new ApiError({ code: 'FORBIDDEN', status: 403 }))
    const w = mountForm()

    await saveButton(w).trigger('click')
    await flushPromises()

    expect(w.find('form [role="alert"]').text()).toBe('대표만 수정할 수 있습니다')
    expect(w.emitted('saved')).toBeUndefined()
    expect(push).not.toHaveBeenCalled()
    w.unmount()
  })

  it('[6] 저장 요청 중 폼을 언마운트하면 요청이 끝나도 saved가 없다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    const w = mountForm()

    await saveButton(w).trigger('click')
    w.unmount()
    pending.resolve()
    await flushPromises()

    expect(saveConditions).toHaveBeenCalledTimes(1)
    expect(w.emitted('saved')).toBeUndefined()
  })

  it('[7] 노출한 focus()를 부르면 관심 키워드 입력에 포커스가 간다', async () => {
    const w = mountForm(EMPTY)
    expect(document.activeElement?.id).not.toBe('conditions-include-keyword')

    w.vm.focus()
    await flushPromises()

    expect(document.activeElement.id).toBe('conditions-include-keyword')
    w.unmount()
  })
})
