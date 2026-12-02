import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ConfirmDialog from '@/components/ConfirmDialog.vue'

// FR-WATCH-03.8 공통 확인 창 (docs/tdd/FR-WATCH-03/FR-WATCH-03.8.md 「확인 창」 결정)
// v-dialog는 body 쪽 오버레이로 옮겨 그려지므로 컴포넌트는 문서에 붙이고, 창 안은 document.body에서 찾는다 (WatchLoginDialog.spec.js와 같다).
const TITLE = '찜을 해제할까요?'
const MESSAGE = '찜을 해제하면 메모와 준비 체크리스트도 함께 지워져요'

let wrapper

function mountDialog(props = {}) {
  wrapper = mount(ConfirmDialog, {
    props: {
      modelValue: true,
      title: TITLE,
      message: MESSAGE,
      confirmText: '해제',
      cancelText: '취소',
      ...props,
    },
    attachTo: document.body,
    global: { stubs: { transition: false } },
  })
  return wrapper
}

const dialog = () => document.body.querySelector('[role="dialog"]')
const isOpen = () => Boolean(dialog()?.classList.contains('v-overlay--active'))
const dialogButton = (text) =>
  [...(dialog()?.querySelectorAll('button') ?? [])].find((b) => b.textContent.trim() === text)
const emittedModel = () => wrapper.emitted('update:modelValue')?.at(-1)

// 창이 열리고(활성 표시) 포커스가 창 안으로 들어올 때까지 기다린다
const waitEntered = async () => {
  await vi.waitFor(() => expect(isOpen()).toBe(true))
  await vi.waitFor(() => expect(dialog().contains(document.activeElement)).toBe(true))
  await flushPromises()
}
const pressCancel = async () => {
  dialogButton('취소').click()
  await flushPromises()
}
const pressEscape = async () => {
  dialog()
    .querySelector('.v-overlay__content')
    .dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
  await flushPromises()
}
const clickScrim = async () => {
  const scrim = document.body.querySelector('.v-overlay__scrim')
  scrim.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
  scrim.dispatchEvent(new MouseEvent('mouseup', { bubbles: true }))
  scrim.dispatchEvent(new MouseEvent('click', { bubbles: true }))
  // Vuetify는 창 밖 클릭 처리를 setTimeout 0으로 미룬다
  await new Promise((resolve) => setTimeout(resolve, 0))
  await flushPromises()
}

describe('FR-WATCH-03.8 공통 확인 창 ConfirmDialog', () => {
  beforeEach(() => {
    // jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다.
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
    wrapper?.unmount()
    wrapper = undefined
    vi.unstubAllGlobals()
  })

  it('열려 있으면_제목과_문구와_확인·취소_글자가_보인다', async () => {
    mountDialog()
    await waitEntered()

    expect(dialog().getAttribute('role')).toBe('dialog')
    expect(dialog().textContent).toContain(TITLE)
    expect(dialog().textContent).toContain(MESSAGE)
    expect(dialogButton('해제')).toBeTruthy()
    expect(dialogButton('취소')).toBeTruthy()
  })

  it('props로_준_확인·취소_글자가_그대로_버튼에_쓰인다', async () => {
    mountDialog({ confirmText: '탈퇴', cancelText: '돌아가기' })
    await waitEntered()

    expect(dialogButton('탈퇴')).toBeTruthy()
    expect(dialogButton('돌아가기')).toBeTruthy()
    expect(dialogButton('해제')).toBeUndefined()
  })

  it('modelValue가_false이면_창이_열리지_않는다', async () => {
    mountDialog({ modelValue: false })
    await flushPromises()

    expect(isOpen()).toBe(false)
    expect(document.body.textContent).not.toContain(MESSAGE)
  })

  it('확인_버튼을_누르면_confirm을_보내고_cancel은_보내지_않는다', async () => {
    mountDialog()
    await waitEntered()

    dialogButton('해제').click()
    await flushPromises()

    expect(wrapper.emitted('confirm')).toHaveLength(1)
    expect(wrapper.emitted('cancel')).toBeUndefined()
  })

  it.each([
    ['취소 버튼', pressCancel],
    ['Esc', pressEscape],
    ['바깥(어두운 바탕) 클릭', clickScrim],
  ])('%s을_누르면_cancel을_보내고_닫는다', async (_label, dismiss) => {
    mountDialog()
    await waitEntered()

    await dismiss()

    expect(wrapper.emitted('cancel')).toHaveLength(1)
    expect(emittedModel()).toEqual([false])
    expect(wrapper.emitted('confirm')).toBeUndefined()
  })
})
