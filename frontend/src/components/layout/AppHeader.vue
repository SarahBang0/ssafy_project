<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import chaltteokMark from '@/assets/chaltteok/mark-72.png'
import HeaderSearch from '@/components/layout/HeaderSearch.vue'
import NotificationBell from '@/components/notification/NotificationBell.vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { formatRole } from '@/utils/roleText'

const { mdAndUp, width } = useDisplay()
// 헤더 높이: 1440px 이상 시안 88, 미만 73 (tokens.css --header-h와 같은 값, D-95 2절)
const headerHeight = computed(() => (width.value >= 1440 ? 88 : 73))
const auth = useAuthStore()
const route = useRoute()
const notifications = useNotificationStore()
// 로그아웃하면 안 읽은 수를 비운다 (다음 사람에게 보이지 않게)
watch(
  () => auth.isLoggedIn,
  (loggedIn) => {
    if (!loggedIn) notifications.clear()
  },
)

// 헤더 메뉴 4개 (FR-MYPAGE-01.6, 확정 시안 277:4178, D-94 1절). 로그인 전에도 4개가 보이고, 글자를 누르면 그 묶음 LNB의 첫 화면(`to`)으로 간다.
// 로그인이 필요한 화면은 라우터 가드가 로그인 뒤 돌려보낸다. 메뉴 이름 옆에 작은 ⌄를 둔다 (시안 377:4127 icon/down 12, 디자이너 검수 FR-MYPAGE-01.13).
// 메뉴 패널(A1 펼침)은 아직 없어 누르면 지금처럼 그 묶음 첫 화면으로 간다.
// items는 360px 서랍에 묶음으로 나열된다 (LNB와 같은 항목). bases는 현재 화면이 이 묶음에 속하는지 가르는 주소, except는 묶음에서 뺄 주소다.
// `/me/account`(내 정보) · `/me/notifications`(알림)는 계정 메뉴 쪽이라 「입찰 관리」 강조에서 뺀다. `/me/follows`(관심 기업)는 「우리 회사」 묶음이다.
const menuGroups = [
  {
    title: '공고',
    to: '/bids',
    bases: ['/bids', '/recommended'],
    except: [],
    items: [
      { title: '전체 공고', to: '/bids' },
      { title: '맞춤 공고', to: '/recommended' },
    ],
  },
  {
    title: '입찰 관리',
    to: '/me',
    bases: ['/me', '/plans'],
    except: ['/me/account', '/me/follows', '/me/notifications'],
    items: [
      { title: '입찰 현황', to: '/me' },
      { title: '찜한 공고', to: '/me/watches' },
      { title: '입찰 진행 보드', to: '/plans' },
    ],
  },
  {
    title: '우리 회사',
    to: '/company',
    bases: ['/company', '/me/follows'],
    except: [],
    items: [
      { title: '회사 프로필', to: '/company' },
      { title: '맞춤 조건', to: '/company/conditions' },
      { title: '관심 기업', to: '/me/follows' },
    ],
  },
  // 「커뮤니티」는 게시판 하위 주소(/posts/7 · /posts/new)와 기관 · 회사 화면에서도 강조한다 (FR-BOARD-01.5). 「기관 리뷰」는 게시판 화면 안 탭이다 (D-84 1번).
  {
    title: '커뮤니티',
    to: '/posts',
    bases: ['/posts', '/agencies', '/companies'],
    except: [],
    items: [
      { title: '게시판', to: '/posts' },
      { title: '기관 리뷰', to: '/posts?tab=reviews' },
    ],
  },
]

const isUnder = (path, base) => path === base || path.startsWith(`${base}/`)
const isCurrent = (group) =>
  group.bases.some((base) => isUnder(route.path, base)) &&
  !group.except.some((base) => isUnder(route.path, base))

const router = useRouter()
const drawer = ref(false)
const member = computed(() => auth.member)

// 서랍 항목의 현재 화면 표시. 하위 주소(/plans/1 · /posts/7)는 그 묶음 첫 화면이 아니라 가장 긴 주소가 맞는 항목 하나만 켠다.
// 「기관 리뷰」(/posts?tab=reviews)는 주소가 /posts라 쿼리로 가른다.
function isItemCurrent(group, item) {
  if (!isCurrent(group)) return false
  const reviewTab = route.path === '/posts' && route.query.tab === 'reviews'
  if (item.to === '/posts?tab=reviews') return reviewTab
  if (reviewTab) return false
  const matches = group.items.filter((it) => !it.to.includes('?') && isUnder(route.path, it.to))
  const best = matches.sort((x, y) => y.to.length - x.to.length)[0]
  return best === item
}

