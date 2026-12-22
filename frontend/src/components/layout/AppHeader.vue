<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import chaltteokMark from '@/assets/chaltteok/mark-72.png'
import HeaderSearch from '@/components/layout/HeaderSearch.vue'
import NotificationBell from '@/components/notification/NotificationBell.vue'
import UiButton from '@/components/ui/UiButton.vue'
import { useHeaderPop } from '@/composables/useHeaderPop'
import { useAuthStore } from '@/stores/auth'
import { useMobileMenuStore } from '@/stores/mobileMenu'
import { useNotificationStore } from '@/stores/notifications'
import { companyMenuNames, COMPANY_MEMBERS_ITEM, showCompanyMembers } from '@/utils/memberMenu'
import { formatRole } from '@/utils/roleText'
import { ChevronDown, Menu, User, X } from '@lucide/vue'

const { mdAndUp } = useDisplay()
const { headerHeight, popOffset } = useHeaderPop()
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
// 로그인이 필요한 화면은 라우터 가드가 로그인 뒤 돌려보낸다. 메뉴 이름 옆 작은 ⌄(시안 377:4127 icon/down 12)는
// 하위 메뉴 패널(A1 펼침 377:3994)을 여는 버튼이다 (FR-MYPAGE-01.16 2번).
// items는 360px 서랍에 묶음으로 나열된다 (LNB와 같은 항목). bases는 현재 화면이 이 묶음에 속하는지 가르는 주소, except는 묶음에서 뺄 주소다.
// `/me/account`(내 정보) · `/me/notifications`(알림)는 계정 메뉴 쪽이라 「입찰 관리」 강조에서 뺀다. `/me/follows`(관심 기업)는 「우리 회사」 묶음이다.
const MENU_GROUPS = [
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

// 「우리 회사」 묶음은 개인 회원이면 「내 조건」 · 첫 항목 「내 프로필」이다. 회원 종류를 받기 전(pending)에는
// 기업 이름으로 자리만 잡고 글자를 가린다 (FR-USER-07.11, 가리는 줄은 class app-header__name--pending).
const menuGroups = computed(() => {
  const names = companyMenuNames(auth)
  const members = showCompanyMembers(auth)
  return MENU_GROUPS.map((group) =>
    group.to === '/posts'
      ? // BUG-1735: 「내 활동」은 로그인했을 때만 「기관 리뷰」 다음에 (CommunityLayout과 같은 규칙)
        auth.isLoggedIn
        ? { ...group, items: [...group.items, { title: '내 활동', to: '/posts/mine' }] }
        : group
      : group.to !== '/company'
        ? group
        : {
            ...group,
            title: names.title,
            pending: names.pending,
            items: [
              ...group.items.map((item) =>
                item.to === '/company'
                  ? { ...item, title: names.profile, pending: names.pending }
                  : item,
              ),
              // FR-USER-07.22: 기업 회원에게만 「관심 기업」 다음에 「회사 구성원」 (받기 전에는 자리도 없다)
              ...(members ? [COMPANY_MEMBERS_ITEM] : []),
            ],
          },
  )
})
const pendingClass = (entry) => (entry.pending ? 'app-header__name--pending' : undefined)

const isUnder = (path, base) => path === base || path.startsWith(`${base}/`)
const isCurrent = (group) =>
  group.bases.some((base) => isUnder(route.path, base)) &&
  !group.except.some((base) => isUnder(route.path, base))

const router = useRouter()
const drawer = ref(false)
const member = computed(() => auth.member)
const isAdmin = computed(() => auth.member?.admin === true)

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

// FR-MYPAGE-01.16 2번 하위 메뉴 패널 (PC만, 시안 A1 377:3994): 헤더 바로 아래 화면 폭 띠에 네 묶음을 열로 보인다.
// 메뉴 이름 · ⌄에 마우스를 올리면 80ms 뒤 열리고(이미 열려 있으면 바로 바뀐다) 메뉴 · 패널 밖으로 나가면 150ms 뒤 닫힌다 (FR-BID-01.20 A9). ⌄는 누를 때마다 열고 닫는다.
// 키보드로 ⌄를 열면(Enter · Space) 그 묶음의 첫 링크로 초점이 가고, Esc는 닫고 초점을 ⌄로 돌린다.
// 초점이 메뉴 · 패널 밖으로 나가거나 화면이 바뀌면 닫힌다. 패널 링크는 서랍과 같은 항목(지금 있는 화면)뿐이다.
const openIndex = ref(null)
const navEl = ref(null)
const menuEls = ref([])
const toggleEls = ref([])
const panelCols = ref([])
// FR-BID-01.65 1-1: 열 가운데를 그 메뉴(이름 + ⌄) 가운데에 맞춘다. 열 폭 = 이웃 메뉴 가운데까지 거리 중 짧은 쪽(양 끝은 이웃 하나),
// 그러면 열이 서로 겹치지 않는다. 열 사이 틈(gaps)은 흰 바탕. 재지 못하면(첫 그림 전, 모든 값 0) 간격 없이 나란히 둔다.
const colLayout = ref({ start: 0, widths: [], gaps: [] })
const PANEL_ID = 'app-header-menu-panel'
const OPEN_DELAY_MS = 80
const CLOSE_DELAY_MS = 150
let openTimer = null
let closeTimer = null

function measurePanel() {
  const nav = navEl.value
  if (!nav) return
  const base = nav.closest('.v-toolbar__content') ?? nav
  const baseLeft = base.getBoundingClientRect().left
  const centers = menuEls.value.map((el) => {
    const rect = (el.closest('.app-header__menu-item') ?? el).getBoundingClientRect()
    return rect.left - baseLeft + rect.width / 2
  })
  if (centers.length < 2 || centers.every((center) => center === 0)) {
    colLayout.value = { start: 0, widths: [], gaps: [] }
    return
  }
  const widths = centers.map((center, i) =>
    Math.min(
      ...[centers[i - 1], centers[i + 1]]
        .filter((other) => other !== undefined)
        .map((other) => Math.abs(center - other)),
    ),
  )
  const lefts = centers.map((center, i) => center - widths[i] / 2)
  colLayout.value = {
    start: Math.max(lefts[0], 0),
    widths,
    gaps: lefts.map((left, i) =>
      i === 0 ? 0 : Math.max(left - (lefts[i - 1] + widths[i - 1]), 0),
    ),
  }
}
const colStyle = (index) => {
  const width = colLayout.value.widths[index]
  if (!width) return undefined
  return { width: `${width}px`, minWidth: '0', marginLeft: `${colLayout.value.gaps[index]}px` }
}

function openPanel(index) {
  clearTimeout(openTimer)
  clearTimeout(closeTimer)
  if (openIndex.value === null) measurePanel()
  openIndex.value = index
}
function closePanel() {
  clearTimeout(openTimer)
  clearTimeout(closeTimer)
  openIndex.value = null
}
// 마우스를 올렸을 때: 닫혀 있으면 잠깐(80ms) 기다렸다 연다 (스쳐 지나가기만 하면 열리지 않게). 열려 있으면 바로 그 묶음으로 바꾼다.
function hoverOpen(index) {
  if (openIndex.value !== null) return openPanel(index)
  clearTimeout(openTimer)
  clearTimeout(closeTimer)
  openTimer = setTimeout(() => openPanel(index), OPEN_DELAY_MS)
}
// 마우스가 메뉴에서 패널로 옮겨 가는 사이 닫히지 않게 조금 기다린다
function scheduleClose() {
  clearTimeout(openTimer)
  clearTimeout(closeTimer)
  closeTimer = setTimeout(closePanel, CLOSE_DELAY_MS)
}
async function onToggle(index, event) {
  if (openIndex.value === index) {
    closePanel()
    return
  }
  openPanel(index)
  // 키보드(Enter · Space)로 누른 클릭은 detail이 0이다: 그 묶음의 첫 링크로 초점을 옮긴다
  if (event?.detail === 0) {
    await nextTick()
    panelCols.value[index]?.querySelector('a')?.focus()
  }
}
function onNavKeydown(event) {
  if (event.key !== 'Escape' || openIndex.value === null) return
  const index = openIndex.value
  closePanel()
  toggleEls.value[index]?.focus()
}
function onNavFocusout(event) {
  if (openIndex.value === null) return
  if (navEl.value?.contains(event.relatedTarget)) return
  closePanel()
}
watch(
  () => route.fullPath,
  () => closePanel(),
)
watch(mdAndUp, (pc) => {
  if (!pc) closePanel()
  // FR-MYPAGE-01.32: 960 이상으로 넓어지면 서랍은 사라지므로 닫아 둔다 (다시 좁혀도 저절로 열리지 않게)
  else drawer.value = false
})

// FR-MYPAGE-01.32 1-7 · 1-8: 960 미만 오른쪽 메뉴. 열려 있는 동안 챗봇 · 맨 위로가 숨도록 스토어에 알리고, Esc로 닫는다
// (Vuetify 서랍에는 Esc 처리가 없다)
const DRAWER_ID = 'app-header-drawer'
const mobileMenu = useMobileMenuStore()
const menuButton = ref(null)
function onDrawerKeydown(event) {
  if (event.key !== 'Escape' || event.defaultPrevented) return
  // 위에 검색 · 알림 창이 열려 있으면 Esc는 그 창의 것이다
  if (document.querySelector('.v-overlay--active:not(.v-tooltip):not(.v-snackbar)')) return
  drawer.value = false
  menuButton.value?.$el.focus()
}
watch(
  () => drawer.value && !mdAndUp.value,
  (open) => {
    mobileMenu.open = open
    if (open) window.addEventListener('keydown', onDrawerKeydown)
    else window.removeEventListener('keydown', onDrawerKeydown)
  },
  { immediate: true },
)
onBeforeUnmount(() => {
  mobileMenu.open = false
  window.removeEventListener('keydown', onDrawerKeydown)
})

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
           마우스를 올리면 그 글자만 굵어진다. 현재 메뉴 밑줄은 칸(이름 + ⌄) 폭의 --accent-deep (FR-MYPAGE-01.33), 글자 사이는 --menu-gap (시안 67) -->
      <!-- 하위 메뉴 패널 (FR-MYPAGE-01.16 2번, A1 377:3994): 메뉴 이름 링크 + ⌄ 버튼. 패널은 nav 안에 두어 Tab 순서가 메뉴 뒤로 이어진다 -->
      <nav
        v-if="mdAndUp"
        ref="navEl"
        aria-label="주 메뉴"
        class="app-header__nav d-flex align-center align-self-stretch"
        @mouseleave="scheduleClose"
        @keydown="onNavKeydown"
        @focusout="onNavFocusout"
      >
        <div
          v-for="(menu, index) in menuGroups"
          :key="menu.to"
          class="app-header__menu-item d-flex align-center align-self-stretch"
          :class="{
            'app-header__menu-item--open': openIndex === index,
            'app-header__menu-item--current': isCurrent(menu),
          }"
          @mouseenter="hoverOpen(index)"
          @focusin="openIndex !== null && openPanel(index)"
        >
          <router-link :to="menu.to" custom>
            <template #default="{ href, navigate }">
              <v-btn
                :ref="(el) => (menuEls[index] = el?.$el ?? el)"
                :href="href"
                variant="text"
                :ripple="false"
                class="app-header__menu px-0"
                :class="isCurrent(menu) ? 'font-weight-bold app-header__menu--current' : undefined"
                :aria-current="isCurrent(menu) ? 'true' : undefined"
                @click="navigate"
              >
                <span :class="pendingClass(menu)">{{ menu.title }}</span>
              </v-btn>
            </template>
          </router-link>
          <button
            :ref="(el) => (toggleEls[index] = el)"
            type="button"
            class="app-header__menu-toggle"
            :aria-label="`${menu.title} 하위 메뉴`"
            :aria-expanded="openIndex === index ? 'true' : 'false'"
            :aria-controls="PANEL_ID"
            @click="onToggle(index, $event)"
          >
            <v-icon :icon="ChevronDown" size="12" aria-hidden="true" />
          </button>
        </div>
        <Transition name="app-header-panel">
          <div
            v-if="openIndex !== null"
            :id="PANEL_ID"
            class="app-header__panel"
            data-testid="header-menu-panel"
            @mouseenter="openPanel(openIndex)"
          >
            <div class="app-header__panel-inner" :style="{ paddingLeft: `${colLayout.start}px` }">
              <div
                v-for="(group, index) in menuGroups"
                :key="group.to"
                :ref="(el) => (panelCols[index] = el)"
                class="app-header__panel-col"
                :class="{ 'app-header__panel-col--open': openIndex === index }"
                :style="colStyle(index)"
                :data-testid="`header-panel-col-${index}`"
                @mouseenter="openPanel(index)"
                @focusin="openPanel(index)"
              >
                <!-- FR-BID-01.44 1: 칸 제목 줄은 없앤다(위 메뉴 이름과 겹침). 읽기 프로그램용 이름은 목록 aria-label로 남긴다.
                     회원 종류를 받기 전(pending)에는 이름을 확정하지 않으므로 목록 이름도 비운다 (FR-USER-07.11) -->
                <ul
                  class="app-header__panel-list"
                  :aria-label="group.pending ? undefined : group.title"
                >
                  <li v-for="(item, itemIndex) in group.items" :key="item.to">
                    <router-link
                      :to="item.to"
                      class="app-header__panel-link"
                      :data-label="item.title"
                      :class="[
                        {
                          'app-header__panel-link--first': itemIndex === 0,
                          'app-header__panel-link--current': isItemCurrent(group, item),
                        },
                        pendingClass(item),
                      ]"
                      :aria-current="isItemCurrent(group, item) ? 'page' : undefined"
                      @click="closePanel"
                      >{{ item.title }}</router-link
                    >
                  </li>
                </ul>
              </div>
            </div>
          </div>
        </Transition>
      </nav>

      <v-spacer />

      <!-- 오른쪽 끝: 돋보기 · 알림 종 · 계정(또는 로그인·회원가입). 앱 시작 복구가 끝나기 전에는 로그인 상태 영역만 비운다 -->
      <div class="app-header__end d-flex align-center">
        <HeaderSearch />
        <!-- FR-NOTI-02 알림 종: 돋보기와 계정 사이 (D-80 6번) -->
        <NotificationBell v-if="!auth.isRestoring && auth.isLoggedIn" />
        <template v-if="mdAndUp">
          <template v-if="!auth.isRestoring">
            <!-- FR-REVIEW-06.6 9: 헤더 아래 끝에서 12px (돋보기 · 알림 창과 같음) -->
            <v-menu
              v-if="auth.isLoggedIn"
              location="bottom end"
              :offset="popOffset"
              transition="header-pop"
              content-class="app-header__account-overlay"
            >
              <template #activator="{ props }">
                <v-btn
                  v-bind="props"
                  icon
                  variant="text"
                  class="ui-icon-hover"
                  aria-label="내 계정"
                  title="내 계정"
                >
                  <v-icon :icon="User" size="24" />
                </v-btn>
              </template>
              <!-- 디자인 시안 v2 A2 377:4052 (FR-USER-02.11): 머리 「이름 · 역할」, 이메일, 회사 화면 링크 -->
              <v-list width="260" class="app-header__account-menu">
                <!-- FR-BID-01.43 Z0-5: 「내 정보」가 맨 위 첫 줄 (이름 · 이메일 머리보다 위) -->
                <v-list-item title="내 정보" to="/me/account" />
                <v-divider />
                <div class="app-header__account-head">
                  <div class="app-header__account-name">
                    {{ member?.name }} · {{ formatRole(member?.role, auth.memberType) }}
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
                <!-- 관리자만 「수집 이력」 (FR-ADMIN-01.4). 막는 것은 서버 403이고 이 값은 메뉴를 보일지만 정한다 -->
                <v-list-item v-if="isAdmin" title="수집 이력" to="/admin/collect-logs" />
                <v-list-item title="로그아웃" @click="handleLogout" />
              </v-list>
            </v-menu>
            <template v-else>
              <v-btn to="/login" variant="text" class="app-header__text-btn">로그인</v-btn>
              <v-btn to="/signup" variant="flat" class="app-header__signup">회원가입</v-btn>
            </template>
          </template>
        </template>
        <!-- FR-MYPAGE-01.32 1-7: 버튼 하나를 그대로 두고 그림 · 이름만 바꾼다 (초점이 남는 곳이 바뀌지 않게) -->
        <v-btn
          v-else
          ref="menuButton"
          icon
          variant="text"
          class="ui-header-icon"
          :aria-label="drawer ? '메뉴 닫기' : '메뉴 열기'"
          :aria-expanded="drawer ? 'true' : 'false'"
          :aria-controls="DRAWER_ID"
          @click="drawer = !drawer"
        >
          <v-icon :icon="drawer ? X : Menu" size="24" />
        </v-btn>
      </div>
    </div>
  </v-app-bar>

  <!-- 960 미만 오른쪽 메뉴 (FR-MYPAGE-01.32): 내 계정(로그인) 또는 로그인 · 회원가입 → 네 묶음과 그 안 화면 → 로그아웃.
       묶음 소제목은 눌리지 않는 글자다. 앱 시작 복구가 끝나기 전에는 위 칸과 로그아웃을 두지 않는다 -->
  <v-navigation-drawer
    v-if="!mdAndUp"
    :id="DRAWER_ID"
    v-model="drawer"
    temporary
    location="end"
    width="300"
    class="app-drawer-panel"
  >
    <v-list class="app-drawer">
      <template v-if="!auth.isRestoring">
        <div class="app-drawer__top">
          <!-- 서랍은 폭이 좁아 긴 이메일·회사명은 줄바꿈한다 (PC 계정 메뉴는 메뉴가 넓어져 그대로) -->
          <div v-if="auth.isLoggedIn" data-testid="drawer-account-info">
            <div class="app-drawer__name text-break">{{ member?.name }}</div>
            <div v-if="member?.companyName" class="app-drawer__sub text-break">
              {{ member.companyName }}
            </div>
            <div class="app-drawer__sub text-break">{{ member?.email }}</div>
          </div>
          <div v-else class="app-drawer__guest">
            <UiButton variant="line" to="/login" @click="drawer = false">로그인</UiButton>
            <UiButton variant="primary" to="/signup" @click="drawer = false">회원가입</UiButton>
          </div>
        </div>
        <template v-if="auth.isLoggedIn">
          <v-list-item
            to="/me/account"
            title="내 정보"
            :active="route.path === '/me/account'"
            :aria-current="route.path === '/me/account' ? 'page' : undefined"
            @click="drawer = false"
          />
          <v-list-item
            v-if="isAdmin"
            to="/admin/collect-logs"
            title="수집 이력"
            :active="route.path === '/admin/collect-logs'"
            :aria-current="route.path === '/admin/collect-logs' ? 'page' : undefined"
            @click="drawer = false"
          />
        </template>
      </template>
      <template v-for="(group, index) in menuGroups" :key="group.to">
        <v-divider v-if="index > 0 || !auth.isRestoring" class="app-drawer__divider" />
        <v-list-subheader class="app-drawer__group" :class="pendingClass(group)">{{
          group.title
        }}</v-list-subheader>
        <div class="app-drawer__items">
          <v-list-item
            v-for="item in group.items"
            :key="item.to"
            :to="item.to"
            :title="item.title"
            :class="pendingClass(item)"
            :active="isItemCurrent(group, item)"
            :aria-current="isItemCurrent(group, item) ? 'page' : undefined"
            @click="drawer = false"
          />
        </div>
      </template>
      <template v-if="!auth.isRestoring && auth.isLoggedIn">
        <v-divider class="app-drawer__divider" />
        <v-list-item class="app-drawer__logout" title="로그아웃" @click="handleLogout" />
      </template>
    </v-list>
  </v-navigation-drawer>
