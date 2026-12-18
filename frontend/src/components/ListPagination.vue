<script setup>
import { computed } from 'vue'
import { ChevronLeft, ChevronRight, ChevronsLeft, ChevronsRight } from '@lucide/vue'

// FR-BID-02.15 공통 페이지 컴포넌트. 검색·맞춤·찜 목록 등이 함께 쓴다 (BID.md 정한 것 31번).
// FR-BID-02.26 5번 (배포 검수 35): 「« ‹ 숫자 5개 › »」. 숫자는 5개씩 묶음(1~5, 6~10 …) 중 지금 쪽이 든 묶음만,
// 끝 쪽 숫자 · 「…」는 없다. ‹ ›는 한 쪽씩, « »는 맨 처음 · 맨 끝. 숫자는 테두리 없이 지금 쪽만 짙은 상자, 화살표는 테두리.
const props = defineProps({
  // 현재 쪽 (1부터)
  page: { type: Number, required: true },
  // 한 쪽에 보이는 개수
  size: { type: Number, required: true },
  // 전체 개수
  totalCount: { type: Number, required: true },
})

const emit = defineEmits(['update:page'])

const BLOCK = 5

// 총 쪽수 = ⌈totalCount ÷ size⌉. 1 이하이면 줄을 그리지 않는다 (정한 것 42번).
const totalPages = computed(() => Math.ceil(props.totalCount / props.size))
const current = computed(() => Math.min(Math.max(props.page, 1), Math.max(totalPages.value, 1)))
const numbers = computed(() => {
  const start = Math.floor((current.value - 1) / BLOCK) * BLOCK + 1
  const end = Math.min(start + BLOCK - 1, totalPages.value)
  return Array.from({ length: end - start + 1 }, (_, i) => start + i)
})
const atFirst = computed(() => current.value <= 1)
const atLast = computed(() => current.value >= totalPages.value)

function go(target) {
  if (target === current.value || target < 1 || target > totalPages.value) return
  emit('update:page', target)
}
</script>

<template>
  <nav
    v-if="totalPages > 1"
    class="list-pagination d-flex align-center justify-center my-6"
    aria-label="쪽 넘김"
  >
    <v-btn
      variant="outlined"
      class="list-pagination__btn list-pagination__arrow"
      icon
      aria-label="첫 쪽"
      :disabled="atFirst"
      @click="go(1)"
    >
      <v-icon :icon="ChevronsLeft" size="20" aria-hidden="true" />
    </v-btn>
    <v-btn
      variant="outlined"
      class="list-pagination__btn list-pagination__arrow"
      icon
      aria-label="이전 쪽"
      :disabled="atFirst"
      @click="go(current - 1)"
    >
      <v-icon :icon="ChevronLeft" size="20" aria-hidden="true" />
    </v-btn>
    <v-btn
      v-for="n in numbers"
      :key="n"
      :variant="n === current ? 'flat' : 'text'"
      :color="n === current ? 'grey-darken-4' : undefined"
      class="list-pagination__btn list-pagination__num"
      :class="{ 'list-pagination__num--current': n === current }"
      :aria-current="n === current ? 'page' : undefined"
      :aria-label="`${n}쪽`"
      @click="go(n)"
    >
      {{ n }}
    </v-btn>
    <v-btn
      variant="outlined"
      class="list-pagination__btn list-pagination__arrow"
      icon
      aria-label="다음 쪽"
      :disabled="atLast"
      @click="go(current + 1)"
    >
      <v-icon :icon="ChevronRight" size="20" aria-hidden="true" />
    </v-btn>
    <v-btn
      variant="outlined"
      class="list-pagination__btn list-pagination__arrow"
      icon
      aria-label="마지막 쪽"
      :disabled="atLast"
      @click="go(totalPages)"
    >
      <v-icon :icon="ChevronsRight" size="20" aria-hidden="true" />
    </v-btn>
  </nav>
</template>

<style scoped>
.list-pagination {
  gap: 6px;
}

.list-pagination__btn {
  width: var(--page-btn) !important;
  min-width: 0 !important;
  height: var(--page-btn) !important;
  padding: 0;
  border-radius: var(--radius-sm);
  font-size: var(--fs-small);
  letter-spacing: 0;
}

.list-pagination__arrow {
  border-color: var(--border);
}

.list-pagination__num {
  color: var(--sub);
}

.list-pagination__num--current {
  color: var(--white);
  font-weight: 700;
}

/* 360: 버튼 9개가 한 줄에 들어가게 사이를 좁힌다 */
@media (max-width: 599.98px) {
  .list-pagination {
    gap: 4px;
  }
}
</style>
