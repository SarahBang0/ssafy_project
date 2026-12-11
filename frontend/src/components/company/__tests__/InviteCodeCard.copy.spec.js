// FR-USER-07.25 초대 코드 카드의 「복사」 버튼
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { getInviteCode, reissueInviteCode } from '@/api/companies'
import InviteCodeCard from '@/components/company/InviteCodeCard.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/companies')

const owner = { id: 1, name: '홍길동', role: 'OWNER', companyId: 10, companyName: '테스트(주)' }
const COPIED = '초대 코드를 복사했습니다'
const COPY_FAILED = '복사하지 못했습니다. 코드를 직접 선택해 주십시오'

let wrapper
let writeText
function setClipboard(value) {
  Object.defineProperty(window.navigator, 'clipboard', { value, configurable: true })
}
async function mountCard() {
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 'a', member: owner })
  auth.memberType = 'COMPANY'
  wrapper = mount(InviteCodeCard, { attachTo: document.body })
  await flushPromises()
}
const copyButton = () => wrapper.find('button[aria-label="초대 코드 복사"]')
async function clickCopy() {
  await copyButton().trigger('click')
  await flushPromises()
}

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
  vi.mocked(getInviteCode).mockReset().mockResolvedValue({ inviteCode: 'K7MX4QPA' })
  vi.mocked(reissueInviteCode).mockReset().mockResolvedValue({ inviteCode: 'N3BT8WRZ' })
  writeText = vi.fn().mockResolvedValue(undefined)
  setClipboard({ writeText })
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  document.body.innerHTML = ''
  vi.unstubAllGlobals()
  vi.useRealTimers()
  delete window.navigator.clipboard
})

describe('InviteCodeCard 복사 (FR-USER-07.25)', () => {
  it('[1][5] 코드 옆에 「복사」 버튼이 있고 이름(aria-label)은 「초대 코드 복사」다', async () => {
    await mountCard()

    const row = wrapper.find('.invite-card__row')
    const button = row.find('button[aria-label="초대 코드 복사"]')
    expect(button.exists()).toBe(true)
    expect(button.text()).toBe('복사')
    expect(row.find('[data-testid="invite-code"]').text()).toBe('K7MX4QPA')
  })

  it('[2] 누르면 지금 코드를 복사하고 「초대 코드를 복사했습니다」를 잠깐(3초) 보인다', async () => {
    await mountCard()
    vi.useFakeTimers()

    await clickCopy()

    expect(writeText).toHaveBeenCalledExactlyOnceWith('K7MX4QPA')
    expect(wrapper.find('[role="status"]').text()).toBe(COPIED)
    await vi.advanceTimersByTimeAsync(2999)
    expect(wrapper.text()).toContain(COPIED)
    await vi.advanceTimersByTimeAsync(1)
    expect(wrapper.text()).not.toContain(COPIED)
  })

  it('[3] 복사가 실패하면 직접 선택하라고 안내하고 코드는 그대로 보인다', async () => {
    writeText.mockRejectedValue(new Error('NotAllowedError'))
    await mountCard()

    await clickCopy()

    expect(wrapper.find('[role="alert"]').text()).toBe(COPY_FAILED)
    expect(wrapper.text()).not.toContain(COPIED)
    expect(wrapper.find('[data-testid="invite-code"]').text()).toBe('K7MX4QPA')
  })

  it('[3] navigator.clipboard가 없으면 같은 실패 안내다', async () => {
    setClipboard(undefined)
    await mountCard()

    await clickCopy()

    expect(wrapper.find('[role="alert"]').text()).toBe(COPY_FAILED)
  })

  it('[4] 재발급 뒤에는 새 코드를 복사한다', async () => {
    await mountCard()
    await wrapper
      .findAll('button')
      .find((b) => b.text() === '재발급')
      .trigger('click')
    await flushPromises()
    await new DOMWrapper(document.body)
      .find('[role="dialog"]')
      .findAll('button')
      .find((b) => b.text() === '재발급')
      .trigger('click')
    await flushPromises()

    await clickCopy()

    expect(writeText).toHaveBeenCalledExactlyOnceWith('N3BT8WRZ')
  })
})