</template>

<style scoped>
.app-header {
  /* FR-BID-01.32 1(D1): 회색 아래 선 대신 늘 연한 청록 그림자 */
  box-shadow: var(--shadow-header) !important;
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
  /* FR-BID-01.20 A2: 메뉴 굵기는 늘 600 (현재 화면 · 마우스 올림도 같다. Vuetify font-weight-bold의 !important를 이긴다) */
  font-weight: 600 !important;
  letter-spacing: 0;
}

.app-header__menu-item {
  position: relative;
  gap: 2px;
}

/* FR-BID-01.65 1-3: 열린 메뉴(마우스 · 키보드 초점 · ⌄ 클릭) 아래 끝, 헤더 아래 경계에 메뉴 폭(이름 + ⌄) 전체의 둥근 청록 선 3px.
   펼침 패널이 위에서 8px 내려오는 동안에도 가려지지 않게 위에 그린다. 160ms (동작 줄이기면 움직임 없이 바로).
   현재 화면 메뉴(.app-header__menu-item--current)도 이 선 하나를 늘 --accent-deep으로 보인다 (FR-MYPAGE-01.33) */
.app-header__menu-item::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 3px;
  border-radius: 999px;
  background: var(--accent);
  opacity: 0;
  transform: scaleX(0.6);
  transition:
    opacity 160ms var(--ease-menu),
    transform 160ms var(--ease-menu);
  pointer-events: none;
}

