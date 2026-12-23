// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.15(12/08): 회사 프로필이 먼저 보기 화면이 되어, 입력 칸을 보는 테스트는 대표로 로그인해 「프로필 수정하기」를 누른 뒤 확인한다 (openProfileEditor). 기대값과 문구(「~어요」→하십시오체)만 맞췄다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getProfile, saveProfile } from '@/api/companies'
import { searchLicenses } from '@/api/licenses'
import { getRegions } from '@/api/regions'
import licenseSource from '@/components/company/LicenseField.vue?raw'
import { useAuthStore } from '@/stores/auth'
import CompanyProfileView from '@/views/CompanyProfileView.vue'
import { openProfileEditor } from './companyTestHelpers'

vi.mock('@/api/companies')
vi.mock('@/api/regions')
vi.mock('@/api/licenses')

// 보유 면허 칩 (FR-USER-03.14 수용 기준 1~4, 체크리스트 1~10). 11번(360px 줄바꿈)은 사람이 본다.
// 디바운스는 가짜 타이머로 본다. 칸은 id로 찾고, 목록(v-menu)은 body의 role="option"으로 찾는다.
const MEMBER = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const SOFTWARE = { code: '1468', name: '소프트웨어사업자(컴퓨터관련서비스사업)' }
const TELECOM = { code: '0036', name: '정보통신공사업' }
const PROFILE = {
  id: 10,
  name: '테스트(주)',
  businessNo: '1234567890',
  region: null,
  industry: '소프트웨어 개발',
  licenses: [SOFTWARE, TELECOM],
}
const FOUND_A = { code: '4473', name: '상인회' }
const FOUND_B = { code: '4474', name: '상인회' }
const NO_RESULT = '찾는 면허가 없습니다'
const MORE_RESULTS = '20개까지 보입니다. 더 자세히 입력해 주십시오'
const SEARCH_FAILED = '면허를 찾지 못했습니다. 잠시 후 다시 시도해 주십시오'
const LIMIT_NOTE = '보유 면허는 20개까지 넣을 수 있습니다'
const INVALID = '입력한 내용을 다시 확인해 주십시오'

// jsdom에는 visualViewport가 없다. v-menu가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다 (SearchFilterPanel 테스트와 같다).
vi.stubGlobal('visualViewport', {
  width: window.innerWidth,
  height: window.innerHeight,
  offsetLeft: 0,
  offsetTop: 0,
  scale: 1,
  addEventListener() {},
  removeEventListener() {},
})

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

// 코드가 겹치지 않는 면허 n개
const manyLicenses = (count, prefix = '9') =>
  Array.from({ length: count }, (_, i) => ({
    code: `${prefix}${String(i).padStart(3, '0')}`,
    name: `면허 ${prefix}${i}`,
  }))

let router
let wrappers = []

async function mountWith({ licenses = PROFILE.licenses } = {}) {
  vi.mocked(getProfile).mockResolvedValue({ ...PROFILE, licenses })
  await router.push('/company')
  const w = mount(CompanyProfileView, { attachTo: document.body, global: { plugins: [router] } })
  wrappers.push(w)
  await flushPromises()
  await openProfileEditor(w)
  return w
}

const licenseInput = (w) => w.find('#company-licenses')
const chipTexts = (w) => w.findAll('.v-chip').map((chip) => chip.text())
const closeButton = (w, name) => w.find(`button[aria-label="${name} 빼기"]`)
const saveButton = (w) => w.findAll('button').find((b) => b.text() === '저장')
const formAlert = (w) => w.find('form [role="alert"]')
const options = () => [...document.body.querySelectorAll('[role="option"]')]
const optionTitle = (option) => option.querySelector('.v-list-item-title').textContent
// 줄 오른쪽 글자: 「추가됨」(있으면)과 코드
const optionNote = (option) =>
  [...option.querySelectorAll('.v-list-item__append span')].map((span) => span.textContent)
const bodyText = () => document.body.textContent
const isDisabled = (input) => input.attributes('disabled') !== undefined

// 한 번 걸러 보낸 뒤(300ms)까지 시간을 보낸다
async function elapse(ms = 300) {
  await vi.advanceTimersByTimeAsync(ms)
  await flushPromises()
}

