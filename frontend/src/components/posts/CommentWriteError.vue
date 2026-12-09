<script setup>
// FR-BOARD-04.12 댓글 입력 상자 아래 실패 안내. error: null(없음) | 'failed' | 'gone'(글이 지워짐, 정한 것 9번)
defineProps({
  error: { type: String, default: null },
  failedText: { type: String, required: true },
})
</script>

<template>
  <div v-if="error" role="alert" class="mt-2">
    <template v-if="error === 'gone'">
      <p class="text-body-2 mb-2">이 글은 지워졌습니다</p>
      <v-btn to="/posts" exact color="grey-darken-4" size="small">목록으로</v-btn>
    </template>
    <p v-else class="text-body-2 text-error mb-0">{{ failedText }}</p>
  </div>
</template>