.app-header__menu-item--open {
  z-index: 2;
}

.app-header__menu-item--open::after {
  opacity: 1;
  transform: scaleX(1);
}

/* 올리거나 초점이 와도(--open) 색과 길이가 그대로다 */
.app-header__menu-item--current::after {
  background: var(--accent-deep);
  opacity: 1;
  transform: scaleX(1);
}

@media (prefers-reduced-motion: reduce) {
  .app-header__menu-item::after {
    transition: none;
    transform: none;
  }
}

/* ⌄ 버튼: 글자 옆 작은 누름 칸 (시안 icon/down 12) */
.app-header__menu-toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 24px;
  padding: 0;
  border: 0;
  border-radius: var(--radius-sm);
  background: none;
  /* FR-BID-01.20 A2: 화살표 색은 메뉴 글자 색(.app-header__menu)과 같다 */
  color: var(--ink);
  cursor: pointer;
}

.app-header__menu-toggle:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

/* FR-BID-01.65 6: 계정 메뉴 상자는 알림 창(.noti-panel)과 같은 모양(모서리 --radius-md · --shadow-float, 폭 260은 v-list).
   Vuetify 메뉴 기본 모서리 4px · 그림자가 겹쳐 두 겹이 되지 않게 바깥 겹은 비운다. 메뉴는 body로 옮겨 그려져 scoped가 닿지 않는다 */
