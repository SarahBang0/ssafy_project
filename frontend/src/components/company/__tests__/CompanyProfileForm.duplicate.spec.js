// FR-REVIEW-04.7 (D-106) 회사 프로필 폼: 사업자번호 중복(409) 문구 · 개인 회원 안내
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { saveProfile } from '@/api/companies'
import CompanyProfileForm from '@/components/company/CompanyProfileForm.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/companies')

const PROFILE = {
  id: 10,
  name: '테스트(주)',
  businessNo: '1234567890',
  region: null,
  industry: '소프트웨어 개발',
  licenses: [],
}
const DUPLICATED = '이미 다른 회사가 등록한 사업자번호입니다'
const NOTE = '개인사업자라면 입력해 주십시오'

let wrapper
// memberType: 'PERSONAL' | 'COMPANY'
async function mountAs(memberType) {
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 'a', member: { name: '홍길동', role: 'OWNER' } })
  auth.memberType = memberType
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/company')
  wrapper = mount(CompanyProfileForm, {
    attachTo: document.body,
    props: { profile: PROFILE },
    global: { plugins: [router] },
  })
  await flushPromises()
}

const save = async () => {
  await wrapper
    .findAll('button')
    .find((b) => b.text() === '저장')
    .trigger('click')
  await flushPromises()
}

beforeEach(() => {
  vi.mocked(saveProfile).mockReset()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('CompanyProfileForm 사업자번호 중복 (FR-REVIEW-04.7)', () => {
  it('409 BUSINESS_NO_DUPLICATED이면 사업자번호 칸 아래 문구와 포커스가 있고 폼 오류는 없으며, 칸을 고치면 문구가 지워진다', async () => {
    await mountAs('COMPANY')
    vi.mocked(saveProfile).mockRejectedValue(
      new ApiError({
        code: 'BUSINESS_NO_DUPLICATED',
        status: 409,
        message: '이미 등록된 번호예요',
      }),
    )
    await save()

    const error = wrapper.find('#company-business-no-error')
    expect(error.text()).toBe(DUPLICATED)
    expect(wrapper.find('#company-business-no').attributes('aria-describedby')).toBe(
      'company-business-no-error',
    )
    expect(document.activeElement).toBe(wrapper.find('#company-business-no').element)
    expect(wrapper.find('form [role="alert"]').exists()).toBe(false)

    await wrapper.find('#company-business-no').setValue('2345678901')
    expect(wrapper.find('#company-business-no-error').exists()).toBe(false)
  })

  it('다른 409 코드는 사업자번호 칸이 아니라 폼 오류(잠시 후 다시 시도)로 보인다', async () => {
    await mountAs('COMPANY')
    vi.mocked(saveProfile).mockRejectedValue(new ApiError({ code: 'CONFLICT', status: 409 }))
    await save()

    expect(wrapper.find('#company-business-no-error').exists()).toBe(false)
    expect(wrapper.find('form [role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')
  })

  it('개인 회원에게만 「개인사업자라면 입력해 주십시오」 안내가 보인다', async () => {
    await mountAs('PERSONAL')
    expect(wrapper.text()).toContain(NOTE)
    wrapper.unmount()

    await mountAs('COMPANY')
    expect(wrapper.text()).not.toContain(NOTE)
  })
})
