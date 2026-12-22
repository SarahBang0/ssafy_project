// FR-USER-03.15(12/08): 회사 프로필이 먼저 보기 화면이 되어, 입력 칸을 보는 테스트는 대표로 로그인해 「프로필 수정하기」를 누른 뒤 확인한다 (openProfileEditor). 기대값과 문구(「~어요」→하십시오체)만 맞췄다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getProfile, saveProfile } from '@/api/companies'
import { getRegions } from '@/api/regions'
import { useAuthStore } from '@/stores/auth'
import CompanyProfileView from '@/views/CompanyProfileView.vue'
import { openProfileEditor } from './companyTestHelpers'

vi.mock('@/api/companies')
vi.mock('@/api/regions')

// FR-BID-06.11 기업 규모·직접생산확인증명서·직접생산 품목 칸 (서버 06.5 #940 키: scale, directProduction, directProductionItems)
const PROFILE = {
  id: 10,
  name: '테스트(주)',
  businessNo: '1234567890',
  region: '경기도 수원시',
  industry: '소프트웨어 개발',
  scale: null,
  directProduction: null,
  directProductionItems: null,
  licenses: [],
}
const member = (role) => ({ id: 1, name: '홍길동', role, companyId: 10, companyName: '테스트(주)' })

let wrapper
async function mountAs(role, profile = {}) {
  useAuthStore().setLogin({ accessToken: 'a', member: member(role) })
  vi.mocked(getProfile).mockResolvedValue({ ...PROFILE, ...profile })
  vi.mocked(getRegions).mockResolvedValue([{ name: '경기도', districts: ['수원시'] }])
  // 서버처럼 받은 본문을 저장 뒤 값으로 돌려준다
  vi.mocked(saveProfile).mockImplementation(async (body) => ({ id: 10, ...body }))
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/company')
  wrapper = mount(CompanyProfileView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
  await openProfileEditor(wrapper)
}
const extra = () => wrapper.find('[data-testid="company-extra"]')
// FR-MYPAGE-01.29: 라디오가 사이트 부품(UiRadioGroup)이 되어 선택자를 .v-radio에서 바꿈
const radioLabels = () =>
  extra()
    .findAll('.ui-radio-group__item')
    .map((r) => r.text())
const radio = (label) =>
  extra()
    .findAll('.ui-radio-group__item')
    .find((r) => r.text() === label)
async function choose(label) {
  await radio(label).find('input').setValue(true)
}
const itemsInput = () => wrapper.find('#company-production-items')
async function clickSave() {
  await wrapper
    .findAll('button')
    .find((b) => b.text() === '저장')
    .trigger('click')
  await flushPromises()
}
const sentBody = () => vi.mocked(saveProfile).mock.calls[0][0]

describe('FR-BID-06.11 기업 규모·직접생산확인증명서·직접생산 품목', () => {
  beforeEach(() => {
    vi.mocked(saveProfile).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
  })

  it('기업 규모는 서버 4값과 「선택 안 함」, 아래에 소상공인 안내가 있고 예시 데이터 표시는 없다', async () => {
    await mountAs('OWNER')

    expect(radioLabels()).toEqual([
      '소기업',
      '중소기업',
      '중견기업',
      '대기업',
      '선택 안 함',
      '있음',
      '없음',
      '모름',
    ])
    expect(extra().text()).toContain('소상공인은 소기업을 골라 주십시오')
    expect(extra().find('[data-testid="mock-note"]').exists()).toBe(false)
    expect(radio('선택 안 함').find('input').element.checked).toBe(true)
    expect(radio('모름').find('input').element.checked).toBe(true)
  })

  it('대표가 고르고 품목을 쓰면 PUT 본문에 세 키가 서버 값으로 가고, 품목은 앞뒤 공백을 뺀다', async () => {
    await mountAs('OWNER')
    expect(itemsInput().exists()).toBe(false)

    await choose('중소기업')
    await choose('있음')
    await itemsInput().setValue('  소프트웨어 개발  ')
    await clickSave()
    // 03.15: 저장하면 보기로 돌아가므로 다시 「프로필 수정하기」를 눌러 칸을 본다
    await openProfileEditor(wrapper)

    expect(sentBody()).toMatchObject({
      scale: 'SME',
      directProduction: true,
      directProductionItems: '소프트웨어 개발',
    })
    expect(itemsInput().attributes('maxlength')).toBe('200')
  })

  it('「선택 안 함」·「모름」·빈 품목으로 저장하면 세 키가 모두 null이다', async () => {
    await mountAs('OWNER', {
      scale: 'LARGE',
      directProduction: true,
      directProductionItems: '가구',
    })
    expect(radio('대기업').find('input').element.checked).toBe(true)
    expect(itemsInput().element.value).toBe('가구')

    await itemsInput().setValue('   ')
    await choose('선택 안 함')
    await choose('모름')
    await clickSave()

    expect(sentBody()).toMatchObject({
      scale: null,
      directProduction: null,
      directProductionItems: null,
    })
  })

  it('증명서가 「있음」이 아니면 품목 칸은 숨지만 저장된 품목은 그대로 보내 지우지 않는다', async () => {
    await mountAs('OWNER', {
      scale: 'SMALL',
      directProduction: false,
      directProductionItems: '가구',
    })
    expect(itemsInput().exists()).toBe(false)

    await clickSave()

    expect(sentBody()).toMatchObject({
      scale: 'SMALL',
      directProduction: false,
      directProductionItems: '가구',
    })
  })

  it('저장 응답의 세 키로 칸을 다시 채운다', async () => {
    await mountAs('OWNER')
    vi.mocked(saveProfile).mockResolvedValue({
      ...PROFILE,
      scale: 'MIDDLE',
      directProduction: true,
      directProductionItems: '서버가 정리한 품목',
    })

    await choose('대기업')
    await clickSave()
    // 03.15: 저장하면 보기로 돌아가므로 다시 「프로필 수정하기」를 눌러 칸을 본다
    await openProfileEditor(wrapper)

    expect(radio('중견기업').find('input').element.checked).toBe(true)
    expect(itemsInput().element.value).toBe('서버가 정리한 품목')
  })

  // 03.15 2번: 구성원은 입력 화면 없이 보기 화면만 있다. 세 값을 글자로만 보는 것은 그대로 보기 화면의 칸에서 확인한다
  it('구성원은 고르는 칸 없이 세 값을 글자로만 본다', async () => {
    await mountAs('MEMBER', {
      scale: 'MIDDLE',
      directProduction: true,
      directProductionItems: '가구',
    })

    expect(wrapper.find('input').exists()).toBe(false)
    expect(wrapper.findAll('button').some((b) => b.text() === '프로필 수정하기')).toBe(false)
    expect(wrapper.find('[data-testid="company-basic"]').text()).toContain('기업 규모중견기업')
    const licenses = wrapper.find('[data-testid="company-licenses"]').text()
    expect(licenses).toContain('직접생산확인있음')
    expect(licenses).toContain('품목가구')
  })
})
