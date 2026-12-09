<script setup>
// 불러오기 실패 안내 + 「다시 시도」. 홈 두 구역(FR-BID-01.10)·검색 결과(FR-BID-02.14)·내 정보 카드(FR-USER-05.8)가 쓴다.
defineProps({
  // 안내 문구. 기본은 공고 목록 문구이고, 다른 화면(마이페이지 등)은 자기 문구를 넘긴다.
  message: { type: String, default: '공고를 불러오지 못했습니다' },
  // 다시 부르는 중인가. true면 버튼이 막히고 로딩 표시가 뜬다.
  retrying: { type: Boolean, default: false },
  // 문구를 읽기 프로그램에 알릴지(role="alert"). 한 화면에 이 안내가 여러 개면 하나만 true로 둔다.
  announce: { type: Boolean, default: true },
})

const emit = defineEmits(['retry'])
</script>

<template>
  <div class="retry-notice text-center py-8">
    <p class="retry-notice__message text-body-1 mb-4" :role="announce ? 'alert' : undefined">
      {{ message }}
    </p>
    <v-btn
      class="retry-notice__button"
      color="grey-darken-4"
      :disabled="retrying"
      :loading="retrying"
      @click="emit('retry')"
    >
      다시 시도
    </v-btn>
  </div>
</template>

<style scoped>
/* 디자인 시안 v2 (FR-USER-02.11): 오류 안내 글자 · 버튼 크기를 tokens 변수로 */
.retry-notice__message {
  font-size: var(--fs-body) !important;
  color: var(--ink);
}

.retry-notice__button {
  height: var(--ctl-h);
  font-size: var(--fs-small);
}
</style>