:global(.v-menu > .v-overlay__content.app-header__account-overlay) {
  border-radius: var(--radius-md);
  box-shadow: none;
}

/* 전역 vuetify-theme.css의 같은 강도 규칙은 나중에 들어오는 Vuetify VMenu.css 기본 그림자에 져서, 클래스 하나 더 높여 --shadow-float를 준다 */
:global(.v-menu > .v-overlay__content.app-header__account-overlay > .v-list) {
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-float);
}

/* 앱 바 안쪽 칸은 넘치는 것을 자르므로, 헤더 아래로 내려오는 패널이 보이게 푼다 */
.app-header :deep(.v-toolbar__content) {
  overflow: visible;
}

.app-header__panel {
  position: absolute;
  top: 100%;
  left: 0;
  right: 0;
  /* FR-BID-01.32 1(D1): 펼친 메뉴는 흰 바탕 + 아래 연한 청록 그림자 (01.20 A10의 청록 바탕을 바꿈) */
  background: var(--white);
  box-shadow: var(--shadow-header-panel);
}

/* FR-BID-01.20 A9: 열릴 때 opacity 0→1 + 위에서 8px 내려옴 220ms, 닫힐 때 160ms (같은 곡선).
   높이는 움직이지 않는다. 움직임 줄이기를 고른 사용자는 opacity만 */
