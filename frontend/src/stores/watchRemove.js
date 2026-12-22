import { ref } from 'vue'
import { defineStore } from 'pinia'

// 찜 해제 확인 (FR-WATCH-01.10): ask()로 묻고 answer(true·false)로 답한다. 창은 WatchRemoveHost 하나가 그린다 (App.vue).
// 이미 묻는 중에 또 물으면 새 창 없이 바로 false다.
export const useWatchRemoveStore = defineStore('watchRemove', () => {
  const open = ref(false)
  let resolve = null

  function ask() {
    if (resolve) return Promise.resolve(false)
    open.value = true
    return new Promise((done) => {
      resolve = done
    })
  }

  function answer(confirmed) {
    if (!resolve) return
    const done = resolve
    resolve = null
    open.value = false
    done(confirmed)
  }

  return { open, ask, answer }
})
