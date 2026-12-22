<script setup>
// FR-WATCH-01.10 하트의 찜 해제 확인 창. stores/watchRemove와 창을 잇는다. 앱에 하나만 둔다 (App.vue).
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import WatchRemoveDialog from '@/components/watch/WatchRemoveDialog.vue'
import { useWatchRemoveStore } from '@/stores/watchRemove'

const store = useWatchRemoveStore()
const route = useRoute()

// 창은 처음 물을 때 그린다. v-dialog는 그려져 있는 동안 라우터 이동을 한 틱 늦추기 때문이다.
const mounted = ref(false)
const open = ref(false)

watch(
  () => store.open,
  async (asking) => {
    if (asking) {
      mounted.value = true
      await nextTick() // 닫힌 채로 그려진 뒤 열어야 창이 열기 전 포커스(하트)를 기억한다
    }
    open.value = store.open
  },
)

// 창이 열린 채 다른 화면으로 옮기면 취소로 본다
watch(
  () => route.fullPath,
  () => store.answer(false),
)
onBeforeUnmount(() => store.answer(false))
</script>

<template>
  <WatchRemoveDialog
    v-if="mounted"
    v-model="open"
    @confirm="store.answer(true)"
    @cancel="store.answer(false)"
  />
</template>
