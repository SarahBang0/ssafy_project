<script setup>
// FR-MYPAGE-01.32 [2] md 미만 게시판 목록의 분류 칩 (FR-BOARD-01.6의 칩 줄을 탭 아래 목록 화면으로 옮김). 넘치면 가로로 민다.
// chips: [{ key, label, to, active }]
import { nextTick, onMounted, ref, watch } from 'vue'

import NavLink from '@/components/layout/NavLink.vue'

const props = defineProps({
  chips: { type: Array, required: true },
})

const EDGE = 4 // 목록의 안쪽 여백 (초점 테두리 자리)
const list = ref(null)

// 고른 칩이 가로로 가려져 있으면 목록의 scrollLeft만 바꿔 보이게 한다 (scrollIntoView는 화면이 세로로도 움직인다)
async function reveal() {
  await nextTick()
  const chip = list.value?.querySelector('[aria-current]')
  if (!chip) return
  const box = list.value.getBoundingClientRect()
  const rect = chip.getBoundingClientRect()
  if (rect.left < box.left + EDGE) list.value.scrollLeft -= box.left + EDGE - rect.left
  else if (rect.right > box.right - EDGE) list.value.scrollLeft += rect.right - (box.right - EDGE)
}

onMounted(reveal)
watch(() => props.chips.find((chip) => chip.active)?.key, reveal)
</script>

<template>
  <nav aria-label="게시판 분류" class="post-category-chips">
    <ul ref="list" class="post-category-chips__list d-flex ga-2">
      <li v-for="chip in chips" :key="chip.key" class="flex-0-0">
        <NavLink
          :to="chip.to"
          :current="chip.active"
          class="post-category-chips__chip d-block text-body-2 px-3 py-1"
          :class="{ 'post-category-chips__chip--active': chip.active }"
        >
          {{ chip.label }}
        </NavLink>
      </li>
    </ul>
  </nav>
</template>

<style scoped>
/* 위쪽 탭(아래 16px)과 16px, 아래 건수 줄과 16px. flow-root는 안쪽 음수 여백이 바깥 음수 여백과 겹치지 않게 한다 */
.post-category-chips {
  display: flow-root;
  margin: 0 0 16px;
}

/* 가로 넘김 목록은 세로로도 자르므로 초점 테두리 자리를 안쪽 여백으로 두고, 같은 만큼 당겨 칩 자리는 그대로 둔다 */
.post-category-chips__list {
  list-style: none;
  margin: -4px;
  padding: 4px;
  overflow-x: auto;
  flex-wrap: nowrap;
}

.post-category-chips__chip {
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  color: var(--sub);
  text-decoration: none;
  white-space: nowrap;
}

.post-category-chips__chip--active {
  background: var(--ink);
  border-color: var(--ink);
  color: var(--white);
  font-weight: 700;
}
</style>
