// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.15(12/08): 회사 프로필 · 맞춤 조건 입력 화면 문구를 하십시오체로 바꿔(「~어요」→「~습니다」) 기대 글자만 고쳤다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getCategories } from '@/api/categories'
import { saveConditions } from '@/api/companies'
import ConditionBadges from '@/components/conditions/ConditionBadges.vue'
import ConditionsBar from '@/components/conditions/ConditionsBar.vue'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'

vi.mock('@/api/companies')
vi.mock('@/api/categories')

// FR-MATCH-01.23 맞춤 조건 줄 (화면 체크리스트 1~11). 박스 안 폼의 칸·검사는 01.22 테스트가 본다.
const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}
const SAVED = { ...EMPTY, includeKeywords: ['챗봇', '유지관리'], budgetMin: 50000000 }
const GROUPS = {
  groups: [{ largeName: '소프트웨어', categories: [{ name: '응용소프트웨어', count: 12 }] }],
  collectedAt: '2026-12-02T09:00:00+09:00',
}

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function login(role = 'OWNER') {
  useAuthStore().setLogin({ accessToken: 'access', member: role ? { name: '홍길동', role } : null })
}

let wrapper
function mountBar(props = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/', component: { render: () => null } }],
  })
  wrapper = mount(ConditionsBar, {
    attachTo: document.body,
    props: { status: 'ready', conditions: SAVED, ...props },
    global: { plugins: [router] },
  })
  return wrapper
}

const toggle = () => wrapper.find('[data-testid="conditions-toggle"]')
const box = () => wrapper.find('[data-testid="conditions-box"]')
const buttonByText = (text) => wrapper.findAll('button').find((b) => b.text() === text)
const includeInput = () => wrapper.find('#conditions-include-keyword')
async function openBox() {
  await toggle().trigger('click')
  await flushPromises()
}
function pressKey(target, key) {
  target.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true }))
}

