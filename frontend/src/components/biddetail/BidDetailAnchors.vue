<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

// 공고 상세의 구역 바로 가기 (와이어프레임 B3). 주소는 바꾸지 않고 그 구역으로 스크롤한다.
// 기관 코드가 있으면 「기관 정보」는 기관 상세 링크다.
// FR-BID-04.2 (시안 377:4924): 맨 끝에 「이 공고 이야기 n」(관련 게시물 구역 #bid-posts로). n은 관련 게시물 전체 건수이고,
// 아직 모르면(불러오는 중 · 실패) 숫자 없이 「이 공고 이야기」다.
// FR-BID-01.20 D2: 줄이 좁아 넘칠 때(360px) 오른쪽 끝에 32px 그라데이션으로 더 넘길 수 있음을 보이고(끝까지 가면 사라진다),
// 누른 칩(현재 구역)이 줄 안에서 일부만 보이면 scrollIntoView로 화면 안에 들여온다. 현재 칩은 처음에는 첫 칩이다.
const props = defineProps({
  agencyCode: { type: String, default: null },
  postCount: { type: Number, default: null },
})

const SECTIONS = [
  { id: 'bid-info', label: '공고 정보' },
  { id: 'bid-qualification', label: '자격 검사' },
  { id: 'bid-changes', label: '변경 내역' },
]
const POSTS = { id: 'bid-posts' }

const current = ref(SECTIONS[0].id)
const nav = ref(null)
const chips = {}
// 줄 오른쪽에 아직 넘길 칩이 남았는가 (그라데이션을 보일지)
const more = ref(false)

// BUG-1308: 구역 위 끝이 고정 헤더(v-app-bar) 아래 끝 + 16px에 오게, 가기 전에 그 구역의 scroll-margin-top을 헤더 높이로 맞춘다.
// 여백 없이 block start로 맞추면 구역 제목이 헤더 밑에 가렸다. 동작 줄이기면 바로 옮긴다.
const HEADER_GAP = 16

function go(id) {
  current.value = id
  const target = document.getElementById(id)
  if (!target) return
  const headerBottom = document.querySelector('.v-app-bar')?.getBoundingClientRect().bottom ?? 0
  target.style.scrollMarginTop = `${Math.round(headerBottom) + HEADER_GAP}px`
  const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches === true
  target.scrollIntoView({ behavior: reduce ? 'auto' : 'smooth', block: 'start' })
}

// 현재 칩이 바뀌면 그 칩을 줄 안으로. 세로로는 움직이지 않는다 (구역으로 가는 스크롤과 다투지 않게)
watch(current, (id) => {
  chips[id]?.scrollIntoView?.({ inline: 'nearest', block: 'nearest' })
})

function updateMore() {
  const el = nav.value
  if (!el) return
  more.value = el.scrollWidth - el.clientWidth - el.scrollLeft > 1
}

let observer = null
onMounted(() => {
  updateMore()
  observer = new ResizeObserver(updateMore)
  observer.observe(nav.value)
})
onBeforeUnmount(() => observer?.disconnect())
// 건수가 들어오면 마지막 칩이 길어진다
watch(
  () => props.postCount,
  () => nextTick(updateMore),
)
</script>

<template>
  <div class="bid-anchors-wrap" :class="{ 'bid-anchors-wrap--more': more }">
    <nav ref="nav" aria-label="공고 구역" class="bid-anchors" @scroll.passive="updateMore">
      <button
        v-for="section in SECTIONS"
        :key="section.id"
        :ref="(el) => (chips[section.id] = el)"
        type="button"
        :class="{ 'bid-anchors__current': current === section.id }"
        @click="go(section.id)"
      >
        {{ section.label }}
      </button>
      <router-link v-if="agencyCode" :to="`/agencies/${encodeURIComponent(agencyCode)}`">
        기관 정보
      </router-link>
      <button
        :ref="(el) => (chips[POSTS.id] = el)"
        type="button"
        data-testid="bid-anchor-posts"
        :class="{ 'bid-anchors__current': current === POSTS.id }"
        @click="go(POSTS.id)"
      >
        {{ postCount === null ? '이 공고 이야기' : '이 공고 이야기 '
        }}<span v-if="postCount !== null" class="ui-num">{{
          postCount.toLocaleString('ko-KR')
        }}</span>
      </button>
    </nav>
  </div>
</template>

<style scoped>
/* FR-BID-03.13 디자인 시안 v2 B3: 탭 모양 바로가기 (회색 보통 글자, 현재 칸은 검정 굵게 + 청록 밑줄) */
.bid-anchors {
  display: flex;
  gap: 29px;
  overflow-x: auto;
  border-bottom: 1px solid var(--line);
}

.bid-anchors > * {
  padding: 0 2px 12px;
  border-bottom: 2px solid transparent;
  color: var(--mute);
  font-size: var(--fs-tab);
  font-weight: 500;
  text-decoration: none;
  white-space: nowrap;
}

.bid-anchors > .bid-anchors__current {
  border-bottom-color: var(--accent-strong);
  color: var(--ink);
  font-weight: 700;
}

.bid-anchors > :hover {
  color: var(--ink);
}

/* FR-BID-01.20 D2: 360px에서 오른쪽 끝 32px가 바탕색으로 사라진다. 눌리지 않고, 끝까지 넘기면 없어진다 */
.bid-anchors-wrap {
  position: relative;
}

@media (max-width: 599.98px) {
  .bid-anchors-wrap--more::after {
    content: '';
    position: absolute;
    top: 0;
    right: 0;
    bottom: 1px;
    width: 32px;
    background: linear-gradient(to right, transparent, var(--page-bg));
    pointer-events: none;
  }
}
</style>
