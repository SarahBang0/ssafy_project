import { defineStore } from 'pinia'

// 인증 스토어 (FR-USER-02.6). 빈 껍데기: 로직은 Green 단계에서 넣는다.
export const useAuthStore = defineStore('auth', {
  state: () => ({
    accessToken: null,
    member: null,
  }),
  getters: {
    isLoggedIn: () => false,
  },
  actions: {
    setLogin() {},
    clear() {},
    restore() {},
  },
})
