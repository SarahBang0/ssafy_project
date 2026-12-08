import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getProfile, saveProfile } from '@/api/companies'
import { readCompanyExtra, saveCompanyExtra } from '@/api/companyExtra'
import { getRegions } from '@/api/regions'
import { useAuthStore } from '@/stores/auth'
import CompanyProfileView from '@/views/CompanyProfileView.vue'

vi.mock('@/api/companies')
vi.mock('@/api/regions')

// FR-BID-06.11 기업 규모·직접생산확인증명서 칸 (서버 #831 대기, 값은 api/companyExtra.js 예시 저장소)
const PROFILE = {
  id: 10,
  name: '테스트(주)',
  businessNo: '1234567890',
  region: '경기도 수원시',
  industry: '소프트웨어 개발',
  licenses: [],
}
const member = (role) => ({ id: 1, name: '홍길동', role, companyId: 10, companyName: '테스트(주)' })

let wrapper
async function mountAs(role) {
  useAuthStore().setLogin({ accessToken: 'a', member: member(role) })
  vi.mocked(getProfile).mockResolvedValue({ ...PROFILE })
  vi.mocked(getRegions).mockResolvedValue([{ name: '경기도', districts: ['수원시'] }])
  vi.mocked(saveProfile).mockImplementation(async (body) => ({ id: 10, ...body }))
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/company')
  wrapper = mount(CompanyProfileView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}
const radio = (label) =>
  wrapper.findAll('[data-testid="company-extra"] .v-radio').find((r) => r.text() === label)
async function choose(label) {
  await radio(label).find('input').setValue(true)
}
async function clickSave() {
  await wrapper
    .findAll('button')
    .find((b) => b.text() === '저장')
    .trigger('click')
  await flushPromises()
}

describe('FR-BID-06.11 기업 규모·직접생산확인증명서', () => {
  beforeEach(() => {
    saveCompanyExtra({ scale: null, directProduction: null })
    vi.mocked(saveProfile).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
  })

  it('대표는 두 칸을 고르고 저장하면 예시 저장소에 06.5 키로 남는다 (서버 PUT 본문은 5키 그대로)', async () => {
    await mountAs('OWNER')
    expect(wrapper.find('[data-testid="company-extra"] [data-testid="mock-note"]').exists()).toBe(
      true,
    )
    expect(radio('선택 안 함').find('input').element.checked).toBe(true)
    expect(radio('모름').find('input').element.checked).toBe(true)

    await choose('소기업')
    await choose('있음')
    await clickSave()

    expect(Object.keys(vi.mocked(saveProfile).mock.calls[0][0]).sort()).toEqual([
      'businessNo',
      'industry',
      'licenses',
      'name',
      'region',
    ])
    expect(readCompanyExtra()).toEqual({ scale: 'SMALL', directProduction: true })
  })

  it('「선택 안 함」·「모름」으로 저장하면 둘 다 null이다', async () => {
    saveCompanyExtra({ scale: 'LARGE', directProduction: false })
    await mountAs('OWNER')
    expect(radio('대기업').find('input').element.checked).toBe(true)
    expect(radio('없음').find('input').element.checked).toBe(true)

    await choose('선택 안 함')
    await choose('모름')
    await clickSave()

    expect(readCompanyExtra()).toEqual({ scale: null, directProduction: null })
  })

  it('구성원은 고르는 칸 없이 값만 본다', async () => {
    saveCompanyExtra({ scale: 'MIDDLE', directProduction: false })
    await mountAs('MEMBER')

    expect(wrapper.find('[data-testid="company-extra"] input[type="radio"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="company-scale-text"]').text()).toBe('중견기업')
    expect(wrapper.find('[data-testid="company-production-text"]').text()).toBe('없음')
  })
})
