<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import HeaderSearch from '@/components/layout/HeaderSearch.vue'
import { useAuthStore } from '@/stores/auth'

const { mdAndUp } = useDisplay()
const auth = useAuthStore()
const route = useRoute()

// 로그인 후 글자 메뉴 3개 (FR-MYPAGE-01.5, D-76 1절). 1단계라 글자를 누르면 기본 화면(`to`)으로 바로 간다 (▾·패널은 2단계).
// items는 360px 서랍에 묶음으로 나열된다. bases는 현재 화면이 이 묶음에 속하는지 가르는 주소, except는 묶음에서 뺄 주소다.
// `/me/account`(내 정보 수정)는 계정 메뉴 쪽이라 「입찰 관리」 강조에서 뺀다.
const menuGroups = [
  {
    title: '맞춤 공고',
    to: '/recommended',
    bases: ['/recommended'],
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
    except: ['/me/account'],
    items: [
      { title: '요약', to: '/me' },
      { title: '찜한 공고', to: '/me/watches' },
      { title: '입찰 과정 보드', to: '/plans' },
    ],
  },
  {
    title: '회사 설정',
    to: '/company',
    bases: ['/company'],
    except: [],
    items: [
      { title: '회사 프로필', to: '/company' },
      { title: '맞춤 조건', to: '/company/conditions' },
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
        공공입찰 알리미
      </router-link>

      <!-- 로고 바로 옆 왼쪽: 글자 메뉴. 현재 화면이 속한 묶음은 굵게 + 밑줄, aria-current="true" (묶음이라 page가 아니다) -->
      <nav
        v-if="mdAndUp && auth.isLoggedIn"
        aria-label="주 메뉴"
        class="d-flex align-center ga-1 ms-6"
      >
        <router-link v-for="group in menuGroups" :key="group.to" :to="group.to" custom>
          <template #default="{ href, navigate }">
            <v-btn
              :href="href"
              variant="text"
              color="grey-darken-3"
              :class="isCurrent(group) ? 'font-weight-bold text-decoration-underline' : undefined"
              :aria-current="isCurrent(group) ? 'true' : undefined"
              @click="navigate"
            >
              {{ group.title }}
            </v-btn>
          </template>
        </router-link>
      </nav>

      <v-spacer />

      <!-- 오른쪽 끝: 돋보기 · 계정(또는 로그인·회원가입). 앱 시작 복구가 끝나기 전에는 로그인 상태 영역만 비운다 -->
      <div class="d-flex align-center ga-1">
        <HeaderSearch />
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
      <template v-if="!auth.isRestoring">
        <template v-if="auth.isLoggedIn">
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
        <template v-else>
          <v-list-item to="/login" title="로그인" @click="drawer = false" />
          <v-list-item to="/signup" title="회원가입" @click="drawer = false" />
        </template>
      </template>
    </v-list>
  </v-navigation-drawer>
</template>
