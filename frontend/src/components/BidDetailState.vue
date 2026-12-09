<script setup>
// FR-BID-03.11 공고 상세 상태 화면 (로딩·찾을 수 없음·오류)
// 어떤 상태를 보일지는 속성으로 받는다. 404·400 판정과 다시 부르기는 03.12가 한다.
defineProps({
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'not-found', 'error'].includes(value),
  },
  // 다시 부르는 중인가. status가 'error'일 때만 뜻이 있다.
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const CELL_COUNT = 4
const ROW_COUNT = 7
</script>

<template>
  <div class="bid-detail-state">
    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤 조각은 감춘다 -->
    <div v-if="status === 'loading'" class="bid-detail-state__loading" role="status">
      <span class="d-sr-only">공고를 불러오는 중입니다</span>

      <div class="bid-detail-state__skeleton" aria-hidden="true">
        <!-- 머리: 경로 줄·칩 3개·제목 한 줄·버튼 두 개 -->
        <!-- chip·button 조각은 가로로 놓으면 폭이 0이 되어 크기를 직접 주는 ossein 조각을 쓴다 -->
        <div class="bid-detail-state__header">
          <v-skeleton-loader
            boilerplate
            type="ossein"
            width="120"
            height="12"
            class="rounded-pill mb-3"
          />
          <div class="d-flex flex-wrap ga-1 mb-3">
            <v-skeleton-loader
              v-for="n in 3"
              :key="n"
              boilerplate
              type="ossein"
              width="72"
              height="24"
              class="rounded"
            />
          </div>
          <v-skeleton-loader
            boilerplate
            type="ossein"
            height="32"
            max-width="480"
            class="rounded mb-4"
          />
          <div class="d-flex flex-column flex-sm-row ga-2">
            <v-skeleton-loader
              v-for="n in 2"
              :key="n"
              boilerplate
              type="ossein"
              height="36"
              class="bid-detail-state__button rounded-pill"
            />
          </div>
        </div>

        <!-- 4칸: PC 4열, 360px 2×2 -->
        <v-row class="bid-detail-state__cells mt-4" dense>
          <v-col v-for="n in CELL_COUNT" :key="n" cols="6" md="3" class="bid-detail-state__col">
            <v-sheet color="grey-lighten-4" rounded="lg" class="bid-detail-state__cell pa-3 h-100">
              <v-skeleton-loader boilerplate type="text, heading" color="transparent" />
            </v-sheet>
          </v-col>
        </v-row>

        <!-- 표 자리: 7줄 -->
        <div class="bid-detail-state__table mt-6">
          <v-skeleton-loader v-for="n in ROW_COUNT" :key="n" boilerplate type="text" />
        </div>
      </div>
    </div>

    <v-container
      v-else-if="status === 'not-found'"
      class="bid-detail-state__not-found text-center py-16"
    >
      <h1 class="text-h5 mb-6">찾을 수 없는 공고예요</h1>
      <v-btn class="bid-detail-state__to-search" to="/bids" color="grey-darken-4">
        공고 검색으로
      </v-btn>
    </v-container>

    <v-container v-else class="bid-detail-state__error text-center py-16">
      <div role="alert">
        <h1 class="text-h5 mb-6">공고를 불러오지 못했습니다</h1>
      </div>
      <v-btn
        class="bid-detail-state__retry"
        color="grey-darken-4"
        :disabled="retrying"
        :loading="retrying"
        @click="emit('retry')"
      >
        다시 시도
      </v-btn>
    </v-container>
  </div>
</template>

<style scoped>
.bid-detail-state {
  min-width: 0;
}

.bid-detail-state__col {
  min-width: 0;
}

/* 찜·원문 버튼 자리: 360px는 세로로 쌓여 폭을 채우고, sm(600px) 이상은 가로로 놓인다 (03.8과 같다) */
.bid-detail-state__button {
  width: 100%;
}

@media (min-width: 600px) {
  .bid-detail-state__button {
    width: 160px;
  }
}
</style>
