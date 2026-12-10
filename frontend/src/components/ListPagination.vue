<script setup>
import { computed } from 'vue'
import { useDisplay } from 'vuetify'

// FR-BID-02.15 공통 페이지 컴포넌트. 모양은 디자인 시안 v2 쪽 번호 377:4364 (FR-BID-02.23): 테두리 칸, 지금 쪽은 검정 채움, 앞뒤는 ‹ ›.
// 검색·맞춤·찜 목록이 함께 쓴다 (BID.md 정한 것 31번).
const props = defineProps({
  // 현재 쪽 (1부터)
  page: { type: Number, required: true },
  // 한 쪽에 보이는 개수
  size: { type: Number, required: true },
  // 전체 개수
  totalCount: { type: Number, required: true },
})

const emit = defineEmits(['update:page'])

const { xs } = useDisplay()

// 보이는 번호 수 (「…」 포함). 360px 폭에서 가로 스크롤이 생기지 않도록 작은 화면은 줄인다.
const SMALL_VISIBLE = 4
const WIDE_VISIBLE = 7

// 총 쪽수 = ⌈totalCount ÷ size⌉. 1 이하이면 줄을 그리지 않는다 (정한 것 42번).
const totalPages = computed(() => Math.ceil(props.totalCount / props.size))
const totalVisible = computed(() => (xs.value ? SMALL_VISIBLE : WIDE_VISIBLE))
</script>

<template>
  <v-pagination
    v-if="totalPages > 1"
    :model-value="page"
    :length="totalPages"
    :total-visible="totalVisible"
    size="small"
    class="my-6"
    @update:model-value="emit('update:page', $event)"
  >
    <template #prev="{ onClick, disabled }">
      <v-btn
        variant="outlined"
        min-width="0"
        class="list-pagination__btn"
        icon="mdi-chevron-left"
        aria-label="이전 쪽"
        :disabled="disabled"
        @click="onClick"
      />
    </template>

    <template #item="{ isActive, page: itemPage, props: itemProps }">
      <v-sheet
        v-if="itemProps.ellipsis"
        height="36"
        color="transparent"
        class="d-flex align-center justify-center px-1"
      >
        {{ itemPage }}
      </v-sheet>
      <v-btn
        v-else
        v-bind="itemProps"
        min-width="0"
        class="list-pagination__btn"
        :variant="isActive ? 'flat' : 'outlined'"
        :color="isActive ? 'grey-darken-4' : undefined"
      >
        {{ itemPage }}
      </v-btn>
    </template>

    <template #next="{ onClick, disabled }">
      <v-btn
        variant="outlined"
        min-width="0"
        class="list-pagination__btn"
        icon="mdi-chevron-right"
        aria-label="다음 쪽"
        :disabled="disabled"
        @click="onClick"
      />
    </template>
  </v-pagination>
</template>

<style scoped>
.list-pagination__btn {
  width: var(--page-btn) !important;
  min-width: 0 !important;
  height: var(--page-btn) !important;
  padding: 0;
  border-color: var(--border);
  border-radius: var(--radius-sm);
  font-size: var(--fs-small);
}
</style>
