import { createRouter, createWebHistory } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import BidDetailView from '@/views/BidDetailView.vue'
import BidSearchView from '@/views/BidSearchView.vue'
import CompanyConditionsView from '@/views/CompanyConditionsView.vue'
import CompanyProfileView from '@/views/CompanyProfileView.vue'
import HomeView from '@/views/HomeView.vue'
import LoginView from '@/views/LoginView.vue'
import MyPageView from '@/views/MyPageView.vue'
import NotFoundView from '@/views/NotFoundView.vue'
import PlanBoardView from '@/views/PlanBoardView.vue'
import RecommendedView from '@/views/RecommendedView.vue'
import SignupView from '@/views/SignupView.vue'
import WatchListView from '@/views/WatchListView.vue'
import RecommendedBidsTab from '@/views/recommended/RecommendedBidsTab.vue'
import RecommendedPreSpecsTab from '@/views/recommended/RecommendedPreSpecsTab.vue'

// 앱 시작 때 재발급이 끝나기를 기다리는 전역 가드 (FR-USER-02.6). 보호 화면 판단은 하지 않는다.
export async function waitForAuthRestore() {
  await useAuthStore().restore()
}

const GUEST_ONLY_PATHS = ['/login', '/signup']

// 비로그인은 보호 화면에서 로그인으로, 로그인한 사람은 로그인·가입에서 맞춤 목록으로 보낸다 (FR-USER-02.8).
// redirect가 내부 경로인지는 02.9가 본다.
export function requireAuth(to) {
  const auth = useAuthStore()
  if (!auth.isLoggedIn && to.meta.requiresAuth) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (auth.isLoggedIn && GUEST_ONLY_PATHS.includes(to.path)) {
    return { path: '/recommended' }
  }
  return true
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', name: 'home', component: HomeView },
    // 공고 검색은 로그인 없이 본다 (FR-BID-02.17)
    { path: '/bids', name: 'bids', component: BidSearchView },
    // 공고 상세는 로그인 없이 본다 (FR-BID-03.12)
    { path: '/bids/:bidNo', name: 'bid-detail', component: BidDetailView },
    // 로그인한 사람이 열면 requireAuth가 /recommended로 보낸다 (FR-USER-02.9)
    { path: '/login', name: 'login', component: LoginView },
    // 로그인한 사람이 열면 requireAuth가 /recommended로 보낸다 (FR-USER-01.9)
    { path: '/signup', name: 'signup', component: SignupView },
    // 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/me로 보낸다 (FR-USER-05.7)
    { path: '/me', name: 'me', component: MyPageView, meta: { requiresAuth: true } },
    // 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/watches로 보낸다 (FR-WATCH-03.5)
    { path: '/watches', name: 'watches', component: WatchListView, meta: { requiresAuth: true } },
    // 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/plans로 보낸다 (FR-PLAN-01.7)
    { path: '/plans', name: 'plans', component: PlanBoardView, meta: { requiresAuth: true } },
    // 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/company로 보낸다 (FR-USER-03.11)
    {
      path: '/company',
      name: 'company-profile',
      component: CompanyProfileView,
      meta: { requiresAuth: true },
    },
    // 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/company/conditions로 보낸다 (FR-USER-04.8)
    {
      path: '/company/conditions',
      name: 'company-conditions',
      component: CompanyConditionsView,
      meta: { requiresAuth: true },
    },
    // 로그인한 사람만 본다. 틀 화면 안에 탭 내용 둘이 들어간다. 비로그인은 requireAuth가 /login?redirect=<주소>로 보낸다 (FR-MATCH-01.12)
    {
      path: '/recommended',
      component: RecommendedView,
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          name: 'recommended',
          component: RecommendedBidsTab,
          meta: { requiresAuth: true },
        },
        {
          path: 'pre-specs',
          name: 'recommended-pre-specs',
          component: RecommendedPreSpecsTab,
          meta: { requiresAuth: true },
        },
      ],
    },
    // 없는 주소는 맨 아래에 둔다
    { path: '/:pathMatch(.*)*', name: 'not-found', component: NotFoundView },
  ],
})

// 다른 가드보다 먼저 등록해야 한다
router.beforeEach(waitForAuthRestore)
router.beforeEach(requireAuth)

export default router
