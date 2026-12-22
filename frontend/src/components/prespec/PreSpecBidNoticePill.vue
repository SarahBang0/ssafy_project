<script setup>
// 사전규격 상세 제목 옆 「본공고 올라옴 →」 알약 (FR-PRESPEC-01.10 시안 A-2).
// 600 이상은 제목과 같은 글 흐름, 600 미만은 제목 바로 아래 왼쪽(FR-BID-01.66 4차-1)이라 화면이 두 자리 중 한 곳에 그린다.
defineProps({
  bidNoticeNo: { type: String, required: true },
})
</script>

<template>
  <router-link
    :to="`/bids/${bidNoticeNo}`"
    class="pre-spec-pill"
    aria-label="본공고 올라옴, 본공고 상세로 이동"
  >
    <span class="pre-spec-pill__dot" aria-hidden="true"></span>
    본공고 올라옴
    <span aria-hidden="true">→</span>
  </router-link>
</template>

<style scoped>
/* FR-PRESPEC-01.10 2번 (시안 A-2): 제목 오른쪽 작은 알약, 안에서는 줄바꿈 없음 */
.pre-spec-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  word-spacing: normal;
  /* FR-BID-01.66 10번: 알약 가운데를 제목 글자의 가운데(글줄 바닥에서 제목 크기의 0.36배 위)에 맞춘다.
     4px는 알약의 글줄 바닥(첫 칸인 점의 아래 끝)에서 알약 가운데까지다 */
  vertical-align: calc(var(--fs-page-title) * 0.36 - 4px);
  white-space: nowrap;
  border: 1px solid var(--accent);
  border-radius: 999px;
  background: var(--teal-50);
  color: var(--accent-deep);
  font-size: 13px;
  font-weight: 700;
  line-height: 1.4;
  text-decoration: none;
}

.pre-spec-pill:hover,
.pre-spec-pill:focus-visible {
  text-decoration: underline;
}

.pre-spec-pill__dot {
  flex: 0 0 auto;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--accent);
}
</style>
