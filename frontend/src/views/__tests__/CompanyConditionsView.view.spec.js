// FR-USER-03.15 맞춤 조건 보기 화면 (확정 시안 E3): 먼저 보기 + 맞춤 공고 건수 줄, 대표만 「맞춤 조건 수정하기」, 빈 조건의 대표는 바로 입력
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getCategories } from '@/api/categories'
import { getConditions } from '@/api/companies'
import { getRecommendedBids } from '@/api/recommended'
import { useAuthStore } from '@/stores/auth'
import CompanyConditionsView from '@/views/CompanyConditionsView.vue'

vi.mock('@/api/companies')
vi.mock('@/api/categories')
vi.mock('@/api/recommended')

const CONDITIONS = {
  includeKeywords: ['클라우드', 'AI 보안'],
  excludeKeywords: ['청소'],
  budgetMin: 100000000,
  budgetMax: null,
  categories: ['소프트웨어개발'],
  negotiationOnly: true,
}
const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

let wrapper
async function mountAs(role, conditions = CONDITIONS) {
  useAuthStore().setLogin({ accessToken: 'a', member: { name: '홍길동', role } })
  vi.mocked(getConditions).mockResolvedValue(conditions)
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/company/conditions')
  wrapper = mount(CompanyConditionsView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const button = (label) => wrapper.findAll('button').find((b) => b.text() === label)
const rows = () =>
  wrapper
    .findAll('[data-testid="conditions-view"] dt')
    .map((dt) => [dt.text(), dt.element.nextElementSibling.textContent.replace(/\s+/g, ' ').trim()])
const countLine = () => wrapper.find('[data-testid="conditions-match-count"]')

describe('CompanyConditionsView 보기 화면 (FR-USER-03.15)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(getRecommendedBids).mockReset()
    vi.mocked(getRecommendedBids).mockResolvedValue({
      items: [],
      page: 1,
      size: 1,
      totalCount: 1234,
    })
    vi.mocked(getCategories).mockResolvedValue({ groups: [] })
  })
  afterEach(() => wrapper?.unmount())

  // 칩은 붙은 글자로 읽힌다 (클라우드 + AI 보안)
  it('[4] 저장된 조건이 있으면 입력 칸 없이 다섯 줄 표로 보인다', async () => {
    await mountAs('OWNER')

    expect(wrapper.find('h1').text()).toBe('맞춤 조건')
    expect(wrapper.find('form').exists()).toBe(false)
    expect(rows()).toEqual([
      ['관심 키워드', '클라우드AI 보안'],
      ['제외 키워드', '청소'],
      ['분류', '소프트웨어개발'],
      ['추정가격 범위', '1억원 이상'],
      ['계약 방식', '제안서로 평가하는 공고만'],
    ])
  })

  it('[4] 위에 「이 조건에 맞는 공고가 지금 n건 있습니다」와 「맞춤 공고 보기 →」가 맞춤 공고 totalCount로 보인다', async () => {
    await mountAs('OWNER')

    expect(getRecommendedBids).toHaveBeenCalledTimes(1)
    expect(getRecommendedBids).toHaveBeenCalledWith({ size: 1 })
    expect(countLine().text().replace(/\s+/g, ' ')).toBe(
      '이 조건에 맞는 공고가 지금 1,234건 있습니다 맞춤 공고 보기 →',
    )
    expect(countLine().find('a').attributes('href')).toBe('/recommended')
  })

  it('[4] 건수를 못 받으면 줄 없이 표만 보인다', async () => {
    vi.mocked(getRecommendedBids).mockRejectedValue(
      new ApiError({ code: 'INTERNAL_ERROR', status: 500 }),
    )
    await mountAs('OWNER')

    expect(countLine().exists()).toBe(false)
    expect(rows()).toHaveLength(5)
  })

  it('[4] 대표가 「맞춤 조건 수정하기」를 누르면 입력 화면(「맞춤 조건 수정」)이 되고, 「취소」로 보기로 돌아온다', async () => {
    await mountAs('OWNER')

    await button('맞춤 조건 수정하기').trigger('click')
    await flushPromises()
    expect(wrapper.find('h1').text()).toBe('맞춤 조건 수정')
    expect(wrapper.find('form').exists()).toBe(true)

    // FR-MYPAGE-01.30 59번: 「취소」는 저장 버튼 바로 왼쪽 하나뿐이고, 누르면 고치던 값을 버린다
    expect(button('취소').element.nextElementSibling).toBe(
      button('저장하고 맞춤 공고 보기').element,
    )
    expect(wrapper.findAll('button').filter((b) => b.text() === '취소')).toHaveLength(1)
    const negotiation = () => wrapper.find('#conditions-negotiation')
    await negotiation().setValue(false)

    await button('취소').trigger('click')
    await flushPromises()
    expect(wrapper.find('h1').text()).toBe('맞춤 조건')
    expect(wrapper.find('form').exists()).toBe(false)

    await button('맞춤 조건 수정하기').trigger('click')
    expect(negotiation().element.checked).toBe(true)
  })

  it('[4] 구성원에게는 「맞춤 조건 수정하기」가 없다', async () => {
    await mountAs('MEMBER')

    expect(button('맞춤 조건 수정하기')).toBeUndefined()
    expect(wrapper.find('form').exists()).toBe(false)
  })

  it('[5] 조건이 빈 회사의 대표는 바로 입력 화면이고 「취소」가 없으며 건수를 부르지 않는다', async () => {
    await mountAs('OWNER', EMPTY)

    expect(wrapper.find('h1').text()).toBe('맞춤 조건 수정')
    expect(wrapper.find('form').exists()).toBe(true)
    expect(button('취소')).toBeUndefined()
    expect(getRecommendedBids).not.toHaveBeenCalled()
  })

  it('[5] 조건이 빈 회사의 구성원은 보기 화면에서 모두 「없음」 · 「제한 없음」이다', async () => {
    await mountAs('MEMBER', EMPTY)

    expect(wrapper.find('form').exists()).toBe(false)
    expect(rows().map(([, v]) => v)).toEqual(['없음', '없음', '없음', '없음', '제한 없음'])
  })
})

