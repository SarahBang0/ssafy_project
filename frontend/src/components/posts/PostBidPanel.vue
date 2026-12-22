<script setup>
// FR-BOARD-03.9 「관련 공고」 검색 칸 아래에 펼치는 목록: 상태 문구 + 5줄 스크롤 상자 + listbox.
// 검색 결과와 찜한 공고가 같이 쓴다. 놓는 자리와 열고 닫기는 PostBidPicker가 정한다.
// focusable: listbox가 초점을 받는다(찜한 공고). 검색 결과는 초점이 검색 칸에 남는다.
import PostBidLine from '@/components/posts/PostBidLine.vue'
import PostBidScroll from '@/components/posts/PostBidScroll.vue'

defineProps({
  phase: { type: String, required: true },
  items: { type: Array, required: true },
  moreState: { type: String, required: true },
  now: { type: Date, required: true },
  activeIndex: { type: Number, required: true },
  listboxId: { type: String, required: true },
  optionId: { type: Function, required: true },
  label: { type: String, required: true },
  loadingText: { type: String, required: true },
  errorText: { type: String, required: true },
  emptyText: { type: String, required: true },
  focusable: { type: Boolean, default: false },
  // 목록이 초점을 받았을 때 테두리를 보일지 (마우스로 열면 숨긴다)
  showFocus: { type: Boolean, default: false },
})
const emit = defineEmits(['pick', 'retry', 'more', 'retry-more', 'update:activeIndex'])
</script>

<template>
  <!-- 스크롤바나 빈 곳을 눌러도 초점이 빠져 닫히지 않게 mousedown을 막는다 -->
  <div
    class="post-bid-picker__panel"
    :class="{ 'post-bid-picker__panel--show-focus': showFocus }"
    data-testid="post-bid-panel"
    @mousedown.prevent
  >
    <p v-if="phase === 'loading'" role="status" class="post-bid-picker__state">
      {{ loadingText }}
    </p>
    <div v-else-if="phase === 'error'" role="alert" class="post-bid-picker__state">
      <p>{{ errorText }}</p>
      <v-btn
        variant="outlined"
        color="grey-darken-1"
        size="small"
        class="mt-2"
        @click="emit('retry')"
        >다시 시도</v-btn
      >
    </div>
    <p v-else-if="!items.length" role="status" class="post-bid-picker__state">
      {{ emptyText }}
    </p>
    <PostBidScroll
      v-else
      :count="items.length"
      :more-state="moreState"
      tabindex="-1"
      @more="emit('more')"
      @retry="emit('retry-more')"
    >
      <ul
        :id="listboxId"
        role="listbox"
        :aria-label="label"
        :tabindex="focusable ? -1 : undefined"
        :aria-activedescendant="focusable && activeIndex >= 0 ? optionId(activeIndex) : undefined"
        class="post-bid-picker__list"
      >
        <li
          v-for="(bid, index) in items"
          :id="optionId(index)"
          :key="bid.bidNoticeNo"
          role="option"
          :aria-selected="index === activeIndex ? 'true' : 'false'"
          class="post-bid-picker__option"
          :class="{ 'post-bid-picker__option--active': index === activeIndex }"
          @mousemove="emit('update:activeIndex', index)"
          @click="emit('pick', bid)"
        >
          <PostBidLine :bid="bid" :now="now" />
        </li>
      </ul>
    </PostBidScroll>
  </div>
</template>

<style scoped>
.post-bid-picker__panel {
  position: absolute;
  z-index: 5;
  top: calc(100% + 4px);
  left: 0;
  right: 0;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-float);
  overflow: hidden;
}

/* 초점을 받은 목록은 스크롤 상자에 잘리므로 테두리를 패널 위에 덮어 그린다 (줄 · 스크롤바에 끊기지 않게) */
.post-bid-picker__panel--show-focus:has(.post-bid-picker__list:focus-visible)::after {
  position: absolute;
  inset: 0;
  border: 2px solid var(--accent);
  border-radius: inherit;
  content: '';
  pointer-events: none;
}

.post-bid-picker__state {
  padding: 16px;
  font-size: var(--fs-small);
  color: var(--sub);
  text-align: center;
}

.post-bid-picker__list {
  list-style: none;
  outline: none;
}

.post-bid-picker__option {
  padding: 10px 14px;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
}

.post-bid-picker__option:last-child {
  border-bottom: 0;
}

.post-bid-picker__option--active {
  background: var(--accent-soft);
}
</style>
