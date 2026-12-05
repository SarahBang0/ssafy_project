<script setup>
import { computed } from 'vue'
import { useDisplay } from 'vuetify'

// FR-BID-02.15 공통 페이지 컴포넌트. 검색·맞춤·찜 목록이 함께 쓴다 (BID.md 정한 것 31번).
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
        rounded="0"
        size="small"
        height="40"
        min-width="0"
        class="px-3"
        :disabled="disabled"
        @click="onClick"
      >
        이전
      </v-btn>
    </template>

    <template #item="{ isActive, page: itemPage, props: itemProps }">
      <v-sheet
        v-if="itemProps.ellipsis"
        height="40"
        color="transparent"
        class="d-flex align-center justify-center px-1"
      >
        {{ itemPage }}
      </v-sheet>
      <v-btn
        v-else
        v-bind="itemProps"
        rounded="0"
        size="small"
        :variant="isActive ? 'flat' : 'outlined'"
        :color="isActive ? 'grey-darken-4' : undefined"
      >
        {{ itemPage }}
      </v-btn>
    </template>

    <template #next="{ onClick, disabled }">
      <v-btn
        variant="outlined"
        rounded="0"
        size="small"
        height="40"
        min-width="0"
        class="px-3"
        :disabled="disabled"
        @click="onClick"
      >
        다음
      </v-btn>
    </template>
  </v-pagination>
</template>
