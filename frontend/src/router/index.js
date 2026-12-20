import { createRouter, createWebHistory } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import AgencyDetailView from '@/views/AgencyDetailView.vue'
import NotificationSettingsView from '@/views/NotificationSettingsView.vue'
import NotificationsView from '@/views/NotificationsView.vue'
import PreSpecDetailView from '@/views/PreSpecDetailView.vue'
import BidDetailView from '@/views/BidDetailView.vue'
import BidSearchView from '@/views/BidSearchView.vue'
import CommunityLayout from '@/views/CommunityLayout.vue'
import CompanyConditionsView from '@/views/CompanyConditionsView.vue'
import CompanyProfileView from '@/views/CompanyProfileView.vue'
import CompanyView from '@/views/CompanyView.vue'
import CollectLogsView from '@/views/admin/CollectLogsView.vue'
import CompanyMembersView from '@/views/CompanyMembersView.vue'
import FollowingView from '@/views/FollowingView.vue'
import ForgotPasswordView from '@/views/ForgotPasswordView.vue'
import GoogleCallbackView from '@/views/GoogleCallbackView.vue'
import HomeView from '@/views/HomeView.vue'
import LoginView from '@/views/LoginView.vue'
import MyPageSummaryView from '@/views/MyPageSummaryView.vue'
import MyPageView from '@/views/MyPageView.vue'
import NaverCallbackView from '@/views/NaverCallbackView.vue'
import NotFoundView from '@/views/NotFoundView.vue'
import PlanBoardView from '@/views/PlanBoardView.vue'
import MyActivityView from '@/views/posts/MyActivityView.vue'
import PostDetailView from '@/views/posts/PostDetailView.vue'
import PostEditView from '@/views/posts/PostEditView.vue'
import PostListView from '@/views/posts/PostListView.vue'
import PostNewView from '@/views/posts/PostNewView.vue'
import RecommendedView from '@/views/RecommendedView.vue'
import ResetPasswordView from '@/views/ResetPasswordView.vue'
import SignupView from '@/views/SignupView.vue'
import WatchListView from '@/views/WatchListView.vue'
import RecommendedBidsTab from '@/views/recommended/RecommendedBidsTab.vue'
import RecommendedPreSpecsTab from '@/views/recommended/RecommendedPreSpecsTab.vue'

// 앱 시작 때 재발급이 끝나기를 기다리는 전역 가드 (FR-USER-02.6). 보호 화면 판단은 하지 않는다.
export async function waitForAuthRestore() {
  await useAuthStore().restore()
}

// 구글 · 네이버 로그인 돌아오는 화면도 로그인하지 않은 사람만 쓴다 (FR-USER-10.8)
const GUEST_ONLY_PATHS = ['/login', '/signup', '/auth/google/callback', '/auth/naver/callback']