.app-header-panel-enter-active {
  transition:
    opacity 220ms var(--ease-menu),
    transform 220ms var(--ease-menu);
}

.app-header-panel-leave-active {
  transition:
    opacity 160ms var(--ease-menu),
    transform 160ms var(--ease-menu);
}

.app-header-panel-enter-from,
.app-header-panel-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

@media (prefers-reduced-motion: reduce) {
  .app-header-panel-enter-from,
  .app-header-panel-leave-to {
    transform: none;
  }
}

.app-header__panel-inner {
  display: flex;
  align-items: stretch;
}

/* FR-BID-01.32 1(D1): 마우스를 올린 칸 · 열린 메뉴의 칸은 --teal-50, 모서리 0, 메뉴 위 끝~아래 끝을 꽉 채운다
   (위아래 12px 틈을 칸 안쪽 여백으로 옮김. 모서리 규칙 예외는 tokens.css --shadow-header-panel 주석) */
.app-header__panel-col {
  flex: 0 0 auto;
  min-width: 120px;
  /* FR-MYPAGE-01.33 [11]: 960~1439의 좁은 열에서도 「입찰 진행 보드」가 한 줄이게 좌우 16 → 8 */
  padding: 26px 8px 30px;
  border-radius: 0;
}

/* FR-BID-01.49 1: 고른 칸(마우스 · 열린 메뉴 · 키보드 초점)의 띠는 열 너비 전체(좌우 여백 포함) · 판 위 끝~아래 끝.
   FR-BID-01.55: 그 바탕은 가운데 위가 가장 진하고(--teal-50) 좌우 · 아래로 갈수록 투명해지는 은은한 그라데이션(01.49의 한 색 상자를 바꿈).
   FR-BID-01.58: 01.44 3의 「그 칸의 첫 항목은 --accent-deep Bold」를 없앴다. 열에 마우스만 올려도 현재 페이지가 아닌 첫 항목이 켜져 보였다.
   청록 굵게는 현재 페이지 · 마우스 올린 항목 · 키보드 초점 항목만(아래 .app-header__panel-link 규칙). --first 표시는 이름만 남는다.
   BUG-1681: 강조는 --open 하나(마우스 · 초점이 있는 칸 = openIndex). :hover · :focus-within은 따로 켜져 두 칸이 동시에 켜졌다 */
