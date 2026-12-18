<script setup>
// 「‹ 뒤로」. 이 사이트 안에서 왔으면 뒤로 가고, 아니면 fallback 주소로 간다.
import { useRouter } from 'vue-router'
import { ChevronLeft } from '@lucide/vue'

const props = defineProps({
  label: { type: String, default: '뒤로' },
  fallback: { type: String, required: true },
})
const router = useRouter()

function go() {
  if (window.history.state?.back) router.back()
  else router.push(props.fallback)
}
</script>

<template>
  <button type="button" class="ui-back" @click="go">
    <v-icon :icon="ChevronLeft" size="16" aria-hidden="true" />{{ label }}
  </button>
</template>

<style scoped>
.ui-back {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  margin-bottom: 12px;
  color: var(--sub);
  font-size: 0.8125rem;
}
</style>