describe('ConditionsBar (FR-MATCH-01.23)', () => {
  beforeEach(() => {
    vi.mocked(getCategories).mockReset()
    vi.mocked(getCategories).mockResolvedValue(GROUPS)
    vi.mocked(saveConditions).mockReset()
    vi.mocked(saveConditions).mockResolvedValue(undefined)
    login('OWNER')
  })

  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
  })

  it('[1] 조건이 있으면 배지(dimmedKinds 그대로)와 「조건 바꾸기」 버튼이 있고 aria-expanded는 false, aria-controls는 박스 id다', async () => {
    mountBar({ dimmedKinds: ['category'] })

    const badges = wrapper.findComponent(ConditionBadges)
    expect(badges.exists()).toBe(true)
    expect(badges.props('conditions')).toEqual(SAVED)
    expect(badges.props('dimmedKinds')).toEqual(['category'])
    expect(toggle().text()).toBe('조건 바꾸기')
    expect(toggle().attributes('aria-expanded')).toBe('false')
    const controls = toggle().attributes('aria-controls')
    expect(controls).toBeTruthy()

    await openBox()
    expect(box().attributes('id')).toBe(controls)
  })

  it('[2] 빈 조건이면 「아직 맞춤 조건이 없습니다」와 「조건 정하기」이고, 제외 키워드만 있으면 빈 조건이 아니다', () => {
    mountBar({ conditions: EMPTY })

    expect(wrapper.text()).toContain('아직 맞춤 조건이 없습니다')
    expect(toggle().text()).toBe('조건 정하기')
    expect(wrapper.findComponent(ConditionBadges).exists()).toBe(false)

    wrapper.unmount()
    mountBar({ conditions: { ...EMPTY, excludeKeywords: ['공사'] } })
    expect(wrapper.text()).not.toContain('아직 맞춤 조건이 없습니다')
    expect(toggle().text()).toBe('조건 바꾸기')
    expect(wrapper.findComponent(ConditionBadges).exists()).toBe(true)
  })

  // FR-MYPAGE-01.32 3-1: 960 이상 첫 줄 고정은 배지가 보일 때만 붙는 class가 켠다 (로딩 · 오류 · 빈 조건은 그대로)
  it('[FR-MYPAGE-01.32] 배지가 보일 때만 첫 줄 고정 class가 있다', async () => {
    const head = () => wrapper.find('.conditions-bar__head').classes()
    mountBar()
    expect(head()).toContain('conditions-bar__head--badges')

    for (const props of [
      { conditions: EMPTY },
      { status: 'loading', conditions: null },
      { status: 'error', conditions: null },
    ]) {
      await wrapper.setProps(props)
      expect(head()).not.toContain('conditions-bar__head--badges')
    }
  })

  it('[3] loading은 role="status" 안내만(버튼 없음), error는 RetryNotice이고 다시 시도는 retry를 올리며 retrying이면 막힌다', async () => {
    mountBar({ status: 'loading', conditions: null })
    const status = wrapper.find('[role="status"]')
    expect(status.text()).toContain('맞춤 조건을 불러오는 중입니다')
    expect(toggle().exists()).toBe(false)

    await wrapper.setProps({ status: 'error' })
    expect(wrapper.text()).toContain('맞춤 조건을 불러오지 못했습니다')
    expect(toggle().exists()).toBe(false)
    await buttonByText('다시 시도').trigger('click')
    expect(wrapper.emitted('retry')).toHaveLength(1)

    await wrapper.setProps({ retrying: true })
    expect(buttonByText('다시 시도').attributes('disabled')).toBeDefined()
    expect(toggle().exists()).toBe(false)
  })

  it.each([['MEMBER'], [null]])(
    '[4] 대표가 아니면(role=%s) 버튼 대신 「조건은 대표만 바꿀 수 있습니다」 글자이고 배지는 보인다',
    (role) => {
      login(role)
      mountBar()

      expect(toggle().exists()).toBe(false)
      expect(wrapper.findAll('button').map((b) => b.text())).not.toContain('조건 바꾸기')
      expect(wrapper.text()).toContain('조건은 대표만 바꿀 수 있습니다')
      expect(wrapper.findComponent(ConditionBadges).exists()).toBe(true)
    },
  )

  it('[5] 버튼을 누르면 박스(제목·안내·×·폼)가 지금 조건으로 열리고 관심 키워드에 포커스가 가며, 다시 누르면 닫혀 포커스가 버튼으로 돌아온다', async () => {
    mountBar()

    await openBox()
    expect(toggle().attributes('aria-expanded')).toBe('true')
    expect(box().attributes('role')).toBe('region')
    const title = wrapper.find(`#${box().attributes('aria-labelledby')}`)
    expect(title.text()).toBe('맞춤 조건 바꾸기')
    expect(box().text()).toContain(
      '저장하면 아래 목록이 바로 바뀝니다. 회사 조건은 대표만 바꿀 수 있습니다',
    )
    expect(box().find('[aria-label="닫기"]').exists()).toBe(true)
    expect(box().text()).toContain('챗봇')
    expect(box().text()).toContain('저장하고 다시 보기')
    expect(document.activeElement).toBe(includeInput().element)

    await toggle().trigger('click')
    await flushPromises()
    expect(box().exists()).toBe(false)
    expect(toggle().attributes('aria-expanded')).toBe('false')
    expect(document.activeElement).toBe(toggle().element)
  })

  it('[6] 분류는 열기 전에는 부르지 않고 처음 열 때 1번, 다시 열 때는 부르지 않는다. 실패했으면 다시 열 때 다시 부르고 분류 칸만 다시 시도를 보인다', async () => {
    vi.mocked(getCategories).mockRejectedValueOnce(
      new ApiError({ code: 'INTERNAL_ERROR', status: 500 }),
    )
    mountBar()
    expect(getCategories).not.toHaveBeenCalled()

    await openBox()
    expect(getCategories).toHaveBeenCalledTimes(1)
    expect(box().text()).toContain('분류를 불러오지 못했습니다')
    expect(includeInput().exists()).toBe(true)

    // 실패 상태에서 닫았다 열면 다시 부른다 (이번엔 성공)
    await toggle().trigger('click')
    await openBox()
    expect(getCategories).toHaveBeenCalledTimes(2)
    expect(box().text()).not.toContain('분류를 불러오지 못했습니다')

    // 성공한 뒤에는 다시 열어도 부르지 않는다
    await toggle().trigger('click')
    await openBox()
    expect(getCategories).toHaveBeenCalledTimes(2)

    // 분류 칸의 「다시 시도」는 getCategories를 다시 부른다
    wrapper.unmount()
    vi.mocked(getCategories).mockRejectedValueOnce(
      new ApiError({ code: 'INTERNAL_ERROR', status: 500 }),
    )
    mountBar()
    await openBox()
    await box()
      .findAll('button')
      .find((b) => b.text() === '다시 시도')
      .trigger('click')
    await flushPromises()
    expect(getCategories).toHaveBeenCalledTimes(4)
  })

  it.each([
    ['취소', () => buttonByText('취소').trigger('click')],
    ['×', () => box().find('[aria-label="닫기"]').trigger('click')],
    ['Esc', () => pressKey(includeInput().element, 'Escape')],
  ])(
    '[7] %s로 박스가 닫히고 포커스가 버튼으로 돌아오며 다시 열면 고치던 입력이 없다',
    async (_, close) => {
      mountBar()
      await openBox()
      await includeInput().setValue('새키워드')
      pressKey(includeInput().element, 'Enter')
      await flushPromises()
      expect(box().text()).toContain('새키워드')

      await close()
      await flushPromises()

      expect(box().exists()).toBe(false)
      expect(document.activeElement).toBe(toggle().element)
      await openBox()
      expect(box().text()).not.toContain('새키워드')
    },
  )

  it('[7] Esc는 포커스가 박스 밖이면 닫지 않고, 박스 바깥을 눌러도 닫히지 않는다', async () => {
    mountBar()
    await openBox()

    toggle().element.focus()
    pressKey(toggle().element, 'Escape')
    pressKey(document.body, 'Escape')
    document.body.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushPromises()

    expect(box().exists()).toBe(true)
  })

  it('[7] 목록이 열린 칸의 Esc는 칸이 먼저 목록을 닫아도 박스를 닫지 않고, 다음 Esc가 박스를 닫는다', async () => {
    mountBar()
    await openBox()
    // Vuetify v-select처럼 칸이 자기 keydown에서 먼저 목록을 닫는 상황 (#618 지은 리뷰: 마우스로 연 분류 목록)
    const field = includeInput().element
    field.setAttribute('aria-expanded', 'true')
    field.addEventListener('keydown', (e) => {
      if (e.key === 'Escape') field.setAttribute('aria-expanded', 'false')
    })

    pressKey(field, 'Escape')
    await flushPromises()
    expect(box().exists()).toBe(true)

    pressKey(field, 'Escape')
    await flushPromises()
    expect(box().exists()).toBe(false)
  })

  it('[8] 저장 요청 중에는 ×·Esc·토글 버튼으로 닫히지 않는다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    mountBar()
    await openBox()
    await buttonByText('저장하고 다시 보기').trigger('click')
    await flushPromises()
    expect(saveConditions).toHaveBeenCalledTimes(1)

    await box().find('[aria-label="닫기"]').trigger('click')
    pressKey(includeInput().element, 'Escape')
    await toggle().trigger('click')
    await flushPromises()

    expect(box().exists()).toBe(true)
    expect(toggle().attributes('aria-expanded')).toBe('true')
    expect(toggle().attributes('aria-disabled')).toBe('true')

    pending.resolve()
    await flushPromises()
    expect(box().exists()).toBe(false)
    expect(wrapper.emitted('saved')).toHaveLength(1)
  })

  // FR-BID-01.64 4-1(12/21): 글자 안내 「조건을 저장했습니다」(conditions-saved)를 없애고 토스트로 바꿔, [9]의 안내 기대를 토스트 문구 확인으로 고쳤다 (박스 닫힘 · saved · 포커스 기대는 그대로).
  it('[9] 저장에 성공하면 박스가 닫히고 saved(6키)가 1번, 토스트 「맞춤 조건이 저장되었습니다」가 뜨고 포커스는 버튼이며, 줄에 글자 안내는 없다', async () => {
    mountBar()
    await openBox()

    await buttonByText('저장하고 다시 보기').trigger('click')
    await flushPromises()

    expect(box().exists()).toBe(false)
    expect(wrapper.emitted('saved')).toHaveLength(1)
    expect(wrapper.emitted('saved')[0][0]).toEqual(SAVED)
    expect(Object.keys(wrapper.emitted('saved')[0][0]).sort()).toEqual(Object.keys(EMPTY).sort())
    expect(useToastStore().message).toBe('맞춤 조건이 저장되었습니다')
    expect(wrapper.find('[data-testid="conditions-saved"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('조건을 저장했습니다')
    expect(document.activeElement).toBe(toggle().element)
  })

  it('[FR-BID-01.64 4-1] 박스 저장에 성공하면 토스트 「맞춤 조건이 저장되었습니다」가 뜬다 (실패하면 안 뜬다)', async () => {
    vi.mocked(saveConditions).mockRejectedValueOnce(
      new ApiError({ code: 'FORBIDDEN', status: 403, message: '서버문구' }),
    )
    mountBar()
    await openBox()

    await buttonByText('저장하고 다시 보기').trigger('click')
    await flushPromises()
    expect(useToastStore().message).toBe('')

    vi.mocked(saveConditions).mockResolvedValue(null)
    await buttonByText('저장하고 다시 보기').trigger('click')
    await flushPromises()
    expect(useToastStore().message).toBe('맞춤 조건이 저장되었습니다')
  })

  it('[9] 빈 조건에서 「조건 정하기」로 저장하면 부모가 새 값을 줘도 같은 자리 「조건 바꾸기」 버튼에 포커스가 남는다', async () => {
    mountBar({ conditions: EMPTY })
    const before = toggle().element
    await openBox()
    await buttonByText('저장하고 다시 보기').trigger('click')
    await flushPromises()
    await wrapper.setProps({ conditions: SAVED })
    await flushPromises()

    expect(toggle().text()).toBe('조건 바꾸기')
    expect(toggle().element).toBe(before)
    expect(document.activeElement).toBe(toggle().element)
  })

  it('[10] 저장이 403이면 박스가 열린 채 「대표만 수정할 수 있습니다」가 보이고 saved는 없다', async () => {
    vi.mocked(saveConditions).mockRejectedValue(
      new ApiError({ code: 'FORBIDDEN', status: 403, message: '서버문구' }),
    )
    mountBar()
    await openBox()

    await buttonByText('저장하고 다시 보기').trigger('click')
    await flushPromises()

    expect(box().exists()).toBe(true)
    expect(box().find('[role="alert"]').text()).toBe('대표만 수정할 수 있습니다')
    expect(wrapper.emitted('saved')).toBeUndefined()
    expect(wrapper.find('[data-testid="conditions-saved"]').exists()).toBe(false)
  })

  it('[11] heading="always"면 h2 「맞춤 조건」이 늘 있고, "mobile"이면 md 이상에서 숨기는 클래스가 붙는다', async () => {
    mountBar()
    expect(wrapper.find('h2').text()).toBe('맞춤 조건')
    expect(wrapper.find('h2').classes()).not.toContain('d-md-none')

    await wrapper.setProps({ heading: 'mobile' })
    expect(wrapper.find('h2').text()).toBe('맞춤 조건')
    expect(wrapper.find('h2').classes()).toContain('d-md-none')
  })

  it('[1] 한 앱에 두 줄이 와도 박스 id가 겹치지 않는다', () => {
    const both = mount(
      {
        components: { ConditionsBar },
        template:
          '<div><ConditionsBar status="ready" :conditions="c" /><ConditionsBar status="ready" :conditions="c" /></div>',
        data: () => ({ c: SAVED }),
      },
      { attachTo: document.body },
    )

    const [a, b] = both.findAll('[data-testid="conditions-toggle"]')
    expect(a.attributes('aria-controls')).not.toBe(b.attributes('aria-controls'))
    both.unmount()
  })
})