.app-header__panel-col--open {
  background: linear-gradient(
    180deg,
    color-mix(in srgb, var(--teal-100) 50%, transparent) 0%,
    color-mix(in srgb, var(--teal-50) 50%, transparent) 50%,
    transparent 100%
  );
  /* FR-BID-01.65 1-2: 01.55 · 01.57의 원형을 위→아래 세로로 바꿈(12/22 예진 결정). 열 폭 전체.
     FR-BID-01.65 바뀜 1(12/22 예진): 글자가 흐려 보여 위 끝을 --teal-100의 절반으로 연하게, 가운데도 같은 비율(절반)로 줄여 흐르는 모양은 그대로 */
  /* FR-BID-01.57: 01.55가 넓은 열 위에서 너무 연해, 가운데 위를 --teal-100으로 한 단계 진하게 · --teal-50을 거쳐 투명으로 (#1618 전처럼 눈에 보이게) */
}

.app-header__panel-list {
  list-style: none;
  margin: 0 -8px;
  padding: 0;
  display: grid;
  gap: 2px;
}

/* FR-BID-01.20 A10: 패널 글자 16px, 현재 쪽은 청록 글자 + 600.
   FR-BID-01.56: 마우스 · 키보드 초점도 현재 쪽과 같은 청록 600(청록 상자 바탕을 없앰) */
