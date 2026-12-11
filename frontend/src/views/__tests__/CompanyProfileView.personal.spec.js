// FR-USER-07.17 개인 회원 프로필 화면 글자: 제목 · 사업자등록번호 줄 · 폼 사업자번호 칸 · 저장 본문 · 받기 전 자리 잡기
// FR-REVIEW-04.7 (D-106): 개인 회원에게도 사업자등록번호 줄 · 사업자번호 (선택) 칸 · 저장 본문 businessNo가 있다 ([3]·[4]·[5] 개인 회원 기대를 바꿈)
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
async function mountAs(memberType) {
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 'a', member: { name: '홍길동', role: 'OWNER' } })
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
    expect(labels()).toEqual(['사업자등록번호', '업종', '기업 규모', '소재지'])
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
