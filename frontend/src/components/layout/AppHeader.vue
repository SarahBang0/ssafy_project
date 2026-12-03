<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import { useAuthStore } from '@/stores/auth'

const { mdAndUp } = useDisplay()
const auth = useAuthStore()

// 가운데 메뉴(PC 상단·360px 서랍 공통). 「맞춤 목록」(FR-MATCH-01.12)·「내 찜」(FR-WATCH-03.5, 주소는 FR-MYPAGE-01.1에서 /me/watches)·「입찰 과정 보드」(FR-PLAN-01.7)는 로그인했을 때만 「공고 검색」 뒤에 둔다.
// 「맞춤 목록」(/recommended)은 중첩 라우트의 빈 경로 링크라 사전규격 탭(/recommended/pre-specs)에서도 활성으로 보인다.
const menus = computed(() => [
  { title: '공고 검색', to: '/bids' },
  ...(auth.isLoggedIn
    ? [
        { title: '맞춤 공고', to: '/recommended' },
        { title: '내 찜', to: '/me/watches' },
        { title: '입찰 과정 보드', to: '/plans' },
      ]
    : []),
])
const router = useRouter()
const drawer = ref(false)

// 로그아웃 (FR-USER-02.10). 스토어가 요청 한 번을 보장하고 실패해도 비우므로, 끝나면 홈으로 보낸다.
async function handleLogout() {
  drawer.value = false
  await auth.logout()
  await router.push('/')
}
</script>

<template>
  <v-app-bar flat border="b" color="white">
    <v-container class="py-0">
      <v-row align="center" no-gutters>
        <v-col cols="6" md="4">
          <router-link to="/" class="text-h6 font-weight-bold text-decoration-none text-black">
            공공입찰 알리미
          </router-link>
        </v-col>

        <v-col v-if="mdAndUp" md="4" class="d-flex justify-center">
          <v-btn
            v-for="menu in menus"
            :key="menu.to"
            :to="menu.to"
            variant="tonal"
            rounded="pill"
            color="grey-darken-3"
          >
            {{ menu.title }}
          </v-btn>
        </v-col>

        <!-- 오른쪽: 로그인 상태. 앱 시작 복구가 끝나기 전에는 비워 둔다. 좁은 화면은 ☰만 둔다 -->
        <v-col cols="6" md="4" class="d-flex justify-end align-center ga-2">
          <template v-if="mdAndUp">
            <template v-if="!auth.isRestoring">
              <v-menu v-if="auth.isLoggedIn">
                <template #activator="{ props }">
                  <v-btn
                    v-bind="props"
                    variant="outlined"
                    rounded="pill"
                    color="grey-darken-3"
                    append-icon="mdi-menu-down"
                  >
                    {{ auth.member?.companyName }} · 내 메뉴
                  </v-btn>
                </template>
                <v-list>
                  <v-list-item title="마이페이지" to="/me" />
                  <v-list-item title="회사 프로필" to="/company" />
                  <v-list-item title="맞춤 조건" to="/company/conditions" />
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
        </v-col>
      </v-row>
    </v-container>
  </v-app-bar>

  <v-navigation-drawer v-if="!mdAndUp" v-model="drawer" temporary location="end">
    <v-list nav>
      <v-list-item
        v-for="menu in menus"
        :key="menu.to"
        :to="menu.to"
        :title="menu.title"
        @click="drawer = false"
      />
      <template v-if="!auth.isRestoring">
        <v-divider class="my-2" />
        <template v-if="auth.isLoggedIn">
          <v-list-subheader>{{ auth.member?.companyName }}</v-list-subheader>
          <v-list-item to="/me" title="마이페이지" @click="drawer = false" />
          <v-list-item to="/company" title="회사 프로필" @click="drawer = false" />
          <v-list-item to="/company/conditions" title="맞춤 조건" @click="drawer = false" />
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
