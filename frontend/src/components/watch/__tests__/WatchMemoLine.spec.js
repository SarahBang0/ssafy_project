// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'

import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { saveBidMemo, savePreSpecMemo } from '@/api/watches'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import { useAuthStore } from '@/stores/auth'

// FR-WATCH-02.2 메모 줄 컴포넌트 (docs/tdd/FR-WATCH-02/FR-WATCH-02.2.md 케이스 1~11, 12는 수동)
// 찜 API는 목이다. 저장 요청마다 손에 쥔 deferred를 돌려주고 테스트가 원하는 때 푼다.
vi.mock('@/api/watches', () => ({
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const NO = 'R26BK01736987'
const PRE_SPEC_NO = 'R26BD00271700'
const SAVE_FAILED = '메모를 저장하지 못했습니다'
const TOO_LONG = '2000자까지 쓸 수 있습니다'
const UNWATCHED = '찜이 해제된 공고입니다'

let wrapper

beforeEach(() => {
  vi.resetAllMocks()
  useAuthStore().setLogin({ accessToken: 'access-token', member: { id: 1 } })
})

afterEach(() => {
  wrapper?.unmount()
})

const apiError = (code, status) => new ApiError({ code, message: `${code} 메시지`, status })

// 다음 한 번의 저장 호출을 응답이 오지 않은 채로 붙잡는다
function hold(apiFn) {
  const request = {}
  apiFn.mockReturnValueOnce(
    new Promise((resolve, reject) => {
      request.resolve = resolve
      request.reject = reject
    }),
  )
  return request
}

function mountLine(props = {}) {
  wrapper = mount(WatchMemoLine, {
    props: { kind: 'BID', number: NO, memo: '회의 전에 확인', ...props },
  })
  return wrapper
}

const button = (w, text) => w.findAll('button').find((b) => b.text() === text)
const click = async (w, text) => {
  const target = button(w, text)
  if (!target) throw new Error(`「${text}」 버튼이 없다`)
  await target.trigger('click')
}
const textarea = (w) => w.find('textarea')
const startEdit = async (w) => {
  await click(w, '수정')
  await flushPromises()
}
const type = async (w, value) => {
  await textarea(w).setValue(value)
}
const save = async (w) => {
  await click(w, '저장')
  await flushPromises()
}

describe('WatchMemoLine (FR-WATCH-02.2)', () => {
  // FR-BID-01.66 2차-5: 상세(compact 아님)는 「메모: …」 한 줄 대신 「메모」 이름표 + 내용인 상자다
  it('[1] 메모가 있으면 「메모」 이름표 · 내용 · 「수정」 버튼이 보인다', () => {
    const w = mountLine({ memo: '회의 전에 확인' })

    expect(w.classes()).toContain('ui-card')
    expect(w.get('.watch-memo__label').text()).toBe('메모')
    expect(w.get('.watch-memo-text').text()).toBe('회의 전에 확인')
    expect(w.text()).not.toContain('메모 없음')
    expect(button(w, '수정')).toBeDefined()
  })

  it('[1] 메모가 없으면(null) 「메모 없음」 줄과 「수정」 버튼이 보인다', () => {
    const w = mountLine({ memo: null })

    expect(w.text()).toContain('메모 없음')
    expect(w.text()).not.toContain('메모:')
    expect(button(w, '수정')).toBeDefined()
  })

  it('[2] 「수정」을 누르면 현재 메모가 든 여러 줄 입력창과 「저장」·「취소」가 보인다', async () => {
    const w = mountLine({ memo: '회의 전에 확인' })

    await startEdit(w)

    expect(textarea(w).exists()).toBe(true)
    expect(textarea(w).element.value).toBe('회의 전에 확인')
    expect(button(w, '저장')).toBeDefined()
    expect(button(w, '취소')).toBeDefined()
  })

  it('[2] 글자를 바꾸고 「취소」를 누르면 바뀐 글자를 버리고 원래 메모 줄로 돌아간다', async () => {
    const w = mountLine({ memo: '회의 전에 확인' })
    await startEdit(w)
    await type(w, '바꾼 글자')

    await click(w, '취소')

    expect(textarea(w).exists()).toBe(false)
    expect(w.get('.watch-memo-text').text()).toBe('회의 전에 확인')
    expect(saveBidMemo).not.toHaveBeenCalled()
  })

  it('[2] 취소한 뒤 다시 「수정」하면 입력창에 원래 메모가 들어 있다', async () => {
    const w = mountLine({ memo: '회의 전에 확인' })
    await startEdit(w)
    await type(w, '바꾼 글자')
    await click(w, '취소')

    await startEdit(w)

    expect(textarea(w).element.value).toBe('회의 전에 확인')
  })

  it('[3] 「저장」하면 saveBidMemo가 번호와 입력값 그대로 한 번 불린다', async () => {
    const request = hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, '  새 메모 ')

    await save(w)
    request.resolve({ memo: '새 메모' })
    await flushPromises()

    expect(saveBidMemo).toHaveBeenCalledTimes(1)
    expect(saveBidMemo).toHaveBeenCalledWith(NO, '  새 메모 ')
  })

  it('[3] 저장이 성공하면 응답 memo(공백 정리 결과)로 줄을 갱신하고 보기로 돌아간다', async () => {
    const request = hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, '  새 메모 ')

    await save(w)
    request.resolve({ memo: '새 메모' })
    await flushPromises()

    expect(textarea(w).exists()).toBe(false)
    expect(w.get('.watch-memo-text').text()).toBe('새 메모')
  })

  it('[3] 저장이 성공하면 saved 이벤트로 서버 memo를 올린다', async () => {
    const request = hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, '  새 메모 ')

    await save(w)
    request.resolve({ memo: '새 메모' })
    await flushPromises()

    expect(w.emitted('saved')).toEqual([['새 메모']])
  })

  it('[4] 비우고 저장하면 요청 memo는 입력값 그대로(빈 문자열)다', async () => {
    const request = hold(saveBidMemo)
    const w = mountLine({ memo: '기존 메모' })
    await startEdit(w)
    await type(w, '')

    await save(w)
    request.resolve({ memo: null })
    await flushPromises()

    expect(saveBidMemo).toHaveBeenCalledTimes(1)
    expect(saveBidMemo).toHaveBeenCalledWith(NO, '')
  })

  it('[4] 응답 memo가 null이면 「메모 없음」으로 돌아간다', async () => {
    const request = hold(saveBidMemo)
    const w = mountLine({ memo: '기존 메모' })
    await startEdit(w)
    await type(w, '')

    await save(w)
    request.resolve({ memo: null })
    await flushPromises()

    expect(textarea(w).exists()).toBe(false)
    expect(w.text()).toContain('메모 없음')
    expect(w.text()).not.toContain('기존 메모')
  })

  it('[5] 저장 중에 「저장」을 다시 눌러도 요청은 한 번만 나간다', async () => {
    hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, '새 메모')

    await save(w)
    await save(w)

    expect(saveBidMemo).toHaveBeenCalledTimes(1)
  })

  it('[5] 저장 중에는 입력창이 잠긴다 (disabled 또는 readonly)', async () => {
    hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, '새 메모')

    await save(w)

    const locked = textarea(w).element.disabled || textarea(w).element.readOnly
    expect(locked).toBe(true)
  })

  it('[6] 2001자면 「2000자까지 쓸 수 있습니다」가 보인다', async () => {
    const w = mountLine()
    await startEdit(w)
    await type(w, 'a'.repeat(2001))

    await save(w)

    expect(w.text()).toContain(TOO_LONG)
  })

  it('[6] 2001자면 「저장」을 눌러도 요청을 보내지 않는다', async () => {
    const w = mountLine()
    await startEdit(w)
    await type(w, 'a'.repeat(2001))

    await save(w)

    expect(saveBidMemo).not.toHaveBeenCalled()
  })

  it.each([
    ['앞뒤 공백 + 2000자', ` ${'a'.repeat(2000)} `],
    ['이모지 2000개(코드포인트 2000, 글자 수 4000)', '😀'.repeat(2000)],
  ])('[6] %s는 글자 수 안내 없이 저장 요청이 나간다', async (_label, value) => {
    hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, value)

    await save(w)

    expect(saveBidMemo).toHaveBeenCalledTimes(1)
    expect(saveBidMemo).toHaveBeenCalledWith(NO, value)
    expect(w.text()).not.toContain(TOO_LONG)
  })

  const FAILURES = [
    ['네트워크 실패', apiError('NETWORK_ERROR', undefined)],
    ['500', apiError('INTERNAL_ERROR', 500)],
    ['404 BID_NOT_FOUND', apiError('BID_NOT_FOUND', 404)],
  ]

  it.each(FAILURES)(
    '[7] %s이면 입력창과 쓴 글자를 그대로 두고 「메모를 저장하지 못했습니다」를 보인다',
    async (_label, error) => {
      const request = hold(saveBidMemo)
      const w = mountLine()
      await startEdit(w)
      await type(w, '쓰던 글자')

      await save(w)
      request.reject(error)
      await flushPromises()

      expect(textarea(w).exists()).toBe(true)
      expect(textarea(w).element.value).toBe('쓰던 글자')
      expect(w.text()).toContain(SAVE_FAILED)
      expect(w.emitted('saved')).toBeUndefined()
    },
  )

  it.each(FAILURES)(
    '[7] %s 뒤 「저장」을 다시 누르면 요청이 다시 나간다',
    async (_label, error) => {
      const first = hold(saveBidMemo)
      const w = mountLine()
      await startEdit(w)
      await type(w, '쓰던 글자')
      await save(w)
      first.reject(error)
      await flushPromises()
      hold(saveBidMemo)

      await save(w)

      expect(saveBidMemo).toHaveBeenCalledTimes(2)
      expect(saveBidMemo).toHaveBeenLastCalledWith(NO, '쓰던 글자')
    },
  )

  it('[8] 404 WATCH_NOT_FOUND이면 「찜이 해제된 공고입니다」를 보인다', async () => {
    const request = hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, '쓰던 글자')

    await save(w)
    request.reject(apiError('WATCH_NOT_FOUND', 404))
    await flushPromises()

    expect(w.text()).toContain(UNWATCHED)
  })

  it('[8] 404 WATCH_NOT_FOUND이면 unwatched 이벤트를 한 번 올린다', async () => {
    const request = hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, '쓰던 글자')

    await save(w)
    request.reject(apiError('WATCH_NOT_FOUND', 404))
    await flushPromises()

    expect(w.emitted('unwatched')).toHaveLength(1)
    expect(w.emitted('saved')).toBeUndefined()
  })

  it('[9] 401인데 로그인이 남아 있으면 「메모를 저장하지 못했습니다」를 보인다', async () => {
    const request = hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, '쓰던 글자')

    await save(w)
    request.reject(apiError('UNAUTHORIZED', 401))
    await flushPromises()

    expect(w.text()).toContain(SAVE_FAILED)
  })

  it('[9] 401 뒤 로그인이 비워졌으면(재발급 실패) 실패 문구를 보이지 않는다', async () => {
    const request = hold(saveBidMemo)
    const w = mountLine()
    await startEdit(w)
    await type(w, '쓰던 글자')

    await save(w)
    useAuthStore().clear()
    request.reject(apiError('UNAUTHORIZED', 401))
    await flushPromises()

    expect(w.text()).not.toContain(SAVE_FAILED)
  })

  it('[10] kind가 PRE_SPEC이면 savePreSpecMemo가 번호와 입력값으로 불린다', async () => {
    const request = hold(savePreSpecMemo)
    const w = mountLine({ kind: 'PRE_SPEC', number: PRE_SPEC_NO })
    await startEdit(w)
    await type(w, '  새 메모 ')

    await save(w)
    request.resolve({ memo: '새 메모' })
    await flushPromises()

    expect(savePreSpecMemo).toHaveBeenCalledTimes(1)
    expect(savePreSpecMemo).toHaveBeenCalledWith(PRE_SPEC_NO, '  새 메모 ')
    expect(saveBidMemo).not.toHaveBeenCalled()
  })

  it('[11] 입력창은 aria-label 「메모」를 가진다', async () => {
    const w = mountLine()

    await startEdit(w)

    expect(textarea(w).attributes('aria-label')).toBe('메모')
  })
})

