import { ref } from 'vue'
import { defineStore } from 'pinia'

// 토스트 (FR-BID-01.64 4번): show(문구)로 띄우면 3초 뒤 저절로 비운다.
// 떠 있는 동안 새 문구가 오면 문구를 바꾸고 3초를 다시 센다. 그리는 쪽은 UiToast 하나다 (App.vue).
const TOAST_MS = 3000

export const useToastStore = defineStore('toast', () => {
  const message = ref('')
  let timer = null

  function show(text) {
    message.value = text
    clearTimeout(timer)
    timer = setTimeout(() => {
      message.value = ''
      timer = null
    }, TOAST_MS)
  }

  return { message, show }
})