// 비로그인은 보호 화면에서 로그인으로, 로그인한 사람은 로그인·가입에서 로그인 메인 /로 보낸다 (FR-USER-02.8, D-93).
// redirect가 내부 경로인지는 02.9가 본다.
export function requireAuth(to) {
  const auth = useAuthStore()
  if (!auth.isLoggedIn && to.meta.requiresAuth) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (auth.isLoggedIn && GUEST_ONLY_PATHS.includes(to.path)) {
    return { path: '/' }
  }
  return true
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  // 화면을 옮기면 맨 위에서 연다. 뒤로·앞으로 가기는 저장된 위치, 해시는 그 요소, 같은 경로(쪽 · 쿼리만 바뀜)는 위치 유지 (BUG-1552)
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.hash) return { el: to.hash }
    if (to.path === from.path) return false
    return { top: 0 }
  },
  // meta.section: 그 화면을 묶음 머리띠 + LNB 틀(SectionShell)에 넣는다. 값은 utils/sectionNav.js의 키 (FR-MYPAGE-01.7)
  routes: [
    { path: '/', name: 'home', component: HomeView },
    // 공고 검색은 로그인 없이 본다 (FR-BID-02.17)
    { path: '/bids', name: 'bids', component: BidSearchView, meta: { section: 'bids' } },
    // 공고 상세는 로그인 없이 본다 (FR-BID-03.12)
    { path: '/bids/:bidNo', name: 'bid-detail', component: BidDetailView },
    // 로그인한 사람이 열면 requireAuth가 /로 보낸다 (D-93) (FR-USER-02.9)
    { path: '/login', name: 'login', component: LoginView },
    // 로그인한 사람이 열면 requireAuth가 /로 보낸다 (D-93) (FR-USER-01.9)
    { path: '/signup', name: 'signup', component: SignupView },
    // 비밀번호 찾기. 로그인한 사람도 연다 (GUEST_ONLY_PATHS에 넣지 않는다, FR-USER-08.7)
    { path: '/forgot-password', name: 'forgot-password', component: ForgotPasswordView },
    // 구글 로그인에서 돌아오는 화면. 로그인 없이 연다 (FR-USER-10.8)
    { path: '/auth/google/callback', name: 'google-callback', component: GoogleCallbackView },
    // 네이버 로그인에서 돌아오는 화면. 구글과 같이 로그인 없이 연다 (FR-USER-10.18)
    { path: '/auth/naver/callback', name: 'naver-callback', component: NaverCallbackView },
    // 새 비밀번호 (메일 링크). 로그인한 사람도 연다 (FR-USER-08.8)
    { path: '/reset-password', name: 'reset-password', component: ResetPasswordView },
    // 입찰 관리 요약 틀. 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/me로 보낸다 (FR-MYPAGE-01.1)
    {
      path: '/me',
      name: 'me',
      component: MyPageSummaryView,
      meta: { requiresAuth: true, section: 'manage' },
    },
    // 내 정보(기존 마이페이지 카드). 비로그인은 /login?redirect=/me/account로 보낸다 (FR-MYPAGE-01.1, FR-USER-05.7)
    {
      path: '/me/account',
      name: 'me-account',
      component: MyPageView,
      meta: { requiresAuth: true, section: 'mypage' },
    },
    // 찜한 공고. 이름 watches는 쪽 이동·쪽 초과 보정이 쓰므로 그대로 둔다. 비로그인은 /login?redirect=/me/watches로 보낸다 (FR-MYPAGE-01.1, FR-WATCH-03.5)
    {
      path: '/me/watches',
      name: 'watches',
      component: WatchListView,
      meta: { requiresAuth: true, section: 'manage' },
    },
    // 옛 주소. 문자열 redirect라 쪽 번호(query)가 그대로 따라가고, 로그인 판단은 넘긴 뒤 주소로 한다 (FR-MYPAGE-01.1)
    { path: '/watches', redirect: '/me/watches' },
    // 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/plans로 보낸다 (FR-PLAN-01.7)
    {
      path: '/plans',
      name: 'plans',
      component: PlanBoardView,
      meta: { requiresAuth: true, section: 'manage' },
    },
    // 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/company로 보낸다 (FR-USER-03.11)
    {
      path: '/company',
      name: 'company-profile',
      component: CompanyProfileView,
      meta: { requiresAuth: true, section: 'company' },
    },
    // 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/company/conditions로 보낸다 (FR-USER-04.8)
    {
      path: '/company/conditions',
      name: 'company-conditions',
      component: CompanyConditionsView,
      meta: { requiresAuth: true, section: 'company' },
    },
    // 로그인한 사람만 본다. 비로그인은 requireAuth가 /login?redirect=/company/members로 보낸다 (FR-USER-07.22)
    {
      path: '/company/members',
      name: 'company-members',
      component: CompanyMembersView,
      meta: { requiresAuth: true, section: 'company' },
    },
    // 로그인한 사람만 본다. 틀 화면 안에 탭 내용 둘이 들어간다. 비로그인은 requireAuth가 /login?redirect=<주소>로 보낸다 (FR-MATCH-01.12)
    {
      path: '/recommended',
      component: RecommendedView,
      meta: { requiresAuth: true, section: 'bids' },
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
    // 커뮤니티 틀(LNB·위쪽 탭·경로 줄). 목록·글 보기는 로그인 없이 보고, 글쓰기·글 수정은 로그인이 필요하다 (FR-BOARD-01.6).
    // 비로그인은 requireAuth가 /login?redirect=/posts/new 로 보낸다 (to.meta는 부모·자식 meta를 합친 값).
    // 목록(02.4)·글 보기(01.7)·글쓰기(01.9)·글 수정(01.10)은 모두 진짜 화면이다.
    // :postId는 숫자만 받아 /posts/abc는 아래 not-found로 간다.
    {
      path: '/posts',
      component: CommunityLayout,
      children: [
        { path: '', name: 'posts', component: PostListView },
        // 내 활동 (FR-MYPAGE-02.4). 비로그인은 requireAuth가 /login?redirect=/posts/mine 으로 보낸다. :postId는 숫자만이라 mine과 겹치지 않는다.
        {
          path: 'mine',
          name: 'my-activity',
          component: MyActivityView,
          meta: { requiresAuth: true },
        },
        { path: ':postId(\\d+)', name: 'post-detail', component: PostDetailView },
        {
          path: 'new',
          name: 'post-new',
          component: PostNewView,
          meta: { requiresAuth: true },
        },
        {
          path: ':postId(\\d+)/edit',
          name: 'post-edit',
          component: PostEditView,
          meta: { requiresAuth: true },
        },
      ],
    },
    // 기관 상세는 로그인 없이 본다 (FR-REVIEW-01)
    { path: '/agencies/:agencyCode', name: 'agency-detail', component: AgencyDetailView },
    // 회사 화면과 관심 기업 (FR-FOLLOW-01)
    { path: '/companies/:companyId(\\d+)', name: 'company-view', component: CompanyView },
    {
      path: '/me/follows',
      name: 'follows',
      component: FollowingView,
      meta: { requiresAuth: true, section: 'company' },
    },
    // 사전규격 상세는 로그인 없이 본다 (FR-PRESPEC-01)
    { path: '/pre-specs/:preSpecNo', name: 'pre-spec-detail', component: PreSpecDetailView },
    // 알림함 (FR-NOTI-02)
    {
      path: '/me/notifications',
      name: 'notifications',
      component: NotificationsView,
      meta: { requiresAuth: true, section: 'mypage' },
    },
    // 알림 설정 (FR-NOTI-04.5)
    {
      path: '/me/notifications/settings',
      name: 'notification-settings',
      component: NotificationSettingsView,
      meta: { requiresAuth: true, section: 'mypage' },
    },
    // 수집 이력 (관리자). 비로그인은 로그인으로, 관리자가 아니면 화면이 「볼 수 있는 권한이 없습니다」를 보인다 (FR-ADMIN-01.4)
    {
      path: '/admin/collect-logs',
      name: 'collect-logs',
      component: CollectLogsView,
      meta: { requiresAuth: true },
    },
    // 없는 주소는 맨 아래에 둔다
    { path: '/:pathMatch(.*)*', name: 'not-found', component: NotFoundView },
  ],
})

// 다른 가드보다 먼저 등록해야 한다
router.beforeEach(waitForAuthRestore)
router.beforeEach(requireAuth)

export default router
