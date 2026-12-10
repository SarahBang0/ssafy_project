// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import MyInfoCard from '@/components/mypage/MyInfoCard.vue'
import RetryNotice from '@/components/RetryNotice.vue'

const ME = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

const mountCard = (props) => mount(MyInfoCard, { props })
const editButton = (w) => w.findAll('button').find((b) => b.text() === '정보 수정')
const retryButton = (w) => w.findAll('button').find((b) => b.text() === '다시 시도')

describe('MyInfoCard (FR-USER-05.8)', () => {
  it('[2] 로딩: role="status" 글자가 보이고 「정보 수정」은 없다', () => {
    const w = mountCard({ status: 'loading' })

    expect(w.find('[role="status"]').exists()).toBe(true)
    expect(w.find('[role="status"]').text()).toContain('불러오는 중')
    expect(editButton(w)).toBeUndefined()
    expect(w.find('h2').text()).toBe('내 정보')
  })

  it('[3] 성공: 이름·이메일·회사·역할 네 줄이 글자 → 값 순서로 보이고 「정보 수정」이 있다', () => {
    const w = mountCard({ status: 'ready', member: ME })

    const rows = ['name', 'email', 'company', 'role'].map((key) =>
      w.find(`[data-testid="my-info-row-${key}"]`),
    )
    expect(rows.map((r) => [r.find('dt').text(), r.find('dd').text()])).toEqual([
      ['이름', '홍길동'],
      ['이메일', 'hong@example.com'],
      ['회사', '테스트(주)'],
      ['역할', '대표'],
    ])
    expect(w.findAll('dt')).toHaveLength(4)
    expect(editButton(w).exists()).toBe(true)
  })

  it('[5] 역할: MEMBER는 「구성원」, 모르는 값은 코드를 숨기고 「-」', () => {
    const member = mountCard({ status: 'ready', member: { ...ME, role: 'MEMBER' } })
    expect(member.find('[data-testid="my-info-row-role"] dd').text()).toBe('구성원')

    const unknown = mountCard({ status: 'ready', member: { ...ME, role: 'ADMIN' } })
    expect(unknown.find('[data-testid="my-info-row-role"] dd').text()).toBe('-')
    expect(unknown.text()).not.toContain('ADMIN')
  })

  it('[6] 실패: 「내 정보를 불러오지 못했습니다」와 「다시 시도」가 있고 누르면 retry가 한 번 올라온다', async () => {
    const w = mountCard({ status: 'error' })

    expect(w.text()).toContain('내 정보를 불러오지 못했습니다')
    expect(editButton(w)).toBeUndefined()
    await retryButton(w).trigger('click')
    expect(w.emitted('retry')).toHaveLength(1)
  })

  it('[6] 다시 부르는 중(retrying)이면 「다시 시도」를 누를 수 없다', async () => {
    const w = mountCard({ status: 'error', retrying: true })

    expect(w.findComponent(RetryNotice).props('retrying')).toBe(true)
    expect(retryButton(w).attributes('disabled')).toBeDefined()
    await retryButton(w).trigger('click')
    expect(w.emitted('retry')).toBeUndefined()
  })

  it('[9] member가 null이어도 깨지지 않는다', () => {
    const w = mountCard({ status: 'ready', member: null })

    expect(w.findAll('dt')).toHaveLength(4)
    expect(w.find('[data-testid="my-info-row-role"] dd').text()).toBe('-')
  })
})
