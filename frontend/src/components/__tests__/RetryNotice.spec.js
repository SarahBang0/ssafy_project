// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import RetryNotice from '@/components/RetryNotice.vue'

// FR-BID-01.10 체크리스트 9: 공통 RetryNotice (홈 두 구역·검색 결과가 쓴다)

const findButton = (w) => w.findAll('button').find((b) => b.text() === '다시 시도')

describe('RetryNotice', () => {
  it('[9] 기본 문구 「공고를 불러오지 못했습니다」와 「다시 시도」 버튼이 있다', () => {
    const w = mount(RetryNotice)

    expect(w.text()).toContain('공고를 불러오지 못했습니다')
    expect(findButton(w).exists()).toBe(true)
    expect(findButton(w).attributes('disabled')).toBeUndefined()
  })

  it('[9] 「다시 시도」를 한 번 누르면 retry 이벤트가 한 번 올라온다', async () => {
    const w = mount(RetryNotice)

    await findButton(w).trigger('click')

    expect(w.emitted('retry')).toHaveLength(1)
  })

  it('[9] retrying이면 버튼이 막히고 눌러도 retry가 없다', async () => {
    const w = mount(RetryNotice, { props: { retrying: true } })

    const button = findButton(w)
    expect(button.attributes('disabled')).toBeDefined()
    await button.trigger('click')

    expect(w.emitted('retry')).toBeUndefined()
  })

  it('[9] 알림: 문구는 role="alert" 하나 안에 있고, announce=false면 알림이 없다', () => {
    const announced = mount(RetryNotice)
    expect(announced.findAll('[role="alert"]')).toHaveLength(1)
    expect(announced.find('[role="alert"]').text()).toContain('공고를 불러오지 못했습니다')

    const quiet = mount(RetryNotice, { props: { announce: false } })
    expect(quiet.findAll('[role="alert"]')).toHaveLength(0)
    expect(quiet.text()).toContain('공고를 불러오지 못했습니다')
  })

  it('[FR-USER-05.8] message를 주면 그 문구가 보이고 기본 문구는 없다', () => {
    const w = mount(RetryNotice, { props: { message: '내 정보를 불러오지 못했어요' } })

    expect(w.find('[role="alert"]').text()).toBe('내 정보를 불러오지 못했어요')
    expect(w.text()).not.toContain('공고를 불러오지 못했습니다')
  })
})
