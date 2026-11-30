import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { refresh } from '@/api/auth'

// 인증 스토어 (FR-USER-02.6). Access 토큰은 메모리에만 둔다 (브라우저 저장소 사용 금지).
export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref(null)
  const member = ref(null)
  const isLoggedIn = computed(() => Boolean(accessToken.value))

  // 진행 중·끝난 복구 Promise. state에 두지 않아 devtools 직렬화에 섞이지 않고, 스토어마다 따로 기억된다.
  let restoring = null

  function setLogin(result) {
    accessToken.value = result.accessToken
    member.value = result.member
  }

  function clear() {
    accessToken.value = null
    member.value = null
  }

  // 앱 시작 때 한 번만 재발급을 부르고, 다시 부르면 그 재발급이 끝나기를 기다린다 (Pinia가 반환 Promise를
  // 호출마다 감싸서 같은 객체는 아니다). 실패해도 거부하지 않고 비로그인으로 둔다.
  function restore() {
    if (!restoring) {
      restoring = refresh().then(setLogin).catch(clear)
    }
    return restoring
  }

  return { accessToken, member, isLoggedIn, setLogin, clear, restore }
})
