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

// FR-MATCH-02.6 M4(1.5차): 협상은 토글 칩이고, 박스 모드에서는 누르는 즉시 저장된 조건에 협상 값만 바꿔 저장한다
describe('ConditionsForm 박스 모드 협상 칩 · 칸 모양 (FR-MATCH-02.6)', () => {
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

  it('[M4-1] 칩을 켜면 고치던 다른 칸은 빼고 저장된 조건 + 협상 true로 한 번 저장하고 applied를 올린다 (saved는 없다)', async () => {
    const w = mountForm()
    await w.find('#conditions-include-keyword').setValue('고치던 글자')
    const chip = w.find('#conditions-negotiation')
    expect(chip.element.closest('.ui-toggle-chip')).not.toBeNull()

    await chip.setValue(true)
    await flushPromises()

    expect(saveConditions).toHaveBeenCalledTimes(1)
    expect(saveConditions).toHaveBeenCalledWith({ ...SAVED, negotiationOnly: true })
    expect(w.emitted('applied')).toEqual([[{ ...SAVED, negotiationOnly: true }]])
    expect(w.emitted('saved')).toBeUndefined()
    expect(push).not.toHaveBeenCalled()
    expect(w.find('#conditions-include-keyword').element.value).toBe('고치던 글자')
    w.unmount()
  })

  it('[M4-2] 저장에 실패하면 칩이 되돌아가고 버튼 위에 오류 한 줄이 보이며 applied는 없다', async () => {
    vi.mocked(saveConditions).mockRejectedValue(new ApiError({ code: 'FORBIDDEN', status: 403 }))
    const w = mountForm()
    const chip = w.find('#conditions-negotiation')

    await chip.setValue(true)
    await flushPromises()

    expect(chip.element.checked).toBe(false)
    expect(w.find('[role="alert"]').text()).toBe('대표만 수정할 수 있습니다')
    expect(w.emitted('applied')).toBeUndefined()
    w.unmount()
  })

  it('[M4-3] 바로 저장하는 동안 칩과 「저장하고 다시 보기」가 막히고, 노출한 saving이 true다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    const w = mountForm()

    await w.find('#conditions-negotiation').setValue(true)

    expect(w.find('#conditions-negotiation').element.disabled).toBe(true)
    expect(saveButton(w).attributes('disabled')).toBeDefined()
    expect(w.vm.saving).toBe(true)
    pending.resolve()
    await flushPromises()
    expect(w.vm.saving).toBe(false)
    w.unmount()
  })

  it('[M4-4] 예산은 한 칸 「최소 ~ 최대」(쉼표), 관심 키워드 칩은 연한 청록 · 제외 키워드 칩은 연한 회색 표시를 단다', () => {
    const w = mountForm({ ...SAVED, excludeKeywords: ['물품'] })

    const range = w.find('.ui-range')
    expect(range.find('#conditions-budget-min').element.value).toBe('50,000,000')
    expect(range.find('#conditions-budget-max').exists()).toBe(true)
    expect(w.find('.keyword-field__chip--include').text()).toContain('챗봇')
    expect(w.find('.keyword-field__chip--exclude').text()).toContain('물품')
    expect(w.find('#conditions-category').attributes('placeholder')).toBe('중분류')
    w.unmount()
  })
})

// FR-MATCH-02.7 R4: 박스 모드(맞춤 조건 바꾸기 상자)의 협상 칩 옆에만 「바로 적용됩니다」 작은 회색 글이 있다
describe('ConditionsForm 「바로 적용됩니다」 (FR-MATCH-02.7)', () => {
  beforeEach(() => {
    router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { render: () => null } }],
    })
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('[R4] 박스 모드에서는 협상 칩과 같은 줄에 보이고, 저장 버튼으로 저장하는 기본 모드(회사 맞춤 조건)에는 없다', () => {
    const box = mountForm()
    const note = box.find('.conditions-form__apply-note')
    expect(note.text()).toBe('바로 적용됩니다')
    expect(
      note.element.previousElementSibling.querySelector('#conditions-negotiation'),
    ).not.toBeNull()
    box.unmount()

    const plain = mountForm(SAVED, { inBox: false })
    expect(plain.text()).not.toContain('바로 적용됩니다')
    plain.unmount()
  })
})
