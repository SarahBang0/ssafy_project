import { onBeforeUnmount, watch } from 'vue'

import { useChatStore } from '@/stores/chat'

// 상세 화면이 챗봇에 「지금 보는 대상」을 알려 준다. source: () => 대상 | null
export function useChatPageTarget(source) {
  const chat = useChatStore()
  watch(
    source,
    (target) => {
      chat.pageTarget = target
    },
    { immediate: true },
  )
  onBeforeUnmount(() => {
    chat.pageTarget = null
  })
}
