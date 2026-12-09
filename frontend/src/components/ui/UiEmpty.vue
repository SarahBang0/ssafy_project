<script setup>
// 빈 상태: 안내 한 줄 + (선택) 버튼 slot
defineProps({
  message: { type: String, required: true },
})
</script>

<template>
  <div class="ui-empty">
    <p class="ui-empty__message">{{ message }}</p>
    <slot />
  </div>
</template>

<style scoped>
.ui-empty {
  padding: 40px 16px;
  text-align: center;
}

.ui-empty__message {
  margin-bottom: 16px;
  font-size: var(--fs-body);
  color: var(--sub);
}
</style>