.app-header__panel-link {
  display: block;
  padding: 6px 8px;
  border-radius: var(--radius-md);
  font-size: var(--fs-body);
  color: var(--sub);
  text-align: center;
  text-decoration: none;
  white-space: nowrap;
}

/* FR-BID-01.65 바뀜 1: 열린 칸의 항목 글자는 --ink(민트 바탕 위에서 흐려 보이지 않게).
   :where()로 열린 칸 부분의 강도를 0으로 두어, 아래 청록 굵게 규칙(마우스 · 키보드 초점 · 현재 쪽)이 순서로 이긴다 */
:where(.app-header__panel-col--open) .app-header__panel-link {
  color: var(--ink);
}

.app-header__panel-link:hover,
.app-header__panel-link:focus-visible,
.app-header__panel-link--current {
  /* 옅은 청록 바탕 위 대비 4.5:1 이상 (#0B6F7E) */
  color: var(--accent-deep);
  font-weight: 600;
}

/* FR-BID-01.56 2: 가장 굵은 폭(700, 01.44 3 첫 항목)을 보이지 않는 같은 글자로 미리 잡아 두어, 굵어져도 열 폭 · 옆 열이 밀리지 않는다.
   대체 글자 ''로 낭독하지 않는다 */
.app-header__panel-link::after {
  content: attr(data-label);
  content: attr(data-label) / '';
  display: block;
  height: 0;
  overflow: hidden;
  font-weight: 700;
  visibility: hidden;
  pointer-events: none;
  user-select: none;
}

.app-header__panel-link:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

