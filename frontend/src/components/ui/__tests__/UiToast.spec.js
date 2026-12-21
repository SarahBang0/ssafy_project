import { describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import UiToast from '@/components/ui/UiToast.vue'
import { useToastStore } from '@/stores/toast'

// FR-BID-01.64 4번: 늘 있는 role="status" 칸 안에 문구가 들어가야 읽기 프로그램이 알린다
describe('UiToast (FR-BID-01.64)', () => {
  it('문구가 없을 때도 role=status 칸이 있고, show한 문구가 그 칸 안에 들어간다', async () => {
    const wrapper = mount(UiToast, { global: { stubs: { Transition: false } } })
    const status = wrapper.find('[role="status"]')

    expect(status.exists()).toBe(true)
    expect(status.text()).toBe('')

    useToastStore().show('맞춤 조건이 저장되었습니다')
    await flushPromises()

    expect(wrapper.find('[role="status"]').text()).toBe('맞춤 조건이 저장되었습니다')
  })
})
