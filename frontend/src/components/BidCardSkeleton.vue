<script setup>
// 공고 카드(BidCard) 하나 모양의 빈 카드. 홈 두 구역(FR-BID-01.10)과 검색 결과(FR-BID-02.14)가 쓴다.
// 읽기 프로그램에는 감추고(aria-hidden), 「불러오는 중」 알림은 쓰는 쪽이 한 번만 낸다.
</script>

<template>
  <v-card variant="outlined" rounded="lg" class="bid-card-skeleton pa-4" aria-hidden="true">
    <!-- boilerplate: 조각마다 role="alert"·aria-live가 붙지 않는다 -->
    <v-skeleton-loader
      boilerplate
      type="chip, heading, text, divider, text, text"
      color="transparent"
    />
  </v-card>
</template>

<style scoped>
.bid-card-skeleton {
  min-width: 0;
}
</style>