// 로그아웃 (FR-USER-02.10). 스토어가 요청 한 번을 보장하고 실패해도 비우므로, 끝나면 홈으로 보낸다.
async function handleLogout() {
  drawer.value = false
  await auth.logout()
  await router.push('/')
}
</script>

<template>
  <!-- 디자인 시안 v2 헤더 377:4127 (FR-MYPAGE-01.9): 흰 바탕 + 아래 선, 본문과 같은 폭(최대 1176 가운데) -->
  <v-app-bar flat color="white" :height="headerHeight" class="app-header">
    <div class="app-header__inner d-flex align-center">
      <router-link to="/" class="app-header__logo text-decoration-none">
        <img :src="chaltteokMark" alt="" class="app-header__mark" />
        입찰떡
      </router-link>

      <v-spacer />

      <!-- 가운데: 메뉴 4개 (로고 ─ spacer ─ nav ─ spacer ─ 오른쪽 묶음). 현재 화면이 속한 메뉴는 굵게 + 아래 굵은 선, aria-current="true" (묶음이라 page가 아니다).
           마우스를 올리면 그 글자만 굵어진다. 선택 밑줄은 청록(#0E8A9C), 글자 사이는 --menu-gap (시안 67) -->
      <nav
        v-if="mdAndUp"
        aria-label="주 메뉴"
        class="app-header__nav d-flex align-center align-self-stretch"
      >
        <router-link v-for="menu in menuGroups" :key="menu.to" :to="menu.to" custom>
          <template #default="{ href, navigate }">
            <v-btn
              :href="href"
              variant="text"
              :ripple="false"
              class="app-header__menu px-0"
              :class="isCurrent(menu) ? 'font-weight-bold app-header__menu--current' : undefined"
              :aria-current="isCurrent(menu) ? 'true' : undefined"
              @click="navigate"
            >
              {{ menu.title }}
              <v-icon
                icon="mdi-chevron-down"
                size="12"
                class="app-header__menu-caret"
                aria-hidden="true"
              />
            </v-btn>
          </template>
        </router-link>
      </nav>

      <v-spacer />

      <!-- 오른쪽 끝: 돋보기 · 알림 종 · 계정(또는 로그인·회원가입). 앱 시작 복구가 끝나기 전에는 로그인 상태 영역만 비운다 -->
      <div class="app-header__end d-flex align-center">
        <HeaderSearch />
        <!-- FR-NOTI-02 알림 종: 돋보기와 계정 사이 (D-80 6번) -->
        <NotificationBell v-if="!auth.isRestoring && auth.isLoggedIn" />
        <template v-if="mdAndUp">
          <template v-if="!auth.isRestoring">
            <v-menu v-if="auth.isLoggedIn" location="bottom end">
              <template #activator="{ props }">
                <v-btn
                  v-bind="props"
                  variant="outlined"
                  class="app-header__account"
                  aria-label="내 계정"
                  title="내 계정"
                >
                  <v-icon icon="mdi-account-outline" class="app-header__account-icon" />
                  <v-icon icon="mdi-chevron-down" class="app-header__account-caret" />
                </v-btn>
              </template>
              <!-- 디자인 시안 v2 A2 377:4052 (FR-USER-02.11): 머리 「이름 · 역할」, 이메일, 회사 화면 링크 -->
              <v-list min-width="240" class="app-header__account-menu">
                <div class="app-header__account-head">
                  <div class="app-header__account-name">
                    {{ member?.name }} · {{ formatRole(member?.role) }}
                  </div>
                  <div class="app-header__account-sub">{{ member?.email }}</div>
                  <router-link
                    v-if="member?.companyId"
                    :to="`/companies/${member.companyId}`"
                    class="app-header__account-sub ui-link d-inline-block"
                  >
                    {{ member?.companyName }} 화면 보기 ›
                  </router-link>
                  <div v-else class="app-header__account-sub">{{ member?.companyName }}</div>
                </div>
                <v-divider />
                <!-- 「알림」은 옆의 종이 맡아 계정 메뉴에 두지 않는다 (디자이너 검수, FR-MYPAGE-01.11) -->
                <v-list-item title="내 정보" to="/me/account" />
                <v-list-item title="로그아웃" @click="handleLogout" />
              </v-list>
            </v-menu>
            <template v-else>
              <v-btn to="/login" variant="text" class="app-header__text-btn">로그인</v-btn>
              <v-btn to="/signup" variant="flat" class="app-header__signup">회원가입</v-btn>
            </template>
          </template>
        </template>
        <v-btn
          v-else
          icon="mdi-menu"
          variant="text"
          aria-label="메뉴 열기"
          @click="drawer = true"
        />
      </div>
    </div>
  </v-app-bar>

  <!-- 360px 서랍 (A1 360): 네 묶음과 그 안 화면, 맨 아래 내 계정(로그인) 또는 로그인 · 회원가입. 묶음 소제목은 눌리지 않는 글자다 -->
  <!-- 대분류는 굵게 · 세부보다 2px 크게 · 옅은 청록 바탕, 세부는 보통 굵기 · 흰 바탕 (디자이너 검수, FR-MYPAGE-01.11) -->
  <v-navigation-drawer v-if="!mdAndUp" v-model="drawer" temporary location="end">
    <v-list nav class="app-drawer">
      <template v-for="group in menuGroups" :key="group.to">
        <v-list-subheader class="app-drawer__group">{{ group.title }}</v-list-subheader>
        <v-list-item
          v-for="item in group.items"
          :key="item.to"
          :to="item.to"
          :title="item.title"
          :active="isItemCurrent(group, item)"
          :aria-current="isItemCurrent(group, item) ? 'page' : undefined"
          @click="drawer = false"
        />
      </template>
      <template v-if="!auth.isRestoring && auth.isLoggedIn">
        <v-divider class="my-2" />
        <v-list-subheader class="app-drawer__group">내 계정</v-list-subheader>
        <!-- 서랍은 폭이 좁아 긴 이메일·회사명은 줄바꿈한다 (PC 계정 메뉴는 메뉴가 넓어져 그대로) -->
        <div class="px-4 py-2" data-testid="drawer-account-info">
          <div class="font-weight-bold text-break">{{ member?.name }}</div>
          <div class="text-body-2 text-break">{{ member?.email }}</div>
          <div class="text-body-2 text-break">{{ member?.companyName }}</div>
        </div>
        <v-list-item to="/me/account" title="내 정보" @click="drawer = false" />
        <v-list-item title="로그아웃" @click="handleLogout" />
      </template>
      <!-- 로그인 전: 로그인 · 회원가입은 앱 시작 복구가 끝난 뒤에만 보인다 -->
      <template v-else-if="!auth.isRestoring">
        <v-divider class="my-2" />
        <v-list-item to="/login" title="로그인" @click="drawer = false" />
        <v-list-item to="/signup" title="회원가입" @click="drawer = false" />
      </template>
    </v-list>
  </v-navigation-drawer>
</template>

<style scoped>
.app-header {
  border-bottom: 1px solid var(--line) !important;
}

.app-header__inner {
  width: 100%;
  height: 100%;
  padding-inline: var(--page-pad);
}

.app-header__logo {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-size: var(--fs-logo);
  font-weight: 700;
  color: var(--ink);
}

/* 찰떡은 「입찰떡」 글자 높이만큼. 그림은 빈 여백을 잘라 둔 것(mark-72.png)이라 높이만 맞추고 폭은 비율대로 */
.app-header__mark {
  display: block;
  height: 1.05em;
  width: auto;
}

.app-header__nav {
  gap: var(--menu-gap);
}

.app-header__menu {
  height: 100%;
  min-width: 0;
  border-radius: 0;
  color: var(--ink);
  font-size: var(--fs-menu);
  font-weight: 500;
  letter-spacing: 0;
}

.app-header__menu-caret {
  margin-left: 5px;
  color: var(--sub);
}

.app-header__menu:hover {
  font-weight: 700;
}

.app-header__menu :deep(.v-btn__overlay) {
  display: none;
}

.app-header__menu--current {
  font-weight: 700;
  box-shadow: inset 0 -2px 0 var(--accent-strong);
}

.app-header__end {
  gap: var(--header-end-gap);
}

.app-header__account-head {
  padding: 12px 16px 14px;
}

.app-header__account-name {
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
}

.app-header__account-sub {
  margin-top: 2px;
  font-size: var(--fs-meta);
  color: var(--sub);
}

.app-header__account-menu :deep(.v-list-item-title) {
  font-size: var(--fs-small);
}

.app-header__account {
  min-width: 0;
  height: var(--account-h);
  padding-inline: 10px;
  gap: 2px;
  color: var(--ink);
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
}

.app-header__account-icon {
  font-size: var(--account-icon);
}

.app-header__account-caret {
  font-size: 14px;
}

.app-header__text-btn {
  color: var(--ink);
}

.app-drawer {
  padding: 0;
}

.app-drawer__group {
  min-height: 0;
  margin: 0;
  padding: 12px 16px !important;
  background: var(--accent-soft);
  color: var(--ink);
  font-size: calc(var(--fs-body) + 2px);
  font-weight: 700;
  opacity: 1;
}

.app-drawer :deep(.v-list-item) {
  margin: 0;
  border-radius: 0;
  background: var(--white);
}

.app-drawer :deep(.v-list-item-title) {
  font-size: var(--fs-body);
  font-weight: 400;
}

.app-header__signup {
  color: var(--white);
  background: var(--ink);
  border-radius: var(--radius-sm);
}
</style>
