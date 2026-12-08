<template>
  <v-footer color="grey-darken-4" class="app-footer py-6 px-0">
    <div class="app-footer__inner">
      <v-row align="center" no-gutters>
        <v-col cols="12" md="auto" class="text-subtitle-1 font-weight-bold mr-md-6"> 입찰떡 </v-col>
        <v-col cols="12" md="auto" class="text-body-2 text-grey-lighten-1">
          데이터 출처: 조달청 나라장터 공공데이터 API · 실시간이 아니라 수집 시각 기준이에요
        </v-col>
      </v-row>
    </div>
  </v-footer>
</template>

<style scoped>
/* 본문과 같은 좌우 여백 (1280 150 · 360 16, #978) */
.app-footer__inner {
  width: 100%;
  padding-inline: var(--page-gutter);
}
</style>
