<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import HeaderSearch from '@/components/layout/HeaderSearch.vue'
import NotificationBell from '@/components/notification/NotificationBell.vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'

const { mdAndUp } = useDisplay()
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

// 로그인 후 글자 메뉴 3개 (FR-MYPAGE-01.5, D-76 1절) + 「커뮤니티」(아래). 1단계라 글자를 누르면 기본 화면(`to`)으로 바로 간다 (▾·패널은 2단계).
// items는 360px 서랍에 묶음으로 나열된다. bases는 현재 화면이 이 묶음에 속하는지 가르는 주소, except는 묶음에서 뺄 주소다.
// `/me/account`(내 정보 수정)는 계정 메뉴 쪽이라 「입찰 관리」 강조에서 뺀다.
const menuGroups = [
  {
    title: '맞춤 공고',
    to: '/recommended',
    bases: ['/recommended', '/pre-specs'],
    except: [],
    items: [
      { title: '입찰 공고', to: '/recommended' },
      { title: '사전규격', to: '/recommended/pre-specs' },
    ],
  },
  {
    title: '입찰 관리',
    to: '/me',
    bases: ['/me', '/plans'],
    except: ['/me/account', '/me/follows', '/me/notifications'],
    items: [
      { title: '요약', to: '/me' },
      { title: '찜한 공고', to: '/me/watches' },
      { title: '입찰 과정 보드', to: '/plans' },
    ],
  },
  {
    title: '회사 설정',
    to: '/company',
    bases: ['/company', '/me/follows'],
    except: [],
    items: [
      { title: '회사 프로필', to: '/company' },
      { title: '맞춤 조건', to: '/company/conditions' },
    ],
  },
]

// 「커뮤니티」는 로그인 전에도 보이는 메뉴다 (FR-BOARD-01.5, D-85 1절). 묶음이 아니라 항목 하나라 items가 없고 서랍에서도 소제목이 없다.
// 게시판 하위 주소(/posts/7 · /posts/new)에서도 강조하려고 같은 bases 방식을 쓴다. 「기관 리뷰」는 헤더에 두지 않는다 (D-84 1번).
const communityMenu = {
  title: '커뮤니티',
  to: '/posts',
  bases: ['/posts', '/agencies', '/companies'],
  except: [],
}

const isUnder = (path, base) => path === base || path.startsWith(`${base}/`)
const isCurrent = (group) =>
  group.bases.some((base) => isUnder(route.path, base)) &&
  !group.except.some((base) => isUnder(route.path, base))

const router = useRouter()
const drawer = ref(false)
const member = computed(() => auth.member)
// PC 가운데 글자 메뉴. 로그인했을 때만 세 묶음이 앞에 오고, 로그인 전·복구 중(로그인 여부를 모를 때)에는 「커뮤니티」 하나다.
const navMenus = computed(() =>
  auth.isLoggedIn ? [...menuGroups, communityMenu] : [communityMenu],
)

// 로그아웃 (FR-USER-02.10). 스토어가 요청 한 번을 보장하고 실패해도 비우므로, 끝나면 홈으로 보낸다.
async function handleLogout() {
  drawer.value = false
  await auth.logout()
  await router.push('/')
}
</script>

