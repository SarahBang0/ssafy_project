import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import CompanyProfileForm from '@/components/company/CompanyProfileForm.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/companies')

// FR-MYPAGE-01.29 추가 4: 왼쪽 이름 · 오른쪽 입력칸, 칸 폭은 내용 길이에 맞춘다 (폭 값은 화면 캡처로 확인)
const PROFILE = {
  id: 10,
  name: '테스트(주)',
  businessNo: '1234567890',
  region: '옛날도 옛날시',
  industry: '소프트웨어 개발',
  scale: 'SMALL',
  directProduction: true,
  directProductionItems: '소프트웨어 개발',
  licenses: [],
}

let wrapper
async function mountForm() {
  useAuthStore().setLogin({
    accessToken: 'a',
    member: { id: 1, name: '홍길동', memberType: 'COMPANY', role: 'OWNER', companyId: 10 },
  })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  wrapper = mount(CompanyProfileForm, {
    props: {
      profile: PROFILE,
      regions: [{ name: '경기도', districts: ['수원시'] }],
      regionsPhase: 'ready',
    },
    global: { plugins: [router] },
  })
  await flushPromises()
}
const rowOf = (selector) => wrapper.find(selector).element.closest('.company-form-row')

describe('FR-MYPAGE-01.29 회사 프로필 수정 배치', () => {
  afterEach(() => wrapper?.unmount())

  it('칸마다 이름은 왼쪽 자리, 입력은 오른쪽 자리에 있고 폭 종류가 내용 길이에 맞다', async () => {
    await mountForm()

    const rows = [
      ['#company-name', '회사명 *', 'medium'],
      ['#company-business-no', '사업자번호 (선택)', 'short'],
      ['#company-region-province', '소재 지역', 'full'],
      ['#company-region-district', '소재 지역', 'full'],
      ['#company-industry', '업종', 'medium'],
      ['#company-licenses', '보유 면허', 'wide'],
      ['#company-production-items', '직접생산 품목 (선택)', 'medium'],
    ]
    for (const [input, name, size] of rows) {
      const row = rowOf(input)
      expect(row.querySelector('.company-form-row__name').textContent.trim()).toBe(name)
      expect(row.querySelector(`.company-form-row__field ${input}`)).not.toBeNull()
      expect(row.classList).toContain(`company-form-row--${size}`)
    }
  })

  it('오류 문구는 그 입력칸과 같은 오른쪽 자리, 입력칸 뒤에 있다', async () => {
    await mountForm()
    await wrapper.find('#company-name').setValue('')
    await wrapper.find('#company-business-no').setValue('123')
    await wrapper.find('#company-industry').setValue('가'.repeat(101))
    await wrapper
      .findAll('button')
      .find((b) => b.text() === '저장')
      .trigger('click')

    const errors = [
      ['#company-name', '#company-name-error'],
      ['#company-business-no', '#company-business-no-error'],
      ['#company-region-province', '#company-region-note'],
      ['#company-industry', '#company-industry-error'],
    ]
    for (const [input, error] of errors) {
      const field = rowOf(input).querySelector('.company-form-row__field')
      const message = field.querySelector(error)
      expect(message).not.toBeNull()
      expect(
        field.querySelector(input).compareDocumentPosition(message) &
          Node.DOCUMENT_POSITION_FOLLOWING,
      ).toBeTruthy()
    }
  })
})