// 검색 칸에 글자를 넣고 디바운스가 지나 목록이 뜰 때까지 간다
async function search(w, text, found) {
  vi.mocked(searchLicenses).mockResolvedValue(found)
  await licenseInput(w).trigger('focus')
  await licenseInput(w).setValue(text)
  await elapse()
}

async function clickSave(w) {
  await saveButton(w).trigger('click')
  await flushPromises()
}

function press(target, key, init = {}) {
  const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...init })
  target.dispatchEvent(event)
  return event
}

describe('CompanyProfileView 보유 면허 (FR-USER-03.14)', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.mocked(getProfile).mockReset()
    vi.mocked(getRegions).mockReset()
    vi.mocked(saveProfile).mockReset()
    vi.mocked(searchLicenses).mockReset()
    vi.mocked(getRegions).mockResolvedValue([])
    vi.mocked(saveProfile).mockResolvedValue(PROFILE)
    vi.mocked(searchLicenses).mockResolvedValue([])
    useAuthStore().setMember(MEMBER)
    router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/company', component: { render: () => null } }],
    })
  })

  afterEach(() => {
    wrappers.forEach((w) => w.unmount())
    wrappers = []
    vi.useRealTimers()
    vi.restoreAllMocks()
  })

  describe('[1] 불러온 칩', () => {
    it('불러온 licenses가 저장 순서대로 이름 칩으로 보인다', async () => {
      const w = await mountWith()

      expect(chipTexts(w)).toEqual([SOFTWARE.name, TELECOM.name])
    })

    it('licenses가 []면 칩이 없다', async () => {
      const w = await mountWith({ licenses: [] })

      expect(chipTexts(w)).toEqual([])
    })

    it('×를 누르면 그 칩만 빠지고 저장 전까지 서버에는 아무것도 가지 않는다', async () => {
      const w = await mountWith()

      await closeButton(w, SOFTWARE.name).trigger('click')

      expect(chipTexts(w)).toEqual([TELECOM.name])
      expect(saveProfile).not.toHaveBeenCalled()
    })
  })

  describe('FR-MYPAGE-01.34 칩 자리와 색', () => {
    it('검색 칸 → 칩 → 「20개까지」 안내 순서이고, 칩은 flat에 관심 키워드 칩 색이다', async () => {
      const w = await mountWith({ licenses: manyLicenses(20) })

      const input = licenseInput(w).element
      const note = w.findAll('p').find((p) => p.text() === LIMIT_NOTE).element
      const chip = w.find('.v-chip')
      const follows = Node.DOCUMENT_POSITION_FOLLOWING
      expect(input.compareDocumentPosition(chip.element) & follows).toBeTruthy()
      expect(chip.element.compareDocumentPosition(note) & follows).toBeTruthy()
      expect(chip.classes()).toEqual(
        expect.arrayContaining(['license-field__chip', 'v-chip--variant-flat']),
      )
      expect(licenseSource).toMatch(
        /\.license-field__chip \{[^}]*background: var\(--teal-50\);\s*color: var\(--accent-deep\);/,
      )
    })
  })

  describe('[2] 검색', () => {
    it('앞뒤 공백을 뺀 값을 299ms까지는 보내지 않고 300ms에 searchLicenses를 한 번 부른다', async () => {
      const w = await mountWith()
      await licenseInput(w).setValue('  정보 통신  ')

      await elapse(299)
      expect(searchLicenses).not.toHaveBeenCalled()
      await elapse(1)

      expect(searchLicenses).toHaveBeenCalledTimes(1)
      expect(searchLicenses).toHaveBeenCalledWith('정보 통신')
    })

    it('글자를 계속 넣으면 기다림이 다시 시작되고 마지막 값으로 한 번만 부른다', async () => {
      const w = await mountWith()
      await licenseInput(w).setValue('정')
      await elapse(200)
      await licenseInput(w).setValue('정보')
      await elapse(200)
      expect(searchLicenses).not.toHaveBeenCalled()

      await elapse(100)

      expect(searchLicenses).toHaveBeenCalledTimes(1)
      expect(searchLicenses).toHaveBeenCalledWith('정보')
    })

    it('한 글자도 찾는다 (최소 글자 수가 없다)', async () => {
      const w = await mountWith()

      await search(w, '정', [TELECOM])

      expect(searchLicenses).toHaveBeenCalledWith('정')
    })

    it('비거나 공백뿐이면 요청 없이 열려 있던 목록이 닫히고 기다리던 검색도 취소된다', async () => {
      const w = await mountWith()
      await search(w, '정보', [TELECOM])
      expect(options()).toHaveLength(1)
      searchLicenses.mockClear()

      await licenseInput(w).setValue('정보통신')
      await licenseInput(w).setValue('   ')
      await elapse(1000)

      expect(searchLicenses).not.toHaveBeenCalled()
      expect(options()).toHaveLength(0)
    })

    it('응답이 겹치면 마지막 검색어의 응답만 쓴다 (늦게 온 이전 응답은 버린다)', async () => {
      const first = deferred()
      const second = deferred()
      vi.mocked(searchLicenses)
        .mockReturnValueOnce(first.promise)
        .mockReturnValueOnce(second.promise)
      const w = await mountWith()
      await licenseInput(w).trigger('focus')
      await licenseInput(w).setValue('정보')
      await elapse()
      await licenseInput(w).setValue('상인')
      await elapse()

      second.resolve([FOUND_A])
      await flushPromises()
      first.resolve([TELECOM])
      await flushPromises()

      expect(options().map(optionTitle)).toEqual(['상인회'])
    })

    it('한글 조합 중에 오는 입력도 검색어로 따른다', async () => {
      const w = await mountWith()
      await licenseInput(w).trigger('focus')
      await licenseInput(w).trigger('compositionstart')
      vi.mocked(searchLicenses).mockResolvedValue([TELECOM])

      await licenseInput(w).setValue('정보통')
      await elapse()

      expect(searchLicenses).toHaveBeenCalledWith('정보통')
      await licenseInput(w).trigger('compositionend')
      expect(searchLicenses).toHaveBeenCalledTimes(1)
    })
  })

  describe('[3] 결과 목록', () => {
    it('줄마다 면허 이름과 코드가 보이고 이름이 같은 면허도 코드로 구분된다', async () => {
      const w = await mountWith({ licenses: [] })

      await search(w, '상인', [FOUND_A, FOUND_B])

      expect(options().map(optionTitle)).toEqual(['상인회', '상인회'])
      expect(options().map(optionNote)).toEqual([['4473'], ['4474']])
    })

    it('고르면 칩이 끝에 더해지고 검색 칸은 비워지며 목록이 닫힌다', async () => {
      const w = await mountWith()
      await search(w, '상인', [FOUND_A, FOUND_B])

      options()[1].click()
      await flushPromises()

      expect(chipTexts(w)).toEqual([SOFTWARE.name, TELECOM.name, '상인회'])
      expect(licenseInput(w).element.value).toBe('')
      expect(options()).toHaveLength(0)
      expect(saveProfile).not.toHaveBeenCalled()
    })

    it('이미 칩에 있는 코드는 「추가됨」으로 막혀 다시 더하지 못하고, 이름이 같은 다른 코드는 더할 수 있다', async () => {
      const w = await mountWith({ licenses: [FOUND_A] })
      await search(w, '상인', [FOUND_A, FOUND_B])
      const [added, other] = options()
      expect(added.textContent).toContain('추가됨')
      expect(added.getAttribute('aria-disabled')).toBe('true')
      expect(other.textContent).not.toContain('추가됨')

      added.click()
      await flushPromises()
      expect(chipTexts(w)).toEqual(['상인회'])

      other.click()
      await flushPromises()
      expect(chipTexts(w)).toEqual(['상인회', '상인회'])
    })

    it('키보드: Enter는 아직 없는 첫 면허를 고르고, ↓로 목록에 들어가 Enter로 고를 수 있다', async () => {
      const w = await mountWith({ licenses: [FOUND_A] })
      await search(w, '상인', [FOUND_A, FOUND_B, TELECOM])

      press(licenseInput(w).element, 'Enter')
      await flushPromises()
      expect(chipTexts(w)).toEqual(['상인회', '상인회'])

      await search(w, '정보', [TELECOM, SOFTWARE])
      // jsdom은 화면 배치가 없어 모든 요소가 안 보이는 것으로 계산돼 포커스가 옮겨지지 않는다
      vi.spyOn(Element.prototype, 'getClientRects').mockReturnValue([{}])
      press(licenseInput(w).element, 'ArrowDown')
      await flushPromises()
      expect(document.activeElement?.getAttribute('role')).toBe('option')
      press(document.activeElement, 'Enter')
      await flushPromises()
      expect(chipTexts(w)).toEqual(['상인회', '상인회', TELECOM.name])
    })

    it('↓로 목록에 들어가 Enter로 고르면 포커스가 검색 칸으로 돌아와 이어서 찾을 수 있다', async () => {
      const w = await mountWith({ licenses: [] })
      await search(w, '정보', [TELECOM, SOFTWARE])
      vi.spyOn(Element.prototype, 'getClientRects').mockReturnValue([{}])
      press(licenseInput(w).element, 'ArrowDown')
      await flushPromises()
      expect(document.activeElement?.getAttribute('role')).toBe('option')

      press(document.activeElement, 'Enter')
      await flushPromises()

      expect(chipTexts(w)).toEqual([TELECOM.name])
      expect(document.activeElement).toBe(licenseInput(w).element)
    })

    it('Enter는 한글 조합을 확정하는 중이거나 응답을 기다리는 중이면 고르지 않고, Tab도 고르지 않는다', async () => {
      const w = await mountWith({ licenses: [] })
      await search(w, '상인', [FOUND_A, FOUND_B])

      press(licenseInput(w).element, 'Enter', { isComposing: true })
      press(licenseInput(w).element, 'Tab')
      await licenseInput(w).setValue('상인회')
      press(licenseInput(w).element, 'Enter')
      await flushPromises()

      expect(chipTexts(w)).toEqual([])
    })
  })

  describe('[4] 0건·20건', () => {
    it('0건이면 목록에 「찾는 면허가 없습니다」가 보이고, 검색 전에는 보이지 않는다', async () => {
      const w = await mountWith()
      expect(bodyText()).not.toContain(NO_RESULT)

      await search(w, '없는면허', [])

      expect(bodyText()).toContain(NO_RESULT)
    })

    it.each([
      [1, false],
      [19, false],
      [20, true],
    ])('%i건이면 「20개까지 보입니다…」 안내가 %s', async (count, shown) => {
      const w = await mountWith({ licenses: [] })

      await search(w, '면허', manyLicenses(count))

      expect(options()).toHaveLength(count)
      expect(bodyText().includes(MORE_RESULTS)).toBe(shown)
      expect(bodyText()).not.toContain(NO_RESULT)
    })
  })

  describe('[5] 검색 실패', () => {
    it.each([
      ['5xx', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
      ['네트워크', new ApiError({ code: 'NETWORK_ERROR' })],
      ['UNKNOWN_ERROR', new ApiError({ code: 'UNKNOWN_ERROR', status: 200 })],
    ])(
      '%s 실패면 칸 아래 문구가 칸과 연결돼 보이고, 다시 입력하면 지우고 다시 찾는다',
      async (_label, error) => {
        const w = await mountWith()
        vi.mocked(searchLicenses).mockRejectedValueOnce(error)
        await licenseInput(w).trigger('focus')
        await licenseInput(w).setValue('정보')
        await elapse()

        const message = w.find('#company-licenses-error')
        expect(message.text()).toBe(SEARCH_FAILED)
        expect(licenseInput(w).attributes('aria-describedby')).toBe('company-licenses-error')
        expect(options()).toHaveLength(0)

        vi.mocked(searchLicenses).mockResolvedValue([TELECOM])
        await licenseInput(w).setValue('정보통')
        expect(w.find('#company-licenses-error').exists()).toBe(false)
        await elapse()

        expect(searchLicenses).toHaveBeenCalledTimes(2)
        expect(options()).toHaveLength(1)
      },
    )

    it('401이고 로그인 상태가 비면(인터셉터가 로그아웃함) 문구를 띄우지 않는다', async () => {
      const w = await mountWith()
      expect(useAuthStore().isLoggedIn).toBe(false)
      vi.mocked(searchLicenses).mockRejectedValue(
        new ApiError({ code: 'UNAUTHORIZED', status: 401 }),
      )
      await licenseInput(w).setValue('정보')
      await elapse()

      expect(searchLicenses).toHaveBeenCalledTimes(1)
      expect(w.find('#company-licenses-error').exists()).toBe(false)
    })
  })

  describe('[6] 20개 제한', () => {
    it('칩이 20개면 검색 칸이 막히고 문구가 칸과 연결돼 보이며, 하나 빼면 다시 열린다', async () => {
      const w = await mountWith({ licenses: manyLicenses(20) })

      expect(isDisabled(licenseInput(w))).toBe(true)
      expect(w.find('#company-licenses-limit').text()).toBe(LIMIT_NOTE)
      expect(licenseInput(w).attributes('aria-describedby')).toBe('company-licenses-limit')

      await closeButton(w, '면허 90').trigger('click')

      expect(chipTexts(w)).toHaveLength(19)
      expect(isDisabled(licenseInput(w))).toBe(false)
      expect(w.find('#company-licenses-limit').exists()).toBe(false)
    })

    it('19개에서 하나 더하면 20개가 되어 막힌다', async () => {
      const w = await mountWith({ licenses: manyLicenses(19) })
      expect(isDisabled(licenseInput(w))).toBe(false)
      await search(w, '정보', [TELECOM])

      options()[0].click()
      await flushPromises()

      expect(chipTexts(w)).toHaveLength(20)
      expect(isDisabled(licenseInput(w))).toBe(true)
      expect(w.find('#company-licenses-limit').exists()).toBe(true)
    })

    it('19개에서 ↓·Enter로 20번째를 고르면 칸이 막히고, 막힌 칸으로 포커스를 옮기지 않는다', async () => {
      const w = await mountWith({ licenses: manyLicenses(19) })
      await search(w, '정보', [TELECOM])
      vi.spyOn(Element.prototype, 'getClientRects').mockReturnValue([{}])
      press(licenseInput(w).element, 'ArrowDown')
      await flushPromises()

      press(document.activeElement, 'Enter')
      await flushPromises()

      expect(chipTexts(w)).toHaveLength(20)
      expect(isDisabled(licenseInput(w))).toBe(true)
      expect(document.activeElement).not.toBe(licenseInput(w).element)
    })
  })

  describe('[7] 저장 본문', () => {
    it('불러온 면허와 새로 고른 면허를 칩 순서대로 코드만 보낸다', async () => {
      const w = await mountWith()
      await search(w, '상인', [FOUND_A])
      options()[0].click()
      await flushPromises()

      await clickSave(w)

      expect(saveProfile).toHaveBeenCalledTimes(1)
      expect(saveProfile).toHaveBeenCalledWith(
        expect.objectContaining({
          licenses: [{ code: '1468' }, { code: '0036' }, { code: '4473' }],
        }),
      )
    })

    it('뺀 칩은 보내지 않고, 칩이 0개면 licenses는 []다', async () => {
      // 저장 응답이 보낸 면허를 그대로 돌려준 것처럼 칩을 다시 채운다
      vi.mocked(saveProfile).mockImplementation(async ({ licenses }) => ({
        ...PROFILE,
        licenses: PROFILE.licenses.filter(({ code }) => licenses.some((one) => one.code === code)),
      }))
      const w = await mountWith()
      await closeButton(w, SOFTWARE.name).trigger('click')
      await clickSave(w)
      expect(saveProfile).toHaveBeenLastCalledWith(
        expect.objectContaining({ licenses: [{ code: '0036' }] }),
      )
      // 03.15: 저장하면 보기로 돌아가므로 다시 「프로필 수정하기」를 눌러 칸을 본다
      await openProfileEditor(w)
      expect(chipTexts(w)).toEqual([TELECOM.name])

      await closeButton(w, TELECOM.name).trigger('click')
      await clickSave(w)

      expect(saveProfile).toHaveBeenLastCalledWith(expect.objectContaining({ licenses: [] }))
    })

    // 03.15 2번: 저장하면 보기로 돌아가 「저장했습니다」를 보이고, 다시 입력 화면을 열면 사라진다 (옛 「칩을 고치면 사라진다」 대신)
    it('저장하면 보기에 「저장했습니다」가 보이고, 다시 입력 화면을 열면 사라진다', async () => {
      const w = await mountWith()
      await clickSave(w)
      expect(w.find('form').exists()).toBe(false)
      expect(w.find('[role="status"]').text()).toBe('저장했습니다')

      await openProfileEditor(w)

      expect(w.find('[role="status"]').exists()).toBe(false)
    })
  })

  describe('[8] 저장 결과', () => {
    it('성공하면 응답 licenses로 칩을 다시 채운다 (이름은 응답 값)', async () => {
      const w = await mountWith()
      vi.mocked(saveProfile).mockResolvedValue({
        ...PROFILE,
        licenses: [{ code: '0036', name: '정보통신공사업(서버 이름)' }],
      })

      await clickSave(w)
      expect(w.find('[data-testid="company-licenses"]').text()).toContain(
        '정보통신공사업(서버 이름)',
      )
      // 03.15: 저장하면 보기로 돌아가므로 다시 「프로필 수정하기」를 눌러 칸을 본다
      await openProfileEditor(w)

      expect(chipTexts(w)).toEqual(['정보통신공사업(서버 이름)'])
    })

    it('400이면 일반 문구만 보이고 칩은 그대로다', async () => {
      const w = await mountWith()
      await closeButton(w, SOFTWARE.name).trigger('click')
      vi.mocked(saveProfile).mockRejectedValue(
        new ApiError({
          code: 'INVALID_INPUT',
          status: 400,
          message: '면허는 목록에서 골라 주세요',
        }),
      )

      await clickSave(w)

      expect(formAlert(w).text()).toBe(INVALID)
      expect(chipTexts(w)).toEqual([TELECOM.name])
    })
  })

  describe('[9] 저장 중', () => {
    it('칩 ×와 검색 칸이 막히고, 검색 칸 Enter는 저장하지 않으며, 끝나면 풀린다', async () => {
      const pending = deferred()
      vi.mocked(saveProfile).mockReturnValue(pending.promise)
      const w = await mountWith()

      await saveButton(w).trigger('click')
      await flushPromises()

      expect(isDisabled(licenseInput(w))).toBe(true)
      expect(closeButton(w, SOFTWARE.name).exists()).toBe(true)
      expect(
        w.findAll('.v-chip').every((chip) => chip.classes().includes('v-chip--disabled')),
      ).toBe(true)
      await closeButton(w, SOFTWARE.name).trigger('click')
      expect(chipTexts(w)).toEqual([SOFTWARE.name, TELECOM.name])
      press(licenseInput(w).element, 'Enter')
      await flushPromises()
      expect(saveProfile).toHaveBeenCalledTimes(1)

      pending.resolve(PROFILE)
      await flushPromises()
      // 03.15: 저장하면 보기로 돌아가므로 다시 「프로필 수정하기」를 눌러 칸을 본다
      await openProfileEditor(w)
      expect(isDisabled(licenseInput(w))).toBe(false)
    })

    it('검색 칸에서 Enter를 눌러도 저장하지 않는다', async () => {
      const w = await mountWith()

      press(licenseInput(w).element, 'Enter')
      await w.find('form').trigger('submit')
      await flushPromises()

      expect(saveProfile).not.toHaveBeenCalled()
    })
  })

  describe('[10] 접근성', () => {
    it('칸 라벨은 「보유 면허」로 검색 칸과 연결되고 칩 ×의 이름은 「<이름> 빼기」다', async () => {
      const w = await mountWith()

      const label = w.find('label[for="company-licenses"]')
      expect(label.text()).toBe('보유 면허')
      expect(licenseInput(w).attributes('aria-labelledby')).toBe(label.attributes('id'))
      expect(licenseInput(w).attributes('placeholder')).toBe('면허 이름으로 찾아 추가')
      expect(closeButton(w, SOFTWARE.name).exists()).toBe(true)
    })
  })
})
