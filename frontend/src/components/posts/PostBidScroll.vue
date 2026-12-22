<script setup>
// FR-BOARD-03.9 공고 줄 목록의 스크롤 상자: 5줄 높이, 바닥 근처면 more, 맨 아래에 다음 쪽의 받는 중 · 실패.
// 줄은 기본 slot의 li다. 360에서는 줄 높이가 제각각이라 여섯째 줄이 시작하는 위치를 재서 높이로 쓴다.
// 창이 커지며 열리는 중(scale)에도 맞게 offsetTop으로 잰다.
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const VISIBLE_ROWS = 5
const NEAR_BOTTOM = 48

const props = defineProps({
  count: { type: Number, required: true },
  moreState: { type: String, required: true },
})
const emit = defineEmits(['more', 'retry'])

const box = ref(null)

function measure() {
  const el = box.value
  if (!el) return
  const rows = el.querySelectorAll('li')
  const apply = () => {
    const height = rows.length > VISIBLE_ROWS ? rows[VISIBLE_ROWS].offsetTop - rows[0].offsetTop : 0
    el.style.maxHeight = height > 0 ? `${height}px` : ''
  }
  apply()
  // 자리를 차지하는 스크롤바가 생기면 줄 폭이 좁아져 줄 높이가 달라질 수 있어 한 번 더 잰다
  apply()
}

// clientHeight가 0이면(숨김 · jsdom) 바닥인지 알 수 없어 받지 않는다
function nearBottom() {
  const el = box.value
  if (!el || el.clientHeight <= 0) return false
  return el.scrollHeight - el.scrollTop - el.clientHeight <= NEAR_BOTTOM
}

// 실패 상태에서는 스크롤로 다시 시도하지 않는다
function askMore() {
  if (props.moreState === 'idle' && nearBottom()) emit('more')
}

watch(
  () => props.count,
  () => {
    measure()
    askMore()
  },
  { flush: 'post' },
)

// 바닥을 보고 있었으면 아래에 붙는 받는 중 · 실패 안내까지 보이게 내린다 (바뀌기 전 화면으로 판단)
watch(
  () => props.moreState,
  (state) => {
    if (state === 'idle' || !nearBottom()) return
    nextTick(() => {
      if (box.value) box.value.scrollTop = box.value.scrollHeight
    })
  },
)

onMounted(() => {
  measure()
  askMore()
  window.addEventListener('resize', measure)
})
onBeforeUnmount(() => window.removeEventListener('resize', measure))
</script>

<template>
  <div ref="box" class="post-bid-scroll" data-testid="post-bid-scroll" @scroll="askMore">
    <slot />
    <p v-if="moreState === 'loading'" role="status" class="post-bid-scroll__state">
      공고를 더 불러오는 중입니다
    </p>
    <div v-else-if="moreState === 'error'" role="alert" class="post-bid-scroll__state">
      <p>공고를 더 불러오지 못했습니다</p>
      <v-btn
        type="button"
        variant="outlined"
        color="grey-darken-1"
        size="small"
        class="mt-2"
        @click="emit('retry')"
        >다시 시도</v-btn
      >
    </div>
  </div>
</template>

<style scoped>
.post-bid-scroll {
  position: relative;
  overflow-y: auto;
  overscroll-behavior: contain;
}

/* 딱 5줄에서 잘려 더 있는지 알기 어려우므로, 스크롤바를 숨기는 맥에서도 얇게 늘 보인다 */
.post-bid-scroll::-webkit-scrollbar {
  width: 8px;
}

.post-bid-scroll::-webkit-scrollbar-thumb {
  border-radius: var(--radius-xs);
  background: var(--border);
}

.post-bid-scroll__state {
  padding: 12px 16px;
  border-top: 1px solid var(--line);
  font-size: var(--fs-small);
  color: var(--sub);
  text-align: center;
}
</style>