// FR-WATCH-02.3 케이스 11 (#310 리뷰 약속): 부모(상세·찜 카드)가 편집 중에 memo를 바꾼 경우
describe('WatchMemoLine 편집 중 부모 memo 변경 (FR-WATCH-02.3)', () => {
  it('[11] 편집 중 부모 memo가 바뀌어도 쓰던 글자는 그대로다', async () => {
    const w = mountLine({ memo: '회의 전에 확인' })
    await startEdit(w)
    await type(w, '쓰던 글자')

    await w.setProps({ memo: '다른 곳에서 고친 메모' })
    await flushPromises()

    expect(textarea(w).element.value).toBe('쓰던 글자')
  })

  it('[11] 편집 중 부모 memo가 바뀐 뒤 「취소」하면 바뀐 값이 보인다', async () => {
    const w = mountLine({ memo: '회의 전에 확인' })
    await startEdit(w)
    await type(w, '쓰던 글자')
    await w.setProps({ memo: '다른 곳에서 고친 메모' })
    await flushPromises()

    await click(w, '취소')
    await flushPromises()

    expect(w.get('.watch-memo-text').text()).toBe('다른 곳에서 고친 메모')
  })
})

// BUG-1743: 찜 카드 아래 줄(compact)에서는 메모 글을 눌러도 편집이 열린다. 그 밖 화면은 그대로다
describe('WatchMemoLine 메모 글 클릭 (BUG-1743)', () => {
  it('compact이면 메모 글을 눌러 메모 편집 칸이 열리고 editing(true)을 알린다', async () => {
    const w = mountLine({ compact: true, memo: '회의 전에 확인' })

    await w.get('.watch-memo-compact-text').trigger('click')
    await flushPromises()

    expect(textarea(w).exists()).toBe(true)
    expect(textarea(w).attributes('aria-label')).toBe('메모')
    expect(w.emitted('editing')).toEqual([[true]])
  })

  it('compact가 아니면 메모 글을 눌러도 편집 칸이 열리지 않는다', async () => {
    const w = mountLine({ compact: false, memo: '회의 전에 확인' })

    await w.get('.watch-memo-text').trigger('click')
    await flushPromises()

    expect(textarea(w).exists()).toBe(false)
    expect(w.emitted('editing')).toBeUndefined()
  })
})

