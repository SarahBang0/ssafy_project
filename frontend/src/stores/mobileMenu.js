import { ref } from 'vue'
import { defineStore } from 'pinia'

// 960 미만 오른쪽 메뉴가 열려 있는지 (FR-MYPAGE-01.32 1-7). 값은 AppHeader만 바꾸고, 챗봇 · 맨 위로 버튼이 읽어 숨는다.
export const useMobileMenuStore = defineStore('mobileMenu', () => {
  const open = ref(false)
  return { open }
})
