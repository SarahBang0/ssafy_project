// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.15(12/08): 회사 프로필이 먼저 보기 화면이 되어, 입력 칸을 보는 테스트는 대표로 로그인해 「프로필 수정하기」를 누른 뒤 확인한다 (openProfileEditor). 기대값과 문구(「~어요」→하십시오체)만 맞췄다.
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getProfile, saveProfile } from '@/api/companies'
import { getRegions } from '@/api/regions'
import { useAuthStore } from '@/stores/auth'
import CompanyProfileView from '@/views/CompanyProfileView.vue'
import { openProfileEditor } from './companyTestHelpers'

vi.mock('@/api/companies')
vi.mock('@/api/regions')

// 저장 (FR-USER-03.13 수용 기준 1~7, 체크리스트 1~9). 10번(버튼 위치·360px)은 사람이 본다.
// 칸은 id로 찾고, 라우터는 push만 감시한다.
const MEMBER = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const REGIONS = [
  { name: '서울특별시', districts: ['강남구', '중랑구'] },
  { name: '경기도', districts: ['성남시', '수원시'] },
]
const PROFILE = {
  id: 10,
  name: '테스트(주)',
  businessNo: '1234567890',
  region: '경기도 수원시',
  industry: '소프트웨어 개발',
  licenses: [],
}
const NAME_ERROR = '회사명은 1~100자로 입력해 주세요'
const BUSINESS_NO_ERROR = '사업자번호는 숫자 10자리로 입력해 주십시오'
const INDUSTRY_ERROR = '업종은 100자까지 입력할 수 있습니다'
const FORBIDDEN = '대표만 수정할 수 있습니다'
const INVALID = '입력한 내용을 다시 확인해 주십시오'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'
const SAVED = '저장했습니다'
const MISSING_NOTE = '저장된 지역(광주광역시)은 지금 쓰는 지역 이름이 아닙니다. 다시 골라 주십시오'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

let router
let push

async function mountWith({ profile = {}, from } = {}) {
  vi.mocked(getProfile).mockResolvedValue({ ...PROFILE, ...profile })
  await router.push(from ? `/company?from=${from}` : '/company')
  const w = mount(CompanyProfileView, {
    attachTo: document.body,
    global: { plugins: [router] },
  })
  await flushPromises()
  await openProfileEditor(w)
  return w
}

const nameInput = (w) => w.find('#company-name')
const businessNoInput = (w) => w.find('#company-business-no')
const industryInput = (w) => w.find('#company-industry')
const provinceInput = (w) => w.find('#company-region-province')
const districtInput = (w) => w.find('#company-region-district')
const saveButton = (w) => w.findAll('button').find((b) => b.text() === '저장')
const formAlert = (w) => w.find('form [role="alert"]')
// 03.15: 「저장했습니다」는 폼 밖 보기 화면 위에 보인다
const status = (w) => w.find('[role="status"]')
const isFocused = (input) => document.activeElement === input.element
const isDisabled = (input) => input.attributes('disabled') !== undefined
const selectOf = (w, id) =>
  w.findAllComponents({ name: 'VSelect' }).find((s) => s.props('id') === id)

async function clickSave(w) {
  await saveButton(w).trigger('click')
  await flushPromises()
}

// FR-REVIEW-04.11: 저장된 번호를 바꾸거나 비우면 확인 창이 먼저 뜬다. 그 창의 「바꾸기」를 누른다 (보내는 값의 기대는 그대로, 예진 12/11 승인)
async function confirmChange() {
  await new DOMWrapper(document.body)
    .findAll('[role="dialog"] button')
    .find((b) => b.text() === '바꾸기')
    .trigger('click')
  await flushPromises()
}

// 선택 칸에서 항목을 고른 것과 같다
async function pick(w, id, value) {
  selectOf(w, id).vm.$emit('update:modelValue', value)
  await flushPromises()
}

// 저장을 한 번 실패시켜 폼 오류를 띄운다
async function showFormError(w) {
  vi.mocked(saveProfile).mockRejectedValueOnce(
    new ApiError({ code: 'INTERNAL_ERROR', status: 500 }),
  )
  await clickSave(w)
  expect(formAlert(w).text()).toBe(TRY_LATER)
}

