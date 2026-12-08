import { flushPromises } from '@vue/test-utils'

// FR-USER-03.15 (확정 시안 E2 · E3): 회사 프로필 · 맞춤 조건은 먼저 보기 화면이고, 대표가 「… 수정하기」를 눌러야 입력 화면이 된다.
// 입력 칸을 보던 테스트는 이 도우미로 입력 화면을 연 뒤 그대로 확인한다 (기대값은 바꾸지 않는다).
// 버튼이 없으면(가입 직후 · 조건이 빈 대표처럼 처음부터 입력 화면이면) 아무것도 하지 않는다.
export async function openEditor(wrapper, label) {
  const button = wrapper.findAll('button').find((b) => b.text() === label)
  if (button) {
    await button.trigger('click')
    await flushPromises()
  }
  return wrapper
}

export const openProfileEditor = (wrapper) => openEditor(wrapper, '프로필 수정하기')
export const openConditionsEditor = (wrapper) => openEditor(wrapper, '맞춤 조건 수정하기')