// BUG-1743 (예진 요청으로 추가): 카드 아래 줄(compact) 「수정」은 앞에 작은 연필 아이콘(aria-hidden)이 붙는다.
// FR-BID-01.66 3차-3 (예진 요청): 상세 화면(compact 아님)의 「수정」에도 같은 아이콘이 붙는다 (전에는 없음을 기대했다)
describe('WatchMemoLine 「수정」 연필 아이콘 (BUG-1743)', () => {
  it.each([
    ['찜 카드', true],
    ['상세 화면', false],
  ])('%s의 「수정」 앞에 연필 아이콘이 있고 화면 읽기에서는 숨긴다', (_label, compact) => {
    const w = mountLine({ compact })

    const edit = button(w, '수정')
    expect(edit).toBeDefined()
    expect(edit.classes()).toContain('watch-memo-edit--compact')
    const icon = edit.find('.v-icon')
    expect(icon.exists()).toBe(true)
    expect(icon.find('svg.lucide-pencil').exists()).toBe(true)
    expect(icon.attributes('aria-hidden')).toBe('true')
  })

  // 예진 디자인 변경(캡처 검토 뒤): 평소에는 회색 --sub, 마우스 · 키보드 포커스에 --ink로 진해진다
  it('compact 「수정」 글자색은 평소 --sub, hover · focus-visible이면 --ink다', () => {
    const css = readFileSync(resolve(cwd(), 'src/components/watch/WatchMemoLine.vue'), 'utf8')
    const at = css.indexOf('.watch-memo-edit--compact.v-btn {')
    expect(at).toBeGreaterThan(-1)
    expect(css.slice(at, css.indexOf('}', at))).toMatch(/color:\s*var\(--sub\)/)

    const active = [...css.matchAll(/([^{}]*\.watch-memo-edit--compact[^{}]*)\{([^}]*)\}/g)].filter(
      ([, selector]) => selector.includes(':hover') && selector.includes(':focus-visible'),
    )
    expect(active.some(([, , body]) => /color:\s*var\(--ink\)/.test(body))).toBe(true)
  })
})

// BUG-1743 (예진 결정, 아이콘 규칙 FR-MYPAGE-01.26 · 01.28): 「수정」 글자는 회색이어도 연필 아이콘은 늘 본문 글자색(--ink)
describe('WatchMemoLine 「수정」 연필 아이콘 색 (BUG-1743)', () => {
  it('연필 아이콘은 watch-memo-edit__icon이고 그 규칙의 색은 --ink다', () => {
    const w = mountLine({ compact: true })
    expect(button(w, '수정').find('.v-icon').classes()).toContain('watch-memo-edit__icon')

    const css = readFileSync(resolve(cwd(), 'src/components/watch/WatchMemoLine.vue'), 'utf8')
    const at = css.indexOf('.watch-memo-edit__icon {')
    expect(at).toBeGreaterThan(-1)
    expect(css.slice(at, css.indexOf('}', at))).toMatch(/color:\s*var\(--ink\)/)
  })
})
