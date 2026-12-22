// FR-USER-03.15 회사 프로필 보기 화면 (확정 시안 E2): 먼저 보기, 대표만 「프로필 수정하기」, 취소하면 보기, 가입 직후는 바로 입력
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getProfile, saveProfile } from '@/api/companies'
import { getRegions } from '@/api/regions'
import { useAuthStore } from '@/stores/auth'
import CompanyProfileView from '@/views/CompanyProfileView.vue'

vi.mock('@/api/companies')
vi.mock('@/api/regions')

const PROFILE = {
  id: 1,
  name: '테스트(주)',
  businessNo: '1234567890',
  region: '경기도 수원시',
  industry: '소프트웨어 개발',
  licenses: [
    { code: '0037', name: '소프트웨어사업자' },
    { code: '0036', name: '정보통신공사업' },
  ],
  scale: 'SME',
  directProduction: true,
  directProductionItems: '전산 장비',
}
const EMPTY = {
  id: 1,
  name: '빈 회사',
  businessNo: null,
  region: null,
  industry: null,
  licenses: [],
  scale: null,
  directProduction: null,
  directProductionItems: null,
}

let wrapper
async function mountAs(role, { profile = PROFILE, path = '/company' } = {}) {
  useAuthStore().setLogin({ accessToken: 'a', member: { name: '홍길동', role } })
  vi.mocked(getProfile).mockResolvedValue(profile)
  vi.mocked(getRegions).mockResolvedValue([{ name: '경기도', districts: ['수원시'] }])
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push(path)
  wrapper = mount(CompanyProfileView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const button = (label) => wrapper.findAll('button').find((b) => b.text() === label)
const rowsOf = (testid) =>
  wrapper
    .findAll(`[data-testid="${testid}"] dt`)
    .map((dt) => [dt.text(), dt.element.nextElementSibling.textContent.trim()])

describe('CompanyProfileView 보기 화면 (FR-USER-03.15)', () => {
  beforeEach(() => {
    vi.mocked(getProfile).mockReset()
    vi.mocked(saveProfile).mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('[1] 들어오면 입력 칸 없이 회사명 머리 · 기본 정보 · 면허 · 인증을 서버 값으로 보인다', async () => {
    await mountAs('OWNER')

    expect(wrapper.find('h1').text()).toBe('회사 프로필')
    expect(wrapper.find('form').exists()).toBe(false)
    expect(wrapper.find('input').exists()).toBe(false)
    expect(wrapper.find('h2').text()).toBe('테스트(주)')
    expect(rowsOf('company-basic')).toEqual([
      ['사업자등록번호', '123-45-67890'],
      ['업종', '소프트웨어 개발'],
      ['기업 규모', '중소기업'],
      ['소재지', '경기도 수원시'],
    ])
    const licenses = rowsOf('company-licenses')
    expect(licenses[1]).toEqual(['직접생산확인', '있음'])
    expect(licenses[2]).toEqual(['품목', '전산 장비'])
    expect(
      wrapper.findAll('[data-testid="company-licenses"] .ui-chip').map((c) => c.text()),
    ).toEqual(['소프트웨어사업자', '정보통신공사업'])
  })

  it('[1] 빈 값은 「없음」, 직접생산확인이 null이면 「모름」이다', async () => {
    await mountAs('OWNER', { profile: EMPTY })

    expect(rowsOf('company-basic').map(([, v]) => v)).toEqual(['없음', '없음', '없음', '없음'])
    expect(rowsOf('company-licenses')).toEqual([
      ['보유 면허', '없음'],
      ['직접생산확인', '모름'],
      ['품목', '없음'],
    ])
  })

  it('[2] 대표가 「프로필 수정하기」를 누르면 같은 주소에서 입력 화면(「회사 프로필 수정」)이 되고, 「취소」로 저장 없이 보기로 돌아온다', async () => {
    await mountAs('OWNER')

    await button('프로필 수정하기').trigger('click')
    await flushPromises()
    expect(wrapper.find('h1').text()).toBe('회사 프로필 수정')
    expect(wrapper.find('form').exists()).toBe(true)
    expect(button('프로필 수정하기')).toBeUndefined()

    await button('취소').trigger('click')
    await flushPromises()
    expect(wrapper.find('h1').text()).toBe('회사 프로필')
    expect(wrapper.find('form').exists()).toBe(false)
    expect(saveProfile).not.toHaveBeenCalled()
  })

  it('FR-MYPAGE-01.33: 「취소」는 「저장」 바로 앞 하나뿐이고, 저장 중에는 막힌다', async () => {
    await mountAs('OWNER')
    vi.mocked(saveProfile).mockReturnValue(new Promise(() => {}))
    await button('프로필 수정하기').trigger('click')
    await flushPromises()

    expect(wrapper.findAll('button').filter((b) => b.text() === '취소')).toHaveLength(1)
    expect(button('취소').element.nextElementSibling).toBe(button('저장').element)
    expect(button('취소').attributes('disabled')).toBeUndefined()

    await button('저장').trigger('click')

    expect(button('취소').attributes('disabled')).toBeDefined()
  })

  it('[2] 저장하면 보기로 돌아와 응답 값과 「저장했습니다」가 보인다', async () => {
    await mountAs('OWNER')
    vi.mocked(saveProfile).mockResolvedValue({ ...PROFILE, industry: '제조업' })
    await button('프로필 수정하기').trigger('click')
    await flushPromises()

    await button('저장').trigger('click')
    await flushPromises()

    expect(wrapper.find('form').exists()).toBe(false)
    expect(wrapper.find('[role="status"]').text()).toBe('저장했습니다')
    expect(rowsOf('company-basic')[1]).toEqual(['업종', '제조업'])
  })

  it('[2] 구성원에게는 「프로필 수정하기」가 없고 보기만 있다', async () => {
    await mountAs('MEMBER')

    expect(button('프로필 수정하기')).toBeUndefined()
    expect(wrapper.find('form').exists()).toBe(false)
    expect(wrapper.find('h2').text()).toBe('테스트(주)')
  })

  it('[3] 가입 직후(from=signup)는 바로 입력 화면이고 「취소」 · 「프로필 수정하기」가 없다', async () => {
    await mountAs('OWNER', { path: '/company?from=signup' })

    expect(wrapper.find('h1').text()).toBe('회사 프로필')
    expect(wrapper.find('form').exists()).toBe(true)
    expect(button('프로필 수정하기')).toBeUndefined()
    expect(button('취소')).toBeUndefined()
  })
})

// FR-USER-03.17 (디자이너 검수): 「프로필 수정하기」는 내용(면허 표) 아래 오른쪽 끝
describe('CompanyProfileView 수정하기 자리 (FR-USER-03.17)', () => {
  beforeEach(() => vi.mocked(getProfile).mockReset())
  afterEach(() => wrapper?.unmount())

  it('대표: 버튼은 면허 표 뒤에 있고 오른쪽 끝 줄(justify-end) 안 기본 버튼이며, 제목 줄에는 없다', async () => {
    await mountAs('OWNER')

    const edit = button('프로필 수정하기')
    const licenses = wrapper.find('[data-testid="company-licenses"]').element
    expect(
      licenses.compareDocumentPosition(edit.element) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(edit.element.parentElement.classList).toContain('justify-end')
    expect(edit.classes()).toContain('ui-btn--primary')
    expect(wrapper.find('h1').element.parentElement.textContent).not.toContain('프로필 수정하기')
  })

  it('구성원: 버튼이 없다', async () => {
    await mountAs('MEMBER')

    expect(button('프로필 수정하기')).toBeUndefined()
  })
})
