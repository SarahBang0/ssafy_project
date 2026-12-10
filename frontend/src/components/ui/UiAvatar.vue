<script setup>
// 회사·기관 이름 첫 글자 원. 「(주)」 같은 앞머리는 건너뛴다.
import { computed } from 'vue'

const props = defineProps({
  name: { type: String, default: '' },
  size: { type: Number, default: 40 },
})

const initial = computed(() => {
  const bare = (props.name ?? '').replace(/^\s*(\([^)]*\)|（[^）]*）|㈜|주식회사)\s*/, '')
  return [...bare][0] ?? '?'
})
</script>

<template>
  <span
    class="ui-avatar"
    :style="{ width: `${size}px`, height: `${size}px`, fontSize: `${size * 0.4}px` }"
    aria-hidden="true"
  >
    {{ initial }}
  </span>
</template>

<style scoped>
.ui-avatar {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--bg);
  color: var(--sub);
  font-weight: 700;
}
</style>
