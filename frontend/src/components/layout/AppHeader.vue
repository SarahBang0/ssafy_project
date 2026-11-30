<script setup>
import { ref } from 'vue'
import { useDisplay } from 'vuetify'

// 로그인 전 메뉴. 로그인 후 메뉴는 FR-USER-02.10(#105)에서 붙인다.
const menus = [{ title: '공고 검색', to: '/bids' }]

const { mdAndUp } = useDisplay()
const drawer = ref(false)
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

        <!-- 오른쪽: 로그인 상태 자리 (FR-USER-02.10 #105가 채운다) -->
        <v-col cols="6" md="4" class="d-flex justify-end">
          <v-btn v-if="!mdAndUp" icon="mdi-menu" aria-label="메뉴 열기" @click="drawer = true" />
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
    </v-list>
  </v-navigation-drawer>
</template>
