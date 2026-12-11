// FR-USER-07.11 내 정보 역할 줄: 개인 회원은 「개인 회원」
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { describe, expect, it } from 'vitest'

import MyInfoCard from '@/components/mypage/MyInfoCard.vue'
import { useAuthStore } from '@/stores/auth'

describe('MyInfoCard 개인 회원 (FR-USER-07.11)', () => {
  it('[3] 개인 회원이면 역할 줄이 「개인 회원」이다', () => {
    setActivePinia(createPinia())
    useAuthStore().memberType = 'PERSONAL'
    const w = mount(MyInfoCard, {
      props: {
        status: 'ready',
        member: { id: 1, name: '홍길동', email: 'a@b.com', role: 'OWNER' },
      },
    })

    expect(w.find('[data-testid="my-info-row-role"] dd').text()).toBe('개인 회원')
  })
})