.app-header__menu :deep(.v-btn__overlay) {
  display: none;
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

/* FR-BID-01.65 6: 마우스 올림 · 키보드 초점이면 --teal-50 바탕 + --accent-deep 글자 (Vuetify 회색 겹 바탕은 없앰) */
.app-header__account-menu :deep(.v-list-item__overlay) {
  display: none;
}

.app-header__account-menu :deep(.v-list-item:hover),
.app-header__account-menu :deep(.v-list-item:focus-visible) {
  background: var(--teal-50);
  color: var(--accent-deep);
}

.app-header__text-btn {
  color: var(--ink);
  font-size: var(--fs-menu);
}

/* FR-BID-01.35 G6: 로그인 버튼은 마우스를 올리거나 로그인 화면(현재 화면)이면 회색 겹 바탕 대신 --teal-50 바탕 · 검정 글자 */
.app-header__text-btn :deep(.v-btn__overlay) {
  display: none;
}

.app-header__text-btn:hover,
.app-header__text-btn.v-btn--active {
  background: var(--teal-50);
  color: var(--ink);
}

/* FR-MYPAGE-01.32 1: 흰 바탕 하나, 폭 300(화면이 좁으면 화면 폭 - 56), 글자는 모두 왼쪽 24px에서 시작한다 */
:global(.v-navigation-drawer.app-drawer-panel) {
  max-width: calc(100vw - 56px);
  background: var(--white);
}

.app-drawer {
  padding: 0 0 24px;
}

.app-drawer__top {
  padding: 20px 24px 12px;
  background: radial-gradient(120% 140% at 0 0, var(--teal-50), var(--white) 70%);
}

.app-drawer__name {
  font-size: var(--fs-body);
  font-weight: 700;
  color: var(--ink);
}

.app-drawer__sub {
  margin-top: 2px;
  font-size: 13px;
  color: var(--sub);
}

/* 로그인 · 회원가입은 같은 폭으로 나란히 */
.app-drawer__guest {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.app-drawer__divider {
  margin: 16px 24px;
  border-color: var(--line);
  opacity: 1;
}

/* Vuetify의 밀도별 여백 · 최소 높이 규칙과 강도가 같으면 지므로 .app-drawer를 앞에 붙인다 */
.app-drawer .app-drawer__group {
  min-height: 0;
  margin: 0 0 4px;
  padding: 0 24px !important;
  color: var(--ink);
  font-size: var(--fs-body);
  font-weight: 700;
  opacity: 1;
}

/* 복구 중에는 위 칸이 없어 첫 묶음 위 여백을 따로 둔다 */
.app-drawer .app-drawer__group:first-child {
  margin-top: 16px;
}

/* 지금 화면 바탕이 상자로 보이게 좌우 12 + 안쪽 12 */
.app-drawer.v-list :deep(.v-list-item) {
  min-height: 44px;
  margin: 0 12px;
  padding: 0 12px;
  border-radius: var(--radius-sm);
  color: var(--sub);
}

.app-drawer :deep(.v-list-item-title) {
  font-size: 15px;
  font-weight: 400;
}

.app-drawer :deep(.app-drawer__logout .v-list-item-title) {
  font-size: var(--fs-small);
}

/* 마우스 올림 · 키보드 초점은 글자만 청록 */
.app-drawer :deep(.v-list-item:hover .v-list-item-title),
.app-drawer :deep(.v-list-item:focus-visible .v-list-item-title) {
  color: var(--accent-deep);
}

/* 지금 화면: 청록 굵게 + 옅은 청록 상자 */
.app-drawer :deep(.v-list-item--active) {
  background: var(--teal-50);
}

.app-drawer :deep(.v-list-item--active .v-list-item-title) {
  color: var(--accent-deep);
  font-weight: 700;
}

.app-drawer :deep(.v-list-item__overlay) {
  opacity: 0 !important;
}

/* 겹 상자를 없앴으니 키보드 초점은 펼친 메뉴와 같은 테두리로 현재 쪽과 구분한다 (안쪽에 그려 잘리지 않게) */
.app-drawer :deep(.v-list-item:focus-visible) {
  outline: 2px solid var(--accent-strong);
  outline-offset: -2px;
}

.app-header__signup {
  color: var(--white);
  background: var(--accent-deep);
  border-radius: var(--radius-sm);
  font-size: var(--fs-menu);
}

.app-header__signup:hover {
  background: var(--accent-deeper);
}
/* FR-USER-07.11 회원 종류를 받기 전: 「우리 회사」 자리만 잡고 글자는 가린다 */
.app-header__name--pending,
.app-drawer :deep(.app-header__name--pending .v-list-item-title) {
  visibility: hidden;
}
</style>
