// FR-USER-07.17 개인 회원 프로필 화면 글자: 제목 · 사업자등록번호 줄 · 폼 사업자번호 칸 · 저장 본문 · 받기 전 자리 잡기
// FR-REVIEW-04.7 (D-106): 개인 회원에게도 사업자등록번호 줄 · 사업자번호 (선택) 칸 · 저장 본문 businessNo가 있다 ([3]·[4]·[5] 개인 회원 기대를 바꿈)
// FR-USER-07.26: 개인 회원은 기업 규모 줄이 없다 ([3] 개인 회원 기대에서 「기업 규모」를 뺌). 07.26 묶음은 맨 아래
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getProfile, saveProfile } from '@/api/companies'
import { getRegions } from '@/api/regions'
import { useAuthStore } from '@/stores/auth'
import CompanyProfileView from '@/views/CompanyProfileView.vue'
import { openProfileEditor } from './companyTestHelpers'

vi.mock('@/api/companies')
vi.mock('@/api/regions')

const PROFILE = {
  id: 1,
  name: '홍길동',
  businessNo: '1234567890',
  region: '경기도 수원시',
  industry: '소프트웨어 개발',
  licenses: [],
  scale: 'SME',
  directProduction: true,
  directProductionItems: '전산 장비',
}

let wrapper
// memberType: 'PERSONAL' | 'COMPANY' | null(받기 전)
async function mountAs(memberType, role = 'OWNER') {
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 'a', member: { name: '홍길동', role } })
  auth.memberType = memberType
  vi.mocked(getProfile).mockResolvedValue(PROFILE)
  vi.mocked(getRegions).mockResolvedValue([{ name: '경기도', districts: ['수원시'] }])
  vi.mocked(saveProfile).mockResolvedValue(PROFILE)
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/company')
  wrapper = mount(CompanyProfileView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const labels = () => wrapper.findAll('[data-testid="company-basic"] dt').map((dt) => dt.text())
const saveButton = () => wrapper.findAll('button').find((b) => b.text() === '저장')

afterEach(() => {
  vi.clearAllMocks()
  wrapper?.unmount()
  wrapper = undefined
})

describe('CompanyProfileView 개인 회원 (FR-USER-07.17)', () => {
  it('[1] 개인 회원: 제목이 「내 프로필」이다', async () => {
    await mountAs('PERSONAL')
    expect(wrapper.find('h1').text()).toBe('내 프로필')
  })

  it('[1] 기업 회원: 제목이 「회사 프로필」 그대로다', async () => {
    await mountAs('COMPANY')
    expect(wrapper.find('h1').text()).toBe('회사 프로필')
  })

  it('[2] 개인 회원: 수정 화면 제목이 「내 프로필 수정」이다', async () => {
    await mountAs('PERSONAL')
    await openProfileEditor(wrapper)
    expect(wrapper.find('h1').text()).toBe('내 프로필 수정')
  })

  it('[3] 개인 회원: 기본 정보에 사업자등록번호 줄이 있다', async () => {
    await mountAs('PERSONAL')
    expect(labels()).toEqual(['사업자등록번호', '업종', '소재지'])
  })

  it('[3] 기업 회원: 기본 정보에 사업자등록번호 줄이 있다', async () => {
    await mountAs('COMPANY')
    expect(labels()).toEqual(['사업자등록번호', '업종', '기업 규모', '소재지'])
  })

  it('[4] 개인 회원: 수정 폼에 사업자번호 칸이 있고 「개인사업자라면 입력해 주십시오」 안내가 있다', async () => {
    await mountAs('PERSONAL')
    await openProfileEditor(wrapper)
    expect(wrapper.find('#company-business-no').exists()).toBe(true)
    expect(wrapper.text()).toContain('사업자번호 (선택)')
    expect(wrapper.text()).toContain('개인사업자라면 입력해 주십시오')
  })

  it('[7] 회원 종류를 받기 전: 제목 · 사업자등록번호 줄 · 폼 사업자번호 칸이 기업 글자로 자리를 잡고 가림 표시가 붙는다', async () => {
    await mountAs(null)
    expect(wrapper.find('h1').text()).toBe('회사 프로필')
    expect(wrapper.find('h1').classes()).toContain('company-profile__title--pending')
    expect(labels()[0]).toBe('사업자등록번호')
    expect(wrapper.find('.company-view__row').classes()).toContain('company-view__row--pending')

    await openProfileEditor(wrapper)
    expect(wrapper.find('#company-business-no').exists()).toBe(true)
    expect(wrapper.find('.company-form__pending').exists()).toBe(true)
  })
})

describe('CompanyProfileView 저장 본문 (FR-USER-07.17)', () => {
  it('[5] 개인 회원: 저장 본문에 businessNo 키가 있다', async () => {
    await mountAs('PERSONAL')
    await openProfileEditor(wrapper)
    await saveButton().trigger('click')
    await flushPromises()

    expect(saveProfile).toHaveBeenCalledTimes(1)
    expect(vi.mocked(saveProfile).mock.calls[0][0].businessNo).toBe('1234567890')
  })

  it('[5] 기업 회원: 저장 본문에 businessNo가 그대로 있다', async () => {
    await mountAs('COMPANY')
    await openProfileEditor(wrapper)
    await saveButton().trigger('click')
    await flushPromises()

    expect(vi.mocked(saveProfile).mock.calls[0][0].businessNo).toBe('1234567890')
  })
})

// FR-USER-07.26 설명 「맞춤 공고 선택 시 사용」 · 「대표만 수정 가능」 배지 · 개인 회원 「이름 *」 · 기업 규모 숨김
describe('CompanyProfileView 설명 · 배지 · 개인 회원 글자 (FR-USER-07.26)', () => {
  const badge = () => wrapper.find('[data-testid="owner-only-badge"]')
  const editButton = () => wrapper.findAll('button').find((b) => b.text() === '프로필 수정하기')
  const nameLabel = () => wrapper.find('label[for="company-name"]')

  it.each([
    ['COMPANY', 'OWNER'],
    ['COMPANY', 'MEMBER'],
    ['PERSONAL', 'OWNER'],
  ])(
    '[1] %s · %s: 설명은 「맞춤 공고 선택 시 사용」이고 「대표만 수정할 수 있습니다」 문장이 없다',
    async (type, role) => {
      await mountAs(type, role)
      expect(wrapper.find('.company-profile__desc').text()).toBe('맞춤 공고 선택 시 사용')
      expect(wrapper.text()).not.toContain('대표만 수정할 수 있습니다')
    },
  )

  it('[1] 수정 화면 설명도 「맞춤 공고 선택 시 사용」이다', async () => {
    await mountAs('COMPANY')
    await openProfileEditor(wrapper)
    expect(wrapper.find('.company-profile__desc').text()).toBe('맞춤 공고 선택 시 사용')
  })

  it('[2] 기업 구성원: 「프로필 수정하기」 대신 오른쪽에 회색 배지 「대표만 수정 가능」이 있다', async () => {
    await mountAs('COMPANY', 'MEMBER')
    expect(editButton()).toBeUndefined()
    expect(badge().text()).toBe('대표만 수정 가능')
    expect(badge().classes()).toContain('ui-chip--soft')
    expect(badge().element.parentElement.classList).toContain('justify-end')
  })

  it.each([
    ['COMPANY', 'OWNER'],
    ['PERSONAL', 'OWNER'],
  ])('[2] %s · %s: 배지가 없고 「프로필 수정하기」가 있다', async (type, role) => {
    await mountAs(type, role)
    expect(badge().exists()).toBe(false)
    expect(editButton()).toBeDefined()
  })

  it('[2] 회원 종류를 받기 전 구성원: 배지가 없다', async () => {
    await mountAs(null, 'MEMBER')
    expect(badge().exists()).toBe(false)
  })

  it('[4] 개인 회원: 수정 폼 칸 이름이 「이름 *」이고 기업 규모 칸이 없다', async () => {
    await mountAs('PERSONAL')
    await openProfileEditor(wrapper)
    expect(nameLabel().text()).toBe('이름 *')
    expect(wrapper.text()).not.toContain('기업 규모')
    expect(wrapper.text()).toContain('직접생산확인증명서')
  })

  it('[4] 기업 대표: 수정 폼 칸 이름 「회사명 *」 · 기업 규모 칸 그대로다', async () => {
    await mountAs('COMPANY')
    await openProfileEditor(wrapper)
    expect(nameLabel().text()).toBe('회사명 *')
    expect(wrapper.text()).toContain('기업 규모 (선택)')
  })

  it('[4] 개인 회원: 기업 규모 칸을 숨겨도 저장 본문의 scale은 그대로다', async () => {
    await mountAs('PERSONAL')
    await openProfileEditor(wrapper)
    await saveButton().trigger('click')
    await flushPromises()
    expect(vi.mocked(saveProfile).mock.calls[0][0].scale).toBe('SME')
  })

  it('[6] 회원 종류를 받기 전: 칸 이름은 「회사명 *」으로 자리만 잡고 가림 표시가 붙는다', async () => {
    await mountAs(null)
    await openProfileEditor(wrapper)
    expect(nameLabel().text()).toBe('회사명 *')
    expect(nameLabel().classes()).toContain('company-form__pending')
  })
})

// BUG-1569: 회원 종류를 받기 전에는 「기업 규모」 줄도 사업자등록번호 줄처럼 자리만 잡고 가린다 (개인 회원 새로고침 때 잠깐 보였다 사라지지 않게)
describe('CompanyProfileView 기업 규모 줄 받기 전 (BUG-1569)', () => {
  const scaleRow = () =>
    wrapper.findAll('.company-view__row').find((row) => row.find('dt').text() === '기업 규모')

  it('회원 종류를 받기 전: 기업 규모 줄에 가림 표시가 붙는다', async () => {
    await mountAs(null)
    expect(scaleRow().classes()).toContain('company-view__row--pending')
  })

  it('기업 회원으로 받은 뒤: 기업 규모 줄에 가림 표시가 없다', async () => {
    await mountAs('COMPANY')
    expect(scaleRow().classes()).not.toContain('company-view__row--pending')
  })
})
