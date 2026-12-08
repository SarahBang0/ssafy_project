<script setup>
// FR-WATCH-01.6 비로그인 찜 안내. 비로그인이 하트를 누르면 부모(01.7)가 v-model로 연다.
// 「로그인」은 현재 화면(fullPath 그대로)을 redirect로 달아 로그인 화면으로 보낸다. redirect 검사는 FR-USER-02.9 몫이다.
// 「닫기」·Esc·창 밖 클릭은 닫기만 한다. 닫히면 열기 전에 포커스가 있던 요소(하트)로 포커스를 돌려준다.
import { nextTick, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
})
const emit = defineEmits(['update:modelValue'])

const router = useRouter()
const route = useRoute()

let opener = null

// 창이 열리며 포커스가 옮겨 가기 전(watch는 화면 갱신 전에 돈다)에 열기 전 요소를 기억한다
watch(
  () => props.modelValue,
  async (open, wasOpen) => {
    if (open && !wasOpen) {
      opener = document.activeElement
    } else if (!open && wasOpen) {
      const target = opener
      opener = null
      await nextTick()
      if (target && target.isConnected) target.focus()
    }
  },
)

function close() {
  emit('update:modelValue', false)
}

function goLogin() {
  router.push({ path: '/login', query: { redirect: route.fullPath } })
  close()
}
</script>

<template>
  <v-dialog
    :model-value="modelValue"
    max-width="480"
    aria-labelledby="watch-login-title"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <v-card class="pa-6">
      <h2 id="watch-login-title" class="text-h6 font-weight-bold mb-4">
        로그인하면 찜할 수 있습니다
      </h2>
      <div class="d-flex justify-end ga-2">
        <v-btn type="button" color="grey-darken-4" variant="outlined" rounded="pill" @click="close">
          닫기
        </v-btn>
        <v-btn type="button" color="primary" variant="flat" rounded="pill" @click="goLogin">
          로그인
        </v-btn>
      </div>
    </v-card>
  </v-dialog>
</template>
