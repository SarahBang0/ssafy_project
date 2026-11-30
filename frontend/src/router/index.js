import { createRouter, createWebHistory } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import HomeView from '@/views/HomeView.vue'
import NotFoundView from '@/views/NotFoundView.vue'

// 앱 시작 때 재발급이 끝나기를 기다리는 전역 가드 (FR-USER-02.6). 보호 화면 판단은 하지 않는다.
export async function waitForAuthRestore() {
  await useAuthStore().restore()
}

// 보호 화면·로그인 화면 판단 가드 (FR-USER-02.8). 껍데기: 아직 아무것도 판단하지 않는다.
export function requireAuth() {
  return true
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', name: 'home', component: HomeView },
    // 없는 주소는 맨 아래에 둔다
    { path: '/:pathMatch(.*)*', name: 'not-found', component: NotFoundView },
  ],
})

// 다른 가드보다 먼저 등록해야 한다
router.beforeEach(waitForAuthRestore)
router.beforeEach(requireAuth)

export default router