// FR-USER-03.17 (디자이너 검수): 「맞춤 조건 수정하기」는 내용 아래 오른쪽 끝
describe('CompanyConditionsView 수정하기 자리 (FR-USER-03.17)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(getRecommendedBids).mockReset()
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [], page: 1, size: 20, totalCount: 0 })
  })
  afterEach(() => wrapper?.unmount())

  it('대표: 버튼은 조건 표 뒤 오른쪽 끝 줄 안 기본 버튼이고, 제목 줄에는 없다', async () => {
    await mountAs('OWNER')

    const edit = button('맞춤 조건 수정하기')
    const table = wrapper.find('[data-testid="conditions-view"]').element
    expect(
      table.compareDocumentPosition(edit.element) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(edit.element.parentElement.classList).toContain('justify-end')
    expect(edit.classes()).toContain('ui-btn--primary')
    expect(wrapper.find('h1').element.parentElement.textContent).not.toContain('수정하기')
  })
})

// FR-MYPAGE-01.30 58번: 회사 프로필 화면과 같은 「대표만 수정 가능」 배지
describe('CompanyConditionsView 대표만 수정 가능 배지 (FR-MYPAGE-01.30)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [], page: 1, size: 1, totalCount: 0 })
    vi.mocked(getCategories).mockResolvedValue({ groups: [] })
  })
  afterEach(() => wrapper?.unmount())

  const badge = () => wrapper.find('[data-testid="owner-only-badge"]')
  async function mountAsType(role, memberType) {
    await mountAs(role)
    useAuthStore().memberType = memberType
    await flushPromises()
  }

  it('기업 구성원에게는 조건 표 아래 오른쪽에 회색 배지가 보인다', async () => {
    await mountAsType('MEMBER', 'COMPANY')

    expect(badge().text()).toBe('대표만 수정 가능')
    expect(badge().classes()).toContain('ui-chip--soft')
    expect(badge().element.parentElement.classList).toContain('justify-end')
    const table = wrapper.find('[data-testid="conditions-view"]').element
    expect(
      table.compareDocumentPosition(badge().element) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
  })

  it('대표 · 개인 회원 · 회원 종류를 받기 전에는 배지가 없다', async () => {
    for (const [role, memberType] of [
      ['OWNER', 'COMPANY'],
      ['MEMBER', 'PERSONAL'],
      ['MEMBER', null],
    ]) {
      await mountAsType(role, memberType)
      expect(badge().exists(), `${role} ${memberType}`).toBe(false)
      wrapper.unmount()
    }
  })
})

