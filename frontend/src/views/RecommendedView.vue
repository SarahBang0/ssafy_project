<script setup>
// 맞춤 목록 화면의 틀 (FR-MATCH-01.12): 제목·「조건 바꾸기」·탭 「공고」/「사전규격」. 탭 내용은 중첩 라우트가 채운다 (목록은 01.14·01.18).
import { useRoute } from 'vue-router'

const route = useRoute()
</script>

<template>
  <v-container class="py-8">
    <div class="d-flex flex-wrap align-center justify-space-between ga-2 mb-4">
      <h1 class="text-h5 font-weight-bold">맞춤 공고</h1>
      <v-btn to="/company/conditions" variant="outlined" rounded="pill" color="grey-darken-3">
        조건 바꾸기
      </v-btn>
    </div>

    <!-- 선택된 탭은 라우트 이름으로 정한다. Vuetify의 링크 활성(exact)은 쿼리까지 같아야 해서,
         ?sort=·?page=가 있는 공고 주소로 돌아오면 「사전규격」 선택이 남았다 (#476 리뷰).
         「공고」의 exact는 사전규격 탭에서 「공고」 링크가 같이 활성이 되지 않게 둔다 -->
    <v-tabs :model-value="route.name" color="grey-darken-4" align-tabs="start" class="mb-4">
      <v-tab to="/recommended" value="recommended" exact>입찰 공고</v-tab>
      <v-tab to="/recommended/pre-specs" value="recommended-pre-specs">사전규격</v-tab>
    </v-tabs>

    <router-view />
  </v-container>
</template>
