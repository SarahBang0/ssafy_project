<script setup>
// FR-BOARD-03.9 「찜한 공고 불러오기」 창: GET /api/watches?type=BID를 20건씩 이어 받아 줄로 보인다.
// 취소된 공고는 뺀다. 열 때마다 1쪽부터 새로 받고, 닫으면 늦은 응답을 버린다.
// 한 줄을 누르면 pick(bid)을 내보내고 닫는다. 창 안에는 form이 없고 버튼은 모두 type="button"이다.
import { ref, watch } from 'vue'

import { getWatches } from '@/api/watches'
import PostBidLine from '@/components/posts/PostBidLine.vue'
import PostBidScroll from '@/components/posts/PostBidScroll.vue'
import UiDialog from '@/components/ui/UiDialog.vue'
import { BID_PAGE_SIZE, useBidPages } from '@/composables/useBidPages'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
})
const emit = defineEmits(['update:modelValue', 'pick'])

const { phase, items, moreState, now, start, loadMore, cancel } = useBidPages()
const body = ref(null)

function fetchPage(page) {
  return getWatches({ type: 'BID', page, size: BID_PAGE_SIZE }).then((data) => {
    const rows = data?.items ?? []
    return {
      items: rows.filter((row) => !row.canceled && row.bid).map((row) => row.bid),
      received: rows.length,
      totalCount: data?.totalCount ?? rows.length,
    }
  })
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) start(fetchPage)
    else cancel()
  },
  { immediate: true },
)

// 누른 「다시 시도」가 사라져도 초점이 창 밖으로 나가지 않게 먼저 창 내용으로 옮긴다
function retry() {
  body.value?.focus({ preventScroll: true })
  start(fetchPage)
}

function retryMore() {
  body.value?.focus({ preventScroll: true })
  loadMore()
}

function pick(bid) {
  emit('pick', bid)
  emit('update:modelValue', false)
}
</script>

<template>
  <UiDialog
    :model-value="modelValue"
    title="찜한 공고 불러오기"
    :max-width="520"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div ref="body" class="post-watched-bid" tabindex="-1" data-testid="post-watched-bid">
      <p v-if="phase === 'loading'" role="status" class="post-watched-bid__state">
        찜한 공고를 불러오는 중입니다
      </p>
      <div v-else-if="phase === 'error'" role="alert" class="post-watched-bid__state">
        <p>찜한 공고를 불러오지 못했습니다</p>
        <v-btn
          type="button"
          variant="outlined"
          color="grey-darken-1"
          size="small"
          class="mt-2"
          @click="retry"
          >다시 시도</v-btn
        >
      </div>
      <p v-else-if="!items.length" role="status" class="post-watched-bid__state">
        찜한 공고가 없습니다
      </p>
      <PostBidScroll
        v-else
        :count="items.length"
        :more-state="moreState"
        @more="loadMore"
        @retry="retryMore"
      >
        <ul class="post-watched-bid__list">
          <li v-for="bid in items" :key="bid.bidNoticeNo">
            <button type="button" class="post-watched-bid__row" @click="pick(bid)">
              <PostBidLine :bid="bid" :now="now" />
            </button>
          </li>
        </ul>
      </PostBidScroll>
    </div>
  </UiDialog>
</template>

<style scoped>
.post-watched-bid {
  min-width: 0;
  outline: none;
}

.post-watched-bid__state {
  padding: 24px 0;
  font-size: var(--fs-small);
  color: var(--sub);
  text-align: center;
}

.post-watched-bid__list {
  list-style: none;
  padding: 0;
}

.post-watched-bid__list li + li {
  border-top: 1px solid var(--line);
}

.post-watched-bid__row {
  display: block;
  width: 100%;
  min-width: 0;
  padding: 10px 8px;
  text-align: left;
  cursor: pointer;
}

.post-watched-bid__row:hover {
  background: var(--accent-soft);
}

/* 스크롤 상자에 잘리지 않게 테두리를 안쪽에 그린다 */
.post-watched-bid__row:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: -2px;
}
</style>
