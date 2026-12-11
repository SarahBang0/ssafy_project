// FR-USER-07.10 대표의 초대 코드 보기 · 재발급 카드
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getInviteCode, reissueInviteCode } from '@/api/companies'
import InviteCodeCard from '@/components/company/InviteCodeCard.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/companies')

const owner = { id: 1, name: '홍길동', role: 'OWNER', companyId: 10, companyName: '테스트(주)' }

function deferred() {
  let resolve
  const promise = new Promise((res) => {
    resolve = res
  })
  return { promise, resolve }
}

let wrapper
async function mountCard({ member = owner, memberType = 'COMPANY' } = {}) {
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 'a', member })
  auth.memberType = memberType
  wrapper = mount(InviteCodeCard, { attachTo: document.body })
  await flushPromises()
  return auth
}
const card = () => wrapper.find('[data-testid="invite-code-card"]')
const codeText = () => wrapper.find('[data-testid="invite-code"]').text()
const body = () => new DOMWrapper(document.body)
const dialogButton = (text) =>
  body()
    .find('[role="dialog"]')
    .findAll('button')
    .find((b) => b.text() === text)
async function openConfirm() {
  await wrapper
    .findAll('button')
    .find((b) => b.text() === '재발급')
    .trigger('click')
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
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  document.body.innerHTML = ''
  vi.unstubAllGlobals()
})

describe('InviteCodeCard (FR-USER-07.10)', () => {
  it('기업 대표면 불러오는 동안 로딩이고, 받으면 제목 「초대 코드」와 코드가 보인다', async () => {
    const pending = deferred()
    vi.mocked(getInviteCode).mockReturnValue(pending.promise)
    await mountCard()
    expect(card().find('[role="status"]').text()).toContain('불러오는 중')

    pending.resolve({ inviteCode: 'K7MX4QPA' })
    await flushPromises()

    expect(getInviteCode).toHaveBeenCalledTimes(1)
    expect(card().find('h2').text()).toBe('초대 코드')
    expect(codeText()).toBe('K7MX4QPA')
  })

  it.each([
    ['구성원(MEMBER)', { ...owner, role: 'MEMBER' }, 'COMPANY'],
    ['개인 회원', owner, 'PERSONAL'],
    ['회원 종류를 받기 전', owner, null],
  ])('%s이면 카드가 없고 부르지 않는다', async (_label, member, memberType) => {
    await mountCard({ member, memberType })

    expect(card().exists()).toBe(false)
    expect(getInviteCode).not.toHaveBeenCalled()
  })

  it('회원 종류를 늦게 받아 기업이 되면 그때 한 번 부른다', async () => {
    const auth = await mountCard({ memberType: null })

    auth.memberType = 'COMPANY'
    await flushPromises()

    expect(getInviteCode).toHaveBeenCalledTimes(1)
    expect(codeText()).toBe('K7MX4QPA')
  })

  it('「재발급」 → 확인 창 「재발급」이면 POST 한 번, 새 코드로 바뀌고 창이 닫히며 안내가 보인다', async () => {
    await mountCard()
    await openConfirm()
    expect(body().find('[role="dialog"]').text()).toContain('재발급하시겠습니까?')
    expect(reissueInviteCode).not.toHaveBeenCalled()

    await dialogButton('재발급').trigger('click')
    await flushPromises()

    expect(reissueInviteCode).toHaveBeenCalledTimes(1)
    expect(codeText()).toBe('N3BT8WRZ')
    expect(card().text()).toContain('이전 코드는 더 쓸 수 없습니다')
  })

  it('확인 창에서 「닫기」를 누르면 부르지 않고 코드는 그대로다', async () => {
    await mountCard()
    await openConfirm()

    await dialogButton('닫기').trigger('click')
    await flushPromises()

    expect(reissueInviteCode).not.toHaveBeenCalled()
    expect(codeText()).toBe('K7MX4QPA')
  })

  it('재발급이 실패하면 창 안에 안내하고 옛 코드를 그대로 둔다', async () => {
    vi.mocked(reissueInviteCode).mockRejectedValue(
      new ApiError({ code: 'INTERNAL_ERROR', status: 500 }),
    )
    await mountCard()
    await openConfirm()

    await dialogButton('재발급').trigger('click')
    await flushPromises()

    expect(body().find('[role="dialog"] [role="alert"]').text()).toContain('재발급하지 못했습니다')
    expect(codeText()).toBe('K7MX4QPA')
  })

  it('불러오기가 실패하면 안내와 다시 시도, 누르면 다시 불러 코드를 보인다', async () => {
    vi.mocked(getInviteCode).mockRejectedValueOnce(
      new ApiError({ code: 'INTERNAL_ERROR', status: 500 }),
    )
    await mountCard()
    expect(card().text()).toContain('초대 코드를 불러오지 못했습니다')

    await card()
      .findAll('button')
      .find((b) => b.text().includes('다시 시도'))
      .trigger('click')
    await flushPromises()

    expect(getInviteCode).toHaveBeenCalledTimes(2)
    expect(codeText()).toBe('K7MX4QPA')
  })

  it('403이면(서버가 기업 대표가 아니라고 봄) 카드를 숨긴다', async () => {
    vi.mocked(getInviteCode).mockRejectedValue(new ApiError({ code: 'FORBIDDEN', status: 403 }))
    await mountCard()

    expect(card().exists()).toBe(false)
  })
})
