// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { updateName } from '@/api/members'
import MyInfoCard from '@/components/mypage/MyInfoCard.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/members')

const ME = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const NAME_MESSAGE = '이름은 1~50자로 입력해 주세요'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

let wrapper
const mountCard = () => {
  wrapper = mount(MyInfoCard, {
    props: { status: 'ready', member: ME },
    attachTo: document.body,
  })
  return wrapper
}
const button = (w, text) => w.findAll('button').find((b) => b.text() === text)
const input = (w) => w.find('#my-info-name')
const startEdit = async (w) => {
  await button(w, '정보 수정').trigger('click')
  await flushPromises()
}
const save = (w) => button(w, '저장').trigger('click')

describe('MyInfoCard 이름 수정 (FR-USER-05.9)', () => {
  beforeEach(() => {
    vi.mocked(updateName).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
  })

  it('[1] 「정보 수정」을 누르면 이름 줄이 현재 이름 든 입력 칸이 되고 포커스가 가며 버튼이 「저장」·「취소」가 된다', async () => {
    const w = mountCard()
    expect(input(w).exists()).toBe(false)

    await startEdit(w)

    expect(input(w).element.value).toBe('홍길동')
    expect(document.activeElement).toBe(input(w).element)
    expect(button(w, '정보 수정')).toBeUndefined()
    expect(button(w, '저장').exists()).toBe(true)
    expect(button(w, '취소').exists()).toBe(true)
    // 칸 라벨은 보이는 글자 「이름」과 연결
    expect(w.find('label[for="my-info-name"]').text()).toBe('이름')
    // 나머지 세 줄은 읽기만
    const values = ['email', 'company', 'role'].map((key) =>
      w.find(`[data-testid="my-info-row-${key}"] dd`).text(),
    )
    expect(values).toEqual(['hong@example.com', '테스트(주)', '대표'])
    expect(w.findAll('input')).toHaveLength(1)
  })

  it('[2] 「취소」는 입력을 버리고 읽기 상태로 돌아가며 요청이 없고 오류 문구도 지운다', async () => {
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('   ')
    await save(w)
    expect(w.text()).toContain(NAME_MESSAGE)

    await button(w, '취소').trigger('click')

    expect(updateName).not.toHaveBeenCalled()
    expect(input(w).exists()).toBe(false)
    expect(w.find('[data-testid="my-info-row-name"] dd').text()).toBe('홍길동')
    expect(w.text()).not.toContain(NAME_MESSAGE)
    expect(button(w, '정보 수정').exists()).toBe(true)

    // 다시 열면 현재 이름이 채워진다 (버린 입력이 남지 않는다)
    await startEdit(w)
    expect(input(w).element.value).toBe('홍길동')
  })

  it.each([
    ['빈 값', ''],
    ['공백만', '   '],
    ['51자', 'a'.repeat(51)],
    ['이모지 51개(코드포인트)', '😀'.repeat(51)],
  ])('[3] %s이면 요청 없이 칸 아래 안내, aria-invalid, 포커스', async (_label, value) => {
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue(value)
    document.activeElement.blur()

    await save(w)
    await flushPromises()

    expect(updateName).not.toHaveBeenCalled()
    const error = w.find('#my-info-name-error')
    expect(error.text()).toBe(NAME_MESSAGE)
    expect(input(w).attributes('aria-invalid')).toBe('true')
    expect(input(w).attributes('aria-describedby')).toBe('my-info-name-error')
    expect(document.activeElement).toBe(input(w).element)
  })

  it.each([
    ['50자', 'a'.repeat(50)],
    ['이모지 50개(코드포인트, 글자 수 100)', '😀'.repeat(50)],
    ['앞뒤 공백 포함 52자 중 50자', ` ${'a'.repeat(50)} `],
  ])('[3] %s는 통과해 요청을 부른다', async (_label, value) => {
    vi.mocked(updateName).mockResolvedValue({ ...ME, name: 'x' })
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue(value)

    await save(w)
    await flushPromises()

    expect(updateName).toHaveBeenCalledTimes(1)
    expect(w.find('#my-info-name-error').exists()).toBe(false)
  })

  it('[4] 앞뒤 공백을 뺀 이름이 지금과 같으면 요청 없이 읽기 상태로 돌아간다', async () => {
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('  홍길동  ')

    await save(w)
    await flushPromises()

    expect(updateName).not.toHaveBeenCalled()
    expect(input(w).exists()).toBe(false)
    expect(w.find('[data-testid="my-info-row-name"] dd').text()).toBe('홍길동')
    expect(w.emitted('updated')).toBeUndefined()
  })

  it('[5] 저장하면 공백 뺀 이름으로 updateName을 한 번 부르고, 요청 중 저장 로딩·칸 읽기 전용·취소 막힘, 연타해도 한 번', async () => {
    const pending = deferred()
    vi.mocked(updateName).mockReturnValue(pending.promise)
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('  김철수  ')

    await save(w)
    await save(w)
    await input(w).trigger('keydown.enter')
    await w.find('form').trigger('submit')

    expect(updateName).toHaveBeenCalledTimes(1)
    expect(updateName).toHaveBeenCalledWith('김철수')
    expect(button(w, '저장').classes()).toContain('v-btn--loading')
    expect(input(w).attributes('readonly')).toBeDefined()
    expect(button(w, '취소').attributes('disabled')).toBeDefined()
    await button(w, '취소').trigger('click')
    expect(input(w).exists()).toBe(true)

    pending.resolve({ ...ME, name: '김철수' })
    await flushPromises()
  })

  it('[6] 성공하면 응답 member를 updated로 올리고 읽기 상태로 돌아간다', async () => {
    const updated = { ...ME, name: '김철수(정규화)' }
    vi.mocked(updateName).mockResolvedValue(updated)
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('김철수')

    await save(w)
    await flushPromises()

    expect(w.emitted('updated')).toEqual([[updated]])
    expect(input(w).exists()).toBe(false)
    expect(button(w, '정보 수정').exists()).toBe(true)
    expect(w.find('form').text()).not.toContain('잠시 후')
  })

  it('[7] 서버 400 INVALID_INPUT은 폼 오류 「입력한 내용을 다시 확인해 주십시오」이고 편집·입력이 그대로다', async () => {
    vi.mocked(updateName).mockRejectedValue(
      new ApiError({ code: 'INVALID_INPUT', status: 400, message: '서버가 보낸 아무 문장' }),
    )
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('김철수')

    await save(w)
    await flushPromises()

    const alert = w.find('[role="alert"]')
    expect(alert.text()).toBe('입력한 내용을 다시 확인해 주십시오')
    expect(w.text()).not.toContain('서버가 보낸 아무 문장')
    expect(input(w).element.value).toBe('김철수')
    expect(input(w).attributes('readonly')).toBeUndefined()
    expect(button(w, '저장').attributes('disabled')).toBeUndefined()
    expect(w.emitted('updated')).toBeUndefined()
  })

  it.each([
    ['500', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
    ['NETWORK_ERROR', new ApiError({ code: 'NETWORK_ERROR' })],
    ['UNKNOWN_ERROR', new ApiError({ code: 'UNKNOWN_ERROR', status: 502 })],
  ])(
    '[8] %s이면 role="alert" 「잠시 후 다시 시도해 주십시오」, 입력·편집 상태 유지, 다시 저장할 수 있다',
    async (_label, error) => {
      vi.mocked(updateName)
        .mockRejectedValueOnce(error)
        .mockResolvedValueOnce({ ...ME, name: '김' })
      const w = mountCard()
      await startEdit(w)
      await input(w).setValue('김철수')

      await save(w)
      await flushPromises()

      expect(w.find('[role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')
      expect(input(w).element.value).toBe('김철수')
      expect(w.emitted('updated')).toBeUndefined()

      await save(w)
      await flushPromises()
      expect(updateName).toHaveBeenCalledTimes(2)
      expect(w.find('[role="alert"]').exists()).toBe(false)
      expect(w.emitted('updated')).toHaveLength(1)
    },
  )

  it('[8] 401과 함께 스토어가 비워지면(로그인으로 보냄) 폼 오류 문구를 띄우지 않는다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    // 인터셉터가 재발급에 실패하면 스토어를 비우고 로그인으로 보낸 뒤 401을 던진다
    vi.mocked(updateName).mockImplementation(() => {
      auth.clear()
      return Promise.reject(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    })
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('김철수')

    await save(w)
    await flushPromises()

    expect(auth.isLoggedIn).toBe(false)
    expect(w.find('[role="alert"]').exists()).toBe(false)
    expect(w.text()).not.toContain('잠시 후')
    expect(w.text()).not.toContain('다시 확인')
    expect(input(w).element.value).toBe('김철수')
  })

  it('[8] 재발급 뒤 다시 보낸 요청이 또 401이어서 로그인 상태가 그대로면 role="alert" 「잠시 후 다시 시도해 주십시오」, 입력·편집 상태 유지', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    vi.mocked(updateName).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('김철수')

    await save(w)
    await flushPromises()

    expect(auth.isLoggedIn).toBe(true)
    expect(w.find('[role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')
    expect(input(w).element.value).toBe('김철수')
    expect(w.emitted('updated')).toBeUndefined()
  })

  it('[9] 칸을 고치면 그 칸의 오류가 지워진다', async () => {
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('')
    await save(w)
    expect(w.find('#my-info-name-error').exists()).toBe(true)

    await input(w).setValue('김')

    expect(w.find('#my-info-name-error').exists()).toBe(false)
    expect(input(w).attributes('aria-invalid')).toBe('false')
    expect(input(w).attributes('aria-describedby')).toBeUndefined()
  })

  it('[3] 폼 오류는 다음 저장을 시작하면 지워지고, 「취소」로도 지워진다', async () => {
    const pending = deferred()
    vi.mocked(updateName)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
      .mockReturnValueOnce(pending.promise)
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('김철수')
    await save(w)
    await flushPromises()
    expect(w.find('[role="alert"]').exists()).toBe(true)

    await save(w)
    expect(w.find('[role="alert"]').exists()).toBe(false)
    pending.reject(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
    await flushPromises()
    expect(w.find('[role="alert"]').exists()).toBe(true)

    await button(w, '취소').trigger('click')
    expect(w.find('[role="alert"]').exists()).toBe(false)
  })
})

describe('MyInfoCard 버튼 자리 (FR-MYPAGE-01.29)', () => {
  beforeEach(() => {
    vi.mocked(updateName).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
  })

  // 앞 요소보다 뒤에 있는가 (문서 순서)
  const isAfter = (el, before) =>
    Boolean(before.compareDocumentPosition(el) & Node.DOCUMENT_POSITION_FOLLOWING)
  const rowOf = (w, text) => button(w, text).element.parentElement

  it('「정보 수정」은 제목 줄이 아니라 표 뒤의 오른쪽 끝 버튼 줄에 있다', () => {
    const w = mountCard()

    const row = rowOf(w, '정보 수정')
    expect(isAfter(row, w.find('dl').element)).toBe(true)
    expect([...row.classList]).toEqual(expect.arrayContaining(['d-flex', 'justify-end', 'mt-4']))
    expect(row.contains(w.find('h2').element)).toBe(false)
    expect(w.find('h2').element.parentElement.tagName).toBe('FORM')
  })

  it('편집 중 「저장」·「취소」도 같은 자리이고, 저장 실패 문구는 표와 버튼 사이에 보인다', async () => {
    vi.mocked(updateName).mockRejectedValue(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
    const w = mountCard()
    await startEdit(w)
    await input(w).setValue('김철수')
    await save(w)
    await flushPromises()

    const row = rowOf(w, '저장')
    expect(rowOf(w, '취소')).toBe(row)
    expect([...row.classList]).toEqual(
      expect.arrayContaining(['d-flex', 'justify-end', 'mt-4', 'ga-2']),
    )
    const alert = w.find('[role="alert"]').element
    expect(isAfter(alert, w.find('dl').element)).toBe(true)
    expect(isAfter(row, alert)).toBe(true)
  })
})
