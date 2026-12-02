<script setup>
// 맞춤 목록 화면의 틀 (FR-MATCH-01.12): 제목·「조건 바꾸기」·탭 「공고」/「사전규격」. 탭 내용은 중첩 라우트가 채운다 (목록은 01.14·01.18).
</script>

<template>
  <v-container class="py-8">
    <div class="d-flex flex-wrap align-center justify-space-between ga-2 mb-4">
      <h1 class="text-h5 font-weight-bold">맞춤 목록</h1>
      <v-btn to="/company/conditions" variant="outlined" rounded="pill" color="grey-darken-3">
        조건 바꾸기
      </v-btn>
    </div>

    <!-- 「공고」는 정확히 /recommended일 때만 선택한다 (사전규격 탭에서 같이 선택되지 않게 exact) -->
    <v-tabs color="grey-darken-4" align-tabs="start" class="mb-4">
      <v-tab to="/recommended" exact>공고</v-tab>
      <v-tab to="/recommended/pre-specs">사전규격</v-tab>
    </v-tabs>

    <router-view />
  </v-container>
</template>
