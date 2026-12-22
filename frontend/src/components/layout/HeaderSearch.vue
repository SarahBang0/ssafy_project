<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import SearchBox from '@/components/SearchBox.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'
import { useHeaderPop } from '@/composables/useHeaderPop'
import { Search } from '@lucide/vue'

// 헤더 돋보기 (FR-MYPAGE-01.5, D-76 1절). 누르면 돋보기 아래(오른쪽 끝 맞춤)에 검색창이 열린다.
// 검색어 처리(앞뒤 공백 제거·한글 조합 중 Enter 무시)는 SearchBox가 한다. 여기서는 이동만 한다.
// Esc로 닫는 일은 v-menu가 한다. 어디로든 이동하면 닫는다.
const router = useRouter()
const route = useRoute()

const open = ref(false)
const text = ref('')
const panel = ref(null)
const { popOffset } = useHeaderPop()

// 비면 /bids, 아니면 /bids?keyword=<검색어> (홈 검색과 같다)
function search(keyword) {
  router.push(keyword ? { path: '/bids', query: { keyword } } : { path: '/bids' })
  open.value = false
}

// 열리면 입력 칸에 포커스를 둔다 (Esc·Tab으로 닫힐 때 v-menu가 포커스를 돌려 놓는 일과 짝이다).
// 열리는 애니메이션이 끝난 뒤(after-enter)에 옮긴다. 열리는 중에는 브라우저가 focus()를 무시할 수 있다.
function focusInput() {
  panel.value?.$el.querySelector('input')?.focus()
}

// 같은 주소로 다시 가거나 이동이 막혀도 닫히도록 주소가 바뀔 때도 닫는다.
watch(
  () => route.fullPath,
  () => (open.value = false),
)
</script>

<template>
  <v-menu
    v-model="open"
    :close-on-content-click="false"
    location="bottom end"
    :offset="popOffset"
    transition="header-pop"
    @after-enter="focusInput"
  >
    <template #activator="{ props }">
      <v-btn
        v-bind="props"
        icon
        variant="text"
        class="ui-icon-hover"
        aria-label="공고 검색"
        title="공고 검색"
      >
        <v-icon :icon="Search" size="24" />
      </v-btn>
    </template>
    <!-- Enter는 SearchBox가 처리한다. v-menu의 「Enter로 다음 항목으로 넘기기·닫기」가 한글 조합 중 Enter에 끼어들지 않게 막는다 -->
    <v-sheet ref="panel" class="header-search pa-3" elevation="4" rounded="lg" @keydown.enter.stop>
      <SearchBox v-model="text" @search="search" />
      <div class="mt-2 text-end">
        <UiMoreLink to="/bids" class="header-search__more">전체 공고 보기</UiMoreLink>
      </div>
    </v-sheet>
  </v-menu>
</template>

<style scoped>
/* PC는 폭 640px, 360px 같은 좁은 화면은 화면 폭 (양옆 12px 여백은 v-menu가 지킨다) */
.header-search {
  width: min(640px, calc(100vw - 24px));
}

/* 홈의 「전체 공고 보기 →」와 같은 크기 */
.header-search__more {
  font-size: var(--fs-small);
}
</style>