<template>
  <v-app-bar flat border="b" color="white">
    <v-container class="py-0 d-flex align-center">
      <router-link to="/" class="text-h6 font-weight-bold text-decoration-none text-black">
        입찰떡
      </router-link>

      <v-spacer />

      <!-- 가운데: 글자 메뉴 (로고 ─ spacer ─ nav ─ spacer ─ 오른쪽 묶음, D-85 1절). 현재 화면이 속한 메뉴는 굵게 + 밑줄, aria-current="true" (묶음이라 page가 아니다).
           글자와 글자 사이 28 = 버튼 안쪽 여백 8 + 버튼 사이 12 + 8 -->
      <nav v-if="mdAndUp" aria-label="주 메뉴" class="d-flex align-center ga-3">
        <router-link v-for="menu in navMenus" :key="menu.to" :to="menu.to" custom>
          <template #default="{ href, navigate }">
            <v-btn
              :href="href"
              variant="text"
              color="grey-darken-3"
              class="px-2"
              :class="isCurrent(menu) ? 'font-weight-bold text-decoration-underline' : undefined"
              :aria-current="isCurrent(menu) ? 'true' : undefined"
              @click="navigate"
            >
              {{ menu.title }}
            </v-btn>
          </template>
        </router-link>
      </nav>

      <v-spacer />

      <!-- 오른쪽 끝: 돋보기 · 계정(또는 로그인·회원가입). 앱 시작 복구가 끝나기 전에는 로그인 상태 영역만 비운다 -->
      <div class="d-flex align-center ga-1">
        <HeaderSearch />
        <!-- FR-NOTI-02 알림 종: 돋보기와 계정 사이 (D-80 6번) -->
        <NotificationBell v-if="!auth.isRestoring && auth.isLoggedIn" />
        <template v-if="mdAndUp">
          <template v-if="!auth.isRestoring">
            <v-menu v-if="auth.isLoggedIn">
              <template #activator="{ props }">
                <v-btn
                  v-bind="props"
                  icon="mdi-account-circle-outline"
                  variant="text"
                  aria-label="내 계정"
                  title="내 계정"
                />
              </template>
              <v-list>
                <div class="px-4 py-2">
                  <div class="font-weight-bold">{{ member?.name }}</div>
                  <div class="text-body-2">{{ member?.email }}</div>
                  <div class="text-body-2">{{ member?.companyName }}</div>
                </div>
                <v-divider />
                <v-list-item title="내 정보 수정" to="/me/account" />
                <v-list-item title="로그아웃" @click="handleLogout" />
              </v-list>
            </v-menu>
            <template v-else>
              <v-btn to="/login" variant="text" color="grey-darken-3">로그인</v-btn>
              <v-btn to="/signup" variant="flat" color="grey-darken-4">회원가입</v-btn>
            </template>
          </template>
        </template>
        <v-btn v-else icon="mdi-menu" aria-label="메뉴 열기" @click="drawer = true" />
      </div>
    </v-container>
  </v-app-bar>

  <v-navigation-drawer v-if="!mdAndUp" v-model="drawer" temporary location="end">
    <v-list nav>
      <template v-if="!auth.isRestoring && auth.isLoggedIn">
        <template v-for="group in menuGroups" :key="group.to">
          <v-list-subheader>{{ group.title }}</v-list-subheader>
          <v-list-item
            v-for="item in group.items"
            :key="item.to"
            :to="item.to"
            :title="item.title"
            exact
            @click="drawer = false"
          />
        </template>
        <v-divider class="my-2" />
        <!-- 소제목 없는 항목 하나 (FR-BOARD-01.5). 하위 주소(/posts/7)에서도 선택 표시라 exact 대신 isCurrent로 정한다 -->
        <v-list-item
          :to="communityMenu.to"
          :title="communityMenu.title"
          :active="isCurrent(communityMenu)"
          @click="drawer = false"
        />
        <v-divider class="my-2" />
        <v-list-subheader>내 계정</v-list-subheader>
        <!-- 서랍은 폭이 좁아 긴 이메일·회사명은 줄바꿈한다 (PC 계정 메뉴는 메뉴가 넓어져 그대로) -->
        <div class="px-4 py-2" data-testid="drawer-account-info">
          <div class="font-weight-bold text-break">{{ member?.name }}</div>
          <div class="text-body-2 text-break">{{ member?.email }}</div>
          <div class="text-body-2 text-break">{{ member?.companyName }}</div>
        </div>
        <v-list-item to="/me/account" title="내 정보 수정" @click="drawer = false" />
        <v-list-item title="로그아웃" @click="handleLogout" />
      </template>
      <!-- 로그인 전, 그리고 앱 시작 복구 중: 「커뮤니티」는 늘 보이고 로그인·회원가입은 복구가 끝난 뒤에만 보인다 -->
      <template v-else>
        <v-list-item
          :to="communityMenu.to"
          :title="communityMenu.title"
          :active="isCurrent(communityMenu)"
          @click="drawer = false"
        />
        <template v-if="!auth.isRestoring">
          <v-divider class="my-2" />
          <v-list-item to="/login" title="로그인" @click="drawer = false" />
          <v-list-item to="/signup" title="회원가입" @click="drawer = false" />
        </template>
      </template>
    </v-list>
  </v-navigation-drawer>
</template>
