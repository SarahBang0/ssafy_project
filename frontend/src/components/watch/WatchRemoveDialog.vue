<script setup>
// FR-WATCH-01.10 찜 해제 확인 창. 제목·문구·버튼 글자는 여기 한 곳에만 둔다.
// v-model(modelValue)·confirm·cancel은 ConfirmDialog에 그대로 넘어간다 (선언하지 않아 뿌리로 흘러간다).
import ConfirmDialog from '@/components/ConfirmDialog.vue'
</script>

<template>
  <ConfirmDialog
    title="찜 해제"
    message="찜을 해제하면 메모와 준비 체크리스트도 함께 지워집니다"
    confirm-text="해제"
    cancel-text="취소"
  />
</template>
