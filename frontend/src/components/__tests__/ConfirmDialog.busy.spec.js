import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ConfirmDialog from '@/components/ConfirmDialog.vue'

// FR-BOARD-01.11 ConfirmDialog의 busy(보내는 동안 막기)·error(창 안 빨간 문구). 기본값 동작은 ConfirmDialog.spec.js가 본다.
let wrapper

function mountDialog(props = {}) {
  wrapper = mount(ConfirmDialog, {
    props: {
      modelValue: true,
      title: '글 삭제',
      message: '지우면 되돌릴 수 없어요',
      confirmText: '삭제',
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
const waitEntered = async () => {
  await vi.waitFor(() => expect(isOpen()).toBe(true))
  await vi.waitFor(() => expect(dialog().contains(document.activeElement)).toBe(true))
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
  await new Promise((resolve) => setTimeout(resolve, 0))
  await flushPromises()
}

describe('FR-BOARD-01.11 ConfirmDialog busy·error', () => {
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
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('기본값이면 버튼이 눌리고 오류 문구 칸이 없다', async () => {
    mountDialog()
    await waitEntered()

    expect(dialogButton('삭제').disabled).toBe(false)
    expect(dialogButton('취소').disabled).toBe(false)
    expect(dialog().querySelector('[role="alert"]')).toBeNull()
  })

  it('busy이면 「삭제」는 loading·disabled, 「취소」는 disabled이고 눌러도 아무 신호가 없다', async () => {
    mountDialog({ busy: true })
    await waitEntered()

    expect(dialogButton('삭제').disabled).toBe(true)
    expect(dialogButton('삭제').closest('.v-btn').classList).toContain('v-btn--loading')
    expect(dialogButton('취소').disabled).toBe(true)

    dialogButton('삭제').click()
    dialogButton('취소').click()
    await flushPromises()
    expect(wrapper.emitted('confirm')).toBeUndefined()
    expect(wrapper.emitted('cancel')).toBeUndefined()
  })

  it.each([
    ['Esc', pressEscape],
    ['바깥 클릭', clickScrim],
  ])('busy이면 %s으로 닫히지 않는다 (cancel도 없다)', async (_label, dismiss) => {
    mountDialog({ busy: true })
    await waitEntered()

    await dismiss()

    expect(wrapper.emitted('cancel')).toBeUndefined()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(isOpen()).toBe(true)
  })

  it('busy가 false로 돌아오면 다시 「취소」·Esc가 먹는다', async () => {
    mountDialog({ busy: true })
    await waitEntered()

    await wrapper.setProps({ busy: false })
    await pressEscape()

    expect(wrapper.emitted('cancel')).toHaveLength(1)
    expect(wrapper.emitted('update:modelValue').at(-1)).toEqual([false])
  })

  it('error가 있으면 문구 아래에 빨간 role="alert" 글이 보이고, 비면 사라진다', async () => {
    mountDialog({ error: '지우지 못했어요. 잠시 후 다시 시도해 주세요' })
    await waitEntered()

    const alert = dialog().querySelector('[role="alert"]')
    expect(alert.textContent.trim()).toBe('지우지 못했어요. 잠시 후 다시 시도해 주세요')
    expect(alert.classList).toContain('text-error')
    expect(alert.previousElementSibling.textContent).toContain('지우면 되돌릴 수 없어요')

    await wrapper.setProps({ error: '' })
    expect(dialog().querySelector('[role="alert"]')).toBeNull()
  })
})
