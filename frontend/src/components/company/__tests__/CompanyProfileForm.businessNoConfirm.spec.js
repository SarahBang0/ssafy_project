// FR-REVIEW-04.11 회사 프로필 폼: 사업자번호를 바꾸거나 비울 때 확인 창
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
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
const TITLE = '사업자번호를 바꾸시겠습니까?'
const MESSAGE =
  '번호를 바꾸면 확인된 입찰 참가 이력이 모두 지워지고, 리뷰의 입찰 참가 배지도 사라집니다'

let wrapper
async function mountForm(profile = PROFILE, memberType = 'COMPANY') {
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
    props: { profile },
    global: { plugins: [router] },
  })
  await flushPromises()
}

const body = () => new DOMWrapper(document.body)
const dialog = () => body().find('[role="dialog"]')
// 닫힌 뒤에도 전환 때문에 요소가 잠시 남을 수 있어 열림 여부는 활성 겹침 칸으로 본다
const dialogOpen = () => body().find('.v-overlay--active[role="dialog"]').exists()
const dialogButton = (text) =>
  dialog()
    .findAll('button')
    .find((b) => b.text() === text)
const save = async () => {
  await wrapper
    .findAll('button')
    .find((b) => b.text() === '저장')
    .trigger('click')
  await flushPromises()
}
const type = async (value) => {
  await wrapper.find('#company-business-no').setValue(value)
}

beforeEach(() => {
  // jsdom에는 없어서 창(v-dialog)이 열릴 때 필요한 것을 채운다
  vi.stubGlobal('visualViewport', {
    width: window.innerWidth,
    height: window.innerHeight,
    offsetLeft: 0,
    offsetTop: 0,
    scale: 1,
    addEventListener() {},
    removeEventListener() {},
  })
  vi.mocked(saveProfile).mockReset()
  vi.mocked(saveProfile).mockResolvedValue({ ...PROFILE })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  document.body.innerHTML = ''
  vi.unstubAllGlobals()
})

describe('CompanyProfileForm 사업자번호 변경 확인 (FR-REVIEW-04.11)', () => {
  it('저장된 번호가 있고 다른 번호로 바꿔 저장하면 확인 창이 열리고 저장 요청은 아직 없다', async () => {
    await mountForm()
    await type('2345678901')
    await save()

    expect(dialogOpen()).toBe(true)
    expect(dialog().text()).toContain(TITLE)
    expect(dialog().text()).toContain(MESSAGE)
    expect(dialogButton('취소')).toBeTruthy()
    expect(dialogButton('바꾸기')).toBeTruthy()
    expect(saveProfile).toHaveBeenCalledTimes(0)
  })

  it('저장된 번호가 있는데 칸을 비우고 저장해도 같은 창이 열린다', async () => {
    await mountForm()
    await type('')
    await save()

    expect(dialog().text()).toContain(TITLE)
    expect(saveProfile).toHaveBeenCalledTimes(0)
  })

  it('저장된 번호가 없던 회사가 처음 넣을 때는 창 없이 저장한다', async () => {
    await mountForm({ ...PROFILE, businessNo: null })
    await type('2345678901')
    await save()

    expect(dialogOpen()).toBe(false)
    expect(saveProfile).toHaveBeenCalledTimes(1)
  })

  it('저장된 번호와 같은 번호를 하이픈 있는 형식으로 넣고 저장하면 창 없이 저장한다', async () => {
    await mountForm({ ...PROFILE, businessNo: '1234567890' })
    await type('123-45-67890')
    await save()

    expect(dialogOpen()).toBe(false)
    expect(saveProfile).toHaveBeenCalledTimes(1)
  })

  it('하이픈 있는 형식으로 저장된 번호와 하이픈 없는 입력도 같은 번호로 본다', async () => {
    await mountForm({ ...PROFILE, businessNo: '123-45-67890' })
    await type('1234567890')
    await save()

    expect(dialogOpen()).toBe(false)
    expect(saveProfile).toHaveBeenCalledTimes(1)
  })

  it('「취소」면 저장 요청 없이 창이 닫히고 칸의 값은 그대로다', async () => {
    await mountForm()
    await type('2345678901')
    await save()
    await dialogButton('취소').trigger('click')
    await flushPromises()

    expect(saveProfile).toHaveBeenCalledTimes(0)
    expect(wrapper.find('#company-business-no').element.value).toBe('2345678901')
    expect(dialogOpen()).toBe(false)
  })

  it('「바꾸기」면 새 번호로 저장 요청을 보내고, 409 BUSINESS_NO_DUPLICATED면 칸 아래 기존 문구가 보인다', async () => {
    await mountForm()
    vi.mocked(saveProfile).mockRejectedValue(
      new ApiError({ code: 'BUSINESS_NO_DUPLICATED', status: 409 }),
    )
    await type('2345678901')
    await save()
    await dialogButton('바꾸기').trigger('click')
    await flushPromises()

    expect(saveProfile).toHaveBeenCalledTimes(1)
    expect(vi.mocked(saveProfile).mock.calls[0][0].businessNo).toBe('2345678901')
    expect(wrapper.find('#company-business-no-error').text()).toBe(
      '이미 다른 회사가 등록한 사업자번호입니다',
    )
  })

  it('번호 형식 오류(9자리)면 창 없이 기존 오류 문구가 보인다', async () => {
    await mountForm()
    await type('123456789')
    await save()

    expect(dialogOpen()).toBe(false)
    expect(saveProfile).toHaveBeenCalledTimes(0)
    expect(wrapper.find('#company-business-no-error').exists()).toBe(true)
  })

  it('「바꾸기」로 저장에 성공한 뒤 같은 칸 값으로 다시 저장하면 창이 뜨지 않는다', async () => {
    await mountForm()
    vi.mocked(saveProfile).mockResolvedValue({ ...PROFILE, businessNo: '2345678901' })
    await type('2345678901')
    await save()
    await dialogButton('바꾸기').trigger('click')
    await flushPromises()
    expect(saveProfile).toHaveBeenCalledTimes(1)

    await save()
    expect(dialogOpen()).toBe(false)
    expect(saveProfile).toHaveBeenCalledTimes(2)
  })
})