describe('CompanyProfileView 저장 (FR-USER-03.13)', () => {
  beforeEach(() => {
    vi.mocked(getProfile).mockReset()
    vi.mocked(getRegions).mockReset()
    vi.mocked(saveProfile).mockReset()
    vi.mocked(getRegions).mockResolvedValue(REGIONS)
    vi.mocked(saveProfile).mockResolvedValue(PROFILE)
    useAuthStore().setMember(MEMBER)
    router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/company', component: { render: () => null } },
        { path: '/company/conditions', component: { render: () => null } },
      ],
    })
    push = vi.spyOn(router, 'push')
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  describe('[1] 저장 전 검사', () => {
    it('회사명이 비면 요청 없이 칸 아래 문구와 aria 연결, 포커스가 보인다', async () => {
      const w = await mountWith()
      await nameInput(w).setValue('   ')

      await clickSave(w)

      expect(saveProfile).not.toHaveBeenCalled()
      const message = w.find('#company-name-error')
      expect(message.text()).toBe(NAME_ERROR)
      expect(nameInput(w).attributes('aria-invalid')).toBe('true')
      expect(nameInput(w).attributes('aria-describedby')).toBe('company-name-error')
      expect(isFocused(nameInput(w))).toBe(true)
      w.unmount()
    })

    it.each([
      ['이모지 100개는 통과한다', 100, true],
      ['이모지 101개는 막힌다', 101, false],
    ])('회사명 %s', async (_label, count, passes) => {
      const w = await mountWith()
      await nameInput(w).setValue('\u{1F600}'.repeat(count))

      await clickSave(w)

      expect(vi.mocked(saveProfile).mock.calls.length).toBe(passes ? 1 : 0)
      expect(w.find('#company-name-error').exists()).toBe(!passes)
      w.unmount()
    })

    it.each([
      ['사업자번호 9자리', businessNoInput, '123456789', 'company-business-no', BUSINESS_NO_ERROR],
      ['업종 101자', industryInput, 'a'.repeat(101), 'company-industry', INDUSTRY_ERROR],
    ])('%s이면 그 칸 아래 문구와 포커스가 보인다', async (_label, input, value, id, message) => {
      const w = await mountWith()
      await input(w).setValue(value)

      await clickSave(w)

      expect(saveProfile).not.toHaveBeenCalled()
      expect(w.find(`#${id}-error`).text()).toBe(message)
      expect(input(w).attributes('aria-invalid')).toBe('true')
      expect(input(w).attributes('aria-describedby')).toBe(`${id}-error`)
      expect(isFocused(input(w))).toBe(true)
      w.unmount()
    })

    it('틀린 칸이 여럿이면 모두 문구가 보이고 첫 틀린 칸(회사명 → 사업자번호 → 업종)에 포커스한다', async () => {
      const w = await mountWith()
      await businessNoInput(w).setValue('12')
      await industryInput(w).setValue('a'.repeat(101))

      await clickSave(w)

      expect(w.find('#company-business-no-error').exists()).toBe(true)
      expect(w.find('#company-industry-error').exists()).toBe(true)
      expect(w.find('#company-name-error').exists()).toBe(false)
      expect(isFocused(businessNoInput(w))).toBe(true)
      w.unmount()
    })
  })

  describe('[2] 보내는 값', () => {
    // FR-REVIEW-04.11 확인 창(v-dialog)이 열릴 때 jsdom에 없는 것을 채운다
    beforeEach(() => {
      vi.stubGlobal('visualViewport', {
        width: window.innerWidth,
        height: window.innerHeight,
        offsetLeft: 0,
        offsetTop: 0,
        scale: 1,
        addEventListener() {},
        removeEventListener() {},
      })
    })
    afterEach(() => {
      vi.unstubAllGlobals()
    })

    it('trim한 회사명·숫자만 사업자번호·합친 지역·정리한 업종으로 한 번 부른다', async () => {
      const w = await mountWith()
      await nameInput(w).setValue('  새 회사  ')
      await businessNoInput(w).setValue('987-65-43210')
      await industryInput(w).setValue('  제조업  ')
      await pick(w, 'company-region-province', '서울특별시')
      await pick(w, 'company-region-district', '강남구')

      await clickSave(w)
      await confirmChange()

      expect(saveProfile).toHaveBeenCalledTimes(1)
      expect(saveProfile).toHaveBeenCalledWith({
        name: '새 회사',
        businessNo: '9876543210',
        region: '서울특별시 강남구',
        industry: '제조업',
        licenses: [],
        scale: null,
        directProduction: null,
        directProductionItems: null,
      })
      w.unmount()
    })

    it('사업자번호·업종을 비우고 시·도를 「선택 안 함」으로 하면 null을 보낸다', async () => {
      const w = await mountWith()
      await businessNoInput(w).setValue('')
      await industryInput(w).setValue('')
      await pick(w, 'company-region-province', null)

      await clickSave(w)
      await confirmChange()

      expect(saveProfile).toHaveBeenCalledWith({
        name: '테스트(주)',
        businessNo: null,
        region: null,
        industry: null,
        licenses: [],
        scale: null,
        directProduction: null,
        directProductionItems: null,
      })
      w.unmount()
    })
  })

  describe('[3] 요청 중', () => {
    it('버튼 로딩·칸 읽기 전용·지역 칸 막힘이고 연타해도 요청은 한 번이다', async () => {
      const pending = deferred()
      vi.mocked(saveProfile).mockReturnValue(pending.promise)
      const w = await mountWith()

      await saveButton(w).trigger('click')
      await saveButton(w).trigger('click')
      await flushPromises()

      expect(saveProfile).toHaveBeenCalledTimes(1)
      expect(saveButton(w).classes()).toContain('v-btn--loading')
      expect(nameInput(w).attributes('readonly')).toBeDefined()
      expect(businessNoInput(w).attributes('readonly')).toBeDefined()
      expect(industryInput(w).attributes('readonly')).toBeDefined()
      expect(isDisabled(provinceInput(w))).toBe(true)
      expect(isDisabled(districtInput(w))).toBe(true)

      pending.resolve(PROFILE)
      await flushPromises()
      // 03.15: 저장하면 보기로 돌아가므로 다시 「프로필 수정하기」를 눌러 칸을 본다
      await openProfileEditor(w)
      expect(saveButton(w).classes()).not.toContain('v-btn--loading')
      expect(isDisabled(provinceInput(w))).toBe(false)
      w.unmount()
    })
  })

  describe('[4] 성공', () => {
    it('응답 값으로 칸을 다시 채우고 헤더 회사명을 응답 name으로 바꾸고 35번 안내를 지운다', async () => {
      const w = await mountWith({ profile: { region: '광주광역시' } })
      expect(w.text()).toContain(MISSING_NOTE)
      vi.mocked(saveProfile).mockResolvedValue({
        ...PROFILE,
        name: '새 이름(주)',
        businessNo: '9876543210',
        region: '서울특별시 중랑구',
        industry: '제조업',
      })

      await clickSave(w)
      expect(w.find('h2').text()).toBe('새 이름(주)')
      // 03.15: 저장하면 보기로 돌아가므로 다시 「프로필 수정하기」를 눌러 칸을 본다
      await openProfileEditor(w)

      expect(nameInput(w).element.value).toBe('새 이름(주)')
      expect(businessNoInput(w).element.value).toBe('987-65-43210')
      expect(industryInput(w).element.value).toBe('제조업')
      expect(provinceInput(w).element.value).toBe('서울특별시')
      expect(districtInput(w).element.value).toBe('중랑구')
      expect(w.text()).not.toContain(MISSING_NOTE)
      const auth = useAuthStore()
      expect(auth.member).toEqual({ ...MEMBER, companyName: '새 이름(주)' })
      w.unmount()
    })
  })

  describe('[5] 이동', () => {
    it('from=signup이면 성공 뒤 /company/conditions로 간다', async () => {
      const w = await mountWith({ from: 'signup' })
      push.mockClear()

      await clickSave(w)

      expect(push).toHaveBeenCalledTimes(1)
      expect(push).toHaveBeenCalledWith('/company/conditions')
      expect(status(w).exists()).toBe(false)
      w.unmount()
    })

    // 03.15 2번: from이 없으면 보기로 돌아가 「저장했습니다」를 보이고, 다시 입력 화면을 열면 사라진다
    it('from이 없으면 이동하지 않고 보기로 돌아가 「저장했습니다」가 보이며, 다시 입력 화면을 열면 사라진다', async () => {
      const w = await mountWith()
      push.mockClear()

      await clickSave(w)

      expect(push).not.toHaveBeenCalled()
      expect(status(w).text()).toBe(SAVED)
      expect(w.find('form').exists()).toBe(false)
      expect(w.find('h1').text()).toBe('회사 프로필')

      await openProfileEditor(w)
      expect(status(w).exists()).toBe(false)
      w.unmount()
    })

    it('from이 signup이 아닌 값이면 없는 것과 같다', async () => {
      const w = await mountWith({ from: 'other' })
      push.mockClear()

      await clickSave(w)

      expect(push).not.toHaveBeenCalled()
      expect(status(w).text()).toBe(SAVED)
      w.unmount()
    })
  })

  describe('[6] 실패', () => {
    it.each([
      ['400 INVALID_INPUT', { code: 'INVALID_INPUT', status: 400, message: '서버 문구' }, INVALID],
      ['403 FORBIDDEN', { code: 'FORBIDDEN', status: 403 }, FORBIDDEN],
      ['500', { code: 'INTERNAL_ERROR', status: 500 }, TRY_LATER],
      ['NETWORK_ERROR', { code: 'NETWORK_ERROR' }, TRY_LATER],
      ['UNKNOWN_ERROR', { code: 'UNKNOWN_ERROR' }, TRY_LATER],
    ])('%s이면 폼 오류 문구가 보이고 입력은 그대로다', async (_label, init, message) => {
      vi.mocked(saveProfile).mockRejectedValue(new ApiError(init))
      const w = await mountWith({ from: 'signup' })
      push.mockClear()
      await nameInput(w).setValue('고친 이름')

      await clickSave(w)

      expect(formAlert(w).text()).toBe(message)
      expect(nameInput(w).element.value).toBe('고친 이름')
      expect(status(w).exists()).toBe(false)
      expect(push).not.toHaveBeenCalled()
      w.unmount()
    })
  })

  describe('[6] 401', () => {
    it('401이고 로그인 상태가 비면(인터셉터가 로그아웃함) 폼 오류 문구를 띄우지 않는다', async () => {
      vi.mocked(saveProfile).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
      const w = await mountWith()
      expect(useAuthStore().isLoggedIn).toBe(false)

      await clickSave(w)

      expect(saveProfile).toHaveBeenCalledTimes(1)
      expect(formAlert(w).exists()).toBe(false)
      expect(isDisabled(provinceInput(w))).toBe(false)
      w.unmount()
    })

    it('401인데 로그인 상태가 그대로면 일반 실패 문구를 보인다', async () => {
      useAuthStore().setLogin({ accessToken: 'token', member: MEMBER })
      vi.mocked(saveProfile).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
      const w = await mountWith()

      await clickSave(w)

      expect(formAlert(w).text()).toBe(TRY_LATER)
      w.unmount()
    })
  })

  describe('[7] 오류 지우기', () => {
    it('칸을 고치면 그 칸 문구와 폼 오류가 지워진다', async () => {
      const w = await mountWith()
      await businessNoInput(w).setValue('12')
      await clickSave(w)
      expect(w.find('#company-business-no-error').exists()).toBe(true)

      await businessNoInput(w).setValue('1234567890')

      expect(w.find('#company-business-no-error').exists()).toBe(false)
      expect(businessNoInput(w).attributes('aria-invalid')).toBe('false')
      await showFormError(w)

      await industryInput(w).setValue('제조업')

      expect(formAlert(w).exists()).toBe(false)
      w.unmount()
    })

    it('시·도를 고르면 폼 오류가 지워진다', async () => {
      const w = await mountWith()
      await showFormError(w)

      await pick(w, 'company-region-province', '서울특별시')

      expect(formAlert(w).exists()).toBe(false)
      w.unmount()
    })

    it('시·군·구만 바꿔도 폼 오류가 지워진다', async () => {
      const w = await mountWith()
      await showFormError(w)

      await pick(w, 'company-region-district', '성남시')

      expect(formAlert(w).exists()).toBe(false)
      w.unmount()
    })

    // 03.15: 저장 뒤 보기로 돌아가므로, 다시 연 입력 화면에서 시·군·구를 바꿔도 「저장했습니다」가 없다
    it('저장 뒤 다시 연 입력 화면에서 시·군·구만 바꿔도 「저장했습니다」가 없다', async () => {
      const w = await mountWith()
      await clickSave(w)
      expect(status(w).text()).toBe(SAVED)
      await openProfileEditor(w)

      await pick(w, 'company-region-district', '성남시')

      expect(status(w).exists()).toBe(false)
      w.unmount()
    })

    it('다시 저장하면 폼 오류가 지워진다', async () => {
      const pending = deferred()
      const w = await mountWith()
      await showFormError(w)
      vi.mocked(saveProfile).mockReturnValue(pending.promise)

      await saveButton(w).trigger('click')
      await flushPromises()

      expect(formAlert(w).exists()).toBe(false)
      pending.resolve(PROFILE)
      await flushPromises()
      w.unmount()
    })
  })

  describe('[8] Enter·제출', () => {
    it('회사명 칸 Enter와 폼 submit으로는 저장하지 않는다', async () => {
      const w = await mountWith()

      nameInput(w).element.dispatchEvent(
        new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true }),
      )
      await w.find('form').trigger('submit')
      await flushPromises()

      expect(saveProfile).not.toHaveBeenCalled()
      w.unmount()
    })
  })

  describe('[4] 지역 목록이 늦게 올 때의 성공', () => {
    it.each([
      ['응답 지역이 목록에 있음', '부산광역시 북구', ['부산광역시', '북구'], false],
      ['응답 지역이 null', null, ['선택 안 함', '선택 안 함'], false],
      ['응답 지역이 목록에 없음', '광주광역시', ['선택 안 함', '선택 안 함'], true],
    ])(
      '목록 실패 중 저장에 성공한 뒤 「다시 시도」로 목록을 받으면 응답 region으로 채운다 (%s)',
      async (_label, region, expected, noteShown) => {
        vi.mocked(getRegions)
          .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
          .mockResolvedValue([...REGIONS, { name: '부산광역시', districts: ['북구'] }])
        const w = await mountWith()
        vi.mocked(saveProfile).mockResolvedValue({ ...PROFILE, region })
        await clickSave(w)
        // 03.15: 저장하면 보기로 돌아가므로 다시 「프로필 수정하기」를 눌러 칸을 본다
        await openProfileEditor(w)

        await w
          .findAll('button')
          .find((b) => b.text() === '다시 시도')
          .trigger('click')
        await flushPromises()

        expect([provinceInput(w).element.value, districtInput(w).element.value]).toEqual(expected)
        expect(w.text().includes(`저장된 지역(${region})은 지금 쓰는 지역 이름이 아닙니다`)).toBe(
          noteShown,
        )
        w.unmount()
      },
    )
  })

  describe('[11] 저장된 지역 안내', () => {
    const savedRegionNote = (w) => w.findAll('p').find((p) => p.text().startsWith('저장된 지역:'))
    const listFails = () =>
      vi.mocked(getRegions).mockRejectedValue(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))

    it.each([
      ['값이 있으면 보인다', '경기도 수원시', '저장된 지역: 경기도 수원시'],
      ['값이 null이면 없다', null, undefined],
    ])('지역 목록을 못 불러왔고 %s', async (_label, region, expected) => {
      listFails()
      const w = await mountWith({ profile: { region } })

      expect(savedRegionNote(w)?.text()).toBe(expected)
      w.unmount()
    })

    it('목록을 불러오는 중에는 보이지 않는다', async () => {
      vi.mocked(getRegions).mockReturnValue(deferred().promise)
      const w = await mountWith()

      expect(savedRegionNote(w)).toBeUndefined()
      w.unmount()
    })

    it('「다시 시도」로 목록을 받아 두 칸을 채우면 사라진다', async () => {
      vi.mocked(getRegions).mockRejectedValueOnce(
        new ApiError({ code: 'INTERNAL_ERROR', status: 500 }),
      )
      const w = await mountWith()
      expect(savedRegionNote(w)).toBeDefined()

      await w
        .findAll('button')
        .find((b) => b.text() === '다시 시도')
        .trigger('click')
      await flushPromises()

      expect(savedRegionNote(w)).toBeUndefined()
      w.unmount()
    })

    it('목록 실패 중 저장에 성공하면 응답 region으로 바뀐다', async () => {
      listFails()
      const w = await mountWith()
      vi.mocked(saveProfile).mockResolvedValue({ ...PROFILE, region: '부산광역시 북구' })

      await clickSave(w)
      // 03.15: 저장하면 보기로 돌아가므로 다시 「프로필 수정하기」를 눌러 칸을 본다
      await openProfileEditor(w)

      expect(savedRegionNote(w).text()).toBe('저장된 지역: 부산광역시 북구')
      w.unmount()
    })
  })

  describe('[9] 지역 원래 값', () => {
    it('지역 목록을 부르는 중에 저장하면 불러온 region 그대로 보낸다', async () => {
      vi.mocked(getRegions).mockReturnValue(deferred().promise)
      const w = await mountWith()

      await clickSave(w)

      expect(saveProfile).toHaveBeenCalledWith(expect.objectContaining({ region: '경기도 수원시' }))
      w.unmount()
    })

    it.each([
      ['목록에 있는 지역', '경기도 수원시'],
      ['목록에 없는 옛 지역', '광주광역시'],
    ])('지역 목록을 못 불러온 채 저장하면 %s도 그대로 보낸다', async (_label, region) => {
      vi.mocked(getRegions).mockRejectedValue(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
      const w = await mountWith({ profile: { region } })

      await clickSave(w)

      expect(saveProfile).toHaveBeenCalledWith(expect.objectContaining({ region }))
      w.unmount()
    })

    it('목록이 있고 35번 안내가 뜬 채 고르지 않고 저장하면 region은 null이다', async () => {
      const w = await mountWith({ profile: { region: '광주광역시' } })
      expect(w.text()).toContain(MISSING_NOTE)

      await clickSave(w)

      expect(saveProfile).toHaveBeenCalledWith(expect.objectContaining({ region: null }))
      w.unmount()
    })
  })
})