// FR-USER-07.26 맞춤 조건 안내: 개인 회원은 「내 맞춤 공고」, 받기 전에는 기업 글자로 자리만 잡고 가린다
describe('CompanyConditionsView 안내 글자 (FR-USER-07.26)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [], page: 1, size: 1, totalCount: 0 })
    vi.mocked(getCategories).mockResolvedValue({ groups: [] })
  })
  afterEach(() => wrapper?.unmount())

  const desc = () => wrapper.find('.company-conditions__desc')
  async function mountType(memberType) {
    await mountAs('OWNER')
    useAuthStore().memberType = memberType
    await flushPromises()
  }

  it('[4] 개인 회원: 「저장하면 내 맞춤 공고가 바로 바뀝니다」', async () => {
    await mountType('PERSONAL')
    expect(desc().text()).toBe('저장하면 내 맞춤 공고가 바로 바뀝니다')
  })

  it('[4] 기업 회원: 「저장하면 우리 회사 모두의 맞춤 공고가 바로 바뀝니다」 그대로다', async () => {
    await mountType('COMPANY')
    expect(desc().text()).toBe('저장하면 우리 회사 모두의 맞춤 공고가 바로 바뀝니다')
    expect(desc().classes()).not.toContain('company-conditions__desc--pending')
  })

  it('[6] 회원 종류를 받기 전: 기업 글자로 자리만 잡고 가림 표시가 붙는다', async () => {
    await mountType(null)
    expect(desc().text()).toBe('저장하면 우리 회사 모두의 맞춤 공고가 바로 바뀝니다')
    expect(desc().classes()).toContain('company-conditions__desc--pending')
  })
})

describe('CompanyConditionsView 수정 화면 배치 (FR-MYPAGE-01.37)', () => {
  afterEach(() => wrapper?.unmount())

  // 두 칸 모양은 CSS라 여기서는 칸 순서와 배치 클래스만 본다
  it('네 칸은 배치 클래스 안에 관심 → 제외 → 예산 → 분류 순서이고 박스 모드의 v-row는 없다', async () => {
    vi.mocked(getCategories).mockResolvedValue({ groups: [] })
    await mountAs('OWNER', EMPTY)

    const cells = wrapper.findAll('.conditions-form__fields > *')
    expect(cells).toHaveLength(4)
    expect(cells[0].find('#conditions-include-keyword').exists()).toBe(true)
    expect(cells[1].find('#conditions-exclude-keyword').exists()).toBe(true)
    expect(cells[2].find('#conditions-budget-min').exists()).toBe(true)
    expect(cells[3].find('#conditions-category').exists()).toBe(true)
    expect(wrapper.find('form .v-row').exists()).toBe(false)
  })

  it('체크박스와 「취소」 · 저장 버튼이 같은 줄 상자 안에 있고 체크박스가 앞이다', async () => {
    vi.mocked(getCategories).mockResolvedValue({ groups: [] })
    await mountAs('OWNER')
    await button('맞춤 조건 수정하기').trigger('click')

    const controls = wrapper.findAll('.conditions-form__footer :is(input, button)')
    expect(controls).toHaveLength(3)
    expect(controls[0].attributes('id')).toBe('conditions-negotiation')
    expect(controls[1].text()).toBe('취소')
    expect(controls[2].text()).toBe('저장하고 맞춤 공고 보기')
  })
})