// FR-MYPAGE-01.12 (디자이너 검수): 입찰 현황은 boxed — 옅은 미색 상자 하나에 「이름 | 배지들」 줄, 버튼은 보조 버튼
describe('ConditionsBar boxed (FR-MYPAGE-01.12)', () => {
  beforeEach(() => login('OWNER'))
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
  })

  // FR-BID-01.64 3번(12/21): 입찰 현황과 맞춤 공고가 같은 조건 줄 모양이 되어(rows 구분 없음) 「이름 칸 + 값 묶음」 구조 기대를 고쳤다:
  // 상자 모양 · 묶음 순서는 그대로, 이름은 민트 배지 · 값은 글자, 협상 묶음은 이름 없이 「제안서 평가만」이 이름 배지다.
  it('boxed면 상자 모양이고 맞춤 공고 줄과 같은 조건 줄(이름 배지 · 값 글자 · 묶음 사이 작대기)이다', () => {
    mountBar({ boxed: true, conditions: { ...SAVED, negotiationOnly: true } })

    expect(wrapper.find('.conditions-bar--boxed').exists()).toBe(true)
    const groups = wrapper.findAll('[data-testid^="condition-group-"]')
    expect(groups.map((g) => g.attributes('data-testid'))).toEqual([
      'condition-group-include',
      'condition-group-budget',
      'condition-group-negotiation',
    ])
    expect(wrapper.findAll('.condition-badges__name').map((n) => n.text())).toEqual([
      '관심',
      '예산',
      '제안서 평가만',
    ])
    expect(wrapper.findAll('.condition-badges__bar')).toHaveLength(2)
    // 협상 묶음에는 이름 글자가 따로 없고 「제안서 평가만」 하나다
    const negotiation = wrapper.find('[data-testid="condition-group-negotiation"]')
    expect(negotiation.find('span.text-caption').exists()).toBe(false)
    expect(negotiation.text()).toBe('제안서 평가만')
  })

  it('boxed여도 「조건 바꾸기」는 보조 버튼이고 눌러 박스를 연다', async () => {
    mountBar({ boxed: true })

    expect(toggle().classes()).toContain('ui-btn--line')
    await openBox()
    expect(box().exists()).toBe(true)
    expect(toggle().attributes('aria-expanded')).toBe('true')
  })

  it('boxed가 아니면(맞춤 공고) 상자 모양이 없고 조건 줄 모양은 boxed와 같다', () => {
    mountBar()

    expect(wrapper.find('.conditions-bar--boxed').exists()).toBe(false)
    expect(wrapper.findAll('.condition-badges__name').map((n) => n.text())).toEqual([
      '관심',
      '예산',
    ])
    expect(wrapper.findAll('.condition-badges__bar')).toHaveLength(1)
  })

  // FR-BID-01.64 바뀜 4(민트 정리안): 맞춤 공고 줄의 「조건 바꾸기」는 글자 앞에 연필, 입찰 현황(boxed)은 연필 없이 그대로
  it('[01.64 바뀜 4] 맞춤 공고 줄의 「조건 바꾸기」는 연필 아이콘이 글자 앞에 있고, boxed에는 없다', async () => {
    mountBar()
    const pencil = toggle().find('svg.lucide-pencil')
    expect(pencil.exists()).toBe(true)
    expect(toggle().text()).toBe('조건 바꾸기')
    wrapper.unmount()

    mountBar({ boxed: true })
    expect(toggle().find('svg.lucide-pencil').exists()).toBe(false)
  })
})

// FR-MATCH-02.6 M4(1.5차): 박스의 협상 칩을 누르면 바로 저장되어 saved(보낸 6키)를 올리고, 박스는 열린 채다
describe('ConditionsBar 협상 칩 바로 반영 (FR-MATCH-02.6)', () => {
  beforeEach(() => {
    vi.mocked(getCategories).mockReset()
    vi.mocked(getCategories).mockResolvedValue(GROUPS)
    vi.mocked(saveConditions).mockReset()
    vi.mocked(saveConditions).mockResolvedValue(undefined)
    login('OWNER')
  })

  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
  })

  it('[M4-5] 칩을 켜면 saved 한 번(협상 true)이고 박스는 열린 채, 저장 토스트는 없다', async () => {
    mountBar()
    await openBox()

    await wrapper.find('#conditions-negotiation').setValue(true)
    await flushPromises()

    expect(wrapper.emitted('saved')).toEqual([[{ ...SAVED, negotiationOnly: true }]])
    expect(box().exists()).toBe(true)
    expect(wrapper.find('[data-testid="conditions-saved"]').exists()).toBe(false)
    expect(useToastStore().message).toBe('')
  })
})
